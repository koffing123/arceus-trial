package dev.empyrean.trial;

import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.battles.ShowdownInterpreter;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket;
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormEntityParticlePacket;
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import kotlin.Unit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

final class TrialSpectacle {
    private record Invocation(String name, String species, String effect, int contact, int duration) {
        boolean flying() {
            return switch (effect) {
                case "flame", "moon", "drain", "chain" -> true;
                default -> false;
            };
        }
        String animationName() {
            return name.toLowerCase(java.util.Locale.ROOT).replace(" ","");
        }
    }
    private static final Map<String, Invocation> INVOCATIONS = Map.ofEntries(
        Map.entry("spacialrend", new Invocation("Spacial Rend","palkia","rift",35,70)),
        Map.entry("sacredfire", new Invocation("Sacred Fire","hooh","flame",22,39)),
        Map.entry("sunsteelstrike", new Invocation("Sunsteel Strike","solgaleo","solar",16,26)),
        Map.entry("moongeistbeam", new Invocation("Moongeist Beam","lunala","moon",26,45)),
        Map.entry("surgingstrikes", new Invocation("Surging Strikes","urshifu form=Rapid-Strike","tide",10,41)),
        Map.entry("thundercage", new Invocation("Thunder Cage","regieleki","storm",15,32)),
        Map.entry("seedflare", new Invocation("Seed Flare","shaymin","bloom",19,33)),
        Map.entry("thousandarrows", new Invocation("Thousand Arrows","zygarde","quiver",21,41)),
        Map.entry("oblivionwing", new Invocation("Oblivion Wing","yveltal","drain",22,42)),
        Map.entry("collisioncourse", new Invocation("Collision Course","koraidon","crash",40,60)),
        Map.entry("malignantchain", new Invocation("Malignant Chain","pecharunt","chain",19,37)));
    private record Summon(PokemonBattle battle, PokemonEntity actor, PokemonEntity target,
                          Invocation invocation, Vec3d entry, Vec3d stand, int start) {}
    private static final int ENTRY_START = 7;
    private static final int ATTACK_START = 38;
    private static final List<Summon> SUMMONS = new ArrayList<>();

    static void register() {
        for (String material : List.of("unmaking_meteor","meteor_wake"))
            Registry.register(Registries.BLOCK, TrialMod.id(material),
                new Block(AbstractBlock.Settings.create().nonOpaque()));
        ServerTickEvents.END_SERVER_TICK.register(server -> tick(server.getTicks()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            SUMMONS.forEach(s -> s.actor().discard());
            SUMMONS.clear();
        });
        ShowdownInterpreter.registerUpdateInstructionParser("-empyreanrestore", (battle, instructions, msg, remaining) ->
            current -> current.dispatchGo(() -> {
                restoreHealth(current, msg.argumentAt(0), msg.argumentAt(1));
                return Unit.INSTANCE;
            }));
        ShowdownInterpreter.registerUpdateInstructionParser("-empyreaninvocation", (battle, instructions, msg, remaining) ->
            current -> current.dispatchGo(() -> {
                String move = msg.argumentAt(1);
                var invocation = move == null ? null : INVOCATIONS.get(move);
                if (invocation != null && !current.getEnded()) for (var p : current.getPlayers()) {
                    if (ServerPlayNetworking.canSend(p, PhaseMechanics.Cue.ID))
                        ServerPlayNetworking.send(p, PhaseMechanics.Cue.origin(PhaseMechanics.OriginTip.INVOCATION, invocation.name()));
                }
                return Unit.INSTANCE;
            }));
        ShowdownInterpreter.registerUpdateInstructionParser("-empyreanseal", (battle, instructions, msg, remaining) ->
            current -> current.dispatchGo(() -> {
                if (!current.getEnded()) for (var p : current.getPlayers()) {
                    if (ServerPlayNetworking.canSend(p, PhaseMechanics.Cue.ID))
                        ServerPlayNetworking.send(p, PhaseMechanics.Cue.origin(PhaseMechanics.OriginTip.COUNCIL, msg.argumentAt(1)));
                }
                return Unit.INSTANCE;
            }));
        ShowdownInterpreter.registerUpdateInstructionParser("-empyreaninvoke", (battle, instructions, msg, remaining) ->
            current -> {
                current.dispatchGo(() -> {
                    var boss = msg.battlePokemon(0, current);
                    var target = msg.battlePokemon(2, current);
                    String move = msg.argumentAt(1);
                var invocation = move == null ? null : INVOCATIONS.get(move);
                    if (!current.getEnded() && invocation != null && boss != null && target != null &&
                            boss.getEntity() != null && target.getEntity() != null && Trials.isBoss(boss.getEntity()))
                        summon(current, boss.getEntity(), target.getEntity(), invocation);
                    return Unit.INSTANCE;
                });
                String id = msg.argumentAt(1);
                var move = id == null ? null : INVOCATIONS.get(id);
                if (move != null)
                    current.dispatchWaiting((ATTACK_START+move.contact()+5)/20f, () -> Unit.INSTANCE);
            });
    }

