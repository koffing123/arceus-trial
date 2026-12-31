package dev.empyrean.trial.neoforge;

import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.client.NeoForgeConfigScreen;
import dev.empyrean.trial.compat.api.ClientModInitializer;
import dev.empyrean.trial.compat.fabric.api.client.command.v2.ClientCommandManager;
import dev.empyrean.trial.compat.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import dev.empyrean.trial.compat.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import dev.empyrean.trial.compat.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import dev.empyrean.trial.compat.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import dev.empyrean.trial.compat.fabric.api.client.rendering.v1.HudRenderCallback;
import dev.empyrean.trial.compat.fabric.api.resource.ResourceManagerHelper;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourceType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;


@Mod(value = TrialMod.NAMESPACE, dist = Dist.CLIENT)
public final class NeoForgeClientEntry {
    private boolean started;

    public NeoForgeClientEntry(IEventBus mod, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (owner, parent) -> NeoForgeConfigScreen.open(parent));
        mod.addListener((RegisterClientReloadListenersEvent e) -> {
            start();
            ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).listeners.forEach(e::registerReloadListener);
        });
        mod.addListener((RegisterDimensionSpecialEffectsEvent e) -> {
            start();
            DimensionRenderingRegistry.EFFECTS.forEach(e::register);
        });

        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((ClientTickEvent.Post e) -> ClientTickEvents.END_CLIENT_TICK.each(l -> l.accept(MinecraftClient.getInstance())));
        game.addListener((RenderGuiEvent.Post e) -> HudRenderCallback.EVENT.each(l -> l.onHudRender(e.getGuiGraphics(), e.getPartialTick())));
        game.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            if (e.getPlayer() == null) return;
            var client = MinecraftClient.getInstance();
            ClientPlayConnectionEvents.DISCONNECT.each(l -> l.accept(e.getPlayer().networkHandler, client));
        });
        game.addListener((RegisterClientCommandsEvent e) -> ClientCommandRegistrationCallback.EVENT.each(
            l -> l.register(new ClientCommandManager.Dispatcher(e.getDispatcher()), e.getBuildContext())));
    }

    private void start() {
        if (started) return;
        started = true;
        for (ClientModInitializer part : List.of(new dev.empyrean.trial.client.ascension.AscensionClient(),
                new dev.empyrean.trial.client.TrialClient(), new dev.empyrean.trial.client.PhaseMechanicsClient(),
                new dev.empyrean.trial.client.finale.FinaleClient())) part.onInitializeClient();
    }
}
