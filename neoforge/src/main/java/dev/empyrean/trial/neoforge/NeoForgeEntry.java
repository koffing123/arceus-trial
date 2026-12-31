package dev.empyrean.trial.neoforge;

import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialTestCommands;
import dev.empyrean.trial.compat.api.ModInitializer;
import dev.empyrean.trial.compat.fabric.api.command.v2.CommandRegistrationCallback;
import dev.empyrean.trial.compat.fabric.api.client.networking.v1.ClientPlayNetworking;
import dev.empyrean.trial.compat.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import dev.empyrean.trial.compat.fabric.api.event.Event;
import dev.empyrean.trial.compat.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import dev.empyrean.trial.compat.fabric.api.event.lifecycle.v1.ServerTickEvents;
import dev.empyrean.trial.compat.fabric.api.event.player.AttackBlockCallback;
import dev.empyrean.trial.compat.fabric.api.event.player.AttackEntityCallback;
import dev.empyrean.trial.compat.fabric.api.event.player.PlayerBlockBreakEvents;
import dev.empyrean.trial.compat.fabric.api.event.player.UseBlockCallback;
import dev.empyrean.trial.compat.fabric.api.event.player.UseEntityCallback;
import dev.empyrean.trial.compat.fabric.api.event.player.UseItemCallback;
import dev.empyrean.trial.compat.fabric.api.event.registry.RegistryEntryAddedCallback;
import dev.empyrean.trial.compat.fabric.api.itemgroup.v1.ItemGroupEvents;
import dev.empyrean.trial.compat.fabric.api.networking.v1.PayloadTypeRegistry;
import dev.empyrean.trial.compat.fabric.api.networking.v1.ServerPlayConnectionEvents;
import dev.empyrean.trial.compat.fabric.api.networking.v1.ServerPlayNetworking;
import java.util.List;
import java.util.function.Function;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.RegisterEvent;


@Mod(TrialMod.NAMESPACE)
public final class NeoForgeEntry {
    private boolean started;

