package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * HnS switches its item track separately from the arm track. Interpolate
 * that offset in the moving arm's frame. Walking, turning and hit recoil
 * stay live, even if the idle clip changes halfway through lowering.
 */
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

  public static void arm(Player p, HumanoidModel<?> model, PoseStack poses) {
    if (TwoHandGuard.firstPersonModel(p) || p.swinging || p.isUsingItem()
        || TwoHandGuard.grip(p, net.minecraft.world.InteractionHand.MAIN_HAND) == TwoHandGuard.Grip.SINGLE) {
      players.remove(p);
      return;
    }
    HeldHandoff state = players.computeIfAbsent(p, ignored -> new HeldHandoff());
    poses.pushPose();
    try {
      var arm = p.getMainArm() == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
      arm.translateAndRotate(poses);
      state.base.set(poses.last().pose());
      state.began = true;
    } finally {
      poses.popPose();
    }
  }

  public static void item(Player p, PoseStack poses) {
    HeldHandoff state = players.get(p);
    if (state == null || !state.began) return;
    state.began = false;
    float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
    state.sample(p, poses, p.tickCount + (double) partial, Hands.guarding(p));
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
