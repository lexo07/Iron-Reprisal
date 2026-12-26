package io.github.lexlavelock.ironreprisal.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import punchy.client.animation.PunchyAnimationManager;

// The action ticket can be accepted several ticks after input, or be replaced
// during its release. Blend from the last displayed grip on the actual handoff.
public final class GuardBlend {
  private static final GuardBlend LEFT = new GuardBlend(), RIGHT = new GuardBlend();
  private final Matrix4f stowed = new Matrix4f();
  private final Matrix4f last = new Matrix4f(), from = new Matrix4f();
  private final Quaternionf a = new Quaternionf(), b = new Quaternionf();
  private final Vector3f origin = new Vector3f(), target = new Vector3f(), scale = new Vector3f();
  private int playerId;
  private double previous = -100, start;
  private float duration;
  private String action = "";
  private boolean lowering, holstering;

  public static void apply(LocalPlayer player, boolean left, float partial, Matrix4f world) {
    if (SwordGrip.animate(player, left, partial, world)) return;
    var pose = PunchyAnimationManager.POSE_HANDLER;
    var clip = pose.getCurrentClip();
    String name = clip == null ? null : clip.getName();
    boolean guard = name != null && name.startsWith("iron_reprisal_guard_");
    boolean bash = name != null && name.startsWith("iron_reprisal_bash_");
    boolean ownsArm = pose.getActiveArm() == null
        || left == (pose.getActiveArm() == HumanoidArm.LEFT);
    boolean affects = (guard || bash) && ownsArm;
    // Lift the vanilla shield at the wrist. A Spartan shield already sits
    // higher on the arm. Keep the offset in the last grip for a bash handoff.
    if (ownsArm && name != null && (name.startsWith("use_shield") || bash)) {
      float lift = bash ? BashClient.shieldLift(player, !left, partial)
          : Hands.shieldLift(player, !left, partial);
      world.m31(world.m31() - 3.25f * lift);
    }
    (left ? LEFT : RIGHT).update(player.getId(), player.tickCount + (double) partial,
        affects ? name : "", affects && guard && !Hands.raised(), bash,
        affects && guard && left != (player.getMainArm() == HumanoidArm.LEFT)
            && player.getOffhandItem().isEmpty(),
        ownsArm && "hand_out".equals(name), world);
  }

  private void update(int id, double time, String next, boolean release, boolean bash,
      boolean support, boolean handOut, Matrix4f world) {
    boolean reset = id != playerId || time < previous || time - previous > 2;
    // An empty support hand is normally invisible. Give it a real resting point
    // below the frame, instead of interpolating to Punchy's far-away hide pose.
    boolean entering = support && (reset || !action.startsWith("iron_reprisal_guard_"));
    if (entering) stowed.set(reset ? world : last).m31(20);
    if (!handOut) holstering = false;
    if (reset) {
      holstering = false;
      duration = 0;
    } else if (!next.equals(action) || release != lowering) {
      holstering = handOut && action.startsWith("iron_reprisal_guard_");
      from.set(entering ? stowed : last);
      start = previous;
      if (holstering) duration = 3;
      else if (bash) duration = 1.25f;
      else if (next.isEmpty()) duration = 1.8f;
      else if (release) duration = support ? 4.2f : 1.8f;
      else duration = entering || lowering ? 2.8f : 1.5f;
    }
    if (support && release) world.set(stowed);
    if (duration > 0 && time < start + duration) {
      float t = (float) ((time - start) / duration);
      // Punchy can seed hand_out with the fully raised key even after release.
      // Keep lowering from the displayed grip until the outgoing track catches up.
      if (holstering) {
        float travel = t * t;
        world.m31(Math.max(world.m31(), from.m31() + 12 * travel));
        world.m32(Math.max(world.m32(), from.m32() + 8 * travel));
        t = travel;
      }
      float weight = t * t * (3 - 2 * t);
      from.getTranslation(origin).lerp(world.getTranslation(target), weight);
      from.getUnnormalizedRotation(a).slerp(world.getUnnormalizedRotation(b), weight);
      world.getScale(scale);
      world.translationRotateScale(origin, a, scale);
    }
    last.set(world);
    previous = time;
    playerId = id;
    action = next;
    lowering = release;
  }
}
