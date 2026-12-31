package dev.empyrean.trial.compat.fabric.api.client.model.loading.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.resource.ResourceManager;

public interface PreparableModelLoadingPlugin<T> {
    interface DataLoader<T> { CompletableFuture<T> load(ResourceManager manager, Executor executor); }
    record Context(Event<ModelModifier.AfterBake> modifyModelAfterBake) {}
    record Entry<T>(DataLoader<T> loader, PreparableModelLoadingPlugin<T> plugin) {
        void load(ResourceManager manager, Context context) { plugin.initialize(loader.load(manager, Runnable::run).join(), context); }
    }
    List<Entry<?>> PLUGINS = new ArrayList<>();
    void initialize(T data, Context context);

    static <T> void register(DataLoader<T> loader, PreparableModelLoadingPlugin<T> plugin) { PLUGINS.add(new Entry<>(loader, plugin)); }


    final class Current {
        private static volatile Event<ModelModifier.AfterBake> modifiers;
        public static void begin() {
            var event = new Event<ModelModifier.AfterBake>();
            var context = new Context(event);
            for (var entry : PLUGINS) entry.load(MinecraftClient.getInstance().getResourceManager(), context);
            modifiers = event;
        }
        public static BakedModel apply(BakedModel model, ModelModifier.AfterBake.Context context) {
            var event = modifiers;
            if (event != null) for (var modifier : event.all()) model = modifier.modifyModelAfterBake(model, context);
            return model;
        }
    }
}
