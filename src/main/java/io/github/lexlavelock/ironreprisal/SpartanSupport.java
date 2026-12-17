package io.github.lexlavelock.ironreprisal;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.xiyu.spartanshieldsunofficial.config.Config;
import org.xiyu.spartanshieldsunofficial.init.*;

final class SpartanSupport {
  static int cooldown(boolean tower) {
    return tower
        ? Config.INSTANCE.cooldownTowerShieldBash.get()
        : Config.INSTANCE.cooldownShieldBash.get();
  }

  static float payback(ServerPlayer p, ItemStack item) {
    var pay = p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ModEnchantments.PAYBACK);
    if (pay.isEmpty() || item.getEnchantmentLevel(pay.get()) < 1) return 0;
    return item.getOrDefault(ModDataComponents.PAYBACK_DAMAGE.get(), 0f);
  }

  static void hit(ServerPlayer p, LivingEntity target, ItemStack item, float stored) {
    if (stored > 0) item.set(ModDataComponents.PAYBACK_DAMAGE.get(), 0f);
    var fire =
        p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ModEnchantments.FIREBRAND);
    if (fire.isPresent()) {
      int power = item.getEnchantmentLevel(fire.get());
      if (power > 0) target.igniteForSeconds(5 * power);
    }
    p.awardStat(ModStats.SHIELD_BASH_HITS.get());
  }
}
