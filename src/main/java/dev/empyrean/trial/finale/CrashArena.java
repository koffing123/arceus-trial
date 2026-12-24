package dev.empyrean.trial.finale;
import dev.empyrean.trial.Island;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.ArenaStone;
import dev.empyrean.trial.EmpyreanWaystone;
import dev.empyrean.trial.OriginRubble;
import dev.empyrean.trial.TrialMod;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

public final class CrashArena {
    static final int FLOOR = 100;
    static final int CENTER_Z = 40;
    static final int RADIUS = 15;

    static final String OWNER = "empyrean_wounded_owner";
    static final String ASPECT = "empyrean-wounded";
    static final String TARGET = "arceus_trial_crater";
    static final float WOUNDED_SCALE = .45f;

    public static final double RING_X = -9.2, RING_Z = 0, RING_CLEAR = 5.3;

    private static final int COMPASS_Z = 46;

    private static final int[][] COLUMNS = {{11, 5, 18}, {5, 11, 13}, {-5, 11, 21}, {-8, -9, 16}, {11, -5, 10}};

    private CrashArena() {}

    static double[] landing(int center) { return new double[]{center + .5, FLOOR + 1, CENTER_Z - 10.5}; }

    static double[] crater(int center) { return new double[]{center + .5, FLOOR, CENTER_Z + .5}; }

    static BlockPos waystone(int center) { return new BlockPos(center + 3, FLOOR + 1, CENTER_Z - 12); }

    static void build(ServerWorld world, int center) {
        var marble = TrialMod.MARBLE.getDefaultState();
        var charred = marble.with(ArenaStone.PATINA, ArenaStone.Patina.CHARRED);
        var ruined = block("ruined_marble", Blocks.CRACKED_STONE_BRICKS);
        var pillar = block("ruined_pillar", Blocks.CALCITE).getBlock();
        var barrier = Blocks.BARRIER.getDefaultState();
        clear(world, center);
        for (int x = -RADIUS - 1; x <= RADIUS + 1; x++) {
            for (int z = -RADIUS - 1; z <= RADIUS + 1; z++) {
                double r = Math.hypot(x, z);
                if (r > RADIUS + 1.5) continue;
                if (r > RADIUS + .5) {

                    set(world, center, x, FLOOR, z, barrier);
                    set(world, center, x, FLOOR + 1, z, barrier);
                    set(world, center, x, FLOOR + 2, z, barrier);
                    continue;
                }
                int noise = hash(x, z);
                Island.column(world,center+x,FLOOR,CENTER_Z+z,Island.depth(x,z,RADIUS,RADIUS),false);
                set(world, center, x, FLOOR - 1, z, paved(marble, x, z));
                if (r < 4.5) {

                    set(world, center, x, FLOOR - 1, z, paved(noise % 3 == 0 ? charred : ruined, x, z));
                } else if (r < 6.5) {
                    set(world, center, x, FLOOR, z, paved(noise % 2 == 0 ? charred : ruined, x, z));
                } else if (r > RADIUS - 2.5 && noise % 5 == 0 && Math.abs(x) > 2 && !underRing(x, z)) {
                    set(world, center, x, FLOOR - 1, z, barrier);
                } else {
                    set(world, center, x, FLOOR, z, paved(noise % 10 < 3 ? ruined : marble, x, z));
                }
            }
        }

        for (var column : COLUMNS) {
            int cx = column[0], cz = column[1], height = column[2];
            for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) {
                set(world, center, cx + u, FLOOR, cz + v, paved(ruined, cx + u, cz + v));
                for (int y = 1; y <= height; y++)
                    set(world, center, cx + u, FLOOR + y, cz + v, OriginRubble.stump(pillar, cx, cz, u, v, y, height));
            }
        }

