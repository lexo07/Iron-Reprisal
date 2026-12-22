package io.github.lexlavelock.ironreprisal.client;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Drives both Punchy arm tracks and their third-person counterparts from a single grip choice. */
public final class TwoHandGuard {
  private enum Grip {
    SINGLE,
    CROSS,
    HIGH,
    SHAFT,
    BRACE
  }

  private static class Native {
    static Grip grip(net.minecraft.world.item.ItemStack item) {
      if (net.dndats.hackersandslashers.utils.helper.ItemHelper.getHandedness(item)
              != net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness.TWO_HANDED
          || !net.dndats.hackersandslashers.utils.helper.ItemHelper.isMeleeWeapon(item))
        return Grip.SINGLE;
      var preset = net.dndats.hackersandslashers.utils.helper.ItemHelper.resolvePresetStats(item);
      String style = preset == null || preset.weaponStyle == null ? "" : preset.weaponStyle.name();
      return switch (style) {
        case "GREATSWORD", "KATANA" -> Grip.CROSS;
        case "HAMMER", "MACE" -> Grip.HIGH;
        case "GLAIVE", "SPEAR", "TRIDENT", "STAFF", "SCYTHE" -> Grip.SHAFT;
        default -> Grip.BRACE;
      };
    }
  }

  private static Grip grip(LivingEntity e, InteractionHand hand) {
    if (hand != InteractionHand.MAIN_HAND
        || !e.getOffhandItem().isEmpty()
        || e.getMainHandItem().isEmpty()
        || !ModList.get().isLoaded("hackersandslashers")) return Grip.SINGLE;
    return Native.grip(e.getMainHandItem());
  }

  static boolean sword(net.minecraft.world.item.ItemStack item) {
    return !item.isEmpty() && ModList.get().isLoaded("hackersandslashers")
        && Native.grip(item) == Grip.CROSS;
  }

  public static String profile(LivingEntity entity, InteractionHand hand) {
    return grip(entity, hand).name().toLowerCase(java.util.Locale.ROOT);
  }
}
