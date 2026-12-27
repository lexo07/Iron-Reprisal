package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.lexlavelock.ironreprisal.CombatStatus;
import io.github.lexlavelock.ironreprisal.IronReprisal;
import io.github.lexlavelock.ironreprisal.SightOptions;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Pose the mob between its normal animation and its equipment layers. */
@EventBusSubscriber(modid = IronReprisal.ID, value = Dist.CLIENT)
public final class StaggerPose {
  private static final WeakHashMap<Mob, Stun> animations = new WeakHashMap<>();

  private StaggerPose() {}

  private static final class Stun {
    final MobEffectInstance effect;
    int total, previous, tick;
    boolean stars;

    Stun(MobEffectInstance effect) {
      this.effect = effect;
      total = previous = effect.getDuration();
    }
  }

  private static Stun state(Mob mob) {
    var effect = mob.getEffect(IronReprisal.STAGGER);
    if (effect == null || !mob.isAlive()) {
      if (!animations.isEmpty()) animations.remove(mob);
      return null;
    }
    int left = effect.getDuration();
    var state = animations.get(mob);
    if (state == null || state.effect != effect || mob.tickCount - state.tick > state.previous) {
      state = new Stun(effect);
      animations.put(mob, state);
    } else if (left > state.previous) {
      // An extension to the current effect should not replay the initial drop.
      state.total += left - state.previous;
    }
    state.previous = left;
    state.tick = mob.tickCount;
    return state;
  }

  private static void lower(ModelPart part, float frame, boolean weapon, int side) {
    float u = GuardKeys.arm(frame, weapon);
    part.setRotation(Mth.lerp(u, part.xRot, weapon ? -.014f : -.045f),
        (1 - u) * part.yRot, Mth.lerp(u, part.zRot, side * (weapon ? .099f : .074f)));
  }

  public static Runnable pose(Mob mob, EntityModel<?> model, float partial) {
    if (!SightOptions.dazedPose.get() || mob.isSleeping()) return null;
    var stun = state(mob);
    if (stun == null) return null;
    float frame = GuardKeys.staggerFrame(stun.total, stun.previous - partial);
    if (frame <= 0 || frame >= 45) return null;
    ModelPart head = null, hat = null, right = null, left = null;
    if (model instanceof HumanoidModel<?> human) {
      head = human.head;
      hat = human.hat;
      right = human.rightArm;
      left = human.leftArm;
    } else if (model instanceof HeadedModel headed) {
      head = headed.getHead();
      if (model instanceof IllagerModel<?> illager) {
        var root = illager.root();
        if (root.hasChild("right_arm") && root.hasChild("left_arm")) {
          right = root.getChild("right_arm");
          left = root.getChild("left_arm");
        }
      }
    } else if (model instanceof HierarchicalModel<?> rig && rig.root().hasChild("head")) {
      head = rig.root().getChild("head");
    }
    if (head == null) return null;
    ModelPart[] parts = { head, hat, right, left };
    PartPose[] saved = new PartPose[parts.length];
    for (int i = 0; i < parts.length; i++)
      if (parts[i] != null) saved[i] = parts[i].storePose();
    float nod = GuardKeys.head(frame);
    boolean mainRight = mob.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
    float side = mainRight ? 1 : -1;
    head.xRot = Mth.lerp(nod, head.xRot, .371f);
    head.yRot = head.yRot * (1 - nod) + side * .052f * GuardKeys.turn(frame);
    head.zRot = head.zRot * (1 - nod) + side * .091f * GuardKeys.tilt(frame);
    if (hat != null) hat.setRotation(head.xRot, head.yRot, head.zRot);
    if (right != null) {
      lower(right, frame, mainRight, 1);
      lower(left, frame, !mainRight, -1);
    }
    return () -> {
      for (int i=0; i<parts.length; i++) if (saved[i] != null) parts[i].loadPose(saved[i]);
    };
  }

  // One group per effect. The client cuts it short if the effect is cleared.
  @SubscribeEvent
  public static void stars(RenderLivingEvent.Post<?, ?> event) {
    if (!(event.getEntity() instanceof Mob mob) || !SightOptions.stunStars.get()
        || mob.isInvisible() || !CombatStatus.stunned(mob)) return;
    var game = Minecraft.getInstance();
    if (game.level == null || game.level != mob.level()) return;
    var stun = state(mob);
    if (stun == null || stun.stars) return;
    stun.stars = true;
    for (int i = 0; i < 3; i++) game.particleEngine.add(new Star(game.level, mob, stun, i));
  }

  private static final class Star extends ImpactSprite {
    private static final int[] GOLD = { 0xffffd337, 0xffffec67, 0xffffbe29 };
    private final Mob actor;
    private final int index;
    private final Stun stun;

    Star(ClientLevel level, Mob actor, Stun stun, int index) {
      super(level, actor.getX(), actor.getY() + actor.getBbHeight(), actor.getZ());
      this.actor = actor;
      this.index = index;
      this.stun = stun;
      setSprite(Contact.dazed());
      hasPhysics = false;
      setSize(1.8f, .65f);
    }

    private boolean expired() {
      return !actor.isAlive() || actor.getEffect(IronReprisal.STAGGER) != stun.effect || animations.get(actor) != stun;
    }

    @Override public void tick() {
      if (expired()) {
        remove();
        return;
      }
      age++;
      setPos(actor.getX(), actor.getY() + actor.getBbHeight(), actor.getZ());
    }

    @Override public void render(VertexConsumer out, Camera camera, float partial) {
      if (expired() || actor.isInvisible() || !SightOptions.stunStars.get()) return;
      float remaining = stun.effect.getDuration() - partial;
      float progress = Mth.clamp(Math.min((stun.total - remaining) / 2.6f, remaining / 4), 0, 1);
      float w = progress * progress * (3 - 2 * progress);
      if (w <= .02f) return;
      float radius = Mth.clamp(actor.getBbWidth() * .64f, .32f, .72f);
      float angle = (age + partial) * .138f + index * Mth.TWO_PI / 3;
      Vec3 origin = actor.getPosition(partial).subtract(camera.getPosition()).add(
          radius*Mth.cos(angle), actor.getBbHeight()+.16f+.042f*Mth.sin(2*angle), radius*Mth.sin(angle));
      // Use one full-bright quad per star. Only coverage at its edge varies.
      float half = radius * .181f * w;
      point(out, camera, origin, -half, half, sprite.getU0(), sprite.getV0());
      point(out, camera, origin, -half, -half, sprite.getU0(), sprite.getV1());
      point(out, camera, origin, half, -half, sprite.getU1(), sprite.getV1());
      point(out, camera, origin, half, half, sprite.getU1(), sprite.getV0());
    }

    private void point(VertexConsumer out, Camera camera, Vec3 p, float x, float y, float u, float v) {
      var left = camera.getLeftVector();
      var up = camera.getUpVector();
      out.addVertex((float)p.x - x*left.x + y*up.x,
          (float)p.y - x*left.y + y*up.y, (float)p.z - x*left.z + y*up.z)
          .setUv(u,v).setColor(GOLD[index]).setLight(0xf000f0);
    }
  }
}
