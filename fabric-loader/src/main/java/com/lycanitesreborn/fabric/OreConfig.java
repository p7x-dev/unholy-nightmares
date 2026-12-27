package com.lycanitesreborn.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Per-save-independent switches for registering ore generation in biome source data. */
final class OreConfig {
    private static JsonObject generation = new JsonObject();

    static boolean enabled(String ore) {
        return bool(generation, ore);
    }

    static boolean shadow = true;
    static boolean ember = true;
    static boolean end = true;

    static void load() {
        Path file = ModConfigPaths.file("ores.json");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "{\n  \"shadowOreEnabled\": true,\n  \"emberOreEnabled\": true,\n  \"endOreEnabled\": true\n}\n");
            }
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (json.has("generation")) generation = json.getAsJsonObject("generation");
            shadow = bool(json, "shadowOreEnabled");
            ember = bool(json, "emberOreEnabled");
            end = bool(json, "endOreEnabled");
        } catch (IOException | RuntimeException error) {
            LycanitesFabric.LOGGER.error("Could not load ore generation config, enabling all ores", error);
        }
    }

    private static boolean bool(JsonObject json, String key) {
        return !json.has(key) || !json.get(key).isJsonPrimitive() || json.get(key).getAsBoolean();
    }
}
