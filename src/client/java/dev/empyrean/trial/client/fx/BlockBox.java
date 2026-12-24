package dev.empyrean.trial.client.fx;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3d;

public final class BlockBox {
    private BlockBox() {}
    private static final int FULL_LIGHT = 15728880;

    public record Skin(Identifier texture, int texW, int texH, int w, int h, int d, float[][] rects) {
        public Skin(Identifier texture, int texW, int texH, int w, int h, int d) {
            this(texture, texW, texH, w, h, d, new float[6][]);
            for (int face = 0; face < 6; face++) rects[face] = layout(face);
        }
        public static Skin of(String ns, String path, int texW, int texH, int w, int h, int d) {
            return new Skin(Identifier.of(ns, "textures/" + path + ".png"), texW, texH, w, h, d);
        }

        public static Skin volume(String ns, String path) { return of(ns, path, 32, 16, 8, 8, 8); }

        public float[] rect(int face) { return rects[face]; }
        private float[] layout(int face) {
            int u, v, fw, fh;
            switch (face) {
                case 0 -> { u = d; v = 0; fw = w; fh = d; }
                case 1 -> { u = d + w; v = 0; fw = w; fh = d; }
                case 2 -> { u = 0; v = d; fw = d; fh = h; }
                case 3 -> { u = d; v = d; fw = w; fh = h; }
                case 4 -> { u = d + w; v = d; fw = d; fh = h; }
                default -> { u = 2 * d + w; v = d; fw = w; fh = h; }
            }
            return new float[] {u / (float)texW, v / (float)texH, (u + fw) / (float)texW, (v + fh) / (float)texH};
        }
    }

    public static void draw(VertexConsumerProvider consumers, Matrix4f matrix, Vector3d cam, Skin skin,
                            Vector3d c, Vector3d x, Vector3d y, Vector3d z,
                            double w, double h, double d, int tint, double alpha) {
        if (alpha < .012 || w < .005 || h < .005 || d < .005) return;
        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityTranslucent(skin.texture()));
        int a = (int)(Math.min(1, alpha) * 255);
        double hx = w / 2, hy = h / 2, hz = d / 2;

        face(out, matrix, cam, skin.rect(0), c, y, 1, hy, x, 1, hx, z, 1, hz, tint, a);
        face(out, matrix, cam, skin.rect(1), c, y, -1, hy, x, 1, hx, z, -1, hz, tint, a);
        face(out, matrix, cam, skin.rect(2), c, x, -1, hx, z, 1, hz, y, -1, hy, tint, a);
        face(out, matrix, cam, skin.rect(3), c, z, -1, hz, x, -1, hx, y, -1, hy, tint, a);
        face(out, matrix, cam, skin.rect(4), c, x, 1, hx, z, -1, hz, y, -1, hy, tint, a);
        face(out, matrix, cam, skin.rect(5), c, z, 1, hz, x, 1, hx, y, -1, hy, tint, a);
    }

    public static void glow(VertexConsumerProvider consumers, Matrix4f matrix, Vector3d cam, Skin skin,
                            Vector3d c, Vector3d x, Vector3d y, Vector3d z, double w, double h, double d) {
        if (w < .005 || h < .005 || d < .005) return;
        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityTranslucent(skin.texture()));
        double hx = w / 2, hy = h / 2, hz = d / 2;
        lit(out, matrix, cam, skin.rect(0), c, y, 1, hy, x, 1, hx, z, 1, hz);
        lit(out, matrix, cam, skin.rect(1), c, y, -1, hy, x, 1, hx, z, -1, hz);
        lit(out, matrix, cam, skin.rect(2), c, x, -1, hx, z, 1, hz, y, -1, hy);
        lit(out, matrix, cam, skin.rect(3), c, z, -1, hz, x, -1, hx, y, -1, hy);
        lit(out, matrix, cam, skin.rect(4), c, x, 1, hx, z, -1, hz, y, -1, hy);
        lit(out, matrix, cam, skin.rect(5), c, z, 1, hz, x, 1, hx, y, -1, hy);
    }

    private static void lit(VertexConsumer out, Matrix4f m, Vector3d cam, float[] uv, Vector3d c,
                            Vector3d n, int sn, double hn, Vector3d u, int su, double hu,
                            Vector3d v, int sv, double hv) {
        face(out, m, cam, uv, c, n, sn, hn, u, su, hu, v, sv, hv, 0xffffff, 255, true);
    }

    private static void face(VertexConsumer out, Matrix4f m, Vector3d cam, float[] uv, Vector3d c,
                             Vector3d n, int sn, double hn, Vector3d u, int su, double hu,
                             Vector3d v, int sv, double hv, int tint, int a) {
        face(out, m, cam, uv, c, n, sn, hn, u, su, hu, v, sv, hv, tint, a, false);
    }

    private static void face(VertexConsumer out, Matrix4f m, Vector3d cam, float[] uv, Vector3d c,
                             Vector3d n, int sn, double hn, Vector3d u, int su, double hu,
                             Vector3d v, int sv, double hv, int tint, int a, boolean glow) {
        double nx = n.x * sn, ny = n.y * sn, nz = n.z * sn;
        double cx = c.x + nx * hn, cy = c.y + ny * hn, cz = c.z + nz * hn;
        if ((cam.x - cx) * nx + (cam.y - cy) * ny + (cam.z - cz) * nz <= 0) return;
        double ux = u.x * su * hu, uy = u.y * su * hu, uz = u.z * su * hu;
        double vx = v.x * sv * hv, vy = v.y * sv * hv, vz = v.z * sv * hv;

        boolean flip = (vy * uz - vz * uy) * nx + (vz * ux - vx * uz) * ny + (vx * uy - vy * ux) * nz < 0;
        for (int k = 0; k < 4; k++) {
            int i = flip ? 3 - k : k;
            int s = i < 2 ? -1 : 1, t = i == 0 || i == 3 ? -1 : 1;
            out.vertex(m, (float)(cx + ux * s + vx * t - cam.x), (float)(cy + uy * s + vy * t - cam.y),
                    (float)(cz + uz * s + vz * t - cam.z))
                .color(tint >> 16 & 255, tint >> 8 & 255, tint & 255, a)
                .texture(uv[s < 0 ? 0 : 2], uv[t < 0 ? 1 : 3]).overlay(655360).light(FULL_LIGHT)
                .normal(glow ? 0 : (float)nx, glow ? 1 : (float)ny, glow ? 0 : (float)nz);
        }
    }
}
