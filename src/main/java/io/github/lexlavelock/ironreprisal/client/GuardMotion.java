package io.github.lexlavelock.ironreprisal.client;

import static io.github.lexlavelock.ironreprisal.client.GuardTravel.pulse;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** One render-time clock for the weapon, its support hand, and the player's weight shift. */
final class GuardMotion {
  record Frame(
      String style,
      boolean right,
      float weight,
      float arc,
      float settle,
      float breath,
      float drift,
      float impact,
      float twist,
      float drop,
      float released) {
    boolean dual() {
      return !style.equals("single");
    }
  }

  static float lift(String style) {
    return switch (style) {
      case "single" -> .14f;
      case "cross" -> .185f;
      case "shaft" -> .195f;
      case "brace" -> .20f;
      default -> .215f;
    };
  }

  private static float ease(float t) {
    t = Mth.clamp(t, 0, 1);
    return t * t * (3 - 2 * t);
  }

  static Frame sample(
      String style, boolean right, float age, float initial, float released, float hit, float twist) {
    float t = GuardTravel.held(age, released) / (lift(style) * 20);
    float out = released < 0 ? 0 : released / GuardTravel.lowering(style);
    float fade = 1 - ease(out);
    float weight = GuardTravel.weight(initial, age, lift(style) * 20, released, style);
    float phase = age * (style.equals("single") ? .118f : .101f);
    float breath = (Mth.sin(phase) + .18f * Mth.sin(phase * 2 + .5f)) * weight;
    float drift = Mth.sin(phase * .69f + .6f) * weight;
    // The incoming blow supplies the impulse even during a late raise. Let a tap
    // keep its first few frames of recoil while the base stance starts lowering.
    float contact = (initial + (1 - initial) * ease(age / 1.1f))
        * (1 - ease((out - .48f) / .52f));
    return new Frame(
        style,
        right,
        weight,
        pulse(t, .46f, .98f) * fade * (1 - initial),
        pulse(t - .65f, .34f, 1.17f) * fade * (1 - initial),
        breath,
        drift,
        hit * contact,
        twist * contact,
        pulse(out, .43f, 1f) * weight,
        released);
  }

  // Roll the wrist independently of the reach vector. Inverse roll first so that changing
  // the blade angle cannot pull the hands apart. Targets are in player model pixels.
  private static void aim(ModelPart arm, float f, float x, float y, float z, float roll) {
    float dx = x - arm.x, dy = y - arm.y, dz = z - arm.z;
    float h = dx * Mth.cos(roll) + dy * Mth.sin(roll);
    float v = dy * Mth.cos(roll) - dx * Mth.sin(roll);
    arm.setRotation(
        Mth.lerp(f, arm.xRot, (float) -Math.atan2(Math.hypot(h, dz), v)),
        Mth.lerp(f, arm.yRot, (float) Math.atan2(-h, -dz)),
        Mth.lerp(f, arm.zRot, roll));
  }

  // Aim from the other shoulder to a point on the moving grip. The local Y
  // axis follows the forearm. The hilt runs along -Z at the wrist, pitched
  // out toward the attacker. Let the palms overlap on short handles.
  private static void support(ModelPart arm, ModelPart off, Frame m, float side) {
    // A fist is four pixels across. Even on a long haft the two palms
    // close around the same section of the handle throughout the lift.
    float spacing = m.style.equals("shaft") ? 1.35f : .85f;
    float angle = brace(m);
    float x = -.34f * side;
    float y = 9.35f - spacing * Mth.sin(angle);
    float z = -.2f + spacing * Mth.cos(angle);
    float c = Mth.cos(arm.xRot), s = Mth.sin(arm.xRot);
    float v = y * c - z * s, d = y * s + z * c;
    c = Mth.cos(arm.yRot);
    s = Mth.sin(arm.yRot);
    float u = x * c + d * s;
    z = d * c - x * s;
    c = Mth.cos(arm.zRot);
    s = Mth.sin(arm.zRot);
    aim(off, m.weight, arm.x + u * c - v * s + .25f * side,
        arm.y + u * s + v * c + .55f, arm.z + z,
        side * (-.45f + .085f * m.arc - .08f * m.twist));
  }

  private static float brace(Frame m) {
    return m.weight * (m.style.equals("cross") ? .365f : .41f) - .138f * m.twist;
  }

  // HnS can draw the player model instead of Punchy's view arms. In that pass the
  // item bone has already been moved into the palm. Turn at that pivot, following
  // the arm's raise and release, so the guard shows the face of the blade.
  static void viewGrip(Frame frame, com.mojang.blaze3d.vertex.PoseStack poses) {
    if (frame == null || frame.dual() || frame.weight <= 0) return;
    poses.mulPose(com.mojang.math.Axis.XP.rotation(-.45f * frame.weight));
    poses.mulPose(com.mojang.math.Axis.YP.rotation((frame.right ? .72f : -.72f) * frame.weight));
  }

