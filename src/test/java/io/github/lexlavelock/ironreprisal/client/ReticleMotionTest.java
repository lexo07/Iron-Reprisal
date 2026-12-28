package io.github.lexlavelock.ironreprisal.client;

public final class ReticleMotionTest {
  private static void equal(float actual, float expected) {
    if (Math.abs(actual - expected) > .0001f) throw new AssertionError(actual + " != " + expected);
  }

  public static void run() {
    BladeSightTest.run();
    for (int h : new int[]{180, 240, 270, 360, 720, 1080, 2160}) {
      float limit = ShotTail.limit(h);
      if (!(limit > ShotTail.GAP && limit <= h * .09 && limit <= 34))
        throw new AssertionError("oversized shot trail");
      equal(ShotTail.opacity(limit, limit), 0);
      float previous = 1;
      for (float travelled = ShotTail.GAP; travelled <= limit; travelled += .25f) {
        float alpha = ShotTail.opacity(travelled, limit);
        if (!(alpha >= 0 && alpha <= previous)) throw new AssertionError("shot fade");
        previous = alpha;
      }
    }
    var m = new ReticleMotion();
    m.tick(10, 76, 1);
    m.tick(11, 42, 1);
    equal(m.width(11, 0), 76);
    float mid = m.width(12, 0);
    if (mid <= 42 || mid >= 76) throw new AssertionError("intermediate frame");
    m.tick(12, 94, 1);
    equal(m.width(12, 0), mid);
    equal(m.width(15, 0), 94);
    // Six windup ticks, the power move, then a twelve-tick active window.
    for (int i = 1; i <= 7; i++) m.tick(15 + i, i == 7 ? 42 : 94, i / 7f);
    equal(m.width(22, 0), 94);
    equal(m.fill(22, 1), 1);
    equal(m.width(25, 0), 42);
    for (int i = 23; i <= 25; i++) m.tick(i, 42, 1);
    for (int i = 1; i <= 12; i++) {
      m.tick(25 + i, 42, i / 12f);
      if (i == 1) equal(m.fill(26, 0), 1);
      for (int frame = 0; frame <= 12; frame++) {
        float fill = m.fill(25 + i, frame / 12f);
        if (!(fill >= 0 && fill <= 1)) throw new AssertionError("invalid recovery");
      }
    }
    equal(m.fill(37, 1), 1);
    m.reset();
    m.tick(2, 84, .1f);
    equal(m.fill(2, 0), .1f);
    equal(m.width(2, 0), 84);
    m.tick(3, 84, 1);
    m.tick(4, 42, .08f);
    equal(m.fill(4, 0), 1);
  }
}