    private static void restoreHealth(PokemonBattle battle, String key, String value) {
        if (key == null || value == null || !value.matches("[0-9]{1,8}")) return;
        UUID id;
        try { id = UUID.fromString(key); } catch (IllegalArgumentException ex) { return; }
        int health = Integer.parseInt(value);
        for (var actor : battle.getActors()) for (var mon : actor.getPokemonList()) {
            if (!mon.getUuid().equals(id)) continue;
            mon.getEffectedPokemon().setCurrentHealth(health);
            mon.sendUpdate();
            return;
        }
    }

    private static void summon(PokemonBattle battle, PokemonEntity boss, PokemonEntity target, Invocation rite) {
        if (!(boss.getWorld() instanceof ServerWorld world) || target.getWorld() != world) return;
        try {
            var actor = PokemonProperties.Companion.parse(rite.species()+" uncatchable=true").createEntity(world);
            actor.setAiDisabled(true);
            actor.setEnablePoseTypeRecalculation(false);
            pose(actor,rite.flying() ? PoseType.HOVER : PoseType.STAND);
            actor.setInvulnerable(true);
            actor.setNoGravity(true);
            actor.setSilent(true);
            actor.addCommandTag("empyrean_invocation");
            actor.setBattleId(battle.getBattleId());
            double height = rite.flying() ? 1.8 : 0;
            var entry = new Vec3d(boss.getX()+5.5, boss.getY()+height, boss.getZ()+2.5);
            var stand = new Vec3d(entry.x-1.4, entry.y+(rite.flying() ? 1.25 : 0), entry.z-4.4);
            faceAt(actor,target,entry);
            actor.setInvisible(true);
            if (!world.spawnEntity(actor)) return;
            new SpawnSnowstormParticlePacket(TrialMod.id("invocation_gate"),
                entry.add(0, actor.getHeight()*.55, 0)).sendToPlayers(battle.getPlayers());
            SUMMONS.add(new Summon(battle, actor, target, rite, entry, stand, world.getServer().getTicks()));
        } catch (RuntimeException ex) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not show Legendarium apparition {}", rite.species(), ex);
        }
    }

    private static void pose(PokemonEntity actor, PoseType type) {
        actor.getDataTracker().set(PokemonEntity.getPOSE_TYPE(),type);
        actor.setPokemonFlying(type == PoseType.FLY || type == PoseType.HOVER);
    }

    private static void clip(Summon scene, String name) {
        new PlayPosableAnimationPacket(scene.actor().getId(),
            Set.of("q.bedrock_stateful('empyrean_invocation', '"+name+"')"),
            List.of()).sendToPlayers(scene.battle().getPlayers());
    }

    static int rehearse(ServerPlayerEntity player, String key) {
        var rite = INVOCATIONS.get(key);
        var boss = Trials.bossOf(player);
        var battle = com.cobblemon.mod.common.battles.BattleRegistry.getBattleByParticipatingPlayer(player);
        if (rite == null || boss == null || !boss.getPokemon().getAspects().contains("gospel") ||
            battle == null || battle.getEnded() || !battle.getBattleId().equals(boss.getBattleId()) ||
            SUMMONS.stream().anyMatch(s -> s.battle() == battle)) return 0;
        var target = Trials.activeOpponent(battle, player.getUuid(), boss);
        if (target == null) return 0;
        summon(battle, boss, target, rite);
        return 1;
    }

    private static double ease(double f) {
        f = Math.clamp(f, 0, 1);
        return f*f*(3-2*f);
    }

    private static double pulse(int t,int contact,int reach,int recovery) {
        return ease(1+(t-contact)/(double)reach) * (1-ease((t-contact-2)/(double)recovery));
    }

    private static Vec3d motion(Summon scene, int age) {
        var rite = scene.invocation();
        int t = age - ATTACK_START;
        double start = ease((age-ENTRY_START)/28d);
        double exit = ease((t-rite.duration())/15d);
        double travel = start*(1-exit);
        var center = scene.entry().lerp(scene.stand(),travel);
        var axis = scene.target().getPos().subtract(scene.stand()).multiply(1,0,1);
        double distance = axis.length();
        if (distance < .01) return center;
        var forward = axis.multiply(1/distance);
        var right = new Vec3d(-forward.z,0,forward.x);
        double arc = Math.sin(Math.PI*travel);
        double lateral = arc * (rite.flying() ? 1.05 : .38);
        double lift = arc * (rite.flying() ? 1.25 : .12);
        double thrust = 0;
        if (t>=0 && t<rite.duration()) {
            int hit = rite.contact();
            double beat = pulse(t,hit,Math.min(10,hit),Math.max(3,rite.duration()-hit-2));
            double reach = Math.max(0,distance-1.6);
            switch (rite.effect()) {
                case "crash", "solar" -> {
                    double p = pulse(t,hit,rite.effect().equals("crash")?16:12,rite.duration()-hit-2);
                    thrust = reach*p;
                    lift += (rite.effect().equals("solar")?2.15:1.1)*Math.sin(Math.PI*p);
                    lateral += .62*Math.sin(Math.PI*p);
                }
                case "tide" -> {
                    double rush = ease(t/10d)*(1-ease((t-28)/13d));
                    thrust = reach*rush;
                    lateral += .58*(pulse(t,10,6,4)-pulse(t,17,5,5)+pulse(t,25,5,6));
                }
                case "flame" -> {lift += 1.5*beat; lateral -= .9*beat; thrust = 1.5*beat;}
                case "moon" -> {lift += 1.9*beat; thrust = -.7*beat;}
                case "drain" -> {lift -= 1.1*beat; thrust = 2.6*beat;}
                case "storm" -> {lift += 1.2*beat; lateral += .5*Math.sin(t*.47)*beat;}
                case "bloom" -> lift += .82*pulse(t,hit,6,9);
                case "rift" -> {lateral -= .8*beat; thrust = 1.45*beat;}
                case "quiver" -> thrust = .63*beat;
                case "chain" -> {lateral -= 1.15*beat; lift += .74*beat;}
            }
        }
        return center.add(right.multiply(lateral)).add(forward.multiply(thrust)).add(0,lift,0);
    }

    static void releaseGospel(PokemonEntity gospel, ServerPlayerEntity player) {
        if (gospel == null || gospel.isRemoved() ||
            !gospel.getPokemon().getAspects().contains("gospel")) return;
        gospel.setNoGravity(true);
        gospel.setVelocity(0,0,0);
        Trials.play(gospel,"empyrean_gospel_release");
        new SpawnSnowstormParticlePacket(TrialMod.id("gospel_release"),
            new Vec3d(gospel.getX(), gospel.getY()+gospel.getHeight()*.53,
                gospel.getZ())).sendToPlayer(player);
    }

    private static void faceAt(PokemonEntity actor, PokemonEntity target, Vec3d p) {
        actor.setPosition(p.x,p.y,p.z);
        float yaw = (float)-Math.toDegrees(Math.atan2(target.getX()-p.x, target.getZ()-p.z));
        actor.setYaw(yaw);
        actor.setBodyYaw(yaw);
        actor.setHeadYaw(yaw);
    }

    private static void tick(int now) {
        var iterator = SUMMONS.iterator();
        while (iterator.hasNext()) {
            var scene = iterator.next();
            int age = now - scene.start();
            var actor = scene.actor();
            var target = scene.target();
            int attackAge = age - ATTACK_START;
            int end = ATTACK_START + scene.invocation().duration() + 15;
            if (age >= end || actor.isRemoved() || scene.battle().getEnded() || scene.battle().getPlayers().isEmpty()) {
                actor.discard();
                iterator.remove();
                continue;
            }
            String style = scene.invocation().effect();
            faceAt(actor,target,motion(scene,age));
            if (age == 5) actor.setInvisible(false);
            if (age == ENTRY_START) clip(scene,scene.invocation().animationName()+"_entry");
            if (age == end-2) actor.setInvisible(true);
            if (attackAge == 0) clip(scene,scene.invocation().animationName()+"_strike");
            int contact = scene.invocation().contact();
            boolean strike = attackAge == contact || style.equals("tide") && (attackAge == 17 || attackAge == 25);
            if (strike && !target.isRemoved()) {
                    String effect = scene.invocation().effect();
                    String ray = effect.equals("moon") || effect.equals("drain") ? effect + "_ray" : effect;
                    new SpawnSnowstormEntityParticlePacket(Identifier.of("gospel_arceus","rite_"+ray),
                        actor.getId(), List.of("target"), target.getId(), List.of("target")).sendToPlayers(scene.battle().getPlayers());
            }
            if ((attackAge == contact+6 || style.equals("tide") && (attackAge == 23 || attackAge == 31))
                    && !target.isRemoved()) {
                new SpawnSnowstormEntityParticlePacket(Identifier.of("gospel_arceus","rite_"+scene.invocation().effect()+"_sparks"),
                    target.getId(), List.of("target"), null,List.of()).sendToPlayers(scene.battle().getPlayers());
            }
        }
    }

    static DisplayEntity.BlockDisplayEntity display(ServerWorld world, String material, double size) {
        return display(world,material,size,size,size);
    }

    static DisplayEntity.BlockDisplayEntity display(ServerWorld world, String material, double width, double height, double depth) {
        var model = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
        var nbt = new NbtCompound();
        var block = new NbtCompound();
        block.putString("Name",material);
        nbt.put("block_state",block);
        var transform = new NbtCompound();
        transform.put("scale",vector((float)width,(float)height,(float)depth));
        transform.put("translation",vector((float)(-width/2),(float)(-height/2),(float)(-depth/2)));
        var rotation = vector(0,0,0);
        rotation.add(NbtFloat.of(1));
        transform.put("left_rotation", rotation);
        transform.put("right_rotation", rotation.copy());
        nbt.put("transformation",transform);
        nbt.putFloat("view_range",4f);
        nbt.putFloat("width",(float)Math.max(width,depth));
        nbt.putFloat("height",(float)height);
        nbt.putInt("teleport_duration", 2);
        if (material.equals("empyrean_trial:meteor_wake") || material.equals("empyrean_trial:unmaking_meteor")) {
            var light = new NbtCompound();
            light.putInt("block",material.endsWith("wake") ? 15 : 10);
            light.putInt("sky",15);
            nbt.put("brightness",light);
        }
        model.readNbt(nbt);
        return model;
    }

    private static NbtList vector(float x, float y, float z) {
        var v = new NbtList();
        v.add(NbtFloat.of(x));
        v.add(NbtFloat.of(y));
        v.add(NbtFloat.of(z));
        return v;
    }
}
