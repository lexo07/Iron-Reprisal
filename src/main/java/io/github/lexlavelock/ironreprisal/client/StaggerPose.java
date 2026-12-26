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
  private static final WeakHashMap<Mob, Integer> duration = new WeakHashMap<>();
  private static final WeakHashMap<Mob, MobEffectInstance> visible = new WeakHashMap<>();

  private StaggerPose() {}

  private static float weight(Mob mob, float partial) {
    int left = CombatStatus.remaining(mob);
    if (left <= 0 || !mob.isAlive() || mob.isSleeping()) return 0;
    int total = duration.getOrDefault(mob, 0);
    if (left > total || total == 0) {
      total = left;
      duration.put(mob, total);
    }
    float t = Mth.clamp(Math.min((total-left+partial+.45f)/3.8f, (left-partial)/4.8f), 0, 1);
    return t*t*(3-2*t);
  }

  public static Runnable pose(Mob mob, EntityModel<?> model, float partial) {
    if (!CombatStatus.stunned(mob)) {
      if (!duration.isEmpty()) duration.remove(mob);
      if (!visible.isEmpty()) visible.remove(mob);
      return null;
    }
    if (!SightOptions.dazedPose.get()) return null;
    float w = weight(mob, partial);
    if (w <= 0) return null;
    float age = duration.get(mob) - CombatStatus.remaining(mob) + partial;
    // Let the blow settle. One slow head drift through the stun, with
    // no rocking at the ankles or second impact halfway through.
    float phase = age * .105f;
    float drift = Mth.sin(phase - .85f);
    float slump = .30f + .04f * Mth.sin(phase + .25f);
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
    head.xRot = Mth.lerp(w, head.xRot, slump);
    head.yRot = Mth.lerp(.8f*w, head.yRot, drift * .079f);
    head.zRot = Mth.lerp(w, head.zRot, .069f + .032f * drift);
    if (hat != null) { hat.xRot = head.xRot; hat.yRot = head.yRot; hat.zRot = head.zRot; }
    if (right != null) {
      right.setRotation(Mth.lerp(w, right.xRot, -.105f), Mth.lerp(w, right.yRot, 0),
          Mth.lerp(w, right.zRot, .067f));
      left.setRotation(Mth.lerp(w, left.xRot, -.105f), Mth.lerp(w, left.yRot, 0),
          Mth.lerp(w, left.zRot, -.067f));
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
    var effect = mob.getEffect(IronReprisal.STAGGER);
    if (effect == null || visible.get(mob) == effect) return;
    visible.put(mob, effect);
    for (int i = 0; i < 3; i++) game.particleEngine.add(new Star(game.level, mob, i));
  }

  private static final class Star extends ImpactSprite {
    private static final int[] GOLD = { 0xffffd337, 0xffffec67, 0xffffbe29 };
    private final Mob actor;
    private final int index;
    private final MobEffectInstance effect;

    Star(ClientLevel level, Mob actor, int index) {
      super(level, actor.getX(), actor.getY() + actor.getBbHeight(), actor.getZ());
      this.actor = actor;
      this.index = index;
      effect = actor.getEffect(IronReprisal.STAGGER);
      setSprite(Contact.dazed());
      hasPhysics = false;
      setSize(1.8f, .65f);
    }

    private boolean expired() {
      return !actor.isAlive() || actor.getEffect(IronReprisal.STAGGER) != effect;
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
      float w = weight(actor, partial);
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
