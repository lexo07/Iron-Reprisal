package io.github.lexlavelock.ironreprisal.client;

/** Build up the glint during anticipation and let it fade as the weapon comes down. */
record WindupFrame(int sprite, float size, float turn, float heat, float opacity) {
  static WindupFrame at(float age, int duration, float depth) {
    float remaining = duration - age;
    // Some attacks connect before the end of their animation. Peak up to two ticks early.
    float lead = Math.min(2f, duration * .22f);
    float lift = smooth(age / (duration - lead));
    float fade = smooth((remaining + 1) / (1 + lead * .55f));
    int frame = remaining <= 0 ? 5 : Math.min(4, (int) (lift * 4.5f));
    // Limit the angle at point-blank range. Continue growing more slowly out to
    // a third-person camera, then let distant fighters shrink with perspective.
    float radius = Math.min(depth * .153f, .29f)
        + Math.clamp((depth - 1.90f) * .048f, 0f, .17f);
    float size = radius * (.87f + .16f * lift) * (.6f + .4f * fade);
    return new WindupFrame(frame, size, .18f + .33f * lift, .48f - .36f * lift, fade);
  }

  private static float smooth(float t) {
    float x = Math.clamp(t, 0f, 1f);
    return x * x * (3 - 2 * x);
  }
}
