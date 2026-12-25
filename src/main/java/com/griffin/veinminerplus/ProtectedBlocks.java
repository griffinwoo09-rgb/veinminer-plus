package com.griffin.veinminerplus;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Protects storage and utility blocks from ever being veinmined (zero world storage needed). */
public final class ProtectedBlocks {
    private ProtectedBlocks() {}

    public static boolean isProtected(Level level, BlockPos pos) {
        if (level == null || pos == null) return false;
        if (level.getBlockEntity(pos) != null) {
            return true;
        }
        return isProtectedState(level.getBlockState(pos));
    }

    public static boolean isProtectedState(BlockState state) {
        if (state == null) return false;
        return state.is(BlockTags.BEDS)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.ANVIL)
                || state.is(Blocks.CRAFTING_TABLE)
                || state.is(Blocks.SMITHING_TABLE)
                || state.is(Blocks.CARTOGRAPHY_TABLE)
                || state.is(Blocks.FLETCHING_TABLE)
                || state.is(Blocks.LOOM)
                || state.is(Blocks.GRINDSTONE)
                || state.is(Blocks.STONECUTTER)
                || state.is(Blocks.NETHER_PORTAL)
                || state.is(Blocks.END_PORTAL)
                || state.is(Blocks.END_PORTAL_FRAME)
                || state.is(Blocks.RESPAWN_ANCHOR)
                || state.is(Blocks.LODESTONE);
    }
}
