package io.github.lexlavelock.ironreprisal.client;

import net.dndats.hackersandslashers.datapacks.enums.HitType;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.manager.BondingManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;

final class HnsLegacy implements HnsMoves {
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
        : unarmed ? HitType.BLUNT : HitType.SLASH;
    return new Move(hit, hit.width, hit.height, hit.forwardOffset + hit.depth / 2,
        move != null && move.animation != null ? move.animation : id,
        move != null && move.attackWindowStart != null ? move.attackWindowEnd : null);
  }

  private static final String NORMAL = "hackersandslashers:hns_weapon_attack_event";

  public String style(ItemStack stack) {
    var preset = ItemHelper.resolvePresetStats(stack);
    var style = preset == null || preset.weaponStyle == null
        ? WeaponStyle.identify(stack) : preset.weaponStyle;
    return style == null ? "" : style.name();
  }

  public String next(LocalPlayer p, boolean power) {
    var stack = p.getMainHandItem();
    var stats = ItemHelper.resolvePresetStats(stack, p);
    if (stats == null || stats.moveset == null || stats.moveset.actions == null) return null;
    var moves = stats.moveset.actions.get(NORMAL);
    if (moves == null) return null;
    var steps = (!moves.dualHanded.isEmpty() &&
        (moves.oneHanded.isEmpty() || ItemHelper.isSameStyle(stack, p.getOffhandItem())))
        ? moves.dualHanded : moves.oneHanded;
    int level = Math.max(1, BondingManager.getWeaponLevel(stack));
    int count = 0;
    for (var step : steps) if (unlocked(step, level)) count++;
    if (count == 0) return null;
    int index = Math.floorMod(PlayerHelper.getComboIndex(p), count);
    for (var step : steps) {
      if (!unlocked(step, level) || index-- != 0) continue;
      if (power && unlocked(step.onPowerAttack, level)) return step.onPowerAttack.moveId;
      return step.moveId;
    }
    return null;
  }

  private static boolean unlocked(WeaponComboStep step, int level) {
    return step != null && (step.requiredLevel == null || level >= step.requiredLevel);
  }
}
