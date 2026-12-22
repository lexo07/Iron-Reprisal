package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.lexlavelock.ironreprisal.CombatStatus;
import io.github.lexlavelock.ironreprisal.GuardNetwork.Windup;
import io.github.lexlavelock.ironreprisal.SightOptions;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.function.DoubleToIntFunction;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** A glint on the attacking hand that brightens as the swing commits. */
public final class AttackGlint extends ImpactSprite {
  private static final Int2ObjectOpenHashMap<AttackGlint> active = new Int2ObjectOpenHashMap<>();
  private static volatile DoubleToIntFunction palette;
  private final Mob actor;
  private final Item weapon;
  private final int windup;
  private final long start;
  private Vec3 grip;
  private int gripAge = -10;
  private long lastTick;

  private AttackGlint(ClientLevel level, Mob actor, Windup cue, int elapsed) {
    super(level, actor.getX(), actor.getEyeY(), actor.getZ());
    this.actor = actor;
    weapon = actor.getMainHandItem().getItem();
    windup = cue.ticks();
    start = cue.start();
    age = elapsed;
    lifetime = windup + 1;
    hasPhysics = false;
    lastTick = level.getGameTime();
    setSprite(Contact.sprite(Contact.WINDUP));
  }

  /** An impact renderer can submit these vertices in the same draw as its parries. */
  public static void useImpactPass(DoubleToIntFunction tint) {
    palette = tint;
  }

  public static boolean hasActive() {
    return palette != null && !active.isEmpty();
  }

  public static void drawInImpactPass(VertexConsumer out, Camera camera, float partial) {
    var tint = palette;
    if (tint == null || active.isEmpty()) return;
    for (var glint : active.values()) glint.draw(out, camera, partial, tint);
  }

  // The game can clear its particle queue without calling remove(), e.g. on resource reload.
  static void prune(ClientLevel world) {
    if (active.isEmpty()) return;
    active.values().removeIf(g -> g.level != world || !g.isAlive()
        || world.getGameTime() - g.lastTick > 2);
  }

  public static void receive(Windup cue) {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null
        || !(mc.level.getEntity(cue.entity()) instanceof Mob mob)
        || !mob.getUUID().equals(cue.actor())) return;
    var prior = active.get(cue.entity());
    if (prior != null) {
      if (prior.actor == mob && (cue.start() < prior.start
          || cue.start() == prior.start && cue.ticks() > 0)) return;
      prior.remove();
    }
    if (cue.ticks() <= 0 || cue.ticks() > 200 || !SightOptions.warning.get()
        || active.size() >= 32 || !mob.isAlive() || mob.isInvisibleTo(mc.player)
        || mob.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 32 * 32) return;
    long elapsed = Math.max(0, mc.level.getGameTime() - cue.start());
    if (elapsed >= cue.ticks()) return;
    var glint = new AttackGlint(mc.level, mob, cue, (int) elapsed);
    active.put(mob.getId(), glint);
    mc.particleEngine.add(glint);
  }

  public static boolean tracking(Mob actor) {
    return !active.isEmpty() && active.containsKey(actor.getId());
  }

  public static void grip(Mob actor, Matrix4f pose) {
    if (active.isEmpty()) return;
    AttackGlint glint = active.get(actor.getId());
    if (glint == null || glint.actor != actor) return;
    var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    Vec3 point = eye.add(pose.m30(), pose.m31(), pose.m32());
    if (point.distanceToSqr(actor.position()) < 16) {
      glint.grip = point;
      glint.gripAge = glint.age;
    }
  }

  public static void clear() {
    for (var p : active.values()) p.removed = true;
    active.clear();
  }

  @Override public void remove() {
    active.remove(actor.getId(), this);
    super.remove();
  }

  @Override public void tick() {
    lastTick = level.getGameTime();
    if (++age >= lifetime || !actor.isAlive() || level.getEntity(actor.getId()) != actor
        || weapon != actor.getMainHandItem().getItem() || CombatStatus.stunned(actor)
        || !SightOptions.warning.get()) {
      remove();
      return;
    }
    setPos(actor.getX(), actor.getEyeY(), actor.getZ());
  }

  @Override public void render(VertexConsumer out, Camera camera, float partial) {
    if (palette == null) draw(out, camera, partial, null);
  }

  private void draw(VertexConsumer out, Camera camera, float partial, DoubleToIntFunction tint) {
    var player = Minecraft.getInstance().player;
    if (!isAlive() || player == null || player.level() != level || !actor.isAlive() || actor.isInvisibleTo(player)
        || actor.distanceToSqr(camera.getPosition()) > 32 * 32) return;
    float yaw = Mth.rotLerp(partial, actor.yBodyRotO, actor.yBodyRot) * Mth.DEG_TO_RAD;
    float side = (actor.getMainArm() == HumanoidArm.RIGHT ? -.54f : .54f) * actor.getBbWidth();
    float forward = actor.getBbWidth() * .31f;
    var shoulder = actor.getPosition(partial).add(side * Mth.cos(yaw) - forward * Mth.sin(yaw),
        actor.getBbHeight() * .75, side * Mth.sin(yaw) + forward * Mth.cos(yaw));
    var eye = camera.getPosition();
    var look = camera.getLookVector();
    Vec3 at = shoulder;
    if (grip != null && age - gripAge <= 1) {
      // Ease along the forearm when the grip would carry the glint out of frame.
      var delta = grip.subtract(eye);
      double depth = delta.x * look.x + delta.y * look.y + delta.z * look.z;
      if (depth > .22) {
        var up = camera.getUpVector();
        var left = camera.getLeftVector();
        var projection = RenderSystem.getProjectionMatrix();
        double vertical = delta.x * up.x + delta.y * up.y + delta.z * up.z;
        double lateral = delta.x * left.x + delta.y * left.y + delta.z * left.z;
        // Leave room for the hotbar and health display when a fist dips low.
        double bottom = Minecraft.getInstance().options.hideGui ? .82 : .56;
        double edge = Math.max(Math.abs(lateral * projection.m00()) / depth - .82,
            Math.abs(vertical * projection.m11()) / depth - (vertical < 0 ? bottom : .82));
        double inView = Mth.clamp((depth - .22) * 2.8, 0, 1)
            * Mth.clamp(1 - edge * 1.35, 0, 1);
        at = shoulder.lerp(grip, inView * .96);
      }
    }
    // The captured grip is *inside* the hand. Put the light in front of the knuckles.
    double distance = at.distanceTo(eye);
    if (distance < .18) return;
    double inset = Math.min(distance * .4, grip == null ? .15 : .43);
    var front = at.lerp(eye, inset / distance);
    if (grip != null) front = front.add(0, Math.min(.072, distance * .05), 0);
    xo = x = front.x;
    yo = y = front.y;
    zo = z = front.z;
    // Size by camera depth. Euclidean distance makes a glint swell at the edges.
    float depth = (float) ((x - eye.x) * look.x + (y - eye.y) * look.y + (z - eye.z) * look.z);
    if (depth <= .05f) return;
    var sample = WindupFrame.at(age + partial, windup, depth);
    oRoll = roll = sample.turn();
    quadSize = sample.size();
    alpha = sample.opacity();
    frame(out, camera, partial, Contact.WINDUP + sample.sprite(), sample.heat(), tint);
  }
}
