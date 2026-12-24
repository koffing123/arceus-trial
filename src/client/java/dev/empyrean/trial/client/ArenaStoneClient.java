package dev.empyrean.trial.client;

import dev.empyrean.trial.ArenaStone;
import dev.empyrean.trial.ArenaLayout;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.block.Block;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

final class ArenaStoneClient {

    private static final int HALF_WIDTH = ArenaLayout.HALF_WIDTH;
    private static final int NEAR_Z = ArenaLayout.LANDING - ArenaLayout.MID;
    private static final int FAR_Z = ArenaLayout.BACK - ArenaLayout.MID;
    private static final int CENTER_Z = 0;
    private static final int PILLAR_HEIGHT = ArenaLayout.PILLAR_HEIGHT;
    private static final double TICKS_PER_BLOCK = ArenaLayout.WAVE_TICKS;
    private static final List<List<Offset>> WAVE = buildWave();

    record Footprint(int centerX, int floorY, int anchorZ) {
        static Footprint from(TrialPackets.Field packet) {
            return new Footprint((int)Math.floor(packet.x()), (int)Math.floor(packet.y()) - 1,
                (int)Math.floor(packet.z()));
        }

        int minX() { return centerX - HALF_WIDTH; }
        int maxX() { return centerX + HALF_WIDTH; }
        int minZ() { return anchorZ + NEAR_Z; }
        int maxZ() { return anchorZ + FAR_Z; }
        int topY() { return floorY + PILLAR_HEIGHT; }
    }

    record Offset(int x, int y, int z) {
        int delay() {
            double radius = Math.hypot(x, z - CENTER_Z);

            int variation = radius < 3 ? 0 : Math.floorMod(x * 17 + z * 31, 3);
            int climb = y == 0 ? 0 : 2 + y;
            return (int)(radius * TICKS_PER_BLOCK) + variation + climb;
        }
    }

    private static ClientWorld activeWorld;
    private static Footprint activeFootprint;
    private static ArenaStone.Patina activePatina = ArenaStone.Patina.CLEAN;
    private static int nextBand;

    private static final int RECHECK_TICKS = 23;
    private static int recheck;

    private ArenaStoneClient() {}

    private static List<List<Offset>> buildWave() {
        var bands = new ArrayList<List<Offset>>();
        for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
            for (int z = NEAR_Z; z <= FAR_Z; z++) {

                int top = ArenaLayout.columnTop(x, z + ArenaLayout.MID);
                for (int y = 0; y <= top; y++) {
                    var offset = new Offset(x, y, z);
                    int delay = offset.delay();
                    while (bands.size() <= delay) bands.add(new ArrayList<>());
                    bands.get(delay).add(offset);
                }
            }
        }
        return bands;
    }

    static void tick(ClientWorld world, TrialClient.PlateField field) {
        if (world != activeWorld) {
            activeWorld = world;
            activeFootprint = null;
            activePatina = ArenaStone.Patina.CLEAN;
        }
        if (world == null) return;

        var patina = field == null ? ArenaStone.Patina.CLEAN : ArenaStone.Patina.forField(field.packet().kind());
        var footprint = patina == ArenaStone.Patina.CLEAN ? null : Footprint.from(field.packet());
        if (footprint == null && activeFootprint == null) return;
        var spot = new BlockPos.Mutable();
        boolean moved = !Objects.equals(activeFootprint, footprint);
        if (moved && activeFootprint != null) {
            repaint(world, spot, activeFootprint, ArenaStone.Patina.CLEAN, WAVE.size());
        }

        long now = world.getTime();
        if (moved || activePatina != patina) {
            nextBand = 0;
            recheck = 0;
        }
        activeFootprint = footprint;
        activePatina = patina;
        if (footprint == null) return;

        int reached = (int)Math.min(WAVE.size(), Math.max(0, now - field.start()) + 1);
        while (nextBand < reached) {
            repaintBand(world, spot, footprint, patina, WAVE.get(nextBand++));
        }

        for (int band = recheck; band < nextBand; band += RECHECK_TICKS) {
            repaintBand(world, spot, footprint, patina, WAVE.get(band));
        }
        recheck = (recheck + 1) % RECHECK_TICKS;
    }

    private static void repaint(ClientWorld world, BlockPos.Mutable spot, Footprint area,
            ArenaStone.Patina patina, int bands) {
        for (int band = 0; band < bands; band++) {
            repaintBand(world, spot, area, patina, WAVE.get(band));
        }
    }

    private static void repaintBand(ClientWorld world, BlockPos.Mutable spot, Footprint area,
            ArenaStone.Patina patina, List<Offset> band) {
        for (var offset : band) {
            int x = area.centerX + offset.x;
            int z = area.anchorZ + offset.z;
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
            spot.set(x, area.floorY + offset.y, z);
            var state = world.getBlockState(spot);
            boolean marble = offset.y == 0 && state.isOf(TrialMod.MARBLE);
            boolean pillar = state.isOf(TrialMod.PILLAR);
            if ((marble || pillar) && state.get(ArenaStone.PATINA) != patina) {
                world.setBlockState(spot.toImmutable(), state.with(ArenaStone.PATINA, patina),
                    Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        }
    }
}
