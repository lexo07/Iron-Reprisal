package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;

/** A flying chip and the short trail left at its last few collision samples. */
final class SparkTrail {
    private static final int MAX_STEPS = 12;
    private final Vec3[] path;
    private final float radius, u, v;
    private final boolean cold;
    private int count = 1;

    SparkTrail(Vec3 start, float radius, TextureAtlasSprite swatch, int ticks, boolean cold) {
        path = new Vec3[ticks + 1];
        path[0] = start;
        this.radius = radius;
        this.cold = cold;
        u = swatch.getU(.5f);
        v = swatch.getV(.5f);
    }

    void sample(double x, double y, double z) {
        if (count < path.length) count++;
        System.arraycopy(path, 0, path, 1, count - 1);
        path[0] = new Vec3(x, y, z);
    }

    void render(VertexConsumer out, Camera camera, float partial, float left) {
        if (left <= 0) return;
        Vec3 eye = camera.getPosition();
        float heat = (float) Math.sqrt(left);
        // Keep the pixels fixed in world space as the tip travels. New pixels
        // appear behind it only after it reaches their position in the tick.
        for (int i = count - 1; i > 0; i--) {
            Vec3 from = path[i], to = path[i - 1];
            double length = from.distanceTo(to);
            if (length < radius) continue;
            int steps = Math.min(MAX_STEPS, (int) Math.ceil(length / (radius * 3.1)));
            for (int j = 0; j < steps; j++) {
                float t = (float) j / steps;
                float age = (i - 1 + partial - t) / (path.length - 1);
                if (age <= 0) break;
                float strength = 1 - age;
                float size = radius * (.52f + 1.1f * strength) * (.45f + .55f * heat);
                pixel(out, camera, from.x - eye.x + (to.x - from.x) * t,
                    from.y - eye.y + (to.y - from.y) * t, from.z - eye.z + (to.z - from.z) * t,
                    size, heat * strength);
            }
        }
        Vec3 tip = count == 1 ? path[0] : path[1].lerp(path[0], partial);
        pixel(out, camera, tip.x - eye.x, tip.y - eye.y, tip.z - eye.z,
            radius * (.65f + 1.2f * heat), heat);
    }

    private void pixel(VertexConsumer out, Camera camera, double x, double y, double z, float size, float heat) {
        var up = camera.getUpVector();
        var left = camera.getLeftVector();
        float ax = size * (left.x + up.x), ay = size * (left.y + up.y), az = size * (left.z + up.z);
        float bx = size * (left.x - up.x), by = size * (left.y - up.y), bz = size * (left.z - up.z);
        float r = cold ? .23f + .77f * heat : 1;
        float g = cold ? .65f + .35f * heat : .29f + .71f * heat;
        float b = cold ? 1 : .055f + .945f * heat * heat;
        float a = Math.min(1, heat * 2);
        vertex(out, (float)x + ax, (float)y + ay, (float)z + az, r, g, b, a);
        vertex(out, (float)x + bx, (float)y + by, (float)z + bz, r, g, b, a);
        vertex(out, (float)x - ax, (float)y - ay, (float)z - az, r, g, b, a);
        vertex(out, (float)x - bx, (float)y - by, (float)z - bz, r, g, b, a);
    }

    private void vertex(VertexConsumer out, float x, float y, float z, float r, float g, float b, float alpha) {
        out.addVertex(x, y, z).setUv(u, v).setColor(r, g, b, alpha).setLight(0xf000f0);
    }
}
