package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.structure.StructureKeys;

/** Builds the four halls of the underground keep in new Ancient Cities. */
final class AncientCityDungeon extends Feature<DefaultFeatureConfig> {
    private static final Feature<DefaultFeatureConfig> FEATURE = Registry.register(Registries.FEATURE,
        Identifier.of(LycanitesFabric.MOD_ID, "ancient_city_dungeon"), new AncientCityDungeon());

    private AncientCityDungeon() { super(DefaultFeatureConfig.CODEC); }

    static void register() {
        CastleWaves.register();
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(net.minecraft.world.biome.BiomeKeys.DEEP_DARK),
            GenerationStep.Feature.SURFACE_STRUCTURES,
            RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(LycanitesFabric.MOD_ID, "ancient_city_dungeon")));
        // Retain rewards for pre-castle saves.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof PathAwareEntity dead) || !(dead.getWorld() instanceof ServerWorld world)) return;
            String bossTag = dead.getCommandTags().stream().filter(tag -> tag.startsWith("lc.city.boss.")).findFirst().orElse(null);
            if (bossTag != null) {
                DungeonLoot.drop(world, dead, source, "bosses/ancient_city");
                for (ServerPlayerEntity player : world.getPlayers())
                    if (player.squaredDistanceTo(dead) < 96 * 96) grant(player, "ancient_city");
                return;
            }
            String floorTag = dead.getCommandTags().stream().filter(tag -> tag.startsWith("lc.city.")).findFirst().orElse(null);
            if (floorTag == null) return;
            int floor;
            try { floor = Integer.parseInt(floorTag.substring(floorTag.lastIndexOf('.') + 1)); }
            catch (NumberFormatException ignored) { return; }
            var area = new Box(dead.getX() - 12, dead.getY() - 5, dead.getZ() - 12,
                dead.getX() + 12, dead.getY() + 5, dead.getZ() + 12);
            boolean cleared = world.getEntitiesByClass(PathAwareEntity.class, area,
                mob -> mob.isAlive() && mob.getCommandTags().contains(floorTag)).isEmpty();
            if (cleared) for (ServerPlayerEntity player : world.getPlayers())
                if (player.squaredDistanceTo(dead) < 32 * 32) grant(player, "ancient_city_floor_" + (floor + 1));
        });
    }

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        if (world.toServerWorld().getRegistryKey() != World.OVERWORLD) return false;
        var chunk=new ChunkPos(context.getOrigin());
        var city=world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(StructureKeys.ANCIENT_CITY);
        if (city==null) return false;
        var start=world.getChunk(chunk.x,chunk.z,net.minecraft.world.chunk.ChunkStatus.STRUCTURE_STARTS).getStructureStart(city);
        if (start==null || !start.hasChildren() || !start.getPos().equals(chunk)) return false;
        var origin=new BlockPos(chunk.getStartX()+8,CastleWaves.BASE,chunk.getStartZ()+8);
        if (!world.isValidForSetBlock(origin) || world.isOutOfHeightLimit(origin.up(31))) return false;
        buildCastle(world,origin);
        return true;
    }

    private static void put(StructureWorldAccess w,BlockPos pos,Block block) {
        w.setBlockState(pos,block.getDefaultState(),Block.NOTIFY_LISTENERS);
    }

    static void buildCastle(StructureWorldAccess world,BlockPos origin) {
        // Keep all writes in the city's own start chunk. No neighbouring chunk loads.
        Block[] trim={Blocks.POLISHED_BASALT,Blocks.BOOKSHELF,Blocks.CHISELED_NETHER_BRICKS,Blocks.GILDED_BLACKSTONE};
        for (int floor=0;floor<4;floor++) {
            BlockPos center=origin.up(floor*7);
            for (int x=-7;x<=7;x++) for (int z=-7;z<=7;z++) {
                int edge=Math.max(Math.abs(x),Math.abs(z));
                int side=Math.min(Math.abs(x),Math.abs(z));
                for (int h=0;h<=6;h++) {
                    Block block=Blocks.AIR;
                    if (h==0 || h==6) block=edge==5 || side==2 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE;
                    else if (edge==7) {
                        block=h==5 || side==5 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_BRICKS;
                        if (side==3 && (h==2 || h==3)) block=Blocks.IRON_BARS;
                        if (floor==0 && side<=1 && h<=3) block=Blocks.AIR;
                    } else if (Math.abs(x)==5 && Math.abs(z)==5) {
                        block=h==3 ? Blocks.OCHRE_FROGLIGHT : Blocks.POLISHED_BASALT;
                    } else if (edge==6 && side>=2 && h<=3) {
                        block=trim[floor];
                    }
                    if (edge<=1 && (floor>0 || h>0)) block=Blocks.AIR;
                    put(world,center.add(x,h,z),block);
                }
            }
            // Each hall has its own furnishings and a clear central stairway.
            for (int side : new int[]{-1,1}) {
                for (int z=-3;z<=3;z++) {
                    var p=center.add(4*side,1,z);
                    if (floor==0 && z%2==0) put(world,p,Blocks.POLISHED_BLACKSTONE_WALL);
                    if (floor==1 && z%3!=0) put(world,p,Blocks.BOOKSHELF);
                    if (floor==2 && z%2==0) put(world,p,z==0?Blocks.SMITHING_TABLE:Blocks.BLAST_FURNACE);
                    if (floor==3 && z==0) put(world,p,Blocks.SCULK_CATALYST);
                }
                put(world,center.add(side*3,1,-5),floor==1 ? Blocks.LECTERN : Blocks.CHISELED_DEEPSLATE);
                if (floor!=1) put(world,center.add(side*3,2,-5),Blocks.SOUL_LANTERN);
            }
            put(world,center.west(5),Blocks.REINFORCED_DEEPSLATE);
            put(world,center.west(5).up(),Blocks.LODESTONE);
            if (floor==3) {
                for(int x=-1;x<=1;x++) for(int y=1;y<=4-Math.abs(x);y++)
                    put(world,center.add(x,y,-5),y==1?Blocks.POLISHED_BLACKSTONE:Blocks.CRYING_OBSIDIAN);
                put(world,center.add(0,1,-4),Blocks.GILDED_BLACKSTONE);
            }
        }
        for (int floor=0;floor<3;floor++) buildStairFlight(world,origin,floor*7,floor*7);
        for(int x=-7;x<=7;x++) for(int z=-7;z<=7;z++) {
            boolean tower=Math.abs(x)>=5 && Math.abs(z)>=5;
            for (int y=28;y<=31;y++) {
                boolean crenel=Math.max(Math.abs(x),Math.abs(z))==7 && y==28 && (x+z)%2==0;
                put(world,origin.add(x,y,z),tower && (y<31 || (x+z)%2==0) || crenel ? Blocks.DEEPSLATE_BRICKS : Blocks.AIR);
            }
        }
    }

    private static void buildStairFlight(StructureWorldAccess world, BlockPos origin, int floorY, int firstStep) {
        int[][] ring = {{0,-1},{1,-1},{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1}};
        for (int step = 0; step < 7; step++) {
            int index = (firstStep + step) % ring.length;
            int next = (index + 1) % ring.length;
            int dx = ring[next][0] - ring[index][0], dz = ring[next][1] - ring[index][1];
            Direction facing = dx > 0 ? Direction.EAST : dx < 0 ? Direction.WEST
                : dz > 0 ? Direction.SOUTH : Direction.NORTH;
            BlockPos stair = origin.add(ring[index][0], floorY + step + 1, ring[index][1]);
            world.setBlockState(stair, Blocks.POLISHED_DEEPSLATE_STAIRS.getDefaultState()
                .with(StairsBlock.FACING, facing), Block.NOTIFY_LISTENERS);
        }
    }

    private static void grant(ServerPlayerEntity player, String advancement) {
        var entry = player.getServerWorld().getServer().getAdvancementLoader().get(Identifier.of(LycanitesFabric.MOD_ID, "dungeon/" + advancement));
        if (entry != null) player.getAdvancementTracker().grantCriterion(entry, "earned");
    }
}
