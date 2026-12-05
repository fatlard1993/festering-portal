package com.festeringportal.gametest;

import com.festeringportal.FesteringPortal;
import com.festeringportal.data.FesteringPortalState;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * An arrival near two festering portals bursts the one that is ready, even when the other is still
 * cooling down from its last burst.
 *
 * <p>Asked twice, with each portal cooling down in turn, because which of the two an arrival looks
 * at first is up to a hash map: one of the two passes puts the cooling portal first, which is the
 * case that was broken.
 */
public final class ArrivalChecksEveryPortal implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		// Builds its own world, so only a full run comes here; the SmokeTest answers a smoke run.
		if (!"full".equals(System.getProperty("pandorical.test.level", "smoke"))) return;

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			TestServerContext server = world.getServer();

			// Everything in one server task, so no tick between the setup and the arrival lets the
			// mod's own check of these portals - which have no frames - forget them.
			String failure = server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				BlockPos arrival = world.getConnection().getServerPlayer().blockPosition();
				BlockPos east = arrival.east(4);
				BlockPos west = arrival.west(4);
				FesteringPortalState state = FesteringPortalState.getServerState(s);
				state.registerPortal(east, 1);
				state.registerPortal(west, 1);
				try {
					String first = burstsTheReadyOne(level, state, arrival, east, west);
					if (first != null) return first;
					return burstsTheReadyOne(level, state, arrival, west, east);
				} finally {
					state.removePortal(east);
					state.removePortal(west);
				}
			});
			if (failure != null) throw new AssertionError(failure);
		}
		// Closing a world still coming out of a pause deadlocks the harness's own tick lock.
		context.waitTicks(10);
	}

	/** Null if an arrival with {@code cooling} just burst and {@code ready} long rested bursts {@code ready}. */
	private static String burstsTheReadyOne(ServerLevel level, FesteringPortalState state, BlockPos arrival,
			BlockPos cooling, BlockPos ready) {
		long now = level.getGameTime();
		FesteringPortalState.FesteringPortalData coolingPortal = state.getPortal(cooling);
		FesteringPortalState.FesteringPortalData readyPortal = state.getPortal(ready);
		coolingPortal.lastBurstTick = now;
		readyPortal.lastBurstTick = now - 1000;

		FesteringPortal.onEntityPortalArrival(level, arrival);

		if (readyPortal.lastBurstTick != now) {
			return "an arrival beside a portal still cooling at " + cooling + " never burst the ready one at " + ready;
		}
		if (coolingPortal.lastBurstTick != now) {
			return "the cooling portal at " + cooling + " had its cooldown moved";
		}
		return null;
	}
}
