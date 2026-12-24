package dev.empyrean.trial.client;

import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;
import dev.empyrean.trial.client.finale.FinaleClient;
import dev.empyrean.trial.finale.FinalePacket;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

final class TrialAmbience {
    private enum Bed {
        SKY("sky",.11f), EMBERS("embers",.135f), TIDE("tide",.10f),
        LEAVES("leaves",.13f), VEIL("veil",.08f), STORM("storm",.11f);

        final SoundEvent sound;
        final float gain;

        Bed(String name,float gain) {
            this.sound=SoundEvent.of(TrialMod.id("ambient."+name));
            this.gain=gain;
        }
    }

    private static Loop current, previous;
    private static int checkIn;

    private static Bed scene() {
        if(TrialClient.inRealm()) {
            if(OriginCosmos.active())return Bed.STORM;
            if(TrialClient.gospelNightActive() || TrialClient.balmActive())return Bed.VEIL;
            var plate=TrialClient.plateField();
            if(plate==null)return Bed.SKY;
            return switch(plate.packet().kind()) {
                case TrialPackets.Field.FIRE -> Bed.EMBERS;
                case TrialPackets.Field.WATER -> Bed.TIDE;
                case TrialPackets.Field.GRASS -> Bed.LEAVES;
                default -> Bed.SKY;
            };
        }
        return switch(FinaleClient.ambientPhase()) {
            case FinalePacket.TRANSFORMATION, FinalePacket.RUN, FinalePacket.AFTERMATH -> Bed.STORM;
            case FinalePacket.BATTLE -> Bed.SKY;
            default -> null;
        };
    }

    static void tick(MinecraftClient client) {
        if(client.world==null || client.player==null || !client.player.isAlive()
                || !TrialClient.inRealm() && !FinaleClient.customWeather()
                || client.options.getSoundVolume(SoundCategory.AMBIENT)<=0
                || client.options.getSoundVolume(SoundCategory.MASTER)<=0) {
            stop(client);
            return;
        }
        if(client.isPaused())return;
        var manager=client.getSoundManager();
        var next=scene();
        if(previous!=null && previous.isDone())previous=null;
        if(current!=null && current.bed!=next) {
            if(previous!=null)previous.close(manager);
            previous=current;
            previous.target=0;
            current=null;
        }
        if(next==null)return;
        if(current!=null && --checkIn<=0) {
            checkIn=20;
            if(!manager.isPlaying(current)) {
                current.close(manager);
                current=null;
            }
        }
        if(current==null) {
            current=new Loop(next);
            checkIn=20;
            manager.play(current);
        }
        current.target=next.gain*(TrialClient.dialogueOpen()?.42f:TrialClient.balmActive()?.60f:1f);
    }

    static void stop(MinecraftClient client) {
        if(current!=null)current.close(client.getSoundManager());
        if(previous!=null)previous.close(client.getSoundManager());
        current=previous=null;
    }

    private static final class Loop extends MovingSoundInstance {
        final Bed bed;
        float target;

        Loop(Bed bed) {
            super(bed.sound,SoundCategory.AMBIENT,SoundInstance.createRandom());
            this.bed=bed;
            repeat=true;
            relative=true;
            attenuationType=SoundInstance.AttenuationType.NONE;
            volume=bed.gain/40;
            target=bed.gain;
        }

        @Override public void tick() {
            float step=bed.gain/40;
            volume+=Math.clamp(target-volume,-step,step);
            if(target==0 && volume<=0)setDone();
        }

        void close(SoundManager manager) {
            setDone();
            manager.stop(this);
        }
    }

    private TrialAmbience() {}
}
