package dev.empyrean.trial.client.fx;

import com.cobblemon.mod.common.client.entity.PokemonClientDelegate;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.empyrean.trial.EmpyreanConfig;
import dev.empyrean.trial.TrialMod;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CameraShake {
    private static final Logger LOG = LoggerFactory.getLogger("EmpyreanTrial");
    private static final Identifier FILE = TrialMod.id("fx/shakes.json");
    private static final double NEAR = 32, FAR = 96;

    private static final double DEGREES = 1.6;

    public record Kick(double t, double strength, double attack, double hold, double decay, double freq) {
        double at(double time) {
            double s = time - t;
            if (s < 0) return 0;
            double in = attack > 0 ? Math.min(1, s / attack) : 1;
            double out = s <= attack + hold ? 1 : Math.exp(-decay * (s - attack - hold));
            return out < .01 ? 0 : strength * in * out;
        }
    }

    private static final Map<String, Kick[]> TABLES = new HashMap<>();
    private static final Kick[] NONE = new Kick[0];

    private static final Set<PokemonEntity> loaded = Collections.newSetFromMap(new IdentityHashMap<>());

    private static double ambient, ambientFreq = 8, phase, lastTime = -1;
    private static float yaw, pitch;

    private CameraShake() {}

    public static void init() {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public Identifier getFabricId() { return TrialMod.id("camera_shake"); }
            @Override public void reload(ResourceManager manager) { load(manager); }
        });
        ClientEntityEvents.ENTITY_LOAD.register((entity,world) -> {
            if (entity instanceof PokemonEntity mon) {
                if (!loaded.isEmpty() && loaded.iterator().next().getWorld() != world) loaded.clear();
                loaded.add(mon);
            }
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity,world) -> {
            if (entity instanceof PokemonEntity) loaded.remove(entity);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client) -> client.execute(() -> {
            loaded.clear();
            lastTime = -1;
            ambient = phase = yaw = pitch = 0;
        }));
        ClientTickEvents.END_CLIENT_TICK.register(CameraShake::tick);
    }

    static void load(ResourceManager manager) {
        TABLES.clear();
        var resource = manager.getResource(FILE);
        if (resource.isEmpty()) return;
        try (var reader = new InputStreamReader(resource.get().getInputStream(), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            for (var entry : root.entrySet()) {
                if (entry.getKey().startsWith("_")) continue;
                var kicks = entry.getValue().getAsJsonObject().getAsJsonArray("kicks");
                var out = new Kick[kicks.size()];
                for (int i = 0; i < out.length; i++) {
                    var k = kicks.get(i).getAsJsonObject();
                    out[i] = new Kick(num(k, "t", 0), num(k, "strength", .5), num(k, "attack", .03), num(k, "hold", 0),
                        num(k, "decay", 6), num(k, "freq", 9));
                }
                TABLES.put(entry.getKey(), out);
            }
        } catch (Exception e) {
            LOG.warn("Could not read {}", FILE, e);
        }
    }

    private static double num(JsonObject o, String key, double fallback) {
        JsonElement e = o.get(key);
        return e == null ? fallback : e.getAsDouble();
    }

    public static double scale() {
        return Math.max(0, EmpyreanConfig.get().cameraShake);
    }

    public static double sample(String table, double t) {
        double s = 0;
        for (var kick : TABLES.getOrDefault(table, NONE)) s = Math.max(s, kick.at(t));
        return s * scale();
    }

    public static double frequency(String table, double t) {
        double best = 0, freq = 9;
        for (var kick : TABLES.getOrDefault(table, NONE)) {
            double s = kick.at(t);
            if (s > best) { best = s; freq = kick.freq(); }
        }
        return freq;
    }

    public static boolean has(String table) { return TABLES.containsKey(table); }

    private static void tick(MinecraftClient client) {
        ambient = 0;
        var player = client.player;
        if (client.world == null || player == null || player.isSpectator() || TABLES.isEmpty() || scale() <= 0) return;
        if (loaded.isEmpty()) return;
        for (var mon : loaded) {
            if (mon.getWorld() != client.world || mon.isRemoved()) continue;
            double distanceSquared = mon.squaredDistanceTo(player);
            if (distanceSquared > FAR * FAR) continue;
            if (!(mon.getDelegate() instanceof PokemonClientDelegate state)) continue;
            var primary = state.getPrimaryAnimation();
            if (primary == null || !(primary.getAnimation() instanceof BedrockActiveAnimation active)) continue;
            var table = TABLES.get(active.getAnimation().getName());
            if (table == null) continue;
            double t = state.getAnimationSeconds() - active.getStartedSeconds();
            double d = Math.sqrt(distanceSquared);
            double falloff = d <= NEAR ? 1 : d >= FAR ? 0 : 1 - (d - NEAR) / (FAR - NEAR);
            for (var kick : table) {
                double s = kick.at(t) * falloff;
                if (s > ambient) { ambient = s; ambientFreq = kick.freq(); }
            }
        }
        ambient *= scale();
    }

    public static void frame(double timeSeconds) {
        double dt = lastTime < 0 ? 0 : Math.clamp(timeSeconds - lastTime, 0, .1);
        lastTime = timeSeconds;
        phase += dt * ambientFreq * 2 * Math.PI;
        if (ambient <= 0) { yaw = pitch = 0; return; }

        yaw = (float)(ambient * DEGREES * (Math.sin(phase * 1.0) + .45 * Math.sin(phase * 2.37 + 1.3)));
        pitch = (float)(ambient * DEGREES * .7 * (Math.sin(phase * 1.31 + .7) + .4 * Math.sin(phase * 2.91)));
    }

    public static float yawOffset() { return yaw; }
    public static float pitchOffset() { return pitch; }

    public static double jitter(int axis, double t, double freq) {
        double k = t * freq * 2 * Math.PI;
        return switch (axis) {
            case 0 -> Math.sin(k * .73) + .5 * Math.sin(k * 1.61 + .4);
            case 1 -> Math.sin(k * .96 + 1.1) + .4 * Math.sin(k * 2.05);
            default -> Math.sin(k * .59 + 2.3) + .5 * Math.sin(k * 1.28 + .9);
        };
    }
}
