package dev.empyrean.trial;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.battles.ActiveBattlePokemon;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.ErroredBattleStart;
import com.cobblemon.mod.common.battles.ShowdownInterpreter;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import kotlin.Unit;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class OriginFinale implements ModInitializer {
    private static final String OWNER = BossTags.OWNER;
    private static final int FLOOR = ArenaLayout.ARENA_Y;
    private static final int ARRIVAL = 138;
    private static final int RETURN_FLIGHT = 97;
    private static final int METEOR_FALL = 115;
    private static final String LEDGE_ASPECT = "origin_ledge";
    private static final double PLATFORM = FLOOR + 1.025;
    private static final double CONTEST_Z = ArenaLayout.BOSS_Z + .5;
    private static final double ALLY_Z = 41.5;
    private static final double ALLY_OFFSET = 7.5;
    private static final Map<UUID, Scene> SCENES = new LinkedHashMap<>();
    private static Block ruinedMarble;
    private static EmpyreanPillar ruinedPillar;

    private static final class Scene {
        final PokemonEntity boss;
        final ServerWorld world;
        final double center, ledge;
        final float originalScale;
        int start;
        final Map<BlockPos,BlockState> originalStone = new LinkedHashMap<>();
        final List<DisplayEntity.BlockDisplayEntity> meteor = new java.util.ArrayList<>();
        final Map<DisplayEntity.BlockDisplayEntity, Integer> debris = new LinkedHashMap<>();
        int meteorAt = -1;
        int sanctuaries;
        boolean meteorLanded, awaitingDeparture;
        final ArrayDeque<BlockPos> collapse = new ArrayDeque<>();
        final PokemonEntity[] allies = new PokemonEntity[2];
        UUID battle;
        boolean openingTipSent;
        int shrink = -1;
        boolean braced = false;
        boolean solo;

        int linger = 80;

        Scene(PokemonEntity boss, ServerWorld world, int now) {
            this.boss = boss;
            this.world = world;
            center = boss.getX();
            originalScale = boss.getPokemon().getScaleModifier();
            start = now;
            ledge = ledgeOf(world, center);
        }
    }

    @Override public void onInitialize() {
        ruinedMarble = Registry.register(Registries.BLOCK, TrialMod.id("ruined_marble"),
            new RuinedMarble(AbstractBlock.Settings.create().strength(1.5f, 6).sounds(BlockSoundGroup.CALCITE)));
        ruinedPillar = Registry.register(Registries.BLOCK, TrialMod.id("ruined_pillar"),
            new EmpyreanPillar(AbstractBlock.Settings.copyShallow(Blocks.CALCITE).nonOpaque()));
        ServerTickEvents.END_SERVER_TICK.register(OriginFinale::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (var scene : SCENES.values()) restore(scene);
            SCENES.clear();
        });
        TrialSpectacle.register();
        ShowdownInterpreter.registerUpdateInstructionParser("-originfinale", (battle, instructions, message, remaining) ->
            current -> {
                String event = message.argumentAt(1);
                kotlin.jvm.functions.Function0<Unit> cue = () -> {
                    var slot = message.battlePokemon(0, current);
                    if (slot != null && event != null && !current.getEnded()) {
                        var entity = slot.getEntity();
                        if (entity == null) entity = slot.getOriginalPokemon().getEntity();
                        if (entity != null) receive(current, entity, event, message.argumentAt(2));
                    }
                    return Unit.INSTANCE;
                };
                if ("convergence".equals(event)) current.dispatchWaiting(RETURN_FLIGHT / 20f, cue);
                else if ("unmaking".equals(event)) current.dispatchWaiting((METEOR_FALL+18)/20f, cue);
                else current.dispatchGo(cue);
            });
    }

    static boolean isOrigin(PokemonEntity boss) {
        return Trials.isBoss(boss) && boss.getPokemon().getAspects().contains("origin_light");
    }

    static void begin(PokemonEntity boss, String animation, ServerPlayerEntity player) {
        if (!isOrigin(boss)) {
            Trials.play(boss, animation);
            return;
        }
        var old = SCENES.remove(player.getUuid());
        if (old != null) restore(old);
        var world = player.getServerWorld();
        var scene = new Scene(boss, world, player.getServer().getTicks());
        SCENES.put(player.getUuid(), scene);
        player.setVelocity(0,0,0);
        player.teleport(world, scene.center, FLOOR+1, 34.5, 0, -10);
        brace(scene, true);
        var start = TransformScript.arrival(scene.center, scene.ledge, 0);
        scale(boss, (float)(scene.originalScale * 4 * start.scale()));
        place(boss, start.root().x(), start.root().y(), start.root().z(), (float)start.yaw());
    }

    static void linger(ServerPlayerEntity player, int ticks) {
        var scene = SCENES.get(player.getUuid());
        if (scene != null) scene.linger = Math.max(scene.linger, ticks);
    }

    static void arriveNow(ServerPlayerEntity player) {
        var scene = SCENES.get(player.getUuid());
        if (scene == null || scene.battle != null) return;
        int now = player.getServer().getTicks();
        if (now - scene.start >= ARRIVAL) return;
        scene.start = now - ARRIVAL;
        scale(scene.boss, scene.originalScale * 4);
        place(scene.boss, scene.center, PLATFORM, scene.ledge, 180);
    }

    static double ledgeOf(ServerWorld world, double center) {
        int edge = ArenaLayout.BOSS_Z;
        for (int z = edge+1; z <= ArenaLayout.BACK; z++) {
            if (!world.getBlockState(new BlockPos((int)Math.floor(center), FLOOR, z)).isOf(TrialMod.MARBLE)) break;
            edge = z;
        }
        return edge + 1.18;
    }

    static double ledge(ServerPlayerEntity player) {
        var scene = SCENES.get(player.getUuid());
        return scene == null ? ArenaLayout.BACK + 1.18 : scene.ledge;
    }

    static int retryIntro(PokemonEntity boss, ServerPlayerEntity player) {
        if (boss == null || !isOrigin(boss) || readyCount(player) == 0
            || player.squaredDistanceTo(boss) > 625 || BattleRegistry.getBattleByParticipatingPlayer(player) != null) return 0;
        begin(boss, "origin_arrival", player);
        return player.getServer().getTicks()+ARRIVAL;
    }

    private static int readyCount(ServerPlayerEntity player) {
        int count = 0;
        for (var pokemon : Cobblemon.INSTANCE.getStorage().getParty(player)) {
            if (pokemon.getCurrentHealth() > 0) count++;
        }
        return count;
    }

    static boolean dialogueAllowed(boolean original, ServerPlayerEntity player) {
        Scene scene = SCENES.get(player.getUuid());
        return original && (scene == null || scene.battle != null ||
            player.getServer().getTicks() - scene.start >= ARRIVAL);
    }

    private static void brace(Scene scene, boolean enabled) {
        scene.braced = enabled;
        var pokemon = scene.boss.getPokemon();
        var aspects = new LinkedHashSet<>(pokemon.getForcedAspects());
        boolean changed = enabled ? aspects.add(LEDGE_ASPECT) : aspects.remove(LEDGE_ASPECT);
        if (!changed) return;
        pokemon.setForcedAspects(aspects);
        pokemon.updateAspects();
        scene.boss.getDataTracker().set(PokemonEntity.getASPECTS(), pokemon.getAspects());
    }

    private static Scene scene(PokemonEntity boss) {
        return SCENES.get(boss.getPokemon().getPersistentData().getUuid(OWNER));
    }

    static float lockFacing(PokemonEntity boss, float yaw) {
        if (!isOrigin(boss)) return yaw;
        var scene = scene(boss);
        if (scene != null && scene.boss == boss && scene.braced
            && (scene.battle != null || boss.getServer().getTicks()-scene.start >= ARRIVAL)) return 180f;
        return yaw;
    }

    static float visualScale(float original, PokemonEntity boss) {
        return isOrigin(boss) ? boss.getPokemon().getEffectiveScale() : original;
    }

    static double startDistance(ServerPlayerEntity player, Entity entity) {
        double distance = player.squaredDistanceTo(entity);
        Scene scene = SCENES.get(player.getUuid());
        if (scene == null || entity != scene.boss) return distance;
        if (scene.world != player.getServerWorld() ||
                player.getServer().getTicks() - scene.start < ARRIVAL ||
                Math.abs(player.getX() - scene.center) > ArenaLayout.HALF_WIDTH ||
                Math.abs(player.getY() - FLOOR) > 9 ||
                player.getZ() < ArenaLayout.FRONT || player.getZ() > scene.ledge+2) return 1000;
        return 0;
    }

    static BattleStartResult startPve(BattleBuilder builder, ServerPlayerEntity player, PokemonEntity boss, UUID lead) {

        if (!isOrigin(boss)) return builder.pve(player, boss, lead, BattleFormat.Companion.getGEN_9_SINGLES(), false, false, 64f);
        int ready = readyCount(player);
        if (ready == 0) {
            say(player, "message.empyrean_trial.origin_requires_a_conscious_pok");
            return new ErroredBattleStart();
        }
        Scene prepared = SCENES.computeIfAbsent(player.getUuid(),
            id -> new Scene(boss, player.getServerWorld(), player.getServer().getTicks() - ARRIVAL));
        prepared.solo = ready == 1;
        var format = prepared.solo ? BattleFormat.Companion.getGEN_9_SINGLES() : BattleFormat.Companion.getGEN_9_DOUBLES();
        var result = builder.pve(player, boss, lead, format, false, false, 64f);
        if (result instanceof SuccessfulBattleStart started) {
            prepared.battle = started.getBattle().getBattleId();
        } else {
            var scene = SCENES.remove(player.getUuid());
            if (scene != null) {
                restore(scene);
                place(boss, scene.center, FLOOR+1, CONTEST_Z, 180);
            }
        }
        return result;
    }

    public static Vec3d allySendOutPosition(ActiveBattlePokemon slot) {
        if (!(slot.getActor() instanceof PlayerBattleActor actor)) return null;
        Scene scene = SCENES.get(actor.getUuid());
        if (scene == null || !slot.getBattle().getBattleId().equals(scene.battle)) return null;
        return allyPosition(scene, actor.getActivePokemon().indexOf(slot));
    }

    private static Vec3d allyPosition(Scene scene, int index) {
        if (index < 0 || index >= scene.allies.length) return null;
        return new Vec3d(scene.center + (scene.solo ? 0 : index == 0 ? ALLY_OFFSET : -ALLY_OFFSET), FLOOR+1, ALLY_Z);
    }

    private static void recallStrays(Scene scene, ServerPlayerEntity player) {
        var lane = new net.minecraft.util.math.Box(scene.center - 96, FLOOR - 60, CONTEST_Z - 160,
            scene.center + 96, FLOOR + 400, CONTEST_Z + 160);
        for (var entity : scene.world.getEntitiesByClass(PokemonEntity.class, lane, e -> e.isAlive() && e.age > 60
                && e.getBeamMode() == 0 && player.getUuid().equals(e.getOwnerUuid()) && !scene.battle.equals(e.getBattleId()))) {
            if (entity.getPokemon().getEntity() == entity) entity.recallWithAnimation();
            else entity.discard();
        }
    }

    private static void positionAllies(Scene scene, PokemonBattle battle, ServerPlayerEntity player) {
        if (scene.world.getTime() % 20 == 0) recallStrays(scene, player);
        var actor = battle.getActor(player);
        if (actor == null) return;
        var slots = actor.getActivePokemon();
        for (int index = 0; index < Math.min(scene.allies.length, slots.size()); index++) {
            var active = slots.get(index);
            var pokemon = active.getBattlePokemon();
            var ally = pokemon == null ? null : pokemon.getEntity();
            if (ally == null || ally.isRemoved() || !active.isAlive() ||
                    ally.getWorld() != scene.world || !scene.battle.equals(ally.getBattleId())) {
                scene.allies[index] = null;
                continue;
            }
            var spot = allyPosition(scene, index);
            float yaw = (float)-Math.toDegrees(Math.atan2(scene.boss.getX() - spot.x,
                scene.boss.getZ() - spot.z));
            if (scene.allies[index] != ally &&
                    Math.hypot(ally.getX() - spot.x, ally.getZ() - spot.z) > .75
                    || Math.abs(ally.getY() - spot.y) > 6) {
                place(ally, spot.x, spot.y, spot.z, yaw);
            } else {
                face(ally, yaw);
            }
            scene.allies[index] = ally;
        }
        if (!scene.openingTipSent && battle.getStarted() &&
                (scene.allies[0] != null || scene.allies[1] != null)) {
            scene.openingTipSent = true;
            sendTip(player, PhaseMechanics.OriginTip.START, scene.solo ? "solo" : "");
        }
    }

    private static void sendTip(ServerPlayerEntity player, PhaseMechanics.OriginTip tip, String detail) {
        if (ServerPlayNetworking.canSend(player, PhaseMechanics.Cue.ID))
            ServerPlayNetworking.send(player, PhaseMechanics.Cue.origin(tip, detail));
    }

    private static void scale(PokemonEntity boss, float scale) {
        boss.getPokemon().setScaleModifier(scale);
        boss.getDataTracker().set(PokemonEntity.getSCALE_MODIFIER(), scale);
        boss.calculateDimensions();
    }

    private static void place(PokemonEntity boss, double x, double y, double z, float yaw) {
        boss.setVelocity(0,0,0);
        boss.setPosition(x,y,z);
        face(boss, yaw);
    }

    private static void face(PokemonEntity pokemon, float yaw) {
        pokemon.setYaw(yaw);
        pokemon.setBodyYaw(yaw);
        pokemon.setHeadYaw(yaw);
    }

    private static void say(ServerPlayerEntity player, String line) {
        Tips.send(player, line);
    }

    private static double ease(double f) {
        double p = Math.max(0, Math.min(1, f));
        return p*p*(3-2*p);
    }

    private static void tick(MinecraftServer server) {
        int now = server.getTicks();
        var iterator = SCENES.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var scene = entry.getValue();
            var player = server.getPlayerManager().getPlayer(entry.getKey());
            boolean inCourt = player != null && player.getServerWorld() == scene.world;
            if (scene.awaitingDeparture) {
                if (inCourt && Trials.holdOriginRuins(entry.getKey(), scene.battle)) continue;
                repairCourt(scene);
                iterator.remove();
                continue;
            }
            var battle = scene.battle == null ? null : BattleRegistry.getBattle(scene.battle);
            if (player == null || player.getServerWorld() != scene.world || scene.boss.isRemoved()
                    || scene.battle != null && (battle == null || battle.getEnded())) {
                clearActors(scene);
                if (!scene.boss.isRemoved()) place(scene.boss, scene.center, FLOOR+1, CONTEST_Z, 180);

                if (inCourt && scene.battle != null && Trials.holdOriginRuins(entry.getKey(), scene.battle)) {
                    scene.awaitingDeparture = true;
                    continue;
                }
                repairCourt(scene);
                iterator.remove();
                continue;
            }
            int age=now-scene.start;
            if (scene.battle == null && age < ARRIVAL) {
                if (age == 7) {
                    new PlayPosableAnimationPacket(scene.boss.getId(), Set.of("origin_arrival"), List.of())
                        .sendToPlayers(List.of(player));
                }

                var pose = TransformScript.arrival(scene.center, scene.ledge, age);
                scale(scene.boss, (float)(scene.originalScale * 4 * pose.scale()));
                place(scene.boss, pose.root().x(), pose.root().y(), pose.root().z(), (float)pose.yaw());
                if (age == 106) rumble(scene, scene.ledge, .66f);
                if (age == ARRIVAL - 1) scale(scene.boss, scene.originalScale * 4);
            } else if (scene.battle == null && age > ARRIVAL+scene.linger) {
                restore(scene);
                place(scene.boss, scene.center, FLOOR+1, CONTEST_Z, 180);
                iterator.remove();
                continue;
            }
            if (scene.shrink >= 0) {
                int elapsed = now - scene.shrink;
                double shrink = ease((elapsed-24)/37.0);
                double translation = ease((elapsed-29)/53.0);
                double altitude = 19 * ease((elapsed-10)/28.0) * (1-ease((elapsed-59)/34.0));
                double z = scene.ledge+(CONTEST_Z-scene.ledge)*translation;
                scale(scene.boss, (float)(scene.originalScale * (4 - 3 * shrink)));
                place(scene.boss, scene.center, PLATFORM+altitude, z, 180);
                if (elapsed == 14) rumble(scene, scene.ledge, .81f);
                if (elapsed >= RETURN_FLIGHT - 1) {
                    place(scene.boss, scene.center, FLOOR+1, CONTEST_Z, 180);
                    brace(scene, false);
                    scene.shrink = -1;
                }
            }
            if (battle != null) positionAllies(scene, battle, player);
            tickRuinImpact(scene, now);
            if (!scene.collapse.isEmpty()) {
                for (int i=0; i<224 && !scene.collapse.isEmpty(); i++) rupture(scene, scene.collapse.removeFirst());
                if (scene.collapse.isEmpty()) repairPillarCaps(scene);
            }
        }
    }

    private static void rumble(Scene scene, double z, float pitch) {
        var owner = scene.world.getServer().getPlayerManager().getPlayer(ownerOf(scene));
        if (owner != null)
            Trials.cinematicSound(owner, TrialMod.SOUNDS.get("arena_impact_earth_rubble"), scene.center, PLATFORM, z, .85f, pitch);
    }

    private static UUID ownerOf(Scene scene) {
        return scene.boss.getPokemon().getPersistentData().getUuid(OWNER);
    }

    private static void cast(PokemonBattle battle, PokemonEntity boss, String clip) {
        double units = 16.0/boss.getPokemon().getEffectiveScale();
        double distance = 12;
        for (var active : battle.getActivePokemon()) {
            var actor = active.getBattlePokemon();
            var target = actor == null ? null : actor.getEntity();
            if (target == null || target == boss) continue;
            distance = Math.hypot(target.getX()-boss.getX(),target.getZ()-boss.getZ());
            break;
        }
        String variables = String.format(Locale.ROOT, "v.arena_range=%.3f; v.arena_ground=%.3f;",
            Math.clamp(distance, 3, 64)*units, (PLATFORM-boss.getY())*units);
        new PlayPosableAnimationPacket(boss.getId(), Set.of(clip), List.of(variables)).sendToPlayers(battle.getPlayers());
    }

    private static void receive(PokemonBattle battle, PokemonEntity boss, String cue, String detail) {
        if (!isOrigin(boss)) return;
        Scene scene=scene(boss);
        if (scene == null || scene.boss != boss || !battle.getBattleId().equals(scene.battle)) return;
        var tip = PhaseMechanics.OriginTip.fromSignal(cue);
        if (tip != null) for (var player : battle.getPlayers()) sendTip(player, tip, scene.solo && tip == PhaseMechanics.OriginTip.ZENITH ? "solo" : detail);
        switch (cue) {
            case "convergence" -> {
                if (scene.braced) scene.shrink = boss.getServer().getTicks();
                cast(battle, boss, "origin_convergence");
            }
            case "zenith", "inferno", "verdure" -> cast(battle, boss, "origin_genesis");
            case "deluge" -> cast(battle, boss, "origin_tide");
            case "stagger" -> {
                cast(battle, boss, "origin_stagger");
                if(detail!=null && detail.matches("[1-3]") && Integer.parseInt(detail)>scene.sanctuaries){
                    scene.sanctuaries=Integer.parseInt(detail);
                    for(var player:battle.getPlayers())
                        Tips.send(player,Tips.REWARD,(switch(scene.sanctuaries){
                            case 1->net.minecraft.text.Text.translatable("cobblemon.species.dialga.name");
                            case 2->net.minecraft.text.Text.translatable("cobblemon.species.palkia.name");
                            default->net.minecraft.text.Text.translatable("cobblemon.species.giratina.name");
                        })
                            .append("  •  ").append(net.minecraft.text.Text.translatable("trial.refuge",scene.sanctuaries)),true);
                }
            }
            case "refract" -> {
                for(var player:battle.getPlayers())Tips.send(player,Tips.REWARD,
                    net.minecraft.text.Text.translatable("cobblemon.species.palkia.name")
                    .append("  •  ").append(net.minecraft.text.Text.translatable("phase.empyrean_trial.space_rend"))
                    .append("  ✕"),true);
            }
            case "strike" -> cast(battle, boss, "origin_distortion");
            case "riteimpact" -> cast(battle, boss, "firmamentfall");
            case "unmaking", "collapse" -> {
                cast(battle, boss, "origin_unmaking");
                rumble(scene, 46.5, cue.equals("unmaking") ? .74f : .59f);
                if (cue.equals("unmaking")) launchMeteor(scene);
            }
        }
    }

    private static void launchMeteor(Scene scene) {
        if (scene.meteorAt >= 0) return;
        scene.meteorAt = scene.world.getServer().getTicks();
        scene.meteor.add(TrialSpectacle.display(scene.world, "empyrean_trial:unmaking_meteor", 38,35,38));
        for (int i = 0; i < 8; i++) {
            double width = 22 - 2.1*i;
            scene.meteor.add(TrialSpectacle.display(scene.world, "empyrean_trial:meteor_wake", width, 17-i*.8, width));
        }
        tickRuinImpact(scene, scene.meteorAt);
        scene.meteor.removeIf(part -> !scene.world.spawnEntity(part));
    }

    private static void tickRuinImpact(Scene scene, int now) {
        if (scene.meteorAt >= 0 && !scene.meteorLanded) {
            int age = now - scene.meteorAt;
            for (int i = 0; i < scene.meteor.size(); i++) {
                var part = scene.meteor.get(i);
                int delay = i == 0 ? 0 : 8 + i*5;
                double progress = Math.clamp((age-delay) / (double)METEOR_FALL, 0, 1);
                double fall = .4*progress + .6*progress*progress;
                double flare = i == 0 ? 0 : .95*Math.sin(i*3.9+progress*6);
                part.setPosition(scene.center + 17*(1-fall) + flare,
                    PLATFORM + 74*(1-fall) + 9 + (age < delay ? 45 : 0),
                    46.5+14*(1-fall));
                part.setYaw((float)(i*31 + progress*82));
            }
            if (age >= METEOR_FALL) {
                scene.meteorLanded = true;
                scene.meteor.forEach(Entity::discard);
                scene.meteor.clear();
                rumble(scene, 46.5, .54f);
                prepareCollapse(scene);
            }
        }
        var falling = scene.debris.entrySet().iterator();
        while (falling.hasNext()) {
            var entry = falling.next();
            var model = entry.getKey();
            int age = now - entry.getValue();
            if (age >= 28) {
                model.discard();
                falling.remove();
            } else {
                model.setPosition(model.getX() + .035, model.getY() - .055 * age, model.getZ());
            }
        }
    }

    private static void prepareCollapse(Scene scene) {
        Trials.markArenaScarred(ownerOf(scene), scene.world.getServer());
        int center = (int)Math.floor(scene.center);
        int end = (int)Math.floor(scene.ledge)-1;
        for (int z=end; z>=ArenaLayout.FRONT; z--) {
            for (int dx=-ArenaLayout.HALF_WIDTH; dx<=ArenaLayout.HALF_WIDTH; dx++) {
                int scar=Math.floorMod(z*19+dx*13+(z/4)*(dx/3)*7,31);
                boolean rift=Math.abs(dx-(z-48)/3)<2 || Math.abs(dx+(z-49)/3)<2;
                if (openCorner(dx,z,end) || scar < (rift?28:9))
                    scene.collapse.add(new BlockPos(center+dx,FLOOR,z));
                if(!scene.world.getBlockState(new BlockPos(center+dx,FLOOR+1,z)).isOf(TrialMod.PILLAR))continue;

                if(Math.abs(Math.abs(dx)-20)<=1 && ((scene.sanctuaries>=1 && Math.abs(z-34)<=1)
                    || (scene.sanctuaries>=2 && Math.abs(z-46)<=1)
                    || (scene.sanctuaries>=3 && Math.abs(z-58)<=1)))continue;
                for (int y=FLOOR+1; y<=FLOOR+ArenaLayout.PILLAR_HEIGHT; y++) {
                    var pos=new BlockPos(center+dx,y,z);
                    if (scene.world.getBlockState(pos).isOf(TrialMod.PILLAR)) scene.collapse.add(pos);
                }
            }
        }
        var wave = new java.util.ArrayList<>(scene.collapse);
        wave.sort(java.util.Comparator.comparingDouble(pos ->
            Math.hypot(pos.getX()-scene.center, pos.getZ()-46.5) - .012*pos.getY()));
        scene.collapse.clear();
        scene.collapse.addAll(wave);
    }

    static boolean openCorner(int x, int z, int end) {
        int near = z - ArenaLayout.FRONT;
        int far = end - z;
        int edge = ArenaLayout.HALF_WIDTH - Math.abs(x);
        if (edge < 0 || near < 0 || far < 0) return false;
        int corner = near < far ? (x < 0 ? 9 : 5) : (x < 0 ? 6 : 10);
        return 2*edge + Math.min(near,far) < corner*2;
    }

    private static void repairPillarCaps(Scene scene) {
        for (var pos : scene.originalStone.keySet()) {
            if (!scene.world.getBlockState(pos).isOf(ruinedPillar)) continue;
            var above = scene.world.getBlockState(pos.up());
            var below = scene.world.getBlockState(pos.down());
            scene.world.setBlockState(pos, ruinedPillar.section(above.isOf(ruinedPillar),
                below.isOf(ruinedPillar)).with(EmpyreanPillar.PART,scene.world.getBlockState(pos).get(EmpyreanPillar.PART))
                .with(EmpyreanPillar.STYLE,scene.world.getBlockState(pos).get(EmpyreanPillar.STYLE)), 2);
        }
    }

    private static void rupture(Scene scene, BlockPos pos) {
        var old = scene.world.getBlockState(pos);
        BlockState replacement;
        boolean drop = false;
        int dx = pos.getX() - (int)Math.floor(scene.center);
        int z = pos.getZ();
        int pattern = Math.floorMod(17*dx + 11*z, 19);
        boolean corner = openCorner(dx,z,(int)Math.floor(scene.ledge)-1);
        if (old.isOf(TrialMod.MARBLE)) {
            drop = ArenaLayout.columnTop(dx,z)==0 && (corner || pattern == 0 && Math.abs(dx-(z-48)/3) <= 1);
            replacement = drop ? Blocks.BARRIER.getDefaultState() : OriginRubble.cracked(old,ruinedMarble.getDefaultState());
        }
        else if (old.isOf(TrialMod.PILLAR)) {
            var above = scene.world.getBlockState(pos.up());
            var below = scene.world.getBlockState(pos.down());

            int cx=dx-EmpyreanPillar.dx(old),cz=z-EmpyreanPillar.dz(old);
            int height=OriginRubble.fractureHeight(cx,cz);
            drop = pos.getY() > FLOOR+height;
            replacement=drop ? Blocks.AIR.getDefaultState() : ruinedPillar.section(above.isOf(TrialMod.PILLAR)||above.isOf(ruinedPillar),
                below.isOf(TrialMod.PILLAR)||below.isOf(ruinedPillar)).with(EmpyreanPillar.PART,old.get(EmpyreanPillar.PART))
                .with(EmpyreanPillar.STYLE,old.get(EmpyreanPillar.STYLE));
        } else return;
        if (scene.world.setBlockState(pos, replacement, 2)) {
            scene.originalStone.put(pos, old);
            if(drop && pos.getY()==FLOOR){
                int depth=Island.courtDepth(dx,z);
                for(int d=1;d<=depth;d++){
                    var below=pos.down(d);
                    var stone=scene.world.getBlockState(below);
                    if(stone.isAir())continue;
                    scene.originalStone.putIfAbsent(below,stone);
                    scene.world.setBlockState(below,Blocks.AIR.getDefaultState(),2);
                }
            }
            if (drop && scene.debris.size() < 64) {
                var piece = TrialSpectacle.display(scene.world, "empyrean_trial:ruined_marble", .9);
                piece.setPosition(pos.getX()+.5, pos.getY(), pos.getZ()+.5);
                if (scene.world.spawnEntity(piece)) scene.debris.put(piece, scene.world.getServer().getTicks());
            }
        }
    }

    private static void restore(Scene scene) {
        if (!scene.awaitingDeparture) clearActors(scene);
        repairCourt(scene);
    }

    private static void clearActors(Scene scene) {
        scene.meteor.forEach(Entity::discard);
        scene.debris.keySet().forEach(Entity::discard);
        scene.meteor.clear();
        scene.debris.clear();
        if (!scene.boss.isRemoved()) {
            brace(scene, false);
            scale(scene.boss, scene.originalScale);
        }
        scene.collapse.clear();
    }

    private static void repairCourt(Scene scene) {
        scene.originalStone.forEach((pos, state) -> {
            var current=scene.world.getBlockState(pos);
            if (current.isOf(ruinedMarble)||current.isOf(ruinedPillar)||
                    current.isOf(Blocks.BARRIER)||current.isOf(Blocks.AIR))
                scene.world.setBlockState(pos, state, 2);
        });

        scene.originalStone.forEach((pos,state)->{
            if(state.isOf(TrialMod.PILLAR))EmpyreanPillar.reconnect(scene.world,pos);
        });
        scene.originalStone.clear();
        if (scene.meteorLanded) Trials.markArenaRepaired(ownerOf(scene));
    }
}
