package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.Finale;
import dev.empyrean.trial.finale.FlightPath;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

final class FinaleAudio {
    private static final Identifier WIND=Finale.id("flight_wind");
    private static final Identifier SCORE=Finale.id("empyrean_score");
    private static final Identifier BEAM=Finale.id("cosmic_beam");
    private static final Identifier THUNDER=Identifier.of("minecraft","entity.lightning_bolt.thunder");

    private static final int OPENING_CHARGE=288, SECOND_CHARGE=398;
    private static final List<SoundInstance> SOUNDS=new ArrayList<>();
    private static int previousTick=-1;
    private static Wind wind;
    private static PositionedSoundInstance score;

    static boolean enabled(MinecraftClient client){
        return dev.empyrean.trial.client.TrialPreferences.get().music()
            && client.options.getSoundVolume(SoundCategory.MUSIC)>0
            && client.options.getSoundVolume(SoundCategory.MASTER)>0;
    }

    static void score(MinecraftClient client){
        if(!enabled(client) || score!=null && client.getSoundManager().isPlaying(score))return;
        client.getMusicTracker().stop();
        score=new PositionedSoundInstance(SCORE,SoundCategory.MUSIC,.84f,1f,SoundInstance.createRandom(),
            true,0,SoundInstance.AttenuationType.NONE,0,0,0,true);
        client.getSoundManager().play(score);
    }

    static void stopScore(MinecraftClient client){
        if(score==null)return;
        client.getSoundManager().stop(score);
        score=null;
    }

    static void tick(MinecraftClient client,boolean flying,int tick){
        if(flying){
            if(crossed(tick,OPENING_CHARGE))cue(client,BEAM,SoundCategory.PLAYERS,.63f,1);
            if(crossed(tick,SECOND_CHARGE))cue(client,BEAM,SoundCategory.PLAYERS,.52f,1);
            wind(client,tick/20d);
        }
        for(int lightning:FinaleStorm.flashes(flying)){
            if(crossed(tick,lightning+12))cue(client,THUNDER,SoundCategory.WEATHER,.19f,.87f);
        }
        previousTick=Math.max(previousTick,tick);
    }

    private static boolean crossed(int tick,int cue){
        return previousTick<cue && tick>=cue && tick-cue<=10;
    }

    static void collapseBroken(MinecraftClient client){
        cue(client,net.minecraft.sound.SoundEvents.BLOCK_GLASS_BREAK.getId(),SoundCategory.HOSTILE,1f,.6f);
        cue(client,net.minecraft.sound.SoundEvents.ITEM_TRIDENT_RETURN.getId(),SoundCategory.HOSTILE,.9f,.6f);
        cue(client,net.minecraft.sound.SoundEvents.BLOCK_BEACON_DEACTIVATE.getId(),SoundCategory.HOSTILE,1f,.7f);
    }

    private static void cue(MinecraftClient client,Identifier id,SoundCategory category,float volume,float pitch){
        var sound=new PositionedSoundInstance(id,category,volume,pitch,SoundInstance.createRandom(),
            false,0,SoundInstance.AttenuationType.NONE,0,0,0,true);
        SOUNDS.add(sound);
        client.getSoundManager().play(sound);
    }

    private static void wind(MinecraftClient client,double seconds){
        if(seconds>=FlightPath.LAND) {
            if(wind!=null){client.getSoundManager().stop(wind);wind=null;}
            return;
        }
        if(wind==null){
            wind=new Wind();
            client.getSoundManager().play(wind);
        }
        double swell=FlightPath.ease(seconds/1.4);
        double lift=FlightPath.ease((seconds-FlightPath.CATCH)/4);
        double dive=1-FlightPath.ease((seconds-(FlightPath.LAND-2.0))/2.0);
        wind.target=(float)(swell*dive*(.31+.18*lift+.07*Math.sin(seconds*.86)*lift));
    }

    static void reset(MinecraftClient client){
        for(var sound:SOUNDS)client.getSoundManager().stop(sound);
        SOUNDS.clear();
        if(wind!=null){client.getSoundManager().stop(wind);wind=null;}
        previousTick=-1;
    }

    private static final class Wind extends MovingSoundInstance {
        private float target;

        Wind(){
            super(SoundEvent.of(WIND),SoundCategory.AMBIENT,SoundInstance.createRandom());
            repeat=true;
            relative=true;
            attenuationType=SoundInstance.AttenuationType.NONE;
            volume=.015f;
        }

        @Override public void tick(){
            volume+=(target-volume)*.24f;
        }
    }

    private FinaleAudio(){}
}
