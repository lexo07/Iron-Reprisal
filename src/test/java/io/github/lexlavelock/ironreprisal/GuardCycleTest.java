package io.github.lexlavelock.ironreprisal;

import io.github.lexlavelock.ironreprisal.client.SwingGuide;

import static io.github.lexlavelock.ironreprisal.GuardCycle.Phase.*;

public final class GuardCycleTest {
  private static void check(boolean passed, String test) {
    if (!passed) throw new AssertionError(test);
  }

  public static void main(String[] args) {
    io.github.lexlavelock.ironreprisal.client.GuardTravelTest.run();
    io.github.lexlavelock.ironreprisal.client.WindupFrameTest.run();
    io.github.lexlavelock.ironreprisal.client.StrikeBurstTest.run();
    io.github.lexlavelock.ironreprisal.client.ReticleMotionTest.run();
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
    var meter = new GuardReserve();
    check(!meter.repeated(1, 80, 13), "first attack");
    meter.remember(1, 80, 13);
    check(!meter.repeated(2, 80, 13), "second attacker");
    meter.remember(2, 80, 13);
    check(meter.repeated(1, 81, 13), "same swing on consecutive ticks");
    check(!meter.repeated(1, 81, 15), "different damage from the same mob");
    check(!meter.repeated(1, 82, 13), "later attack");
    check(!meter.repeated(2, 79, 13), "earlier world time");
    for (int t = 0; t < 20; ++t) {
      meter.tick(t, true, true, false, false, 40, 5);
      check(meter.tick(t, true, true, false, false, 40, 5) == 0, "duplicate tick");
    }
    check(meter.percent() == 95, "continuous drain");
    for (int i = 0; i < 3; ++i) {
      meter.block();
      meter.spend(2000);
      check(meter.canRaise() == (i < 2), "third hit breaks guard");
    }
    check(meter.percent() == 35 && meter.blocks() == 0, "three debits");
    for (int t = 20; t < 74; t++)
      meter.tick(t, false, false, t < 35, false, 40, 5);
    check(!meter.canRaise(), "no points while locked");
    meter.tick(74, false, false, false, false, 40, 5);
    check(meter.blocks() == 1 && meter.canRaise(), "recover one block");
    for (int t = 75; t < 155; t++) meter.tick(t, true, true, false, false, 40, 5);
    check(meter.blocks() == 1, "no recovery mid-block");
    meter.observe(12, 120, false);
    meter.spend(500);
    meter.observe(120, 120, false);
    check(meter.percent() == 5, "stale ParCool packet cannot refund a debit");
    meter.spend(500);
    check(!meter.canRaise(), "exhausted even with guard points remaining");
    var markers = new java.util.TreeMap<Float, String>();
    markers.put(.35f, "attack_window_start");
    check(!SwingGuide.windowClosed(markers.values()), "open strike");
    check(SwingGuide.windowEnd(null) == .15f && SwingGuide.windowEnd(markers) == .15f,
        "unmarked recovery uses the HnS default");
    markers.put(.5f, "attack_window_end:main");
    markers.put(.9f, "attack_window_end");
    check(SwingGuide.windowEnd(markers) == .5f, "first close marker ends the attack window");
    check(SwingGuide.windowClosed(java.util.List.of("attack_window_end:main")), "named end marker");
    var sword = new SwingGuide(1.5, 60, 30, 1, false, false, 35);
    var longer = new SwingGuide(2, 60, 30, 1, false, false, SwingGuide.profile(35, 2, 1.5));
    check(sword.span(640, 360, 90, 1) == 93, "sword reference span");
    check(sword.span(640, 360, 70, 1) < longer.span(640, 360, 70, 1), "reach affects span");
    check(sword.span(640, 360, 90, 1) < sword.span(640, 360, 70, 1), "FOV affects span");
    check(sword.inside(.5, 0, 1) && !sword.inside(0, .75, 1)
        && !sword.inside(0, 0, -1) && !sword.inside(0, 0, 1.51), "cone and distance");
  }
}
