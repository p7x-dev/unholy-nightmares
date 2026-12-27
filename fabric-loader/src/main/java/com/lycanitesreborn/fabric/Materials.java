package com.lycanitesreborn.fabric;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.GenerationStep;

final class Materials {
    private static final class Charm extends Item {
        private final boolean tidal;

        Charm(boolean tidal) {
            super(new Item.Settings().maxCount(1));
            this.tidal = tidal;
        }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
            if (!world.isClient) {
                var effect = tidal ? StatusEffects.WATER_BREATHING : StatusEffects.NIGHT_VISION;
                player.addStatusEffect(new StatusEffectInstance(effect, 20 * 60));
                player.getItemCooldownManager().set(this, 20 * 90);
            }
            return TypedActionResult.success(player.getStackInHand(hand), world.isClient);
        }
    }

    static void register() {
        var stream = Materials.class.getResourceAsStream("/unholy-materials.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(entry -> {
                var id = Identifier.of(LycanitesFabric.MOD_ID, entry.getKey());
                var spec = entry.getValue().getAsJsonObject();
                if (!spec.get("block").getAsBoolean()) {
                    Item item = switch (id.getPath()) {
                        case "tide_charm" -> new Charm(true);
                        case "dusk_charm" -> new Charm(false);
                        default -> new Item(new Item.Settings());
                    };
                    Registry.register(Registries.ITEM, id, item);
                    return;
                }
                int light = spec.get("light").getAsInt();
                String realm = spec.get("realm").getAsString();
                var template = realm.isEmpty() ? Blocks.IRON_BLOCK : Blocks.DEEPSLATE_IRON_ORE;
                var block = Registry.register(Registries.BLOCK, id, new Block(Block.Settings.copy(template)
                    .requiresTool().luminance(state -> light)));
                Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
                if (realm.isEmpty() || !OreConfig.enabled(id.getPath())) return;
                var selector = switch (realm) {
                    case "overworld" -> BiomeSelectors.foundInOverworld();
                    case "nether" -> BiomeSelectors.foundInTheNether();
                    case "veil" -> BiomeSelectors.all();
                    case "end" -> BiomeSelectors.foundInTheEnd();
                    default -> throw new IllegalArgumentException(realm);
                };
                var biomes = TagKey.of(RegistryKeys.BIOME, id);
                BiomeModifications.addFeature(selector.and(BiomeSelectors.tag(biomes)),
                    GenerationStep.Feature.UNDERGROUND_ORES, RegistryKey.of(RegistryKeys.PLACED_FEATURE, id));
            });
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load material definitions", e);
        }
    }
}
