package io.github.lexlavelock.ironreprisal.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Center of the shot before random spread. No entities are created for the preview. */
final class ShotPath {
  private static final int MAX_TICKS = 128;
  private static final double RANGE = 256;
  private final Vec3[] points = new Vec3[MAX_TICKS + 1];
  private long tracedAt;
  private Vec3 velocity;
  private int fuse;
  int last;
  boolean contact, target;
  double distance;

  Vec3 point(int tick) {
    return points[tick];
  }

  void clear() {
    last = 0;
  }

  void trace(Player shooter, Vec3 origin, Vec3 launch, int rocketTicks) {
    var level = shooter.level();
    long now = level.getGameTime();
    // Sample again as soon as aim changes, even between ticks. Standing still only
    // requires checking moving targets and block changes once per game tick.
    if (last > 0 && now == tracedAt && origin.equals(points[0])
        && launch.equals(velocity) && rocketTicks == fuse) return;
    tracedAt = now;
    points[0] = origin;
    velocity = launch;
    fuse = rocketTicks;
    contact = target = false;
    last = 0;
    Vec3 motion = launch;
    boolean rocket = fuse > 0;
    int limit = rocket ? Math.min(fuse, MAX_TICKS) : MAX_TICKS;
    int from = 0;
    while (last < limit) {
      Vec3 start = points[last];
      Vec3 end = start.add(motion);
      if (end.distanceToSqr(origin) > RANGE * RANGE || !level.getChunkSource().hasChunk(
          SectionPos.blockToSectionCoord(end.x), SectionPos.blockToSectionCoord(end.z))) break;
      var block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
          ClipContext.Fluid.NONE, shooter));
      contact = block.getType() != HitResult.Type.MISS || rocket && last + 1 == fuse;
      points[++last] = block.getLocation();
      if (contact) break;
      // Batch six short segments into one entity lookup, stopping at the first obstruction.
      if (last - from == 6) {
        if (intercept(shooter, from)) {
          from = last;
          break;
        }
        from = last;
      }
      if (!rocket) {
        boolean water = level.getFluidState(BlockPos.containing(start)).is(FluidTags.WATER);
        motion = motion.scale(water ? .6f : .99f).add(0, -.05, 0);
      }
    }
    if (from < last) intercept(shooter, from);
    distance = origin.distanceTo(points[last]);
  }

  private boolean intercept(Player shooter, int from) {
    AABB bounds = new AABB(points[from], points[last]).inflate(.31, 1, .31);
    var candidates = shooter.level().getEntities(shooter, bounds,
        e -> e.canBeHitByProjectile() && !e.isSpectator() && !e.isPassengerOfSameVehicle(shooter)
            && (!(e instanceof Player p) || shooter.canHarmPlayer(p)));
    if (candidates.isEmpty()) return false;
    for (int i = from; i < last; i++) {
      Vec3 a = points[i], b = points[i + 1];
      double closest = Double.POSITIVE_INFINITY;
      for (Entity entity : candidates) {
        AABB box = entity.getBoundingBox().inflate(.3f);
        Vec3 hit = box.contains(a) ? a : box.clip(a, b).orElse(null);
        if (hit == null || a.distanceToSqr(hit) >= closest) continue;
        closest = a.distanceToSqr(hit);
        points[i + 1] = hit;
        target = entity instanceof net.minecraft.world.entity.LivingEntity;
      }
      if (Double.isFinite(closest)) {
        last = i + 1;
        contact = true;
        return true;
      }
    }
    return false;
  }
}
