package com.lycanitesreborn.fabric;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.util.math.Direction;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;

final class KrakenDungeon {
    static final BlockPos CHEST = new BlockPos(0, 65, 50);
    static final BlockPos EXIT = new BlockPos(0, 65, -4);
    static final int VERSION = 5;

    static void generate(ServerWorld world, boolean replaceOld) {
        var pos = new BlockPos.Mutable();
        for (int z = KrakenLayout.START; z <= KrakenLayout.END; z++) {
            for (int x = -KrakenLayout.WIDTH; x <= KrakenLayout.WIDTH; x++) {
                for (int h = KrakenLayout.LOW; h <= KrakenLayout.HIGH; h++) {
                    var cell = KrakenLayout.cell(x,h,z);
                    pos.set(x,64+h,z);
                    Block block = switch (cell) {
                        case VOID, AIR -> Blocks.AIR;
                        case WATER -> Blocks.WATER;
                        case MUSCLE -> Blocks.NETHER_WART_BLOCK;
                        case TENDON -> Blocks.CRIMSON_HYPHAE;
                        case RIB -> Blocks.BONE_BLOCK;
                        case FLOOR -> Blocks.POLISHED_BLACKSTONE;
                        case BEDROCK -> Blocks.BEDROCK;
                        case VEIN -> Blocks.RED_NETHER_BRICKS;
                        case LAMP -> Blocks.SHROOMLIGHT;
                    };
                    if (block == Blocks.AIR && (!replaceOld || h < 0 || h > 26 || Math.abs(x)>21 || z < -6 || z > 62)) continue;
                    world.setBlockState(pos, block.getDefaultState(), Block.NOTIFY_LISTENERS);
                }
            }
        }
        world.setBlockState(EXIT, Blocks.SEA_LANTERN.getDefaultState());
        world.setBlockState(CHEST, Blocks.CHEST.getDefaultState());
        // Build from the bottom up. Each ceiling doubles as the next arena floor.
        for (int room = 2; room >= 0; room--) buildDeck(world, room);
    }

    static boolean heartUnlocked(NbtCompound state) {
        return state.getInt("ClearedDecks") == 3;
    }

    static int floor(int room) { return 83 - room * 7; }

    static BlockPos reward(int room) {
        return new BlockPos(room == 1 ? 6 : -6, floor(room)+1, room == 1 ? 12 : 31);
    }

    static BlockPos descent(int room, int step) {
        int z = room == 1 ? 18 - step : 25 + step;
        return new BlockPos(room == 1 ? -7 : 6, floor(room)-step, z);
    }

    private static void buildDeck(ServerWorld world, int room) {
        int y = floor(room);
        Block paving = switch (room) {
            case 0 -> Blocks.POLISHED_BLACKSTONE_BRICKS;
            case 1 -> Blocks.DARK_PRISMARINE;
            default -> Blocks.RED_NETHER_BRICKS;
        };
        for (int x = -10; x <= 10; x++) for (int z = 8; z <= 35; z++) {
            boolean wall = Math.abs(x) == 10 || z == 8 || z == 35;
            boolean rib = z % 6 == 0;
            for (int h = 0; h <= 7; h++) {
                Block block = Blocks.AIR;
                if (h == 0) {
                    block = Math.abs(x)==3 ? Blocks.CRIMSON_HYPHAE : paving;
                    if (room==1 && Math.abs(x)==4 && z>=18 && z<=24) block = Blocks.SEA_LANTERN;
                    if (Math.abs(x)==3 && rib) block = Blocks.SHROOMLIGHT;
                } else if (wall || h == 7) {
                    block = rib || x % 6 == 0 ? Blocks.BONE_BLOCK : Blocks.NETHER_WART_BLOCK;
                    if (h == 3 && (rib || x % 6 == 0)) block = Blocks.SHROOMLIGHT;
                } else if (rib && Math.abs(x) >= 10-h/2) {
                    block = Blocks.BONE_BLOCK;
                } else if (room == 0 && Math.abs(x)==5 && (z==16 || z==26) && h<=3) {
                    block = h==3 ? Blocks.SHROOMLIGHT : Blocks.BONE_BLOCK;
                } else if (room == 1 && h<=3 && Math.abs(x)==5 && (z==18 || z==24)) {
                    block = h==3 ? Blocks.SEA_LANTERN : Blocks.PRISMARINE_BRICKS;
                } else if (room == 2 && h<=2 && Math.abs(x)==5 && (z==15 || z==24)) {
                    block = h==2 ? Blocks.SHROOMLIGHT : Blocks.CRIMSON_HYPHAE;
                }
                world.setBlockState(new BlockPos(x,y+h,z),block.getDefaultState(),Block.NOTIFY_LISTENERS);
            }
        }
        // A lit seam marks the sealed stairwell. No through-shafts between decks.
        for (int i=0; i<2; i++) for (int step=0; step<3; step++)
            world.setBlockState(descent(room,step).east(i).up(step),Blocks.MAGMA_BLOCK.getDefaultState(),Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(0,y+1,9),Blocks.SEA_LANTERN.getDefaultState());
    }

