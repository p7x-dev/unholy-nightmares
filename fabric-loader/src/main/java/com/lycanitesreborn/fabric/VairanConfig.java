package com.lycanitesreborn.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Author controls for Vairan's dreams, private messages, and story-memory limits. */
final class VairanConfig {
    static boolean nightmaresEnabled=true;
    static boolean messagesEnabled=true;
    static boolean cutscenesEnabled=true;
    static boolean debugCommandEnabled=true;
    static int monologueDurationTicks=120;
    static int monologueLineIntervalTicks=35;
    static int longAbsenceDays=7;
    static int messageDelayMinTicks=3000;
    static int messageDelayMaxTicks=12000;
    static int messageMinimumIntervalTicks=12000;
    static int messageSafeRadius=16;
    static int dreamRoomSeparationChunks=64;
    static int maxRememberedEvents=64;

    static void load() {
        Path file=ModConfigPaths.file("story.json");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file,"""
                    {
                      "nightmaresEnabled": true,
                      "messagesEnabled": true,
                      "cutscenesEnabled": true,
                      "debugCommandEnabled": true,
                      "monologueDurationTicks": 120,
                      "monologueLineIntervalTicks": 35,
                      "longAbsenceDays": 7,
                      "messageDelayMinTicks": 3000,
                      "messageDelayMaxTicks": 12000,
                      "messageMinimumIntervalTicks": 12000,
                      "messageSafeRadius": 16,
                      "dreamRoomSeparationChunks": 64,
                      "maxRememberedEvents": 64
                    }
                    """);
            }
            JsonObject json=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            nightmaresEnabled=bool(json,"nightmaresEnabled",true);
            messagesEnabled=bool(json,"messagesEnabled",true);
            cutscenesEnabled=bool(json,"cutscenesEnabled",true);
            debugCommandEnabled=bool(json,"debugCommandEnabled",true);
            monologueLineIntervalTicks=integer(json,"monologueLineIntervalTicks",35,5,200);
            monologueDurationTicks=integer(json,"monologueDurationTicks",120,monologueLineIntervalTicks*2,1200);
            longAbsenceDays=integer(json,"longAbsenceDays",7,1,3650);
            messageDelayMinTicks=integer(json,"messageDelayMinTicks",3000,20,6048000);
            messageDelayMaxTicks=integer(json,"messageDelayMaxTicks",12000,messageDelayMinTicks,6048000);
            messageMinimumIntervalTicks=integer(json,"messageMinimumIntervalTicks",12000,20,6048000);
            messageSafeRadius=integer(json,"messageSafeRadius",16,0,128);
            dreamRoomSeparationChunks=integer(json,"dreamRoomSeparationChunks",64,16,1024);
            maxRememberedEvents=integer(json,"maxRememberedEvents",64,16,512);
            LycanitesFabric.LOGGER.info("Loaded Vairan story config from {}",file);
        } catch (IOException | RuntimeException error) {
            LycanitesFabric.LOGGER.error("Could not load {}, using Vairan story defaults",file,error);
            defaults();
        }
    }

    static void setCutscenesEnabled(boolean enabled) {
        cutscenesEnabled = enabled;
        Path file = ModConfigPaths.file("story.json");
        try {
            JsonObject json = Files.exists(file) ? JsonParser.parseString(Files.readString(file)).getAsJsonObject()
                : new JsonObject();
            json.addProperty("cutscenesEnabled", enabled);
            Files.writeString(file, json.toString() + System.lineSeparator());
        } catch (IOException | RuntimeException error) {
            LycanitesFabric.LOGGER.error("Could not save cutscene setting", error);
        }
    }

    private static void defaults() {
        nightmaresEnabled=true;
        messagesEnabled=true;
        cutscenesEnabled=true;
        debugCommandEnabled=true;
        monologueDurationTicks=120;
        monologueLineIntervalTicks=35;
        longAbsenceDays=7;
        messageDelayMinTicks=3000;
        messageDelayMaxTicks=12000;
        messageMinimumIntervalTicks=12000;
        messageSafeRadius=16;
        dreamRoomSeparationChunks=64;
        maxRememberedEvents=64;
    }

    private static int integer(JsonObject json,String key,int fallback,int minimum,int maximum) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isNumber()) return fallback;
        return Math.clamp(json.get(key).getAsInt(),minimum,maximum);
    }

    private static boolean bool(JsonObject json,String key,boolean fallback) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isBoolean()) return fallback;
        return json.get(key).getAsBoolean();
    }

    private VairanConfig() {}
}
