package io.github.lexlavelock.ironreprisal.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/** Move information is read from the active reload, never from a cached preset. */
interface HnsMoves {
  record Move(Enum<?> hit, double width, double height, double depth,
              String animation, Float windowEnd) {}

  boolean twoHanded(ItemStack item);
  String style(ItemStack item);
  String next(LocalPlayer owner, boolean power);
  Move move(String id, boolean unarmed);
  Class<?> hitType();

  static HnsMoves load() {
    String name;
    try {
      Class.forName("net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader",
          false, HnsMoves.class.getClassLoader());
      name = "HnsScript";
    } catch (ClassNotFoundException legacy) {
      name = "HnsLegacy";
    }
    try {
      return Class.forName(HnsMoves.class.getPackageName() + "." + name)
          .asSubclass(HnsMoves.class).getDeclaredConstructor().newInstance();
    } catch (ReflectiveOperationException | LinkageError missing) {
      LogUtils.getLogger().warn("This build lacks the {} adapter. Using vanilla reach.", name);
      return null;
    }
  }
}
