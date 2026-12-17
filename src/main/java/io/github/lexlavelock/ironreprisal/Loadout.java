package io.github.lexlavelock.ironreprisal;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ItemAbilities;

public final class Loadout {
  public static final TagKey<Item> WEAPONS = tag("weapons"),
      RESERVED = tag("use_priority"),
      EXCLUDED = tag("excluded");

  private static TagKey<Item> tag(String name) {
    return TagKey.create(Registries.ITEM, IronReprisal.key(name));
  }

  public static boolean shield(ItemStack s) {
    return !s.isEmpty()
        && (s.canPerformAction(ItemAbilities.SHIELD_BLOCK)
            || s.getItem() instanceof ShieldItem
            || s.getUseAnimation() == UseAnim.BLOCK);
  }

  public static boolean consuming(Player p) {
    if (!p.isUsingItem()) return false;
    var anim = p.getUseItem().getUseAnimation();
    return anim == UseAnim.EAT || anim == UseAnim.DRINK;
  }

  public static boolean eligible(Player p, ItemStack s) {
    if (s.isEmpty() || s.is(EXCLUDED) || p.getCooldowns().isOnCooldown(s.getItem())) return false;
    return shield(s)
        || s.is(WEAPONS)
        || s.getItem() instanceof SwordItem
        || (ModList.get().isLoaded("hackersandslashers") && CombatItems.melee(s));
  }

  public static InteractionHand choose(Player p) {
    if (p.isUsingItem())
      return shield(p.getUseItem()) && eligible(p, p.getUseItem()) ? p.getUsedItemHand() : null;
    if (shield(p.getOffhandItem()) && eligible(p, p.getOffhandItem()))
      return InteractionHand.OFF_HAND;
    if (eligible(p, p.getMainHandItem())) return InteractionHand.MAIN_HAND;
    return eligible(p, p.getOffhandItem()) ? InteractionHand.OFF_HAND : null;
  }

  private static final class CombatItems {
    static boolean melee(ItemStack s) {
      return net.dndats.hackersandslashers.utils.helper.ItemHelper.isMeleeWeapon(s);
    }
  }
}
