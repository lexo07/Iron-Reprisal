package io.github.lexlavelock.ironreprisal;

import io.github.lexlavelock.ironreprisal.ShieldProfiles.Material;
import net.minecraft.sounds.*;

public final class ShieldAudio {
  public static SoundEvent hit(Material m, int n) {
    return switch (m) {
      case WOOD -> SoundEvents.SHIELD_BLOCK;
      case STONE -> SoundEvents.DEEPSLATE_BREAK;
      case MAGIC -> SoundEvents.AMETHYST_BLOCK_BREAK;
      case METAL -> Impact.Voice.METAL.event();
    };
  }

  public static SoundEvent windup(Material m) {
    return switch (m) {
      case WOOD -> SoundEvents.ARMOR_EQUIP_LEATHER.value();
      case STONE -> SoundEvents.ARMOR_EQUIP_CHAIN.value();
      case MAGIC -> SoundEvents.AMETHYST_BLOCK_HIT;
      case METAL -> SoundEvents.ARMOR_EQUIP_IRON.value();
    };
  }
}
