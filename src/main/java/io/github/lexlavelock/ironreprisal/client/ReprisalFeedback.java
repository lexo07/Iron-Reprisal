package io.github.lexlavelock.ironreprisal.client;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import io.github.lexlavelock.ironreprisal.*;
import java.io.IOException;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ViewportEvent;

public final class ReprisalFeedback {
  private record Settings(
      boolean enabled,
      int buffer,
      double block,
      double parry,
      double perfect,
      double bash,
      double guardBreak,
      double roll) {}

  private static final Settings DEFAULT = new Settings(true, 3, .07, .14, .23, .12, .28, .23);
  private static volatile Settings settings = DEFAULT;
  private static long time;
  private static double impulse;
  private static int duration;
  private static Player owner;

  public static int buffer() {
    return settings.buffer;
  }

  public static void reset() {
    owner = null;
    time = 0;
    impulse = 0;
  }

  private static double value(JsonObject j, String key, double def, double max) {
    if (!j.has(key)) return def;
    var v = j.getAsJsonPrimitive(key);
    if (!v.isNumber() || !Double.isFinite(v.getAsDouble())) throw new IllegalArgumentException(key);
    return Math.clamp(v.getAsDouble(), 0, max);
  }

  public static void load() {
    Path path = FMLPaths.CONFIGDIR.get().resolve("iron_reprisal/impact.json");
    try {
      if (!Files.exists(path)) {
        Files.createDirectories(path.getParent());
        Files.writeString(
            path,
            new GsonBuilder().setPrettyPrinting().create().toJson(DEFAULT) + "\n",
            StandardOpenOption.CREATE_NEW);
      }
      var j = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
      settings =
          new Settings(
              !j.has("enabled") || j.get("enabled").getAsBoolean(),
              (int) value(j, "buffer", 3, 5),
              value(j, "block", DEFAULT.block, .6),
              value(j, "parry", DEFAULT.parry, .6),
              value(j, "perfect", DEFAULT.perfect, .6),
              value(j, "bash", DEFAULT.bash, .6),
              value(j, "guardBreak", DEFAULT.guardBreak, .6),
              value(j, "roll", DEFAULT.roll, 1));
    } catch (IOException | RuntimeException e) {
      settings = DEFAULT;
      LogUtils.getLogger().warn("[Iron Reprisal] Could not read {}. Using defaults.", path, e);
    }
  }

  private static boolean enabled(boolean perfect) {
    return settings.enabled;
  }

  private static void pulse(double degrees, int millis) {
    if (degrees <= 0 || !enabled(false)) return;
    owner = Minecraft.getInstance().player;
    impulse = degrees;
    time = System.currentTimeMillis();
    duration = millis;
  }

  public static void block(boolean broken) {
    pulse(broken ? settings.guardBreak : settings.block, broken ? 174 : 95);
  }

  public static void bash(ShieldProfiles.Weight weight, boolean broken) {
    pulse(
        broken
            ? settings.guardBreak
            : settings.bash
                * (weight == ShieldProfiles.Weight.LIGHT ? .72 : weight.tower() ? 1.28 : 1),
        weight.tower() ? 155 : 125);
  }

  // One smooth impulse with a much smaller return. Never write to the player's view angles.
  public static double wave(long age, int ms) {
    if (ms <= 0 || age <= 0 || age >= ms) return 0;
    double t = (double) age / ms;
    return t < .60
        ? Math.pow(Math.sin(Math.PI * t / .60), 2)
        : -.17 * Math.pow(Math.sin(Math.PI * (t - .60) / .40), 2);
  }

  public static void camera(
      ViewportEvent.ComputeCameraAngles e, int result, long start, int strength, int lifetime) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null
        || !mc.player.isAlive()
        || mc.getCameraEntity() != mc.player
        || mc.screen != null
        || mc.isPaused()) return;
    long now = System.currentTimeMillis();
    boolean perfect = result == 2;
    double change = 0;
    if ((perfect || result == 1) && enabled(perfect)) {
      double gain = Math.clamp(strength / 100d, 0, 1);
      change =
          (perfect ? settings.perfect : settings.parry)
              * gain
              * wave(now - start, Math.min(lifetime, perfect ? 190 : 140));
    }
    if (owner == mc.player && enabled(false)) {
      double other = impulse * wave(now - time, duration);
      if (Math.abs(other) > Math.abs(change)) change = other;
    }
    if (change == 0) return;
    float pitch = (float) Math.clamp(change, -.6, .6);
    e.setPitch(e.getPitch() - pitch);
    e.setRoll(e.getRoll() + pitch * (float) settings.roll);
  }
}
