package dev.empyrean.trial;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.StringIdentifiable;

public final class ArenaStone extends Block {
    public enum Patina implements StringIdentifiable {
        CLEAN("clean"), CHARRED("charred"), TIDAL("tidal"), MOSSY("mossy");

        private final String key;
        Patina(String key) { this.key=key; }
        @Override public String asString() { return key; }

        public static Patina forField(int field) {
            return switch(field) {
                case TrialPackets.Field.FIRE -> CHARRED;
                case TrialPackets.Field.WATER -> TIDAL;
                case TrialPackets.Field.GRASS -> MOSSY;
                default -> CLEAN;
            };
        }
    }

    public static final EnumProperty<Patina> PATINA=EnumProperty.of("patina",Patina.class);

    static final IntProperty TILE=IntProperty.of("tile",0,FloorPattern.TILES), TURN=IntProperty.of("turn",0,3);

    ArenaStone(AbstractBlock.Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(PATINA,Patina.CLEAN).with(TILE,0).with(TURN,0));
    }

    static BlockState inlaid(BlockState stone,int dx,int z) {
        int piece=FloorPattern.at(dx,z);
        return stone.with(TILE,piece>>2).with(TURN,piece&3);
    }

    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder) {
        builder.add(PATINA,TILE,TURN);
    }
}
