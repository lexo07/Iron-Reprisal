package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.lexlavelock.ironreprisal.Impact;
import io.github.lexlavelock.ironreprisal.IronReprisal;
import io.github.lexlavelock.ironreprisal.SightOptions;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** A hot chip at the point of contact. Temper's trail follows the actual flight between ticks. */
@EventBusSubscriber(modid = IronReprisal.ID, value = Dist.CLIENT)
public final class Contact extends ImpactSprite {
  @FunctionalInterface
  public interface Effect {
    boolean spawn(ClientLevel level, Vec3 position, Vec3 direction, int tier);
  }

  private static volatile Effect effect;
  private static final int CINDER = 0;
  static final int WINDUP = 1;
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

  private final float radius;
  private final SparkTrail trail;
  private boolean canSkip;

  private Contact(ClientLevel level, Vec3 center, Vec3 velocity, float radius, int life,
      int samples, boolean canSkip) {
    super(level, center.x, center.y, center.z);
    this.radius = radius;
    this.canSkip = canSkip;
    lifetime = life;
    xd = velocity.x;
    yd = velocity.y;
    zd = velocity.z;
    setSprite(sprite(CINDER));
    trail = samples > 0 ? new SparkTrail(center, radius, sprite, samples, false) : null;
    hasPhysics = true;
    setSize(.009f, .009f);
    gravity = .51f;
    friction = trail != null ? .925f : .945f;
  }

  @SubscribeEvent
  public static void register(RegisterParticleProvidersEvent event) {
    event.registerSpriteSet(Impact.FLARE.get(), sprites -> {
      atlas = sprites;
      return (type, level, x, y, z, dx, dy, dz) -> {
        if (!SightOptions.sparks.get()) return null;
        Vec3 axis = new Vec3(dx, dy, dz);
        int tier = Mth.clamp((int)Math.round(axis.length()), 1, 3);
        Vec3 normal = axis.lengthSqr() < .0001 ? new Vec3(0, 0, 1) : axis.normalize();
        Vec3 point = new Vec3(x, y, z);
        Effect selected = effect;
        if (selected != null && selected.spawn(level, point, normal, tier)) return null;
        return scatter(level, point, normal, StrikeBurst.of(tier));
      };
    });
  }

  private static Contact scatter(ClientLevel level, Vec3 point, Vec3 normal, StrikeBurst burst) {
    Minecraft game = Minecraft.getInstance();
    ParticleStatus detail = game.options.particles().get();
    var rng = level.random;
    Vec3 side = Math.abs(normal.y) > .98 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
    Vec3 across = normal.cross(side).normalize();
    Vec3 up = across.cross(normal);
    double slope = (.45 + rng.nextDouble() * .47) * (rng.nextBoolean() ? 1 : -1);
    // Aim the first, heavier chip upward, then spray along the opposing edge.
    if (slope < 0) slope += Math.PI;
    int count = switch (detail) {
      case MINIMAL -> 1;
      case DECREASED -> burst.heavy + 1;
      default -> burst.count;
    };
    Contact first = null;
    for (int i = 0; i < count; i++) {
      double angle = slope + burst.angle(i, rng.nextDouble());
      double speed = burst.speed(i, rng.nextDouble());
      // Give the spray depth from the side. Keep the nearest filings
      // clear of the eye, even when the guard faces straight up or down.
      double depth = i == 0 ? .23 + rng.nextDouble() * .29 : rng.nextDouble() * .95 - .35;
      Vec3 ray = across.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)))
          .add(normal.scale(depth));
      Vec3 velocity = ray.scale(speed).add(0, .018 + .018 * rng.nextDouble(), 0);
      int life = burst.life + rng.nextInt(3);
      boolean skip = i == 1 || i == 3;
      Contact spark = new Contact(level, point, velocity, burst.width(i, rng.nextFloat()),
          skip ? life + 2 : life, burst.trailTicks, skip);
      // The particle queue renders once before its first tick. Give that
      // frame a real segment, including the collision check at the origin.
      spark.tick();
      if (first == null) first = spark;
      else game.particleEngine.add(spark);
      if (detail == ParticleStatus.ALL && (i & 1) == 0) {
        // A separate short fragment. It doesn't drag a second line behind it.
        Vec3 fragment = velocity.scale(.53).add(0, rng.nextDouble() * .036, 0);
        game.particleEngine.add(new Contact(level, point, fragment, .004f + rng.nextFloat() * .003f,
            life + 1, 0, false));
      }
    }
    return first;
  }

  // Let the lower filings skip once on a solid surface, as they do on Temper's anvil.
  @Override public void move(double dx, double dy, double dz) {
    if (!canSkip || dy >= 0) {
      super.move(dx, dy, dz);
      if (onGround) lifetime = Math.min(lifetime, age + 2);
      return;
    }
    Vec3 delta = Entity.collideBoundingBox(null, new Vec3(dx, dy, dz), getBoundingBox(), level, List.of());
    setBoundingBox(getBoundingBox().move(delta));
    setLocationFromBoundingbox();
    if (dx != delta.x) xd = 0;
    if (dz != delta.z) zd = 0;
    if (delta.y > dy + 1e-6) {
      canSkip = false;
      yd = Math.min(.058, -dy * .47);
      xd *= .66;
      zd *= .66;
      lifetime = Math.min(lifetime, age + 4);
    }
  }

  @Override public void tick() {
    super.tick();
    if (trail != null) trail.sample(x, y, z);
  }

  @Override public void render(VertexConsumer vertices, Camera camera, float partial) {
    float t = Mth.clamp((age + partial) / lifetime, 0, 1);
    float left = 1 - t;
    if (trail != null) {
      trail.render(vertices, camera, partial, left);
      return;
    }
    quadSize = radius * (.27f + .73f * left);
    setColor(.75f + .25f * left, .22f + .73f * left, .07f + .69f * left * left);
    alpha = 1 - t * t;
    super.render(vertices, camera, partial);
  }
}
