package com.lycanitesreborn.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.entity.Entity;

import java.io.IOException;
import java.nio.file.Files;

/** Population and spawn-point options for generated dungeons. */
final class DungeonConfig {
    private static boolean lycanitesEnabled = true;
    private static boolean bindToRoomSpawnPoints = true;
    private static int overworldMobs = 6, overworldLycanites = 3;
    private static int underwaterMobs = 6, underwaterLycanites = 3;
    private static int netherMobs = 6, netherLycanites = 3;
    private static int endMobs = 6, endLycanites = 3;
    private static int ancientCityMobs = 5, ancientCityLycanites = 2;
    private static int krakenMobs = 6, krakenLycanites = 3;

    private static final int[][] SPAWN_POINTS = {
        {-4, -4}, {4, -4}, {-4, 4}, {4, 4},
        {-3, -1}, {3, -1}, {-3, 1}, {3, 1}
    };

    private DungeonConfig() {}

    static void load() {
        var file = ModConfigPaths.file("dungeons.json");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, """
                    {
                      "lycanitesSpawningEnabled": true,
                      "bindToRoomSpawnPoints": true,
                      "overworld": { "mobsPerRoom": 6, "lycanitesPerRoom": 3 },
                      "underwater": { "mobsPerRoom": 6, "lycanitesPerRoom": 3 },
                      "nether": { "mobsPerRoom": 6, "lycanitesPerRoom": 3 },
                      "end": { "mobsPerRoom": 6, "lycanitesPerRoom": 3 },
                      "ancientCity": { "mobsPerFloor": 5, "lycanitesPerFloor": 2 },
                      "kraken": { "mobsPerRoom": 6, "lycanitesPerRoom": 3 }
                    }
                    """);
            }
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            lycanitesEnabled = bool(json, "lycanitesSpawningEnabled", true);
            bindToRoomSpawnPoints = bool(json, "bindToRoomSpawnPoints", true);
            overworldMobs = count(json, "overworld", "mobsPerRoom", 6);
            overworldLycanites = count(json, "overworld", "lycanitesPerRoom", 3);
            underwaterMobs = count(json, "underwater", "mobsPerRoom", 6);
            underwaterLycanites = count(json, "underwater", "lycanitesPerRoom", 3);
            netherMobs = count(json, "nether", "mobsPerRoom", 6);
            netherLycanites = count(json, "nether", "lycanitesPerRoom", 3);
            endMobs = count(json, "end", "mobsPerRoom", 6);
            endLycanites = count(json, "end", "lycanitesPerRoom", 3);
            ancientCityMobs = count(json, "ancientCity", "mobsPerFloor", 5);
            ancientCityLycanites = count(json, "ancientCity", "lycanitesPerFloor", 2);
            krakenMobs = count(json, "kraken", "mobsPerRoom", 6);
            krakenLycanites = count(json, "kraken", "lycanitesPerRoom", 3);
        } catch (IOException | RuntimeException error) {
            LycanitesFabric.LOGGER.error("Could not load dungeon population config, using defaults", error);
        }
    }

    static int mobsPerRoom(World world, boolean underwater) {
        if (underwater) return underwaterMobs;
        if (world.getRegistryKey() == World.NETHER) return netherMobs;
        if (world.getRegistryKey() == World.END) return endMobs;
        return overworldMobs;
    }

    static int lycanitesPerRoom(World world, boolean underwater) {
        if (!lycanitesEnabled) return 0;
        if (underwater) return underwaterLycanites;
        if (world.getRegistryKey() == World.NETHER) return netherLycanites;
        if (world.getRegistryKey() == World.END) return endLycanites;
        return overworldLycanites;
    }

    static int ancientCityMobs() { return ancientCityMobs; }
    static int ancientCityLycanites() { return lycanitesEnabled ? ancientCityLycanites : 0; }
    static int krakenMobs() { return krakenMobs; }
    static int krakenLycanites() { return lycanitesEnabled ? krakenLycanites : 0; }
    static boolean bindToRoomSpawnPoints() { return bindToRoomSpawnPoints; }

    static BlockPos spawnPoint(Random random, BlockPos center, int slot) {
        if (!bindToRoomSpawnPoints) return center.add(random.nextInt(9) - 4, 0, random.nextInt(9) - 4);
        int[] point = SPAWN_POINTS[Math.floorMod(slot, SPAWN_POINTS.length)];
        return center.add(point[0], 0, point[1]);
    }

    /** Finds nearby open floor space when a configured point overlaps stairs, a chest, or debris. */
    static BlockPos safeSpawnPosition(StructureWorldAccess world, BlockPos wanted, Entity entity, int radius) {
        for (int distance = 0; distance <= radius; distance++) {
            for (int dx = -distance; dx <= distance; dx++) for (int dz = -distance; dz <= distance; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != distance) continue;
                BlockPos candidate = wanted.add(dx, 0, dz);
                entity.refreshPositionAndAngles(candidate.getX() + .5, candidate.getY(), candidate.getZ() + .5,
                    entity.getYaw(), entity.getPitch());
                BlockPos floor = candidate.down();
                if (world.getBlockState(floor).isSolidBlock(world, floor) && world.isSpaceEmpty(entity)) return candidate;
            }
        }
        return null;
    }

    private static int count(JsonObject json, String section, String key, int fallback) {
        if (!json.has(section) || !json.get(section).isJsonObject()) return fallback;
        JsonObject values = json.getAsJsonObject(section);
        if (!values.has(key) || !values.get(key).isJsonPrimitive() || !values.getAsJsonPrimitive(key).isNumber()) return fallback;
        return Math.clamp(values.get(key).getAsInt(), 0, 8);
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isBoolean()) return fallback;
        return json.get(key).getAsBoolean();
    }
}
