package dev.empyrean.trial.compat.fabric.api.client.event.lifecycle.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.function.BiConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;

public final class ClientEntityEvents {
    public static final Event<BiConsumer<Entity, ClientWorld>> ENTITY_LOAD = new Event<>();
    public static final Event<BiConsumer<Entity, ClientWorld>> ENTITY_UNLOAD = new Event<>();
}
