package modkjerne;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** En blokk og stedet den sto eller skal stå. */
public record Blokk(BlockPos pos, BlockState state) {}
