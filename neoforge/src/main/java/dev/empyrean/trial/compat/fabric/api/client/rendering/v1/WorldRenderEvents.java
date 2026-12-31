package dev.empyrean.trial.compat.fabric.api.client.rendering.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.function.Consumer;

public final class WorldRenderEvents {
    public static final Event<Consumer<WorldRenderContext>> START = new Event<>();
    public static final Event<Consumer<WorldRenderContext>> AFTER_ENTITIES = new Event<>();
}
