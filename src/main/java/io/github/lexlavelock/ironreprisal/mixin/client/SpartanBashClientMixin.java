package io.github.lexlavelock.ironreprisal.mixin.client;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.xiyu.spartanshieldsunofficial.event.ClientEventHandler", remap = false)
public abstract class SpartanBashClientMixin {
  @Inject(method = "checkForShieldBash", at = @At("HEAD"), cancellable = true)
  private static void iron$ownBash(CallbackInfo ci) {
    ci.cancel();
  }
}
