package io.github.lexlavelock.ironreprisal.client;

import io.github.lexlavelock.ironreprisal.BarEnds;

final class BladeSightTest {
  private static void check(boolean value, String label) {
    if (!value) throw new AssertionError(label);
  }

  private static final class Grid implements BladeSight.Ink {
    private final int[][] pixels = new int[17][1025];

    int at(int x, int y) {
      return pixels[y + 8][x + 512];
    }

    public void fill(int x0, int y0, int x1, int y1, int argb) {
      check(x0 < x1 && y0 < y1, "empty region");
      for (int y = y0; y < y1; y++)
        for (int x = x0; x < x1; x++) {
          check(at(x, y) == 0, "stacked alpha");
          pixels[y + 8][x + 512] = argb;
        }
    }
  }

  static void run() {
    for (float focus : new float[]{0, .33f, .7f, 1}) {
      for (boolean target : new boolean[]{false, true}) {
        Grid g = new Grid();
        BladeSight.center(g, 0, 0, 0x7effffff, focus, target, 0);
        check(g.at(0, 0) == 0, "clear aim point");
        check((g.at(0, -3) != 0) == target, "instant acquisition");
        for (int y = -3; y <= 3; y++)
          for (int x = 0; x <= 8; x++) {
            check(g.at(x, y) == g.at(-x, y) && g.at(x, y) == g.at(x, -y), "center symmetry");
            if (g.at(x, y) != 0) check(g.at(x, y + 1) == 0, "single-stroke center");
          }
      }
    }
    for (BarEnds ends : BarEnds.values()) checkRange(ends);
  }

  private static void checkRange(BarEnds ends) {
    for (int span : new int[]{42, 83, 132, 342}) {
      int last = 0;
      for (int f = 0; f <= 20; f++) {
        Grid g = new Grid();
        BladeSight.range(g, 0, 0, span, 0xffffff, 1, f / 20f, 1, ends);
        int count = 0;
        for (int x = 0; x <= span + 6; x++) {
          for (int y = -4; y <= 3; y++) {
            check(g.at(x, y) == g.at(-x, y), "side symmetry");
            check(g.at(x, y) == g.at(x, -y - 1), "same midline");
            if (x > span) {
              int row = y < 0 ? -1 - y : y;
              boolean mark = switch (ends) {
                case ARROWS -> row <= 2 && x == span + 5 - row;
                case LINES -> row <= 2 && x == span + 3;
                case OFF -> false;
              };
              check((g.at(x, y) != 0) == mark, "marker stroke and two clear columns");
            } else if (y < -1 || y > 0) check(g.at(x, y) == 0, "bar height");
          }
          if (x <= span && g.at(x, 0) != 0) count++;
        }
        if (f == 20) check(g.at(span, 0) != 0, "full width preserved");
        check(count >= last && (f != 0 || count == 0), "recovery fill");
        last = count;
      }
      check(last == span - 10, "full cooldown");
    }
  }
}
