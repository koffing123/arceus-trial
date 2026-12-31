package dev.empyrean.trial.compat.fabric.api.itemgroup.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemGroup;
import net.minecraft.registry.RegistryKey;

public final class ItemGroupEvents {
    public interface Entries { void addAfter(ItemConvertible after, ItemConvertible item); }
    public static final Map<RegistryKey<ItemGroup>, Event<Consumer<Entries>>> EVENTS = new HashMap<>();
    public static Event<Consumer<Entries>> modifyEntriesEvent(RegistryKey<ItemGroup> group) {
        return EVENTS.computeIfAbsent(group, key -> new Event<>());
    }
}
