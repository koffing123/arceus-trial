package dev.empyrean.trial.client.finale;

import com.cobblemon.mod.common.client.sound.BattleMusicController;
import dev.empyrean.trial.client.TrialClient;
import dev.empyrean.trial.client.TrialPreferences;
import dev.empyrean.trial.finale.Finale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

/** The arena song loops until the finale song takes over, and the crater has a song of its own after the landing. */
public final class TrialMusic {
    private static final float VOLUME=.84f;
    private static final int FADE=60, FINALE_IN=20;
    // the finale and crater songs open quietly, so the song before them stays under their first bars
    private static final int HANDOVER=140;
    private static Track arena, finale, crater;
    private static boolean changingWorld;

    static boolean enabled(MinecraftClient client) {
        return TrialPreferences.get().music()
            && client.options.getSoundVolume(SoundCategory.MUSIC)>0
            && client.options.getSoundVolume(SoundCategory.MASTER)>0;
    }

    /** True while vanilla music and Cobblemon battle themes should stay quiet. */
    public static boolean playing() {
        var client=MinecraftClient.getInstance();
        return enabled(client) && (TrialClient.inRealm() || arena!=null || finale!=null || crater!=null);
    }

    static void tick(MinecraftClient client) {
        if(client.world==null || !enabled(client)) {
            stop(client);
            return;
        }
        if(client.isPaused())return;
        var manager=client.getSoundManager();
        arena=alive(manager,arena);
        finale=alive(manager,finale);
        crater=alive(manager,crater);
        if(FinaleClient.atCrater()) {
            if(crater==null)crater=start(client,"crater_score",FINALE_IN);
            crater.fade(true,FINALE_IN);
            if(finale!=null)finale.fade(false,HANDOVER);
        } else if(crater!=null)crater.fade(false,FADE);
        if(TrialClient.inRealm()) {
            endFinale();
            if(arena==null)arena=start(client,"arena_score",FADE);
            arena.fade(true,FADE);
            var theme=BattleMusicController.INSTANCE;
            if(theme.getMusic()!=null && manager.isPlaying(theme.getMusic()))theme.endMusic();
        } else if(arena!=null && (finale!=null || crater!=null || !FinaleClient.customWeather()))
            arena.fade(false,finale!=null?HANDOVER:FADE);
    }

    static void finale(MinecraftClient client) {
        if(!enabled(client))return;
        finale=alive(client.getSoundManager(),finale);
        if(finale==null)finale=start(client,"empyrean_score",FINALE_IN);
        finale.fade(true,FINALE_IN);
    }

    static void endFinale() {
        if(finale!=null)finale.fade(false,FADE);
    }

    static void stop(MinecraftClient client) {
        if(arena!=null)arena.close(client.getSoundManager());
        if(finale!=null)finale.close(client.getSoundManager());
        if(crater!=null)crater.close(client.getSoundManager());
        arena=finale=crater=null;
    }

    public static void worldChange(boolean changing) { changingWorld=changing; }

    /** Minecraft cuts every sound when the dimension changes. The songs carry on and fade by themselves. */
    public static void stopSounds(SoundManager manager) {
        if(!changingWorld || arena==null && finale==null && crater==null) {
            manager.stopAll();
            return;
        }
        for(var category:SoundCategory.values())
            if(category!=SoundCategory.MASTER && category!=SoundCategory.MUSIC)manager.stopSounds(null,category);
    }

    private static Track alive(SoundManager manager,Track track) {
        return track==null || track.isDone() || !manager.isPlaying(track)?null:track;
    }

    private static Track start(MinecraftClient client,String name,int ticks) {
        client.getMusicTracker().stop();
        var track=new Track(name);
        track.fade(true,ticks);
        client.getSoundManager().play(track);
        return track;
    }

    private static final class Track extends MovingSoundInstance {
        private float step, level;

        Track(String name) {
            super(SoundEvent.of(Finale.id(name)),SoundCategory.MUSIC,SoundInstance.createRandom());
            repeat=true;
            relative=true;
            attenuationType=SoundInstance.AttenuationType.NONE;
            volume=0;
        }

        @Override public boolean shouldAlwaysPlay() { return true; }

        @Override public void tick() {
            level=Math.clamp(level+step,0f,1f);
            volume=VOLUME*(float)Math.sin(level*Math.PI/2);
            if(step<0 && level==0)setDone();
        }

        void fade(boolean in,int ticks) { step=(in?1f:-1f)/ticks; }

        void close(SoundManager manager) {
            setDone();
            manager.stop(this);
        }
    }

    private TrialMusic() {}
}
