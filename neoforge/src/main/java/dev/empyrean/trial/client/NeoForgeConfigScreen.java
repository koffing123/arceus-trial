package dev.empyrean.trial.client;

import net.minecraft.client.gui.screen.Screen;


public final class NeoForgeConfigScreen {
    public static Screen open(Screen parent) { return new TrialOptionsScreen(parent); }
}
