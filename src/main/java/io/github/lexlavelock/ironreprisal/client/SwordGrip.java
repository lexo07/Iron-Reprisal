package io.github.lexlavelock.ironreprisal.client;

import io.github.lexlavelock.ironreprisal.mixin.client.DrawSlots;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import punchy.api.PunchyApi;
import punchy.client.animation.PunchyAnimationManager;

/** Solve both wrists from one point on the hilt, before Punchy places the item. */
public final class SwordGrip {
  private static int owner, prepared;
  private static Item selectedSword, outgoingSword;
  private static boolean guarding;
  private static double last = -100, drawn, change, lowering;
  private static float guard, start;
  private static boolean puttingAway;
  private static float initialDrop;
  private static final Matrix4f main = new Matrix4f(), support = new Matrix4f();
  private static final Vector3f palm = new Vector3f();
  private static final GripInertia travel = new GripInertia();

  static void install() {
    // A slot update can arrive between the equip tick and the next rendered frame.
    // Only show the incoming sword after the lower/raise handoff has committed it.
    PunchyApi.heldItemLook("iron_reprisal", (subject, left, shown) -> {
      if (!(subject instanceof LocalPlayer p) || !(shown instanceof ItemStack item)
          || item.isEmpty() || left != (p.getMainArm() == HumanoidArm.LEFT)
          || !p.getOffhandItem().isEmpty() || !item.is(p.getMainHandItem().getItem())) return null;
      DrawSlots slots = (DrawSlots) DrawSlots.iron$machine();
      if (slots == null || !slots.iron$ready() || slots.iron$main().is(item.getItem())) return null;
      return item.getItem() == selectedSword ? PunchyApi.NO_STACK : null;
    });
    PunchyApi.offArmVisibility("iron_reprisal",
        p -> p instanceof LocalPlayer player && active(player) ? Boolean.TRUE : null);
  }

  // Punchy can still be lowering the previous slot while drawing the newly selected one.
  // Resolve both on the client tick. Visibility queries only compare the displayed item.
  static void prepare(LocalPlayer p) {
    selectedSword = outgoingSword = null;
    if (p == null) {
      last = -100;
      return;
    }
    prepared = p.getId();
    ItemStack selected = p.getMainHandItem();
    if (p.getOffhandItem().isEmpty() && TwoHandGuard.sword(selected))
      selectedSword = selected.getItem();
    DrawSlots slots = (DrawSlots) DrawSlots.iron$machine();
    if (slots == null || !slots.iron$ready() || !slots.iron$off().isEmpty()) return;
    ItemStack shown = slots.iron$main();
    if (shown.getItem() != selected.getItem() || !p.getOffhandItem().isEmpty()) {
      if (TwoHandGuard.sword(shown)) outgoingSword = shown.getItem();
    }
  }

  static boolean active(LocalPlayer p) {
    if ((selectedSword == null && outgoingSword == null) || p.getId() != prepared
        || !p.isAlive() || p.isSpectator() || p.isSleeping() || p.isSwimming()
        || p.isFallFlying() || p.isUsingItem()) return false;
    DrawSlots slots = (DrawSlots) DrawSlots.iron$machine();
    boolean ready = slots != null && slots.iron$ready();
    if (!(ready ? slots.iron$off() : p.getOffhandItem()).isEmpty()) return false;
    Item item = (ready ? slots.iron$main() : p.getMainHandItem()).getItem();
    return item == selectedSword || item == outgoingSword;
  }

  private static float ease(float f) {
    f = Mth.clamp(f, 0, 1);
    return f * f * (3 - 2 * f);
  }

  private static float arc(float t, float center, float halfWidth) {
    return ease(1 - Math.abs(t - center) / halfWidth);
  }

  // The fist sits ten model pixels down the arm. Rotate around it, not the shoulder.
  private static void wrist(Matrix4f m, float x, float y, float z,
      float pitch, float yaw, float roll) {
    m.rotationZYX(roll * Mth.DEG_TO_RAD, yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD);
    m.setTranslation(x - 10 * m.m10(), y - 10 * m.m11(), z - 10 * m.m12());
  }

  public static boolean drawing(LocalPlayer p) {
    var clip = PunchyAnimationManager.POSE_HANDLER.getCurrentClip();
    if (clip == null || clip.getName() == null) return false;
    String name = clip.getName();
    return (name.contains("hand_in") || name.contains("hand_out")) && active(p);
  }

