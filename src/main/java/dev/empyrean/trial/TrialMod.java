package dev.empyrean.trial;

import dev.empyrean.trial.finale.Finale;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.component.ComponentType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;
import com.github.yajatkaul.mega_showdown.item.custom.mega.MegaStone;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;

public final class TrialMod implements ModInitializer {
    public static final String NAMESPACE = "empyrean_trial";
    public static final RegistryKey<World> REALM = RegistryKey.of(RegistryKeys.WORLD, id("empyrean"));
    public static final Identifier ARCERITE = Identifier.of("empyreus","arcerite");
    public static final Map<String, SoundEvent> SOUNDS = new LinkedHashMap<>();
    public static Block MARBLE;
    public static StairsBlock STAIRS;
    public static EmpyreanPillar PILLAR;
    public static Block WAYSTONE;
    public static Block ARCEUS_PLUSH;
    private static Item flute;
    public static Item SCORE;
    public static Item fluteItem(){return flute;}

    public static boolean isFlute(ItemStack stack) { return flute!=null && stack.getItem()==flute; }

    public static Identifier id(String key) { return Identifier.of(NAMESPACE, key); }

    @Override public void onInitialize() {
        MARBLE = Registry.register(Registries.BLOCK,id("empyrean_glass"),
            new ArenaStone(marbleSettings()));
        STAIRS = Registry.register(Registries.BLOCK,id("empyrean_stairs"),
            new AstralStairs(MARBLE.getDefaultState(),marbleSettings()));
        PILLAR = Registry.register(Registries.BLOCK,id("empyrean_pillar"),
            new EmpyreanPillar(AbstractBlock.Settings.copyShallow(Blocks.CALCITE).nonOpaque()));
        WAYSTONE = Registry.register(Registries.BLOCK,id("empyrean_waystone"),new EmpyreanWaystone());
        ARCEUS_PLUSH = Registry.register(Registries.BLOCK,id("arceus_plush"),new ArceusPlush());
        addBlockItem("arceus_plush",ARCEUS_PLUSH);
        addBlockItem("empyrean_pillar",PILLAR);
        addBlockItem("empyrean_waystone",WAYSTONE);
        addBlockItem("empyrean_glass",MARBLE);
        addBlockItem("empyrean_stairs", STAIRS);
        flute = Registry.register(Registries.ITEM, id("empyrean_flute"), new Flute());
        var creativeFlute=Registry.register(Registries.ITEM,id("creative_flute"),new CreativeFlute());
        SCORE=Registry.register(Registries.ITEM,id("celestica_score"),new Item(new Item.Settings().maxCount(1)){
            @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity player,Hand hand){
                if(player instanceof ServerPlayerEntity p)FluteSong.open(p,hand,true);
                return TypedActionResult.success(player.getStackInHand(hand),world.isClient);
            }
        });
        for(int i=0;i<FluteSong.KEYS;i++){
            String key="note_"+i;
            SOUNDS.put(key,Registry.register(Registries.SOUND_EVENT,id(key),SoundEvent.of(id(key))));
        }
        FluteSong.register();
        if(!registerArcerite()) {
            RegistryEntryAddedCallback.event(Registries.DATA_COMPONENT_TYPE).register((raw,id,type)->{
                if(id.getNamespace().equals("mega_showdown"))registerArcerite();
            });
        }
        for(String key:new String[]{"flute","dialga_call","palkia_call","giratina_call","gospel_reveal"}) {

            boolean far=key.endsWith("_call")||key.equals("gospel_reveal");
            SOUNDS.put(key, Registry.register(Registries.SOUND_EVENT, id(key), far?SoundEvent.of(id(key),128f):SoundEvent.of(id(key))));
        }

