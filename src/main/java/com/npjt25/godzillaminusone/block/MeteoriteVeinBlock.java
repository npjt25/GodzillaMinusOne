package com.npjt25.godzillaminusone.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A crack in Ghidorah's meteor: dark rock (GLOW 0) until he wakes inside it, then glowing gold, brighter and brighter
 * (GLOW 1 to 3: its light, and its texture's gold, emissive). Set by entity.GhidorahMeteor; nothing else changes it.
 */
public class MeteoriteVeinBlock extends Block {
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 3);

    public MeteoriteVeinBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(GLOW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GLOW);
    }
}
