package dev.empyrean.trial.client.mixin;

import net.minecraft.entity.LightningEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LightningEntity.class)
public interface PlateLightningAccessor {
    @Accessor("ambientTick")
    void trial$setAmbientTick(int ticks);
}
