package io.github.lexlavelock.ironreprisal.client;

/** Interpolate the display only. MeleeAim still uses the current move's exact cone. */
final class ReticleMotion {
  private float from, to;
  private int changed;
  private float previous = 1, current = 1, beforeDrop;
  private int drop;
  private boolean retracting, initialized;

  void reset() {
    initialized = retracting = false;
  }

  void tick(int tick, int span, float ready) {
    if (!initialized) {
      from = to = span;
      previous = current = ready;
      initialized = true;
      return;
    }
    if (span != to) {
      // Scrolling again mid-transition must start at the visible width.
      from = width(tick, 0);
      to = span;
      changed = tick;
    }
    // This sample begins where the previous tick finished, even on an immediate release.
    float visible = fill(tick - 1, 1);
    previous = current;
    current = ready;
    if (ready < previous - .25f && (!retracting || tick - drop >= 2)) {
      beforeDrop = visible;
      drop = tick;
      retracting = true;
    } else if (tick - drop >= 2) retracting = false;
  }

  float width(int tick, float partial) {
    float t = smooth((tick - changed + partial) / 3f);
    return from + (to - from) * t;
  }

  float fill(int tick, float partial) {
    float progress = previous + (current - previous) * partial;
    if (!retracting) return progress;
    float t = smooth((tick - drop + partial) / 1.6f);
    if (tick == drop) progress = current;
    return beforeDrop + (progress - beforeDrop) * t;
  }

  private static float smooth(float t) {
    t = Math.clamp(t, 0f, 1f);
    return t * t * (3 - 2 * t);
  }
}
