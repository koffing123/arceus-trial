package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.TrialClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class PlateWeatherMixin {
    @Inject(method="getRainGradient(F)F",at=@At("HEAD"),cancellable=true)
    private void empyreanPlateRain(float delta,CallbackInfoReturnable<Float> ci) {
        var client=MinecraftClient.getInstance();
        if(client!=null&&(Object)this==client.world&&TrialClient.inRealm())
            ci.setReturnValue(.98f*TrialClient.stormIntensity(delta));
    }

    @Inject(method="getThunderGradient(F)F",at=@At("HEAD"),cancellable=true)
    private void empyreanPlateThunder(float delta,CallbackInfoReturnable<Float> ci) {
        var client=MinecraftClient.getInstance();
        if(client!=null&&(Object)this==client.world&&TrialClient.inRealm()) {
            float storm=TrialClient.stormIntensity(delta);
            ci.setReturnValue(.91f*storm*storm);
        }
    }
}