        SOUNDS.put("boss.arceus_cry", Registry.register(Registries.SOUND_EVENT, id("boss.arceus_cry"), SoundEvent.of(id("boss.arceus_cry"),96f)));
        var impacts=new java.util.LinkedHashSet<String>();
        for(var plan:ArenaImpact.values())impacts.add(plan.cue);
        impacts.add("arena_impact_earth_rubble");
        impacts.add("arena_impact_will_o_wisp");
        for(String key:impacts) {
            var soundId=id(key);
            SOUNDS.put(key,Registry.register(Registries.SOUND_EVENT,soundId,SoundEvent.of(soundId,32f)));
        }
        Registry.register(Registries.ITEM_GROUP,id("trial"),FabricItemGroup.builder()
            .displayName(Text.translatable("itemGroup.empyrean_trial.trial"))
            .icon(()->new ItemStack(flute))
            .entries((context,entries)->{
                entries.add(flute);
                entries.add(SCORE);
                entries.add(creativeFlute);
                entries.add(MARBLE);
                entries.add(STAIRS);
                entries.add(PILLAR);
                entries.add(WAYSTONE);
                entries.add(ARCEUS_PLUSH);
                if(Registries.ITEM.containsId(ARCERITE)) {
                    entries.add(Registries.ITEM.get(ARCERITE));
                }
            }).build());
        PayloadTypeRegistry.playS2C().register(TrialPackets.Scene.ID, TrialPackets.Scene.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.Voice.ID,TrialPackets.Voice.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.Line.ID,TrialPackets.Line.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.Tip.ID,TrialPackets.Tip.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.Abilities.ID,TrialPackets.Abilities.CODEC);
        AbilityPanel.register();
        PayloadTypeRegistry.playS2C().register(TrialPackets.Veil.ID,TrialPackets.Veil.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.Field.ID,TrialPackets.Field.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.PlateCue.ID,TrialPackets.PlateCue.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.Impact.ID, TrialPackets.Impact.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.Counter.ID, TrialPackets.Counter.CODEC);
        PayloadTypeRegistry.playS2C().register(TrialPackets.Intro.ID, TrialPackets.Intro.CODEC);
        PayloadTypeRegistry.playC2S().register(TrialPackets.IntroSkip.ID, TrialPackets.IntroSkip.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TrialPackets.IntroSkip.ID,
            (message, context) -> context.server().execute(() -> Trials.skipIntro(context.player())));
        TrialCounters.register();
        PayloadTypeRegistry.playS2C().register(GospelBalmPackets.Frame.ID,GospelBalmPackets.Frame.CODEC);
        PayloadTypeRegistry.playC2S().register(GospelBalmPackets.Input.ID,GospelBalmPackets.Input.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GospelBalmPackets.Input.ID,
            (input,context)->context.server().execute(()->Trials.balmInput(context.player(),input)));
        PayloadTypeRegistry.playC2S().register(TrialPackets.Advance.ID, TrialPackets.Advance.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TrialPackets.Advance.ID,
            (message, context) -> context.server().execute(() -> Trials.advance(context.player(), message.serial())));
        ServerLifecycleEvents.SERVER_STARTED.register(Trials::load);
        ServerEntityEvents.ENTITY_LOAD.register(Trials::entityLoaded);
        ServerEntityEvents.ENTITY_LOAD.register(TrialSpawnGuard::loaded);
        TrialSpawnGuard.register();
        ServerLifecycleEvents.SERVER_STOPPING.register(server->{
            for(var player:List.copyOf(server.getPlayerManager().getPlayerList()))playerLeft(player);
            Trials.shutdown(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(Trials::unload);
        ServerTickEvents.END_SERVER_TICK.register(Trials::tick);
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            Trials.join(handler.player);
            Trials.deliverPendingRewards(handler.player);
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register(Trials::respawned);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity,source,amount)->!Trials.protectBalmActor(entity) && !Trials.inIntro(entity));
        PlayerBlockBreakEvents.BEFORE.register((world,player,pos,state,bentity)->!Trials.balmParticipant(player));

        ArenaProtection.register();
        UseItemCallback.EVENT.register((player,world,hand)->Trials.balmParticipant(player) || Trials.inIntro(player)
            ? TypedActionResult.fail(player.getStackInHand(hand)) : TypedActionResult.pass(player.getStackInHand(hand)));
        UseEntityCallback.EVENT.register((player,world,hand,entity,hit)->{
            if(Trials.balmParticipant(player))return ActionResult.FAIL;
            if(entity instanceof net.minecraft.entity.decoration.InteractionEntity && world.getRegistryKey().equals(Finale.STAGE)){
                if(player instanceof ServerPlayerEntity serverPlayer)Finale.talkAtCrater(serverPlayer,entity);
                return ActionResult.SUCCESS;
            }
            if(entity instanceof PokemonEntity fallen && (world.isClient
                    ? fallen.getAspects().contains("empyrean-wounded") : Finale.isWoundedEmpyrean(fallen))) {
                if(player instanceof ServerPlayerEntity serverPlayer) Finale.talkToFallen(serverPlayer,fallen);
                return ActionResult.SUCCESS;
            }
            if (!(entity instanceof PokemonEntity pokemon)
                || !(world.isClient ? pokemon.getPokemon().getAspects().contains("empyrean_trial_boss") : Trials.isBoss(pokemon))) return ActionResult.PASS;
            if (player instanceof ServerPlayerEntity serverPlayer) Trials.interact(serverPlayer, pokemon);
            return ActionResult.SUCCESS;
        });
        AttackEntityCallback.EVENT.register((player,world,hand,entity,hit)->
            Trials.balmParticipant(player) || entity instanceof PokemonEntity pokemon && Trials.isBoss(pokemon)
                ? ActionResult.FAIL : ActionResult.PASS);
        AttackBlockCallback.EVENT.register((player,world,hand,pos,direction)->
            Trials.balmParticipant(player) || world.getRegistryKey().equals(REALM) && !player.getAbilities().creativeMode
                ? ActionResult.FAIL : ActionResult.PASS);
        UseBlockCallback.EVENT.register((player,world,hand,hit)->{
            if(Trials.balmParticipant(player))return ActionResult.FAIL;

            if(world.getRegistryKey().equals(Finale.STAGE) && EmpyreanWaystone.is(world.getBlockState(hit.getBlockPos()))
                    && (world.isClient || player instanceof ServerPlayerEntity staged && Finale.useWaystone(staged,hit.getBlockPos())))
                return ActionResult.SUCCESS;
            if(!world.getRegistryKey().equals(REALM)) return ActionResult.PASS;
            var pos=hit.getBlockPos();
            if(EmpyreanWaystone.is(world.getBlockState(pos))) {
                if(player instanceof ServerPlayerEntity serverPlayer) Trials.useReturnPedestal(serverPlayer,pos);
                return ActionResult.SUCCESS;
            }
            return player.getStackInHand(hand).getItem() instanceof BlockItem && !player.getAbilities().creativeMode
                ? ActionResult.FAIL : ActionResult.PASS;
        });
        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(event->{
            if (Trials.isBoss(event.getPokemon())) event.cancel();
        });
        CobblemonEvents.LOOT_DROPPED.subscribe(event->{
            if(event.getEntity() instanceof PokemonEntity boss && Trials.keepTrialActor(boss))event.cancel();
        });
        CobblemonEvents.BATTLE_STARTED_PRE.subscribe(Trials::gateBattle);
        CobblemonEvents.BATTLE_VICTORY.subscribe(Trials::victory);

        CobblemonEvents.BATTLE_STARTED_POST.subscribe(event -> {
            event.getBattle().getOnEndHandlers().add(battle -> {
                dev.empyrean.trial.ascension.Ascension.restoreAfterBattle(battle);
                TrialCounters.ended(battle);
                Trials.ended(battle);
                return kotlin.Unit.INSTANCE;
            });
        });
    }

