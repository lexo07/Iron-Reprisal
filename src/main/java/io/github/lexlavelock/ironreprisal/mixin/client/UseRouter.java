package io.github.lexlavelock.ironreprisal.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.lexlavelock.ironreprisal.Loadout;
import io.github.lexlavelock.ironreprisal.client.Hands;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class UseRouter {
  @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
  private void iron$begin(CallbackInfo ci) {
    if (Hands.interceptUse()) ci.cancel();
    else Hands.beginUse();
  }

  // Vanilla polls Use even when a separate guard binding raised the shield.
  // Keep only that shield in use until the owning guard input is released.
  @WrapWithCondition(method = "handleKeybinds", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"))
  private boolean iron$releaseShield(MultiPlayerGameMode mode, Player player) {
    return !Hands.interceptUse() || !Hands.guarding(player) || !Loadout.shield(player.getUseItem());
  }

  // Earlier returns accept an interaction. This is the sole fallthrough after both hands.
  @Inject(method = "startUseItem", at = @At("TAIL"))
  private void iron$afterPass(CallbackInfo ci) {
    Hands.bothPassed();
  }
}
