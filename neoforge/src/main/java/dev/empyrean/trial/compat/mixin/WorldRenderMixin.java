package dev.empyrean.trial.compat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.empyrean.trial.compat.fabric.api.client.rendering.v1.WorldRenderContext;
import dev.empyrean.trial.compat.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(WorldRenderer.class)
abstract class WorldRenderMixin {
    @Shadow @Final private BufferBuilderStorage bufferBuilders;
    @Shadow private ClientWorld world;
    @Unique private WorldRenderContext empyrean$context;

    @Inject(method = "render", at = @At("HEAD"))
    private void empyrean$start(RenderTickCounter counter, boolean outline, Camera camera, GameRenderer renderer,
            LightmapTextureManager light, Matrix4f position, Matrix4f projection, CallbackInfo ci) {
        empyrean$context = new WorldRenderContext(counter, camera, position, projection, bufferBuilders.getEntityVertexConsumers(), world, null);
        WorldRenderEvents.START.each(l -> l.accept(empyrean$context));
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "NEW", target = "net/minecraft/client/util/math/MatrixStack"))
    private MatrixStack empyrean$matrices(MatrixStack matrices) {
        var c = empyrean$context;
        empyrean$context = new WorldRenderContext(c.tickCounter(), c.camera(), c.positionMatrix(), c.projectionMatrix(), c.consumers(), c.world(), matrices);
        return matrices;
    }

    @Inject(method = "render", at = @At(value = "CONSTANT", args = "stringValue=blockentities", ordinal = 0))
    private void empyrean$afterEntities(CallbackInfo ci) {
        WorldRenderEvents.AFTER_ENTITIES.each(l -> l.accept(empyrean$context));
    }
}
