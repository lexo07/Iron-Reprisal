package io.github.lexlavelock.ironreprisal;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Rules {
  private static final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
  public static final ModConfigSpec.IntValue perfect = b.defineInRange("perfectTicks", 4, 0, 40);
  public static final ModConfigSpec.IntValue window = b.defineInRange("parryTicks", 7, 1, 40);
  public static final ModConfigSpec.IntValue recovery = b.defineInRange("missRecovery", 10, 0, 200);
  public static final ModConfigSpec.IntValue follow =
      b.defineInRange("followThroughTicks", 5, 0, 20);
  public static final ModConfigSpec.DoubleValue wave =
      b.defineInRange("shieldPulseRadius", 5d, 0d, 10d);
  public static final ModConfigSpec.DoubleValue pulseDamage =
      b.defineInRange("shieldPulseDamage", .10, 0, 1);
  public static final ModConfigSpec.IntValue cost = b.defineInRange("missStamina", 10, 0, 500);
  public static final ModConfigSpec.IntValue blockCost =
      b.comment("Percent of maximum stamina spent per ordinary block.")
          .defineInRange("blockStaminaPercent", 20, 0, 100);
  public static final ModConfigSpec.IntValue holdCost =
      b.comment("Percent of maximum stamina drained per second after the parry window.")
          .defineInRange("holdStaminaPerSecond", 5, 0, 100);
  public static final ModConfigSpec.IntValue guardReset =
      b.comment("Ticks spent with guard lowered to recover one of three blocks after a hit.")
          .defineInRange("guardPointRecoveryTicks", 40, 1, 600);
  public static final ModConfigSpec.IntValue lock = b.defineInRange("breakTicks", 15, 1, 200);
  public static final ModConfigSpec.IntValue weaponStun =
      b.defineInRange("weaponStagger", 15, 0, 200);
  public static final ModConfigSpec.IntValue shieldStun =
      b.defineInRange("shieldStagger", 30, 0, 200);
  public static final ModConfigSpec.DoubleValue arc =
      b.defineInRange("facingHalfAngle", 90d, 10, 180);
  public static final ModConfigSpec.DoubleValue reduction =
      b.defineInRange("weaponReduction", .6, 0, 1);
  public static final ModConfigSpec.DoubleValue reflect =
      b.defineInRange("perfectRetaliation", .5, 0, 2);
  public static final ModConfigSpec.DoubleValue cap =
      b.defineInRange("retaliationCap", 25d, 0, 200);
  public static final ModConfigSpec.DoubleValue speed = b.defineInRange("guardSpeed", .55, .1, 1);
  public static final ModConfigSpec.BooleanValue parry = b.define("parry", true);
  public static final ModConfigSpec.BooleanValue block = b.define("block", true);
  public static final ModConfigSpec.BooleanValue swingCone =
      b.comment("Without HnS, an otherwise missed melee swing can catch one visible monster in its arc.")
          .define("vanillaSwingCone", true);
  public static final ModConfigSpec.BooleanValue falls = b.define("perfectFalls", true);
  public static final ModConfigSpec.BooleanValue blasts = b.define("explosions", true);
  public static final ModConfigSpec.BooleanValue projectiles = b.define("projectiles", true);
  public static final ModConfigSpec.BooleanValue particles = b.define("particles", true);
  public static final ModConfigSpec.BooleanValue sounds = b.define("sounds", true);
  public static final ModConfigSpec.IntValue volume = b.defineInRange("volume", 100, 0, 200);
  public static final ModConfigSpec spec = b.build();
}
