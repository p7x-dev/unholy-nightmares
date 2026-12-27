package com.lycanitesreborn.fabric;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/** Optional integrations use registry ids and never link against another mod's classes. */
final class ModIntegrations {
    private static final String BOP = "biomesoplenty";
    private static volatile boolean avaritiaEnabled = true;
    private static volatile boolean biomesOPlentyEnabled = true;

    static {
        var file = ModConfigPaths.file("integrations.json");
        try {
            if (Files.notExists(file)) Files.writeString(file, """
                {
                  "useAvaritiaIntegration": true,
                  "useBiomesOPlentyIntegration": true
                }
                """);
            var config = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            avaritiaEnabled = !config.has("useAvaritiaIntegration") || config.get("useAvaritiaIntegration").getAsBoolean();
            biomesOPlentyEnabled = !config.has("useBiomesOPlentyIntegration") || config.get("useBiomesOPlentyIntegration").getAsBoolean();
        } catch (IOException | RuntimeException error) {
            LycanitesFabric.LOGGER.error("Could not load optional integration config {}", file, error);
        }
    }

    static boolean isBiomesOPlentyLoaded() {
        return biomesOPlentyEnabled && FabricLoader.getInstance().isModLoaded(BOP);
    }

    static boolean isAvaritiaWeapon(PlayerEntity player) {
        var id = Registries.ITEM.getId(player.getMainHandStack().getItem());
        return avaritiaEnabled && (FabricLoader.getInstance().isModLoaded("avaritia")
                || FabricLoader.getInstance().isModLoaded("avaritianeo"))
                && isAvaritiaItem(id);
    }

    static boolean isAvaritiaItem(Identifier id) {
        return avaritiaEnabled && (id.getNamespace().equals("avaritia") || id.getNamespace().equals("avaritianeo"));
    }

    static Block outpostPlanks(String biome) {
        if (!isBiomesOPlentyLoaded()) return Blocks.SPRUCE_PLANKS;
        String wood = switch (biome) {
            case "bayou", "marsh", "wetland", "floodplain" -> "willow";
            case "coniferous_forest", "fir_clearing", "snowy_fir_clearing" -> "fir";
            case "redwood_forest" -> "redwood";
            case "jacaranda_glade" -> "jacaranda";
            case "maple_woods", "snowy_maple_woods" -> "maple";
            case "tropics", "palm_beach" -> "palm";
            case "mediterranean_forest" -> "olive";
            default -> "umbran";
        };
        return Registries.BLOCK.getOrEmpty(Identifier.of(BOP, wood + "_planks")).orElse(Blocks.SPRUCE_PLANKS);
    }

    static Block outpostLog(String biome) {
        if (!isBiomesOPlentyLoaded()) return Blocks.SPRUCE_LOG;
        String wood = switch (biome) {
            case "bayou", "marsh", "wetland", "floodplain" -> "willow";
            case "coniferous_forest", "fir_clearing", "snowy_fir_clearing" -> "fir";
            case "redwood_forest" -> "redwood";
            case "jacaranda_glade" -> "jacaranda";
            case "maple_woods", "snowy_maple_woods" -> "maple";
            case "tropics", "palm_beach" -> "palm";
            case "mediterranean_forest" -> "olive";
            default -> "umbran";
        };
        return Registries.BLOCK.getOrEmpty(Identifier.of(BOP, "" + wood + "_log")).orElse(Blocks.SPRUCE_LOG);
    }

    private ModIntegrations() {}
}
