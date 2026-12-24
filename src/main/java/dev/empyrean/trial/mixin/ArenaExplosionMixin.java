package dev.empyrean.trial.mixin;

import dev.empyrean.trial.ArenaProtection;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
abstract class ArenaExplosionMixin {
    @Shadow @Final private World world;

    @Inject(method="affectWorld(Z)V",at=@At("HEAD"))
    private void empyreanTrialKeepArena(boolean particles,CallbackInfo ci) {
        if(!world.isClient && ArenaProtection.arena(world))((Explosion)(Object)this).clearAffectedBlocks();
    }
}
