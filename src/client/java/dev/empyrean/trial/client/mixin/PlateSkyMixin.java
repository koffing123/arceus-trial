package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.TrialClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public abstract class PlateSkyMixin {
    @Inject(method="getSkyColor(Lnet/minecraft/util/math/Vec3d;F)Lnet/minecraft/util/math/Vec3d;",at=@At("RETURN"),cancellable=true)
    private void empyreanPlateSky(Vec3d camera,float delta,CallbackInfoReturnable<Vec3d> ci) {
        if(!TrialClient.skyTinted())return;
        var color=TrialClient.palette(ci.getReturnValue(),delta,false);
        var world=(ClientWorld)(Object)this;
        if(world.getLightningTicksLeft()>0 && TrialClient.stormIntensity(delta)>.30f)
            color=color.lerp(new Vec3d(.46,.67,.89),Math.max(0,.38*(world.getLightningTicksLeft()-delta)));
        ci.setReturnValue(color);
    }
}