        for (int i = 0; i < 14; i++) {
            double angle = i * 2.399963;
            double r = 7 + hash(i, 3) % 6;
            int x = (int)Math.round(Math.cos(angle) * r), z = (int)Math.round(Math.sin(angle) * r);
            if (Math.abs(x) <= 1 && z < -6) continue;
            if (underRing(x, z) || underColumn(x, z)) continue;
            var rubble = paved(ruined, 9 + i % 5, -10 + i % 4);
            set(world, center, x, FLOOR + 1, z, rubble);
            if (i % 4 == 0) set(world, center, x, FLOOR + 2, z, rubble);
        }
    }

    private static BlockState paved(BlockState stone, int x, int z) {
        return OriginRubble.rehearsalStone(stone, x, z + COMPASS_Z);
    }

    private static boolean underColumn(int x, int z) {
        for (var column : COLUMNS)
            if (Math.abs(x - column[0]) <= 1 && Math.abs(z - column[1]) <= 1) return true;
        return false;
    }

    static boolean underRing(int x, int z) { return Math.hypot(x - RING_X, z - RING_Z) < RING_CLEAR + .7; }

    static void placeWaystone(ServerWorld world, int center) {
        world.setBlockState(waystone(center), EmpyreanWaystone.placed(), 3);
    }

    static boolean isWaystone(int center, BlockPos pos) { return waystone(center).equals(pos); }

    static void clear(ServerWorld world, int center) {
        for (int x = -RADIUS - 2; x <= RADIUS + 2; x++)
            for (int z = -RADIUS - 2; z <= RADIUS + 2; z++)
                for (int y = FLOOR - Math.max(1,Island.depth(x,z,RADIUS,RADIUS)); y <= FLOOR + 21; y++)
                    set(world, center, x, y, z, Blocks.AIR.getDefaultState());
    }

    static PokemonEntity spawnEmpyrean(ServerWorld world, int center, UUID owner) {
        removeEmpyrean(world, center, owner);
        var entity = PokemonProperties.Companion.parse("arceus level=100 uncatchable=true").createEntity(world);
        var pokemon = entity.getPokemon();
        pokemon.getSpecies().getForms().stream().filter(f -> f.getName().equals("Solar Finale"))
            .findFirst().ifPresent(pokemon::setForm);
        pokemon.setForcedAspects(Set.of("mega", ASPECT));
        pokemon.updateAspects();
        pokemon.setNickname(Text.translatable("cobblemon.species.arceus-solar-finale.name"));

        pokemon.setScaleModifier(WOUNDED_SCALE);
        pokemon.getPersistentData().putUuid(OWNER, owner);
        var at = crater(center);
        entity.refreshPositionAndAngles(at[0], at[1], at[2], 180, 0);
        entity.setBodyYaw(180);
        entity.setHeadYaw(180);
        entity.setAiDisabled(true);
        entity.setInvulnerable(true);
        entity.setCountsTowardsSpawnCap(false);
        return world.spawnEntity(entity) ? entity : null;
    }

    static void removeEmpyrean(ServerWorld world, int center, UUID owner) {
        var box = new Box(center - RADIUS, FLOOR - 4, CENTER_Z - RADIUS, center + RADIUS, FLOOR + 10, CENTER_Z + RADIUS);
        if(owner==null)removeTargets(world,center);
        for (var entity : world.getEntitiesByClass(PokemonEntity.class, box, CrashArena::isWoundedEmpyrean)) {
            var tag = entity.getPokemon().getPersistentData();
            if (owner == null || owner.equals(tag.getUuid(OWNER))) entity.discard();
        }
    }

    static void placeTarget(ServerWorld world,int center){
        removeTargets(world,center);
        var target=new net.minecraft.entity.decoration.InteractionEntity(net.minecraft.entity.EntityType.INTERACTION,world);
        target.setInteractionWidth(6.5f);
        target.setInteractionHeight(4.5f);
        target.setPosition(center+.5,FLOOR,CENTER_Z+.5);
        target.addCommandTag(TARGET);
        world.spawnEntity(target);
    }

    static boolean oneTarget(ServerWorld world,int center){
        var box=new Box(center-5,FLOOR-2,CENTER_Z-5,center+5,FLOOR+6,CENTER_Z+5);
        return world.getEntitiesByClass(net.minecraft.entity.decoration.InteractionEntity.class,box,
            e->e.getCommandTags().contains(TARGET)).size()==1;
    }

    static void removeTargets(ServerWorld world,int center){
        var box=new Box(center-5,FLOOR-2,CENTER_Z-5,center+5,FLOOR+6,CENTER_Z+5);
        for(var target:world.getEntitiesByClass(net.minecraft.entity.decoration.InteractionEntity.class,box,
                e->e.getCommandTags().contains(TARGET)))target.discard();
    }

    static boolean isWoundedEmpyrean(PokemonEntity entity) {
        return isWoundedEmpyrean(entity.getPokemon());
    }

    static boolean isWoundedEmpyrean(com.cobblemon.mod.common.pokemon.Pokemon pokemon) {
        return pokemon.getPersistentData().containsUuid(OWNER);
    }

    private static BlockState block(String name, net.minecraft.block.Block fallback) {
        var id = Identifier.of(TrialMod.NAMESPACE, name);
        return (Registries.BLOCK.containsId(id) ? Registries.BLOCK.get(id) : fallback).getDefaultState();
    }

    private static void set(ServerWorld world, int center, int x, int y, int z, BlockState state) {
        var pos = new BlockPos(center + x, y, CENTER_Z + z);
        if (!world.getBlockState(pos).equals(state)) world.setBlockState(pos, state, 3);
    }

    private static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15;
        return Math.floorMod(h, 1000);
    }
}