    @SuppressWarnings("unchecked")
    private static boolean registerArcerite() {
        var items=Registries.ITEM;
        if(items.containsId(ARCERITE))return true;
        var components=Registries.DATA_COMPONENT_TYPE;
        var type=(ComponentType<String>)components.get(
            Identifier.of("mega_showdown","registry_type_component"));
        var location=(ComponentType<Identifier>)components.get(
            Identifier.of("mega_showdown","registry_location_component"));
        if(type==null||location==null)return false;
        var settings=new Item.Settings().maxCount(1)
            .component(type,"mega").component(location,ARCERITE);
        Registry.register(items,ARCERITE,new MegaStone(settings));
        return true;
    }

    private static AbstractBlock.Settings marbleSettings() {
        return AbstractBlock.Settings.create().strength(1.5f,6).sounds(BlockSoundGroup.CALCITE);
    }

    private static void addBlockItem(String key, Block block) {
        Registry.register(Registries.ITEM, id(key), new BlockItem(block,new Item.Settings()));
    }

    private static final class AstralStairs extends StairsBlock {
        AstralStairs(BlockState state, AbstractBlock.Settings settings) { super(state,settings); }
    }

    private static final class CreativeFlute extends Item {
        CreativeFlute() { super(new Item.Settings().maxCount(1)); }