  static void grip(Player player, com.mojang.blaze3d.vertex.PoseStack stack, float partial) {
    if (!Hands.posing(player, net.minecraft.world.InteractionHand.MAIN_HAND)) return;
    Frame frame = Hands.weaponFrame(player, partial);
    if (frame == null || !frame.dual()) return;
    if (frame.style.equals("cross") && TwoHandGuard.firstPersonModel(player)) {
      // The HnS item offset is wider in its hand pass. Roll the flat into
      // view around the long axis and keep the handle between the palms.
      float side = frame.right ? 1 : -1;
      stack.translate(-side * .098f * frame.weight, 0, -.082f * frame.weight);
      stack.translate(side * .036f, .55f, 0);
      stack.mulPose(com.mojang.math.Axis.ZP.rotation(-side * .76f * frame.weight));
      stack.translate(-side * .036f, -.55f, 0);
    }
    stack.translate(0, .55f, 0);
    stack.mulPose(com.mojang.math.Axis.XP.rotation(brace(frame)));
    stack.translate(0, -.55f, 0);
  }

  // HNS yields both arms before the first guard frame. Keep the rendered ready stance
  // across that handoff, including the brief gap before HNS resumes after button-up.
  private static final class Ready {
    Item item;
    int tick;
    PartPose right, left;
  }

  private static final WeakHashMap<Player, Ready> ready = new WeakHashMap<>();

  static void remember(Player p, HumanoidModel<?> model) {
    if (p.getMainHandItem().isEmpty() || p.swinging || p.isUsingItem()) {
      ready.remove(p);
      return;
    }
    var last = ready.computeIfAbsent(p, ignored -> new Ready());
    last.item = p.getMainHandItem().getItem();
    last.tick = p.tickCount;
    last.right = model.rightArm.storePose();
    last.left = model.leftArm.storePose();
  }

  // The underlying stance can start walking the instant use ends. Meet the
  // live skeleton before handing it back, including animated shoulder pivots.
  private static void rest(ModelPart arm, PartPose source, float mix, float lift) {
    if (mix >= 1) return;
    arm.setPos(
        Mth.lerp(mix, Mth.lerp(lift, source.x, Math.copySign(5, source.x)), arm.x),
        Mth.lerp(mix, Mth.lerp(lift, source.y, 2), arm.y),
        Mth.lerp(mix, Mth.lerp(lift, source.z, 0), arm.z));
    arm.setRotation(Mth.lerp(mix, source.xRot, arm.xRot),
        Mth.lerp(mix, source.yRot, arm.yRot), Mth.lerp(mix, source.zRot, arm.zRot));
  }

  // Blend the local pose from HumanoidModel.poseBlockingArm. Invert the
  // half-angle on entry so the player's stride still drives the wrist.
  static void shield(HumanoidModel<?> model, boolean right, float weight, boolean lowering) {
    ModelPart arm = right ? model.rightArm : model.leftArm;
    boolean blocking = (right ? model.rightArmPose : model.leftArmPose)
        == HumanoidModel.ArmPose.BLOCK;
    float pitch = -.942478f + Mth.clamp(model.head.xRot, -1.396263f, .436332f);
    if (blocking && weight < 1) {
      float idle = Mth.clamp(2 * (arm.xRot - pitch), -1.45f, 1.45f);
      arm.xRot = Mth.lerp(weight, idle, arm.xRot);
      arm.yRot *= weight;
    } else if (!blocking && lowering) {
      float yaw = (right ? -.523599f : .523599f) + Mth.clamp(model.head.yRot, -.523599f, .523599f);
      arm.xRot = Mth.lerp(weight, arm.xRot, .5f * arm.xRot + pitch);
      arm.yRot = Mth.lerp(weight, arm.yRot, yaw);
    }
  }

  // Classic one-arm guard. Leave the player's other hand and torso alone.
  static Runnable classic(HumanoidModel<?> model, Frame m) {
    ModelPart arm = m.right ? model.rightArm : model.leftArm;
    ModelPart sleeve = model instanceof PlayerModel<?> pm
        ? (m.right ? pm.rightSleeve : pm.leftSleeve) : null;
    PartPose saved = arm.storePose();
    PartPose cuff = sleeve == null ? null : sleeve.storePose();
    float sign = m.right ? 1 : -1;
    arm.xRot = Mth.lerp(m.weight, arm.xRot, -.94248f + arm.xRot * .5f);
    arm.yRot = Mth.lerp(m.weight, arm.yRot, -sign * .52360f);
    arm.z += 1.95f * m.impact;
    arm.xRot += .195f * m.twist;
    if (sleeve != null) sleeve.copyFrom(arm);
    return () -> {
      arm.loadPose(saved);
      if (sleeve != null) sleeve.loadPose(cuff);
    };
  }

