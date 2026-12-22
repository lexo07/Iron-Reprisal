package io.github.lexlavelock.ironreprisal.client;

/** The physical cone stays independent of screen resolution and the visual weapon profile. */
public record SwingGuide(double reach, double horizontal, double vertical,
    float ready, boolean charging, boolean target, double displayAngle) {
  public SwingGuide(double reach, double horizontal, double vertical,
      float ready, boolean charging, boolean target) {
    this(reach, horizontal, vertical, ready, charging, target, horizontal);
  }

  public int span(int width, int height, double fov, double size) {
    // Perspective projection with a soft limit for large cones. Use a reciprocal to avoid
    // unstable tangent values near 90 degrees. Never move either end under the center sprite.
    double angle = Math.toRadians(Math.clamp(displayAngle, 0, 89));
    double f = Math.tan(Math.toRadians(Math.clamp(fov, 1, 179) * .5));
    double projected = size * height * Math.sin(angle)
        / (f * (2 * Math.cos(angle) + Math.sin(angle)));
    int limit = Math.max(1, Math.round(width * .42f));
    return Math.clamp(Math.round(projected), Math.min(42, limit), limit);
  }

  public static double profile(double degrees, double reach, double nominal) {
    return Math.toDegrees(Math.atan2(Math.tan(Math.toRadians(degrees)) * reach, nominal));
  }

  public static boolean windowClosed(Iterable<String> fired) {
    for (String key : fired) if (key.startsWith("attack_window_end")) return true;
    return false;
  }

  public static float windowEnd(java.util.SortedMap<Float, String> timeline) {
    if (timeline != null) {
      for (var frame : timeline.entrySet())
        if (frame.getValue().startsWith("attack_window_end")) return frame.getKey();
    }
    // HnS closes unmarked attacks after three animation ticks.
    return .15f;
  }

  public boolean inside(double side, double height, double forward) {
    if (forward <= 0 || side * side + height * height + forward * forward > reach * reach)
      return false;
    double x = side / (forward * Math.tan(Math.toRadians(horizontal)));
    double y = height / (forward * Math.tan(Math.toRadians(vertical)));
    return x * x + y * y <= 1;
  }

  SwingGuide focused(boolean value) {
    return new SwingGuide(reach, horizontal, vertical, ready, charging, value, displayAngle);
  }
}