    static boolean exitAt(BlockPos pos) {
        if (pos.equals(EXIT)) return true;
        for (int r=0; r<3; r++) if (pos.equals(new BlockPos(0,floor(r)+1,9))) return true;
        return false;
    }

    static void unlock(ServerWorld world, int room) {
        int rise = room == 2 ? 5 : 7;
        var facing = room == 1 ? Direction.SOUTH : Direction.NORTH;
        for (int i=0; i<2; i++) {
            for (int step=0; step<rise; step++) {
                var pos = descent(room,step).east(i);
                for (int h=1; h<=3; h++) world.setBlockState(pos.up(h),Blocks.AIR.getDefaultState());
                world.setBlockState(pos,Blocks.BLACKSTONE_STAIRS.getDefaultState().with(StairsBlock.FACING,facing));
            }
            if (room==2) {
                // Carve a dry landing in the side of the final gallery.
                for (int z=30; z<=35; z++) {
                    var pos = new BlockPos(6+i,64,z);
                    world.setBlockState(pos,Blocks.POLISHED_BLACKSTONE.getDefaultState());
                    for (int h=1; h<=3; h++) world.setBlockState(pos.up(h),Blocks.AIR.getDefaultState());
                }
            }
        }
        placeLootChest(world,reward(room),new String[]{"level_one","level_two","level_three"}[room]);
        world.playSound(null,descent(room,0),SoundEvents.BLOCK_END_PORTAL_FRAME_FILL,SoundCategory.BLOCKS,1,.65f);
    }

