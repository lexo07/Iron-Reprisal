package io.github.lexlavelock.ironreprisal.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.lexlavelock.ironreprisal.client.HeldHandoff;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
abstract class HeldItemMixin {
  // The custom item bone bypasses ItemInHandRenderer. Both paths reach this draw.
  @Inject(
      method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V",
      at = @At("HEAD"))
  private void iron$meet(LivingEntity actor, ItemStack item, ItemDisplayContext view, boolean left,
      PoseStack pose, MultiBufferSource buffers, Level level, int light, int overlay, int seed,
      CallbackInfo ci) {
    if ((view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
        && actor instanceof Player player && left == (player.getMainArm() == HumanoidArm.LEFT)
        && item.is(player.getMainHandItem().getItem())) HeldHandoff.item(player, pose);
  }
}
