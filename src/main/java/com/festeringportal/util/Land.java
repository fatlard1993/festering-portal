package com.festeringportal.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Land that can be read this moment. The game's own checks also say yes to land still being made, and reading that stops the server until it is. */
public final class Land {
    private Land() {}

    public static boolean here(ServerLevel level, BlockPos pos) {
        return here(level, pos.getX(), pos.getZ(), pos.getX(), pos.getZ());
    }

    /** With this many blocks on every side. Changing a block reads the ones beside it, so that wants 1. */
    public static boolean around(ServerLevel level, BlockPos pos, int reach) {
        return here(level, pos.getX() - reach, pos.getZ() - reach, pos.getX() + reach, pos.getZ() + reach);
    }

    public static boolean here(ServerLevel level, int minX, int minZ, int maxX, int maxZ) {
        for (int x = minX >> 4; x <= maxX >> 4; x++) {
            for (int z = minZ >> 4; z <= maxZ >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }
}
