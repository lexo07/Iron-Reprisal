package io.github.lexlavelock.ironreprisal.mixin.client;

import io.github.lexlavelock.ironreprisal.client.TwoHandGuard;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the ready and blocking grips together. HnS still plays its own action tracks. */
@Pseudo
@Mixin(targets = "net.dndats.hackersandslashers.scripting.script_classes.StancesData", remap = false)
abstract class TwoHandStance {
  @Inject(method = "getOnIdle(Lnet/minecraft/world/entity/player/Player;Z)Ljava/lang/String;",
      at = @At("RETURN"), cancellable = true, require = 0)
  private void iron$ready(Player p, boolean first, CallbackInfoReturnable<String> result) {
    if (first || p == null || !p.getOffhandItem().isEmpty() || p.isPassenger()
        || p.isUsingItem() || !ModList.get().isLoaded("punchy")) return;
    String stance = result.getReturnValue();
    if (!"hackersandslashers:hns_mace_idle".equals(stance)
        && !"hackersandslashers:hns_glaive_idle".equals(stance)
        && !"hackersandslashers:hns_battleaxe_idle".equals(stance)) return;
    if (!"single".equals(TwoHandGuard.profile(p, InteractionHand.MAIN_HAND))) {
      result.setReturnValue("hackersandslashers:hns_greatsword_idle");
    }
  }
}
