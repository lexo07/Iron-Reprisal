package io.github.lexlavelock.ironreprisal.client;

import io.github.lexlavelock.ironreprisal.BarEnds;

/** All distances are GUI pixels from the same central texel. No scaled sprites or outlines. */
final class BladeSight {
  @FunctionalInterface
  interface Ink {
    void fill(int x0, int y0, int x1, int y1, int argb);
  }

  private BladeSight() {}

  private static int tint(int rgb, float opacity) {
    return (rgb & 0xffffff) | Math.clamp(Math.round(opacity), 0, 255) << 24;
  }

  private static void pair(Ink g, int x, int y, int start, int end, int color) {
    if (start >= end || (color >>> 24) == 0) return;
    g.fill(x - end + 1, y, x - start + 1, y + 1, color);
    g.fill(x + start, y, x + end, y + 1, color);
  }

  // The points come together around an open sight. A hit knocks them apart.
  static void center(Ink g, int x, int y, int ink, float focus, boolean aimed, float impact) {
    if (impact > 0) {
      int d = 3 + Math.round(impact * 2);
      g.fill(x, y, x + 1, y + 1, ink);
      for (int side = -1; side <= 1; side += 2) {
        pair(g, x, y + side * (d - 1), d - 1, d, ink);
        pair(g, x, y + side * d, d, d + 1, ink);
      }
      return;
    }
    // A quick attack may already connect on the first tick in range. Close the
    // diamond immediately and let just its shoulders settle over the next frames.
    int shoulder = 5 - Math.round(2 * focus);
    int d = aimed ? 3 : Math.max(4, shoulder);
    pair(g, x, y, d, shoulder + 4, ink);
    for (int side = -1; side <= 1; side += 2) {
      pair(g, x, y + side, d - 1, d, ink);
      pair(g, x, y + side * 2, d - 2, d - 1, ink);
      if (aimed) g.fill(x, y + side * 3, x + 1, y + side * 3 + 1, ink);
    }
  }

  // Keep two clear columns between a full bar and its fixed range mark.
  // Only the bars contract. The marks keep their positions through recovery.
  static void range(Ink g, int x, int y, int span, int rgb, float strength, float ready,
      float pulse, BarEnds ends) {
    if (span < 20 || strength <= 0) return;
    int edge = tint(rgb, 75 * strength * pulse);
    int mark = span + 3;
    switch (ends) {
      case ARROWS -> {
        int tip = tint(rgb, 58 * strength * pulse);
        for (int side = -1; side <= 1; side += 2) {
          int row = side < 0 ? y - 1 : y;
          pair(g, x, row, mark + 2, mark + 3, edge);
          pair(g, x, row + side, mark + 1, mark + 2, edge);
          pair(g, x, row + 2 * side, mark, mark + 1, tip);
        }
      }
      case LINES -> {
        g.fill(x - mark, y - 3, x - mark + 1, y + 3, edge);
        g.fill(x + mark, y - 3, x + mark + 1, y + 3, edge);
      }
      case OFF -> {}
    }

    int start = 11, length = span - start + 1;
    int filled = Math.round(Math.clamp(ready, 0f, 1f) * length);
    if (filled <= 0) return;
    int sections = Math.min(16, length);
    for (int s = 0; s < sections; s++) {
      int a = length * s / sections;
      if (a >= filled) break;
      int b = Math.min(filled, length * (s + 1) / sections);
      float u = s / (float) (sections - 1);
      int color = tint(rgb, (16 + 59 * u * u * (3 - 2 * u)) * strength);
      g.fill(x - start - b + 1, y - 1, x - start - a + 1, y + 1, color);
      g.fill(x + start + a, y - 1, x + start + b, y + 1, color);
    }
  }
}
