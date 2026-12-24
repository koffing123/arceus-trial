package dev.empyrean.trial.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.empyrean.trial.client.TrialClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
public abstract class IntroFogMixin {
    @Shadow private static float red;
    @Shadow private static float green;
    @Shadow private static float blue;

    @Inject(method="render(Lnet/minecraft/client/render/Camera;FLnet/minecraft/client/world/ClientWorld;IF)V",
        at=@At("RETURN"))
    private static void empyreanIntroFog(Camera camera,float delta,ClientWorld world,
            int viewDistance,float darkness,CallbackInfo ci) {
        if(!TrialClient.introActive())return;
        red=0;
        green=0;
        blue=0;
        RenderSystem.clearColor(0f,0f,0f,0f);
    }
}
