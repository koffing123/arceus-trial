package dev.empyrean.trial.compat.fabric.api.client.rendering.v1;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.render.DimensionEffects;
import net.minecraft.util.Identifier;

public final class DimensionRenderingRegistry {
    public static final Map<Identifier, DimensionEffects> EFFECTS = new LinkedHashMap<>();
    public static void registerDimensionEffects(Identifier id, DimensionEffects effects) { EFFECTS.put(id, effects); }
}
