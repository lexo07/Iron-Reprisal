package io.github.lexlavelock.ironreprisal.client;

/**
 * Blockbench samples at 60 Hz. Positive depth yields toward the player.
 * Wrist rotation trails the handle. Each limb blends with the underlying
 * model, so a skeleton and an illager can resume different attack poses.
 */
final class GuardKeys {
  private GuardKeys() {}

  private static final float[] CATCH = {
    0, .086f, .3024f, .558f, .7843f, .957f, 1, .9919f, .926f,
    .8645f, .784f, .6923f, .597f, .506f, .4141f, .3161f, .2198f, .1328f,
    .063f, .0028f, -.0361f, -.0615f, -.081f, -.0983f, -.09f, -.0791f, -.0624f,
    -.0445f, -.03f, -.0197f, -.0112f, -.0047f, 0,
  };

  private static final float[] CATCH_ROLL = {
    0, .01f, .12f, .2891f, .5225f, .7547f, .92f, 1, 1,
    .9461f, .8658f, .7686f, .6639f, .5612f, .47f, .3852f, .2983f, .2134f,
    .1347f, .0665f, .013f, -.0295f, -.0532f, -.0637f, -.0664f, -.067f, -.0646f,
    -.0566f, -.0451f, -.0317f, -.0185f, -.0073f, 0,
  };

  private static final float[] PUSH = {
    0, .06f, .1709f, .255f, .2496f, .1f, -.1022f, -.3798f, -.6571f,
    -.858f, -.9962f, -1, -.9988f, -.9687f, -.882f, -.8156f, -.728f, -.6274f,
    -.5218f, -.4192f, -.3276f, -.255f, -.1688f, -.1126f, -.0731f, -.037f, -.0021f,
    .0251f, .0442f, .055f, .0509f, .0321f, .016f, .0084f, .0033f, 0,
  };

  private static final float[] PUSH_ROLL = {
    0, .0656f, .1511f, .18f, .127f, .0174f, -.15f, -.2751f, -.4381f,
    -.6156f, -.7841f, -.92f, -1, -1, -.9706f, -.8858f, -.7819f, -.68f,
    -.5885f, -.4778f, -.3588f, -.2422f, -.139f, -.06f, -.0063f, .0304f, .0538f,
    .0674f, .075f, .08f, .0785f, .0667f, .0488f, .0289f, .0113f, 0,
  };

  private static final float[] NOD = {
    0, 0, 0, .0282f, .0876f, .1685f, .2658f, .3743f, .4794f,
    .6038f, .731f, .8444f, .9275f, .9906f, 1, .9981f, .9989f, .9958f,
    .9899f, .9821f, .9735f, .9652f, .9565f, .9467f, .936f, .9251f, .9142f,
    .904f, .8992f, .9013f, .8906f, .8475f, .7915f, .7165f, .6301f, .5396f,
    .4526f, .3766f, .2946f, .2147f, .1413f, .0789f, .032f, 0, 0,
    0,
  };

  private static final float[] TURN = {
    0, -.0006f, -.0086f, -.0667f, -.1685f, -.3083f, -.4565f, -.5833f, -.6665f,
    -.7443f, -.8137f, -.8721f, -.9167f, -.9638f, -.9777f, -.95f, -.9184f, -.8756f,
    -.8223f, -.7596f, -.6885f, -.61f, -.5171f, -.4078f, -.29f, -.1719f, -.0614f,
    .0333f, .1511f, .2517f, .3347f, .4f, .4363f, .4681f, .4921f, .5048f,
    .503f, .4833f, .4225f, .326f, .2159f, .1143f, .0433f, -.0021f, -.0035f,
    0,
  };

  private static final float[] TILT = {
    0, -.0014f, .0014f, .0385f, .0995f, .1821f, .2794f, .3846f, .4828f,
    .597f, .713f, .8168f, .8942f, .9623f, .9833f, .9808f, .9723f, .9551f,
    .9321f, .906f, .8796f, .8558f, .8329f, .8084f, .7837f, .76f, .7387f,
    .7212f, .7092f, .7082f, .7016f, .6731f, .6367f, .5897f, .5355f, .4771f,
    .4181f, .3615f, .2905f, .213f, .137f, .071f, .0231f, -.0088f, -.0057f,
    0,
  };

  private static final float[] WEAPON = {
    0, 0, .0708f, .1678f, .3023f, .452f, .5946f, .708f, .8094f,
    .8872f, .9444f, .9842f, 1, .9927f, .9761f, .9641f, .9605f, .9567f,
    .9528f, .9493f, .9462f, .9441f, .9435f, .9435f, .9441f, .9449f, .9458f,
    .9465f, .9469f, .9468f, .9459f, .9441f, .9528f, .9563f, .8969f, .8234f,
    .7216f, .6041f, .4834f, .3722f, .2832f, .1852f, .1099f, .0534f, .0118f,
    0,
  };

  private static final float[] FREE = {
    0, 0, 0, .0109f, .0808f, .179f, .2926f, .4087f, .5143f,
    .5989f, .6882f, .7763f, .8571f, .9245f, .9726f, .9965f, 1, .9903f,
    .9742f, .9587f, .9507f, .9502f, .9503f, .9509f, .9518f, .9528f, .9537f,
    .9544f, .9547f, .9542f, .953f, .9507f, .9501f, .9517f, .9372f, .8884f,
    .812f, .7077f, .5903f, .4742f, .3741f, .2654f, .1637f, .0774f, .0156f,
    0,
  };

  private static float value(float[] keys, float frame) {
    if (frame <= 0 || frame >= keys.length - 1) return 0;
    int i = (int) frame;
    return keys[i] + (keys[i + 1] - keys[i]) * (frame - i);
  }

  static float hit(float ticks, float parry, boolean roll) {
    if (parry == 0) return value(roll ? CATCH_ROLL : CATCH, ticks * 3);
    float push = value(roll ? PUSH_ROLL : PUSH, ticks * 3);
    return push < 0 ? push * parry : push;
  }

  // Keep the fall and rise at their original speed on long stuns. Only the
  // quiet part between them grows. A short effect still gets its full exit.
  static float staggerFrame(float total, float remaining) {
    if (total <= 0) return 45;
    float t = Math.clamp(total - remaining, 0, total);
    if (total <= 15) return t * 45 / total;
    if (t < 5) return t * 3;
    if (total - t < 5) return 45 - (total - t) * 3;
    return 15 + 15 * (t - 5) / (total - 10);
  }

  static float head(float frame) { return value(NOD, frame); }
  static float turn(float frame) { return value(TURN, frame); }
  static float tilt(float frame) { return value(TILT, frame); }
  static float arm(float frame, boolean weapon) { return value(weapon ? WEAPON : FREE, frame); }
}
