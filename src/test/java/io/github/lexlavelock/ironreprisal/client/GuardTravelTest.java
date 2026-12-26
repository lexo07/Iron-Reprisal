package io.github.lexlavelock.ironreprisal.client;

public final class GuardTravelTest {
  public static void run() {
    for (float previous : new float[] {0, .78f, 1}) {
      for (float next : new float[] {0, .78f, 1}) {
        for (int gap = 0; gap <= 12; gap++) {
          float start = GuardTravel.response(gap, previous, 0);
          if (GuardTravel.response(0, next, start) != start)
            throw new AssertionError("A second hit reset the recoil");
          float last = start;
          for (int step = 1; step <= 240; step++) {
            float hit = GuardTravel.response(step / 20f, next, start);
            if (Math.abs(hit) > 1.00001f || Math.abs(hit - last) > .1f)
              throw new AssertionError("Discontinuous recoil after a second hit");
            last = hit;
          }
          if (last != 0) throw new AssertionError("Impact never settled");
        }
      }
    }
    if (GuardTravel.shieldFade(0) != 1 || GuardTravel.shieldFade(3.2f) != 0)
      throw new AssertionError("Releasing a shield cut off recoil");
    for (String profile : new String[] {"single", "cross", "high", "shaft", "brace"}) {
      for (int tap = 0; tap <= 10; tap++) {
        float lift = profile.equals("single") ? 3.8f : 6.5f;
        float before = GuardTravel.weight(0, tap, lift, -1, profile);
        for (int i = 0; i <= 120; i++) {
          float elapsed = i / 20f;
          float value = GuardTravel.weight(0, tap + elapsed, lift, elapsed, profile);
          if (value > before + .00001f || value < 0 || value > 1)
            throw new AssertionError("Guard rose after release");
          if (Math.abs(value - GuardTravel.weight(value, 0, lift, -1, profile)) > .00001f)
            throw new AssertionError("A repeated tap reset the blade");
          before = value;
        }
        if (before != 0) throw new AssertionError("Guard never returned to idle");
      }
    }
  }
}
