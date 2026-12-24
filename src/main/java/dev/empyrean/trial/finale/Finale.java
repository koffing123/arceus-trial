package dev.empyrean.trial.finale;
import dev.empyrean.trial.Island;
import dev.empyrean.trial.ArenaLayout;
import dev.empyrean.trial.OriginRubble;

import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.empyrean.trial.WayHome;
import dev.empyrean.trial.WayHome.End;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public final class Finale implements ModInitializer {
    public static final RegistryKey<World> STAGE=RegistryKey.of(RegistryKeys.WORLD,id("stage"));
    private static final Logger LOGGER=LoggerFactory.getLogger("Empyrean Finale");
    private static final Map<UUID,Take> ACTIVE=new HashMap<>();
    private static final Map<UUID,Integer> PENDING=new HashMap<>();
    private static final Map<UUID,Map<BlockPos,BlockState>> COURTS=new HashMap<>();
    private static final Set<UUID> RETURN_ON_JOIN=new HashSet<>();
    private static final int RUN_TICKS=370;
    private static final int RUN_ROW=-20,LAST_ROW=FlightPath.EDGE;
    private static final int FIRST_ROW=ArenaLayout.FRONT-FinaleStory.OFFSET;
    private static final int FLOOR=FlightPath.FLOOR;
    private static final Identifier REALM=Identifier.of("empyrean_trial","empyrean");

    private record Return(ServerWorld world,double x,double y,double z,float yaw,float pitch) {}

    private static final int FILM_TICKS=(int)Math.ceil(SolarFilm.END*20)+50;

    private static Return returnPoint(ServerPlayerEntity player){
        if(player.getServerWorld().getRegistryKey().equals(STAGE))return null;
        return new Return(player.getServerWorld(),player.getX(),player.getY(),player.getZ(),player.getYaw(),player.getPitch());
    }

    private static final class Take {
        final int center;
        final Return home;
        final ServerWorld stage;
        final List<Entity> debris=new ArrayList<>();
        int ticks, row=FIRST_ROW, attempts;
        double launchX, launchY, launchZ;
        boolean launched, transforming, story;

        boolean film;
        boolean intercept;

        boolean died;

        EscapeSequence escape;

        boolean aftermath;
        int aftermathTicks;
        int captureTicks=-1;
        boolean captured;
        boolean preview;
        Map<BlockPos,BlockState> court;
        ArmorStandEntity anchor;
        SolarBattle solar;
        Take(int center,Return home,ServerWorld stage) { this.center=center; this.home=home; this.stage=stage; }
    }

    public record Home(ServerWorld world,double x,double y,double z,float yaw,float pitch) {}

    public static Home homeOf(ServerPlayerEntity player) {
        var take=ACTIVE.get(player.getUuid());
        if(take==null || take.home==null || dev.empyrean.trial.Trials.isTrialWorld(take.home.world().getRegistryKey()))return null;
        var h=take.home;
        return new Home(h.world(),h.x(),h.y(),h.z(),h.yaw(),h.pitch());
    }

    public static boolean isStaged(ServerPlayerEntity player) {
        var take=ACTIVE.get(player.getUuid());
        return take!=null && take.stage==player.getServerWorld();
    }

    public static Vec3d allySendOutPosition(com.cobblemon.mod.common.battles.ActiveBattlePokemon slot){
        if(!(slot.getActor() instanceof com.cobblemon.mod.common.battles.actor.PlayerBattleActor actor))return null;
        var take=ACTIVE.get(actor.getUuid());
        if(take==null || take.solar==null || !actor.getBattle().getBattleId().equals(take.solar.battleId))return null;
        int index=actor.getActivePokemon().indexOf(slot);
        return index<0?null:new Vec3d(take.center+SolarBattle.allyX(index),SolarBattle.Y,SolarBattle.ALLY_Z);
    }

    public static Identifier id(String path){return Identifier.of("empyrean_finale",path);}

    @Override public void onInitialize() {
        TrialPresentation.register();
        com.cobblemon.mod.common.battles.ShowdownInterpreter.registerUpdateInstructionParser("-solarfinale",
            (battle, instructions, message, remaining) -> current -> {
                String name=message.argumentAt(1);
                Integer cue=name==null?null:SolarBattle.CUES.get(name);
                String slot=message.argumentAt(2);
                if(cue==null)return;
                kotlin.jvm.functions.Function0<kotlin.Unit> cueAction=()->{
                for(var player:current.getPlayers()){
                    var take=ACTIVE.get(player.getUuid());
                    if(take!=null && take.solar!=null && current.getBattleId().equals(take.solar.battleId)){
                        int side="1".equals(slot)?1:0;
                        sendCue(player,take,cue,side);
                    }
                }
                return kotlin.Unit.INSTANCE;
                };
                if(cue==SolarBattle.SUNFIRE)current.dispatchWaiting((float)SolarFilm.HIT,cueAction);
                else if(cue==SolarBattle.OPEN)current.dispatchWaiting((float)SolarFilm.BREAK_END,cueAction);
                else if(cue==SolarBattle.STRIKE)current.dispatchWaiting((float)SolarBattle.VERDICT_HIT,cueAction);
                else current.dispatchGo(cueAction);
            });
        PayloadTypeRegistry.playS2C().register(FinalePacket.TYPE,FinalePacket.CODEC);
        EscapePackets.register();
        ServerPlayNetworking.registerGlobalReceiver(EscapePackets.Input.ID,
            (input,context)->context.server().execute(()->escapeInput(context.player(),input)));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((old,player,alive)->{
            var take=ACTIVE.get(player.getUuid());
            if(!alive && take!=null)take.died=true;
            if(dev.empyrean.trial.Trials.summitPending(player))RETURN_ON_JOIN.add(player.getUuid());
        });
        TrialCameraCue.register();
        ServerTickEvents.END_SERVER_TICK.register(Finale::tick);
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            var player=handler.player;
            if(player.getServerWorld().getRegistryKey().equals(STAGE)
                    || dev.empyrean.trial.Trials.summitPending(player)) {
                RETURN_ON_JOIN.add(player.getUuid());
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server->{
            ACTIVE.clear();
            TrialPresentation.clear();
            PENDING.clear();
            COURTS.clear();
            RETURN_ON_JOIN.clear();
        });
        CommandRegistrationCallback.EVENT.register((commands,registry,environment)->{
            for(String prefix:java.util.List.of("arceus_trial","empyrean")){
            commands.register(LiteralArgumentBuilder.<ServerCommandSource>literal(prefix+"_ascent")
                .requires(source->source.hasPermissionLevel(2))
                .executes(ctx->replay(ctx.getSource().getPlayerOrThrow())));
            commands.register(LiteralArgumentBuilder.<ServerCommandSource>literal(prefix+"_leave")
                .executes(ctx->leaveStage(ctx.getSource().getPlayerOrThrow())?1:0));
            }
        });
    }

    private static void sendCue(ServerPlayerEntity player,Take take,int cue,int slot){
        if(!ServerPlayNetworking.canSend(player,FinalePacket.TYPE))return;
        if(cue==SolarBattle.OPENING)take.solar.syncOpponent(player);
        take.solar.showPhase(cue);
        ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.CUE,take.center,
            SolarBattle.allyX(slot),SolarBattle.Y,SolarBattle.ALLY_Z,cue));
        String line=switch(cue){
            case SolarBattle.OPENING -> "solar.empyrean_trial.judgment_watch_which_ally_empyrean";
            case SolarBattle.MARK -> slot==0?"solar.empyrean_trial.first_slot_marked_protect_or":"solar.empyrean_trial.second_slot_marked_protect_or";
            case SolarBattle.FRAGMENTS -> "solar.empyrean_trial.broken_heaven_strike_through_the";
            case SolarBattle.SPLIT -> "solar.empyrean_trial.halo_exposed_land_an_attack";
            case SolarBattle.SHATTER -> "solar.empyrean_trial.the_halo_is_fractured_empyrean";
            case SolarBattle.LAST -> "solar.empyrean_trial.the_last_turn_empyrean_is";
            case SolarBattle.SUN -> "solar.empyrean_trial.interrupt_solar_collapse_with_two";
            case SolarBattle.OPEN -> "solar.empyrean_trial.both_seals_broke_your_pok";
            case SolarBattle.SPENT -> "solar.empyrean_trial.solar_collapse_spent_the_halo";
            case SolarBattle.VICTORY -> "solar.empyrean_trial.solar_dominion_is_broken";
            default -> "";
        };
        if(!line.isEmpty()){
            String icon=switch(cue){
                case SolarBattle.MARK -> "verdict";
                case SolarBattle.FRAGMENTS,SolarBattle.SPLIT -> "shield";
                case SolarBattle.SHATTER -> "exposed";
                case SolarBattle.LAST -> "sun";
                case SolarBattle.SUN -> "collapse";
                case SolarBattle.OPEN,SolarBattle.SPENT,SolarBattle.VICTORY -> "open";
                default -> dev.empyrean.trial.Tips.INFO;
            };
            dev.empyrean.trial.Tips.urgent(player,icon,line);
        }
    }

    public static void originDefeated(BattleVictoryEvent event) {
        for(var player:event.getBattle().getPlayers()){
            var take=ACTIVE.get(player.getUuid());
            if(take==null || take.solar==null || !event.getBattle().getBattleId().equals(take.solar.battleId))continue;
            if(event.getWinners().stream().anyMatch(actor->actor.getUuid().equals(player.getUuid()))){
                take.solar.victoryTicks=0;

                if(take.story && !take.preview)dev.empyrean.trial.Trials.markSummitPending(player);

                if(take.solar.boss!=null)dev.empyrean.trial.Trials.play(take.solar.boss,"recoil");
                sendCue(player,take,SolarBattle.VICTORY,0);
            }
        }
        if(event.getWasWildCapture())return;
        boolean origin=event.getLosers().stream().flatMap(actor->actor.getPokemonList().stream())
            .map(listing->listing.getEffectedPokemon().getAspects())
            .anyMatch(aspects->aspects.contains("empyrean_trial_boss") && aspects.contains("origin_light"));
        boolean gospel=!origin && event.getLosers().stream().flatMap(actor->actor.getPokemonList().stream())
            .map(listing->listing.getEffectedPokemon().getAspects())
            .anyMatch(aspects->aspects.contains("empyrean_trial_boss") && aspects.contains("gospel"));
        if(!origin && !gospel)return;
        for(var player:event.getBattle().getPlayers()) {
            if(!player.getServerWorld().getRegistryKey().getValue().equals(REALM))continue;
            if(event.getWinners().stream().anyMatch(actor->actor.getUuid().equals(player.getUuid()))) {
                TrialPresentation.queueRecall(player,event.getBattle().getBattleId(),origin);
                if(!origin)continue;
                COURTS.put(player.getUuid(),FinaleStory.capture(player,FIRST_ROW,LAST_ROW));
                PENDING.put(player.getUuid(),player.getServer().getTicks()+72);
            }
        }
    }

    static void recallParty(ServerPlayerEntity player){
        var battle=com.cobblemon.mod.common.battles.BattleRegistry.getBattleByParticipatingPlayer(player);
        if(battle!=null && !battle.getEnded())return;
        for(var pokemon:com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(player)){
            var entity=pokemon.getEntity();
            if(entity!=null && entity.isAlive())entity.recallWithAnimation();
        }
    }

    public static void beginFromDialogue(ServerPlayerEntity player) {
        if(!begin(player,true))SolarBattle.message(player,"message.empyrean_trial.the_ascent_could_not_start");
    }

    private static boolean begin(ServerPlayerEntity player,boolean story) {
        if(ACTIVE.containsKey(player.getUuid())||!ServerPlayNetworking.canSend(player,FinalePacket.TYPE))return false;
        var world=player.getServer().getWorld(STAGE);
        if(world==null)return false;
        int center=0;
        while(occupied(center))center+=192;
        var take=new Take(center,returnPoint(player),world);
        ACTIVE.put(player.getUuid(),take);
        try {
            take.story=story;
            if(story)take.court=COURTS.computeIfAbsent(player.getUuid(),
                id->FinaleStory.capture(player,FIRST_ROW,LAST_ROW));
            if(!story)take.row=RUN_ROW;
            SolarBattle.clearAbandonedBosses(world,center);
            build(take);
            if(story)startTransformation(player,take);
            else restartRun(player,take);
            return true;
        } catch(RuntimeException error) {
            LOGGER.error("Could not start the Empyrean ascent",error);
            try {
                finish(player,End.LEFT);
            } catch(RuntimeException cleanupError) {
                LOGGER.error("Could not clean up the failed Empyrean ascent",cleanupError);
                if(player.getServerWorld().getRegistryKey().equals(STAGE))RETURN_ON_JOIN.add(player.getUuid());
            }
            SolarBattle.message(player,"message.empyrean_trial.the_ascent_could_not_start_204");
            return false;
        }
    }

    private static int replay(ServerPlayerEntity player){
        var id=player.getUuid();
        if(ACTIVE.containsKey(id)){
            SolarBattle.message(player,"message.empyrean_trial.an_ascent_is_already_active");
            return 0;
        }
        if(player.getServerWorld().getRegistryKey().equals(STAGE)){
            RETURN_ON_JOIN.add(id);
            SolarBattle.message(player,"message.empyrean_trial.returning_you_from_the_old");
            return 0;
        }
        if(!ServerPlayNetworking.canSend(player,FinalePacket.TYPE)){
            SolarBattle.message(player,"message.empyrean_trial.the_client_is_missing_the");
            return 0;
        }
        if(player.getServer().getWorld(STAGE)==null){
            SolarBattle.message(player,"message.empyrean_trial.the_empyrean_ascent_dimension_did");
            return 0;
        }
        return begin(player,false)?1:0;
    }

    private static boolean occupied(int center){
        return ACTIVE.values().stream().anyMatch(take->take.center==center);
    }

    static BlockState stone(String block,Block fallback) {
        var registry=Registries.BLOCK;
        var name=Identifier.of("empyrean_trial",block);
        return (registry.containsId(name)?registry.get(name):fallback).getDefaultState();
    }

    private static void build(Take take) {

        CrashArena.removeEmpyrean(take.stage,take.center,null);
        CrashArena.clear(take.stage,take.center);
        if(take.court!=null){
            take.court.forEach((pos,state)->{
                if(pos.getZ()>=take.row)block(take,pos.getX(),pos.getY(),pos.getZ(),state);
            });
            buildLanding(take);
            return;
        }

        var marble=stone("ruined_marble",Blocks.CALCITE);
        var pillar=stone("ruined_pillar",Blocks.CALCITE).getBlock();
        for(int z=RUN_ROW;z<=LAST_ROW;z++){
            int row=z+FinaleStory.OFFSET;
            int span=ArenaLayout.HALF_WIDTH-Math.max(0,Math.abs(row-ArenaLayout.MID)-32);
            for(int x=-span;x<=span;x++){
                block(take,x,FLOOR,z,OriginRubble.rehearsalStone(marble,x,row));
                int top=ArenaLayout.columnTop(x,row);
                for(int y=1;y<=top;y++){
                    var course=OriginRubble.brokenCourse(pillar,x,row,y);
                    if(course.isAir())break;
                    block(take,x,FLOOR+y,z,course);
                }
            }
        }
        buildLanding(take);
    }

    private static void buildLanding(Take take) {
        for(int z=take.row;z<=LAST_ROW;z++)for(int x=-FinaleStory.HALF_WIDTH;x<=FinaleStory.HALF_WIDTH;x++){
            var floor=take.stage.getBlockState(new BlockPos(take.center+x,FLOOR,z));
            if(!floor.isAir() && !floor.isOf(Blocks.BARRIER))
                Island.column(take.stage,take.center+x,FLOOR,z,Island.courtDepth(x,z+FinaleStory.OFFSET),false);
        }
        int floor=(int)FlightPath.landing().y()-1;
        var barrier=Registries.BLOCK.get(Identifier.of("minecraft","barrier")).getDefaultState();
        for(int x=-9;x<=9;x++)for(int z=33;z<=48;z++)
            if(Math.abs(x)+(Math.abs(z-41)/2)<13) block(take,x,floor,z,barrier);
    }

    private static void block(Take take,int x,int y,int z,BlockState state) {
        take.stage.setBlockState(new BlockPos(take.center+x,y,z),state,3);
    }

    private static void startTransformation(ServerPlayerEntity player,Take take) {
        take.transforming=true;
        pinPlayer(player,take);
        ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.TRANSFORMATION,take.center,0,0,0,0));
    }

    private static void pinPlayer(ServerPlayerEntity player,Take take) {
        var p=FinaleStory.PLAYER;
        if(player.getServerWorld()!=take.stage || Math.abs(player.getX()-take.center-p.x())>.25
                || Math.abs(player.getZ()-p.z())>.25 || Math.abs(player.getY()-p.y())>.4){
            player.setVelocity(0,0,0);
            player.teleport(take.stage,take.center+p.x(),p.y(),p.z(),0,0);
        }
    }

    private static void restartRun(ServerPlayerEntity player,Take take){
        take.ticks=0;

        while(take.row<RUN_ROW)collapse(take,take.row++);
        if(take.story){
            collapse(take,take.row++);
            collapse(take,take.row++);
        }
        player.teleport(take.stage,take.center+.5,FLOOR+1,-11.5,0,0);
        ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.RUN,take.center,0,0,0,0));
        dev.empyrean.trial.Tips.urgent(player,dev.empyrean.trial.Tips.DANGER,"solar.empyrean_trial.run_to_the_far_edge");
    }

    private static void tick(MinecraftServer server) {
        TrialPresentation.tick(server);
        if(RETURN_ON_JOIN.isEmpty() && PENDING.isEmpty() && ACTIVE.isEmpty())return;
        var joining=RETURN_ON_JOIN.iterator();
        while(joining.hasNext()){
            var player=server.getPlayerManager().getPlayer(joining.next());
            if(player==null || !player.isAlive() || ACTIVE.containsKey(player.getUuid()))continue;
            joining.remove();
            if(dev.empyrean.trial.Trials.summitPending(player)){

                resumeAftermath(player);
                continue;
            }
            if(!player.getServerWorld().getRegistryKey().equals(STAGE))continue;

            dev.empyrean.trial.Trials.keepAscent(player);
            dev.empyrean.trial.Trials.goHome(player);
        }
        int now=server.getTicks();
        var due=new ArrayList<UUID>();
        PENDING.forEach((id,when)->{if(when<=now)due.add(id);});
        for(var id:due){
            PENDING.remove(id);
            var player=server.getPlayerManager().getPlayer(id);
            if(player!=null&&player.getServerWorld().getRegistryKey().getValue().equals(REALM))
                dev.empyrean.trial.Trials.openSummitDialogue(player);
        }
        for(var id:new ArrayList<>(ACTIVE.keySet())){
            var player=server.getPlayerManager().getPlayer(id);
            var take=ACTIVE.get(id);
            if(player==null || !player.isAlive())continue;
            if(take.died){finish(player,End.DIED);continue;}
            if(player.getServerWorld()!=take.stage){finish(player,End.LEFT);continue;}
            if(take.film){
                take.ticks++;
                if(take.intercept && take.ticks==60)
                    ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.CUE,take.center,
                        SolarBattle.allyX(0),SolarBattle.Y,SolarBattle.ALLY_Z,SolarBattle.OPEN));
                if(take.ticks>=(take.intercept?60+(int)(SolarFilm.BREAK_END*20)+12:FILM_TICKS))finish(player,End.LEFT);
                continue;
            }
            if(take.solar!=null) {
                if(take.solar.victoryTicks>=0) {

                    int v=++take.solar.victoryTicks;
                    if(v==20 || v==60)recallParty(player);
                    if(v>=96){
                        recallParty(player);
                        startEscape(player,take);
                        continue;
                    }
                }else if(take.solar.update(player,take.center)){finish(player,End.LOST);
                    SolarBattle.message(player,"message.empyrean_trial.empyrean_has_bested_you");
                    continue;
                }
                if(player.getY()<246 || Math.abs(player.getX()-take.center)>15 ||
                        player.getZ()<21 || player.getZ()>53)
                    player.teleport(take.stage,take.center,251.05,41,180,0);
            }else if(take.escape!=null){
                tickEscape(player,take);
            }else if(take.aftermath){
                tickAftermath(player,take);
            }else if(take.transforming){
                pinPlayer(player,take);

                int lead=FinaleStory.RUN_CUT-take.ticks;
                if(lead<=2*(RUN_ROW-FIRST_ROW) && lead%2==0 && take.row<RUN_ROW)collapse(take,take.row++);
                if(++take.ticks>=FinaleStory.RUN_CUT){
                    take.transforming=false;
                    restartRun(player,take);
                }
            }else if(take.launched) soar(player,take); else escape(player,take);
        }
    }

    private static void escape(ServerPlayerEntity player,Take take) {
        int t=++take.ticks;
        int delay=take.story?8:38, cadence=take.story?4:7;
        if(t>=delay && (t-delay)%cadence==0 && take.row<LAST_ROW-1) collapse(take,take.row++);
        if(player.getZ()>=LAST_ROW+.72 && player.getY()>=FLOOR-3
           && Math.abs(player.getX()-take.center)<13) {
            take.launched=true;
            take.ticks=0;
            take.launchX=player.getX()-take.center;
            take.launchY=player.getY();
            take.launchZ=player.getZ();
            take.anchor=new ArmorStandEntity(take.stage,player.getX(),take.launchY,player.getZ());
            take.anchor.setNoGravity(true);
            take.anchor.setInvisible(true);
            take.anchor.setInvulnerable(true);
            take.stage.spawnEntity(take.anchor);
            player.startRiding(take.anchor,true);
            ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.FLIGHT,take.center,take.launchX,take.launchY,take.launchZ,0));
            return;
        }
        if(t>=RUN_TICKS || player.getY()<FLOOR-5) {
            if(++take.attempts>=3){finish(player,End.LOST);
                SolarBattle.message(player,"message.empyrean_trial.the_ascent_slipped_away");
                return;
            }
            clearRun(take);
            take.row=RUN_ROW;
            build(take);
            restartRun(player,take);
        }
    }

    private static void collapse(Take take,int z) {
        for(int x=-FinaleStory.HALF_WIDTH;x<=FinaleStory.HALF_WIDTH;x++) {
            var pos=new BlockPos(take.center+x,FLOOR,z);
            var state=take.stage.getBlockState(pos);
            if(take.debris.size()<128 && !state.isAir() && !state.isOf(Blocks.BARRIER) && (x+z*3)%8==0) {
                var debris=FallingBlockEntity.spawnFromBlock(take.stage,pos,state);
                debris.dropItem=false;
                take.debris.add(debris);
            } else if(!state.isAir()) {
                if ((x & 3)==0 && !state.isOf(Blocks.BARRIER)) take.stage.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,state),
                    take.center+x+.5,FLOOR+.67,z+.5,6,.37,.20,.37,.045);
                take.stage.setBlockState(pos,Blocks.AIR.getDefaultState(),3);
            }
            Island.column(take.stage,take.center+x,FLOOR,z,Math.max(1,Island.courtDepth(x,z+FinaleStory.OFFSET)),true);
            int top=ArenaLayout.columnTop(x,z+FinaleStory.OFFSET);
            for(int y=1;y<=top;y++){
                var above=pos.up(y);
                var cap=take.stage.getBlockState(above);
                if(!cap.isAir()){
                    if(take.debris.size()>=128 || y%3!=1) {
                        take.stage.setBlockState(above,Blocks.AIR.getDefaultState(),2);
                        continue;
                    }
                    var piece=FallingBlockEntity.spawnFromBlock(take.stage,above,cap);
                    piece.dropItem=false;
                    take.debris.add(piece);
                }
            }
        }
        take.debris.removeIf(Entity::isRemoved);
    }

    private static void soar(ServerPlayerEntity player,Take take){
        int tick=++take.ticks;
        if(tick<=64 && tick%2==0) {
            for(int i=0;i<2 && take.row<=LAST_ROW;i++)collapse(take,take.row++);
        }
        double t=tick/20d;
        if(tick==(int)(FlightPath.HIGH_SHOT*20)){
            clearRun(take);
            SolarBattle.clearAbandonedBosses(take.stage,take.center);
        }
        var target=FlightPath.rider(t,take.launchX,take.launchY,take.launchZ);
        if(t<FlightPath.LAND){
            take.anchor.setPosition(take.center+target.x(),target.y()-.25,target.z());
            var path=FlightPath.direction(t,take.launchX,take.launchY,take.launchZ);
            take.anchor.setYaw((float)Math.toDegrees(Math.atan2(-path.x(),path.z())));
            if(player.getVehicle()!=take.anchor)player.startRiding(take.anchor,true);
        }else if(tick==(int)(FlightPath.LAND*20)){
            player.stopRiding();
            player.teleport(take.stage,take.center+target.x(),target.y()+.05,target.z(),180,0);
            take.anchor.discard();
        }
        if(tick%40==0)ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.FLIGHT,take.center,take.launchX,take.launchY,take.launchZ,tick));
        if(t>=FlightPath.END) {
            for(int x=-12;x<=12;x++)for(int z=18;z<=51;z++)
                block(take,x,250,z,Registries.BLOCK.get(Identifier.of("minecraft","barrier")).getDefaultState());
            take.solar=new SolarBattle();
            ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.BATTLE,take.center,0,0,0,0));
            if(!take.solar.start(player,take.stage,take.center))finish(player,End.LOST);
        }
    }

    private static void clearDebris(Take take) {
        for(var debris:take.debris)debris.discard();
        take.debris.clear();
    }

    private static void clearRun(Take take) {
        clearDebris(take);
        var pos=new BlockPos.Mutable();
        for(int z=FIRST_ROW;z<=LAST_ROW;z++) for(int x=-FinaleStory.HALF_WIDTH;x<=FinaleStory.HALF_WIDTH;x++){
            int row=z+FinaleStory.OFFSET;
            int top=FLOOR+ArenaLayout.columnTop(x,row);
            for(int y=FLOOR-Island.courtDepth(x,row);y<=top;y++) {
                pos.set(take.center+x,y,z);
                if(!take.stage.isAir(pos))take.stage.setBlockState(pos,Blocks.AIR.getDefaultState(),2);
            }
        }
    }

    private static WayHome.Phase phaseOf(Take take){
        if(take.film)return WayHome.Phase.TEST;
        if(take.escape!=null)return WayHome.Phase.ESCAPE;
        if(take.aftermath)return WayHome.Phase.COURT;
        if(take.solar==null)return WayHome.Phase.ASCENT;
        return take.solar.victoryTicks>=0?WayHome.Phase.ESCAPE:WayHome.Phase.SUMMIT;
    }

    public static boolean leaveStage(ServerPlayerEntity player){
        if(!isStaged(player))return false;
        finish(player,End.LEFT);
        return true;
    }

    public static void returnToCourt(ServerPlayerEntity player){
        RETURN_ON_JOIN.add(player.getUuid());
    }

    private static void goHome(ServerPlayerEntity player,Take take){
        player.stopRiding();
        for(var pokemon:com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(player)){
            var entity=pokemon.getEntity();
            if(entity!=null && entity.getWorld()==take.stage)pokemon.recall();
        }
        var home=take.home;
        String from=home==null?null:home.world.getRegistryKey().getValue().toString();
        if(WayHome.point(from,null)==WayHome.Point.STARTED)
            player.teleport(home.world,home.x,home.y,home.z,home.yaw,home.pitch);
        else dev.empyrean.trial.Trials.goHome(player);
        player.fallDistance=0;
    }

    public static void left(ServerPlayerEntity player){
        RETURN_ON_JOIN.remove(player.getUuid());
        COURTS.remove(player.getUuid());
        finish(player,End.DISCONNECTED);
    }

    private static void finish(ServerPlayerEntity player,End end){
        PENDING.remove(player.getUuid());
        var take=ACTIVE.remove(player.getUuid());
        if(take==null)return;
        player.fallDistance=0;
        if(take.anchor!=null)take.anchor.discard();
        if(take.solar!=null){
            take.solar.clean();
            if(take.solar.victoryTicks<0 && end!=End.DISCONNECTED)take.solar.restore(player);
        }
        if(ServerPlayNetworking.canSend(player,FinalePacket.TYPE))
            ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.STOP,take.center,0,0,0,0));
        boolean owed=take.story && dev.empyrean.trial.Trials.summitPending(player);
        boolean resumable=WayHome.next(phaseOf(take),end,owed)==WayHome.Next.RESUME;
        if(take.story && !take.preview && WayHome.keepsAscent(phaseOf(take),end))dev.empyrean.trial.Trials.keepAscent(player);
        dev.empyrean.trial.Trials.endRehearsal(player);
        if(end==End.WON){
            COURTS.remove(player.getUuid());
            player.stopRiding();
            dev.empyrean.trial.Trials.completeSummit(player);
        }else if(!resumable && (player.getServerWorld()==take.stage || end==End.DIED)){
            goHome(player,take);
        }
        if(take.film){

            int y=(int)Math.floor(SolarBattle.Y)-1;
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)
                take.stage.setBlockState(new BlockPos(take.center+x,y,(int)SolarBattle.ALLY_Z+z),Blocks.AIR.getDefaultState(),3);
            return;
        }
        clearRun(take);
        for(int z=18;z<=51;z++)for(int x=-12;x<=12;x++)
            for(int y=FLOOR+164;y<=FLOOR+170;y++)
                block(take,x,y,z,Blocks.AIR.getDefaultState());
        if(take.escape!=null || take.aftermath){
            CrashArena.removeTargets(take.stage,take.center);
            CrashArena.removeEmpyrean(take.stage,take.center,player.getUuid());
            if(!resumable)CrashArena.clear(take.stage,take.center);
        }
    }

    static final double CHASE_Y=292, CHASE_Z=30;

    private static void startEscape(ServerPlayerEntity player,Take take){
        if(take.solar!=null){
            take.solar.clean();
            take.solar=null;
        }
        if(take.story && !take.preview)dev.empyrean.trial.Trials.markSummitPending(player);
        take.escape=new EscapeSequence(player.getUuid().getMostSignificantBits()^player.getServer().getTicks());
        if(take.anchor!=null)take.anchor.discard();
        take.anchor=new ArmorStandEntity(take.stage,take.center+.5,CHASE_Y,CHASE_Z);
        take.anchor.setNoGravity(true);
        take.anchor.setInvisible(true);
        take.anchor.setInvulnerable(true);
        take.stage.spawnEntity(take.anchor);
        player.stopRiding();
        player.teleport(take.stage,take.center+.5,CHASE_Y,CHASE_Z,180,0);
        player.startRiding(take.anchor,true);
        sendScene(player,take,FinalePacket.ESCAPE,0);
        sendSync(player,take.escape);
    }

    private static void sendSync(ServerPlayerEntity player,EscapeSequence escape){
        if(!ServerPlayNetworking.canSend(player,EscapePackets.Sync.ID))return;
        ServerPlayNetworking.send(player,new EscapePackets.Sync(escape.count(),(int)Math.round(escape.script.pacing*100),
            (int)Math.round(escape.slow*100),(int)Math.round(escape.story()*1000),(int)Math.round(escape.beatStart*1000),
            escape.openFor(),escape.attempt()));
    }

    private static void tickEscape(ServerPlayerEntity player,Take take){
        var escape=take.escape;
        if(take.anchor!=null && player.getVehicle()!=take.anchor)player.startRiding(take.anchor,true);
        var stage=escape.stage;
        int signal=escape.tick();
        if(stage==EscapeSequence.Stage.CHASE && (signal!=Integer.MIN_VALUE || escape.ticks%10==0))sendSync(player,escape);
        if(signal>=0){
            sendCue(player,new EscapePackets.Cue(signal,escape.direction(signal),escape.window(signal),
                EscapePackets.Cue.PROMPT,escape.attempt()));
        }else if(signal!=Integer.MIN_VALUE){
            sendResult(player,escape,EscapeSequence.decode(signal));
        }
        if(stage==EscapeSequence.Stage.CHASE && escape.stage==EscapeSequence.Stage.DIVE){
            sendScene(player,take,FinalePacket.DIVE,0);
        }else if(escape.stage==EscapeSequence.Stage.DONE){
            land(player,take);
        }else if((escape.stage==EscapeSequence.Stage.CHASE?escape.ticks:escape.diveTicks)%40==0){
            sendScene(player,take,escape.stage==EscapeSequence.Stage.CHASE?FinalePacket.ESCAPE:FinalePacket.DIVE,
                escape.stage==EscapeSequence.Stage.CHASE?escape.ticks:escape.diveTicks);
        }
    }

    private static void escapeInput(ServerPlayerEntity player,EscapePackets.Input input){
        var take=ACTIVE.get(player.getUuid());
        if(take==null || take.escape==null || input.direction()<0 || input.direction()>3)return;
        int index=take.escape.prompt();
        var result=take.escape.input(input.index(),input.direction());
        if(result!=EscapeSequence.Result.NONE)sendSync(player,take.escape);
        if(result==EscapeSequence.Result.DODGED){
            sendCue(player,new EscapePackets.Cue(index,input.direction(),0,EscapePackets.Cue.DODGED,take.escape.attempt()));
        }else if(result!=EscapeSequence.Result.NONE){
            sendResult(player,take.escape,result,index);
        }
    }

    private static void sendResult(ServerPlayerEntity player,EscapeSequence escape,EscapeSequence.Result result){
        sendResult(player,escape,result,escape.prompt());
    }

    private static void sendResult(ServerPlayerEntity player,EscapeSequence escape,EscapeSequence.Result result,int index){
        int code=result==EscapeSequence.Result.RESTART?EscapePackets.Cue.RESTART:EscapePackets.Cue.HIT;
        sendCue(player,new EscapePackets.Cue(index,-1,0,code,escape.attempt()));
        if(result==EscapeSequence.Result.RESTART)
            SolarBattle.message(player,"message.empyrean_trial.rayquaza_is_struck_too_many");
    }

    private static void sendCue(ServerPlayerEntity player,EscapePackets.Cue cue){
        if(ServerPlayNetworking.canSend(player,EscapePackets.Cue.ID))ServerPlayNetworking.send(player,cue);
    }

    private static void sendScene(ServerPlayerEntity player,Take take,int phase,int age){
        if(!ServerPlayNetworking.canSend(player,FinalePacket.TYPE))return;
        double[] at=phase==FinalePacket.AFTERMATH?CrashArena.crater(take.center):new double[]{take.center+.5,CHASE_Y,CHASE_Z};
        ServerPlayNetworking.send(player,new FinalePacket(phase,take.center,at[0]-take.center,at[1],at[2],age));
    }

    private static void land(ServerPlayerEntity player,Take take){
        take.escape=null;
        if(take.anchor!=null){
            player.stopRiding();
            take.anchor.discard();
            take.anchor=null;
        }
        CrashArena.build(take.stage,take.center);
        CrashArena.placeWaystone(take.stage,take.center);
        CrashArena.placeTarget(take.stage,take.center);
        CrashArena.spawnEmpyrean(take.stage,take.center,player.getUuid());
        var at=CrashArena.landing(take.center);
        player.setVelocity(0,0,0);
        player.teleport(take.stage,at[0],at[1],at[2],0,8);
        player.fallDistance=0;
        take.aftermath=true;
        take.aftermathTicks=0;
        dev.empyrean.trial.Trials.beginAftermath(player,!take.story || take.preview);
        sendScene(player,take,FinalePacket.AFTERMATH,0);
    }

    public static boolean beginCapture(ServerPlayerEntity player){
        var take=ACTIVE.get(player.getUuid());
        if(take==null || !take.aftermath || take.captured || take.captureTicks>=0)return false;
        CrashArena.removeTargets(take.stage,take.center);
        take.captureTicks=0;
        player.teleport(take.stage,take.center+.5,CrashArena.FLOOR+1,CrashArena.CENTER_Z-6.5,0,0);
        sendScene(player,take,FinalePacket.CAPTURE,0);
        return true;
    }

    private static void tickAftermath(ServerPlayerEntity player,Take take){
        int t=++take.aftermathTicks;
        if(take.captureTicks>=0){
            int frame=++take.captureTicks;
            player.setVelocity(0,0,0);
            if(player.squaredDistanceTo(take.center+.5,CrashArena.FLOOR+1,CrashArena.CENTER_Z-6.5)>.16)
                player.teleport(take.stage,take.center+.5,CrashArena.FLOOR+1,CrashArena.CENTER_Z-6.5,0,0);
            if(frame==FinalePacket.CHANGE_TICK)CrashArena.removeEmpyrean(take.stage,take.center,player.getUuid());
            if(frame>=FinalePacket.CAPTURE_TICKS){
                take.captureTicks=-1;
                take.captured=true;
                dev.empyrean.trial.Trials.finishCapture(player);
                sendScene(player,take,FinalePacket.CAPTURE,-1);
            }
        }
        var at=CrashArena.landing(take.center);
        if(player.getY()<CrashArena.FLOOR-4 || Math.abs(player.getX()-take.center)>CrashArena.RADIUS+3){
            player.teleport(take.stage,at[0],at[1],at[2],0,8);
            player.fallDistance=0;
        }

        if(t>=20 && t%20==0 && !take.captured && take.captureTicks<0 && !CrashArena.oneTarget(take.stage,take.center))
            CrashArena.placeTarget(take.stage,take.center);
        if(t%40==0){
            var box=new net.minecraft.util.math.Box(take.center-CrashArena.RADIUS,CrashArena.FLOOR-4,CrashArena.CENTER_Z-CrashArena.RADIUS,
                take.center+CrashArena.RADIUS,CrashArena.FLOOR+10,CrashArena.CENTER_Z+CrashArena.RADIUS);
            if(!take.captured && take.captureTicks<0 && take.stage.getEntitiesByClass(com.cobblemon.mod.common.entity.pokemon.PokemonEntity.class,box,
                    CrashArena::isWoundedEmpyrean).isEmpty())
                CrashArena.spawnEmpyrean(take.stage,take.center,player.getUuid());
            sendScene(player,take,FinalePacket.AFTERMATH,t);
        }
    }

    private static void resumeAftermath(ServerPlayerEntity player){
        if(ACTIVE.containsKey(player.getUuid()))return;
        var world=player.getServer().getWorld(STAGE);
        if(world==null)return;
        int center=0;
        while(occupied(center))center+=192;
        var take=new Take(center,null,world);
        take.story=true;
        ACTIVE.put(player.getUuid(),take);
        player.stopRiding();
        land(player,take);
    }

    public static void rewardsCollected(ServerPlayerEntity player){
        var take=ACTIVE.get(player.getUuid());
        if(take!=null && take.aftermath)CrashArena.placeWaystone(take.stage,take.center);
    }

    public static void talkAtCrater(ServerPlayerEntity player,Entity target){
        var take=ACTIVE.get(player.getUuid());

        if(take!=null && take.aftermath && !take.captured && take.captureTicks<0
                && target.getWorld()==take.stage && target.getCommandTags().contains(CrashArena.TARGET)
                && target.squaredDistanceTo(take.center+.5,CrashArena.FLOOR,CrashArena.CENTER_Z+.5)<.01
                && player.squaredDistanceTo(target)<=81)dev.empyrean.trial.Trials.talkToFallen(player);
    }

    public static boolean isWoundedEmpyrean(com.cobblemon.mod.common.entity.pokemon.PokemonEntity entity){
        return CrashArena.isWoundedEmpyrean(entity);
    }

    public static boolean isWoundedEmpyrean(com.cobblemon.mod.common.pokemon.Pokemon pokemon){
        return CrashArena.isWoundedEmpyrean(pokemon);
    }

    public static void talkToFallen(ServerPlayerEntity player,com.cobblemon.mod.common.entity.pokemon.PokemonEntity entity){
        var take=ACTIVE.get(player.getUuid());
        var owner=entity.getPokemon().getPersistentData().getUuid(CrashArena.OWNER);
        if(take==null || !take.aftermath || !player.getUuid().equals(owner) || player.squaredDistanceTo(entity)>64)return;
        if(take.captureTicks<0 && !take.captured)dev.empyrean.trial.Trials.talkToFallen(player);
    }

    public static boolean useWaystone(ServerPlayerEntity player,BlockPos pos){
        var take=ACTIVE.get(player.getUuid());
        if(take==null || !take.aftermath || !CrashArena.isWaystone(take.center,pos))return false;
        if(!take.captured){
            SolarBattle.message(player,"message.empyrean_trial.speak_with_empyrean_first");
            return true;
        }
        finish(player,take.story && !take.preview?End.WON:End.LEFT);
        return true;
    }

    public static int testLeap(ServerPlayerEntity player){
        if(ACTIVE.containsKey(player.getUuid())){
            SolarBattle.message(player,"message.empyrean_trial.an_ascent_is_already_active");
            return 0;
        }
        if(!begin(player,true))return 0;
        ACTIVE.get(player.getUuid()).preview=true;
        return 1;
    }

    public static int testSunfire(ServerPlayerEntity player,boolean intercept){
        var world=player.getServer().getWorld(STAGE);
        if(ACTIVE.containsKey(player.getUuid())){
            SolarBattle.message(player,"message.empyrean_trial.an_ascent_is_already_active");
            return 0;
        }
        if(world==null || !ServerPlayNetworking.canSend(player,FinalePacket.TYPE))return 0;

        int center=192*40;
        while(occupied(center))center+=192;
        var take=new Take(center,returnPoint(player),world);
        take.film=true;
        take.intercept=intercept;
        ACTIVE.put(player.getUuid(),take);
        var barrier=Registries.BLOCK.get(Identifier.of("minecraft","barrier")).getDefaultState();
        int y=(int)Math.floor(SolarBattle.Y)-1;
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)world.setBlockState(new BlockPos(center+x,y,(int)SolarBattle.ALLY_Z+z),barrier,3);
        player.stopRiding();
        player.teleport(world,center+.5,y+1,SolarBattle.ALLY_Z+.5,180,0);
        player.fallDistance=0;
        ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.BATTLE,center,0,0,0,0));
        ServerPlayNetworking.send(player,new FinalePacket(FinalePacket.CUE,center,
            SolarBattle.allyX(0),SolarBattle.Y,SolarBattle.ALLY_Z,intercept?SolarBattle.SUN:SolarBattle.SUNFIRE));
        return 1;
    }

    public static int testEscape(ServerPlayerEntity player,boolean story){
        return rehearseEnding(player,story,false);
    }

    public static int testCapture(ServerPlayerEntity player){
        return rehearseEnding(player,false,true);
    }

    private static int rehearseEnding(ServerPlayerEntity player,boolean story,boolean capture){
        if(ACTIVE.containsKey(player.getUuid())){
            SolarBattle.message(player,"message.empyrean_trial.an_ascent_is_already_active");
            return 0;
        }
        var world=player.getServer().getWorld(STAGE);
        if(world==null || !ServerPlayNetworking.canSend(player,FinalePacket.TYPE))return 0;
        int center=0;
        while(occupied(center))center+=192;
        var take=new Take(center,returnPoint(player),world);
        take.story=story;
        take.preview=true;
        ACTIVE.put(player.getUuid(),take);
        if(capture)land(player,take);
        else startEscape(player,take);
        return 1;
    }
}
