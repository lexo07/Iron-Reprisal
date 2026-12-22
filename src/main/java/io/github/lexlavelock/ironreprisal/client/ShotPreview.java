package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.lexlavelock.ironreprisal.IronReprisal;
import io.github.lexlavelock.ironreprisal.SightOptions;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Local aiming aid inspired by Cortes Combat. It never changes a shot or acquires a target. */
@EventBusSubscriber(modid = IronReprisal.ID, value = Dist.CLIENT)
public final class ShotPreview {
  private static final ShotPreview main = new ShotPreview(InteractionHand.MAIN_HAND);
  private static final ShotPreview off = new ShotPreview(InteractionHand.OFF_HAND);
  private static int alertUntil, checkedAt;
  private static boolean nearby;
  private final InteractionHand hand;
  private final ShotPath path = new ShotPath();
  private Vec3 offset = Vec3.ZERO;
  private float lastTime, visibility;
  private int checkedSpeed = -1;
  private double speedFactor;
  private boolean loaded;

  private ShotPreview(InteractionHand hand) {
    this.hand = hand;
  }

  static void reset() {
    main.clear();
    off.clear();
    checkedAt = -10;
    alertUntil = 0;
    nearby = false;
  }

  private void clear() {
    visibility = lastTime = 0;
    loaded = false;
    checkedSpeed = -1;
    path.clear();
  }

  @SubscribeEvent
  public static void render(RenderLevelStageEvent e) {
    if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
    var game = Minecraft.getInstance();
    LocalPlayer p = game.player;
    if (p == null || game.level == null || game.getCameraEntity() != p || !p.isAlive()
        || p.isSpectator() || game.screen != null || game.options.hideGui
        || game.options.getCameraType().isMirrored() || !SightOptions.shotGuide.get()) {
      reset();
      return;
    }
    boolean bow = p.isUsingItem() && p.getUseItem().getItem() instanceof BowItem;
    float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
    boolean a = main.update(p, e.getCamera(), partial, bow);
    boolean b = off.update(p, e.getCamera(), partial, bow);
    if (!a && !b) return;
    var buffers = game.renderBuffers().bufferSource();
    var lines = buffers.getBuffer(RenderType.lines());
    var pose = e.getPoseStack().last();
    if (a) main.draw(lines, pose, e.getCamera(), p);
    if (b) off.draw(lines, pose, e.getCamera(), p);
    buffers.endBatch(RenderType.lines());
  }

  private boolean update(LocalPlayer p, Camera camera, float partial, boolean drawing) {
    ItemStack weapon = p.getItemInHand(hand);
    boolean bow = drawing && p.getUsedItemHand() == hand;
    boolean crossbow = !drawing && weapon.getItem() instanceof CrossbowItem
        && CrossbowItem.isCharged(weapon);
    if (crossbow && !loaded) alertUntil = p.tickCount + 80;
    loaded = crossbow;
    if (!bow && !crossbow && visibility <= 0) return false;
    float time = p.tickCount + partial;
    float delta = lastTime == 0 ? 0 : Math.clamp(time - lastTime, 0f, 1f);
    lastTime = time;

    boolean active = false;
    if (bow || crossbow) {
      float power = bow ? BowItem.getPowerForTime(p.getTicksUsingItem()) : 1;
      if (power >= .1f && (!bow || p.getAbilities().instabuild || !p.getProjectile(weapon).isEmpty())) {
        if (p.tickCount != checkedSpeed) {
          speedFactor = SocketFlight.factor(weapon);
          checkedSpeed = p.tickCount;
        }
        int fuse = crossbow ? rocketFuse(weapon) : 0;
        float speed = bow ? 3 * power : fuse > 0 ? 1.6f : 3.15f;
        Vec3 start = p.getEyePosition(partial).add(0, fuse > 0 ? -.15 : -.1, 0);
        Vec3 velocity = p.getViewVector(partial).normalize().scale(speed);
        // Only a bow inherits the shooter's motion in vanilla 1.21.1.
        if (bow) {
          Vec3 movement = p.getKnownMovement();
          velocity = velocity.add(movement.x, p.onGround() ? 0 : movement.y, movement.z);
        }
        path.trace(p, start, velocity.scale(speedFactor), fuse);
        active = path.last > 0 && (bow || crossbowVisible(p));
        if (active) offset = muzzle(p, camera, start);
      }
    }
    // On release, the last world-space arc fades in place even if the player turns.
    visibility = Math.clamp(visibility + (active ? delta / 3f : -delta / 4f), 0f, 1f);
    if (visibility == 0 && !active && !loaded) clear();
    return visibility > 0 && path.last > 0 && path.distance > .01;
  }

