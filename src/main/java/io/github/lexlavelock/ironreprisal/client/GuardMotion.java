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
      float drop) {
    boolean dual() {
      return !style.equals("single");
    }
  }

  static float lift(String style) {
    return switch (style) {
      case "single" -> .19f;
      case "cross" -> .285f;
      case "shaft" -> .295f;
      case "brace" -> .31f;
      default -> .325f;
    };
  }

  private static float ease(float t) {
    t = Mth.clamp(t, 0, 1);
    return t * t * (3 - 2 * t);
  }

  static Frame sample(
      String style, boolean right, float age, float initial, float released, float hit) {
    float t = GuardTravel.held(age, released) / (lift(style) * 20);
    float out = released < 0 ? 0 : released / GuardTravel.lowering(style);
    float fade = 1 - ease(out);
    float weight = GuardTravel.weight(initial, age, lift(style) * 20, released, style);
    float phase = age * (style.equals("single") ? .118f : .101f);
    float breath = (Mth.sin(phase) + .18f * Mth.sin(phase * 2 + .5f)) * weight;
    float drift = Mth.sin(phase * .69f + .6f) * weight;
    return new Frame(
        style,
        right,
        weight,
        pulse(t, .46f, .98f) * fade * (1 - initial),
        pulse(t - .65f, .34f, 1.17f) * fade * (1 - initial),
        breath,
        drift,
        hit * (initial + (1 - initial) * ease(t * 1.5f)) * fade,
        pulse(out, .43f, 1f) * weight);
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

  // HNS yields both arms before the first guard frame. Keep the rendered ready stance
  // across that handoff, including the brief gap before HNS resumes after button-up.
  private static final class Ready {
    Item item;
    int tick;
    float rx, ry, rz, lx, ly, lz;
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
    last.rx = model.rightArm.xRot;
    last.ry = model.rightArm.yRot;
    last.rz = model.rightArm.zRot;
    last.lx = model.leftArm.xRot;
    last.ly = model.leftArm.yRot;
    last.lz = model.leftArm.zRot;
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
    arm.z += .87f * m.impact;
    arm.xRot += .118f * m.impact;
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
      model.rightArm.setRotation(last.rx, last.ry, last.rz);
      model.leftArm.setRotation(last.lx, last.ly, last.lz);
    }
    float side = m.right ? 1 : -1, f = m.weight;
    float hit = m.impact, arc = m.arc, follow = m.settle;
    float turn =
        side
            * ((m.dual() ? -.07f : -.24f) * f
                - .13f * arc
                - .04f * follow
                + .12f * hit
                + .018f * m.drift);
    if (m.dual()) turn += side * (-.095f * arc + .055f * follow);
    // Keep the player's existing stance. Only the shoulders and wrists take the hit.
    body.yRot += turn;
    arm.z += .9f * hit + side * 5 * Mth.sin(turn);
    support.z += (m.dual() ? .9f * hit : 0) - side * 5 * Mth.sin(turn);
    arm.x += side * 5 * (1 - Mth.cos(turn));
    support.x -= side * 5 * (1 - Mth.cos(turn));
    arm.y += .32f * arc - .32f * follow + .36f * hit;
    support.y += .25f * hit - .2f * follow;
    float pitch = Mth.clamp(look * .105f, -4, 4);
    float y =
        switch (m.style) {
          case "high" -> 1.65f;
          case "shaft" -> 4.1f;
          case "single" -> 3.6f;
          default -> 3.1f;
        };
    float roll =
        switch (m.style) {
          case "single" -> 1.37f;
          case "shaft" -> 1.18f;
          case "high" -> 1.24f;
          case "brace" -> 1.23f;
          default -> 1.17f;
        };
    y += pitch + 1.45f * arc - .72f * follow - .33f * m.breath + 1.22f * hit + 1.7f * m.drop;
    float x = (m.dual() ? -1.0f : -.52f) - 2.15f * arc + .23f * m.drift - .95f * hit;
    if (m.dual()) y += .95f * arc - .45f * follow;
    float z = -9.1f + 2.2f * hit;
    roll += .075f * follow - .27f * arc + .035f * m.breath + .15f * hit;
    aim(arm, f, side * x, y, z, side * roll);
    if (m.dual()) {
      float spread = m.style.equals("shaft") ? 3.8f : m.style.equals("cross") ? 2.1f : 3.1f;
      aim(
          support,
          f,
          side * (x + spread * Mth.sin(roll)),
          y - spread * Mth.cos(roll),
          z,
          side * (-.26f + .12f * arc));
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
