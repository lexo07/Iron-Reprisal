package io.github.lexlavelock.ironreprisal.client;

/** One warning at a time per listener, even when several mobs start a swing together. */
final class WindupSound {
  private long last = Long.MIN_VALUE;

  void reset() {
    last = Long.MIN_VALUE;
  }

  float gain(long tick, double scale) {
    if (scale <= 0) return 0;
    boolean recent = last != Long.MIN_VALUE && tick >= last;
    if (recent && tick - last < 14) return 0;
    float gain = recent && tick - last < 32 ? .65f : 1f;
    last = tick;
    return gain * (float) scale;
  }
}
