package com.festeringportal.gametest;

import com.festeringportal.quest.PortalSites;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * A cleric's frame still waiting for its chunk is still waiting after the world is closed and
 * opened again, rather than forgotten with the server that wrote it down. One finished and lit is
 * seen to be lit by whoever stands beside it.
 */
public final class PendingFramesTest implements FabricClientGameTest {
	/** Far enough out that nothing in the test loads it and builds the frame. */
	private static final int FAR = 20000;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!"full".equals(System.getProperty("pandorical.test.level", "smoke"))) return;

		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runOnServer(server -> PortalSites.expect(server, Level.OVERWORLD, FAR, -FAR));
			List<PortalSites.Site> before = world.getServer().computeOnServer(PortalSites::pending);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos beside = player.blockPosition();
				BlockPos site = beside.offset(6, 0, 0);
				PortalSites.expect(server, Level.OVERWORLD, site.getX(), site.getZ());
				PortalSites.tick(level);
				BlockPos sill = BlockPos.betweenClosedStream(site.offset(1, -8, 0), site.offset(1, 8, 0))
					.filter(at -> level.getBlockState(at).is(Blocks.OBSIDIAN)).findFirst().orElseThrow().immutable();
				check(!PortalSites.litBeside(level, site.getX(), site.getZ(), beside), "a frame nobody finished counted as lit");
				for (int[] at : new int[][]{{2, 2}, {2, 3}, {0, 4}, {1, 4}}) {
					level.setBlockAndUpdate(sill.offset(at[0], at[1], 0), Blocks.OBSIDIAN.defaultBlockState());
				}
				level.setBlockAndUpdate(sill.above(), Blocks.FIRE.defaultBlockState());
				check(level.getBlockState(sill.above()).is(Blocks.NETHER_PORTAL), "the finished frame did not light");
				check(PortalSites.litBeside(level, site.getX(), site.getZ(), beside), "the frame was lit, and not seen");
				check(!PortalSites.litBeside(level, site.getX(), site.getZ(), beside.offset(60, 0, 0)), "the frame was seen from the village");
			});
			check(before.contains(new PortalSites.Site(Level.OVERWORLD, FAR, -FAR)), "the site was not written down: " + before);
			save = world.getWorldSave();
		}
		context.waitTicks(10);

		try (TestSingleplayerContext again = save.open()) {
			again.getConnection().waitForChunksRender();
			List<PortalSites.Site> after = again.getServer().computeOnServer(PortalSites::pending);
			check(after.contains(new PortalSites.Site(Level.OVERWORLD, FAR, -FAR)),
				"after a restart the pending frame was lost: " + after);
		}
		context.waitTicks(10);
	}

	private static void check(boolean ok, String failure) {
		if (!ok) throw new AssertionError(failure);
	}
}
