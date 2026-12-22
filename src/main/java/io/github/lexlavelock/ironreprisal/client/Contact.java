package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.lexlavelock.ironreprisal.Impact;
import io.github.lexlavelock.ironreprisal.IronReprisal;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The flash and sparks live on the particle atlas so terrain can occlude them normally. */
@EventBusSubscriber(modid = IronReprisal.ID, value = Dist.CLIENT)
public final class Contact extends ImpactSprite {
  @FunctionalInterface
  public interface Effect {
    boolean spawn(ClientLevel level, Vec3 position, Vec3 direction, int tier);
  }

  private static volatile Effect effect;
  static final int WINDUP = 15;
  private static final int LAST_SPRITE = WINDUP + 11;
  private static SpriteSet atlas;

  static TextureAtlasSprite sprite(int index) {
    return atlas.get(index, LAST_SPRITE);
  }

  /** A client renderer may take over the impact. Return false to use the built-in particles. */
  public static void setEffect(Effect replacement) {
    effect = replacement;
  }

  private static final int HALO = 14, STAR = 0, STREAK = 13, DOT = 12;
  private final int kind;
  private final float size, spin;
  private final Vec3[] path;

  private Contact(
      ClientLevel level,
      Vec3 center,
      Vec3 v,
      int kind,
      int life,
      float size,
      float spin) {
    super(level, center.x, center.y, center.z);
    this.kind = kind;
    this.size = size;
    this.spin = spin;
    lifetime = life;
    xd = v.x;
    yd = v.y;
    zd = v.z;
    setSprite(sprite(kind == STREAK ? DOT : kind));
    quadSize = size;
    hasPhysics = kind == DOT || kind == STREAK;
    path = kind == STREAK ? new Vec3[5] : null;
    if (path != null) path[0] = center;
    gravity = hasPhysics ? .81f : 0;
    friction = kind == STREAK ? .925f : .945f;
    if (hasPhysics) setSize(.015f, .015f);
  }

  @SubscribeEvent
  public static void register(RegisterParticleProvidersEvent event) {
    event.registerSpriteSet(
        Impact.FLARE.get(),
        sprites -> {
          atlas = sprites;
          return (type, level, x, y, z, dx, dy, dz) -> {
              var rng = level.random;
              Vec3 forward = new Vec3(dx, dy, dz);
              int tier = Mth.clamp((int) Math.round(forward.length()), 1, 3);
              forward = forward.normalize();
              Effect selected = effect;
              if (selected != null && selected.spawn(level, new Vec3(x, y, z), forward, tier))
                return null;
              Vec3 lateral = forward.cross(new Vec3(0, 1, 0));
              if (lateral.lengthSqr() < .01) lateral = new Vec3(1, 0, 0);
              lateral = lateral.normalize();
              Vec3 up = lateral.cross(forward).normalize();
              Vec3 origin = new Vec3(x, y, z);
              float scale = .56f + .21f * tier;
              ParticleEngine engine = Minecraft.getInstance().particleEngine;
              engine.add(
                  new Contact(
                      level,
                      origin,
                      Vec3.ZERO,
                      STAR,
                      8,
                      .55f * scale,
                      rng.nextFloat() * Mth.PI));
              int count = 4 + tier * 2;
              for (int i = 0; i < count; i++) {
                double angle = (i + rng.nextDouble() * .84) * Math.PI * 2 / count;
                Vec3 ray =
                    lateral
                        .scale(Math.cos(angle))
                        .add(up.scale(Math.sin(angle) + .32))
                        .add(forward.scale(rng.nextDouble() * .46 - .14));
                double speed = (.12 + rng.nextDouble() * .13) * scale;
                engine.add(
                    new Contact(
                        level,
                        origin,
                        ray.scale(speed),
                        STREAK,
                        7 + rng.nextInt(4),
                        (.004f + rng.nextFloat() * .003f) * scale,
                        0));
                if (i % 3 != 0)
                  engine.add(
                      new Contact(
                          level,
                          origin,
                          ray.scale(speed * .71),
                          DOT,
                          10 + rng.nextInt(4),
                          (.006f + rng.nextFloat() * .007f) * scale,
                          0));
              }
              return new Contact(level, origin, Vec3.ZERO, HALO, 6, .35f * scale, 0);
          };
        });
  }

  @Override public void tick() {
    super.tick();
    if (path == null) return;
    System.arraycopy(path, 0, path, 1, path.length - 1);
    path[0] = new Vec3(x, y, z);
  }

  @Override
  public void render(VertexConsumer vertices, Camera camera, float partial) {
    float t = Mth.clamp((age + partial) / lifetime, 0, 1);
    float left = 1 - t;
    if (kind == HALO) {
      quadSize = size * (.78f + .59f * t);
      setColor(1, .52f, .14f);
      alpha = .53f * left * left;
    } else if (kind == STAR) {
      int frame = Math.min(5, (int) (t * 6));
      oRoll = roll = spin + t * .32f;
      alpha = Math.min(1, left * 6);
      frame(vertices, camera, partial, frame, t, null);
      return;
    } else {
      if (kind == STREAK) trail(vertices, camera, partial, left);
      quadSize = size * (.27f + .73f * left);
      setColor(.75f + .25f * left, .22f + .73f * left, .07f + .69f * left * left);
      alpha = 1 - t * t;
    }
    super.render(vertices, camera, partial);
  }

  // Join the last four physics samples into a tapered, camera-facing ribbon.
  private void trail(VertexConsumer out, Camera camera, float partial, float left) {
    if (path[1] == null) return;
    Vec3 eye = camera.getPosition();
    Vec3 a = path[1].lerp(path[0], partial).subtract(eye);
    for (int i = 1; i < path.length && path[i] != null; i++) {
      Vec3 b = (i + 1 < path.length && path[i + 1] != null
          ? path[i + 1].lerp(path[i], partial) : path[i]).subtract(eye);
      float strength = left * (5 - i) * .25f;
      Vec3 side = b.cross(a).normalize().scale(size * strength);
      Vec3 tail = side.scale(.75);
      point(out, a.subtract(side), strength);
      point(out, b.subtract(tail), strength * .78f);
      point(out, b.add(tail), strength * .78f);
      point(out, a.add(side), strength);
      a = b;
    }
  }

  private void point(VertexConsumer out, Vec3 p, float light) {
    out.addVertex((float) p.x, (float) p.y, (float) p.z)
        .setUv(sprite.getU(.5f), sprite.getV(.5f))
        .setColor(1, .58f + .42f * light, .19f + .81f * light, Math.min(1, light * 2))
        .setLight(0xf000f0);
  }
}
