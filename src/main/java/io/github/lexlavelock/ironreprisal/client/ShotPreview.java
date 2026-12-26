package io.github.lexlavelock.ironreprisal.client;

import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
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
  private static final Matrix4f view = new Matrix4f();
  private static boolean prepared;
  private static Vec3 eye;
  private final Vector4f clip = new Vector4f();
  private final InteractionHand hand;
  private final ShotPath path = new ShotPath();
  private Vec3 offset = Vec3.ZERO;
  private double lastTime;
  private float visibility;
  private int checkedSpeed = -1;
  private double speedFactor;
  private net.minecraft.world.item.Item held;

  private ShotPreview(InteractionHand hand) {
    this.hand = hand;
  }

  static void reset() {
    main.clear();
    off.clear();
    prepared = false;
    eye = null;
  }

  private void clear() {
    visibility = 0;
    lastTime = 0;
    held = null;
    checkedSpeed = -1;
    path.clear();
  }

  @SubscribeEvent
  public static void render(RenderLevelStageEvent e) {
    if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
    var game = Minecraft.getInstance();
    LocalPlayer p = game.player;
    if (p == null || game.level == null || game.getCameraEntity() != p || !p.isAlive()
        || p.isSpectator() || game.screen != null || game.options.hideGui
        || game.options.getCameraType().isMirrored() || !SightOptions.shotGuide.get()) {
      reset();
      return;
    }
    // Sample the real camera after the level pass, independent of translucent terrain and shaders.
    boolean bow = p.isUsingItem() && CombatReticle.bow(p.getUseItem())
        && !(p.getUseItem().getItem() instanceof CrossbowItem)
        && p.getUseItem().getUseAnimation() != net.minecraft.world.item.UseAnim.CROSSBOW;
    float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
    boolean a = main.update(p, e.getCamera(), partial, bow);
    boolean b = off.update(p, e.getCamera(), partial, bow);
    prepared = a || b;
    if (!prepared) return;
    eye = e.getCamera().getPosition();
    view.set(e.getProjectionMatrix()).mul(e.getModelViewMatrix());
  }

  @SubscribeEvent
  public static void overlay(RenderGuiEvent.Pre e) {
    if (!prepared) return;
    prepared = false;
    var p = Minecraft.getInstance().player;
    if (p == null) return;
    main.draw(e.getGuiGraphics(), p);
    off.draw(e.getGuiGraphics(), p);
  }

  private boolean update(LocalPlayer p, Camera camera, float partial, boolean drawing) {
    ItemStack weapon = p.getItemInHand(hand);
    boolean bow = drawing && p.getUsedItemHand() == hand;
    boolean crossbow = !drawing && CombatReticle.bow(weapon) && CrossbowItem.isCharged(weapon);
    if (held != null && (held != weapon.getItem() || drawing && !bow)) clear();
    if (!bow && !crossbow && visibility <= 0) return false;
    held = weapon.getItem();
    double time = p.tickCount + (double) partial;
    float delta = lastTime == 0 ? Math.max(.05f, partial) : (float) Math.clamp(time - lastTime, 0, 1);
    lastTime = time;
    boolean active = false;
    if (bow || crossbow) {
      int ticks = p.getTicksUsingItem();
      float power = bow ? BowItem.getPowerForTime(ticks) : 1;
      if (power >= .1f) {
        if (bow && ticks <= 20) {
          float old = BowItem.getPowerForTime(Math.max(0, ticks - 1));
          power = Math.max(.1f, old + (power - old) * partial);
        }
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
        active = path.last > 0;
        if (active) offset = muzzle(p, camera, start);
      }
    }
    // On release, the last world-space arc fades in place even if the player turns.
    visibility = Math.clamp(visibility + (active ? delta / 3f : -delta / 4f), 0f, 1f);
    if (visibility == 0 && !active) clear();
    return visibility > 0 && path.last > 0 && path.distance > .01;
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

  private boolean visible(LocalPlayer p, Vec3 point) {
    Vec3 near = point.add(eye.subtract(point).normalize().scale(.03));
    return p.level().clip(new ClipContext(eye, near, ClipContext.Block.COLLIDER,
        ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
  }

  // Project the collision point itself, without the cosmetic hand offset. This keeps the opening
  // the same size on a near wall and a distant target and keeps shader bloom off the ink.
  private boolean project(GuiGraphics g, Vec3 relative) {
    view.transform(clip.set((float) relative.x, (float) relative.y, (float) relative.z, 1));
    if (clip.w <= .03f) return false;
    clip.x = (1 + clip.x / clip.w) * .5f * g.guiWidth();
    clip.y = (1 - clip.y / clip.w) * .5f * g.guiHeight();
    return true;
  }

  private void draw(GuiGraphics g, LocalPlayer p) {
    if (visibility <= 0 || path.last == 0 || path.distance <= .01) return;
    Vec3 end = path.point(path.last);
    if (!project(g, end.subtract(eye))) return;
    float cx = clip.x, cy = clip.y;
    int tip = path.last;
    if (!visible(p, end)) {
      // A ledge may conceal the impact. Keep the portion up to the obstruction.
      tip = 0;
      while (tip < path.last && visible(p, path.point(tip + 1))) tip++;
    }
    boolean mark = tip == path.last && path.contact;
    if (tip > 0) drawTail(g, tip, mark);
    if (!mark) return;
    int ix = (int) Math.floor(cx), iy = (int) Math.floor(cy);
    int color = ink(1);
    for (int s = -1; s <= 1; s += 2) {
      for (int t = -1; t <= 1; t += 2) {
        g.fill(ix + 3 * s, iy + 3 * t, ix + 3 * s + 1, iy + 3 * t + 1, color);
        g.fill(ix + 2 * s, iy + 3 * t, ix + 2 * s + 1, iy + 3 * t + 1, color);
        g.fill(ix + 3 * s, iy + 2 * t, ix + 3 * s + 1, iy + 2 * t + 1, color);
      }
    }
  }

  // Work back from the target. The first tick of flight can cover most of the screen
  // as it leaves the hand, even when the hit itself is only a few blocks away.
  private void drawTail(GuiGraphics g, int tip, boolean mark) {
    var out = g.bufferSource().getBuffer(RenderType.gui());
    var matrix = g.pose().last().pose();
    float limit = ShotTail.limit(g.guiHeight());
    float gap = mark ? ShotTail.GAP : 0;
    float x = 0, y = 0, along = 0;
    boolean havePoint = false;
    for (int i = tip; i >= 0 && along < limit; --i) {
      Vec3 point = path.point(i);
      double distance = point.distanceTo(path.point(0));
      Vec3 displayed = point.subtract(eye).add(offset.scale(Math.max(0, 1 - distance / path.distance)));
      if (!project(g, displayed)) break;
      float nx = clip.x, ny = clip.y;
      if (havePoint) {
        float dx = nx - x, dy = ny - y;
        float length = (float) Math.hypot(dx, dy);
        if (length > .01f) {
          float from = Math.max(along, gap), to = Math.min(along + length, limit);
          if (to > from) {
            float ux = dx / length, uy = dy / length;
            float ox = -uy * .39f, oy = ux * .39f;
            float ax = x + ux * (from - along), ay = y + uy * (from - along);
            float bx = x + ux * (to - along), by = y + uy * (to - along);
            int a = ink(ShotTail.opacity(from, limit));
            int b = ink(ShotTail.opacity(to, limit));
            out.addVertex(matrix, ax + ox, ay + oy, 0).setColor(a);
            out.addVertex(matrix, bx + ox, by + oy, 0).setColor(b);
            out.addVertex(matrix, bx - ox, by - oy, 0).setColor(b);
            out.addVertex(matrix, ax - ox, ay - oy, 0).setColor(a);
          }
          along += length;
        }
      }
      x = nx;
      y = ny;
      havePoint = true;
    }
  }

  private int ink(float amount) {
    return Math.round(CombatReticle.BASE_OPACITY * visibility * amount) << 24 | CombatReticle.WHITE;
  }
}
