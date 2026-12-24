package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.FlightPath;

import net.minecraft.client.gui.DrawContext;

final class FinaleWindStreaks {
    private static final double START = FlightPath.CATCH + .16;
    private static final double FADE_START = FlightPath.CLOUDS - 1.05;
    private static final double END = FlightPath.CLOUDS - .23;
    private static final int STREAKS = 22;
    private static final int WHITE = 0xf1f7ff;

    static void draw(DrawContext draw, int width, int height, double time) {
        if (time <= START || time >= END) return;
        double pullUp = Math.exp(-Math.pow((time - 3.15) / .78, 2));
        double visibility = FlightPath.ease((time - START) / .9)
            * (1 - FlightPath.ease((time - FADE_START) / (END - FADE_START)));
        double traveled = height * ((time - START) * .95 + .32 * FlightPath.ease((time - 2.15) / 1.95));

        for (int i = 0; i < STREAKS; i++) {
            double variant = noise(i * 11 + 1);
            int length = Math.max(8, (int)(height * (.082 + .17 * variant)));
            double spacing = height + 2.0 * length;
            double flow = traveled * (.80 + .55 * variant) + spacing * noise(i * 11 + 3);
            int cycle = (int)(flow / spacing);
            int tip = (int)(flow - cycle * spacing) - length;
            if (tip <= 0 || tip - length >= height) continue;

            double edge = noise(i * 11 + cycle * 313 + 5);
            double inset = .022 + edge * .223;
            int x = (int)(width * ((i & 1) == 0 ? inset : 1 - inset));
            int intensity = (int)((.64 + .36 * variant) * (42 + 48 * pullUp) * visibility * (1 - .38 * edge));
            int pixels = width >= 700 && variant > .78 ? 2 : 1;
            int neck = tip - Math.max(2, length / 6);
            if (intensity < 3) continue;

            draw.fillGradient(x, tip - length, x + pixels, neck, WHITE, (intensity << 24) | WHITE);
            draw.fillGradient(x, neck, x + pixels, tip, (intensity << 24) | WHITE, WHITE);
        }
    }

    static void plunge(DrawContext draw, int width, int height, double time, double power) {
        if (power <= .01) return;
        for (int i = 0; i < 64; i++) {
            double variant = noise(i * 7 + 101);
            int length = Math.max(10, (int)(height * (.12 + .26 * variant)));
            double spacing = height + 2.0 * length;
            double flow = height * time * (2.6 + 2.2 * variant) + spacing * noise(i * 7 + 103);
            int cycle = (int)(flow / spacing);
            int head = height + length - (int)(flow - cycle * spacing);
            if (head > height || head + length < 0) continue;
            double side = noise(i * 7 + cycle * 211 + 105);
            double inset = .01 + .34 * side * side;
            int x = (int)(width * ((i & 1) == 0 ? inset : 1 - inset));
            int intensity = (int)(power * (70 + 80 * variant) * (1 - .5 * side));
            if (intensity < 4) continue;
            int pixels = variant > .7 ? 2 : 1;
            int neck = head + Math.max(2, length / 5);
            draw.fillGradient(x, head, x + pixels, neck, (Math.min(255, intensity + 40) << 24) | WHITE, (intensity << 24) | WHITE);
            draw.fillGradient(x, neck, x + pixels, head + length, (intensity << 24) | WHITE, WHITE);
        }

        double cx = width / 2d, cy = height / 2d;
        int px = Math.max(1, width / 480);
        for (int i = 0; i < 22; i++) {
            int cycle = (int)(time * 9 + noise(i * 5 + 301) * 9);
            double a = 2 * Math.PI * (i + .6 * noise(i * 5 + cycle * 17 + 303)) / 22;
            double life = (time * 9 + noise(i * 5 + 301) * 9) % 1;
            double reach = .22 + .2 * noise(i * 5 + cycle * 17 + 305);
            double ex = Math.cos(a), ey = Math.sin(a);
            double edge = Math.min(Math.abs(cx / (ex == 0 ? 1e-6 : ex)), Math.abs(cy / (ey == 0 ? 1e-6 : ey)));
            int steps = 36;
            double alpha = power * Math.sin(life * Math.PI) * 120;
            for (int k = 0; k < steps; k++) {
                double u = k / (double)steps;
                double r = edge * (1 - reach * u);
                int x = (int)(cx + ex * r), y = (int)(cy + ey * r);
                int a8 = (int)(alpha * (1 - u));
                if (a8 < 4) continue;
                draw.fill(x, y, x + px + 1, y + px + 1, (a8 << 24) | WHITE);
            }
        }
    }

    private static double noise(int key) {
        int value = key * 0x9e3779b9;
        value ^= value >>> 16;
        value *= 0x85ebca6b;
        value ^= value >>> 13;
        return (value >>> 8) / 16777216d;
    }
}
