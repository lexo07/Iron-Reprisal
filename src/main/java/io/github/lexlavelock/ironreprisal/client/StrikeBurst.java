package io.github.lexlavelock.ironreprisal.client;

/** Radii are in blocks. Each clash has a few heavy filings and a finer spray. */
enum StrikeBurst {
  GUARD(5, 1, .0049f, .104, 3, 7),
  PARRY(6, 2, .0066f, .135, 3, 7),
  PERFECT(8, 3, .0084f, .164, 4, 8);

  final int count, heavy, trailTicks, life;
  private final float radius;
  private final double speed;

  StrikeBurst(int count, int heavy, float radius, double speed, int trailTicks, int life) {
    this.count = count;
    this.heavy = heavy;
    this.radius = radius;
    this.speed = speed;
    this.trailTicks = trailTicks;
    this.life = life;
  }

  static StrikeBurst of(int tier) {
    return tier >= 3 ? PERFECT : tier == 2 ? PARRY : GUARD;
  }

  float width(int chip, float variation) {
    return chip < heavy ? radius * (.94f + .12f * variation) : .0028f + .00125f * variation;
  }

  double speed(int chip, double variation) {
    return speed * (chip < heavy ? .92 + .22 * variation : .52 + .45 * variation);
  }

  // The larger filings track the slide of the blade. The fine ones fan out
  // on both sides, with a little more scatter on a clean deflection.
  double angle(int chip, double spread) {
    double scatter = chip < heavy ? .24 : .64;
    // One small chip leaves across the main slide so an edge-on blade
    // cannot hide the entire burst.
    double offset = chip == count - 1 ? 1.36 : chip == 2 && chip < heavy ? .50 : 0;
    return ((chip & 1) == 0 ? 0 : Math.PI) + offset + (2 * spread - 1) * scatter;
  }
}