  private boolean crossbowVisible(LocalPlayer p) {
    if (path.target || p.isShiftKeyDown() || CombatReticle.inCombat(p)) alertUntil = p.tickCount + 80;
    if (p.tickCount < alertUntil) return true;
    if (p.tickCount - checkedAt >= 5) {
      checkedAt = p.tickCount;
      nearby = !p.level().getEntities(p, p.getBoundingBox().inflate(5),
          x -> x instanceof Enemy && x.isAlive() && x.distanceToSqr(p) <= 25).isEmpty();
    }
    return nearby;
  }

  private static int rocketFuse(ItemStack crossbow) {
    var load = crossbow.get(DataComponents.CHARGED_PROJECTILES);
    if (load == null || !load.contains(Items.FIREWORK_ROCKET)) return 0;
    var fireworks = load.getItems().getFirst().get(DataComponents.FIREWORKS);
    // The fuse includes a random 0–11 ticks. Use its midpoint for the burst estimate.
    return 16 + 10 * (fireworks == null ? 0 : fireworks.flightDuration());
  }

  private Vec3 muzzle(LocalPlayer p, Camera camera, Vec3 start) {
    boolean right = (p.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
    if (!Minecraft.getInstance().options.getCameraType().isFirstPerson())
      return new Vec3(camera.getLeftVector()).scale(right ? -.36 : .36).add(0, -.16, 0);
    return camera.getPosition().subtract(start)
        .add(new Vec3(camera.getLookVector()).scale(.62))
        .add(new Vec3(camera.getUpVector()).scale(-.28))
        .add(new Vec3(camera.getLeftVector()).scale(right ? -.34 : .34));
  }

  private void draw(VertexConsumer lines, PoseStack.Pose pose, Camera camera, LocalPlayer p) {
    Vec3 eye = camera.getPosition();
    Vec3 end = path.point(path.last);
    // A centered rear camera puts the entire shot behind the player's head.
    // Preserve its screen position and clear the model only where terrain permits.
    Vec3 towardEye = eye.subtract(end).normalize();
    boolean clear = p.level().clip(new ClipContext(eye, end.add(towardEye.scale(.03)),
        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    boolean behind = clear && camera.isDetached() && p.getBoundingBox().inflate(.12).clip(eye, end).isPresent();
    double depth = behind ? Math.min(1, Math.max(.15, eye.distanceTo(path.point(0)) - .9)
        / (path.distance + eye.distanceTo(path.point(0)) + 1)) : 1;
    double blendLength = Math.min(path.distance * .5, Math.max(3, path.distance * .05));
    Vec3 previous = path.point(0).subtract(eye).add(offset).scale(depth);
    float prev = 0;
    for (int i = 1; i <= path.last; i++) {
      Vec3 a = path.point(i - 1), b = path.point(i);
      // Interpolate the near end to fade in smoothly even on fast, fully drawn shots.
      int steps = i <= 5 ? Math.max(1, (int) Math.ceil(a.distanceTo(b) * 2)) : 1;
      for (int j = 1; j <= steps; j++) {
        Vec3 point = a.lerp(b, (double) j / steps);
        double distance = point.distanceTo(path.point(0));
        float near = (float) Math.min(1, distance / blendLength);
        Vec3 here = point.subtract(eye).add(offset.scale(Math.max(0, 1 - distance / path.distance))).scale(depth);
        segment(lines, pose, previous, here, prev, near * near);
        previous = here;
        prev = near * near;
      }
    }
    if (!path.contact || !clear) return;
    // Keep the lower half of the camera-facing ring above the surface on shallow shots.
    double ringDepth = Math.min(depth, .5);
    double radius = Math.max(.12, path.distance * .015) * ringDepth;
    Vec3 left = new Vec3(camera.getLeftVector()).scale(radius);
    Vec3 up = new Vec3(camera.getUpVector()).scale(radius);
    Vec3 center = end.subtract(eye).scale(ringDepth);
    Vec3 edge = center.add(left);
    for (int i = 1; i <= 12; i++) {
      double angle = i * Math.PI / 6;
      Vec3 next = center.add(left.scale(Math.cos(angle))).add(up.scale(Math.sin(angle)));
      segment(lines, pose, edge, next, 1, 1);
      edge = next;
    }
  }

  private void segment(VertexConsumer out, PoseStack.Pose pose, Vec3 a, Vec3 b,
      float start, float end) {
    Vec3 unit = b.subtract(a).normalize();
    if (unit == Vec3.ZERO) return;
    vertex(out, pose, a, unit, start);
    vertex(out, pose, b, unit, end);
  }

  private void vertex(VertexConsumer out, PoseStack.Pose pose, Vec3 pos, Vec3 n, float k) {
    int alpha = Math.round(CombatReticle.BASE_OPACITY * visibility * k);
    out.addVertex(pose, (float) pos.x, (float) pos.y, (float) pos.z)
        .setColor(alpha << 24 | CombatReticle.WHITE)
        .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
  }
}
