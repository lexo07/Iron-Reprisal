package io.github.lexlavelock.ironreprisal.mixin;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.xiyu.spartanshieldsunofficial.network.ShieldBashPacket", remap = false)
public abstract class SpartanBashServerMixin {
  @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
  private static void iron$ownBash(CallbackInfo ci) {
    ci.cancel();
  }
}
