package io.github.lexlavelock.ironreprisal.client;

public final class StrikeBurstTest {
  public static void run() {
    float previousRadius = 0;
    int previousHeavy = 0;
    for (int tier = 1; tier <= 3; tier++) {
      StrikeBurst type = StrikeBurst.of(tier);
      if (type.heavy <= previousHeavy || type.heavy >= type.count || type.count > 8)
        throw new AssertionError("Missing contrast in the spray for tier " + tier);
      if (type.width(0, 0) <= previousRadius)
        throw new AssertionError("Overlapping primary chip widths at " + tier);
      if (type.width(type.heavy, 1) > .0045f || type.trailTicks > 4)
        throw new AssertionError("Fine chips must keep their forge scale");
      for (int i = 0; i < type.count; i++) {
        if (type.speed(i, 1) > .19 || type.speed(i, 0) <= 0 || type.width(i, 0) <= 0)
          throw new AssertionError("Chip outside the contact area");
      }
      if (Math.cos(type.angle(0, .5) - type.angle(1, .5)) > -.95)
        throw new AssertionError("The two sides of the clash should separate");
      previousRadius = type.width(0, 1);
      previousHeavy = type.heavy;
    }
    if (StrikeBurst.of(0) != StrikeBurst.GUARD || StrikeBurst.of(4) != StrikeBurst.PERFECT)
      throw new AssertionError("Bad tier clamp");
  }
}
