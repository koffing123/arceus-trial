package dev.empyrean.trial;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EmpyreanConfig {
    private static final Logger LOG = LoggerFactory.getLogger("EmpyreanTrial");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static EmpyreanConfig instance;
    static final int VERSION = 2;

    public int fluteUses = 5;

    public double talkRange = 10;

    public double battleStartRange = 35;

    public int saveIntervalTicks = 40;

    public boolean cinematicSoundsForChallengerOnly = true;

    public int configVersion = VERSION;

    public int qteCount = 4;

    public int qteWindowTicks = 36;
    public int qteMinWindowTicks = 28;

    public double qteSlowMotion = 0.22;

    public double escapePacing = 1.0;

    public double cameraShake = 1.0;

    public int qteGraceTicks = 4;

    public int qteMissesAllowed = 3;

    public boolean verboseLogging = false;

    public static EmpyreanConfig get() {
        if (instance == null) instance = load(FabricLoader.getInstance().getConfigDir().resolve("empyrean_trial.json"));
        return instance;
    }

    static EmpyreanConfig load(Path file) {
        var config = new EmpyreanConfig();
        try {
            if (Files.isRegularFile(file)) {
                var tree = com.google.gson.JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                var read = GSON.fromJson(tree, EmpyreanConfig.class);
                if (read != null) {
                    config = read;
                    int version = tree.isJsonObject() && tree.getAsJsonObject().has("configVersion")
                        ? tree.getAsJsonObject().get("configVersion").getAsInt() : 1;
                    config.migrate(version);
                }
            }
            config.clamp();
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(config), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException error) {
            LOG.warn("Could not read {}; using defaults", file, error);
            config = new EmpyreanConfig();
        }
        return config;
    }

    private void migrate(int version) {
        if (version >= VERSION) return;
        if (version < 2) {
            if (qteCount == 7) qteCount = 4;
            if (qteWindowTicks == 26 && qteMinWindowTicks == 14) {
                qteWindowTicks = 36;
                qteMinWindowTicks = 28;
            } else {
                qteWindowTicks = Math.round(qteWindowTicks * 4 / 3f);
                qteMinWindowTicks = Math.round(qteMinWindowTicks * 4 / 3f);
            }
            LOG.info("Migrated empyrean_trial.json to version {}: qteCount {}, qteWindowTicks {}, qteMinWindowTicks {}",
                VERSION, qteCount, qteWindowTicks, qteMinWindowTicks);
        }
        configVersion = VERSION;
    }

    private void clamp() {
        fluteUses = Math.max(1, fluteUses);
        talkRange = Math.max(1, talkRange);
        battleStartRange = Math.max(talkRange, battleStartRange);
        saveIntervalTicks = Math.max(1, saveIntervalTicks);
        qteCount = Math.clamp(qteCount, 1, 20);
        qteMinWindowTicks = Math.clamp(qteMinWindowTicks, 6, 100);
        qteWindowTicks = Math.clamp(qteWindowTicks, qteMinWindowTicks, 100);
        qteGraceTicks = Math.clamp(qteGraceTicks, 0, 20);
        qteMissesAllowed = Math.clamp(qteMissesAllowed, 1, 20);
        qteSlowMotion = Math.clamp(qteSlowMotion, .1, 1);
        escapePacing = Math.clamp(escapePacing, .5, 2);
        cameraShake = Math.clamp(cameraShake, 0, 2);
        configVersion = VERSION;
    }
}
