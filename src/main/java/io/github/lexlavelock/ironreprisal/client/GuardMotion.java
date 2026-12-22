package io.github.lexlavelock.ironreprisal.client;

import io.github.lexlavelock.ironreprisal.GuardNetwork.Cue;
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

  private static float pulse(float t, float peak, float end) {
    return t < peak ? ease(t / peak) : 1 - ease((t - peak) / (end - peak));
  }

  static Frame sample(
      String style, boolean right, float age, float released, float sinceHit, Cue cue) {
    float t = age / (lift(style) * 20);
    float out = released < 0 ? 0 : released / (style.equals("single") ? 4.6f : 5.5f);
    float fade = 1 - ease(out);
    float weight = ease(t) * fade;
    float phase = age * (style.equals("single") ? .118f : .101f);
    float breath = (Mth.sin(phase) + .18f * Mth.sin(phase * 2 + .5f)) * weight;
    float drift = Mth.sin(phase * .69f + .6f) * weight;
    // Positive motion yields to the blow. A parry catches it, then drives it away.
    float hit =
        switch (cue) {
          case PERFECT, PARRY ->
              .27f * pulse(sinceHit, 1.05f, 2.3f)
                  - (cue == Cue.PERFECT ? 1f : .78f) * pulse(sinceHit - 1.05f, 2.45f, 8.6f)
                  + .09f * pulse(sinceHit - 7, 1.9f, 4.5f);
          default -> pulse(sinceHit, 2.05f, 7.2f) - .14f * pulse(sinceHit - 5.5f, 2.3f, 5.2f);
        };
    return new Frame(
        style,
        right,
        weight,
        pulse(t, .46f, .98f) * fade,
        pulse(t - .65f, .34f, 1.17f) * fade,
        breath,
        drift,
        hit * ease(t * 1.5f) * fade,
        pulse(out, .43f, 1f) * ease(t));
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

  static Runnable body(Player p, HumanoidModel<?> model, Frame m) {
    float look = p.getXRot();
    var body = model.body;
    var arm = m.right ? model.rightArm : model.leftArm;
    var support = m.right ? model.leftArm : model.rightArm;
    ModelPart[] parts =
        model instanceof PlayerModel<?> pm
            ? new ModelPart[] {
              body, arm, support, model.head, model.hat, pm.jacket, pm.rightSleeve, pm.leftSleeve
            }
            : new ModelPart[] {body, arm, support, model.head, model.hat};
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
    float lean = .096f * f + .045f * follow - .205f * hit + .014f * m.breath;
    if (m.dual()) {
      turn += side * (-.095f * arc + .055f * follow);
      lean += .09f * arc - .04f * follow + .06f * m.drop;
    }
    float shift = -10 * lean;
    body.yRot += turn;
    body.xRot += lean;
    body.z += shift;
    model.head.z += shift;
    model.hat.z += shift;
    arm.z += shift + .9f * hit + side * 5 * Mth.sin(turn);
    support.z += shift + (m.dual() ? .9f * hit : 0) - side * 5 * Mth.sin(turn);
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
    float z = shift - 9.1f + 2.2f * hit;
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
