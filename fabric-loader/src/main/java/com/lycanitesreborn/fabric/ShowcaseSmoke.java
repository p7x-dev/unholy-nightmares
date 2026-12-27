package com.lycanitesreborn.fabric;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.resource.DataConfiguration;

/** Opt-in visual catalog run. Uses a fresh save under run/showcase and writes real client framebuffer screenshots. */
final class ShowcaseSmoke {
    private static final String SAVE = "Unholy-Showcase-" + System.currentTimeMillis();
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static boolean started;
    private static boolean ready;
    private static int index;
    private static int ticks;
    private static volatile String pendingShot;

    private record Shot(String name, RegistryKey<World> dimension, Habitat habitat,
                        List<EntityType<?>> entities, Structure structure) {}
    private enum Habitat { LAND, FOREST, SNOW, DESERT, SWAMP, JUNGLE, NETHER, END, WATER, AIR, VOID }
    private enum Structure { NONE, VILLAGE, CITY_KEEP, KRAKEN, VEIL_GATE, DREAM_ROOM,
        OVERWORLD_DUNGEON, TOWER, JUNGLE_HOUSE, SHRINE, UNDERWATER_DUNGEON, ABYSSAL_DUNGEON,
        CATACOMB, NETHER_RELIQUARY, END_OBSERVATORY, LORE_OUTPOST, ASH_COURT, THORN_COURT,
        FROST_COURT, GOLGOTHA_INFERNAL, GOLGOTHA_END }