    private static void placeLootChest(ServerWorld world, BlockPos pos, String table) {
        world.setBlockState(pos, Blocks.CHEST.getDefaultState(), Block.NOTIFY_LISTENERS);
        if (world.getBlockEntity(pos) instanceof net.minecraft.block.entity.ChestBlockEntity chest)
            chest.setLootTable(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.LOOT_TABLE,
                Identifier.of("lycanitesreborn", "chests/kraken/"+table)), world.random.nextLong());
    }

    static void pulse(ServerWorld world, boolean fighting) {
        int period = fighting ? 24 : 48;
        int phase = world.getServer().getTicks() % period;
        if (phase == 0 || phase == 8) {
            for (var player : world.getPlayers()) {
                player.playSoundToPlayer(SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT,
                    phase == 0 ? .55f : .28f, fighting ? 1.15f : .8f);
            }
        }
        // A pair of luminous pulses follows the two dry paths into the arena.
        int z = 8 + phase * 28 / period;
        int side = Math.min(13, 3 + Math.min(z-8, 34-z));
        for (int sign : new int[]{-1,1}) {
            world.spawnParticles(ParticleTypes.CRIMSON_SPORE, .5+sign*side,65.3,z+.5,12,.5,.4,.7,.01);
            world.spawnParticles(ParticleTypes.END_ROD, .5+sign*side,65.2,z+.5,3,.32,.1,.4,.01);
        }
    }

    static void waves(ServerWorld world, KrakenState encounter) {
        var state = encounter.data;
        int room = state.getInt("ClearedDecks");
        if (room >= 3 || state.containsUuid("Heart") || state.getBoolean("Defeated")) return;
        int levelY = floor(room)+1;
        if (world.getPlayers().stream().noneMatch(p -> p.isAlive() && !p.isSpectator()
                && state.contains("Inside."+p.getUuid()) && p.getY() >= levelY-1 && p.getY() < levelY+6
                && Math.abs(p.getX()) < 10 && p.getZ() >= 9 && p.getZ() < 35)) return;
        if (state.containsUuid("DeckBoss")) {
            if (world.getEntity(state.getUuid("DeckBoss")) != null) {
                encounter.missingBossTicks = 0;
                return;
            }
            // Give saved entities time to load before recovering a removed boss.
            if ((encounter.missingBossTicks += 4) < 200) return;
            state.remove("DeckBoss");
        }
        encounter.missingBossTicks = 0;
        int z = room == 1 ? 16 : 23;
        String key = "KrakenWave" + room;
        String[] mobs = switch (room) {
            case 0 -> new String[]{"lycanitesreborn:grue", "minecraft:drowned", "lycanitesreborn:cinder", "minecraft:zombie"};
            case 1 -> new String[]{"lycanitesreborn:aspid", "minecraft:spider", "lycanitesreborn:chupacabra", "minecraft:drowned"};
            default -> new String[]{"lycanitesreborn:wraith", "minecraft:skeleton", "lycanitesreborn:reaver", "minecraft:drowned"};
        };
        var lycanites = java.util.Arrays.stream(mobs).filter(name -> name.startsWith("lycanitesreborn:")).toArray(String[]::new);
        var vanilla = java.util.Arrays.stream(mobs).filter(name -> name.startsWith("minecraft:")).toArray(String[]::new);
        int population = DungeonConfig.krakenMobs();
        int modded = Math.min(population, DungeonConfig.krakenLycanites());
        String[] bosses = {"ettin", "behemophet", "apollyon"};
        String[] bossNames = {"Deckbreaker Ettin", "Pressure Warden Behemophet", "Abyssal Apollyon"};
        boolean bossSpawned = spawnBoss(world, state, bosses[room], bossNames[room], room + 1,
            0.5, levelY, z + 3.5);
        if (!bossSpawned) return;
        var type=switch(room) {
            case 0 -> StoryCutscene.Type.ETTIN_BOSS;
            case 1 -> StoryCutscene.Type.BEHEMOPHET_BOSS;
            default -> StoryCutscene.Type.APOLLYON_BOSS;
        };
        var entity=world.getEntity(state.getUuid("DeckBoss"));
        if(entity instanceof net.minecraft.entity.mob.MobEntity boss) for(var player:world.getPlayers())
            if(player.isAlive() && !player.isSpectator() && state.contains("Inside."+player.getUuid())
                    && player.squaredDistanceTo(boss)<48*48) StoryCutscene.start(player,type,boss);
        encounter.markDirty();
        if (state.getBoolean(key)) return;
        var center = new net.minecraft.util.math.BlockPos(0, levelY, z + 2);
        for (int i = 0; i < population; i++) {
            String[] pool = i < modded ? lycanites : vanilla;
            if (pool.length == 0) continue;
            var pos = DungeonConfig.spawnPoint(world.random, center, i);
            spawn(world, pool[world.random.nextInt(pool.length)], pos.getX(), pos.getY(), pos.getZ());
        }
        state.putBoolean(key,true);
    }

    private static boolean spawnBoss(ServerWorld world, NbtCompound state, String name, String title, int floor,
                                     double x, double y, double z) {
        var type = Registries.ENTITY_TYPE.getOrEmpty(entityId(name)).orElse(null);
        if (type == null) return false;
        var mob = type.create(world);
        if (!(mob instanceof PathAwareEntity boss)) return false;
        var pos = DungeonConfig.safeSpawnPosition(world, BlockPos.ofFloored(x, y, z), boss, 4);
        if (pos == null) return false;
        boss.refreshPositionAndAngles(pos.getX() + .5, pos.getY(), pos.getZ() + .5,
            world.random.nextFloat() * 360, 0);
        boss.initialize(world, world.getLocalDifficulty(pos), net.minecraft.entity.SpawnReason.EVENT, null);
        boss.setPersistent();
        boss.addCommandTag("lc.kraken.boss." + floor);
        var health = boss.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        if (health != null) {
            double max = Math.min(512, Math.max(80, health.getBaseValue() * 3));
            health.setBaseValue(max);
            boss.setHealth((float) max);
        }
        var damage = boss.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        if (damage != null) damage.setBaseValue(Math.max(8, damage.getBaseValue() * 1.8));
        boss.setCustomName(Text.literal(title));
        boss.setCustomNameVisible(true);
        if (!world.spawnEntity(boss)) return false;
        state.putUuid("DeckBoss",boss.getUuid());
        return true;
    }

    private static Identifier entityId(String name) {
        return name.indexOf(':') >= 0 ? Identifier.of(name) : Identifier.of("lycanitesreborn", name);
    }

    private static boolean spawn(ServerWorld world, String name, double x, double y, double z) {
        var type = Registries.ENTITY_TYPE.getOrEmpty(entityId(name)).orElse(null);
        if (type == null) return false;
        var mob=type.create(world);
        if (!(mob instanceof PathAwareEntity creature)) return false;
        var wanted = BlockPos.ofFloored(x, y, z);
        var pos = DungeonConfig.safeSpawnPosition(world, wanted, creature, 3);
        if (pos == null) return false;
        creature.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,world.random.nextFloat()*360,0);
        creature.setPersistent();
        creature.initialize(world,world.getLocalDifficulty(creature.getBlockPos()), net.minecraft.entity.SpawnReason.EVENT,null);
        return world.spawnEntity(creature);
    }
}