  static Runnable body(Player p, HumanoidModel<?> model, Frame m) {
    float look = p.getXRot();
    var body = model.body;
    var arm = m.right ? model.rightArm : model.leftArm;
    var support = m.right ? model.leftArm : model.rightArm;
    ModelPart[] parts =
        model instanceof PlayerModel<?> pm
            ? new ModelPart[] {
              body, arm, support, pm.jacket, pm.rightSleeve, pm.leftSleeve
            }
            : new ModelPart[] {body, arm, support};
    PartPose[] before = new PartPose[parts.length];
    for (int i = 0; i < parts.length; i++) before[i] = parts[i].storePose();
    var last = ready.get(p);
    if (m.dual()
        && last != null
        && last.item == p.getMainHandItem().getItem()
        && p.tickCount - last.tick < 3) {
      last.tick = p.tickCount;
      float meet = ease(m.released / GuardTravel.lowering(m.style));
      rest(model.rightArm, last.right, meet, m.weight);
      rest(model.leftArm, last.left, meet, m.weight);
    }
    float side = m.right ? 1 : -1, f = m.weight;
    float hit = m.impact, twist = m.twist, arc = m.arc, follow = m.settle;
    float turn =
        side
            * ((m.dual() ? -.07f : -.24f) * f
                - .13f * arc
                - .04f * follow
                + .113f * twist
                + .018f * m.drift);
    if (m.dual()) turn += side * (.04f * arc + .04f * follow);
    // Keep the player's existing stance. Only the shoulders and wrists take the hit.
    body.yRot += turn;
    arm.z += 2.15f * hit + side * 5 * Mth.sin(turn);
    support.z += (m.dual() ? 2.15f * hit : 0) - side * 5 * Mth.sin(turn);
    arm.x += side * 5 * (1 - Mth.cos(turn));
    support.x -= side * 5 * (1 - Mth.cos(turn));
    arm.y += .32f * arc - .32f * follow + .43f * hit;
    support.y += .43f * hit - .2f * follow;
    float pitch = Mth.clamp(look * .105f, -4, 4);
    float y =
        switch (m.style) {
          case "high" -> 4.7f;
          case "shaft" -> 5.65f;
          case "single" -> 3.6f;
          case "cross" -> 4.95f;
          default -> 5.15f;
        };
    float roll =
        switch (m.style) {
          case "single" -> 1.37f;
          case "shaft" -> .79f;
          case "high" -> .75f;
          case "brace" -> .79f;
          default -> .72f;
        };
    y += pitch + 1.05f * arc - .87f * follow - .33f * m.breath + 1.55f * hit + 1.7f * m.drop;
    float x = (m.dual() ? -1.05f : -.52f) - (m.dual() ? 1.05f : 2.15f) * arc + .23f * m.drift - .81f * hit;
    if (m.dual()) y += .18f * arc - .20f * follow;
    float z = -9.1f + 3.42f * hit;
    roll += .075f * follow - .27f * arc + .029f * m.breath + .214f * twist;
    if (!m.dual() && TwoHandGuard.firstPersonModel(p)) {
      // At eye height the body pose points the tip back at the camera. Keep
      // the elbow out of view and the wrist just below the line of sight.
      arm.x -= side * 1.25f * f;
      arm.z -= 2 * f;
      x -= 1.6f;
      y += 1.05f;
      z -= 2;
      roll -= .55f;
    } else if (m.style.equals("cross") && TwoHandGuard.firstPersonModel(p)) {
      // From eye height the pommel falls behind the hotbar. Move both shoulders
      // with the target so the grip and edge keep the same angle as the body.
      float lift = 2.15f * f;
      float reach = 1.45f * f;
      arm.y -= lift;
      support.y -= lift;
      arm.z -= reach;
      support.z -= reach;
      y -= lift;
      z -= reach;
    }
    aim(arm, f, side * x, y, z, side * roll);
    if (m.dual()) {
      support(arm, support, m, side);
      // ModelPart pivots sit a pixel inside the palms. Close the shoulders
      // after aiming so the hands wrap the same grip on a rigid player rig.
      float reach = f * (m.style.equals("shaft") ? .65f : .86f);
      arm.x += side * reach;
      support.x -= side * reach;
      support.z -= .42f * f;
    } else {
      support.xRot += .33f * f + .21f * arc - .15f * hit;
      support.zRot += side * (.19f * f + .07f * follow);
    }
    if (model instanceof PlayerModel<?> pm) {
      pm.jacket.copyFrom(body);
      pm.rightSleeve.copyFrom(model.rightArm);
      pm.leftSleeve.copyFrom(model.leftArm);
    }
    return () -> {
      for (int i = 0; i < parts.length; i++) parts[i].loadPose(before[i]);
    };
  }
}
