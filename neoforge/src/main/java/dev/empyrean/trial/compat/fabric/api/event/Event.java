package dev.empyrean.trial.compat.fabric.api.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;


public final class Event<T> {
    private final List<T> listeners = new CopyOnWriteArrayList<>();
    public void register(T listener) { listeners.add(listener); }
    public List<T> all() { return listeners; }
    public void each(Consumer<T> call) { for (T listener : listeners) call.accept(listener); }
}