    static void register() {
        buildPlan();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            client.options.pauseOnLostFocus = false;
            if (!started && client.getOverlay() == null && client.currentScreen != null && client.world == null) {
                started = true;
                client.getWindow().setWindowedSize(1280, 720);
                VairanConfig.cutscenesEnabled = false;
                var info = new LevelInfo(SAVE, GameMode.SPECTATOR, false, Difficulty.PEACEFUL, true,
                    new GameRules(), DataConfiguration.SAFE_MODE);
                client.createIntegratedServerLoader().createAndStart(SAVE, info,
                    new GeneratorOptions(90121L, false, false), registries -> {
                        return WorldPresets.createDemoOptions(registries).with(registries,
                            WorldPresets.getDefaultOverworldOptions(registries).chunkGenerator());
                    }, client.currentScreen);
            }
            if (client.player == null || client.world == null || client.currentScreen != null || client.getOverlay() != null) return;
            client.options.hudHidden = true;
            client.options.pauseOnLostFocus = false;
            client.options.getFov().setValue(72);
            client.getToastManager().clear();
            StoryCutsceneCamera.end();
            String name = pendingShot;
            if (name != null) {
                ScreenshotRecorder.saveScreenshot(client.runDirectory, name + ".png", client.getFramebuffer(),
                    message -> LycanitesFabric.LOGGER.info("Showcase image {}", message.getString()));
                pendingShot = null;
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(ShowcaseSmoke::step);
    }

    private static void buildPlan() {
        SHOTS.add(new Shot("dimension-01-overworld", World.OVERWORLD, Habitat.FOREST, List.of(), Structure.VILLAGE));
        SHOTS.add(new Shot("dimension-02-nether", World.NETHER, Habitat.NETHER, List.of(), Structure.NETHER_RELIQUARY));
        SHOTS.add(new Shot("dimension-03-end", World.END, Habitat.END, List.of(), Structure.END_OBSERVATORY));
        SHOTS.add(new Shot("dimension-04-veil", VeilGate.VEIL, Habitat.VOID, List.of(), Structure.VEIL_GATE));
        SHOTS.add(new Shot("dimension-05-quiet-dream", VairanDreams.DREAM, Habitat.VOID, List.of(), Structure.DREAM_ROOM));
        SHOTS.add(new Shot("dimension-06-kraken-interior", KrakenEncounter.INSIDE, Habitat.VOID, List.of(), Structure.KRAKEN));

        for (var habitat : List.of(Habitat.WATER, Habitat.AIR, Habitat.NETHER, Habitat.END,
                Habitat.SNOW, Habitat.DESERT, Habitat.SWAMP, Habitat.JUNGLE, Habitat.FOREST, Habitat.LAND))
            addCreatureGroups(habitat, "habitat-" + habitat.name().toLowerCase());

        SHOTS.add(new Shot("structure-vairan-village", World.OVERWORLD, Habitat.LAND, List.of(), Structure.VILLAGE));
        SHOTS.add(new Shot("structure-ancient-city-keep", World.OVERWORLD, Habitat.VOID, List.of(), Structure.CITY_KEEP));
        SHOTS.add(new Shot("dungeon-overworld-entrance", World.OVERWORLD, Habitat.FOREST, List.of(), Structure.OVERWORLD_DUNGEON));
        SHOTS.add(new Shot("dungeon-tower", World.OVERWORLD, Habitat.FOREST, List.of(), Structure.TOWER));
        SHOTS.add(new Shot("dungeon-jungle-house", World.OVERWORLD, Habitat.JUNGLE, List.of(), Structure.JUNGLE_HOUSE));
        SHOTS.add(new Shot("dungeon-shrine", World.OVERWORLD, Habitat.SWAMP, List.of(), Structure.SHRINE));
        SHOTS.add(new Shot("dungeon-underwater-entrance", World.OVERWORLD, Habitat.WATER, List.of(), Structure.UNDERWATER_DUNGEON));
        SHOTS.add(new Shot("dungeon-abyssal-observatory", World.OVERWORLD, Habitat.WATER, List.of(), Structure.ABYSSAL_DUNGEON));
        SHOTS.add(new Shot("dungeon-catacomb", World.OVERWORLD, Habitat.VOID, List.of(), Structure.CATACOMB));
        SHOTS.add(new Shot("dungeon-nether-reliquary", World.NETHER, Habitat.NETHER, List.of(), Structure.NETHER_RELIQUARY));
        SHOTS.add(new Shot("dungeon-end-observatory", World.END, Habitat.END, List.of(), Structure.END_OBSERVATORY));
        SHOTS.add(new Shot("dungeon-lore-outpost", World.OVERWORLD, Habitat.FOREST, List.of(), Structure.LORE_OUTPOST));
        SHOTS.add(new Shot("dungeon-ashen-court", World.NETHER, Habitat.NETHER, List.of(), Structure.ASH_COURT));
        SHOTS.add(new Shot("dungeon-thorn-court", World.OVERWORLD, Habitat.FOREST, List.of(), Structure.THORN_COURT));
        SHOTS.add(new Shot("dungeon-frost-court", World.OVERWORLD, Habitat.SNOW, List.of(), Structure.FROST_COURT));

        addBossShots();
        index = Math.max(0, Integer.getInteger("unholy.showcaseStart", 0));
        LycanitesFabric.LOGGER.info("Showcase plan contains {} scenes", SHOTS.size());
    }

    private static void addCreatureGroups(Habitat habitat, String prefix) {
        var types = Registries.ENTITY_TYPE.stream()
            .filter(type -> LycanitesFabric.MOD_ID.equals(Registries.ENTITY_TYPE.getId(type).getNamespace()))
            .filter(type -> !isBoss(type))
            .filter(type -> matchesHabitat(type, habitat))
            .sorted(Comparator.comparing(type -> Registries.ENTITY_TYPE.getId(type).toString())).toList();
        for (int start = 0, page = 1; start < types.size(); start += 6, page++) {
            SHOTS.add(new Shot(prefix + String.format("-%02d", page), World.OVERWORLD, habitat,
                types.subList(start, Math.min(start + 6, types.size())), Structure.NONE));
        }
    }

    private static boolean matchesHabitat(EntityType<?> type, Habitat habitat) {
        var spec = CreatureCatalog.TYPES.get(type);
        return spec != null && habitatFor(spec) == habitat;
    }

    private static Habitat habitatFor(CreatureCatalog.Species spec) {
        var tags = java.util.Arrays.asList(spec.biomeTags() == null ? new String[0] : spec.biomeTags());
        var ids = java.util.Arrays.asList(spec.dimensionIds() == null ? new String[0] : spec.dimensionIds());
        boolean whitelist = "whitelist".equals(spec.dimensionListType());
        if (whitelist && ids.contains("minecraft:the_nether") || tags.contains("minecraft:is_nether")) return Habitat.NETHER;
        if (whitelist && ids.contains("minecraft:the_end") || tags.contains("minecraft:is_end")) return Habitat.END;
        if (tags.stream().anyMatch(t -> t.contains("ocean") || t.contains("beach")) || spec.motion().equals("water") || spec.motion().equals("swim")) return Habitat.WATER;
        if (tags.stream().anyMatch(t -> t.contains("snow") || t.contains("cold") || t.contains("frozen"))) return Habitat.SNOW;
        if (tags.stream().anyMatch(t -> t.contains("sandy") || t.contains("wasteland") || t.contains("badlands"))) return Habitat.DESERT;
        if (tags.stream().anyMatch(t -> t.contains("swamp") || t.contains("marsh"))) return Habitat.SWAMP;
        if (tags.stream().anyMatch(t -> t.contains("jungle"))) return Habitat.JUNGLE;
        if (spec.motion().equals("air")) return Habitat.AIR;
        if (tags.stream().anyMatch(t -> t.contains("forest") || t.contains("coniferous"))) return Habitat.FOREST;
        return Habitat.LAND;
    }

    private static boolean isBoss(EntityType<?> type) {
        if (type == KrakenEncounter.KRAKEN || type == KrakenEncounter.HEART || type == Bellkeeper.TYPE
                || type == SealGuard.TYPE) return true;
        for (var court : DungeonLord.Court.values()) if (court.type == type) return true;
        var spec = CreatureCatalog.TYPES.get(type);
        return spec != null && ((spec.groups() != null && java.util.Arrays.asList(spec.groups()).contains("boss"))
            || spec.health() >= 120);
    }

    private static void addBossShots() {
        for (var type : Registries.ENTITY_TYPE.stream()
                .filter(t -> LycanitesFabric.MOD_ID.equals(Registries.ENTITY_TYPE.getId(t).getNamespace()))
                .filter(ShowcaseSmoke::isBoss).sorted(Comparator.comparing(t -> Registries.ENTITY_TYPE.getId(t).toString())).toList()) {
            if (type == KrakenEncounter.KRAKEN || type == KrakenEncounter.HEART || type == Bellkeeper.TYPE || type == SealGuard.TYPE) continue;
            var spec = CreatureCatalog.TYPES.get(type);
            var habitat = spec == null ? Habitat.VOID : habitatFor(spec);
            RegistryKey<World> world = habitat == Habitat.NETHER ? World.NETHER : habitat == Habitat.END ? World.END
                : habitat == Habitat.WATER ? World.OVERWORLD : World.OVERWORLD;
            var id = Registries.ENTITY_TYPE.getId(type).getPath();
            Structure arena = habitat == Habitat.NETHER ? Structure.NETHER_RELIQUARY
                : habitat == Habitat.END ? Structure.END_OBSERVATORY : habitat == Habitat.WATER ? Structure.ABYSSAL_DUNGEON : Structure.OVERWORLD_DUNGEON;
            SHOTS.add(new Shot("boss-" + id, world, habitat, List.of(type), arena));
        }
        SHOTS.add(new Shot("boss-kraken", World.OVERWORLD, Habitat.WATER, List.of(KrakenEncounter.KRAKEN), Structure.KRAKEN));
        SHOTS.add(new Shot("boss-kraken-heart", KrakenEncounter.INSIDE, Habitat.VOID, List.of(KrakenEncounter.HEART), Structure.KRAKEN));
        SHOTS.add(new Shot("boss-bellkeeper", World.OVERWORLD, Habitat.VOID, List.of(Bellkeeper.TYPE), Structure.CITY_KEEP));
        SHOTS.add(new Shot("boss-veil-guardian", VeilGate.VEIL, Habitat.VOID, List.of(SealGuard.TYPE), Structure.VEIL_GATE));
        for (var court : DungeonLord.Court.values()) {
            RegistryKey<World> world = court == DungeonLord.Court.INFERNAL ? World.NETHER
                : court == DungeonLord.Court.END ? World.END : World.OVERWORLD;
            Structure arena = switch (court) {
                case ASH -> Structure.ASH_COURT;
                case THORN -> Structure.THORN_COURT;
                case FROST -> Structure.FROST_COURT;
                case ECHO -> Structure.CITY_KEEP;
                case INFERNAL -> Structure.GOLGOTHA_INFERNAL;
                case END -> Structure.GOLGOTHA_END;
            };
            Habitat habitat = court == DungeonLord.Court.ASH || court == DungeonLord.Court.INFERNAL ? Habitat.NETHER
                : court == DungeonLord.Court.FROST ? Habitat.SNOW : Habitat.FOREST;
            SHOTS.add(new Shot("boss-" + court.id, world, habitat, List.of(court.type), arena));
        }
    }

    private static void step(MinecraftServer server) {
        if (!SAVE.equals(server.getSaveProperties().getLevelName()) || server.getPlayerManager().getPlayerList().isEmpty()) return;
        ready = true;
        if (pendingShot != null) return;
        if (index >= SHOTS.size()) {
            var client = MinecraftClient.getInstance();
            client.execute(client::scheduleStop);
            return;
        }
        var shot = SHOTS.get(index);
        var world = server.getWorld(shot.dimension());
        if (world == null) {
            LycanitesFabric.LOGGER.error("Showcase dimension {} is unavailable", shot.dimension().getValue());
            index++;
            ticks = 0;
            return;
        }
        var player = server.getPlayerManager().getPlayerList().getFirst();
        if (ticks == 0) {
            clearEntities(world);
            int floorY = floorY(world, shot.dimension());
            makeHabitat(world, shot.habitat(), floorY);
            BlockPos focus = buildStructure(server, world, player, shot.structure(), floorY);
            spawnEntities(world, shot.entities(), shot.habitat(), floorY, focus, shot.structure());
            var camera = camera(shot, floorY, focus);
            player.changeGameMode(GameMode.SPECTATOR);
            player.teleport(world, camera.x, camera.y, camera.z, camera.yaw, camera.pitch);
            LycanitesFabric.LOGGER.info("Showcase scene {} [{}] entities={}", shot.name(),
                shot.dimension().getValue(), shot.entities().stream().map(t -> Registries.ENTITY_TYPE.getId(t).toString()).toList());
        }
        ticks++;
        if (ticks == 88) pendingShot = shot.name();
        if (ticks >= 105 && pendingShot == null) {
            LycanitesFabric.LOGGER.info("Showcase completed scene {}/{}: {}", index + 1, SHOTS.size(), shot.name());
            index++;
            ticks = 0;
        }
    }

    private static void clearEntities(ServerWorld world) {
        var entities = world.getEntitiesByClass(LivingEntity.class,
            new net.minecraft.util.math.Box(-32, world.getBottomY(), -32, 32, world.getTopY(), 64),
            entity -> LycanitesFabric.MOD_ID.equals(Registries.ENTITY_TYPE.getId(entity.getType()).getNamespace()));
        for (var entity : entities) entity.discard();
    }

    private static int floorY(ServerWorld world, RegistryKey<World> dimension) {
        if (dimension == VairanDreams.DREAM) return 80;
        if (dimension == KrakenEncounter.INSIDE) return 83;
        if (dimension == VeilGate.VEIL) {
            int top = world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, 8, 8);
            return top > 8 ? top - 1 : 88;
        }
        for (int y = Math.min(115, world.getTopY()-4); y >= Math.max(40, world.getBottomY()+8); y--) {
            var base = new BlockPos(0, y-1, 16);
            if (!world.getBlockState(base).isSolidBlock(world, base)) continue;
            boolean clear = true;
            for (int dy = 0; dy <= 5; dy++) if (!world.isAir(base.up(dy+1))) { clear = false; break; }
            if (clear) return y;
        }
        return dimension == World.NETHER ? 72 : 68;
    }

