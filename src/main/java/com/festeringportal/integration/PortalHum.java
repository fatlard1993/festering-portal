package com.festeringportal.integration;

import com.festeringportal.FesteringPortal;
import com.festeringportal.data.FesteringPortalState;
import com.festeringportal.util.Land;
import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * A festering portal's frame hums sick: the portal's own hum, lowered and wavering, over a faint
 * low ooze. The sound is composed ({@code assets/festeringportal/composed/festering_hum.json}),
 * so only a client with Pandorical has it; it is sent to those players alone, since a vanilla
 * client would only log a sound it has no file for.
 *
 * <p>The far side's sound is Pandorical's own ambience; this is the frame itself.
 *
 * <p>Names Pandorical types directly, so it must only be loaded behind the isModLoaded guard in
 * the entry point. Holds no state: when a portal hums is worked out from the game time and where
 * the portal is, so nothing carries from one world to the next.
 */
public final class PortalHum {
	private PortalHum() {}

	/** Blocks a player can be from the portal's centre and still hear it. */
	private static final float HEARD_WITHIN = 24.0F;
	private static final Holder<SoundEvent> HUM = Holder.direct(SoundEvent.createFixedRangeEvent(
		Identifier.fromNamespaceAndPath(FesteringPortal.MOD_ID, "festering_hum"), HEARD_WITHIN));
	/** Ticks between looks; a portal's turn comes every {@code SLOTS} looks, eight seconds, about as long as one hum lasts. */
	private static final int CHECK_EVERY = 20;
	private static final int SLOTS = 8;
	private static final float VOLUME = 0.55F;

	private static boolean warned;

	public static void register() {
		try {
			// The client has to be handed the composition, or there is nothing for it to play.
			PandoricalApi.content().registerModAssets(FesteringPortal.MOD_ID);
		} catch (LinkageError olderPandorical) {
			FesteringPortal.LOGGER.warn("This Pandorical cannot carry the festering portal's hum: {}", olderPandorical.toString());
			return;
		}
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() != Level.OVERWORLD) return;
			long time = level.getGameTime();
			if (time % CHECK_EVERY != 0) return;
			if (level.players().isEmpty()) return;
			long slot = time / CHECK_EVERY;
			for (FesteringPortalState.FesteringPortalData portal : FesteringPortalState.getServerState(level.getServer()).getPortals()) {
				// Each portal keeps its own place in the cycle, so two side by side do not hum in step.
				if (Math.floorMod(slot + portal.center.hashCode(), SLOTS) != 0) continue;
				// One hum in four is skipped, so the cycle is not heard ticking over.
				if (level.getRandom().nextInt(4) == 0) continue;
				hum(level, portal.center);
			}
		});
	}

	private static void hum(ServerLevel level, BlockPos center) {
		if (!Land.here(level, center)) return;
		double x = center.getX() + 0.5, y = center.getY() + 0.5, z = center.getZ() + 0.5;
		ClientboundSoundPacket packet = null;
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(x, y, z) > HEARD_WITHIN * HEARD_WITHIN) continue;
			if (!hasPandorical(player)) continue;
			if (packet == null) {
				float pitch = 0.95F + level.getRandom().nextFloat() * 0.1F;
				packet = new ClientboundSoundPacket(HUM, SoundSource.BLOCKS, x, y, z, VOLUME, pitch, level.getRandom().nextLong());
			}
			player.connection.send(packet);
		}
	}

	private static boolean hasPandorical(ServerPlayer player) {
		try {
			return PandoricalApi.isAvailable(player);
		} catch (LinkageError olderPandorical) {
			if (!warned) {
				warned = true;
				FesteringPortal.LOGGER.warn("Could not ask Pandorical who can hear the festering portal's hum: {}", olderPandorical.toString());
			}
			return false;
		}
	}
}
