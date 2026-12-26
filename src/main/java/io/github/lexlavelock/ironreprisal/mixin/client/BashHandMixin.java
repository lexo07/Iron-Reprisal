package io.github.lexlavelock.ironreprisal.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.lexlavelock.ironreprisal.client.BashClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class BashHandMixin {
  @Shadow private ItemStack mainHandItem;
  @Shadow private ItemStack offHandItem;
  @Unique private int iron$slot = -1;

  @Inject(method = "tick", at = @At("HEAD"))
  private void iron$wear(CallbackInfo ci) {
    var p = Minecraft.getInstance().player;
    if (p == null) return;
    if (iron$slot == p.getInventory().selected)
      mainHandItem = BashClient.keepGrip(p, InteractionHand.MAIN_HAND, mainHandItem);
    iron$slot = p.getInventory().selected;
    offHandItem = BashClient.keepGrip(p, InteractionHand.OFF_HAND, offHandItem);
  }

  @Inject(
      method = "renderArmWithItem",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
              ordinal = 0,
              shift = At.Shift.AFTER))
  private void iron$guard(
      AbstractClientPlayer p,
      float partial,
      float pitch,
      InteractionHand hand,
      float swing,
      ItemStack item,
      float equip,
      PoseStack pose,
      MultiBufferSource buffer,
      int light,
      CallbackInfo ci) {
    io.github.lexlavelock.ironreprisal.client.Hands.hand(p, hand, item, partial, pose);
  }

  @Inject(method = "renderItem", at = @At("HEAD"))
  private void iron$shield(LivingEntity actor, ItemStack stack, ItemDisplayContext view, boolean left,
      PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
    BashClient.hand(actor, stack, view, pose);
  }
}
