package io.github.lexlavelock.ironreprisal.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;

// The first-person rig translates the hand. Retarget that movement to the
// shoulders and torso of a rigid-armed player without stretching model parts.
final class BashBody {
  private static float field(float[] a, float[] b, float t, int i) {
    return Mth.lerp(t, a[i], b[i]);
  }

  static Runnable apply(HumanoidModel<?> model, boolean right, boolean tower, float age) {
    var body = model.body;
    var arm = right ? model.rightArm : model.leftArm;
    var back = right ? model.leftArm : model.rightArm;
    ModelPart[] parts =
        model instanceof PlayerModel<?> pm
            ? new ModelPart[] {
              body, arm, back, model.head, model.hat, pm.leftSleeve, pm.rightSleeve, pm.jacket
            }
            : new ModelPart[] {body, arm, back, model.head, model.hat};
    PartPose[] original = new PartPose[parts.length];
    for (int k = 0; k < parts.length; k++) original[k] = parts[k].storePose();

    float[][] keys = tower ? BashTracks.TOWER : BashTracks.STANDARD;
    float frame = Mth.clamp(age * 3, 0, keys.length - 1);
    int i = Math.min((int) frame, keys.length - 2);
    float t = frame - i;
    float[] a = keys[i], b = keys[i + 1];
    float x = field(a, b, t, 0), y = field(a, b, t, 1), z = field(a, b, t, 2);
    float roll = field(a, b, t, 3), grip = field(a, b, t, 4);
    float side = right ? 1 : -1;
    float end = (keys.length - 1) / 3f;
    float fade = Mth.clamp((end - age) / (end - (tower ? 9.2f : 7.2f)), 0, 1);
    float weight = fade * fade * (3 - 2 * fade);
    float drive = (-z - 1) / (tower ? 8.4f : 8);
    float rise = (y + 5) / (tower ? 4.35f : 5.1f);
    float twist = -side * (tower ? .55f : .47f) * drive;
    float lean = (tower ? .225f : .195f) * drive;
    float shift = -lean * 11.5f;
    float headPitch = Mth.clamp(model.head.xRot, -.52f, .52f);
    float headYaw = Mth.clamp(model.head.yRot, -.45f, .45f);

    // Pivot about the waist. Keep head tracking and both feet free.
    body.yRot += weight * twist;
    body.xRot += weight * lean;
    body.z += weight * shift;
    model.head.z += weight * shift;
    model.hat.z += weight * shift;
    float c = Mth.cos(twist), s = Mth.sin(twist);
    arm.x += weight * side * 5 * (1 - c);
    back.x -= weight * side * 5 * (1 - c);
    arm.z += weight * (shift + side * 5 * s - .85f * Math.max(0, drive));
    back.z += weight * (shift - side * 5 * s);
    arm.y += weight * (-.35f * rise);
    arm.xRot =
        Mth.lerp(weight, arm.xRot, -.96f - .42f * drive - .16f * rise - .014f * grip + headPitch);
    arm.yRot = Mth.lerp(weight, arm.yRot, headYaw - side * (.52f - .19f * drive + .045f * (x - 4)));
    arm.zRot = Mth.lerp(weight, arm.zRot, side * (.055f + roll * .014f - .045f * drive));
    back.xRot += weight * .26f * drive;
    back.zRot -= weight * side * .13f * drive;
    if (model instanceof PlayerModel<?> pm) {
      pm.rightSleeve.copyFrom(model.rightArm);
      pm.leftSleeve.copyFrom(model.leftArm);
      pm.jacket.copyFrom(body);
    }
    return () -> {
      for (int k = 0; k < parts.length; k++) parts[k].loadPose(original[k]);
    };
  }
}
