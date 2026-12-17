package io.github.lexlavelock.ironreprisal.mixin.client;

import io.github.lexlavelock.ironreprisal.client.Hands;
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

  // Earlier returns accept an interaction. This is the sole fallthrough after both hands.
  @Inject(method = "startUseItem", at = @At("TAIL"))
  private void iron$afterPass(CallbackInfo ci) {
    Hands.bothPassed();
  }
}
