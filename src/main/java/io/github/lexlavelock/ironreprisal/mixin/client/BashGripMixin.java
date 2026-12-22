package io.github.lexlavelock.ironreprisal.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.lexlavelock.ironreprisal.client.BashClient;
import io.github.lexlavelock.ironreprisal.client.AttackGlint;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class BashGripMixin {
  // The item layer skips both arms on empty-handed mobs. Sample only an active
  // attacker's animated hand, in the same model space used for a held item.
  @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
      at = @At("HEAD"))
  private void iron$emptyHand(PoseStack pose, MultiBufferSource buffers, int light,
      LivingEntity entity, float stride, float amount, float partial, float age,
      float headYaw, float headPitch, CallbackInfo ci) {
    if (!(entity instanceof Mob mob) || !AttackGlint.tracking(mob)
        || !mob.getMainHandItem().isEmpty()) return;
    var model = ((ItemInHandLayer<?, ?>) (Object) this).getParentModel();
    HumanoidArm arm = mob.getMainArm();
    pose.pushPose();
    try {
      if (model.young) {
        pose.translate(0, .75f, 0);
        pose.scale(.5f, .5f, .5f);
      }
      ((ArmedModel) model).translateToHand(arm, pose);
      pose.translate(arm == HumanoidArm.LEFT ? .0625f : -.0625f, .59f, -.1f);
      AttackGlint.grip(mob, pose.last().pose());
    } finally {
      pose.popPose();
    }
  }

  @Inject(
      method = "renderArmWithItem",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
  private void iron$windup(LivingEntity entity, ItemStack stack, ItemDisplayContext view,
      HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
    if (entity instanceof Mob mob && arm == mob.getMainArm())
      AttackGlint.grip(mob, pose.last().pose());
  }

  @Inject(
      method = "renderArmWithItem",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
              shift = At.Shift.AFTER))
  private void iron$grip(
      LivingEntity entity,
      ItemStack stack,
      ItemDisplayContext view,
      HumanoidArm arm,
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      CallbackInfo ci) {
    if (entity instanceof Player player
        && (view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
            || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND))
      BashClient.grip(player, arm, pose);
  }
}
