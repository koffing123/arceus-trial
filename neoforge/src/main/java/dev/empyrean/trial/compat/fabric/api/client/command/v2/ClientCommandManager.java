package dev.empyrean.trial.compat.fabric.api.client.command.v2;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;


public final class ClientCommandManager {
    public interface Action { int run(Context context); }

    public static final class Context {
        private final ServerCommandSource source;
        private Context(ServerCommandSource source) { this.source = source; }
        public Context getSource() { return this; }
        public MinecraftClient getClient() { return MinecraftClient.getInstance(); }
        public void sendFeedback(Text text) { source.sendFeedback(() -> text, false); }
    }

    public static final class Literal {
        private final String name;
        private final List<Literal> children = new ArrayList<>();
        private Action action;
        private Literal(String name) { this.name = name; }
        public Literal then(Literal child) { children.add(child); return this; }
        public Literal executes(Action run) { action = run; return this; }
        private LiteralArgumentBuilder<ServerCommandSource> build() {
            var builder = CommandManager.literal(name);
            if (action != null) builder.executes(ctx -> action.run(new Context(ctx.getSource())));
            for (var child : children) builder.then(child.build());
            return builder;
        }
    }

    public record Dispatcher(CommandDispatcher<ServerCommandSource> target) {
        public void register(Literal literal) { target.register(literal.build()); }
    }

    public static Literal literal(String name) { return new Literal(name); }
}
