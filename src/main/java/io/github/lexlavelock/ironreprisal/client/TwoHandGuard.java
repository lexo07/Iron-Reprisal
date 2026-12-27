package io.github.lexlavelock.ironreprisal.client;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

  // Hand, item and camera passes can all ask about the same equipped stack in one tick.
  private static final boolean HNS = ModList.get().isLoaded("hackersandslashers");
  private static ItemStack equipped = ItemStack.EMPTY;
  private static Grip selected = Grip.SINGLE;

  static void prepare(LivingEntity player) {
    equipped =
        !HNS || player == null || !player.getOffhandItem().isEmpty()
            ? ItemStack.EMPTY : player.getMainHandItem();
    selected = equipped.isEmpty() ? Grip.SINGLE : Native.grip(equipped);
  }

  // HnS can render the player mesh in the hand pass even with Punchy installed.
  static boolean firstPersonModel(Player player) {
    return HNS && player instanceof net.minecraft.client.player.LocalPlayer && Native.inHandPass();
  }

  private static class Native {
    static boolean inHandPass() {
      return com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode.isFirstPersonPass();
    }

    static Grip grip(ItemStack item) {
      var moves = HnsSight.MOVES;
      if (moves == null || !moves.twoHanded(item)) return Grip.SINGLE;
      return switch (moves.style(item)) {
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
        || !HNS) return Grip.SINGLE;
    ItemStack item = e.getMainHandItem();
    return item == equipped ? selected : Native.grip(item);
  }

  static boolean sword(ItemStack item) {
    return HNS && !item.isEmpty() && (item == equipped ? selected : Native.grip(item)) == Grip.CROSS;
  }

  public static String profile(LivingEntity entity, InteractionHand hand) {
    return grip(entity, hand).name().toLowerCase(java.util.Locale.ROOT);
  }
}
