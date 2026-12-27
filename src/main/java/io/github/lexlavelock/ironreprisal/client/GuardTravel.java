package io.github.lexlavelock.ironreprisal.client;

/** Guard input can reverse partway through either stroke. Keep the rendered weight continuous. */
final class GuardTravel {
  private GuardTravel() {}

  private static float ease(float value) {
    float t = Math.clamp(value, 0f, 1f);
    return t * t * (3 - 2 * t);
  }

  static float pulse(float t, float peak, float end) {
    return t < peak ? ease(t / peak) : 1 - ease((t - peak) / (end - peak));
  }

  // Carry the current displacement into the next catch. A second attacker
  // cannot snap the arm to neutral or push it past its normal travel.
  static float response(float t, float parry, float carry) {
    return reaction(t, parry, carry, false);
  }

  static float reaction(float t, float parry, float carry, boolean roll) {
    if (t < 0) return 0;
    float v = GuardKeys.hit(t, parry, roll);
    if (carry == 0 || t >= 2.6f) return v;
    // At peak extension the incoming hit owns the whole range of travel.
    return v + carry * (1 - Math.abs(v)) * (1 - ease(t / 2.6f));
  }

  static float shieldFade(float released) {
    return 1 - ease(released / 3.2f);
  }

  static float held(float age, float released) {
    return Math.max(0, age - Math.max(0, released));
  }

  static float lowering(String profile) {
    return profile.equals("single") ? 4.6f : 5.5f;
  }

  static float weight(float initial, float age, float liftTicks, float released, String profile) {
    float raise = ease(held(age, released) / liftTicks);
    return (initial + (1 - initial) * raise) * (1 - ease(released / lowering(profile)));
  }
}
