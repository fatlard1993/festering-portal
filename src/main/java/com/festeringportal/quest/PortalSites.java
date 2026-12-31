package com.festeringportal.quest;

import com.festeringportal.util.Land;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Half-finished frames waiting for their chunk to exist.
 *
 * <p>The cleric's frame stands a long way from the village, which is the whole
 * point of it, and a long way away means the chunk is not loaded when the quest
 * is accepted. Placing blocks there anyway would drag the chunk in on the server
 * thread and hang it, which this suite has already done once tonight.
 *
 * <p>So the site is written down and built later, on an ordinary tick, once the
 * world has that chunk for its own reasons. The player walks toward it and finds
 * it standing, which is also the fiction: somebody else built this a while ago.
 *
 * <p>Written down in the world's own saved data, not in memory: the player was
 * handed the stones to finish it, and a restart before they walked out there
 * used to leave them looking for a frame that would never be built.
 */
public final class PortalSites {
	private PortalSites() {}

	public record Site(ResourceKey<Level> dimension, int x, int z) {
		static final Codec<Site> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Site::dimension),
			Codec.INT.fieldOf("x").forGetter(Site::x),
			Codec.INT.fieldOf("z").forGetter(Site::z)
		).apply(instance, Site::new));
	}

	/** The sites still waiting, kept with the overworld's saved data. */
	public static final class State extends SavedData {
		static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Site.CODEC.listOf().optionalFieldOf("pending", List.of()).forGetter(state -> List.copyOf(state.pending))
		).apply(instance, State::new));

		static final SavedDataType<State> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("festeringportal", "pending_frames"),
			State::new,
			CODEC,
			null
		);

		private final List<Site> pending;

		State() {
			this(List.of());
		}

		private State(List<Site> pending) {
			this.pending = new ArrayList<>(pending);
		}
	}

	private static State state(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(State.TYPE);
	}

	/** Frame footprint: a 4x5 portal with the corners left out, ten blocks in all. */
	private static final int[][] FRAME = {
		{1, 0}, {2, 0},
		{0, 1}, {0, 2}, {0, 3},
		{3, 1}, {3, 2}, {3, 3},
		{1, 4}, {2, 4}
	};

	/** The half the cleric managed: one upright, the sill, and a start on the lintel. */
	private static final int PLACED_BY_CLERIC = 6;

	private static final int SEEN_FROM = 24;

	public static void expect(MinecraftServer server, ResourceKey<Level> dimension, int x, int z) {
		State state = state(server);
		state.pending.add(new Site(dimension, x, z));
		state.setDirty();
	}

	/** The sites still waiting to be built, for the tests. */
	public static List<Site> pending(MinecraftServer server) {
		return List.copyOf(state(server).pending);
	}

	/** Called from the mod's own tick, on the server thread. Builds any site whose chunk has turned up. */
	public static void tick(ServerLevel world) {
		State state = state(world.getServer());
		if (state.pending.isEmpty()) return;

		boolean built = state.pending.removeIf(site -> {
			if (!site.dimension().equals(world.dimension())) return false;
			// The whole footprint, three blocks east of the corner, and what stands beside it, which placing a block reads.
			if (!Land.here(world, site.x() - 1, site.z() - 1, site.x() + 4, site.z() + 1)) return false;

			build(world, site.x(), site.z());
			return true;
		});
		if (built) state.setDirty();
	}

	private static void build(ServerLevel world, int x, int z) {
		int groundY = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		BlockPos base = new BlockPos(x, groundY, z);

		for (int i = 0; i < PLACED_BY_CLERIC; i++) {
			BlockPos at = base.offset(FRAME[i][0], FRAME[i][1], 0);
			world.setBlockAndUpdate(at, Blocks.OBSIDIAN.defaultBlockState());
		}
	}

	/** Whether a portal burns in the frame at this site, seen by somebody standing near it. */
	public static boolean litBeside(ServerLevel world, int x, int z, BlockPos from) {
		if (from.distSqr(new BlockPos(x, from.getY(), z)) > SEEN_FROM * SEEN_FROM) return false;
		return BlockPos.betweenClosedStream(x, from.getY() - SEEN_FROM, z, x + 3, from.getY() + SEEN_FROM, z)
			.anyMatch(at -> Land.here(world, at) && world.getBlockState(at).is(Blocks.NETHER_PORTAL));
	}
}
