package dev.empyrean.trial.client.fx;

import dev.empyrean.trial.TrialMod;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3d;

public final class FloorMark {
    private FloorMark() {}

    public enum Kind {
        GOLD("mark_gold"), RED("mark_red"), SKY("mark_sky"), LOCK("mark_lock");
        final Identifier fill, edge, corner;
        Kind(String name) {
            fill = TrialMod.id("textures/effect/mark/" + name + "_fill.png");
            edge = TrialMod.id("textures/effect/mark/" + name + "_edge.png");
            corner = TrialMod.id("textures/effect/mark/" + name + "_corner.png");
        }
    }

    private static final int LIGHT = 15728880;
    private static final double BORDER = .5;

    public static void fill(VertexConsumerProvider consumers, Matrix4f m, Vector3d cam, Kind kind,
                            double x, double y, double z, double hx, double hz, double scroll, double alpha) {
        var out = consumers.getBuffer(RenderLayer.getEntityTranslucent(kind.fill));
        boolean across = hx > hz;
        double hu = across ? hz : hx, hv = across ? hx : hz;
        quad(out, m, cam, x, y, z, across ? 0 : hx, across ? hz : 0, across ? hx : 0, across ? 0 : hz,
            -hu, -hv - scroll, hu, hv - scroll, alpha);
    }

    public static void edges(VertexConsumerProvider consumers, Matrix4f m, Vector3d cam, Kind kind,
                             double x, double y, double z, double hx, double hz, double alpha) {
        var out = consumers.getBuffer(RenderLayer.getEntityTranslucent(kind.edge));
        double b = Math.min(BORDER, Math.min(hx, hz)) / 2, v = b * 2 / BORDER;
        double c = corner(hx, hz);

        if (hx > c) {
            quad(out, m, cam, x, y, z - hz + b, hx - c, 0, 0, b, 0, 0, (hx - c) * 2, v, alpha);
            quad(out, m, cam, x, y, z + hz - b, -(hx - c), 0, 0, -b, 0, 0, (hx - c) * 2, v, alpha);
        }
        if (hz > c) {
            quad(out, m, cam, x - hx + b, y, z, 0, -(hz - c), b, 0, 0, 0, (hz - c) * 2, v, alpha);
            quad(out, m, cam, x + hx - b, y, z, 0, hz - c, -b, 0, 0, 0, (hz - c) * 2, v, alpha);
        }
    }

    private static double corner(double hx, double hz) { return Math.min(1, Math.min(hx, hz)); }

    public static void corners(VertexConsumerProvider consumers, Matrix4f m, Vector3d cam, Kind kind,
                               double x, double y, double z, double hx, double hz, double alpha) {
        var out = consumers.getBuffer(RenderLayer.getEntityTranslucent(kind.corner));
        double c = corner(hx, hz), h = c / 2;
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2)
            quad(out, m, cam, x + sx * (hx - h), y, z + sz * (hz - h), -sx * h, 0, 0, -sz * h, 0, 0, c, c, alpha);
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3d cam, double x, double y, double z,
                             double ux, double uz, double vx, double vz,
                             double u0, double v0, double u1, double v1, double alpha) {
        int a = (int)(Math.max(0, Math.min(1, alpha)) * 255);
        boolean flip = vz * ux - vx * uz < 0;
        for (int k = 0; k < 4; k++) {
            int i = flip ? 3 - k : k;
            int s = i < 2 ? -1 : 1, t = i == 0 || i == 3 ? -1 : 1;
            out.vertex(m, (float)(x + ux * s + vx * t - cam.x), (float)(y - cam.y), (float)(z + uz * s + vz * t - cam.z))
                .color(255, 255, 255, a).texture((float)(s < 0 ? u0 : u1), (float)(t < 0 ? v0 : v1))
                .overlay(655360).light(LIGHT).normal(0, 1, 0);
        }
    }
}
