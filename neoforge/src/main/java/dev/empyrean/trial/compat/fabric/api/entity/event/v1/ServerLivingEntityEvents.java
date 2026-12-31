package dev.empyrean.trial.compat.fabric.api.entity.event.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;

public final class ServerLivingEntityEvents {
    public interface AllowDamage { boolean allowDamage(LivingEntity entity, DamageSource source, float amount); }
    public static final Event<AllowDamage> ALLOW_DAMAGE = new Event<>();
}
