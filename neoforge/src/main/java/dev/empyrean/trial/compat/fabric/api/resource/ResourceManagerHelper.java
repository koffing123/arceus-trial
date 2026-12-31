package dev.empyrean.trial.compat.fabric.api.resource;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resource.ResourceReloader;
import net.minecraft.resource.ResourceType;

public final class ResourceManagerHelper {
    private static final ResourceManagerHelper CLIENT = new ResourceManagerHelper();
    public final List<ResourceReloader> listeners = new ArrayList<>();
    public static ResourceManagerHelper get(ResourceType type) {
        if (type != ResourceType.CLIENT_RESOURCES) throw new IllegalArgumentException("Only client resources are supported");
        return CLIENT;
    }
    public void registerReloadListener(ResourceReloader listener) { listeners.add(listener); }
}
