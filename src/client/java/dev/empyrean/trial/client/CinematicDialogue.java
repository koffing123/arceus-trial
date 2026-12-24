package dev.empyrean.trial.client;

import dev.empyrean.trial.finale.FlightPath;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.Locale;

public final class CinematicDialogue {
    private CinematicDialogue() {}

    public static final String EMPYREAN = "EMPYREAN", ARCEUS = "ARCEUS", GIRATINA = "GIRATINA";
    static final double TEXT_IN = .3, TEXT_OUT = .35;
    private static final int BAR_COLOUR = 0x030308, TEXT_COLOUR = 0xffffff, ACTION = 0xc6c6c6, ACTION_HOVER = 0xffffff;

    public static int bar(int height) { return Math.max(7, height / 14); }

    public static int speakerColour(String speaker) {
        return switch (speaker == null ? "" : speaker.toUpperCase(Locale.ROOT)) {
            case GIRATINA -> 0xc9a2ff;
            case ARCEUS -> 0xf0d184;
            default -> 0xffd27a;
        };
    }

    public static String[] split(String raw, String fallback) {
        int dot = raw.indexOf(" • ");
        if (dot > 0 && dot < 16) return new String[]{raw.substring(0, dot).trim().toUpperCase(Locale.ROOT), raw.substring(dot + 3)};
        return new String[]{fallback, raw};
    }

