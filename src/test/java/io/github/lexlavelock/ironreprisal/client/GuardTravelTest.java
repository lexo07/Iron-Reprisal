package io.github.lexlavelock.ironreprisal.client;

public final class GuardTravelTest {
  private static void bladeImpacts() {
    if (BladeImpact.sample(4 / 3f, .78f, 0, false) < .96f
        || BladeImpact.sample(4 / 3f, .78f, 0, true) >= .9f
        || BladeImpact.sample(1, 1, 0, false) < .5f
        || BladeImpact.sample(11 / 3f, 1, 0, false) > -.98f)
      throw new AssertionError("Grip must give before the edge turns and pushes forward");
    for (float cue : new float[] {0, .78f, 1}) {
      for (boolean rotation : new boolean[] {false, true}) {
        for (float start : new float[] {-.99f, 0, .96f}) {
          float prior = start;
          for (int i = 0; i <= 720; i++) {
            float v = BladeImpact.sample(i / 60f, cue, start, rotation);
            if (!Float.isFinite(v) || Math.abs(v) > 1 || Math.abs(v - prior) > .05f
                || i == 0 && v != start || start == 0 && cue != 1 && v < -.16f)
              throw new AssertionError("Discontinuous weapon reaction");
            prior = v;
          }
          if (prior != 0) throw new AssertionError("Impact must return to guard");
        }
      }
    }
  }

  public static void run() {
    bladeImpacts();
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
    // The grip absorbs first. The wrist follows, even when the next
    // parry arrives before the previous one has completely settled.
    for (float parry : new float[] {0, .78f, 1}) {
      for (int gap = 0; gap <= 12; gap++) {
        float carried = GuardTravel.reaction(gap, parry, 0, true);
        for (float next : new float[] {0, .78f, 1}) {
          float previous = carried;
          for (int step = 0; step <= 240; step++) {
            float angle = GuardTravel.reaction(step / 20f, next, carried, true);
            if (!Float.isFinite(angle) || Math.abs(angle) > 1 || Math.abs(angle - previous) > .1f)
              throw new AssertionError("Wrist snapped on a second hit");
            previous = angle;
          }
          if (previous != 0) throw new AssertionError("Deflection never settled");
        }
      }
    }
    if (GuardKeys.hit(2, 0, false) != 1 || GuardKeys.hit(2, 0, true) >= 1
        || GuardKeys.hit(1, 1, false) <= 0 || GuardKeys.hit(11 / 3f, 1, false) != -1)
      throw new AssertionError("Block and parry must give first, then separate");
    for (int length = 1; length <= 240; length++) {
      float previous = -1;
      for (int i = 0; i <= 3 * length; i++) {
        float f = GuardKeys.staggerFrame(length, length - i / 3f);
        if (!Float.isFinite(f) || f < previous || f > 45)
          throw new AssertionError("Stun ran backwards or outside its track");
        if ((i == 0 || i == 3 * length)
            && (GuardKeys.head(f) != 0 || GuardKeys.arm(f, true) != 0
                || GuardKeys.arm(f, false) != 0 || GuardKeys.tilt(f) != 0 || GuardKeys.turn(f) != 0))
          throw new AssertionError("Stun left a pose on the model");
        previous = f;
      }
      if (length >= 15 && (GuardKeys.staggerFrame(length, length - 5) != 15
          || GuardKeys.staggerFrame(length, 5) != 30))
        throw new AssertionError("Longer stuns should extend the hold");
    }
    if (GuardKeys.arm(7, true) <= GuardKeys.arm(7, false)
        || GuardKeys.head(38) >= GuardKeys.arm(38, true))
      throw new AssertionError("Weapon should fall first and the head should recover first");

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
