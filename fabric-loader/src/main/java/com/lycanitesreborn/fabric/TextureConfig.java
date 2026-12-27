package com.lycanitesreborn.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;

/** Client controls for high-detail Unholy Nightmares artwork. Vanilla resources are untouched. */
public final class TextureConfig {
    private static volatile boolean useHighDetailModTextures=true;
    private static volatile int highDetailModTextureResolution=2048;
    private static volatile int vanillaTextureTarget=0;

    public static boolean useHighDetailModTextures() { return useHighDetailModTextures; }
    public static int highDetailModTextureResolution() { return highDetailModTextureResolution; }
    public static int vanillaTextureTarget() { return vanillaTextureTarget; }

    public static void load() {
        var file=ModConfigPaths.file("textures.json");
        try {
            if (Files.notExists(file)) Files.writeString(file,"""
                {
                  "useHighDetailModTextures": true,
                  "highDetailModTextureResolution": 2048,
                  "vanillaTextureTarget": 0
                }
                """);
            JsonObject json=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            useHighDetailModTextures=!json.has("useHighDetailModTextures") || json.get("useHighDetailModTextures").getAsBoolean();
            highDetailModTextureResolution=json.has("highDetailModTextureResolution")
                ? Math.clamp(json.get("highDetailModTextureResolution").getAsInt(),256,4096) : 2048;
            vanillaTextureTarget=json.has("vanillaTextureTarget")
                ? Math.clamp(json.get("vanillaTextureTarget").getAsInt(),0,2048) : 0;
        } catch (IOException | RuntimeException error) {
            LycanitesFabric.LOGGER.error("Could not load client texture config {}, using high-detail mod textures",file,error);
        }
    }

    private TextureConfig() {}
}
