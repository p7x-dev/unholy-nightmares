package com.lycanitesreborn.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;

/** Server-side caps and switches for the existing tool abilities. */
final class BulkToolConfig {
    static boolean veinMiningEnabled = true;
    static boolean treeFellingEnabled = true;
    static int maxVeinBlocks = 64;
    static int maxTreeBlocks = 128;

    static void load() {
        var file = ModConfigPaths.file("tools.json");
        try {
            if (Files.notExists(file)) {
                Files.writeString(file, """
                    {
                      "veinMiningEnabled": true,
                      "treeFellingEnabled": true,
                      "maxVeinBlocks": 64,
                      "maxTreeBlocks": 128
                    }
                    """);
            }
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            veinMiningEnabled = bool(json, "veinMiningEnabled", true);
            treeFellingEnabled = bool(json, "treeFellingEnabled", true);
            maxVeinBlocks = integer(json, "maxVeinBlocks", 64, 1, 256);
            maxTreeBlocks = integer(json, "maxTreeBlocks", 128, 1, 512);
        } catch (IOException | RuntimeException error) {
            LycanitesFabric.LOGGER.error("Could not load {}, using bulk tool defaults", file, error);
        }
    }

    static void save() {
        var json = new JsonObject();
        json.addProperty("veinMiningEnabled", veinMiningEnabled);
        json.addProperty("treeFellingEnabled", treeFellingEnabled);
        json.addProperty("maxVeinBlocks", maxVeinBlocks);
        json.addProperty("maxTreeBlocks", maxTreeBlocks);
        try {
            Files.writeString(ModConfigPaths.file("tools.json"), json.toString() + System.lineSeparator());
        } catch (IOException error) {
            LycanitesFabric.LOGGER.error("Could not save bulk tool settings", error);
        }
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        return json.has(key) && json.get(key).isJsonPrimitive() && json.getAsJsonPrimitive(key).isBoolean()
            ? json.get(key).getAsBoolean() : fallback;
    }

    private static int integer(JsonObject json, String key, int fallback, int minimum, int maximum) {
        return json.has(key) && json.get(key).isJsonPrimitive() && json.getAsJsonPrimitive(key).isNumber()
            ? Math.clamp(json.get(key).getAsInt(), minimum, maximum) : fallback;
    }

    private BulkToolConfig() { }
}
