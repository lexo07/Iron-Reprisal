package io.github.lexlavelock.ironreprisal.client;

import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.dndats.hackersandslashers.utils.helper.FightStyleHelper;
import net.minecraft.resources.ResourceLocation;

final class HnsScript implements HnsMoves {
  public Class<?> hitType() {
    return HitType.class;
  }

  public boolean twoHanded(ItemStack stack) {
    return ItemHelper.getHandedness(stack) == WeaponHandedness.TWO_HANDED
        && ItemHelper.isMeleeWeapon(stack);
  }

  public Move move(String id, boolean unarmed) {
    var move = id == null ? null : MoveDefinitionLoader.getMove(id);
    var hit = move != null && move.hitType != null ? move.hitType
        : unarmed ? HitType.SLAM : HitType.SLASH;
    return new Move(hit, hit.width, hit.height, hit.forwardOffset + hit.depth / 2,
        move != null && move.animation != null ? move.animation : id,
        move != null && move.attackWindowStart != null ? move.attackWindowEnd : null);
  }

  private static final ResourceLocation POWER =
      ResourceLocation.fromNamespaceAndPath("hackersandslashers", "power_attack");

  public String style(ItemStack stack) {
    var style = ItemHelper.getWeaponStyle(stack);
    return style == null ? "" : style.toUpperCase(java.util.Locale.ROOT);
  }

  public String next(LocalPlayer owner, boolean power) {
    var stats = FightStyleHelper.resolveEffectiveMainStats(owner);
    if (stats == null) return null;
    if (power) {
      for (var entry : stats.getAttachedAbilityEntries()) {
        if (!POWER.equals(entry.abilityId())) continue;
        var args = entry.parameters();
        if (FightStyleHelper.isDualWielding(owner)
            && args.get("dualAttack") instanceof String dual && !dual.isBlank()) return dual;
        if (args.get("attack") instanceof String single && !single.isBlank()) return single;
      }
    }
    var step = FightStyleHelper.resolveCurrentBasicStep(owner, stats);
    return step == null ? null : step.moveId;
  }
}
