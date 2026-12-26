package io.github.lexlavelock.ironreprisal.client;

/** Distances are measured along the projected arc in GUI pixels. */
final class ShotTail {
  static final float GAP = 6;

  static float limit(int height) {
    return Math.clamp(height * .085f, 16, 34);
  }

  static float opacity(float distance, float limit) {
    float t = Math.clamp((limit - distance) / (limit * .75f), 0, 1);
    return .78f * t * t * (3 - 2 * t);
  }
}
