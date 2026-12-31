package dev.empyrean.trial;

import com.cobblemon.mod.common.battles.interpreter.instructions.MissInstruction;
import com.cobblemon.mod.common.battles.interpreter.instructions.MoveInstruction;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.api.events.battles.BattleStartedEvent;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import dev.empyrean.trial.ascension.Ascension;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.registry.Registries;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.util.math.random.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.empyrean.trial.finale.Finale;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class Trials {
    public static final int OUTSIDE = 0, ORB = 1, STAIRS = 2, AUDIENCE = 3, BATTLE = 4,
        ORIGIN = 5, KNEELING = 6, BLESSING = 7, COMPLETE = 8, INTERMISSION = 9, CONVERGENCE = 10, BALM = 11,

        AFTERMATH = 12, ARRIVAL = 13;
    public static final int ARRIVAL_TICKS=172;
    private static final int NORMAL=0, FIRE=1, WATER=2, GOSPEL=3, ORIGIN_FORM=4, GRASS=5;
    private static final int GOSPEL_REVEAL=144, FAINT_BEAT=59;
    private static final int SETTLE_TICKS=10, SETTLE_LIMIT=100;
    private static final String OWNER = BossTags.OWNER;
    private static final Logger LOG = LoggerFactory.getLogger("EmpyreanTrial");
    private static final Gson GSON = new GsonBuilder().create();
    private static final int ENTRY_Y=ArenaLayout.ENTRY_Y, ENTRY_Z=ArenaLayout.ENTRY_Z, ARENA_Y=ArenaLayout.ARENA_Y;
    private static final int HALL_REVISION=8;
    private static final Identifier HALL_TEMPLATE=TrialMod.id("hall");
    private static final int BOSS_Z = ArenaLayout.BOSS_Z, CHALLENGER_Z = ArenaLayout.CHALLENGER_Z;

    private static final List<String> INTRO = List.of(
        "story.empyrean_trial.thy_flute_has_pierced_the",
        "story.empyrean_trial.if_thou_hast_come_to");
    private static final List<String> GREETING = List.of(
        "story.empyrean_trial.thou_standest_before_arceus_didst",
        "story.empyrean_trial.face_me_as_i_am");
    private static final List<String> GOSPEL_GREETING = List.of(
        "story.empyrean_trial.flame_and_flood_did_not");
    private static final List<String> POST_GRASS = List.of(
        "story.empyrean_trial.even_verdure_yields_to_thee",
        "story.empyrean_trial.now_let_them_rest_i",
        "story.empyrean_trial.take_the_balm_find_thy");
    private static final int POST_GRASS_LINE_TICKS=54;
    private static final List<String> ORIGIN_GREETING = List.of(
        "story.empyrean_trial.time_space_and_distortion_have");

    private static final List<String> FALLEN = List.of(
        "story.empyrean_trial.thou_and_the_serpent_of",
        "story.empyrean_trial.the_storm_i_raised_has",
        "story.empyrean_trial.thou_hast_bested_every_form");
    private static final String FAREWELL =
        "story.empyrean_trial.go_now_challenger_the_waystone";

    private static final List<String> REWARD = List.of(
        "story.empyrean_trial.thou_hast_brought_me_to",
        "story.empyrean_trial.hear_them_now_from_every",
        "story.empyrean_trial.when_i_rise_as_empyrean");

    private static final class Session {
        int slot, phase, page, hallRevision;
        int form;
        boolean visited;
        boolean rematch;
        int blessings, rematchWins;
        transient int beatAt;
        transient int settleBy;
        transient boolean convergenceStarted;
        transient boolean unionSpoken;
        transient UUID battlePermit;
        transient int spoken;
        transient int nextVoiceTick;
        transient int nextGrassLine;
        transient boolean preparedGospel;
        transient boolean gospelPoseStarted;
        transient GospelBalmEncounter balm;
        transient boolean awaitingBalmGuide;
        transient int arrivalUntil;
        transient TrialPackets.Veil veil;
        transient int faintAt;
        transient float hover;
        String previousWorld;
        double previousX,previousY,previousZ;
        float previousYaw,previousPitch;
        boolean awarded;

        boolean betaPending,stonePending;
        int trophiesPending;

        boolean plushDelivered;
        transient boolean plushReminder;

        boolean summitPending;

        boolean ascentKept;

        boolean homeward;
        transient boolean died;

        int rehearsalFrom=-1;
        transient UUID npc;
        transient UUID battle;
        transient int serial;
        transient int kneelAt;
        transient long lastAdvance;

        boolean introSeen;

        transient int introAt;

        int transform;

        transient int transformAt;
        transient boolean transformRecalled, transformMorphed, transformSummoned;
        double x() { return ArenaLayout.laneCenter(slot); }
    }
    private static final class SaveData {
        int nextSlot;
        Map<UUID,Session> players=new LinkedHashMap<>();
    }
    private static SaveData data=new SaveData();
    private static boolean dirty;
    private record Ending(UUID owner,UUID battle,int readyTick) {}
    private static final Queue<Ending> ENDINGS=new ConcurrentLinkedQueue<>();
    private static final Queue<PokemonEntity> LOADED_BOSSES=new ArrayDeque<>();

    public static void load(MinecraftServer server) {
        data=new SaveData();
        dirty=false;
        ENDINGS.clear();
        Path file=file(server);
        if (!Files.isRegularFile(file)) return;
        try (var src=Files.newBufferedReader(file,StandardCharsets.UTF_8)) {
            SaveData loaded=GSON.fromJson(src,SaveData.class);
            if(loaded!=null) data=loaded;
            for(Session s : data.players.values()) {
                if(s.rehearsalFrom>=0) {
                    s.phase=s.rehearsalFrom;
                    s.rehearsalFrom=-1;
                    s.page=0;
                }
                if(s.transform!=0)abandonTransform(s);
                if(s.phase==BATTLE || s.phase==ORIGIN || s.phase==INTERMISSION || s.phase==CONVERGENCE) {
                    if(s.phase==BATTLE || s.phase==ORIGIN)s.homeward=true;
                    if(s.phase==BATTLE && isPlateForm(s.form))s.form=NORMAL;
                    s.phase=s.phase==INTERMISSION&&s.form==GOSPEL?BALM:STAIRS;
                    s.page=0;
                }
                if(s.phase==AUDIENCE) { s.phase=STAIRS; s.page=0; }
                if(s.phase==BLESSING) { s.phase=KNEELING; s.page=0; }
            }
            LOG.info("Loaded {} Empyrean trial records",data.players.size());
        } catch(Exception error) {

            LOG.error("Could not read the Empyrean trial progress file; it was kept as {}.corrupt",file,error);
            try {
                Files.move(file,file.resolveSibling(file.getFileName()+".corrupt"),StandardCopyOption.REPLACE_EXISTING);
            } catch(Exception moveError) {
                LOG.error("Could not set the unreadable progress file aside",moveError);
            }
            data=new SaveData();
        }
    }

    public static void shutdown(MinecraftServer server) {

        for(var s:data.players.values()) {
            removeBoss(server,s);
            closeBalm(s);
        }
        for(var key:List.of(TrialMod.REALM,Finale.STAGE)) {
            var world=server.getWorld(key);
            if(world==null)continue;
            var pokemon=new ArrayList<PokemonEntity>();
            for(var entity:world.iterateEntities())
                if(entity instanceof PokemonEntity p && p.getOwnerUuid()==null &&
                    (keepTrialActor(p) || Finale.isWoundedEmpyrean(p) || p.getCommandTags().contains("empyrean_invocation")))
                    pokemon.add(p);
            pokemon.forEach(Entity::discard);
        }
        save(server);
    }

    public static void unload(MinecraftServer server) {
        data=new SaveData();
        dirty=false;
        ENDINGS.clear();
        LOADED_BOSSES.clear();
    }

    static void saveSoon() {
        dirty=true;
    }

    private static Path file(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("empyrean_trial.json");
    }

    public static void save(MinecraftServer server) {
        dirty=false;
        Path file=file(server);
        Path stage=file.resolveSibling(file.getFileName()+".new");
        try {
            Files.writeString(stage,GSON.toJson(data),StandardCharsets.UTF_8);
            try {
                Files.move(stage,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } catch(AtomicMoveNotSupportedException ignored) {
                Files.move(stage,file,StandardCopyOption.REPLACE_EXISTING);
            }
        } catch(Exception error) {
            dirty=true;
            LOG.error("Could not record Empyrean trial progress",error);
        }
    }

    private static boolean inside(ServerPlayerEntity player) {
        return player.getServerWorld().getRegistryKey().equals(TrialMod.REALM);
    }

    public static boolean isTrialWorld(RegistryKey<World> key) {
        return WayHome.isTrial(key.getValue().toString());
    }

    private static void rememberReturn(ServerPlayerEntity player,Session session) {
        if(isTrialWorld(player.getServerWorld().getRegistryKey())) {

            var home=dev.empyrean.trial.finale.Finale.homeOf(player);
            if(home!=null) {
                session.previousWorld=home.world().getRegistryKey().getValue().toString();
                session.previousX=home.x();session.previousY=home.y();session.previousZ=home.z();
                session.previousYaw=home.yaw();session.previousPitch=home.pitch();
            }
            return;
        }
        session.previousWorld=player.getServerWorld().getRegistryKey().getValue().toString();
        session.previousX=player.getX();session.previousY=player.getY();session.previousZ=player.getZ();
        session.previousYaw=player.getYaw();session.previousPitch=player.getPitch();
    }

    private static ServerWorld returnWorld(net.minecraft.server.MinecraftServer server,Session s) {
        if(s.previousWorld==null)return null;
        var id=Identifier.tryParse(s.previousWorld);
        var world=id==null?null:server.getWorld(RegistryKey.of(RegistryKeys.WORLD,id));
        return world==null || isTrialWorld(world.getRegistryKey()) ? null : world;
    }

    public static void sendHome(ServerPlayerEntity player) {
        var home=player.getServer().getOverworld();
        var bed=player.getSpawnPointPosition();
        if(bed!=null && World.OVERWORLD.equals(player.getSpawnPointDimension())) {
            var state=home.getBlockState(bed);
            if(state.getBlock() instanceof net.minecraft.block.BedBlock) {
                var wake=net.minecraft.block.BedBlock.findWakeUpPosition(net.minecraft.entity.EntityType.PLAYER,home,bed,
                    state.get(net.minecraft.block.BedBlock.FACING),player.getSpawnAngle());
                if(wake.isPresent()) {
                    var at=wake.get();
                    player.teleport(home,at.x,at.y,at.z,player.getSpawnAngle(),0);
                    player.fallDistance=0;
                    return;
                }
            }
        }
        var spawn=home.getSpawnPos();
        player.teleport(home,spawn.getX()+.5,spawn.getY()+1,spawn.getZ()+.5,0,0);
        player.fallDistance=0;
    }

    static boolean inIntro(Entity entity) {
        if(!(entity instanceof ServerPlayerEntity player))return false;
        var session=data.players.get(player.getUuid());
        return session!=null && (session.introAt!=0 || session.transformAt!=0) && inside(player);
    }

    static boolean balmParticipant(PlayerEntity player) {
        if(!(player instanceof ServerPlayerEntity serverPlayer) || !inside(serverPlayer))return false;
        var session=data.players.get(player.getUuid());
        return session!=null&&session.phase==BALM;
    }

    static boolean protectBalmActor(LivingEntity entity) {
        if(entity instanceof ServerPlayerEntity player)return balmParticipant(player);
        if(!(entity instanceof PokemonEntity boss) || !(boss.getWorld() instanceof ServerWorld world)
                || !world.getRegistryKey().equals(TrialMod.REALM) || !isBoss(boss))return false;
        var owner=boss.getPokemon().getPersistentData().getUuid(OWNER);
        var session=data.players.get(owner);
        return session!=null && session.phase==BALM && boss.getUuid().equals(session.npc);
    }

    public static boolean keepTrialActor(PokemonEntity entity) {
        return isBoss(entity) || (entity.getWorld().getRegistryKey().equals(Finale.STAGE)
            && entity.getPokemon().getPersistentData().containsUuid("arceus_trial_solar_owner"));
    }

    public static boolean isBoss(PokemonEntity pokemon) {
        return pokemon.getPokemon().getPersistentData().contains(OWNER);
    }

    public static void entityLoaded(Entity entity,ServerWorld world) {
        if(world.getRegistryKey().equals(TrialMod.REALM) && entity instanceof PokemonEntity boss && isBoss(boss)) {
            LOADED_BOSSES.add(boss);
        }
    }

    static boolean canPlayFlute(ServerPlayerEntity player) {
        if (BattleRegistry.getBattleByParticipatingPlayer(player)!=null) {
            message(player,"message.empyrean_trial.the_flute_is_silent_during");
            return false;
        }
        var server=player.getServer();
        if(server==null || server.getWorld(TrialMod.REALM)==null) {
            message(player,"message.empyrean_trial.the_door_to_the_empyrean");
            return false;
        }
        Session current=data.players.get(player.getUuid());
        return !inside(player) || current!=null && current.phase!=ARRIVAL && current.phase!=ORB && current.phase!=CONVERGENCE && current.phase!=INTERMISSION && current.phase!=BALM;
    }

    public static boolean startFlute(ServerPlayerEntity player) {
        if(!canPlayFlute(player))return false;
        player.getServerWorld().playSoundFromEntity(null,player,TrialMod.SOUNDS.get("flute"),SoundCategory.PLAYERS,.86f,1);
        return true;
    }

    static boolean finishFlute(ServerPlayerEntity player,Hand hand,ItemStack stack,boolean encore) {
        if(!player.isAlive() || player.isSpectator() || stack.isEmpty() || player.getStackInHand(hand)!=stack || !canPlayFlute(player))return false;
        deliverPendingRewards(player);

        if(Finale.leaveStage(player))return true;
        Session session=data.players.computeIfAbsent(player.getUuid(),key->{
            var s=new Session();
            s.slot=data.nextSlot++;
            return s;
        });
        if(inside(player)) {
            leave(player,session,false);
            return true;
        }
        rememberReturn(player,session);
        if(summitPending(player)) {
            wearFlute(player,hand,stack);
            Finale.returnToCourt(player);
            save(player.getServer());
            return true;
        }
        if(!session.ascentKept){
            session.rematch=session.awarded && encore;
            session.blessings=0;
        }
        enter(player,session,hand,stack);
        return true;
    }

    private static void enter(ServerPlayerEntity player,Session session,Hand hand,ItemStack held) {
        var world=player.getServer().getWorld(TrialMod.REALM);
        IntroChamber.removeLegacy(world,session.x());
        session.form=NORMAL;
        session.beatAt=0;
        session.convergenceStarted=false;
        session.veil=null;
        session.faintAt=0;
        session.preparedGospel=false;
        session.introSeen=session.rematch;
        session.introAt=0;
        if(!session.visited && session.phase<=ORB) {
            session.phase=ORB;
            session.page=0;
            IntroChamber.enter(world,player,session.x());
        } else if(session.ascentKept) {

            session.ascentKept=false;
            session.phase=KNEELING;
            session.page=0;
            session.form=ORIGIN_FORM;
            buildHall(world,session);
            enthrone(player,session,ORIGIN_FORM);
            session.kneelAt=player.getServer().getTicks()+10;
            goStairs(player,session);
        } else {
            session.visited=true;
            session.phase=STAIRS;
            buildHall(world,session);
            enthrone(player,session,NORMAL);
            if(session.rematch) {
                player.teleport(world,session.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,-7);
                Tips.urgent(player,Tips.REWARD,"trial.encore.start");
                startWhenSettled(player,session);
            } else goStairs(player,session);
        }
        wearFlute(player,hand,held);
        save(player.getServer());
        sync(player,session);
    }

    private static void wearFlute(ServerPlayerEntity player,Hand hand,ItemStack stack) {
        if(!TrialMod.isFlute(stack) || !stack.isDamageable())return;
        int damage=stack.getDamage()+1;
        if(damage>=stack.getMaxDamage()) {
            player.sendEquipmentBreakStatus(stack.getItem(),LivingEntity.getSlotForHand(hand));
            stack.decrement(1);
            message(player,"message.empyrean_trial.the_flute_s_last_note");
        } else {
            stack.setDamage(damage);
        }
    }

    public static void join(ServerPlayerEntity player) {
        Session s=data.players.get(player.getUuid());
        if(s!=null && s.awarded)grantTrialClear(player);
        if(s==null || !inside(player) || s.homeward)return;
        IntroChamber.removeLegacy(player.getServerWorld(),s.x());
        if(s.phase==BALM) {
            buildHall(player.getServerWorld(),s);
            beginBalm(player,s);
            return;
        }
        if(s.phase==ORB) {
            IntroChamber.enter(player.getServerWorld(),player,s.x());
        } else {
            boolean oldStairs=s.hallRevision<7 && s.phase==STAIRS && player.getZ()<25;
            buildHall(player.getServerWorld(),s);
            if(oldStairs)goStairs(player,s);
            if(s.phase==BATTLE||s.phase==ORIGIN||s.phase==AUDIENCE||s.phase==ARRIVAL) s.phase=STAIRS;
            enthrone(player,s,s.phase==KNEELING||s.phase==COMPLETE?ORIGIN_FORM:s.form);
            if(s.phase==KNEELING)s.kneelAt=player.getServer().getTicks()+10;
        }
        sync(player,s);
    }

    public static void disconnect(ServerPlayerEntity player) {
        var s=data.players.get(player.getUuid());
        if(s==null)return;
        if(inside(player) && WayHome.next(phaseOf(s),WayHome.End.DISCONNECTED,false)==WayHome.Next.HOME)s.homeward=true;

        if(s.introAt!=0){s.introAt=0;s.introSeen=true;}

        if(s.transform!=0)abandonTransform(s);
        closeBalm(s);
        if(s.battle==null && player.getServer()!=null) removeBoss(player.getServer(),s);
        if(s.phase==INTERMISSION && s.form==GOSPEL) {
            s.phase=BALM;
            s.beatAt=0;
            s.page=0;
        } else if(s.phase==AUDIENCE||s.phase==CONVERGENCE) {
            s.phase=STAIRS;
            s.beatAt=0;
        }
        if(s.phase==BLESSING) s.phase=KNEELING;
        if(s.settleBy!=0) {
            s.settleBy=0;
            s.beatAt=0;
        }
        s.veil=null;
        s.faintAt=0;
        if(player.getServer()!=null)save(player.getServer());
    }

    private static WayHome.Phase phaseOf(Session s) {
        return switch(s.phase) {
            case ORB -> WayHome.Phase.ORB;
            case BALM -> WayHome.Phase.BALM;
            case INTERMISSION, CONVERGENCE -> WayHome.Phase.SCENE;
            case BATTLE -> s.form==GOSPEL?WayHome.Phase.GOSPEL:WayHome.Phase.PLATES;
            case ORIGIN -> WayHome.Phase.ORIGIN;
            default -> WayHome.Phase.HALL;
        };
    }

    static void respawned(ServerPlayerEntity old,ServerPlayerEntity player,boolean alive) {
        var s=data.players.get(player.getUuid());
        if(alive || s==null || !inside(old))return;
        s.homeward=s.died=true;
    }

    private static void sendHomeward(ServerPlayerEntity player,Session s) {
        var battle=s.battle==null?null:BattleRegistry.getBattle(s.battle);
        if(battle!=null && !battle.getEnded())battle.stop();
        boolean fighting=s.phase==BATTLE || s.phase==ORIGIN;
        s.homeward=s.died=false;
        s.battle=null;
        if(fighting || s.phase==BALM)s.phase=STAIRS;
        if(isPlateForm(s.form))s.form=NORMAL;
        leave(player,s,true);
        message(player,"message.empyrean_trial.the_challenge_has_ended_heal");
    }

    public static void goHome(ServerPlayerEntity player) {
        player.stopRiding();
        var s=data.players.get(player.getUuid());
        if(s==null)sendHome(player);
        else leave(player,s,true);
    }

    public static void keepAscent(ServerPlayerEntity player) {
        var s=data.players.get(player.getUuid());
        if(s==null || s.phase!=KNEELING && s.phase!=BLESSING)return;
        s.ascentKept=true;
        saveSoon();
    }

    public static void endRehearsal(ServerPlayerEntity player) {
        var s=data.players.get(player.getUuid());
        if(s==null || s.rehearsalFrom<0)return;
        s.phase=s.rehearsalFrom;
        s.rehearsalFrom=-1;
        s.page=0;
    }

    private static void buildHall(ServerWorld world,Session s) {
        if(s.hallRevision>=HALL_REVISION)return;
        if(s.hallRevision==7) {

            for(int dx=-ArenaLayout.HALF_WIDTH;dx<=ArenaLayout.HALF_WIDTH;dx++)
                for(int z=ArenaLayout.FRONT;z<=ArenaLayout.BACK;z++) {
                    int height=ArenaLayout.columnTop(dx,z);
                    for(int y=1;y<=height;y++)
                        EmpyreanPillar.reconnect(world,new BlockPos((int)Math.floor(s.x())+dx,ARENA_Y+y,z));
                }
            s.hallRevision=HALL_REVISION;
            return;
        }
        var hall=world.getStructureTemplateManager().getTemplate(HALL_TEMPLATE)
            .orElseThrow(()->new IllegalStateException("Missing Empyrean hall template"));
        int center=(int)s.x();
        var corner=new BlockPos(center-ArenaLayout.HALF_WIDTH,ENTRY_Y,ENTRY_Z-7);
        var placement=new StructurePlacementData().setIgnoreEntities(true).setUpdateNeighbors(true);
        replaceOldEntrance(world,center);
        if(!hall.place(world,corner,corner,placement,Random.create(),2)) {
            throw new IllegalStateException("Could not place the Empyrean hall");
        }

        world.setBlockState(returnPedestal(s),EmpyreanWaystone.placed(),2);
        for (int dx=-ArenaLayout.HALF_WIDTH;dx<=ArenaLayout.HALF_WIDTH;dx++) for (int z=ArenaLayout.LANDING;z<=ArenaLayout.BACK;z++) {
            if(z>=ArenaLayout.FRONT && world.getBlockState(new BlockPos(center+dx,ARENA_Y,z)).isOf(TrialMod.MARBLE))
                Island.column(world,center+dx,ARENA_Y,z,Island.courtDepth(dx,z),false);
            var pos=new BlockPos(center+dx,ARENA_Y,z);
            var state=world.getBlockState(pos);
            if(state.isOf(TrialMod.MARBLE))world.setBlockState(pos,ArenaStone.inlaid(state,dx,z),2);

            int top=ArenaLayout.columnTop(dx,z);
            for(int dy=1;dy<=top;dy++) {
                var drum=pos.up(dy);
                var piece=world.getBlockState(drum);
                if(piece.isOf(TrialMod.PILLAR))world.setBlockState(drum,EmpyreanPillar.styled(piece,dx,z,dy),2);
            }
        }
        s.hallRevision=HALL_REVISION;
    }

    private static void replaceOldEntrance(ServerWorld world,int center) {
        int oldY=205;
        for(int x=center-5;x<=center+5;x++)for(int z=-7;z<-4;z++){
            var pos=new BlockPos(x,oldY,z);
            if(world.getBlockState(pos).isOf(TrialMod.MARBLE))world.setBlockState(pos,Blocks.AIR.getDefaultState(),2);
        }
        var oldPedestal=new BlockPos(center+4,oldY+1,-4);
        if(world.getBlockState(oldPedestal).isOf(Blocks.LODESTONE)){
            world.setBlockState(oldPedestal,Blocks.AIR.getDefaultState(),2);
        }
    }

    private static BlockPos returnPedestal(Session session) {
        return new BlockPos((int)session.x()+4,ENTRY_Y+1,ENTRY_Z-4);
    }

    private static void goStairs(ServerPlayerEntity player,Session s) {
        var world=player.getServer().getWorld(TrialMod.REALM);
        if(world!=null)player.teleport(world,s.x(),ENTRY_Y+1,ENTRY_Z-4.5,0,0);
        player.fallDistance=0;
    }

    private static PokemonEntity existing(MinecraftServer server,Session s) {
        var world=server.getWorld(TrialMod.REALM);
        return world!=null&&s.npc!=null&&world.getEntity(s.npc) instanceof PokemonEntity pokemon
            && pokemon.isAlive() && isBoss(pokemon) ? pokemon : null;
    }

    public static void useReturnPedestal(ServerPlayerEntity player,BlockPos pos) {
        Session session=data.players.get(player.getUuid());
        if(session==null || !inside(player) || !pos.equals(returnPedestal(session)))return;
        if(BattleRegistry.getBattleByParticipatingPlayer(player)!=null || session.phase==ARRIVAL || session.phase==CONVERGENCE || session.phase==INTERMISSION || session.phase==BALM) {
            message(player,"message.empyrean_trial.the_way_back_opens_when");
            return;
        }
        leave(player,session,false);
    }

    private static void removeBoss(MinecraftServer server,Session session) {
        var npc=existing(server,session);
        session.npc=null;
        session.kneelAt=0;
        session.hover=0;
        if(npc!=null)npc.discard();
    }

    private static void setFacing(PokemonEntity boss,float yaw) {
        yaw=OriginFinale.lockFacing(boss,yaw);
        boss.setYaw(yaw);
        boss.setBodyYaw(yaw);
        boss.setHeadYaw(yaw);
    }

    private static void turnTowards(PokemonEntity boss,double x,double z) {
        float desired=(float)Math.toDegrees(Math.atan2(boss.getX()-x,z-boss.getZ()));
        float current=boss.getYaw();
        float delta=MathHelper.wrapDegrees(desired-current);
        setFacing(boss,current+Math.max(-17f,Math.min(17f,delta)));
    }

    private static PokemonEntity enthrone(ServerPlayerEntity player,Session s,int form) {
        var server=player.getServer();
        var world=server.getWorld(TrialMod.REALM);
        world.getChunk(new BlockPos((int)s.x(),ARENA_Y,BOSS_Z));
        UUID owner=player.getUuid();
        var platform=new Box(s.x()-ArenaLayout.HALF_WIDTH-1,ARENA_Y-2,ArenaLayout.LANDING,
            s.x()+ArenaLayout.HALF_WIDTH+1,ARENA_Y+32,ArenaLayout.BACK+3);
        for(var stray:world.getEntitiesByClass(PokemonEntity.class,platform,pokemon->isBoss(pokemon)
            && owner.equals(pokemon.getPokemon().getPersistentData().getUuid(OWNER))
            && !pokemon.getUuid().equals(s.npc))) {
            stray.discard();
        }
        PokemonEntity current=existing(server,s);
        if(current!=null) {
            var pokemon=current.getPokemon();
            if(pokemon.getPersistentData().getInt(BossTags.FORM)!=form) {
                current.setEnablePoseTypeRecalculation(true);
                configureBoss(pokemon,form);
            }
            return current;
        }
        String flags=switch(form) {
            case FIRE -> "empyrean_trial_boss=true multitype=fire";
            case WATER -> "empyrean_trial_boss=true multitype=water";
            case GRASS -> "empyrean_trial_boss=true multitype=grass";
            case GOSPEL -> "empyrean_trial_boss=true gospel=true";
            case ORIGIN_FORM -> "empyrean_trial_boss=true origin_light=true";
            default -> "empyrean_trial_boss=true";
        };
        PokemonEntity npc=PokemonProperties.Companion.parse("arceus level=100 uncatchable=true "+flags).createEntity(world);
        var pokemon=npc.getPokemon();
        pokemon.getPersistentData().putUuid(OWNER,owner);
        configureBoss(pokemon,form);
        float yaw=180f;
        var anchor=s.veil;
        if(anchor==null)npc.refreshPositionAndAngles(s.x(),ARENA_Y+1,introPending(s,form)?IntroScript.START_Z:BOSS_Z+.5,yaw,0);
        else npc.refreshPositionAndAngles(anchor.x(),anchor.y(),anchor.z(),yaw,0);
        setFacing(npc,yaw);
        npc.prevBodyYaw=yaw;
        npc.prevHeadYaw=yaw;
        npc.setPersistent();
        npc.setAiDisabled(true);
        npc.setInvulnerable(true);
        npc.setCountsTowardsSpawnCap(false);
        s.npc=npc.getUuid();
        if(!world.spawnEntity(npc)) {
            s.npc=null;
            throw new IllegalStateException("Unable to spawn the trial Arceus");
        }
        if(EmpyreanConfig.get().verboseLogging)
            LOG.info("{} summoned at {} HP for {}",pokemon.getForm().getName(),pokemon.getMaxHealth(),player.getUuid());
        return npc;
    }

    private static void configureBoss(Pokemon pokemon,int form) {
        var plate=pokemon.getFeature("multitype");
        if(plate instanceof com.cobblemon.mod.common.api.pokemon.feature.StringSpeciesFeature choice) {
            choice.setValue(switch(form) { case FIRE -> "fire"; case WATER -> "water"; case GRASS -> "grass"; default -> "normal"; });
            pokemon.markFeatureDirty(choice);
        }
        PokemonProperties.Companion.parse("empyrean_trial_boss=true gospel="+(form==GOSPEL)
            +" origin_light="+(form==ORIGIN_FORM)).apply(pokemon);
        String name=switch(form) {
            case GOSPEL -> "Gospel Trial";
            case ORIGIN_FORM -> "Origin Trial";
            default -> plateFormName(form);
        };
        if(!pokemon.getForm().getName().equals(name)) {
            var variant=pokemon.getSpecies().getForms().stream().filter(f->f.getName().equals(name)).findFirst().orElseThrow();
            pokemon.setForm(variant);
        }
        pokemon.updateAspects();
        pokemon.getPersistentData().putInt(BossTags.FORM,form);
        pokemon.setIV(Stats.HP,31);
        pokemon.setCurrentHealth(pokemon.getMaxHealth());
        List<String> moves=switch(form) {
            case FIRE -> List.of("flamethrower","earthpower","solarbeam","eruption");
            case WATER -> List.of("surf","icebeam","thunder","calmmind");
            case GRASS -> List.of("energyball","earthpower","airslash","gigadrain");
            case GOSPEL -> List.of("legendarium","zenithverdict","ringbreakedict","starweavesanctuary");
            case ORIGIN_FORM -> List.of("paleverdict","firmamentfall","worldlinesever","stillpoint");
            default -> List.of("judgment","extremespeed","shadowclaw","recover");
        };
        pokemon.getMoveSet().clear();
        for(int i=0;i<moves.size();i++)pokemon.getMoveSet().setMove(i,Moves.getByNameOrDummy(moves.get(i)).create());

    }

    public static void interact(ServerPlayerEntity player,PokemonEntity boss) {
        interact(player,boss,false);
    }

    public static PokemonEntity bossOf(ServerPlayerEntity player) {
        var session=data.players.get(player.getUuid());
        return session==null?null:existing(player.getServer(),session);
    }

    public static void greet(ServerPlayerEntity player,PokemonEntity boss) {
        interact(player,boss,true);
    }

    static void interact(ServerPlayerEntity player,PokemonEntity boss,boolean approached) {
        if(!OriginFinale.dialogueAllowed(inside(player),player) || !player.getUuid().equals(boss.getPokemon().getPersistentData().getUuid(OWNER)))return;
        Session s=data.players.get(player.getUuid());
        if(s==null || !boss.getUuid().equals(s.npc) || !approached && player.squaredDistanceTo(boss)>square(EmpyreanConfig.get().talkRange))return;
        if(s.introAt!=0||s.transformAt!=0)return;
        if(s.phase==STAIRS && s.beatAt==0 && s.form==NORMAL && !s.introSeen
                && ServerPlayNetworking.canSend(player,TrialPackets.Intro.ID)) {
            beginIntro(player,boss,s);
            return;
        }
        if(s.phase==STAIRS && s.beatAt==0) {
            if(isPlateForm(s.form)) {
                player.teleport(player.getServerWorld(),s.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,-7);
                boss.setNoGravity(true);
                setFacing(boss,180f);
            } else {
                turnTowards(boss,player.getX(),player.getZ());
            }
            if(s.rematch){startBattle(player,s);return;}
            s.phase=AUDIENCE;s.page=0;sync(player,s);
        } else if(s.phase==KNEELING && s.kneelAt==0) {
            s.phase=BLESSING;s.page=0;sync(player,s);
        } else if(s.phase==COMPLETE) {
            storyLine(player,ARCEUS_SPEAKER,"story.empyrean_trial.my_blessing_travels_with_thee");
        }
    }

    public static void advance(ServerPlayerEntity player,int token) {
        Session s=data.players.get(player.getUuid());
        if(s==null||!(inside(player)||s.phase==AFTERMATH&&Finale.isStaged(player))||s.serial!=token||s.phase==INTERMISSION)return;
        long tick=player.getServer().getTicks();
        if(s.lastAdvance==tick)return;
        s.lastAdvance=tick;
        if(s.phase==BALM && s.awaitingBalmGuide){
            s.awaitingBalmGuide=false;
            s.page=0;
            s.balm=new GospelBalmEncounter(player,s.x(),player.getServer().getTicks(),s.blessings,s.rematch);
            sync(player,s);
            return;
        }
        List<String> lines=lines(s);
        if(lines.isEmpty())return;
        if(s.page+1<lines.size()){
            s.page++;
            sync(player,s);
            return;
        }
        s.page=0;
        if(s.phase==ORB) {
            buildHall(player.getServerWorld(),s);
            s.phase=ARRIVAL;
            s.visited=true;
            s.arrivalUntil=player.getServer().getTicks()+ARRIVAL_TICKS;
            enthrone(player,s,NORMAL);
            goStairs(player,s);
            save(player.getServer());
            sync(player,s);
        } else if(s.phase==AUDIENCE) {
            beginBattleFromDialogue(player,s);
        } else if(s.phase==AFTERMATH && Finale.beginCapture(player)) {
            send(player,new TrialPackets.Scene(AFTERMATH,0,++s.serial,"","",-1,false));
        } else if(s.phase==BLESSING) {
            award(player,s);
        }
    }

    public static void gateBattle(BattleStartedEvent.Pre event) {
        var battle=event.getBattle();
        for(var player:battle.getPlayers()) {
            var entry=data.players.get(player.getUuid());
            if(entry!=null && (entry.introAt!=0 || entry.transformAt!=0) && inside(player)) {
                event.setReason(Text.translatable("message.empyrean_trial.let_arceus_finish_speaking_first"));
                event.cancel();
                return;
            }
            if(entry!=null && (entry.phase==BALM || entry.phase==INTERMISSION) && inside(player)) {
                event.setReason(Text.translatable(entry.phase==BALM
                    ?"message.empyrean_trial.finish_the_balm_challenge_first":"message.empyrean_trial.let_arceus_finish_speaking_first"));
                event.cancel();
                return;
            }
        }
        for(var actor:battle.getActors())for(var slot:actor.getPokemonList()){
            var pokemon=slot.getOriginalPokemon();
            var nbt=pokemon.getPersistentData();
            if(Finale.isWoundedEmpyrean(pokemon)) {
                event.setReason(Text.translatable("message.empyrean_trial.speak_with_empyrean_first"));
                event.cancel();
                return;
            }
            if(!nbt.contains(OWNER))continue;
            UUID owner=nbt.getUuid(OWNER);
            var session=data.players.get(owner);
            if(session!=null && pokemon.getUuid().equals(session.battlePermit)
                && battle.getPlayers().size()==1
                && owner.equals(battle.getPlayers().getFirst().getUuid())
                && inside(battle.getPlayers().getFirst()))continue;
            event.setReason(Text.translatable("battle.empyrean_trial.speak_to_arceus"));
            event.cancel();
            return;
        }
    }

    private static double battleStartRange() {
        return Math.max(EmpyreanConfig.get().battleStartRange,BOSS_Z-CHALLENGER_Z+5);
    }

    private static void startWhenSettled(ServerPlayerEntity player,Session s) {
        int tick=player.getServer().getTicks();
        s.phase=STAIRS;
        s.settleBy=tick+SETTLE_LIMIT;
        s.beatAt=tick+SETTLE_TICKS;
    }

    private static boolean settled(ServerPlayerEntity player,Session s) {
        var boss=existing(player.getServer(),s);
        return boss!=null && boss.getPokemon().getEntity()==boss
            && player.getServerWorld().shouldTickEntity(player.getBlockPos());
    }

    private static void startBattle(ServerPlayerEntity player,Session s) {
        var boss=existing(player.getServer(),s);
        if(boss==null||OriginFinale.startDistance(player,boss)>square(battleStartRange())||BattleRegistry.getBattleByParticipatingPlayer(player)!=null) {
            s.phase=STAIRS;sync(player,s);return;
        }
        Pokemon lead=null;
        for(var member:Cobblemon.INSTANCE.getStorage().getParty(player)){
            if(member.getCurrentHealth()>0){lead=member;break;}
        }
        if(lead==null) {
            s.phase=STAIRS;sync(player,s);message(player,"message.empyrean_trial.bring_a_companion_that_can");return;
        }
        player.teleport(player.getServerWorld(),s.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,0);
        turnTowards(boss,player.getX(),player.getZ());
        s.phase=s.form==ORIGIN_FORM?ORIGIN:BATTLE;
        s.page=0;
        sync(player,s);
        com.cobblemon.mod.common.battles.BattleStartResult start;
        if(s.form==NORMAL){
            s.blessings=0;
            var mon=boss.getPokemon();
            mon.getPersistentData().putBoolean("trialEncore",s.rematch);
            mon.getPersistentData().putInt("trialSeen",0);
            mon.getMoveSet().setMove(3,Moves.getByNameOrDummy(s.rematch?"swordsdance":"recover").create());
        } else if(s.form==GOSPEL){

            var moves=boss.getPokemon().getMoveSet();
            moves.setMove(0,Moves.getByNameOrDummy(s.rematch?"ringbreakedict":"legendarium").create());
            moves.setMove(2,Moves.getByNameOrDummy(s.rematch?"legendarium":"ringbreakedict").create());
        }
        s.battlePermit=boss.getPokemon().getUuid();
        try {
            start=OriginFinale.startPve(BattleBuilder.INSTANCE,player,boss,lead.getUuid());
        } finally {
            s.battlePermit=null;
        }
        if(start instanceof SuccessfulBattleStart success) {
            s.battle=success.getBattle().getBattleId();
            sendPlateField(player,s);
            s.spoken=0;
            s.nextVoiceTick=player.getServer().getTicks()+110;
            if(s.form==NORMAL)play(boss,"challenge_ready");
            combatVoice(player,s.form==ORIGIN_FORM?"arceus_origin_battle":s.form==GOSPEL?"arceus_gospel_battle":"arceus_start");
            save(player.getServer());
        } else {
            s.phase=STAIRS;
            s.battle=null;
            sync(player,s);
            message(player,"message.empyrean_trial.the_challenge_could_not_begin");
        }
    }

    public static void coverBossFaint(PokemonEntity boss) {
        if(!(boss.getWorld() instanceof ServerWorld world) || !world.getRegistryKey().equals(TrialMod.REALM)
            || !isBoss(boss))return;
        UUID owner=boss.getPokemon().getPersistentData().getUuid(OWNER);
        var session=data.players.get(owner);
        if(session==null || session.phase!=BATTLE || !boss.getUuid().equals(session.npc)
            || (!session.rematch&&session.form!=GRASS&&session.form!=GOSPEL) || session.veil!=null)return;
        var player=world.getServer().getPlayerManager().getPlayer(owner);
        if(player==null||!inside(player))return;
        coverFaint(player,session,boss);
    }

    private static void coverFaint(ServerPlayerEntity player,Session session,PokemonEntity boss) {
        if(session.veil!=null)return;
        int kind=TrialPackets.Veil.FAINT;
        startVeil(player,session,boss,kind);
        session.faintAt=player.getServer().getTicks();
        if(boss!=null)play(boss,"faint");
    }

    private static void startVeil(ServerPlayerEntity player,Session session,PokemonEntity boss,int kind) {
        var packet=boss==null ? new TrialPackets.Veil(session.x(),ARENA_Y+1,BOSS_Z+.5,kind,-1)
            : new TrialPackets.Veil(boss.getX(),boss.getY(),boss.getZ(),kind,boss.getId());
        session.veil=packet;
        if(kind==TrialPackets.Veil.GOSPEL_REVEAL && ServerPlayNetworking.canSend(player,TrialPackets.Veil.ID))
            ServerPlayNetworking.send(player,packet);
    }

    private static void clearVeil(ServerPlayerEntity player,Session session) {
        if(session.veil==null)return;
        boolean reveal=session.veil.kind()==TrialPackets.Veil.GOSPEL_REVEAL;
        session.veil=null;
        if(reveal && ServerPlayNetworking.canSend(player,TrialPackets.Veil.ID))
            ServerPlayNetworking.send(player,new TrialPackets.Veil(0,0,0,TrialPackets.Veil.CLEAR,-1));
    }

    public static void victory(BattleVictoryEvent event) {
        if(event.getWasWildCapture())return;
        var battle=event.getBattle();
        UUID id=battle.getBattleId();
        var server=battle.getPlayers().stream().findFirst().map(p->p.getServer()).orElse(null);
        if(server==null)return;
        for(var winner:event.getWinners()) for(UUID owner:winner.getPlayerUUIDs()) {
            Session s=data.players.get(owner);
            if(s==null||!id.equals(s.battle))continue;
            s.battle=null;
            var player=server.getPlayerManager().getPlayer(owner);
            int now=server.getTicks();
            if(s.form==ORIGIN_FORM) {
                s.phase=KNEELING;
                s.kneelAt=now+55;
            } else {
                if(player!=null&&inside(player))coverFaint(player,s,existing(server,s));
                s.preparedGospel=false;

                boolean scene=player!=null&&inside(player)&&ServerPlayNetworking.canSend(player,TrialPackets.Intro.ID);
                if(s.form==GOSPEL) {
                    s.phase=CONVERGENCE;
                    s.beatAt=Math.max(now+1,s.faintAt+FAINT_BEAT);
                    s.convergenceStarted=false;
                    if(scene)beginTransform(player,s,TransformScript.ORIGIN);
                } else {
                    s.page=s.form==GRASS&&!s.rematch?-1:POST_GRASS.size();
                    s.nextGrassLine=0;
                    s.form=GOSPEL;
                    s.phase=INTERMISSION;
                    s.beatAt=now+FAINT_BEAT;
                    s.gospelPoseStarted=false;
                    if(player!=null&&inside(player)) {
                        player.teleport(player.getServerWorld(),s.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,-9);
                        if(scene)beginTransform(player,s,TransformScript.GOSPEL);
                        else startVeil(player,s,existing(server,s),TrialPackets.Veil.GOSPEL_REVEAL);
                    }
                }
            }
            save(server);
            if(player!=null) {
                sync(player,s);
                if(s.phase==KNEELING)combatVoice(player,"arceus_yield");
            }
        }
        Finale.originDefeated(event);
    }

    private static boolean advanceGrassVictory(ServerPlayerEntity player,Session s,int tick) {
        if(s.page<0) {
            var battle=BattleRegistry.getBattleByParticipatingPlayer(player);
            if(battle!=null&&!battle.getEnded())return false;
            var world=player.getServerWorld();
            for(var member:Cobblemon.INSTANCE.getStorage().getParty(player)) {
                var entity=member.getEntity();
                if(entity!=null && entity.getWorld()==world && entity.isAlive())
                    member.tryRecallWithAnimation();
            }
            s.page=0;
            s.nextGrassLine=tick+POST_GRASS_LINE_TICKS;
            sync(player,s);
        } else if(s.page+1<POST_GRASS.size() && tick>=s.nextGrassLine) {
            s.page++;
            s.nextGrassLine=tick+POST_GRASS_LINE_TICKS;
            sync(player,s);
        }
        return true;
    }

    private static void advanceChallenge(ServerPlayerEntity player,Session s,int tick) {
        releaseGospelBeforeOrigin(player,s,tick);
        if(s.phase==INTERMISSION && !advanceGrassVictory(player,s,tick))return;
        if(s.phase==CONVERGENCE&&s.convergenceStarted) {
            int remaining=s.beatAt-tick;
            if(!s.unionSpoken&&remaining<=Ascension.CHALLENGE_TICKS-260) {
                s.unionSpoken=true;
                combatVoice(player,"arceus_creation_union");
            }
        }
        if(s.beatAt==0||tick<s.beatAt)return;
        s.beatAt=0;
        var server=player.getServer();
        if(s.phase==INTERMISSION) {
            if(!s.preparedGospel) {
                for(var member:Cobblemon.INSTANCE.getStorage().getParty(player))member.heal();
                var boss=enthrone(player,s,GOSPEL);
                var world=player.getServerWorld();
                double x=boss.getX(),y=boss.getY()+2,z=boss.getZ();
                cinematicSound(player,TrialMod.SOUNDS.get("gospel_reveal"),x,y,z,1f,1f);
                s.preparedGospel=true;
                s.beatAt=tick+5;
            } else if(!s.gospelPoseStarted) {
                play(enthrone(player,s,GOSPEL),"challenge_reveal");
                s.gospelPoseStarted=true;
                s.beatAt=tick+GOSPEL_REVEAL;
            } else {
                clearVeil(player,s);
                beginBalm(player,s);
            }
        } else if(s.phase==CONVERGENCE) {
            if(!s.preparedGospel) {
                enthrone(player,s,GOSPEL);
                s.preparedGospel=true;
                s.beatAt=tick+5;
            } else if(!s.convergenceStarted) {
                Ascension.startChallenge(enthrone(player,s,GOSPEL),player);
                clearVeil(player,s);
                combatVoice(player,"arceus_creation_call");
                s.convergenceStarted=true;
                s.unionSpoken=false;
                s.beatAt=tick+Ascension.CHALLENGE_TICKS;
            } else {
                s.form=ORIGIN_FORM;
                var origin=summonOriginBelowLedge(player,s,ORIGIN_FORM);
                OriginFinale.begin(origin,"origin_arrival",player);
                clearVeil(player,s);
                s.phase=STAIRS;
                s.convergenceStarted=false;
                s.beatAt=tick+138;
                sync(player,s);
                combatVoice(player,"arceus_creation_risen");
            }
        } else if(s.phase==STAIRS&&(s.form==ORIGIN_FORM||s.settleBy!=0)) {
            if(s.settleBy!=0&&!settled(player,s)) {
                if(tick<s.settleBy)s.beatAt=tick+1;
                else s.settleBy=0;
                return;
            }
            boolean queuedOrigin=s.settleBy!=0 && s.form==ORIGIN_FORM;
            s.settleBy=0;
            if(queuedOrigin)beginBattleFromDialogue(player,s);
            else startBattle(player,s);
        }
        saveSoon();
    }

    private static void beginBalm(ServerPlayerEntity player,Session s) {
        closeBalm(s);
        var boss=enthrone(player,s,GOSPEL);
        setFacing(boss,180);
        player.setVelocity(0,0,0);
        player.teleport(player.getServerWorld(),s.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,0);
        player.fallDistance=0;
        s.phase=BALM;
        s.awaitingBalmGuide=ServerPlayNetworking.canSend(player,TrialPackets.Scene.ID);
        s.page=s.awaitingBalmGuide?-1:0;
        if(!s.awaitingBalmGuide)s.balm=new GospelBalmEncounter(player,s.x(),player.getServer().getTicks(),s.blessings,s.rematch);
        sync(player,s);
        message(player,"message.empyrean_trial.hold_use_to_charge_mysterious");
        save(player.getServer());
        message(player,"message.empyrean_trial.the_stairway_is_sealed_until");
    }

    private static void closeBalm(Session s) {
        s.awaitingBalmGuide=false;
        if(s.balm==null)return;
        s.balm.close();
        s.balm=null;
    }

    static void balmInput(ServerPlayerEntity player,GospelBalmPackets.Input input) {
        var session=data.players.get(player.getUuid());
        if(session!=null && session.phase==BALM && session.balm!=null && inside(player) && player.isAlive())
            session.balm.input(player,input,player.getServer().getTicks());
    }

    private static void tickBalm(ServerPlayerEntity player,Session s,int tick) {
        if(s.awaitingBalmGuide)return;
        if(s.balm==null){beginBalm(player,s);return;}
        var boss=existing(player.getServer(),s);
        if(boss==null)boss=enthrone(player,s,GOSPEL);
        boss.setVelocity(Vec3d.ZERO);
        turnTowards(boss,player.getX(),player.getZ());
        switch(s.balm.tick(player,boss,tick)) {
            case WON -> {
                closeBalm(s);
                boss.setPosition(s.x(),ARENA_Y+1,BOSS_Z+.5);
                player.teleport(player.getServerWorld(),s.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,0);
                startBattle(player,s);
            }
            case LOST -> {
                s.phase=STAIRS;
                s.form=NORMAL;
                leave(player,s,true);
                message(player,"message.empyrean_trial.the_ward_broke_the_empyrean");
            }
            case RUNNING -> {}
        }
    }

    private static boolean isPlateForm(int form) {
        return form==NORMAL || form==FIRE || form==WATER || form==GRASS;
    }

    public static boolean isNextPlate(Pokemon pokemon,String type) {
        int form=pokemon.getPersistentData().getInt(BossTags.FORM);
        if(pokemon.getPersistentData().getBoolean("trialEncore")){
            int bit=switch(type){case "fire"->1;case "water"->2;case "grass"->4;default->0;};
            return isPlateForm(form) && bit!=0 && (pokemon.getPersistentData().getInt("trialSeen")&bit)==0;
        }
        return switch(form) {
            case NORMAL -> "fire".equals(type);
            case FIRE -> "water".equals(type);
            case WATER -> "grass".equals(type);
            default -> false;
        };
    }

    private static String plateFormName(int form) {
        return switch(form) {
            case FIRE -> "Flame Challenge";
            case WATER -> "Tide Challenge";
            case GRASS -> "Verdant Challenge";
            default -> "Normal Challenge";
        };
    }

    public static String arenaPlateEffect(BattlePokemon slot) {
        var dataTag=slot.getOriginalPokemon().getPersistentData();
        if(!dataTag.contains(OWNER)||!dataTag.contains(BossTags.FORM))return null;
        return plateEffect(dataTag.getInt(BossTags.FORM));
    }

    private static String plateEffect(int form) {
        return switch(form) {
            case NORMAL -> "arena_plate_move";
            case FIRE -> "arena_fire_move";
            case WATER -> "arena_water_move";
            case GRASS -> "arena_grass_move";
            default -> null;
        };
    }

    static void plateObjective(PokemonBattle battle,ServerPlayerEntity player,int index) {
        var s=data.players.get(player.getUuid());
        if(s==null || !battle.getBattleId().equals(s.battle) || index<0 || index>3)return;
        int bit=1<<index;
        if((s.blessings&bit)!=0)return;
        s.blessings|=bit;
        Tips.urgent(player,Tips.REWARD,switch(index){
            case 0->"trial.boon.0";case 1->"trial.boon.1";case 2->"trial.boon.2";default->"trial.boon.3";
        });
    }

    public static boolean isPlateChallenge(PokemonBattle battle,Pokemon pokemon) {
        var dataTag=pokemon.getPersistentData();
        if(!dataTag.contains(OWNER))return false;
        var s=data.players.get(dataTag.getUuid(OWNER));
        return s!=null && battle.getBattleId().equals(s.battle) && s.phase==BATTLE && isPlateForm(s.form);
    }

    public static void applyPlate(PokemonBattle battle,Pokemon pokemon,String type) {
        if(!isPlateChallenge(battle,pokemon) || !isNextPlate(pokemon,type))return;
        if(pokemon.getPersistentData().getInt(BossTags.FORM)==NORMAL) {
            var boss=pokemon.getEntity();
            if(boss!=null)boss.setEnablePoseTypeRecalculation(true);
        }
        int form=switch(type) { case "fire" -> FIRE; case "water" -> WATER; case "grass" -> GRASS;
            default -> throw new IllegalArgumentException("Unknown Empyrean plate: "+type); };
        PokemonProperties.Companion.parse("multitype="+type).apply(pokemon);
        String name=plateFormName(form);
        var variant=pokemon.getSpecies().getForms().stream().filter(f->f.getName().equals(name)).findFirst().orElseThrow();
        pokemon.setForm(variant);
        pokemon.setCurrentHealth(pokemon.getMaxHealth());
        pokemon.getPersistentData().putInt(BossTags.FORM,form);
        var tag=pokemon.getPersistentData();
        tag.putInt("trialSeen",tag.getInt("trialSeen")|(form==FIRE?1:form==WATER?2:4));
        var owner=pokemon.getPersistentData().getUuid(OWNER);
        var session=data.players.get(owner);
        session.form=form;
        for(var player:battle.getPlayers()) {
            if(owner.equals(player.getUuid()))sendPlateField(player,session);
        }
    }

    public static void applyPlateMoves(Pokemon pokemon,String type) {
        var moves=switch(type) {
            case "fire" -> List.of("flamethrower","earthpower","solarbeam","eruption");
            case "water" -> List.of("surf","icebeam","thunder","calmmind");
            case "grass" -> List.of("energyball","earthpower","airslash","gigadrain");
            default -> throw new IllegalArgumentException("Unknown Empyrean plate: "+type);
        };
        pokemon.getMoveSet().clear();
        for(int i=0;i<moves.size();i++)pokemon.getMoveSet().setMove(i,Moves.getByNameOrDummy(moves.get(i)).create());
    }

    public static void onMove(PokemonBattle battle,MoveInstruction instruction) {
        var pokemon=instruction.getUserPokemon().getOriginalPokemon();
        var nbt=pokemon.getPersistentData();
        if(!nbt.contains(OWNER))return;
        UUID owner=nbt.getUuid(OWNER);
        var player=battle.getPlayers().stream().filter(p->owner.equals(p.getUuid())).findFirst().orElse(null);
        if(player==null)return;
        var server=player.getServer();
        if(server==null)return;
        server.execute(()->{
            try {
                playMoveCue(battle,owner,player,server,instruction);
            } catch(RuntimeException error) {
                LOG.warn("Empyrean move cue failed for {}",instruction.getEffect().getId(),error);
            }
        });
    }

    private static void playMoveCue(PokemonBattle battle,UUID owner,ServerPlayerEntity player,MinecraftServer server,MoveInstruction instruction) {
        String move=instruction.getEffect().getId().toLowerCase(Locale.ROOT).replace("_","").replace("-","");
        var session=data.players.get(owner);
        if(session==null||!battle.getBattleId().equals(session.battle)||battle.getEnded()||!inside(player))return;
        var boss=existing(server,session);
        if(boss==null)return;
        var opponent=activeOpponent(battle,owner,boss);
        double blocks=opponent==null?8:Math.hypot(opponent.getX()-boss.getX(),
            opponent.getZ()-boss.getZ());
        double units=16/OriginFinale.visualScale(boss.getPokemon().getForm().getBaseScale(),boss);
        double range=Math.clamp(blocks,2,28)*units;
        double floor=(ARENA_Y+1.08-boss.getY())*units;
        var aim=List.of(String.format(Locale.ROOT,"v.arena_range=%.3f; v.arena_ground=%.3f;",range,floor));
        if(isPlateForm(session.form)) {
            String clip=switch(move) {
                case "recover" -> session.form==NORMAL?"arena_recover":"challenge_focus";
                case "willowisp","calmmind","synthesis" -> "challenge_focus";
                case "extremespeed","shadowclaw" -> session.form==NORMAL?"arena_"+move:"challenge_charge";
                case "earthpower","surf","icebeam","thunder","solarbeam","flamethrower","judgment","energyball","airslash" -> "arena_"+move;
                default -> ArenaImpact.castForMove("challenge_cast",move);
            };
            if(opponent!=null)setFacing(boss,(float)Math.toDegrees(Math.atan2(
                boss.getX()-opponent.getX(),opponent.getZ()-boss.getZ())));
            play(boss,Set.of(clip),aim);
            var impact=ArenaImpact.find(session.form,move);
            if(impact!=null&&ServerPlayNetworking.canSend(player,TrialPackets.Impact.ID)) {
                boolean missed=instruction.getInstructionSet().findInstructionsCausedBy(instruction)
                    .stream().anyMatch(MissInstruction.class::isInstance);
                double x=boss.getX(), y=boss.getY()+.85, z=boss.getZ();
                double tx=opponent==null?player.getX():opponent.getX();
                double ty=(opponent==null?player.getY():opponent.getY())+.7;
                double tz=opponent==null?player.getZ():opponent.getZ();
                ServerPlayNetworking.send(player,new TrialPackets.Impact(impact.ordinal(),x,y,z,tx,ty,tz,missed));
            }
            var animation=PlateChoreography.select(plateEffect(session.form),move);
            if(animation!=null&&ServerPlayNetworking.canSend(player,TrialPackets.PlateCue.ID)) {
                double x=boss.getX(), z=boss.getZ();
                double yaw=Math.toRadians(boss.getYaw());
                double aimDistance=range/units;
                double targetX=x-Math.sin(yaw)*aimDistance, targetZ=z+Math.cos(yaw)*aimDistance;
                ServerPlayNetworking.send(player,new TrialPackets.PlateCue(
                    animation.ordinal(),x,ARENA_Y+1.045,z,targetX,targetZ,1/units));
            }
            return;
        }
        play(boss,Set.of(),aim);
        String cue=switch(move) {
            case "legendarium" -> session.form==GOSPEL?"arceus_gospel_legendarium":null;
            case "zenithverdict" -> session.form==GOSPEL?"arceus_gospel_verdict":null;
            case "firmamentfall" -> session.form==ORIGIN_FORM?"arceus_origin_meteors":null;
            case "worldlinesever" -> session.form==ORIGIN_FORM?"arceus_origin_sever":null;
            default -> null;
        };
        if(cue==null)return;
        int flag=(move.equals("legendarium")||move.equals("firmamentfall"))?1:2;
        battleLine(player,session,player.getServer().getTicks(),flag,cue);
    }

    private static void battleLine(ServerPlayerEntity player,Session session,int tick,int flag,String key) {
        if((session.spoken&flag)!=0||tick<session.nextVoiceTick)return;
        session.spoken|=flag;
        session.nextVoiceTick=tick+115;
        combatVoice(player,key);
    }

    public static void combatVoice(ServerPlayerEntity player,String key) {
        if(ServerPlayNetworking.canSend(player,TrialPackets.Voice.ID))
            ServerPlayNetworking.send(player,new TrialPackets.Voice(key));
    }

    private static boolean shouldHover(Session session) {
        return (session.phase==AUDIENCE || session.phase==BATTLE) && isPlateForm(session.form);
    }

    private static void updateHover(PokemonEntity boss,Session session,int tick) {
        boolean hovering=shouldHover(session);
        if(!hovering && session.hover<=0)return;
        session.hover=MathHelper.clamp(session.hover+(hovering?.055f:-.065f),0f,1f);
        double rise=session.hover*session.hover*(3-2*session.hover);
        double levitation;
        if(session.form==NORMAL) {
            applyOpeningPose(boss,session.hover>0);
            var pokemon=boss.getPokemon();
            levitation=24.3142/16 * pokemon.getForm().getBaseScale() * pokemon.getScaleModifier();
        } else {
            double wave=session.form==FIRE?.18:session.form==WATER?.23:.11;
            levitation=1.65+wave*Math.sin(tick*(session.form==FIRE?.16:.095));
        }
        double height=ARENA_Y+1+rise*levitation;
        boss.setNoGravity(session.hover>0);
        boss.setVelocity(Vec3d.ZERO);
        boss.setPosition(boss.getX(),height,boss.getZ());
    }

    private static void applyOpeningPose(PokemonEntity boss,boolean hovering) {
        boss.setEnablePoseTypeRecalculation(!hovering);
        boss.getDataTracker().set(PokemonEntity.getPOSE_TYPE(),hovering?PoseType.HOVER:PoseType.STAND);
    }

    public static void play(PokemonEntity npc,String clip) {
        play(npc,Set.of(clip),List.of());
    }

    private static void play(PokemonEntity npc,Set<String> clips,List<String> expressions) {
        new PlayPosableAnimationPacket(npc.getId(),clips,expressions).sendToPlayers(PlayerLookup.tracking(npc));
    }

    static PokemonEntity activeOpponent(PokemonBattle battle,UUID owner,PokemonEntity boss) {
        for(var actor:battle.getActors()) {
            boolean challenger=false;
            for(var playerId:actor.getPlayerUUIDs()) {
                if(owner.equals(playerId)) {
                    challenger=true;
                    break;
                }
            }
            if(!challenger)continue;
            for(var active:actor.getActivePokemon()) {
                var slot=active.getBattlePokemon();
                if(slot==null||slot.getHealth()<=0)continue;
                var opponent=slot.getEntity();
                if(opponent==null)opponent=slot.getOriginalPokemon().getEntity();
                if(opponent!=null&&opponent!=boss&&opponent.isAlive()&&opponent.getWorld()==boss.getWorld())
                    return opponent;
            }
        }
        return null;
    }

    public static void ended(PokemonBattle battle) {
        for(var player:battle.getPlayers()){
            var server=player.getServer();
            if(server!=null)
                ENDINGS.add(new Ending(player.getUuid(),battle.getBattleId(),server.getTicks()+2));
        }
    }

    private static void resolveEnding(MinecraftServer server,UUID owner,UUID id) {
        Session s=data.players.get(owner);
        if(s==null || !id.equals(s.battle) || s.phase!=BATTLE && s.phase!=ORIGIN)return;
        s.battle=null;
        s.phase=STAIRS;
        if(isPlateForm(s.form))s.form=NORMAL;
        removeBoss(server,s);
        var player=server.getPlayerManager().getPlayer(owner);
        if(player!=null&&inside(player)&&player.isAlive()) {
            leave(player,s,true);
            message(player,"message.empyrean_trial.the_challenge_has_ended_heal");
        } else {
            s.homeward=player==null || inside(player);
            save(server);
        }
    }

    private static void award(ServerPlayerEntity player,Session s) {
        s.phase=KNEELING;
        sync(player,s);
        Finale.beginFromDialogue(player);
    }

    private static void leave(ServerPlayerEntity player,Session s,boolean overworldOnly) {
        var server=player.getServer();
        if(s.introAt!=0){s.introAt=0;s.introSeen=true;sendIntro(player,new TrialPackets.Intro(TrialPackets.Intro.STOP,0,s.x(),-1));}
        if(s.transform!=0){
            if(s.transformAt!=0)sendIntro(player,new TrialPackets.Intro(TrialPackets.Intro.STOP,0,s.x(),-1,s.transform,0));
            abandonTransform(s);
        }
        closeBalm(s);
        clearVeil(player,s);
        removeBoss(server,s);
        var dest=returnWorld(server,s);
        var point=WayHome.point(null,dest==null?null:dest.getRegistryKey().getValue().toString());
        if(dest==null || overworldOnly && point!=WayHome.Point.SAVED) {

            s.previousWorld=null;
            sendHome(player);
        } else {
            player.teleport(dest,s.previousX,s.previousY,s.previousZ,s.previousYaw,s.previousPitch);
        }
        if(s.phase==AUDIENCE)s.phase=STAIRS;
        if(s.phase==BLESSING)s.phase=KNEELING;
        s.page=0;
        send(player,new TrialPackets.Scene(OUTSIDE,0,++s.serial,"","",-1,false));
        save(server);
    }

    private static List<String> lines(Session session) {
        return switch(session.phase){
            case ORB -> INTRO;
            case AUDIENCE -> session.form==GOSPEL?GOSPEL_GREETING:session.form==ORIGIN_FORM?ORIGIN_GREETING:GREETING;
            case BLESSING -> REWARD;
            case AFTERMATH -> FALLEN;
            case INTERMISSION -> session.page>=0 && session.page<POST_GRASS.size()?POST_GRASS:List.of();
            default -> List.of();
        };
    }

    private static void sync(ServerPlayerEntity player,Session s) {
        var choices=lines(s);
        var line=choices.isEmpty()?"":choices.get(Math.clamp(s.page,0,choices.size()-1));
        boolean light=s.phase==AUDIENCE&&isPlateForm(s.form);
        var boss=light?existing(player.getServer(),s):null;
        boolean gospelNight=s.form==GOSPEL || s.form==ORIGIN_FORM
            && (s.phase==STAIRS || s.phase==AUDIENCE || s.phase==ORIGIN);
        String speaker=line.isEmpty()?"":s.phase==AFTERMATH?EMPYREAN_SPEAKER:ARCEUS_SPEAKER;
        send(player,new TrialPackets.Scene(s.phase,s.page,++s.serial,line,speaker,boss==null?-1:boss.getId(),
            light,gospelNight));
        sendPlateField(player,s);
    }

    private static void sendPlateField(ServerPlayerEntity player,Session session) {
        if(session.phase==BATTLE && session.battle!=null && isPlateForm(session.form)
            && inside(player) && ServerPlayNetworking.canSend(player,TrialPackets.Field.ID)) {
            ServerPlayNetworking.send(player,new TrialPackets.Field(session.form,session.x(),ARENA_Y+1.04,46.5));
        }
    }

    private static void sendIntro(ServerPlayerEntity player,TrialPackets.Intro intro) {
        if(ServerPlayNetworking.canSend(player,TrialPackets.Intro.ID))ServerPlayNetworking.send(player,intro);
    }

    private static void send(ServerPlayerEntity player,TrialPackets.Scene scene) {
        if(ServerPlayNetworking.canSend(player,TrialPackets.Scene.ID))ServerPlayNetworking.send(player,scene);
    }

    public static final String EMPYREAN_SPEAKER="EMPYREAN", ARCEUS_SPEAKER="ARCEUS", GIRATINA_SPEAKER="GIRATINA";

    public static void storyLine(ServerPlayerEntity player,String speaker,String text) {
        if(ServerPlayNetworking.canSend(player,TrialPackets.Line.ID))ServerPlayNetworking.send(player,new TrialPackets.Line(speaker,text));
        else player.sendMessage(Text.translatable("speaker.empyrean_trial."+speaker.toLowerCase(java.util.Locale.ROOT)).append(": ").append(Text.translatable(text)),false);
    }

    private static void message(ServerPlayerEntity player,String text) {
        Tips.send(player,text);
    }

    public static void tick(MinecraftServer server) {
        int tick=server.getTicks();
        if(dirty && tick%EmpyreanConfig.get().saveIntervalTicks==0)save(server);
        var world=server.getWorld(TrialMod.REALM);
        if(world==null)return;
        PokemonEntity loaded;
        while((loaded=LOADED_BOSSES.poll())!=null) {
            UUID owner=loaded.getPokemon().getPersistentData().getUuid(OWNER);
            Session session=data.players.get(owner);
            if(session==null || !loaded.getUuid().equals(session.npc)) {
                loaded.discard();
            }
        }
        Ending end;
        while((end=ENDINGS.peek())!=null && end.readyTick()<=tick){
            ENDINGS.poll();
            resolveEnding(server,end.owner(),end.battle());
        }
        for(var player:server.getPlayerManager().getPlayerList()){
            Session s=data.players.get(player.getUuid());
            if(s==null)continue;
            if(tick%40==0 && s.awarded && (s.stonePending || !s.plushDelivered || s.trophiesPending>0)
                    && player.isAlive() && deliverItems(player,s))save(server);
            if(s.homeward && player.isAlive()) {
                if(inside(player) || s.died) {
                    sendHomeward(player,s);
                    continue;
                }
                s.homeward=false;
            }
            if(!inside(player)) {
                if(s.balm!=null) {
                    closeBalm(s);
                    s.phase=STAIRS;
                    s.form=NORMAL;
                    removeBoss(server,s);
                    save(server);
                }
                continue;
            }
            if(s.phase==ARRIVAL){
                player.setVelocity(Vec3d.ZERO);
                player.fallDistance=0;
                if(player.squaredDistanceTo(s.x(),ENTRY_Y+1,ENTRY_Z-4.5)>.12)goStairs(player,s);
                if(tick>=s.arrivalUntil){
                    s.phase=STAIRS;
                    goStairs(player,s);
                    sync(player,s);
                    saveSoon();
                }
                continue;
            }
            if(s.introAt!=0) {
                tickIntro(player,s,tick);
                continue;
            }
            if(s.transformAt!=0) {
                tickTransform(player,s,tick);
                continue;
            }
            advanceChallenge(player,s,tick);
            if(s.phase==BALM) {
                tickBalm(player,s,tick);
                continue;
            }
            if(shouldHover(s) || s.hover>0) {
                var hovering=existing(server,s);
                if(hovering!=null)updateHover(hovering,s,tick);
            }
            if(s.phase==AUDIENCE || s.phase==BATTLE || s.phase==ORIGIN) {
                var boss=existing(server,s);
                if(boss!=null) {
                    if(s.phase==AUDIENCE) turnTowards(boss,player.getX(),player.getZ());
                    else {
                        var battle=s.battle==null?null:BattleRegistry.getBattle(s.battle);
                        var opponent=battle==null?null:activeOpponent(battle,player.getUuid(),boss);
                        if(opponent!=null)turnTowards(boss,opponent.getX(),opponent.getZ());
                        var pokemon=boss.getPokemon();
                        if((s.form==GOSPEL || s.form==ORIGIN_FORM) && s.battle!=null && pokemon.getCurrentHealth()>0
                            && pokemon.getCurrentHealth()*2<=pokemon.getMaxHealth()) {
                            battleLine(player,s,tick,4,s.form==GOSPEL?"arceus_gospel_pressure":"arceus_origin_pressure");
                        }
                    }
                }
            }
            if(tick%20==0 && s.phase==STAIRS && player.getZ()>=ArenaLayout.LANDING && existing(server,s)==null) {
                enthrone(player,s,s.form);
            }
            if(s.kneelAt!=0&&s.kneelAt<=tick){
                s.kneelAt=0;
                var npc=existing(server,s);
                if(npc==null || !npc.getPokemon().getAspects().contains("origin_light"))enthrone(player,s,ORIGIN_FORM);
                s.kneelAt=0;

                save(server);
            }
            if(s.phase==ORB && !IntroChamber.contains(player,s.x())) {
                IntroChamber.enter(world,player,s.x());
            }
            if(s.phase!=ORB && (player.getY()<ENTRY_Y-14 || Math.abs(player.getX()-s.x())>44)){
                if(s.phase==BATTLE||s.phase==ORIGIN)
                    player.teleport(world,s.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,0);
                else goStairs(player,s);
                player.fallDistance=0;
            }
        }
    }

    private static void beginBattleFromDialogue(ServerPlayerEntity player,Session s) {
        if(s.form==ORIGIN_FORM) {
            int retry=OriginFinale.retryIntro(existing(player.getServer(),s),player);
            if(retry!=0) {
                s.phase=STAIRS;
                s.beatAt=retry;
                sync(player,s);
                return;
            }
        }
        startBattle(player,s);
    }

    private static boolean introPending(Session s,int form) {
        return form==NORMAL && !s.introSeen && s.introAt==0 && (s.phase==STAIRS || s.phase==ORB || s.phase==ARRIVAL);
    }

    private static void beginIntro(ServerPlayerEntity player,PokemonEntity boss,Session s) {
        int tick=player.getServer().getTicks();
        s.introSeen=true;
        s.introAt=tick;
        player.setVelocity(0,0,0);
        player.teleport(player.getServerWorld(),s.x(),IntroScript.FLOOR,IntroScript.PLAYER_Z,0,0);
        player.fallDistance=0;
        boss.setEnablePoseTypeRecalculation(false);
        boss.getDataTracker().set(PokemonEntity.getPOSE_TYPE(),PoseType.STAND);
        boss.setNoGravity(true);
        boss.setVelocity(Vec3d.ZERO);
        var start=IntroScript.boss(s.x(),0);
        boss.refreshPositionAndAngles(start.x(),start.y(),start.z(),180f,0);
        setFacing(boss,180f);
        sendIntro(player,new TrialPackets.Intro(TrialPackets.Intro.START,0,s.x(),boss.getId()));
        save(player.getServer());
    }

    private static void tickIntro(ServerPlayerEntity player,Session s,int tick) {
        int age=tick-s.introAt;
        var boss=existing(player.getServer(),s);
        if(boss==null || BattleRegistry.getBattleByParticipatingPlayer(player)!=null) {
            finishIntro(player,s,true);
            return;
        }
        double t=age/20d, x=s.x();

        var spot=IntroScript.player(x);
        if(player.squaredDistanceTo(spot.x(),spot.y(),spot.z())>.01) {
            player.teleport(player.getServerWorld(),spot.x(),spot.y(),spot.z(),0,player.getPitch());
        }
        player.setVelocity(0,0,0);
        player.fallDistance=0;
        var at=IntroScript.boss(x,t);
        boss.setVelocity(Vec3d.ZERO);
        boss.setPosition(at.x(),at.y(),at.z());
        setFacing(boss,180f);
        if(age==(int)Math.round(IntroScript.WALK_AT*20))play(boss,"intro_walk");
        if(age>0 && age%100==0)sendIntro(player,new TrialPackets.Intro(TrialPackets.Intro.START,age,x,boss.getId()));
        IntroCinematic.footfalls(player,x,t);
        for(var line:IntroScript.LINES) {
            if(age==(int)Math.round(line.at()*20))combatVoice(player,line.key());
        }
        IntroCinematic.beats(player,x,t,age);
        if(age==(int)Math.round(IntroScript.ROAR_AT*20)) {
            play(boss,"cry");
            cinematicSound(player,TrialMod.SOUNDS.get("boss.arceus_cry"),at.x(),at.y()+4,at.z(),2.2f,.92f);
        }
        if(age>=IntroScript.endTicks())finishIntro(player,s,false);
    }

    private static void finishIntro(ServerPlayerEntity player,Session s,boolean skipped) {
        s.introAt=0;
        sendIntro(player,new TrialPackets.Intro(TrialPackets.Intro.STOP,0,s.x(),-1));
        var boss=existing(player.getServer(),s);
        if(boss==null)return;
        boss.setVelocity(Vec3d.ZERO);
        boss.setPosition(s.x(),ARENA_Y+1,BOSS_Z+.5);
        setFacing(boss,180f);
        if(skipped && BattleRegistry.getBattleByParticipatingPlayer(player)!=null)return;
        player.teleport(player.getServerWorld(),s.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,-7);
        beginBattleFromDialogue(player,s);
        save(player.getServer());
    }

    public static void skipIntro(ServerPlayerEntity player) {
        var s=data.players.get(player.getUuid());
        if(s!=null && s.transformAt!=0 && inside(player)) {
            if(player.getServer().getTicks()-s.transformAt>=10)finishTransform(player,s,true);
            return;
        }
        if(s==null || s.introAt==0 || !inside(player))return;
        if(player.getServer().getTicks()-s.introAt<10)return;
        finishIntro(player,s,true);
    }

    public static int testIntro(ServerPlayerEntity player) {
        if(BattleRegistry.getBattleByParticipatingPlayer(player)!=null) {
            message(player,"message.empyrean_trial.finish_or_forfeit_your_current");
            return 0;
        }
        var server=player.getServer();
        var arena=server.getWorld(TrialMod.REALM);
        if(arena==null) {
            message(player,"message.empyrean_trial.the_empyrean_arena_is_unavailable");
            return 0;
        }
        var owner=player.getUuid();
        var session=data.players.computeIfAbsent(owner,id->{var fresh=new Session();fresh.slot=data.nextSlot++;return fresh;});
        rememberReturn(player,session);
        closeBalm(session);
        clearVeil(player,session);
        removeBoss(server,session);
        session.visited=true;
        session.phase=STAIRS;
        session.page=0;
        session.form=NORMAL;
        session.beatAt=0;
        session.faintAt=0;
        session.kneelAt=0;
        session.hover=0;
        session.battle=null;
        session.introSeen=false;
        session.introAt=0;
        buildHall(arena,session);
        player.setVelocity(0,0,0);
        player.teleport(arena,session.x(),ARENA_Y+1,26.5,0,0);
        var boss=enthrone(player,session,NORMAL);
        sync(player,session);
        beginIntro(player,boss,session);
        return 1;
    }

    private static void beginTransform(ServerPlayerEntity player,Session s,int scene) {
        int tick=player.getServer().getTicks();
        s.transform=scene;
        s.transformAt=tick;
        s.transformRecalled=s.transformMorphed=s.transformSummoned=false;
        player.setVelocity(0,0,0);
        var spot=IntroScript.player(s.x());
        player.teleport(player.getServerWorld(),spot.x(),spot.y(),spot.z(),0,0);
        player.fallDistance=0;
        var boss=existing(player.getServer(),s);
        if(boss!=null) {
            boss.setEnablePoseTypeRecalculation(false);
            boss.setNoGravity(true);
            boss.setVelocity(Vec3d.ZERO);
            var at=TransformScript.boss(scene,s.x(),0,0);
            boss.setPosition(at.x(),at.y(),at.z());
            setFacing(boss,180f);
        }
        sendTransform(player,s,0,boss);
        save(player.getServer());
    }

    private static void sendTransform(ServerPlayerEntity player,Session s,int age,PokemonEntity boss) {
        double ledge=OriginFinale.ledgeOf(player.getServerWorld(),s.x());
        sendIntro(player,new TrialPackets.Intro(TrialPackets.Intro.START,age,s.x(),boss==null?-1:boss.getId(),s.transform,ledge));
    }

    private static int at(double seconds) { return (int)Math.round(seconds*20); }

    private static void tickTransform(ServerPlayerEntity player,Session s,int tick) {
        int age=tick-s.transformAt, scene=s.transform;
        double t=age/20d, x=s.x();
        var boss=existing(player.getServer(),s);
        if(boss==null && !(scene==TransformScript.ORIGIN && s.transformSummoned)) {
            finishTransform(player,s,true);
            return;
        }

        var spot=IntroScript.player(x);
        if(player.squaredDistanceTo(spot.x(),spot.y(),spot.z())>.01)
            player.teleport(player.getServerWorld(),spot.x(),spot.y(),spot.z(),0,player.getPitch());
        player.setVelocity(0,0,0);
        player.fallDistance=0;
        if(!s.transformRecalled)recallParty(player,s);
        if(scene==TransformScript.GOSPEL)tickGospelTransform(player,s,boss,age,t);
        else tickOriginTransform(player,s,boss,age,t);
        if(s.transformAt==0)return;
        if(age>0 && age%100==0)sendTransform(player,s,age,existing(player.getServer(),s));
        for(var line:TransformScript.lines(scene))
            if(age==at(line.at()))combatVoice(player,line.key());
        if(age>=TransformScript.endTicks(scene))finishTransform(player,s,false);
    }

    private static void recallParty(ServerPlayerEntity player,Session s) {
        var battle=BattleRegistry.getBattleByParticipatingPlayer(player);
        if(battle!=null&&!battle.getEnded())return;
        var world=player.getServerWorld();
        for(var member:Cobblemon.INSTANCE.getStorage().getParty(player)) {
            var entity=member.getEntity();
            if(entity!=null && entity.getWorld()==world && entity.isAlive())member.tryRecallWithAnimation();
        }
        s.transformRecalled=true;
    }

    private static void pose(PokemonEntity boss,PoseType pose) {
        if(boss.getDataTracker().get(PokemonEntity.getPOSE_TYPE())!=pose)boss.getDataTracker().set(PokemonEntity.getPOSE_TYPE(),pose);
    }

    private static void tickGospelTransform(ServerPlayerEntity player,Session s,PokemonEntity boss,int age,double t) {
        var at=TransformScript.gospelBoss(s.x(),t);
        boss.setEnablePoseTypeRecalculation(false);
        boss.setNoGravity(true);
        boss.setVelocity(Vec3d.ZERO);
        boss.setPosition(at.x(),at.y(),at.z());
        setFacing(boss,180f);
        pose(boss,TransformScript.gospelAir(t)>.02?PoseType.HOVER:PoseType.STAND);
        if(age==at(TransformScript.G_RECOIL))play(boss,"recoil");
        if(age==at(TransformScript.G_CRY))play(boss,"cry");
        if(age==at(TransformScript.G_MORPH))morphGospel(player,s);
        TransformCinematic.gospel(player,s.x(),age);
    }

    private static void morphGospel(ServerPlayerEntity player,Session s) {
        if(s.transformMorphed)return;
        s.transformMorphed=true;
        for(var member:Cobblemon.INSTANCE.getStorage().getParty(player))member.heal();
        var boss=enthrone(player,s,GOSPEL);
        boss.setEnablePoseTypeRecalculation(false);
        boss.setNoGravity(true);
    }

    private static void tickOriginTransform(ServerPlayerEntity player,Session s,PokemonEntity boss,int age,double t) {
        double x=s.x(), ledge=OriginFinale.ledgeOf(player.getServerWorld(),x);
        if(!s.transformSummoned) {
            var at=TransformScript.gospelSpot(x);
            boss.setEnablePoseTypeRecalculation(false);
            boss.setNoGravity(true);
            boss.setVelocity(Vec3d.ZERO);
            boss.setPosition(at.x(),at.y(),at.z());
            setFacing(boss,180f);
            pose(boss,PoseType.STAND);
            if(age==at(TransformScript.O_RECOIL))play(boss,"recoil");
            if(age==at(TransformScript.O_CALL_AT))Ascension.startChallenge(boss,player);
            if(age==at(TransformScript.O_RELEASE))TrialSpectacle.releaseGospel(boss,player);
            if(age>=at(TransformScript.O_SUMMON))summonGiant(player,s,age);
        } else if(age==at(TransformScript.O_SUMMON+7.1)) {
            var giant=existing(player.getServer(),s);
            if(giant!=null)play(giant,"cry");
        }
        TransformCinematic.origin(player,x,ledge,age);
    }

    private static void summonGiant(ServerPlayerEntity player,Session s,int age) {
        if(s.transformSummoned)return;
        s.transformSummoned=true;
        s.form=ORIGIN_FORM;
        var origin=summonOriginBelowLedge(player,s,ORIGIN_FORM);
        OriginFinale.begin(origin,"origin_arrival",player);
        OriginFinale.linger(player,TransformScript.endTicks(s.transform)-age+200);
        if(s.transformAt!=0)sendTransform(player,s,age,origin);
    }

    private static void finishTransform(ServerPlayerEntity player,Session s,boolean skipped) {
        int scene=s.transform;
        s.transformAt=0;
        s.transform=0;
        s.beatAt=0;
        sendIntro(player,new TrialPackets.Intro(TrialPackets.Intro.STOP,0,s.x(),-1,scene,0));
        if(!s.transformRecalled)recallParty(player,s);
        if(scene==TransformScript.GOSPEL) {
            morphGospel(player,s);
            var boss=existing(player.getServer(),s);
            if(boss!=null) {
                boss.setVelocity(Vec3d.ZERO);
                boss.setPosition(s.x(),ARENA_Y+1,BOSS_Z+.5);
                setFacing(boss,180f);
                boss.setNoGravity(false);
                boss.setEnablePoseTypeRecalculation(true);
            }
            clearVeil(player,s);
            s.convergenceStarted=false;
            s.page=0;
            beginBalm(player,s);
        } else {
            if(!s.transformSummoned)summonGiant(player,s,0);
            OriginFinale.arriveNow(player);
            clearVeil(player,s);
            s.phase=STAIRS;
            s.convergenceStarted=false;
            sync(player,s);
            startBattle(player,s);
        }
        save(player.getServer());
    }

    private static void abandonTransform(Session s) {
        if(s.transform==TransformScript.ORIGIN) {
            s.form=ORIGIN_FORM;
            if(s.phase==CONVERGENCE)s.phase=STAIRS;
        }
        s.transform=0;
        s.transformAt=0;
        s.beatAt=0;
    }

    public static int testTransform(ServerPlayerEntity player,int scene) {
        if(BattleRegistry.getBattleByParticipatingPlayer(player)!=null) {
            message(player,"message.empyrean_trial.finish_or_forfeit_your_current");
            return 0;
        }
        var server=player.getServer();
        var arena=server.getWorld(TrialMod.REALM);
        if(arena==null) {
            message(player,"message.empyrean_trial.the_empyrean_arena_is_unavailable");
            return 0;
        }
        var owner=player.getUuid();
        var session=data.players.computeIfAbsent(owner,id->{var fresh=new Session();fresh.slot=data.nextSlot++;return fresh;});
        rememberReturn(player,session);
        if(session.transformAt!=0)sendIntro(player,new TrialPackets.Intro(TrialPackets.Intro.STOP,0,session.x(),-1,session.transform,0));
        session.transform=0;
        session.transformAt=0;
        closeBalm(session);
        clearVeil(player,session);
        removeBoss(server,session);
        session.visited=true;
        session.page=0;
        session.beatAt=0;
        session.faintAt=0;
        session.kneelAt=0;
        session.hover=0;
        session.battle=null;
        session.introSeen=true;
        session.introAt=0;
        session.preparedGospel=false;
        session.convergenceStarted=false;
        buildHall(arena,session);
        player.setVelocity(0,0,0);
        player.teleport(arena,session.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,0);
        if(scene==TransformScript.GOSPEL) {
            session.form=GRASS;
            enthrone(player,session,GRASS);
            session.form=GOSPEL;
            session.phase=INTERMISSION;
            session.page=-1;
        } else {
            session.form=GOSPEL;
            enthrone(player,session,GOSPEL);
            session.phase=CONVERGENCE;
        }
        sync(player,session);
        beginTransform(player,session,scene);
        return 1;
    }

    public static int startTestBattle(ServerPlayerEntity player, boolean origin) {
        if (BattleRegistry.getBattleByParticipatingPlayer(player) != null) {
            message(player,"message.empyrean_trial.finish_or_forfeit_your_current");
            return 0;
        }
        boolean ready = false;
        for (var pokemon : Cobblemon.INSTANCE.getStorage().getParty(player)) {
            if (pokemon.getCurrentHealth() > 0) {
                ready = true;
                break;
            }
        }
        if (!ready) {
            message(player,"message.empyrean_trial.bring_at_least_one_conscious");
            return 0;
        }
        var server = player.getServer();
        var arena = server.getWorld(TrialMod.REALM);
        if (arena == null) {
            message(player,"message.empyrean_trial.the_empyrean_arena_is_unavailable");
            return 0;
        }
        var owner = player.getUuid();
        var session = data.players.get(owner);
        if (session == null) {
            session = new Session();
            session.slot = data.nextSlot++;
            data.players.put(owner,session);
        }
        rememberReturn(player,session);
        closeBalm(session);
        clearVeil(player,session);
        removeBoss(server,session);
        session.visited = true;
        session.phase = STAIRS;
        session.page = 0;
        session.form = origin ? ORIGIN_FORM : GOSPEL;
        session.beatAt = 0;
        session.faintAt = 0;
        session.kneelAt = 0;
        session.hover = 0;
        session.convergenceStarted = false;
        session.unionSpoken = false;
        session.preparedGospel = false;
        session.gospelPoseStarted = false;
        session.battle = null;
        session.battlePermit = null;
        buildHall(arena,session);
        player.setVelocity(0,0,0);
        player.teleport(arena,session.x(),ARENA_Y+1,CHALLENGER_Z+.5,0,0);
        enthrone(player,session,session.form);
        startWhenSettled(player,session);
        if (session.battle != null || session.beatAt != 0) {
            save(server);
            return 1;
        }
        return 0;
    }

    private static void releaseGospelBeforeOrigin(ServerPlayerEntity player, Session session, int tick) {
        if (session.phase == CONVERGENCE && session.convergenceStarted && session.beatAt == tick + 20)
            TrialSpectacle.releaseGospel(existing(player.getServer(),session),player);
    }

    private static PokemonEntity summonOriginBelowLedge(ServerPlayerEntity player, Session session, int form) {
        if (form != ORIGIN_FORM) throw new IllegalArgumentException("Expected Origin Trial");
        removeBoss(player.getServer(),session);
        var previousAnchor = session.veil;
        session.veil = new TrialPackets.Veil(session.x(),ARENA_Y-29,BOSS_Z+.5,TrialPackets.Veil.CLEAR,-1);
        try {
            return enthrone(player,session,form);
        } finally {
            session.veil = previousAnchor;
        }
    }

    public static void openSummitDialogue(ServerPlayerEntity player) {
        Session s=data.players.get(player.getUuid());
        if(s==null || s.phase!=KNEELING)return;
        s.phase=BLESSING;
        s.page=0;
        sync(player,s);
    }

    public static void markSummitPending(ServerPlayerEntity player) {
        Session s=data.players.get(player.getUuid());
        if(s==null)return;
        s.summitPending=true;
        save(player.getServer());
    }

    public static boolean summitPending(ServerPlayerEntity player) {
        Session s=data.players.get(player.getUuid());
        return s!=null && s.summitPending;
    }

    private static void grantTrialClear(ServerPlayerEntity player) {
        var advancement=player.getServer().getAdvancementLoader().get(TrialMod.id("beyond_the_plates"));
        var tracker=player.getAdvancementTracker();
        if(advancement!=null && !tracker.getProgress(advancement).isDone())
            tracker.grantCriterion(advancement,"complete");
    }

    public static void beginAftermath(ServerPlayerEntity player) {
        beginAftermath(player,false);
    }

    public static void beginAftermath(ServerPlayerEntity player,boolean rehearsal) {
        Session s=data.players.computeIfAbsent(player.getUuid(),key->{
            var created=new Session();
            created.slot=data.nextSlot++;
            return created;
        });
        if(rehearsal) {
            if(s.rehearsalFrom<0)s.rehearsalFrom=s.phase;
            if(s.phase==BALM || s.balm!=null) {
                closeBalm(s);
                removeBoss(player.getServer(),s);
            }
        }
        if(!rehearsal && s.rehearsalFrom<0 && s.summitPending)grantTrialClear(player);
        s.phase=AFTERMATH;
        s.page=0;
    }

    public static void talkToFallen(ServerPlayerEntity player) {
        Session s=data.players.get(player.getUuid());
        if(s==null)return;
        if(s.phase==AFTERMATH) {
            s.page=0;
            sync(player,s);
        } else if(s.awarded) {
            storyLine(player,EMPYREAN_SPEAKER,FAREWELL);
        }
    }

    public static void finishCapture(ServerPlayerEntity player){
        var s=data.players.get(player.getUuid());
        if(s!=null && s.phase==AFTERMATH && Finale.isStaged(player))awardSummit(player,s);
    }

    private static void awardSummit(ServerPlayerEntity player,Session s) {
        if(s.rehearsalFrom>=0) {
            s.phase=s.rehearsalFrom;
            s.rehearsalFrom=-1;
            s.page=0;
            send(player,new TrialPackets.Scene(OUTSIDE,0,++s.serial,"","",-1,false));
            storyLine(player,EMPYREAN_SPEAKER,FAREWELL);
            Finale.rewardsCollected(player);
            return;
        }
        s.phase=COMPLETE;
        s.page=0;
        boolean firstClear=!s.awarded;
        s.awarded=true;
        s.summitPending=false;
        send(player,new TrialPackets.Scene(OUTSIDE,0,++s.serial,"","",-1,false));
        if(firstClear){
            s.stonePending=true;
            Tips.send(player,"trial.encore.invite");
        }else if(s.rematch){
            s.rematch=false;
            s.rematchWins++;
            s.trophiesPending++;
        }
        var triumph=player.getServer().getAdvancementLoader().get(TrialMod.id("first_shape"));
        if(triumph!=null)player.getAdvancementTracker().grantCriterion(triumph,"capture");
        if(firstClear)s.betaPending=SummitRewards.giveBetaArceus(player)==SummitRewards.Result.PC_FULL;
        deliverItems(player,s);
        save(player.getServer());
        storyLine(player,EMPYREAN_SPEAKER,FAREWELL);
        Finale.rewardsCollected(player);
    }

    public static void completeSummit(ServerPlayerEntity player) {
        Session s=data.players.get(player.getUuid());
        if(s==null)return;
        if(s.summitPending && s.phase==AFTERMATH)awardSummit(player,s);
        s.phase=COMPLETE;
        s.page=0;
        leave(player,s,false);
        save(player.getServer());
    }

    public static void deliverPendingRewards(ServerPlayerEntity player) {
        var s=data.players.get(player.getUuid());
        if(s==null)return;
        boolean changed=deliverItems(player,s);
        if(s.betaPending) {
            s.betaPending=SummitRewards.giveBetaArceus(player)==SummitRewards.Result.PC_FULL;
            if(!s.betaPending)changed=true;
        }
        if(changed)save(player.getServer());
    }

    private static boolean deliverItems(ServerPlayerEntity player,Session s) {
        if(!s.awarded || s.rehearsalFrom>=0)return false;
        boolean changed=false;
        var items=net.minecraft.registry.Registries.ITEM;
        if(s.stonePending && items.containsId(TrialMod.ARCERITE)
                && deposit(player,new ItemStack(items.get(TrialMod.ARCERITE)))) {
            s.stonePending=false;
            changed=true;
            Tips.send(player,Tips.REWARD,Text.translatable("message.empyrean_trial.you_defeated_empyrean_and_received"),false);
        }
        if(!s.plushDelivered && deposit(player,new ItemStack(TrialMod.ARCEUS_PLUSH))) {
            s.plushDelivered=true;
            changed=true;
            Tips.send(player,Tips.REWARD,Text.translatable("message.empyrean_trial.plush_received"),false);
        }
        while(s.trophiesPending>0){
            var trophy=new ItemStack(TrialMod.ARCEUS_PLUSH);
            trophy.set(net.minecraft.component.DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE,true);
            trophy.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME,
                Text.translatable("trial.encore.trophy",s.rematchWins-s.trophiesPending+1).formatted(net.minecraft.util.Formatting.GOLD));
            if(!deposit(player,trophy))break;
            s.trophiesPending--;
            changed=true;
        }
        boolean waiting=s.stonePending || !s.plushDelivered || s.trophiesPending>0;
        if(waiting && !s.plushReminder)
            Tips.send(player,Tips.REWARD,Text.translatable("message.empyrean_trial.plush_waiting"),false);
        s.plushReminder=waiting;
        return changed;
    }

    private static boolean deposit(ServerPlayerEntity player,ItemStack reward){
        var inventory=player.getInventory();
        if(inventory.getEmptySlot()<0 && inventory.getOccupiedSlotWithRoomForStack(reward)<0)return false;
        return inventory.insertStack(reward) && reward.isEmpty();
    }

    static void markArenaScarred(UUID owner,MinecraftServer server) {
        var s=data.players.get(owner);
        if(s==null || s.hallRevision==0)return;
        s.hallRevision=0;
        save(server);
    }

    static boolean holdOriginRuins(UUID owner,UUID battle) {
        var s=data.players.get(owner);

        return s!=null && (s.phase==KNEELING || s.phase==BLESSING ||
            (s.phase==ORIGIN && battle.equals(s.battle)));
    }

    static void markArenaRepaired(UUID owner) {
        var s=data.players.get(owner);
        if(s==null || s.hallRevision==HALL_REVISION)return;
        s.hallRevision=HALL_REVISION;
        saveSoon();
    }

    static void cinematicSound(ServerPlayerEntity player,SoundEvent sound,double x,double y,double z,float volume,float pitch) {
        if(sound==null)return;
        if(EmpyreanConfig.get().cinematicSoundsForChallengerOnly) {
            player.networkHandler.sendPacket(new PlaySoundS2CPacket(Registries.SOUND_EVENT.getEntry(sound),
                SoundCategory.AMBIENT,x,y,z,volume,pitch,player.getRandom().nextLong()));
        } else {
            player.getServerWorld().playSound(null,x,y,z,sound,SoundCategory.MASTER,volume,pitch);
        }
    }

    private static double square(double value) {
        return value*value;
    }
}
