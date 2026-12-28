package io.github.lexlavelock.ironreprisal.client;

/**
 * Handle travel and wrist rotation sampled at 60 Hz in Blockbench. Positive depth
 * moves toward the wielder. A perfect catch reverses the grip ahead of the edge.
 * Both cameras read these tracks from the same contact, independently of the draw.
 */
final class BladeImpact {
  private BladeImpact() {}

  private static final float[] BLOCK = {
    0, .22f, .5f, .6925f, .86f, .9281f, .94f, .9319f, .85f,
    .787f, .7037f, .6087f, .5107f, .4183f, .34f, .2616f, .1908f, .1282f,
    .0744f, .03f, -.0104f, -.0353f, -.0489f, -.055f, -.0521f, -.0404f, -.0248f,
    -.0097f, 0,
  };

  private static final float[] BLOCK_ROLL = {
    0, .036f, .1653f, .34f, .4788f, .6283f, .74f, .8131f, .8f,
    .7655f, .7126f, .6478f, .5781f, .51f, .4396f, .3624f, .2844f, .2116f,
    .15f, .0884f, .0381f, -.0012f, -.03f, -.0478f, -.0467f, -.04f, -.0289f,
    -.0122f, 0,
  };

  private static final float[] PARRY = {
    0, .325f, .683f, .8542f, .98f, .975f, .9291f, .81f, .6865f,
    .5259f, .3599f, .22f, .1092f, .0124f, -.0656f, -.12f, -.1452f, -.1313f,
    -.108f, -.0928f, -.0716f, -.0484f, -.0272f, -.012f, -.0013f, 0, 0,
  };

  private static final float[] PARRY_ROLL = {
    0, .065f, .3116f, .593f, .7941f, .936f, .99f, .9807f, .883f,
    .7813f, .643f, .4902f, .3451f, .23f, .102f, .0159f, -.045f, -.0826f,
    -.095f, -.094f, -.0833f, -.0624f, -.0393f, -.022f, -.0101f, -.0039f, 0,
  };

  private static final float[] PERFECT = {
    0, .23f, .468f, .563f, .54f, .412f, .1267f, -.22f, -.5599f,
    -.84f, -.9589f, -.993f, -.9994f, -.935f, -.858f, -.7541f, -.6374f, -.522f,
    -.426f, -.3209f, -.2171f, -.1247f, -.054f, .01f, .0327f, .042f, .0443f,
    .0371f, .0264f, .018f, .0109f, .0044f, 0,
  };

  private static final float[] PERFECT_ROLL = {
    0, .05f, .2296f, .42f, .5168f, .556f, .465f, .2399f, -.053f,
    -.3848f, -.687f, -.8684f, -.968f, -.9987f, -.947f, -.8783f, -.7821f, -.6737f,
    -.568f, -.4619f, -.3496f, -.2428f, -.153f, -.0818f, -.0234f, .0214f, .052f,
    .0631f, .0494f, .034f, .0226f, .0094f, 0,
  };

  static float sample(float ticks, float parry, float carry, boolean roll) {
    float[] keys = parry == 1 ? (roll ? PERFECT_ROLL : PERFECT)
        : parry > 0 ? (roll ? PARRY_ROLL : PARRY) : (roll ? BLOCK_ROLL : BLOCK);
    float frame = Math.max(0, ticks * 3);
    if (frame >= keys.length - 1) return 0;
    int i = (int) frame;
    float value = Math.fma(keys[i + 1] - keys[i], frame - i, keys[i]);
    // Pick up a second blow from the current position without stacking impulses.
    // Keep the full first accent even if the last parry was still extended.
    if (carry == 0 || frame >= 6) return value;
    float t = frame / 6;
    return value + carry * (1 - Math.abs(value)) * (1 - t * t * (3 - 2 * t));
  }
}
