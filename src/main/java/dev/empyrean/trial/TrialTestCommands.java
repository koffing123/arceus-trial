package dev.empyrean.trial;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

public final class TrialTestCommands implements ModInitializer {
    @Override public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> register(dispatcher));
    }

    static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        var root=dispatcher.register(CommandManager.literal("arceus_trial")
            .requires(source -> source.hasPermissionLevel(2))
            .then(CommandManager.literal("test").requires(source -> source.hasPermissionLevel(2))

                .then(CommandManager.literal("intro")
                    .executes(context -> Trials.testIntro(context.getSource().getPlayerOrThrow())))

                .then(CommandManager.literal("gospel_transform")
                    .executes(context -> Trials.testTransform(context.getSource().getPlayerOrThrow(), TransformScript.GOSPEL)))
                .then(CommandManager.literal("origin_transform")
                    .executes(context -> Trials.testTransform(context.getSource().getPlayerOrThrow(), TransformScript.ORIGIN)))

                .then(CommandManager.literal("legendarium")
                    .then(CommandManager.argument("move", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(context -> TrialSpectacle.rehearse(context.getSource().getPlayerOrThrow(),
                            com.mojang.brigadier.arguments.StringArgumentType.getString(context, "move")))))
                .then(CommandManager.literal("portal")
                    .executes(context -> {
                        var player=context.getSource().getPlayerOrThrow();
                        var look=player.getRotationVector().multiply(1,0,1).normalize();
                        var at=player.getPos().add(look.multiply(6)).add(0,1.4,0);
                        new com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket(
                            TrialMod.id("invocation_gate"),at).sendToPlayer(player);
                        return 1;
                    }))

                .then(CommandManager.literal("leap")
                    .executes(context -> dev.empyrean.trial.finale.Finale.testLeap(context.getSource().getPlayerOrThrow())))
                .then(CommandManager.literal("capture")
                    .executes(context -> dev.empyrean.trial.finale.Finale.testCapture(context.getSource().getPlayerOrThrow())))
                .then(CommandManager.literal("sunfire")
                    .executes(context -> dev.empyrean.trial.finale.Finale.testSunfire(context.getSource().getPlayerOrThrow(),false)))
                .then(CommandManager.literal("intercept")
                    .executes(context -> dev.empyrean.trial.finale.Finale.testSunfire(context.getSource().getPlayerOrThrow(),true)))
                .then(CommandManager.literal("gospel")
                    .executes(context -> Trials.startTestBattle(context.getSource().getPlayerOrThrow(), false)))
                .then(CommandManager.literal("origin")
                    .executes(context -> Trials.startTestBattle(context.getSource().getPlayerOrThrow(), true)))
                .then(CommandManager.literal("escape")
                    .executes(context -> dev.empyrean.trial.finale.Finale.testEscape(context.getSource().getPlayerOrThrow(), false))

                    .then(CommandManager.literal("story")
                        .executes(context -> dev.empyrean.trial.finale.Finale.testEscape(context.getSource().getPlayerOrThrow(), true))))));
        dispatcher.register(CommandManager.literal("empyrean").requires(s->s.hasPermissionLevel(2)).redirect(root));
    }
}
