package io.github.lexlavelock.ironreprisal.mixin.client;

import io.github.lexlavelock.ironreprisal.client.SwordGrip;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "punchy.client.render.PunchyArmRenderer", remap = false)
abstract class SwordDraw {
  // A resource pack may spin the item separately from the wrist during equip.
  // Leave the hilt rigid while the two-handed draw drives both arms.
  @Inject(method = "applyGripLocalTransform", at = @At("HEAD"), cancellable = true, require = 0)
  private static void iron$keepHilt(CallbackInfo ci) {
    var player = Minecraft.getInstance().player;
    if (player != null && SwordGrip.drawing(player)) ci.cancel();
  }
}