  static boolean animate(LocalPlayer p, boolean left, float partial, Matrix4f world) {
    if (!active(p)) return false;
    var pose = PunchyAnimationManager.POSE_HANDLER;
    var clip = pose.getCurrentClip();
    String name = clip == null || clip.getName() == null ? "" : clip.getName();
    boolean out = name.contains("hand_out");
    boolean draw = name.contains("hand_in");
    boolean block = name.startsWith("iron_reprisal_guard_cross_");
    // Yield authored attacks, interactions and traversal to their own tracks.
    if (!draw && !out && !block && pose.isPlaying()) return false;
    double now = p.tickCount + (double) partial;
    if (last != now || owner != p.getId()) {
      boolean reset = owner != p.getId() || now < last || now - last > 2;
      if (reset) {
        owner = p.getId();
        drawn = draw ? now - pose.getCurrentTime() * 20 + 1 : now - 20;
        // Re-entering first person during a hold should resume the existing grip.
        var frame = Hands.weaponFrame(p, partial);
        guarding = Hands.raised() && !out && frame != null;
        puttingAway = false;
        guard = start = frame == null ? 0 : frame.weight();
        change = guard == 0 || guard == 1 ? now - 20 : now;
      }
      if (out && !puttingAway) {
        lowering = now;
        initialDrop = 1 - ease((float) (now - drawn) / 8.5f);
      }
      if (draw && puttingAway) drawn = now;
      puttingAway = out;
      boolean up = Hands.raised() && !out;
      if (guarding != up) {
        guarding = up;
        start = guard;
        change = now;
      }
      float elapsed = (float) (now - change);
      guard = Mth.lerp(ease(elapsed / (up ? 5.8f : 6.4f)), start, up ? 1 : 0);
      float raise = (float) (now - drawn);
      float exit = out ? ease((float) (now - lowering) / 3.1f) : 0;
      float drive = up ? (1 - start) * arc(elapsed, 1.7f, 1.7f) : 0;
      float stop = up ? (1 - start) * arc(elapsed, 5.6f, 2.9f) : -start * arc(elapsed, 6.2f, 3);
      var frame = Hands.weaponFrame(p, partial);
      float impact = frame == null ? 0 : frame.impact();
      float speed = Math.min(1, (float) p.getDeltaMovement().horizontalDistance() * 5);
      float sway = Mth.sin((float) (now * .109 % (2 * Math.PI)));
      float bob = speed * Mth.sin(p.walkAnimation.position(partial));
      float lift = ease(raise / 8.5f);
      float caught = arc(raise, 8.4f, 4.1f);
      float reach = 1 - ease((raise - 3.1f) / 5.2f);
      float down = out ? Mth.lerp(exit, initialDrop, 1) : 1 - lift;
      float sign = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
      travel.sample(p, now);
      // The blade is braced against the body during a guard. Drive the
      // hilt first so the support hand shares its exact movement.
      float follow = (1 - down) * (1 - .38f * guard);
      float lean = travel.sideways() * follow;
      float dip = travel.dip() * follow;

      float x = -6.4f + 2.2f * guard - 2.1f * down + .86f * caught - .8f * drive
          + .42f * stop + .12f * sway + .38f * bob - .58f * impact;
      float y = 9.14f - 1.64f * guard + 10.5f * down - .86f * caught + 1.08f * drive
          - .59f * stop + .12f * sway + .28f * bob * bob + 1.25f * impact;
      float z = -18.9f - 2.2f * guard + 7.2f * down - .9f * caught + 1.1f * drive
          - .68f * stop + .23f * bob + 2.35f * impact;
      float roll = 3 + 43 * guard - 69 * (1 - ease((raise - 1.7f) / 7.6f))
          - 58 * exit + 8 * caught - 9 * drive + 5 * stop + 1.1f * sway + 6 * impact;
      wrist(main, sign * x - 1.04f * lean, y + 1.12f * dip, z + .31f * dip,
          -98 - 10 * guard + 41 * down - 4 * caught - 4 * dip,
          sign * (-13 + 6 * guard - 7 * drive) + 2 * lean, sign * roll + 4.2f * lean);
      // Pin the inside of the support palm to a point inside the sword fist.
      // Both contacts are in arm-local pixels so the overlap survives wrist roll.
      main.transformPosition(0, 8.2f, .65f, palm);
      support.translation(palm.x + sign * 14.5f * reach, palm.y - 4.9f * reach,
              palm.z + 1.2f * reach)
          .rotateZYX((sign * (-21 - 8 * guard + 7 * reach) + 4.2f * lean) * Mth.DEG_TO_RAD,
              (sign * (39 - 15 * guard - 23 * reach) + 2 * lean) * Mth.DEG_TO_RAD,
              (-99 - 2 * guard + 10 * down - 4 * dip) * Mth.DEG_TO_RAD)
          .translate(-sign, -8.7f, 0);
      last = now;
    }
    world.set(left == (p.getMainArm() == HumanoidArm.LEFT) ? main : support);
    return true;
  }
}
