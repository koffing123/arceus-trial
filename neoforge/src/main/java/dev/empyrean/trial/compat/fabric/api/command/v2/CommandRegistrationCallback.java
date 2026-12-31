package dev.empyrean.trial.compat.fabric.api.command.v2;

import com.mojang.brigadier.CommandDispatcher;
import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

public interface CommandRegistrationCallback {
    Event<CommandRegistrationCallback> EVENT = new Event<>();
    void register(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess access, CommandManager.RegistrationEnvironment environment);
}
