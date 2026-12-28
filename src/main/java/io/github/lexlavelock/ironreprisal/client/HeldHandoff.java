package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Keep the hilt between the palms while raising or lowering an Iron Reprisal guard. */
public final class HeldHandoff {
  private static final WeakHashMap<Player, HeldHandoff> players = new WeakHashMap<>();
  private final Matrix4f base = new Matrix4f(), live = new Matrix4f(), last = new Matrix4f();
  private final Matrix4f start = new Matrix4f(), delta = new Matrix4f();
  private final Vector3f pos = new Vector3f(), size = new Vector3f(), temp = new Vector3f();
  private final Quaternionf q = new Quaternionf(), dest = new Quaternionf();
  private Item item;
  private double time = -10, changed, boundary;
  private float span = 1;
  private final Quaternionf previous = new Quaternionf();
  private boolean held, began;
  private final Vector3f palm = new Vector3f(), handle = new Vector3f(), axis = new Vector3f();
  private float gripEnd;

  public static void arm(Player p, HumanoidModel<?> model, PoseStack poses) {
    if (!Hands.posing(p, InteractionHand.MAIN_HAND) || p.swinging || p.isUsingItem()
        || TwoHandGuard.firstPersonModel(p)) {
      players.remove(p);
      return;
    }
    var grip = TwoHandGuard.grip(p, InteractionHand.MAIN_HAND);
    if (grip == TwoHandGuard.Grip.SINGLE) {
      players.remove(p);
      return;
    }
    HeldHandoff state = players.computeIfAbsent(p, ignored -> new HeldHandoff());
    boolean right = p.getMainArm() == HumanoidArm.RIGHT;
    poses.pushPose();
    try {
      var arm = right ? model.rightArm : model.leftArm;
      arm.translateAndRotate(poses);
      state.base.set(poses.last().pose());
      state.began = true;
    } finally {
      poses.popPose();
    }

    // The slimmer skin has a half-pixel offset from the arm pivot to the palm.
    float inset = p instanceof AbstractClientPlayer client
        && client.getSkin().model() == PlayerSkin.Model.SLIM ? .5f : 1f;
    float x = (right ? -inset : inset) / 16f;
    state.base.transformPosition(state.palm.set(x, .5f, 0));
    poses.pushPose();
    try {
      (right ? model.leftArm : model.rightArm).translateAndRotate(poses);
      poses.last().pose().transformPosition(state.temp.set(-x, .5f, 0));
      // Bias contact toward the lead wrist while the second hand closes.
      state.palm.lerp(state.temp, .375f);
      state.gripEnd = grip == TwoHandGuard.Grip.CROSS ? .23f : .52f;
    } finally {
      poses.popPose();
    }
  }

  public static HeldHandoff item(Player p, InteractionHand hand, PoseStack poses) {
    if (!Hands.posing(p, hand)) return null;
    if (TwoHandGuard.firstPersonModel(p)) {
      if (net.neoforged.fml.ModList.get().isLoaded("punchy")) {
        float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        GuardMotion.viewGrip(Hands.weaponFrame(p, partial), poses);
      }
      return null;
    }
    if (hand != InteractionHand.MAIN_HAND) return null;
    HeldHandoff state = players.get(p);
    if (state == null || !state.began) return null;
    state.began = false;
    float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
    state.sample(p, poses, p.tickCount + (double) partial, Hands.guarding(p));
    return state;
  }

  // A generated weapon runs diagonally across its sprite. Resolve contact after the
  // item transforms so the grip follows the hands even when the item bone changes.
  public void seat(Matrix4f model) {
    model.transformPosition(handle.set(0, 0, .5f));
    model.transformDirection(axis.set(1, 1, 0));
    float length = axis.lengthSquared();
    if (length < .1f || !Float.isFinite(length)) return;
    temp.set(palm).sub(handle);
    float along = Math.clamp(temp.dot(axis) / length, .12f, gripEnd);
    temp.fma(-along, axis);
    // Leave models with a nonstandard origin alone.
    if (temp.lengthSquared() < .16f) model.translateLocal(temp);
  }

  private void sample(Player p, PoseStack poses, double now, boolean guarding) {
    base.invert(live).mul(poses.last().pose());
    if (!live.isFinite() || live.determinant() < 1e-6f) {
      time = -10;
      return;
    }
    Item shown = p.getMainHandItem().getItem();
    live.getUnnormalizedRotation(dest).normalize();
    if (item != shown || now < time || now - time > 2) {
      changed = boundary = now - 20;
      item = shown;
    } else if (guarding != held) {
      start.set(last);
      changed = boundary = time;
      span = guarding ? 3.1f : 4.9f;
    } else if (now - boundary < (held ? 3 : 8) && Math.abs(previous.dot(dest)) < .9877f) {
      // The native item bone can resume several ticks after the arms.
      // Only bridge a discontinuity in the grip, never an attack or a turn.
      start.set(last);
      changed = time;
      span = 3.2f;
    }
    previous.set(dest);
    time = now;
    held = guarding;
    float t = (float) ((now - changed) / span);
    if (t >= 1) {
      last.set(live);
      return;
    }
    float blend = t * t * (3 - 2 * t);
    start.getTranslation(pos).lerp(live.getTranslation(temp), blend);
    start.getScale(size).lerp(live.getScale(temp), blend);
    start.getUnnormalizedRotation(q).normalize().slerp(dest, blend);
    last.translationRotateScale(pos, q, size);
    poses.mulPose(live.invert(delta).mul(last));
  }
}
