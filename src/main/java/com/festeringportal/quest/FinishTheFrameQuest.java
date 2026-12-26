package com.festeringportal.quest;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import justfatlard.village_quests.quest.VillagerQuest;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * A cleric who built half a portal, thought better of it, and would like
 * somebody else to find out what happens.
 *
 * <p>Crying obsidian in a lit frame corrupts sixty-four blocks of overworld per
 * stone. Nobody discovers that by accident and nobody should discover it beside
 * their own house, so the frame stands a long way out, in a direction and at a
 * distance rather than at a coordinate. Finding it is part of the errand.
 *
 * <p>The materials come from the cleric because the amount matters: four stones
 * to finish it and exactly one of them crying, which is the smallest festering
 * portal there is. They are not being generous, they are being careful, and they
 * are still not going themselves.
 */
public class FinishTheFrameQuest extends VillagerQuest {
	/** Far enough that sixty-four blocks of corruption never reaches the village. */
	private static final int DISTANCE = 150;

	private int siteX;
	private int siteZ;
	private String heading = "away from here";
	private boolean sited = false;
	private boolean lit = false;

	public FinishTheFrameQuest(String requesterName, UUID villagerUuid) {
		super(VillagerQuest.QuestType.MYSTERY, requesterName, villagerUuid, 12);
	}

	@Override
	public String getDescription() {
		ThreadLocalRandom rng = ThreadLocalRandom.current();
		String[] lines = {
			this.requesterName + ": \"I started building a portal about 150 blocks " + this.heading + ", but I got too scared to finish it. Would you do "
				+ "it for me? I'll give you the last 4 blocks, and some flint and steel to light it.\"",
			this.requesterName + ": \"There's a portal frame about 150 blocks " + this.heading + " with 4 blocks missing. I'll give you "
				+ "the blocks and tell you which way it is. Would you finish it, light it, and tell me what happens?\"",
			this.requesterName + ": \"I was building a portal about 150 blocks " + this.heading + ", and I stopped because one of the blocks is crying "
				+ "obsidian, and I don't know what that does. Would you finish it and light it for me?\""
		};
		return lines[rng.nextInt(lines.length)];
	}

	@Override
	public String getObjective() {
		if (this.lit) return "You lit the portal. Go back and tell " + this.requesterName + " what you saw";
		return "finish the portal frame about " + DISTANCE + " blocks " + this.heading + ": put in the 3 obsidian and 1 crying "
			+ "obsidian you were given, light it with the flint and steel, then tell the cleric";
	}

	@Override
	public void onAccept(ServerPlayer player) {
		if (this.sited) return;

		// A direction and a distance, not a waypoint: the cleric knows roughly
		// where they left it, the way a person knows.
		ThreadLocalRandom rng = ThreadLocalRandom.current();
		String[] names = {"to the north", "to the northeast", "to the east", "to the southeast",
			"to the south", "to the southwest", "to the west", "to the northwest"};
		int octant = rng.nextInt(8);
		double angle = octant * Math.PI / 4.0;

		this.siteX = player.blockPosition().getX() + (int) Math.round(Math.sin(angle) * DISTANCE);
		this.siteZ = player.blockPosition().getZ() - (int) Math.round(Math.cos(angle) * DISTANCE);
		this.heading = names[octant];
		this.sited = true;

		PortalSites.expect(player.level().getServer(), player.level().dimension(), this.siteX, this.siteZ);

		// Exactly enough, and exactly one crying stone. The smallest version of
		// the thing they are afraid of.
		give(player, new ItemStack(Blocks.OBSIDIAN, 3));
		give(player, new ItemStack(Blocks.CRYING_OBSIDIAN, 1));
		give(player, new ItemStack(Items.FLINT_AND_STEEL, 1));
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
		}
	}

	/** Asked while the player is out there with it: the cleric's own chunks do not reach that far. */
	@Override
	public boolean whileCarried(ServerPlayer player) {
		if (this.lit || !this.sited) return false;
		// Lit is the whole question. A finished frame that nobody dared strike is
		// the cleric's own position, and they already have one of those.
		this.lit = PortalSites.litBeside(player.level(), this.siteX, this.siteZ, player.blockPosition());
		return this.lit;
	}

	@Override
	public boolean checkCompletion(ServerPlayer player) {
		return this.lit;
	}

	@Override
	public void onComplete(ServerPlayer player) {
		// Nothing is taken and nothing is undone. It is burning out there now, and
		// that is the finding they asked for.
	}
}