    private static void makeHabitat(ServerWorld world, Habitat habitat, int floorY) {
        // Reset a compact oval diorama between shots; the untouched generated biome
        // remains visible around it, while no water or props leak into the next habitat.
        Block groundBlock = switch (habitat) {
            case WATER -> Blocks.GRAVEL;
            case AIR, LAND, FOREST, JUNGLE -> Blocks.GRASS_BLOCK;
            case SNOW -> Blocks.SNOW_BLOCK;
            case DESERT -> Blocks.SAND;
            case SWAMP -> Blocks.MUD;
            case NETHER -> Blocks.BLACKSTONE;
            case END -> Blocks.END_STONE;
            case VOID -> world.getRegistryKey() == World.END ? Blocks.END_STONE : Blocks.POLISHED_BASALT;
        };
        for (int x = -14; x <= 14; x++) for (int z = 5; z <= 23; z++) {
            double dx = x / 14.0, dz = (z - 14) / 9.0;
            if (dx * dx + dz * dz > 1.12) continue;
            for (int y = floorY - 3; y <= floorY + 9; y++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (!world.isAir(pos)) world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            world.setBlockState(new BlockPos(x, floorY, z), groundBlock.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
        if (habitat == Habitat.VOID || habitat == Habitat.AIR) return;
        if (habitat == Habitat.WATER) {
            for (int x = -12; x <= 12; x++) for (int z = 6; z <= 22; z++) {
                double dx = x / 12.0, dz = (z - 14) / 8.0;
                if (dx * dx + dz * dz > .86) continue;
                for (int y = floorY - 2; y <= floorY + 1; y++)
                    world.setBlockState(new BlockPos(x, y, z), Blocks.WATER.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            for (BlockPos reed : new BlockPos[]{new BlockPos(-11,floorY,9),new BlockPos(11,floorY,18),new BlockPos(-10,floorY,20)}) {
                world.setBlockState(reed, Blocks.SEAGRASS.getDefaultState(), Block.NOTIFY_LISTENERS);
                world.setBlockState(reed.up(), Blocks.SEAGRASS.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            return;
        }
        for (int x : new int[]{-13, 13}) {
            int z = 20;
            int ground = world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (ground < world.getBottomY() + 1 || ground > world.getTopY() - 10) continue;
            if (habitat == Habitat.SNOW || habitat == Habitat.FOREST || habitat == Habitat.JUNGLE) {
                Block log = habitat == Habitat.JUNGLE ? Blocks.JUNGLE_LOG : Blocks.SPRUCE_LOG;
                Block leaves = habitat == Habitat.JUNGLE ? Blocks.JUNGLE_LEAVES : Blocks.SPRUCE_LEAVES;
                for (int y=0;y<5;y++) world.setBlockState(new BlockPos(x, ground+y, z),log.getDefaultState(),Block.NOTIFY_LISTENERS);
                for (int dx=-2;dx<=2;dx++) for (int dz=-2;dz<=2;dz++)
                    world.setBlockState(new BlockPos(x+dx,ground+4,z+dz),leaves.getDefaultState(),Block.NOTIFY_LISTENERS);
            }
            if (habitat == Habitat.DESERT) world.setBlockState(new BlockPos(x,ground,z),Blocks.CACTUS.getDefaultState(),Block.NOTIFY_LISTENERS);
            if (habitat == Habitat.SWAMP) world.setBlockState(new BlockPos(x,ground,z),Blocks.MANGROVE_LOG.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
    }

    private record Camera(double x, double y, double z, float yaw, float pitch) {}

    private static BlockPos buildStructure(MinecraftServer server, ServerWorld world, ServerPlayerEntity player,
                                           Structure structure, int floorY) {
        var origin = new BlockPos(0, floorY, 16);
        var state = KrakenState.get(server);
        player.teleport(world, .5, floorY+2, .5, 0, 0);
        if (structure != Structure.NONE && (world.getRegistryKey() == World.NETHER
                || structure == Structure.KRAKEN || structure == Structure.VEIL_GATE
                || structure == Structure.DREAM_ROOM)) clearStage(world, origin);
        switch (structure) {
            case NONE -> { }
            case VILLAGE -> VairanVillage.build(world, state, origin);
            case CITY_KEEP -> AncientCityDungeon.buildCastle(world, origin);
            case KRAKEN -> KrakenDungeon.generate(world, true);
            case VEIL_GATE -> {
                VeilGate.prepareIsland(world, state);
                if (state.data.contains(VeilGate.ISLAND)) return BlockPos.fromLong(state.data.getLong(VeilGate.ISLAND));
            }
            case DREAM_ROOM -> VairanDreams.room(world, origin);
            case OVERWORLD_DUNGEON -> ProceduralDungeons.buildShowcase(world, origin, 0, 4, "plains");
            case TOWER -> ProceduralDungeons.buildShowcase(world, origin, 1, 4, "plains");
            case JUNGLE_HOUSE -> ProceduralDungeons.buildShowcase(world, origin, 2, 4, "jungle");
            case SHRINE -> ProceduralDungeons.buildShowcase(world, origin, 3, 4, "swamp");
            case UNDERWATER_DUNGEON -> ProceduralDungeons.buildShowcase(world, origin, 4, 4, "ocean");
            case ABYSSAL_DUNGEON -> ProceduralDungeons.buildShowcase(world, origin, 5, 4, "ocean");
            case CATACOMB -> ProceduralDungeons.buildShowcase(world, origin.add(0,-18,0), 6, 4, "deep_dark");
            case NETHER_RELIQUARY -> ProceduralDungeons.buildShowcase(world, origin, 7, 4, "the_nether");
            case END_OBSERVATORY -> ProceduralDungeons.buildShowcase(world, origin, 8, 4, "the_end");
            case LORE_OUTPOST -> ProceduralDungeons.buildShowcase(world, origin, 9, 4, "forest");
            case ASH_COURT -> ProceduralDungeons.buildShowcase(world, origin, 10, 4, "the_nether");
            case THORN_COURT -> ProceduralDungeons.buildShowcase(world, origin, 11, 4, "forest");
            case FROST_COURT -> ProceduralDungeons.buildShowcase(world, origin, 12, 4, "snowy_plains");
            case GOLGOTHA_INFERNAL -> {
                GolgothaTrials.buildArena(world, player.getBlockPos(), GolgothaTrials.NETHER, state);
                if (state.data.contains(GolgothaTrials.NETHER)) return BlockPos.fromLong(state.data.getLong(GolgothaTrials.NETHER));
            }
            case GOLGOTHA_END -> {
                GolgothaTrials.buildArena(world, player.getBlockPos(), GolgothaTrials.END, state);
                if (state.data.contains(GolgothaTrials.END)) return BlockPos.fromLong(state.data.getLong(GolgothaTrials.END));
            }
        }
        return origin;
    }

    /** Opens a small showcase clearing so structures do not disappear inside generated cave walls. */
    private static void clearStage(ServerWorld world, BlockPos origin) {
        for (int x = -18; x <= 18; x++) for (int z = -18; z <= 18; z++)
            for (int y = 1; y <= 20; y++) {
                BlockPos pos = origin.add(x, y, z);
                if (!world.isAir(pos)) world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
    }

    private static Camera camera(Shot shot, int floorY, BlockPos focus) {
        if (shot.entities().size() == 1 && isBoss(shot.entities().getFirst())
                && shot.structure() != Structure.KRAKEN)
            // From the +X/+Z side, yaw 135 points diagonally back at the focus.
            return new Camera(focus.getX()+9.0, focus.getY()+5.0, focus.getZ()+9.0, 135, 15);
        return switch (shot.structure()) {
            case VILLAGE -> new Camera(focus.getX()+.5, focus.getY()+7, focus.getZ()-4, 0, 14);
            case CITY_KEEP -> new Camera(focus.getX()+.5, focus.getY()+12, focus.getZ()+26, 180, 2);
            case KRAKEN -> new Camera(.5, 86.5, 4.5, 0, 42);
            case VEIL_GATE -> new Camera(focus.getX()+.5, focus.getY()+5, focus.getZ()+7, 180, 12);
            case DREAM_ROOM -> new Camera(focus.getX()+.5, focus.getY()+3.6, focus.getZ()+12, 180, 5);
            case OVERWORLD_DUNGEON, TOWER, JUNGLE_HOUSE, SHRINE, LORE_OUTPOST ->
                new Camera(focus.getX()+.5, focus.getY()+8, focus.getZ()+30, 180, 7);
            case UNDERWATER_DUNGEON, ABYSSAL_DUNGEON ->
                new Camera(focus.getX()+.5, focus.getY()+8, focus.getZ()+28, 180, 8);
            case CATACOMB -> new Camera(focus.getX()+.5, focus.getY()-10, focus.getZ()+18, 180, 5);
            case NETHER_RELIQUARY, END_OBSERVATORY ->
                new Camera(focus.getX()+.5, focus.getY()+13, focus.getZ()+20, 180, 18);
            case ASH_COURT, THORN_COURT, FROST_COURT ->
                new Camera(focus.getX()+.5, focus.getY()+6, focus.getZ()+17, 180, 8);
            case GOLGOTHA_INFERNAL, GOLGOTHA_END ->
                new Camera(focus.getX()+.5, focus.getY()+5, focus.getZ()+15, 180, 8);
            case NONE -> new Camera(.5, floorY+5, .5, 0, 14);
        };
    }

    private static void spawnEntities(ServerWorld world, List<EntityType<?>> types, Habitat habitat, int floorY,
                                      BlockPos focus, Structure structure) {
        int[] positions = {-10, -6, -2, 2, 6, 10};
        for (int i = 0; i < types.size(); i++) {
            EntityType<?> type = types.get(i);
            Entity entity = type.create(world);
            if (entity == null) continue;
            int x = positions[i % positions.length];
            int z = 13;
            int y = habitat == Habitat.AIR ? floorY+5 : habitat == Habitat.WATER ? floorY-1 : floorY+1;
            if (types.size() == 1 && isBoss(type)) { x=focus.getX(); z=focus.getZ(); y=focus.getY()+1; }
            if (type == KrakenEncounter.KRAKEN) { x=0; z=23; y=66; }
            if (type == KrakenEncounter.HEART) { x=0; z=KrakenDungeon.CHEST.getZ()+3; y=65; }
            var id = Registries.ENTITY_TYPE.getId(type);
            entity.refreshPositionAndAngles(x + .5, y, z + (i / positions.length) * 5, 180, 0);
            entity.setCustomName(Text.literal(id.getPath()));
            entity.setCustomNameVisible(true);
            if (entity instanceof net.minecraft.entity.mob.MobEntity mob) mob.setPersistent();
            world.spawnEntity(entity);
        }
    }
}
