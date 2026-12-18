package com.festeringportal.gametest;

import com.festeringportal.corruption.SpreadingAlgorithm;
import com.festeringportal.data.FesteringPortalState;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The picture for the readme and the mod page: a crying obsidian portal out on open plains, and the
 * land round it gone to the nether while the grass beyond is still green.
 *
 * <p>The rot is the mod's own spread, run ahead: the same bursts an arrival through the portal
 * sets off, many at once, rather than the hours a real one takes.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261005L;

	@Override
	public void runTest(ClientGameTestContext context) {
		// Only a picture comes of this, so without -Ppictures its world is not built at all.
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, SEED)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			Pictures.stage(context, server, Pictures.MORNING);

			BlockPos spawn = server.computeOnServer(s -> connection.getServerPlayer().blockPosition());
			BlockPos plains = server.computeOnServer(s -> Pictures.flattest(s.overworld(), spawn, "minecraft:plains", 800, 64));
			check(plains != null, "no plains near spawn on seed " + SEED);
			server.runCommand("tp @a %d 200 %d".formatted(plains.getX(), plains.getZ()));
			Pictures.settle(context, connection);
			BlockPos at = server.computeOnServer(s -> Pictures.dryGround(s.overworld(), plains.getX(), plains.getZ(), 24));
			check(at != null, "no dry ground in the plains at " + plains);
			server.runOnServer(s -> Pictures.clearAround(s.overworld(), at, 10, 12));

			// A frame four wide and five tall, every stone of it crying, standing on the grass.
			int x = at.getX(), y = at.getY(), z = at.getZ();
			server.runCommand("fill %d %d %d %d %d %d minecraft:crying_obsidian".formatted(x - 1, y, z, x + 2, y + 4, z));
			server.runCommand("fill %d %d %d %d %d %d minecraft:air".formatted(x, y + 1, z, x + 1, y + 3, z));
			// Trees near it, for the rot to take: a forest's worth of crimson and warped stems.
			int[][] trees = {{-9, -6}, {8, -8}, {-12, 7}, {11, 5}, {2, -14}, {-4, 13}, {20, -3}, {-19, -2}};
			for (int[] t : trees) {
				BlockPos tree = server.computeOnServer(s -> Pictures.ground(s.overworld(), x + t[0], z + t[1]));
				server.runCommand("place feature minecraft:oak %d %d %d".formatted(tree.getX(), tree.getY(), tree.getZ()));
			}
			server.runCommand("setblock %d %d %d minecraft:fire".formatted(x, y + 1, z));
			context.waitTicks(5);

			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				FesteringPortalState state = FesteringPortalState.getServerState(s);
				check(!state.getPortals().isEmpty(), "the portal did not light as a festering one");
				for (FesteringPortalState.FesteringPortalData portal : state.getPortals()) {
					for (int burst = 0; burst < 60; burst++) {
						SpreadingAlgorithm.burstSpread(level, portal, state, 400);
						SpreadingAlgorithm.spreadFromPortal(level, portal, state, level.getGameTime() + burst);
					}
				}
			});
			context.waitTicks(20);

			Vec3 portal = new Vec3(x + 1, y + 2, z + 0.5);
			Vec3 from = server.computeOnServer(s -> Pictures.vantage(s.overworld(), portal, 34, 14, 200));
			check(from != null, "nowhere in reach to see the portal from");
			Pictures.look(server, from, portal.add(0, -3, 0));
			Pictures.shoot(context, connection, "festering");
		}
	}

	private static void check(boolean ok, String complaint) {
		if (!ok) throw new AssertionError(complaint);
	}
}