    public NeoForgeEntry(IEventBus mod) {
        mod.addListener(this::register);
        mod.addListener(NeoForgeEntry::payloads);
        mod.addListener(NeoForgeEntry::creativeTabs);

        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((ServerStartedEvent e) -> ServerLifecycleEvents.SERVER_STARTED.each(l -> l.accept(e.getServer())));
        game.addListener((ServerStoppingEvent e) -> ServerLifecycleEvents.SERVER_STOPPING.each(l -> l.accept(e.getServer())));
        game.addListener((ServerStoppedEvent e) -> ServerLifecycleEvents.SERVER_STOPPED.each(l -> l.accept(e.getServer())));
        game.addListener((ServerTickEvent.Post e) -> ServerTickEvents.END_SERVER_TICK.each(l -> l.accept(e.getServer())));
        game.addListener((RegisterCommandsEvent e) -> CommandRegistrationCallback.EVENT.each(
            l -> l.register(e.getDispatcher(), e.getBuildContext(), e.getCommandSelection())));
        game.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayerEntity player)
                ServerPlayConnectionEvents.JOIN.each(l -> l.onPlayReady(player.networkHandler, null, player.getServer()));
        });
        game.addListener((LivingIncomingDamageEvent e) -> {
            for (var listener : ServerLivingEntityEvents.ALLOW_DAMAGE.all())
                if (!listener.allowDamage(e.getEntity(), e.getSource(), e.getAmount())) { e.setCanceled(true); return; }
        });
        game.addListener((BlockEvent.BreakEvent e) -> {
            if (!(e.getLevel() instanceof World world)) return;
            for (var listener : PlayerBlockBreakEvents.BEFORE.all())
                if (!listener.beforeBlockBreak(world, e.getPlayer(), e.getPos(), e.getState(), world.getBlockEntity(e.getPos()))) {
                    e.setCanceled(true);
                    return;
                }
        });
        game.addListener(NeoForgeEntry::useItem);
        game.addListener(NeoForgeEntry::useBlock);
        game.addListener(NeoForgeEntry::attackBlock);
        game.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> {
            var result = useEntity(e, e.getTarget(), new EntityHitResult(e.getTarget(), e.getLocalPos().add(e.getTarget().getPos())));
            if (result != ActionResult.PASS) { e.setCancellationResult(result); e.setCanceled(true); }
        });
        game.addListener((PlayerInteractEvent.EntityInteract e) -> {
            var result = useEntity(e, e.getTarget(), null);
            if (result != ActionResult.PASS) { e.setCancellationResult(result); e.setCanceled(true); }
        });
        game.addListener((AttackEntityEvent e) -> {
            var player = e.getEntity();
            if (!player.isSpectator() && first(AttackEntityCallback.EVENT, l -> l.interact(player, player.getWorld(),
                    player.getActiveHand(), e.getTarget(), null)) != ActionResult.PASS) e.setCanceled(true);
        });
    }


    private void register(RegisterEvent event) {
        if (!started) {
            started = true;
            for (ModInitializer part : List.of(new dev.empyrean.trial.ascension.Ascension(), new TrialMod(),
                    new dev.empyrean.trial.PhaseMechanics(), new dev.empyrean.trial.OriginFinale(), new TrialTestCommands(),
                    new dev.empyrean.trial.AsterionBlocks(), new dev.empyrean.trial.finale.Finale())) part.onInitialize();
        }
        RegistryEntryAddedCallback.rescan();
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        PayloadTypeRegistry.playS2C().types.forEach((id, codec) -> toClient(registrar, id, codec));
        PayloadTypeRegistry.playC2S().types.forEach((id, codec) -> toServer(registrar, id, codec));
    }

    @SuppressWarnings("unchecked")
    private static <T extends CustomPayload> void toClient(PayloadRegistrar registrar, CustomPayload.Id<T> id, PacketCodec<?, ?> codec) {
        registrar.playToClient(id, (PacketCodec<RegistryByteBuf, T>) codec, (payload, context) -> ClientPlayNetworking.dispatch(payload));
    }

    @SuppressWarnings("unchecked")
    private static <T extends CustomPayload> void toServer(PayloadRegistrar registrar, CustomPayload.Id<T> id, PacketCodec<?, ?> codec) {
        registrar.playToServer(id, (PacketCodec<RegistryByteBuf, T>) codec,
            (payload, context) -> ServerPlayNetworking.dispatch(payload, (ServerPlayerEntity) context.player()));
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        var edits = ItemGroupEvents.EVENTS.get(event.getTabKey());
        if (edits != null) edits.each(edit -> edit.accept((after, item) ->
            event.insertAfter(new ItemStack(after), new ItemStack(item), ItemGroup.StackVisibility.PARENT_AND_SEARCH_TABS)));
    }

    private static void useItem(PlayerInteractEvent.RightClickItem event) {
        for (var listener : UseItemCallback.EVENT.all()) {
            var result = listener.interact(event.getEntity(), event.getLevel(), event.getHand()).getResult();
            if (result == ActionResult.PASS) continue;
            event.setCancellationResult(result);
            event.setCanceled(true);
            return;
        }
    }

    private static void useBlock(PlayerInteractEvent.RightClickBlock event) {
        var result = first(UseBlockCallback.EVENT, l -> l.interact(event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec()));
        if (result == ActionResult.PASS) return;
        event.setCancellationResult(result);
        event.setCanceled(true);
    }

    private static void attackBlock(PlayerInteractEvent.LeftClickBlock event) {
        var action = event.getAction();
        if (action != PlayerInteractEvent.LeftClickBlock.Action.START && action != PlayerInteractEvent.LeftClickBlock.Action.CLIENT_HOLD) return;
        if (first(AttackBlockCallback.EVENT, l -> l.interact(event.getEntity(), event.getLevel(), event.getHand(),
                event.getPos(), event.getFace())) != ActionResult.PASS) event.setCanceled(true);
    }

    private static ActionResult useEntity(PlayerInteractEvent event, Entity target, EntityHitResult hit) {
        return first(UseEntityCallback.EVENT, l -> l.interact(event.getEntity(), event.getLevel(), event.getHand(), target, hit));
    }

    private static <T> ActionResult first(Event<T> event, Function<T, ActionResult> call) {
        for (T listener : event.all()) {
            var result = call.apply(listener);
            if (result != ActionResult.PASS) return result;
        }
        return ActionResult.PASS;
    }
}
