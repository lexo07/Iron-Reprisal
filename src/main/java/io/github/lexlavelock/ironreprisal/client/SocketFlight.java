package io.github.lexlavelock.ironreprisal.client;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Optional Gilded Fate link. Its server applies each projectile speed bonus separately. */
final class SocketFlight {
  private record Link(DataComponentType<List<String>> sockets, Method stat, Object flight, Object velocity) {}
  private static Link link = find();

  @SuppressWarnings("unchecked")
  private static Link find() {
    if (!ModList.get().isLoaded("gilded_fate")) return null;
    try {
      // Public and combat-pack releases use different Java packages.
      String pkg = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("gilded_fate", "opal_1"))
          .getClass().getPackageName() + ".";
      Class<?> gems = Class.forName(pkg + "Gems");
      Class<?> stats = Class.forName(pkg + "GemStat");
      var type = (Supplier<DataComponentType<List<String>>>) gems.getField("STONES").get(null);
      return new Link(type.get(), gems.getMethod("stat", ItemStack.class, stats),
          stats.getField("FLIGHT").get(null), stats.getField("VELOCITY").get(null));
    } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
      LogUtils.getLogger().warn("Cannot read gem flight speed, using base projectile speed", error);
      return null;
    }
  }

  static double factor(ItemStack weapon) {
    if (link == null) return 1;
    var keys = weapon.get(link.sockets());
    if (keys == null || keys.isEmpty()) return 1;
    try {
      ItemStack single = keys.size() == 1 ? weapon : weapon.copy();
      double multiplier = 1;
      for (String key : keys) {
        if (single != weapon) single.set(link.sockets(), List.of(key));
        double bonus = (double) link.stat().invoke(null, single, link.flight())
            + (double) link.stat().invoke(null, single, link.velocity());
        multiplier *= 1 + bonus / 100;
      }
      return multiplier;
    } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
      LogUtils.getLogger().warn("Falling back to base projectile speed for the shot guide", error);
      link = null;
      return 1;
    }
  }
}
