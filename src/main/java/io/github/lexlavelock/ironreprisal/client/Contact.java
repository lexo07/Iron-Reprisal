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
  static final int WINDUP = 7;
  private static final int LAST_SPRITE = WINDUP + 6;
  private static SpriteSet atlas;

  static TextureAtlasSprite dazed() { return sprite(LAST_SPRITE); }

  static TextureAtlasSprite sprite(int index) {
    return atlas.get(index, LAST_SPRITE);
  }

  /** A client renderer may take over the impact. Return false to use the built-in particles. */
  public static void setEffect(Effect replacement) {
    effect = replacement;
  }

  private static final int STAR = 0, STREAK = -1, DOT = 6;
  private final int kind;
  private final float size, spin;
  private final SparkTrail trail;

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
    trail = kind == STREAK ? new SparkTrail(center, size, sprite, 4, false) : null;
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
              return new Contact(level, origin, Vec3.ZERO, STAR, 8, .55f * scale, rng.nextFloat() * Mth.PI);
          };
        });
  }

  @Override public void tick() {
    super.tick();
    if (trail != null) trail.sample(x, y, z);
  }

  @Override
  public void render(VertexConsumer vertices, Camera camera, float partial) {
    float t = Mth.clamp((age + partial) / lifetime, 0, 1);
    float left = 1 - t;
    if (kind == STAR) {
      int frame = Math.min(5, (int) (t * 6));
      oRoll = roll = spin + t * .32f;
      alpha = Math.min(1, left * 6);
      frame(vertices, camera, partial, frame, t, null);
      return;
    } else {
      if (trail != null) {
        trail.render(vertices, camera, partial, left);
        return;
      }
      quadSize = size * (.27f + .73f * left);
      setColor(.75f + .25f * left, .22f + .73f * left, .07f + .69f * left * left);
      alpha = 1 - t * t;
    }
    super.render(vertices, camera, partial);
  }
}
