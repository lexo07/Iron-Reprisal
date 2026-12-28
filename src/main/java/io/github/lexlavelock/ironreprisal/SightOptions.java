package io.github.lexlavelock.ironreprisal;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SightOptions {
  private static final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
  public static final ModConfigSpec.BooleanValue enabled =
      b.comment("Turn off to keep the vanilla crosshair and hide the melee HUD. Shot preview is separate.")
          .define("combatCrosshair", true);
  public static final ModConfigSpec.BooleanValue bars =
      b.comment("Show swing width, cooldown and charge to the sides of the melee crosshair.")
          .define("swingBars", true);
  public static final ModConfigSpec.EnumValue<BarEnds> ends =
      b.comment("Mark the full swing width with arrows, vertical lines or no marks.")
          .defineEnum("barEnds", BarEnds.ARROWS);
  public static final ModConfigSpec.BooleanValue feedback =
      b.comment("Show hit markers, red damage flashes and white guard pulses.")
          .define("impactFeedback", true);
  public static final ModConfigSpec.BooleanValue guard =
      b.comment("Show guard points with a shield in either hand and guard stamina without ParCool.")
          .define("guardMeter", true);
  public static final ModConfigSpec.BooleanValue shake =
      b.comment("Nudge the crosshair one or two pixels on impact. This does not move the camera.")
          .define("crosshairShake", true);
  public static final ModConfigSpec.BooleanValue sparks =
      b.comment("Show sparks when a weapon or shield stops a hit. Does not change sounds.")
          .define("contactSparks", true);
  public static final ModConfigSpec.BooleanValue stunStars =
      b.comment("Show gold stars over a stunned mob until it recovers.")
          .define("stunStars", true);
  public static final ModConfigSpec.BooleanValue dazedPose =
      b.comment("Let stunned mobs sway and lower their heads.")
          .define("dazedPose", true);
  public static final ModConfigSpec.BooleanValue warning =
      b.comment("Show a glint on a mob's attacking hand as it winds up.")
          .define("mobAttackGlint", true);
  public static final ModConfigSpec.DoubleValue warningVolume =
      b.comment("HnS Integration's attack warning volume. 0 mutes it, 1 uses the original volume.")
          .defineInRange("mobWarningVolume", .4d, 0d, 1d);
  public static final ModConfigSpec.BooleanValue shotGuide =
      b.comment("Preview the shot from a drawn bow or loaded crossbow.")
          .define("shotPreview", true);
  public static final ModConfigSpec.BooleanValue hands =
      b.comment("Show the wide crosshair when fighting empty-handed.")
          .define("unarmedCrosshair", true);
  public static final ModConfigSpec.DoubleValue scale =
      b.comment("Width of the swing display. Does not change hit detection.")
          .defineInRange("bracketScale", 1d, .4, 1.6);
  public static final ModConfigSpec.BooleanValue reach =
      b.comment("Show melee reach in blocks below the reticle.")
          .define("showReachNumber", false);
  public static final ModConfigSpec spec = b.build();
}
