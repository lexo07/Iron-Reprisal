package io.github.lexlavelock.ironreprisal;

import static io.github.lexlavelock.ironreprisal.GuardCycle.Phase.*;

public final class GuardCycleTest {
  private static void check(boolean passed, String test) {
    if (!passed) throw new AssertionError(test);
  }

  public static void main(String[] args) {
    var g = new GuardCycle();
    check(g.begin(50, 4, 7, true), "initial press");
    check(!g.begin(52, 4, 7, true), "repeating a press cannot refresh the timer");
    check(g.phase(53) == PERFECT && g.phase(54) == DEFLECT, "perfect boundary");
    check(g.phase(56) == DEFLECT && g.phase(57) == BLOCK, "held block boundary");
    check(g.settle(57, 10) && !g.settle(57, 10), "charge once for a miss");
    g.release();
    check(g.begin(66, 4, 7, true) && g.phase(66) == BLOCK, "cooldown still allows a block");
    g.release();
    check(g.begin(67, 4, 7, true) && g.phase(67) == PERFECT, "recovery boundary");
    g.release();
    check(g.phase(68) == PERFECT && !g.held(), "short tap");
    g.intercept(68, 5);
    check(g.phase(69) == DEFLECT, "a follow-up cannot count as another perfect");
    g.intercept(72, 5);
    check(g.phase(72) == DEFLECT && g.phase(73) == IDLE, "flurry cannot extend a parry");
    check(!g.settle(73, 10), "success has no miss penalty");
    check(g.begin(74, 4, 7, false) && g.phase(74) == BLOCK, "exhaustion");
    g.interrupt(75, 15);
    check(g.phase(89) == BROKEN && !g.begin(89, 4, 7, true), "break lock");
    check(g.begin(90, 4, 7, true), "recover from break");
    g.intercept(90, 0);
    check(g.phase(90) == BLOCK && !g.settle(100, 10), "no follow-through");
    g.release();
    check(g.phase(100) == IDLE, "clean reset");
  }
}
