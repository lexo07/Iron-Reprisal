package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The blocking model switches off at the start of a bash. Keep its grip until recovery. */
final class ShieldGrip {
  private static final ShieldGrip LEFT = new ShieldGrip(), RIGHT = new ShieldGrip();
  private static final java.util.WeakHashMap<Player, ShieldGrip[]> third = new java.util.WeakHashMap<>();

  private final Matrix4f from = new Matrix4f(), to = new Matrix4f(), inverse = new Matrix4f();
  private final Matrix4f shown = new Matrix4f(), offset = new Matrix4f();
  private final Quaternionf a = new Quaternionf(), b = new Quaternionf();
  private final Vector3f origin = new Vector3f(), target = new Vector3f();
  private final Vector3f size = new Vector3f(), scale = new Vector3f();
  private Item item;
  private int owner;
  private double last = -100, change;
  private boolean raised, striking, valid;

  static void apply(Player player, ItemStack stack, ItemDisplayContext view, PoseStack pose,
      float partial, boolean blocking, float age, boolean tower) {
    if (view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
        || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
      boolean left = view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
      ShieldGrip[] pair = third.computeIfAbsent(player, p -> new ShieldGrip[2]);
      int side = left ? 0 : 1;
      if (pair[side] == null) pair[side] = new ShieldGrip();
      pair[side].draw(player, stack, view, left, pose, partial, blocking, -1, false);
      return;
    }
    boolean left = view == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
    (left ? LEFT : RIGHT).draw(player, stack, view, left, pose, partial, blocking, age, tower);
  }

  private static float ease(float f) {
    float x = Mth.clamp(f, 0, 1);
    return x * x * (3 - 2 * x);
  }

  private void draw(Player player, ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
      float partial, boolean blocking, float age, boolean tower) {
    double now = player.tickCount + (double) partial;
    boolean reset = item != stack.getItem() || owner != player.getId() || now < last || now - last > 3;
    boolean bash = age >= 0;
    if (reset || blocking != raised || bash != striking) {
      // Read the pack's actual two model transforms. The vanilla left and right
      // shield grips have different offsets, and modded shields can use their own.
      var model = Minecraft.getInstance().getItemRenderer().getModel(
          stack, player.level(), player, player.getId() + view.ordinal());
      var transform = new PoseStack();
      model.getTransforms().getTransform(view).apply(left, transform);
      to.set(transform.last().pose());
      valid = to.isFinite() && Math.abs(to.determinant()) > .000001f;
      if (valid) to.invert(inverse);
      from.set(reset ? to : shown);
      change = reset ? now - 10 : last;
      raised = blocking;
      striking = bash;
      item = stack.getItem();
      owner = player.getId();
    }
    last = now;
    if (!valid) return;
    float mix = ease((float) (now - change) / (blocking ? 3.4f : 4.6f));
    if (bash) {
      float hit = tower ? 5 : 4;
      float end = tower ? 15 : 12;
      mix = ease((age - hit - .55f) / (end - hit - .55f));
      float drive = -.22f * ease(age / (hit - 2))
          + 1.22f * ease((age - hit + 2) / 2) - mix;
      float side = left ? -1 : 1;
      pose.translate(-side * .135f * drive, .057f * drive, -.42f * drive);
      pose.mulPose(Axis.YP.rotationDegrees(-side * 7 * drive));
      pose.mulPose(Axis.XP.rotationDegrees(5 * drive));
    }
    if (mix >= 1) {
      shown.set(to);
      return;
    }
    from.getTranslation(origin).lerp(to.getTranslation(target), mix);
    from.getScale(size).lerp(to.getScale(scale), mix);
    from.getUnnormalizedRotation(a).slerp(to.getUnnormalizedRotation(b), mix);
    shown.translationRotateScale(origin, a, size);
    // The item renderer still applies its own transform after this hook.
    pose.mulPose(shown.mul(inverse, offset));
  }
}
