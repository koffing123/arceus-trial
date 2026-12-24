package dev.empyrean.trial;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FloorPattern {
    private FloorPattern() {}

    private static final int RADIUS = 8, BORDER = 15, CENTER_Z = 46;

    private static final double REACH = 7.55 + 9 / 32d;
    private static final int[][] ROSE = new int[RADIUS + 1][RADIUS + 1];
    private static final int KEY, CORNER, MEDAL, LINE, END;

    public static final int FIELD = 0, HALO = 1, AISLE = 2, OUTER = 3, BAND = 4, APRON = 5, PLINTH = 6;
    public static final String[] ZONES = {"field", "halo", "aisle", "outer", "band", "apron", "plinth"};

    public static final int N = 1, E = 2, S = 4, W = 8;

    public static final int PAVE;
    private static final List<int[]> PAVES = new ArrayList<>();
    private static final Map<Integer, Integer> PAVE_ID = new HashMap<>();
    public static final int TILES;
    static {
        int n = 0;
        ROSE[0][0] = ++n;
        for (int z = 0; z <= RADIUS; z++) for (int x = 1; x <= RADIUS; x++)
            if (Math.hypot(Math.max(0, x - .5), Math.max(0, z - .5)) < REACH) ROSE[z][x] = ++n;
        KEY = n + 1;
        CORNER = n + 2;
        MEDAL = n + 3;
        LINE = n + 4;
        END = n + 5;
        PAVE = END + 1;

        for (int zone = 0; zone < ZONES.length; zone++)
            for (int mask = 0; mask < 16; mask++)
                for (int tone = 0; tone < 3; tone++) {
                    if (!possible(zone, mask)) continue;
                    PAVE_ID.put((zone * 16 + mask) * 3 + tone, PAVE + PAVES.size());
                    PAVES.add(new int[]{zone, mask, tone});
                }
        TILES = PAVE + PAVES.size() - 1;
    }

    private static boolean possible(int zone, int mask) {
        return switch (zone) {
            case FIELD, OUTER -> Integer.bitCount(mask) == 2 && (mask & (N | S)) != 0 && (mask & (N | S)) != (N | S)
                && (mask & (E | W)) != (E | W);
            case AISLE -> mask == (N | E | W) || mask == (S | E | W);
            default -> mask == 15;
        };
    }

    public static int at(int dx, int z) {
        int inlay = inlay(dx, z);
        return inlay != 0 ? inlay : pave(dx, z) * 4;
    }

    public static int inlay(int dx, int z) {
        int x = dx, y = z - CENTER_Z, turn = 0;
        int reach = Math.max(Math.abs(x), Math.abs(y));
        if (reach == BORDER || reach == 27 || reach == 29) {
            for (; y != -reach || x == reach; turn++) { int t = x; x = y; y = -t; }
            return (x == -reach ? CORNER : x % 9 == 0 ? MEDAL : KEY) * 4 + turn;
        }
        if (z <= 30) return z < 0 || Math.abs(dx) != 3 ? 0 : (z == 0 || z == 30 ? END : LINE) * 4;
        if (z >= 62 && z <= 85 && Math.abs(dx) == 3) return (z == 62 || z == 85 ? END : LINE) * 4;

        if (reach > RADIUS) return 0;
        for (; (x != 0 || y != 0) && (x < 1 || y < 0); turn++) { int t = x; x = y; y = -t; }
        int tile = ROSE[y][x];
        return tile == 0 ? 0 : tile * 4 + turn;
    }

    public static int zone(int dx, int z) {
        int y = z - CENTER_Z, reach = Math.max(Math.abs(dx), Math.abs(y));
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++)
            if ((i != 0 || j != 0) && ArenaLayout.columnTop(dx + i, z + j) > 0 && ArenaLayout.columnTop(dx, z) == 0) return PLINTH;
        if ((z <= 30 || z >= 62 && z <= 85) && Math.abs(dx) <= 2 && z >= 0) return AISLE;
        if (Math.hypot(dx, y) <= 10.6) return HALO;
        if (reach < BORDER) return FIELD;
        if (reach < 27) return OUTER;
        if (reach == 28) return BAND;
        return APRON;
    }

    public static int pave(int dx, int z) {
        int zone = zone(dx, z), y = z - CENTER_Z, mask = 15, tone;
        switch (zone) {
            case FIELD, OUTER -> {
                int row = Math.floorDiv(y, 2), shift = zone == OUTER && (row & 1) != 0 ? 1 : 0;
                int qx = Math.floorMod(dx + shift, 2), qz = Math.floorMod(y, 2);
                mask = (qz == 0 ? N : S) | (qx == 0 ? W : E);
                tone = tone(Math.floorDiv(dx + shift, 2), row, zone);
            }
            case AISLE -> {
                int qz = Math.floorMod(z + Math.floorMod(dx, 2), 2);
                mask = (qz == 0 ? N : S) | E | W;
                tone = tone(dx, Math.floorDiv(z + Math.floorMod(dx, 2), 2), zone);
            }

            case HALO -> tone = Math.hypot(dx, y) <= 9.3 ? 1 : 0;

            case BAND -> tone = Math.floorMod(dx + y, 2);
            default -> tone = tone(dx, z, zone);
        }
        return PAVE_ID.get((zone * 16 + mask) * 3 + tone);
    }

    private static int tone(int a, int b, int zone) {
        int h = a * 73856093 ^ b * 19349663 ^ zone * 83492791;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        int k = Math.floorMod(h, 10);
        return k < 5 ? 0 : k < 8 ? 1 : 2;
    }

    public static int[] paving(int tile) {
        return tile < PAVE || tile > TILES ? null : PAVES.get(tile - PAVE).clone();
    }
}
