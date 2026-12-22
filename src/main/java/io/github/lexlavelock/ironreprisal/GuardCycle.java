package io.github.lexlavelock.ironreprisal;

/** All boundary decisions use elapsed server ticks. No timers run on the rendering thread. */
public final class GuardCycle {
  public enum Phase {
    IDLE,
    PERFECT,
    DEFLECT,
    BLOCK,
    BROKEN
  }

  private long expires, perfectUntil, retry, broken;
  private boolean raised, fresh, held, caught;

  public boolean begin(long now, int gold, int width, boolean parry) {
    if (now < broken || raised) return false;
    held = raised = true;
    caught = false;
    fresh = parry && now >= retry;
    expires = now + Math.max(1, width);
    perfectUntil = now + Math.min(Math.max(0, gold), width);
    return true;
  }

  public Phase phase(long now) {
    if (now < broken) return Phase.BROKEN;
    if (!raised) return Phase.IDLE;
    if (!fresh || now >= expires) return held ? Phase.BLOCK : Phase.IDLE;
    return now < perfectUntil ? Phase.PERFECT : Phase.DEFLECT;
  }

  public void release() {
    held = false;
    if (!fresh) raised = false;
  }

  /** Several hits from one attack may land on adjacent ticks. Only the first can be perfect. */
  public void intercept(long now, int followThrough) {
    if (caught || !fresh) return;
    caught = true;
    perfectUntil = now;
    expires = now + Math.max(0, followThrough);
    fresh = followThrough > 0;
    raised = fresh || held;
  }

  public boolean settle(long now, int cooldown) {
    if (!raised || !fresh || now < expires) return false;
    fresh = false;
    raised = held;
    if (caught) return false;
    retry = expires + cooldown;
    return true;
  }

  public void interrupt(long now, int ticks) {
    broken = Math.max(broken, now + ticks);
    held = fresh = raised = false;
  }

  public boolean held() {
    return held;
  }

  public int lockRemaining(long now) {
    return (int) Math.max(0, broken - now);
  }
}
