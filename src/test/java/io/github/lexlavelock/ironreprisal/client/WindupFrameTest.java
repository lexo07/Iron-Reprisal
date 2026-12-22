package io.github.lexlavelock.ironreprisal.client;

public final class WindupFrameTest {
  public static void run() {
    WindupSound sound = new WindupSound();
    if (sound.gain(0, .4) != .4f) throw new AssertionError("first warning");
    for (int tick = 0; tick < 14; tick++)
      for (int mob = 0; mob < 32; mob++)
        if (sound.gain(tick, .4) != 0) throw new AssertionError("overlapping mob sounds");
    if (Math.abs(sound.gain(14, .4) - .26f) > .0001f || sound.gain(46, .4) != .4f
        || sound.gain(0, .4) != .4f || sound.gain(100, 0) != 0)
      throw new AssertionError("burst attenuation, recovery, time reset or mute");
    sound.reset();
    if (sound.gain(0, 1) != 1) throw new AssertionError("new player");
    for (int ticks = 1; ticks <= 200; ticks++) {
      int previous = 0;
      float angle = 0;
      for (int i = 0; i <= (ticks + 1) * 16; i++) {
        float t = i / 16f;
        var sample = WindupFrame.at(t, ticks, 2);
        if (sample.sprite() < previous || sample.sprite() > 5 || sample.turn() < angle)
          throw new AssertionError("glint must advance in order");
        if (sample.opacity() < 0 || sample.opacity() > 1 || sample.size() <= 0 ||
            sample.heat() < 0 || sample.heat() > 1)
          throw new AssertionError("invalid frame");
        if (t <= ticks * .75f && sample.opacity() < .99f)
          throw new AssertionError("the warning must remain visible during windup");
        previous = sample.sprite();
        angle = sample.turn();
      }
      var start = WindupFrame.at(0, ticks, 2);
      var peak = WindupFrame.at(ticks - Math.min(2, ticks * .22f), ticks, 2);
      if (start.sprite() != 0 || peak.sprite() != 4 || peak.opacity() < .99f ||
          start.size() >= peak.size() || WindupFrame.at(ticks, ticks, 2).sprite() != 5 ||
          WindupFrame.at(ticks + 1, ticks, 2).opacity() != 0)
        throw new AssertionError("glint peak and fade timing");
      if (WindupFrame.at(0, ticks, .25f).size() >= .05f)
        throw new AssertionError("clamp at point-blank range");
      float close = WindupFrame.at(0, ticks, 1).size();
      float hand = WindupFrame.at(0, ticks, 2).size();
      float behind = WindupFrame.at(0, ticks, 5.5f).size();
      if (close < .13f || close > .14f || behind < hand * 1.5f ||
          WindupFrame.at(0, ticks, 32).size() != behind)
        throw new AssertionError("readability across camera distances");
    }
  }
}
