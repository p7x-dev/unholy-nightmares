package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import java.util.HashSet;

final class CastleWaves {
    static final int BASE=-52;
    private static final String TAG="lc.keep.";
    private static final String[] GUARDS={"minecraft:zombie","minecraft:cave_spider","minecraft:husk","minecraft:wither_skeleton"};
    private static final String[] WILD={"grue","darkling","cinder","void_aegis"};
    private static final int[][] POSTS={{3,3},{-3,-3},{3,-3},{-3,3},{0,4},{-3,0},{3,0},{0,-3}};

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks()%20!=0) return;
            var world=server.getOverworld();
            if (world.getDifficulty()==Difficulty.PEACEFUL) return;
            var visited=new HashSet<Long>();
            for (var player:world.getPlayers()) {
                if (player.isSpectator() || !player.isAlive()) continue;
                var pos=player.getBlockPos();
                int floor=Math.floorDiv(pos.getY()-BASE,7);
                if (floor<0 || floor>=4) continue;
                var center=new BlockPos((pos.getX()&~15)+8,BASE+7*floor,(pos.getZ()&~15)+8);
                if (Math.abs(pos.getX()-center.getX())>6 || Math.abs(pos.getZ()-center.getZ())>6
                        || !visited.add(center.asLong()) || !world.getBlockState(center.west(5)).isOf(Blocks.REINFORCED_DEEPSLATE)
                        || !world.getBlockState(center.west(5).up()).isOf(Blocks.LODESTONE)) continue;
                advance(world,center,floor,KrakenState.get(server));
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source)->{
            if (!(entity instanceof PathAwareEntity mob) || !(mob.getWorld() instanceof ServerWorld world)) return;
            for (var key:mob.getCommandTags()) {
                if (!key.startsWith(TAG)) continue;
                var state=KrakenState.get(world.getServer());
                var pending=state.data.getCompound(key).getCompound("Pending");
                if (!pending.contains(mob.getUuidAsString())) continue;
                pending.remove(mob.getUuidAsString());
                state.markDirty();
                if (mob instanceof DungeonLord) DungeonLoot.drop(world,mob,source,"bosses/ancient_city");
            }
        });
    }

    static void advance(ServerWorld world,BlockPos center,int floor,KrakenState state) {
        String key=TAG+center.asLong();
        if (floor>0 && !state.data.getCompound(TAG+center.down(7).asLong()).getBoolean("Cleared")) return;
        var room=state.data.getCompound(key);
        if (room.getBoolean("Cleared") || !room.getCompound("Pending").isEmpty()) return;
        int wave=room.getInt("Wave");
        int count=DungeonConfig.ancientCityMobs();
        int waves=count==0?0:2;
        boolean lord=floor==3 && wave==waves;
        if (wave>=waves && !lord) {
            var chest=center.add(3,1,4);
            if (world.isAir(chest)) {
                world.setBlockState(chest,Blocks.CHEST.getDefaultState());
                if (world.getBlockEntity(chest) instanceof ChestBlockEntity box)
                    box.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,KrakenEncounter.id("chests/ancient_city/floor_"+(floor+1))),world.random.nextLong());
            }
            room.putBoolean("Cleared",true);
            state.data.put(key,room);
            state.markDirty();
            for (var p:world.getPlayers()) if (!p.isSpectator() && p.squaredDistanceTo(center.toCenterPos())<16*16) {
                KrakenEncounter.grant(p,"ancient_city_floor_"+(floor+1));
                if (floor==3) KrakenEncounter.grant(p,"ancient_city");
                p.sendMessage(Text.translatable("castle.lycanitesreborn.clear",floor+1),true);
            }
            return;
        }
        var pending=new NbtCompound();
        for (int i=0;i<(lord?1:count);i++) {
            var type=lord ? DungeonLord.Court.ECHO.type : Registries.ENTITY_TYPE.get(
                i<DungeonConfig.ancientCityLycanites() ? KrakenEncounter.id(WILD[(floor+wave)%4]) : Identifier.of(GUARDS[floor]));
            if (!(type.create(world) instanceof PathAwareEntity mob)) continue;
            var post=POSTS[i];
            var safe=DungeonConfig.safeSpawnPosition(world,center.add(post[0],1,post[1]),mob,1);
            if (safe==null) continue;
            mob.initialize(world,world.getLocalDifficulty(safe),SpawnReason.STRUCTURE,null);
            mob.setPersistent();
            mob.addCommandTag(key);
            if (world.spawnEntity(mob)) pending.putBoolean(mob.getUuidAsString(),true);
        }
        if (pending.isEmpty()) return;
        room.put("Pending",pending);
        room.putInt("Wave",wave+1);
        state.data.put(key,room);
        state.markDirty();
        for (var p:world.getPlayers()) if (!p.isSpectator() && p.squaredDistanceTo(center.toCenterPos())<16*16)
            p.sendMessage(Text.translatable("castle.lycanitesreborn.wave",Text.translatable("castle.lycanitesreborn.room_"+floor),wave+1),true);
    }
}
