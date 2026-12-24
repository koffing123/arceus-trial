package dev.empyrean.trial.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public record TrialPreferences(boolean music, boolean battleCamera, boolean plateCamera) {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final TrialPreferences DEFAULT = new TrialPreferences(false, false, false);

    private static class Client {
        static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("empyrean_trial_client.json");
        static TrialPreferences current = read(FILE);
    }

    public static TrialPreferences get() { return Client.current; }

    static TrialPreferences read(Path file) {
        if (Files.isRegularFile(file)) {
            try {
                var prefs = JSON.fromJson(Files.readString(file), TrialPreferences.class);
                if (prefs != null) return prefs;
            } catch (IOException | RuntimeException ex) {
                LoggerFactory.getLogger("EmpyreanTrial").warn("Cannot read {}", file, ex);
            }
        }
        return DEFAULT;
    }

    void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        var tmp = Files.createTempFile(file.getParent(), "empyrean", ".tmp");
        try {
            Files.writeString(tmp, JSON.toJson(this));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public boolean save() {
        try {
            write(Client.FILE);
            Client.current = this;
            return true;
        } catch (IOException ex) {
            LoggerFactory.getLogger("EmpyreanTrial").warn("Cannot save client preferences", ex);
            return false;
        }
    }
}
