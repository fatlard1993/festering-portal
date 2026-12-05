package com.festeringportal.gametest;

import com.festeringportal.quest.PortalSites;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.world.level.Level;

/**
 * A cleric's frame still waiting for its chunk is still waiting after the world is closed and
 * opened again, rather than forgotten with the server that wrote it down.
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
