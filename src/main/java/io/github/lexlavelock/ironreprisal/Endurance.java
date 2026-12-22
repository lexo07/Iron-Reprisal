package io.github.lexlavelock.ironreprisal;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Endurance {
  public static double available(ServerPlayer player) {
    if (player.getAbilities().instabuild || !ModList.get().isLoaded("parcool"))
      return Double.POSITIVE_INFINITY;
    return Parkour.points(player);
  }

  static void spend(ServerPlayer player, int amount) {
    if (amount > 0 && !player.getAbilities().instabuild && ModList.get().isLoaded("parcool"))
      PacketDistributor.sendToPlayer(
          player, GuardNetwork.signal(player, 0, GuardNetwork.Cue.SPEND, false, amount));
  }

  static double capacity(ServerPlayer p) {
    if (!ModList.get().isLoaded("parcool") || p.getAbilities().instabuild) return 0;
    return Parkour.capacity(p);
  }

  static void drain(ServerPlayer p, int hundredths) {
    if (hundredths > 0 && capacity(p) > 0)
      PacketDistributor.sendToPlayer(
          p, GuardNetwork.signal(p, 0, GuardNetwork.Cue.DRAIN, false, hundredths));
  }

  private static final class Parkour {
    static double capacity(ServerPlayer p) {
      var value = com.alrex.parcool.api.stamina.IReadableStamina.get(p);
      return value == null ? 0 : value.max();
    }

    static double points(ServerPlayer p) {
      var value = com.alrex.parcool.api.stamina.IReadableStamina.get(p);
      return value == null ? Double.POSITIVE_INFINITY : value.isExhausted() ? 0 : value.value();
    }
  }
}
