package dev.empyrean.trial.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.empyrean.trial.client.ArenaAtmosphere;
import dev.empyrean.trial.client.TrialClient;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
public abstract class ArenaHazeMixin {
    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void empyrean$haze(Camera camera, BackgroundRenderer.FogType type, float viewDistance, boolean thick,
                                      float delta, CallbackInfo ci) {
        float k = ArenaAtmosphere.strength(delta);
        if (k <= 0 || type != BackgroundRenderer.FogType.FOG_TERRAIN || thick || !TrialClient.inRealm()
            || camera.getSubmersionType() != CameraSubmersionType.NONE) return;
        float start = RenderSystem.getShaderFogStart(), haze = viewDistance * .5f;
        if (haze < start) RenderSystem.setShaderFogStart(start + (haze - start) * k);
    }
}
