package dev.empyrean.trial.compat.fabric.api.resource;

import net.minecraft.resource.SynchronousResourceReloader;
import net.minecraft.util.Identifier;

public interface SimpleSynchronousResourceReloadListener extends SynchronousResourceReloader { Identifier getFabricId(); }
