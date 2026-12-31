package com.festeringportal.gametest;

import com.festeringportal.corruption.CorruptionManager;
import com.festeringportal.corruption.SpreadingAlgorithm;
import com.festeringportal.data.FesteringPortalState;
import com.festeringportal.data.FesteringPortalState.FesteringPortalData;
import com.festeringportal.quest.PortalSites;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * A portal beside land that is still being made does not stop the server to make it, neither looking at that land nor
 * changing the last block before it, and a cleric's frame waits for its ground. Once the land is there, both go on.
 */
public final class SpreadWaitsForNoLand implements FabricClientGameTest {
	private static final int KEPT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static int places;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!"full".equals(System.getProperty("pandorical.test.level", "smoke"))) return;
		places = 0;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runOnServer(s -> {
				ServerLevel level = s.overworld();
				FesteringPortalState state = FesteringPortalState.getServerState(s);

				BlockPos far = asked(level, 0);
				waitsForNone(level, far, "a portal looking for its edge", at -> SpreadingAlgorithm.initializeFrontier(level, at, 16));

				BlockPos portal = asked(level, 0);
				state.registerPortal(portal, 1);
				try {
					waitsForNone(level, portal, "a portal's turn to spread", at -> {
						for (int tick = 0; tick < 200; tick++) CorruptionManager.tick(level);
					});
					if (!state.hasPortal(portal)) throw new AssertionError("a portal nobody could see was forgotten");
				} finally {
					state.removePortal(portal);
				}

				BlockPos site = asked(level, 0);
				PortalSites.expect(s, level.dimension(), site.getX(), site.getZ());
				waitsForNone(level, site, "a cleric's frame", at -> PortalSites.tick(level));
				if (PortalSites.pending(s).isEmpty()) throw new AssertionError("a cleric's frame was forgotten before its ground was there");
				for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunk(site.offset(x * 16, 0, z * 16));
				PortalSites.tick(level);
				if (!PortalSites.pending(s).isEmpty()) throw new AssertionError("a cleric's frame was not built once its ground was there");

				// The last block of made land, and unmade land beside it.
				BlockPos beside = asked(level, 1);
				BlockPos last = beside.west();
				FesteringPortalData edge = lastBlock(level, last);
				waitsForNone(level, beside, "turning the last block before it", at -> SpreadingAlgorithm.burstSpread(level, edge, state, 20));
				if (!level.getBlockState(last).is(Blocks.DIRT)) throw new AssertionError("the last block turned before the land beside it was there");
				for (int z = -1; z <= 1; z++) level.getChunk(beside.offset(0, 0, z * 16));
				SpreadingAlgorithm.burstSpread(level, edge, state, 20);
				if (level.getBlockState(last).is(Blocks.DIRT)) throw new AssertionError("the last block did not turn once the land beside it was there");
			});
			context.waitTicks(10);
		}
		if (places != 4) throw new AssertionError("only " + places + " of 4 were tried");
		System.out.println("[festering portal test] PASSED SpreadWaitsForNoLand");
	}

	/** One block of dirt with corruption west of it and nothing else that could turn. */
	private static FesteringPortalData lastBlock(ServerLevel level, BlockPos last) {
		BlockPos source = last.west();
		for (BlockPos pos : BlockPos.betweenClosed(source.offset(-1, -2, -1), last.offset(0, 4, 1))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), KEPT);
		level.setBlock(source, Blocks.NETHERRACK.defaultBlockState(), KEPT);
		level.setBlock(last, Blocks.DIRT.defaultBlockState(), KEPT);
		FesteringPortalData portal = new FesteringPortalData(source, 1);
		portal.corruptionFrontier.clear();
		portal.corruptionFrontier.add(source);
		return portal;
	}

	/** The first block, seen from the west, of land asked for and not made; with {@code made} chunks before it that are. */
	private static BlockPos asked(ServerLevel level, int made) {
		BlockPos at = new BlockPos(100_000 + 1600 * ++places, 120, 8);
		if (made > 0) for (int z = -1; z <= 1; z++) level.getChunk(at.offset(-16, 0, z * 16));
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(at), 2);
		level.getChunkSource().tick(() -> false, false);
		if (!level.isLoaded(at)) throw new AssertionError("the land at " + at + " was not asked for, so this shows nothing");
		if (made(level, at)) throw new AssertionError("the land at " + at + " is made already, so this shows nothing");
		return at;
	}

	private static void waitsForNone(ServerLevel level, BlockPos at, String who, Consumer<BlockPos> does) {
		does.accept(at);
		if (made(level, at)) throw new AssertionError(who + " stopped the server to make the land");
	}

	private static boolean made(ServerLevel level, BlockPos at) {
		return level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null;
	}
}
