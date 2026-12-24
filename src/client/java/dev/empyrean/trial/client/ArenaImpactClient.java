package dev.empyrean.trial.client;

import dev.empyrean.trial.ArenaImpact;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;
import dev.empyrean.trial.client.fx.ImpactBursts;

import java.util.Comparator;
import java.util.PriorityQueue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

final class ArenaImpactClient {
    private static final double MAX_LISTENER_DISTANCE=8.5;
    private static final PriorityQueue<Pending> pending=new PriorityQueue<>(Comparator.comparingLong(Pending::due));
    private record Pending(int phase,String sound,Vec3d source,long due,float volume) {}

    private ArenaImpactClient() {}

    static void clear() { pending.clear(); }

    static void receive(MinecraftClient client,TrialClient.PlateField field,TrialPackets.Impact packet) {
        if(field==null)return;
        var plan=ArenaImpact.fromId(packet.kind());
        if(plan==null||field.packet().kind()!=plan.phase)return;
        if(packet.missed()&&!plan.caster)return;
        var caster=new Vec3d(packet.x(),packet.y(),packet.z());
        var victim=new Vec3d(packet.targetX(),packet.targetY(),packet.targetZ());
        long hitsAt=client.world.getTime()+plan.delay;
        pending.add(new Pending(plan.phase,plan.cue,plan.caster?caster:victim,hitsAt-plan.leadTicks,1.12f));

        var size=burstSize(plan);
        if(size!=null)ImpactBursts.incoming(plan.caster?caster:victim,ImpactBursts.Palette.GOLD,size,plan.delay);
        if(plan==ArenaImpact.FIRE_SMASH&&!packet.missed()) {
            int travel=Math.clamp((int)Math.round(caster.distanceTo(victim)*.92),5,17);
            pending.add(new Pending(plan.phase,"arena_impact_earth_rubble",victim,hitsAt+travel,.94f));
            ImpactBursts.incoming(victim,ImpactBursts.Palette.GOLD,ImpactBursts.Size.HEAVY,plan.delay+travel);
        }
    }

    private static ImpactBursts.Size burstSize(ArenaImpact plan) {
        return switch(plan) {
            case RECOVER, SURF, ICE_BEAM, THUNDER, CALM_MIND, ENERGY_BALL, VINES, AIR_SLASH, GIGA_DRAIN -> null;
            case JUDGMENT, SOLAR_BEAM, ERUPTION, FIRE_SMASH -> ImpactBursts.Size.HEAVY;
            default -> ImpactBursts.Size.LIGHT;
        };
    }

    static void tick(MinecraftClient client,TrialClient.PlateField field) {
        if(field==null) { clear(); return; }
        long now=client.world.getTime();
        while(!pending.isEmpty()&&pending.peek().due<=now) {
            var hit=pending.remove();
            if(hit.phase!=field.packet().kind())continue;
            var sound=TrialMod.SOUNDS.get(hit.sound);
            if(sound==null)continue;
            var listener=client.gameRenderer.getCamera().getPos();
            var pos=withinListenerRange(listener,hit.source);
            client.getSoundManager().play(new PositionedSoundInstance(sound.getId(),SoundCategory.NEUTRAL,
                hit.volume,1f,SoundInstance.createRandom(),false,0,SoundInstance.AttenuationType.LINEAR,
                pos.x,pos.y,pos.z,false));
        }
    }

    static Vec3d withinListenerRange(Vec3d listener,Vec3d source) {
        double distance=listener.distanceTo(source);
        return distance<=MAX_LISTENER_DISTANCE?source:listener.lerp(source,MAX_LISTENER_DISTANCE/distance);
    }
}
