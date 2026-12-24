package dev.empyrean.trial.client.finale;

import java.lang.reflect.Method;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

public final class TrialCameraCompatibility {
    private static final FabricLoader LOADER=FabricLoader.getInstance();
    private static final List<String> CAMERA_MODS=List.of("battlecam","cobblemoncinematiccombat",
        "cobblemon_battle_showtime","battlecinema","cobblemon_battlecam");
    private static final boolean EXTERNAL=CAMERA_MODS.stream().anyMatch(LOADER::isModLoaded);
    private static final IrisStatus IRIS=LOADER.isModLoaded("iris")?irisStatus():null;

    private record IrisStatus(Object api,Method inUse){}

    private TrialCameraCompatibility(){}

    static boolean battleCamera(){return !EXTERNAL && dev.empyrean.trial.client.TrialPreferences.get().battleCamera();}

    static boolean splitAvailable(){
        if(!battleCamera())return false;
        if(IRIS==null)return !LOADER.isModLoaded("iris");
        try{return !Boolean.TRUE.equals(IRIS.inUse().invoke(IRIS.api()));}
        catch(ReflectiveOperationException | LinkageError ignored){return false;}
    }

    private static IrisStatus irisStatus(){
        try{
            var api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return new IrisStatus(api.getMethod("getInstance").invoke(null),api.getMethod("isShaderPackInUse"));
        }catch(ReflectiveOperationException | LinkageError ignored){
            return null;
        }
    }
}
