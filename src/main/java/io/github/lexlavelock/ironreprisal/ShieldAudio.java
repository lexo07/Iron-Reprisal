package io.github.lexlavelock.ironreprisal;

import io.github.lexlavelock.ironreprisal.Impact.Voice;
import io.github.lexlavelock.ironreprisal.ShieldProfiles.Material;
import net.minecraft.sounds.SoundEvent;

public final class ShieldAudio {
  public static SoundEvent hit(Material m) {
    return switch (m) {
      case WOOD -> Voice.WOOD.event();
      case STONE -> Voice.STONE.event();
      case MAGIC -> Voice.MAGIC.event();
      case METAL -> Voice.METAL.event();
    };
  }

  public static SoundEvent windup(Material m) {
    return switch (m) {
      case WOOD -> Voice.RAISE_WOOD.event();
      case STONE -> Voice.RAISE_STONE.event();
      case MAGIC -> Voice.RAISE_MAGIC.event();
      case METAL -> Voice.RAISE_METAL.event();
    };
  }
}
