package io.github.lexlavelock.ironreprisal;

/**
 * One reserve per defender across hands and weapon changes. Strength counts impacts, while
 * stamina pays for time as well. Stamina is in hundredths of a percent to allow small debits.
 */
final class GuardReserve {
  static final int FULL = 10000, MAX = 3;
  private int stamina = FULL, blocks = MAX, rest, delay, holding;
  private long updated = Long.MIN_VALUE;
  private record Strike(int attacker, long tick, float damage) {}
  private final Strike[] strikes = new Strike[MAX];
  private int cursor;

  // A vindicator can report the same axe swing on adjacent ticks, before
  // vanilla filters repeated damage. Remember only the last three blocks.
  boolean repeated(int attacker, long tick, float damage) {
    for (var s : strikes) {
      if (s != null && s.attacker == attacker && s.damage == damage
          && tick >= s.tick && tick - s.tick <= 1) return true;
    }
    return false;
  }

  void remember(int attacker, long tick, float damage) {
    strikes[cursor] = new Strike(attacker, tick, damage);
    cursor = (cursor + 1) % MAX;
  }

  int percent() {
    return (stamina + 99) / 100;
  }

  int blocks() {
    return blocks;
  }

  boolean canRaise() {
    return blocks > 0 && stamina > 0;
  }

  boolean full() {
    return blocks == MAX && stamina == FULL;
  }

  void observe(double current, double max, boolean down) {
    if (max <= 0) return;
    int actual = (int) Math.clamp(Math.round(current / max * FULL), 0, FULL);
    // Don't let a delayed ParCool update refund the last debit during a guard.
    stamina = down && delay == 0 ? actual : Math.min(stamina, actual);
  }

  void spend(int amount) {
    if (amount <= 0) return;
    stamina = Math.max(0, stamina - amount);
    delay = 10;
  }

  void block() {
    blocks = Math.max(0, blocks - 1);
    rest = 0;
  }

  int tick(long now, boolean held, boolean blocking, boolean locked, boolean external,
      int recoverTicks, int holdPercent) {
    if (updated == now) return 0;
    updated = now;
    if (held) {
      // Keep partial time across taps so rapidly lowering guard cannot waive the cost.
      if (blocking && ++holding == 4) {
        holding = 0;
        int debit = holdPercent * 20;
        spend(debit);
        return debit;
      }
    } else {
      if (delay > 0) delay--;
      else if (!external) stamina = Math.min(FULL, stamina + 100);
      if (!locked && blocks < MAX && ++rest >= recoverTicks) {
        rest = 0;
        blocks++;
      }
    }
    return 0;
  }
}
