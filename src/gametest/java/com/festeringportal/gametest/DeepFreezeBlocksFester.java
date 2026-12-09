package com.festeringportal.gametest;

import com.festeringportal.corruption.BlockTransformations;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The ice, snow and calcite blocks 26.4 added fester the way their older kin do: packed ice bricks,
 * chiseled packed ice, brittle ice and snow bricks to magma like ice and snow blocks, and the calcite
 * set to the blackstone set as stone, polished stone and deepslate bricks go, keeping the shape a
 * slab, stair or pillar was laid in. Asked of the same table the spread swaps blocks by.
 */
public final class DeepFreezeBlocksFester implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(client -> {
			RandomSource random = RandomSource.create(1);
			for (Block ice : new Block[] {Blocks.PACKED_ICE_BRICKS, Blocks.CHISELED_PACKED_ICE, Blocks.BRITTLE_ICE, Blocks.SNOW_BRICKS}) {
				expect(ice.defaultBlockState(), Blocks.MAGMA_BLOCK, random);
			}
			Block[][] pairs = {
				{Blocks.CALCITE_SLAB, Blocks.BLACKSTONE_SLAB},
				{Blocks.CALCITE_STAIRS, Blocks.BLACKSTONE_STAIRS},
				{Blocks.CALCITE_WALL, Blocks.BLACKSTONE_WALL},
				{Blocks.POLISHED_CALCITE, Blocks.POLISHED_BLACKSTONE},
				{Blocks.POLISHED_CALCITE_SLAB, Blocks.POLISHED_BLACKSTONE_SLAB},
				{Blocks.POLISHED_CALCITE_STAIRS, Blocks.POLISHED_BLACKSTONE_STAIRS},
				{Blocks.POLISHED_CALCITE_WALL, Blocks.POLISHED_BLACKSTONE_WALL},
				{Blocks.POLISHED_CALCITE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS},
				{Blocks.POLISHED_CALCITE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB},
				{Blocks.POLISHED_CALCITE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS},
				{Blocks.POLISHED_CALCITE_BRICK_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_WALL},
			};
			for (Block[] pair : pairs) expect(pair[0].defaultBlockState(), pair[1], random);

			BlockState topSlab = expect(Blocks.CALCITE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP),
				Blocks.BLACKSTONE_SLAB, random);
			check(topSlab.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.TOP, "a top calcite slab festered into " + topSlab);
			BlockState pillar = expect(Blocks.CALCITE_PILLAR.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X),
				Blocks.POLISHED_BASALT, random);
			check(pillar.getValue(BlockStateProperties.AXIS) == Direction.Axis.X, "a sideways calcite pillar festered into " + pillar);
		});
	}

	private static BlockState expect(BlockState from, Block to, RandomSource random) {
		BlockState out = BlockTransformations.getTransformation(from, random);
		check(out != null, from.getBlock() + " does not fester at all");
		check(out.is(to), from.getBlock() + " festered into " + out.getBlock() + ", not " + to);
		return out;
	}

	private static void check(boolean holds, String otherwise) {
		if (!holds) throw new AssertionError(otherwise);
	}
}