    static String display(String speaker) {
        if (speaker == null || speaker.isBlank()) return "";
        String s = speaker.trim();
        if (s.equals(ARCEUS) || s.equals(EMPYREAN) || s.equals(GIRATINA))
            return Text.translatable("speaker.empyrean_trial." + s.toLowerCase(Locale.ROOT)).getString();
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1).toLowerCase(Locale.ROOT);
    }

    private record Timed(String speaker, String text, double start, double length) {}
    private static Timed current;

    static double now() { return Util.getMeasuringTimeMs() / 1000d; }

    public static double hold(String text) { return Math.clamp((26 + text.length()) / 20d, 2.8, 6.3); }

    public static void say(String speaker, String text) {
        if (text == null || text.isBlank()) return;
        text = localized(text);
        current = new Timed(speaker == null || speaker.isBlank() ? ARCEUS : speaker.toUpperCase(Locale.ROOT), text, now(), hold(text) + TEXT_OUT);
    }

    public static boolean speaking() { return current != null && now() - current.start < current.length + .3; }

    public static void clear() { current = null; }

    private static final int OVER_HOTBAR = 42;

    private static Timed placedLine;
    private static int placedRows;

    static int battleTop(int height, int rows) {
        return Math.min((int)Math.round(height * .26) + Math.max(0, rows - 1) * 44, (int)(height * .5));
    }

    public static void drawTimed(DrawContext draw, int lift, int battleRows) {
        var line = current;
        if (line == null) return;
        double t = now() - line.start;
        if (t > line.length + .3) { current = null; return; }
        if (placedLine != line) { placedLine = line; placedRows = Math.max(0, battleRows); }
        int width = draw.getScaledWindowWidth(), height = draw.getScaledWindowHeight();
        double alpha = Math.min(FlightPath.ease(t / TEXT_IN), 1 - FlightPath.ease((t - line.length + TEXT_OUT) / TEXT_OUT));
        if (placedRows > 0) {

            int rows = layout(width, height, 0, line.speaker, line.text).lines.size();
            int bottom = height - 26 - (rows - 1) * 10 - battleTop(height, placedRows);
            line(draw, width, height, bottom, line.speaker, line.text, alpha);
            return;
        }
        int bottom = OVER_HOTBAR + lift;

        var layout = layout(width, height, bottom, line.speaker, line.text);
        int chatTop = chatTop(height), chatRight = chatRight();
        if (chatTop < height && layout.left < chatRight && layout.foot > chatTop - 4)
            bottom += layout.foot - (chatTop - 4);
        line(draw, width, height, bottom, line.speaker, line.text, alpha);
    }

    static int belowBattleLine(DrawContext draw, int fallback) {
        var line=current;
        if(line==null || !speaking())return fallback;
        int rows=placedLine==line?placedRows:TrialClient.battleRows();
        if(rows<=0)return fallback;
        int height=draw.getScaledWindowHeight();
        var strip=layout(draw.getScaledWindowWidth(),height,0,line.speaker,line.text);
        return Math.max(fallback,battleTop(height,rows)+strip.foot-strip.top+HudTips.GAP);
    }

    private static int chatTop(int height) {
        var client = MinecraftClient.getInstance();
        if (client.options.hudHidden || client.inGameHud == null) return height;
        var chat = client.inGameHud.getChatHud();
        if (client.options.getChatVisibility().getValue() == net.minecraft.network.message.ChatVisibility.HIDDEN) return height;
        var visible = ((dev.empyrean.trial.client.mixin.ChatHudAccessor)chat).empyrean$visibleMessages();
        int now = client.inGameHud.getTicks(), max = chat.getVisibleLineCount(), lines = 0;
        boolean focused = chat.isChatFocused();
        for (int i = 0; i < Math.min(max, visible.size()); i++) {
            if (!focused && now - visible.get(i).addedTime() >= 200) break;
            lines++;
        }
        if (lines == 0) return height;
        double scale = chat.getChatScale();
        int lineHeight = (int)(9 * (client.options.getChatLineSpacing().getValue() + 1));
        return (int)Math.floor(height - 40 - lines * lineHeight * scale) - 2;
    }

    private static int chatRight() {
        var client = MinecraftClient.getInstance();
        if (client.inGameHud == null) return 0;
        var chat = client.inGameHud.getChatHud();
        return (int)Math.ceil(chat.getWidth() * chat.getChatScale()) + 12;
    }

    public static void bars(DrawContext draw, int width, int height, int bar) {
        if (bar <= 0) return;
        draw.fill(0, 0, width, bar, 0xff000000 | BAR_COLOUR);
        draw.fill(0, height - bar, width, height, 0xff000000 | BAR_COLOUR);
    }

    private record Layout(java.util.List<net.minecraft.text.OrderedText> lines, int left, int right, int top, int foot, int firstRow) {}

    private static String localized(String value) {
        return value.contains(".empyrean_trial.") ? Text.translatable(value).getString() : value;
    }

    private static Layout layout(int width, int height, int bottom, String speaker, String text) {
        var font = MinecraftClient.getInstance().textRenderer;
        String name = display(speaker);
        text = localized(text);
        var composed = Text.empty();
        if (!name.isEmpty()) composed.append(Text.literal(name + ": ").styled(s -> s.withColor(speakerColour(speaker))));
        composed.append(Text.literal("“" + text + "”").styled(s -> s.withColor(TEXT_COLOUR)));
        var lines = font.wrapLines(composed, Math.max(80, width - 40));
        int widest = 0;
        for (var l : lines) widest = Math.max(widest, font.getWidth(l));
        int last = height - bottom - 22;
        int first = last - (lines.size() - 1) * 10;
        int cx = width / 2;
        return new Layout(lines, cx - widest / 2 - 6, cx + widest / 2 + 6, first - 4, last + 12, first);
    }

    public static void line(DrawContext draw, int width, int height, int bottom, String speaker, String text, double alpha) {
        if (alpha <= .02 || text == null || text.isEmpty()) return;
        var font = MinecraftClient.getInstance().textRenderer;
        var layout = layout(width, height, bottom, speaker, text);
        int a = Math.max(8, (int)(alpha * 255)) << 24;
        HudSprites.begin();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, (float)alpha);
        draw.drawGuiTexture(HudSprites.STRIP, layout.left, layout.top, layout.right - layout.left, layout.foot - layout.top);
        HudSprites.end();
        int y = layout.firstRow;
        for (var l : layout.lines) {
            draw.drawCenteredTextWithShadow(font, l, width / 2, y, a | 0xffffff);
            y += 10;
        }
    }

    public static void action(DrawContext draw, int width, int height, int bottom, String speaker, String text,
                              String action, boolean hovered, double alpha) {
        if (action == null || alpha <= .02) return;
        var font = MinecraftClient.getInstance().textRenderer;
        var layout = layout(width, height, bottom, speaker, text);
        var label = Text.literal(action + " ▸");
        var matrices = draw.getMatrices();
        matrices.push();
        float k = .8f;
        int w = (int)Math.ceil(font.getWidth(label) * k);
        matrices.translate(Math.min(width - 4 - w, layout.right - w), layout.foot + 3, 0);
        matrices.scale(k, k, 1);
        draw.drawTextWithShadow(font, label, 0, 0, Math.max(8, (int)(alpha * 255)) << 24 | (hovered ? ACTION_HOVER : ACTION));
        matrices.pop();
    }

    private static double pageSince = -1;
    private static int pageSerial = Integer.MIN_VALUE;

    private static final int PAGE_BOTTOM = 14;

    public static void drawPage(DrawContext draw, int serial, String speaker, String text, String action, boolean hovered) {
        int width = draw.getScaledWindowWidth(), height = draw.getScaledWindowHeight();
        double now = now();
        if (serial != pageSerial) { pageSerial = serial; pageSince = now; }
        double alpha = FlightPath.ease((now - pageSince) / TEXT_IN);
        line(draw, width, height, PAGE_BOTTOM, speaker, text, alpha);
        action(draw, width, height, PAGE_BOTTOM, speaker, text, action, hovered, alpha);
    }

    public static void pageClosed() {}
}
