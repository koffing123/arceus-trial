package dev.empyrean.trial.compat.loader.api;

import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;

public final class FabricLoader {
    private static final FabricLoader INSTANCE = new FabricLoader();
    private FabricLoader() {}
    public static FabricLoader getInstance() { return INSTANCE; }
    public Path getConfigDir() { return FMLPaths.CONFIGDIR.get(); }
    public boolean isModLoaded(String id) { return LoadingModList.get().getModFileById(id) != null; }
}
