package dev.empyrean.trial.compat.fabric.api.client.command.v2;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.command.CommandRegistryAccess;

public interface ClientCommandRegistrationCallback {
    Event<ClientCommandRegistrationCallback> EVENT = new Event<>();
    void register(ClientCommandManager.Dispatcher dispatcher, CommandRegistryAccess access);
}
