package dev.empyrean.trial.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.empyrean.trial.TrialMod;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class HudSprites {
    public static final Identifier NOTE=TrialMod.id("hud/note"), TAB=TrialMod.id("hud/tab"),
        GROOVE=TrialMod.id("hud/groove"), FILL=TrialMod.id("hud/fill"),
        PIP_ON=TrialMod.id("hud/pip_on"), PIP_OFF=TrialMod.id("hud/pip_off"),
        KEY=TrialMod.id("hud/key"), KEY_FILL=TrialMod.id("hud/key_fill"),
        STRIP=TrialMod.id("hud/strip"),
        FRAME=TrialMod.id("tip/frame"), TITLE=TrialMod.id("tip/title"), INSET=TrialMod.id("tip/inset"),
        BUTTON=TrialMod.id("tip/button"), BUTTON_HOVER=TrialMod.id("tip/button_hover");
    public static final int TEXT=0xffffffff, MUTED=0xffc6c6c6;

    private HudSprites() {}

    public static void begin() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public static void end() {
        untint();
        RenderSystem.disableBlend();
    }

    public static void tint(int rgb) {
        RenderSystem.setShaderColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1f);
    }

    public static void untint() {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    public static void note(DrawContext draw, int x, int y, int w, int h, int accent) {
        draw.drawGuiTexture(NOTE, x, y, w, h);
        tint(accent);
        draw.drawGuiTexture(TAB, x + 5, y - 2, 4, 12);
        untint();
    }

    public static void bar(DrawContext draw, int x, int y, int w, float amount, int colour) {
        draw.drawGuiTexture(GROOVE, x, y, w, 7);
        int fill = Math.round((w - 2) * Math.max(0, Math.min(1, amount)));
        if (fill > 0) {
            tint(colour);
            draw.drawGuiTexture(FILL, x + 1, y + 1, fill, 5);
            untint();
        }
    }

    public static int key(DrawContext draw, TextRenderer font, int x, int y, Text label, float progress) {
        return key(draw, font, x, y, label, progress, 1f);
    }

    public static int keyWidth(TextRenderer font, Text label) {
        return Math.max(13, font.getWidth(label) + 8);
    }

    public static int key(DrawContext draw, TextRenderer font, int x, int y, Text label, float progress, float alpha) {
        int w = keyWidth(font, label);
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        draw.drawGuiTexture(KEY, x, y, w, 13);
        int fill = Math.round((w - 2) * Math.max(0, Math.min(1, progress)));
        if (fill > 0) draw.drawGuiTexture(KEY_FILL, x + 1, y + 1, fill, 9);
        untint();
        int a = Math.max(8, Math.round(alpha * 255));
        draw.drawText(font, label, x + (w - font.getWidth(label)) / 2, y + 2, a << 24 | 0x2f2f2f, false);
        return w;
    }
}
