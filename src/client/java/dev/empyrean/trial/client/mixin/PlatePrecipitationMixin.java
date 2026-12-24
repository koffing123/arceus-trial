package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.TrialClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
public abstract class PlatePrecipitationMixin {
    @Inject(method="hasPrecipitation()Z",at=@At("HEAD"),cancellable=true)
    private void empyreanBiomeRain(CallbackInfoReturnable<Boolean> ci) {
        if(empyreanHasStorm())ci.setReturnValue(true);
    }

    @Inject(method="getPrecipitation(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome$Precipitation;",
        at=@At("HEAD"),cancellable=true)
    private void empyreanRainType(BlockPos pos,CallbackInfoReturnable<Biome.Precipitation> ci) {
        if(empyreanHasStorm())ci.setReturnValue(Biome.Precipitation.RAIN);
    }

    private static boolean empyreanHasStorm() {
        var client=MinecraftClient.getInstance();
        return client!=null&&client.isOnThread()&&TrialClient.stormIntensity(1)>.015f;
    }
}

