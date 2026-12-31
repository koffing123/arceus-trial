package dev.empyrean.trial.compat.fabric.api.event.lifecycle.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.function.BiConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;

public final class ServerEntityEvents {
    public static final Event<BiConsumer<Entity, ServerWorld>> ENTITY_LOAD = new Event<>();
}
