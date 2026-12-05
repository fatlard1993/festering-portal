package com.festeringportal.config;

import com.festeringportal.FesteringPortal;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class FesteringConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    // The loader's config folder, not one relative to wherever the process started: the same
    // folder when the game is started from its own directory, and the right one when it is not.
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("festeringportal.json");

    public static int SPREAD_INTERVAL_TICKS = 60;
    public static int RADIUS_PER_CRYING_OBSIDIAN = 64;
    public static int MAX_DEPTH_BELOW_SURFACE = 4;
    public static boolean CORRUPT_MOBS = true;
    public static float MOB_CORRUPTION_CHANCE = 0.05f;
    public static boolean TRANSFORM_WATER_TO_LAVA = true;
    public static int MAX_PORTALS_PER_TICK = 10;

    /**
     * The file is there and could not be read: the mod runs on its defaults, and nothing is written
     * over the file until it reads again.
     */
    private static boolean unreadable;

    public static void load() {
        // "Not known to be missing" rather than "known to be there": reading it is what finds out
        // whether a file the game may not look at can be read.
        if (!Files.notExists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                ConfigData data = GSON.fromJson(json, ConfigData.class);
                // An empty file reads as null: emptied by hand, and what it held is not known.
                if (data == null) throw new IOException("it is empty");
                data.applyTo();
                unreadable = false;
            } catch (Exception e) {
                unreadable(e);
                return;
            }
        }
        save();
    }

    /**
     * A file that will not read. Saving the defaults over it lost every setting in it to one typo;
     * now it is copied aside to {@code .bad}, left where it is, and the defaults are kept in memory.
     */
    private static void unreadable(Exception why) {
        unreadable = true;
        Path aside = CONFIG_PATH.resolveSibling(CONFIG_PATH.getFileName() + ".bad");
        try {
            Files.copy(CONFIG_PATH, aside, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            FesteringPortal.LOGGER.error("Could not copy {} aside to {}: {}", CONFIG_PATH, aside, e.toString());
        }
        FesteringPortal.LOGGER.error("{} could not be read ({}). Running on the defaults; nothing will be written over"
            + " the file. Fix it and restart to have it back; a copy is at {}", CONFIG_PATH, why.toString(), aside);
    }

    public static void save() {
        if (unreadable) {
            FesteringPortal.LOGGER.error("Not saving: {} could not be read, and saving would write over it. Fix it and restart", CONFIG_PATH);
            return;
        }
        ConfigData data = new ConfigData();
        data.readFrom();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            // Written beside the real file and moved over it whole: opening the real file to write
            // empties it first, and a game stopped mid-write leaves a torn file read back as defaults.
            Path tmp = CONFIG_PATH.resolveSibling(CONFIG_PATH.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(data));
            try {
                Files.move(tmp, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            FesteringPortal.LOGGER.error("Failed to save config: {}", e.getMessage());
        }
    }

    private static class ConfigData {
        int spreadIntervalTicks = 60;
        int radiusPerCryingObsidian = 64;
        int maxDepthBelowSurface = 4;
        boolean corruptMobs = true;
        float mobCorruptionChance = 0.05f;
        boolean transformWaterToLava = true;
        int maxPortalsPerTick = 10;

        void applyTo() {
            SPREAD_INTERVAL_TICKS = spreadIntervalTicks;
            RADIUS_PER_CRYING_OBSIDIAN = radiusPerCryingObsidian;
            MAX_DEPTH_BELOW_SURFACE = maxDepthBelowSurface;
            CORRUPT_MOBS = corruptMobs;
            MOB_CORRUPTION_CHANCE = mobCorruptionChance;
            TRANSFORM_WATER_TO_LAVA = transformWaterToLava;
            MAX_PORTALS_PER_TICK = maxPortalsPerTick;
        }

        void readFrom() {
            spreadIntervalTicks = SPREAD_INTERVAL_TICKS;
            radiusPerCryingObsidian = RADIUS_PER_CRYING_OBSIDIAN;
            maxDepthBelowSurface = MAX_DEPTH_BELOW_SURFACE;
            corruptMobs = CORRUPT_MOBS;
            mobCorruptionChance = MOB_CORRUPTION_CHANCE;
            transformWaterToLava = TRANSFORM_WATER_TO_LAVA;
            maxPortalsPerTick = MAX_PORTALS_PER_TICK;
        }
    }
}
