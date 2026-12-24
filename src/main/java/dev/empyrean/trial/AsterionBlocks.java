package dev.empyrean.trial;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public final class AsterionBlocks implements ModInitializer {
    @Override
    public void onInitialize() {
        var stone = Blocks.CUT_SANDSTONE;
        var brick = Blocks.BRICKS;
        register("limestone", new Block(settings(stone)));
        register("ashlar", new Block(settings(stone)));
        register("column", new Block(settings(stone)));
        register("flagstone", new Block(settings(stone)));
        register("frieze", new Block(settings(stone)));
        register("roof_tile", new Block(settings(brick)));
        register("ceramic", new Block(settings(Blocks.TERRACOTTA)));
        register("roof_stairs", new MasonryStairs(brick));
        register("limestone_stairs", new MasonryStairs(stone));
        register("limestone_slab", new SlabBlock(settings(stone)));
    }

    private static AbstractBlock.Settings settings(Block template) {
        return AbstractBlock.Settings.copyShallow(template);
    }

    private static void register(String name, Block block) {
        var id = Identifier.of("empyrean_trial", "asterion_" + name);
        Registry.register(Registries.BLOCK, id, block);
        var item = Registry.register(Registries.ITEM, id,
            new BlockItem(block, new Item.Settings()));
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,
            Identifier.of("minecraft", "building_blocks")))
            .register(entries -> entries.addAfter(Blocks.CUT_SANDSTONE, item));
    }

    private static final class MasonryStairs extends StairsBlock {
        private MasonryStairs(Block template) {
            super(template.getDefaultState(), settings(template));
        }
    }
}


