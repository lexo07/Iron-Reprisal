package io.github.lexlavelock.ironreprisal.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.lexlavelock.ironreprisal.client.BashClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class BashHandMixin {
  @Inject(
      method = "renderArmWithItem",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
              ordinal = 0,
              shift = At.Shift.AFTER))
  private void iron$bash(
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
    io.github.lexlavelock.ironreprisal.client.Hands.hand(p, hand, partial, pose);
    BashClient.hand(p, hand, partial, pose);
  }
}
