package dev.empyrean.trial.client.finale;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class TipPrefs {
    private static final Logger LOG=LoggerFactory.getLogger("empyrean_trial");
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static final String KEY="hiddenTips";
    private static TreeSet<String> hidden;

    private TipPrefs(){}

    private static Path file(){return FabricLoader.getInstance().getConfigDir().resolve("empyrean_trial_client.json");}

    private static TreeSet<String> load(){
        if(hidden!=null)return hidden;
        hidden=new TreeSet<>();
        var path=file();
        if(Files.isRegularFile(path)){
            try{
                var root=GSON.fromJson(Files.readString(path,StandardCharsets.UTF_8),JsonObject.class);
                if(root!=null && root.has(KEY) && root.get(KEY).isJsonArray())
                    root.getAsJsonArray(KEY).forEach(e->hidden.add(e.getAsString()));
            }catch(IOException|RuntimeException e){
                LOG.warn("Could not read {}; showing every tip",path,e);
            }
        }
        return hidden;
    }

    static boolean hidden(String tip){return load().contains(tip);}

    static void hide(String tip){
        if(load().add(tip))save();
    }

    static void reset(){
        load().clear();
        save();
    }

    private static void save(){
        var path=file();
        try{
            JsonObject root=new JsonObject();
            if(Files.isRegularFile(path)){
                try{
                    var old=GSON.fromJson(Files.readString(path,StandardCharsets.UTF_8),JsonObject.class);
                    if(old!=null)root=old;
                }catch(RuntimeException ignored){}
            }
            var list=new com.google.gson.JsonArray();
            hidden.forEach(list::add);
            root.add(KEY,list);
            Files.createDirectories(path.getParent());
            Files.writeString(path,GSON.toJson(root),StandardCharsets.UTF_8);
        }catch(IOException e){
            LOG.warn("Could not save {}",path,e);
        }
    }
}
