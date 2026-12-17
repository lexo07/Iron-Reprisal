package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.lexlavelock.ironreprisal.Impact;
import io.github.lexlavelock.ironreprisal.IronReprisal;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The flash and sparks live on the particle atlas so terrain can occlude them normally. */
@EventBusSubscriber(modid = IronReprisal.ID, value = Dist.CLIENT)
public final class Contact extends TextureSheetParticle {
  @FunctionalInterface
  public interface Effect {
    boolean spawn(ClientLevel level, Vec3 position, Vec3 direction, int tier);
  }

  private static volatile Effect effect;

  /** A client renderer may take over the impact. Return false to use the built-in particles. */
  public static void setEffect(Effect replacement) {
    effect = replacement;
  }

  private static final int HALO = 0, STAR = 1, STREAK = 2, DOT = 3;
  private final int kind;
  private final float size, spin;

  private Contact(
      ClientLevel level,
      SpriteSet atlas,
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
    setSprite(atlas.get(kind, 3));
    quadSize = size;
    hasPhysics = kind >= STREAK;
    gravity = kind >= STREAK ? .26f : 0;
    friction = kind == STREAK ? .87f : .945f;
  }

  @SubscribeEvent
  public static void register(RegisterParticleProvidersEvent event) {
    event.registerSpriteSet(
        Impact.FLARE.get(),
        sprites ->
            (type, level, x, y, z, dx, dy, dz) -> {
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
                      sprites,
                      origin,
                      Vec3.ZERO,
                      STAR,
                      4 + tier,
                      .25f * scale,
                      rng.nextFloat() * 1.8f));
              int count = 3 + tier * 3;
              for (int i = 0; i < count; i++) {
                double angle = (i + rng.nextDouble() * .84) * Math.PI * 2 / count;
                Vec3 ray =
                    lateral
                        .scale(Math.cos(angle))
                        .add(up.scale(Math.sin(angle) + .13))
                        .add(forward.scale(rng.nextDouble() * .46 - .14));
                double speed = (.052 + rng.nextDouble() * .084) * scale;
                engine.add(
                    new Contact(
                        level,
                        sprites,
                        origin,
                        ray.scale(speed),
                        STREAK,
                        6 + rng.nextInt(4),
                        (.068f + rng.nextFloat() * .064f) * scale,
                        0));
                if ((i & 1) == 0)
                  engine.add(
                      new Contact(
                          level,
                          sprites,
                          origin,
                          ray.scale(speed * .71),
                          DOT,
                          10 + rng.nextInt(4),
                          (.012f + rng.nextFloat() * .013f) * scale,
                          0));
              }
              return new Contact(
                  level, sprites, origin, Vec3.ZERO, HALO, 4 + tier, .37f * scale, 0);
            });
  }

  @Override
  public ParticleRenderType getRenderType() {
    return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
  }

  @Override
  protected int getLightColor(float partial) {
    return 0xF000F0;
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
      quadSize = size * (.59f + .52f * Mth.sin(Math.min(1, t * 2.6f) * Mth.HALF_PI)) * (1 - t * t);
      setColor(1, .73f + left * .25f, .38f + left * .47f);
      oRoll = roll = spin + t * .7854f;
      alpha = 1 - t * t;
    } else {
      if (kind == STREAK) {
        Vector3f screen = new Vector3f((float) xd, (float) yd, (float) zd);
        screen.rotate(new Quaternionf(camera.rotation()).conjugate());
        oRoll = roll = (float) Math.atan2(screen.y, screen.x);
      }
      quadSize = size * (.27f + .73f * left);
      setColor(.75f + .25f * left, .22f + .73f * left, .07f + .69f * left * left);
      alpha = 1 - t * t;
    }
    super.render(vertices, camera, partial);
  }
}
