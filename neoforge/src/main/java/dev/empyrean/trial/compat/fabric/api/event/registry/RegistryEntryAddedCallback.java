package dev.empyrean.trial.compat.fabric.api.event.registry;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public interface RegistryEntryAddedCallback<T> {
    Map<Registry<?>, Event<?>> EVENTS = new IdentityHashMap<>();
    void onEntryAdded(int rawId, Identifier id, T entry);

    @SuppressWarnings("unchecked")
    static <T> Event<RegistryEntryAddedCallback<T>> event(Registry<T> registry) {
        return (Event<RegistryEntryAddedCallback<T>>) EVENTS.computeIfAbsent(registry, key -> new Event<>());
    }


    static void rescan() { for (var registry : EVENTS.keySet()) rescan(registry); }

    private static <T> void rescan(Registry<T> registry) {
        var event = event(registry);
        for (var entry : java.util.List.copyOf(registry.getEntrySet()))
            event.each(listener -> listener.onEntryAdded(registry.getRawId(entry.getValue()), entry.getKey().getValue(), entry.getValue()));
    }
}
