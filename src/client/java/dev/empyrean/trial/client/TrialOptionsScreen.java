package dev.empyrean.trial.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;

final class TrialOptionsScreen extends Screen {
    private static final int PAD = 8, ROW = 24;
    private final Screen parent;
    private boolean music = TrialPreferences.get().music();
    private boolean camera = TrialPreferences.get().battleCamera();
    private boolean plateCamera = TrialPreferences.get().plateCamera();
    private boolean error;

    TrialOptionsScreen(Screen parent) {
        super(Text.translatable("config.empyrean_trial.settings"));
        this.parent = parent;
    }

    private int panelWidth() { return Math.min(width - 16, 296); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return Math.max(4, (height - panelHeight()) / 2); }
    private int panelHeight() { return 24 + 3 * ROW + 10 * infoRows() + 8 + 20 + PAD; }
    private Text info() { return Text.translatable(error ? "config.empyrean_trial.error" : "config.empyrean_trial.story"); }
    private int infoRows() {
        int text = panelWidth() - 2 * PAD - 8;
        return Math.max(textRenderer.wrapLines(Text.translatable("config.empyrean_trial.story"), text).size(),
            textRenderer.wrapLines(Text.translatable("config.empyrean_trial.error"), text).size());
    }

    @Override protected void init() {
        int x = left() + PAD, y = top() + 24, w = panelWidth() - 2 * PAD;
        toggle(x, y, w, Text.translatable("config.empyrean_trial.music"), () -> music, () -> music = !music);
        toggle(x, y + ROW, w, Text.translatable("config.empyrean_trial.camera"), () -> camera, () -> camera = !camera);
        toggle(x, y + 2 * ROW, w, Text.translatable("config.empyrean_trial.plate_camera"), () -> plateCamera, () -> plateCamera = !plateCamera);
        addDrawableChild(new GrayButton(x, top() + panelHeight() - PAD - 20, w, ScreenTexts.DONE, b -> {
            if (new TrialPreferences(music, camera, plateCamera).save()) close();
            else error = true;
        }));
    }

    private void toggle(int x, int y, int w, Text name, BooleanSupplier value, Runnable flip) {
        addDrawableChild(new GrayButton(x, y, w, label(name, value), b -> {
            flip.run();
            b.setMessage(label(name, value));
        }));
    }

    private static Text label(Text name, BooleanSupplier value) {
        return ScreenTexts.composeToggleText(name, value.getAsBoolean());
    }

    @Override public void renderBackground(DrawContext draw, int mx, int my, float delta) {
        super.renderBackground(draw, mx, my, delta);
        int x = left(), y = top(), w = panelWidth();
        HudSprites.begin();
        draw.drawGuiTexture(HudSprites.FRAME, x, y, w, panelHeight());
        draw.drawGuiTexture(HudSprites.TITLE, x + 3, y + 4, Math.min(w - 6, textRenderer.getWidth(title) + 22), 14);
        HudSprites.end();
    }

    @Override public void render(DrawContext draw, int mx, int my, float delta) {
        super.render(draw, mx, my, delta);
        draw.drawTextWithShadow(textRenderer, title, left() + 10, top() + 8, HudSprites.TEXT);
        int y = top() + 24 + 3 * ROW + 2;
        for (var line : textRenderer.wrapLines(info(), panelWidth() - 2 * PAD - 8)) {
            draw.drawCenteredTextWithShadow(textRenderer, line, width / 2, y, error ? 0xffffd0d0 : HudSprites.TEXT);
            y += 10;
        }
    }

    @Override public void close() { client.setScreen(parent); }

    private static final class GrayButton extends ButtonWidget {
        GrayButton(int x, int y, int w, Text message, PressAction press) {
            super(x, y, w, 20, message, press, DEFAULT_NARRATION_SUPPLIER);
        }

        @Override protected void renderWidget(DrawContext draw, int mx, int my, float delta) {
            HudSprites.begin();
            draw.drawGuiTexture(isSelected() ? HudSprites.BUTTON_HOVER : HudSprites.BUTTON, getX(), getY(), getWidth(), getHeight());
            HudSprites.end();
            drawMessage(draw, MinecraftClient.getInstance().textRenderer, HudSprites.TEXT);
        }
    }
}
