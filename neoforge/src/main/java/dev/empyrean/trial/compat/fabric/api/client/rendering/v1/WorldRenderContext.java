package dev.empyrean.trial.compat.fabric.api.client.rendering.v1;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import org.joml.Matrix4f;

public record WorldRenderContext(RenderTickCounter tickCounter, Camera camera, Matrix4f positionMatrix, Matrix4f projectionMatrix,
                                 VertexConsumerProvider consumers, ClientWorld world, MatrixStack matrixStack) {}