        @Override public boolean hasGlint(ItemStack stack) { return true; }

        @Override public void appendTooltip(ItemStack stack,Item.TooltipContext context,java.util.List<Text> lines,net.minecraft.item.tooltip.TooltipType type) {
            lines.add(Text.translatable("trial.creative_flute.hint").formatted(net.minecraft.util.Formatting.AQUA));
        }

        @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity player,Hand hand) {
            var stack=player.getStackInHand(hand);
            if(!player.isCreative())return TypedActionResult.fail(stack);
            if(player instanceof ServerPlayerEntity p) {
                if(!Trials.finishFlute(p,hand,stack,p.isSneaking()))return TypedActionResult.fail(stack);
                p.getItemCooldownManager().set(this,30);
            }
            return TypedActionResult.success(stack,world.isClient);
        }
    }

    private static final class Flute extends Item {
        Flute() { super(new Item.Settings().maxDamage(EmpyreanConfig.get().fluteUses)); }

        @Override public void appendTooltip(ItemStack stack,Item.TooltipContext context,java.util.List<Text> lines,net.minecraft.item.tooltip.TooltipType type){
            lines.add(Text.translatable("trial.score.hint").formatted(net.minecraft.util.Formatting.AQUA));
            lines.add(Text.translatable("trial.score.recipe").formatted(net.minecraft.util.Formatting.GRAY));
        }

        @Override public int getMaxUseTime(ItemStack stack,LivingEntity user) { return 18; }

        @Override public UseAction getUseAction(ItemStack stack) { return UseAction.TOOT_HORN; }

        @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
            var stack=player.getStackInHand(hand);
            if(!Trials.isTrialWorld(world.getRegistryKey())){
                if(player instanceof ServerPlayerEntity p && !FluteSong.open(p,hand,false))return TypedActionResult.fail(stack);
                return TypedActionResult.success(stack,world.isClient);
            }
            if(player instanceof ServerPlayerEntity serverPlayer && !Trials.startFlute(serverPlayer)) {
                return TypedActionResult.fail(stack);
            }
            player.setCurrentHand(hand);
            return TypedActionResult.success(stack,world.isClient);
        }

        @Override public ItemStack finishUsing(ItemStack stack,World world,LivingEntity user) {
            if(user instanceof ServerPlayerEntity player && Trials.isTrialWorld(world.getRegistryKey())) {
                var hand=player.getActiveHand();
                Trials.finishFlute(player,hand,stack,false);
                player.getItemCooldownManager().set(this,12);
            }
            return stack;
        }
    }

    public static void playerLeft(ServerPlayerEntity player) {
        FluteSong.left(player);
        Trials.disconnect(player);
        Finale.left(player);
    }
}
