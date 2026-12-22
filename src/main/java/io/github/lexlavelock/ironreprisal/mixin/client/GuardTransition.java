package io.github.lexlavelock.ironreprisal.mixin.client;

import io.github.lexlavelock.ironreprisal.client.GuardBlend;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "punchy.client.api.ArmPoses", remap = false)
abstract class GuardTransition {
  @Shadow private static float framePartial;

  @Inject(method = "finalStage", at = @At("HEAD"), require = 0)
  private static void iron$blend(Object player, boolean left, Matrix4f world, CallbackInfo ci) {
    if (player instanceof LocalPlayer local && world != null)
      GuardBlend.apply(local, left, framePartial, world);
  }
}
