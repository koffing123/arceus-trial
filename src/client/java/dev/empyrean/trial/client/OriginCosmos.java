package dev.empyrean.trial.client;

import dev.empyrean.trial.Trials;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

public final class OriginCosmos {
    private static final Identifier SKY =
        Identifier.of("empyrean_trial", "textures/environment/origin_cosmos.png");
    private static final int LONGITUDE_STEPS = 96;
    private static final int LATITUDE_STEPS = 48;
    private static final double RADIUS = 18;
    private static VertexBuffer sphere;

    private OriginCosmos() {}

    public static boolean active() {
        if (!TrialClient.inRealm()) return false;
        return switch (TrialClient.phase()) {
            case Trials.ORIGIN, Trials.KNEELING, Trials.BLESSING -> true;
            default -> false;
        };
    }

    private static final float FADE_TICKS = 60;
    private static boolean shown;
    private static float fadeFrom;
    private static long fadeStart;

    static void tick(net.minecraft.client.world.ClientWorld world) {
        if (world == null || !TrialClient.inRealm()) {
            shown = false;
            fadeFrom = 0;
            fadeStart = Long.MIN_VALUE / 2;
            return;
        }
        if (active() == shown) return;
        fadeFrom = strength(0);
        shown = active();
        fadeStart = world.getTime();
    }

    public static float strength(float delta) {
        var world = net.minecraft.client.MinecraftClient.getInstance().world;
        if (world == null || !TrialClient.inRealm()) return 0;
        float to = shown ? 1 : 0;
        if (fadeFrom == to) return to;
        float t = Math.clamp((world.getTime() + delta - fadeStart) / FADE_TICKS, 0f, 1f);
        return fadeFrom + (to - fadeFrom) * t * t * (3 - 2 * t);
    }

    public static void draw(Matrix4f view, Matrix4f projection) {
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        float[] color = RenderSystem.getShaderColor().clone();
        int texture = RenderSystem.getShaderTexture(0);
        if (sphere == null) {
            sphere = createSphere();
        }
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, SKY);
        try {
            sphere.bind();
            sphere.draw(view, projection, GameRenderer.getPositionTexProgram());
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            RenderSystem.depthMask(depthMask);
            if (depth) {
                RenderSystem.enableDepthTest();
            }
            if (blend) {
                RenderSystem.enableBlend();
            }
            if (cull) {
                RenderSystem.enableCull();
            }
        }
    }

    private static VertexBuffer createSphere() {
        BufferBuilder vertices = Tessellator.getInstance().begin(
            VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        for (int row = 0; row < LATITUDE_STEPS; row++) {
            for (int column = 0; column < LONGITUDE_STEPS; column++) {
                vertex(vertices, column, row);
                vertex(vertices, column + 1, row);
                vertex(vertices, column + 1, row + 1);
                vertex(vertices, column, row + 1);
            }
        }
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(vertices.end());
        VertexBuffer.unbind();
        return buffer;
    }

    private static void vertex(BufferBuilder vertices, int column, int row) {
        float u = (float) column / LONGITUDE_STEPS;
        float v = (float) row / LATITUDE_STEPS;
        double longitude = (u - .5) * Math.PI * 2;
        double latitude = (.5 - v) * Math.PI;
        double ring = RADIUS * Math.cos(latitude);
        vertices.vertex((float) (ring * Math.sin(longitude)),
            (float) (RADIUS * Math.sin(latitude)), (float) (ring * Math.cos(longitude)))
            .texture(u, v);
    }
}
