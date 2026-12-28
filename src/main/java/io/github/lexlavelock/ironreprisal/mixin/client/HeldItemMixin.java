package io.github.lexlavelock.ironreprisal.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.lexlavelock.ironreprisal.client.HeldHandoff;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
abstract class HeldItemMixin {
  @Unique private HeldHandoff iron$pendingGrip;

  // The custom item bone bypasses ItemInHandRenderer. Both paths reach this draw.
  @Inject(
      method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V",
      at = @At("HEAD"))
  private void iron$meet(LivingEntity actor, ItemStack item, ItemDisplayContext view, boolean left,
      PoseStack pose, MultiBufferSource buffers, Level level, int light, int overlay, int seed,
      CallbackInfo ci) {
    iron$pendingGrip = null;
    if (!(actor instanceof Player player) || (view != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
        && view != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) return;
    InteractionHand hand = left == (player.getMainArm() == HumanoidArm.LEFT)
        ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    if (item.is(player.getItemInHand(hand).getItem())) iron$pendingGrip = HeldHandoff.item(player, hand, pose);
  }

  @Inject(method = "render", at = @At(value = "INVOKE",
      target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", shift = At.Shift.AFTER))
  private void iron$seat(ItemStack item, ItemDisplayContext view, boolean left, PoseStack pose,
      MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
    HeldHandoff grip = iron$pendingGrip;
    iron$pendingGrip = null;
    if (grip != null && (view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
        || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) && !model.isCustomRenderer() && !model.isGui3d()) {
      grip.seat(pose.last().pose());
    }
  }
}
