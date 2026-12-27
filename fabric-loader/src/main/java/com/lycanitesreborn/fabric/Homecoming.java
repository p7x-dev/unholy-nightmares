package com.lycanitesreborn.fabric;

import net.minecraft.block.BedBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

final class Homecoming {
    static void tick(ServerPlayerEntity player, KrakenState state) {
        var world=player.getServerWorld();
        if (!player.isAlive() || player.isSpectator()) return;
        var memory=state.data.getCompound(PalaceTrial.KEY+player.getUuid());
        if (!memory.getBoolean("Won")) return;
        if (memory.containsUuid("Daisy")) {
            if (player.isSleeping() && !memory.contains("SleptAt")) {
                memory.putLong("SleptAt",world.getTimeOfDay()/24000);
                state.markDirty();
            } else if (!player.isSleeping() && memory.contains("SleptAt")) {
                if (world.getTimeOfDay()/24000>memory.getLong("SleptAt")) {
                    KrakenEncounter.grant(player,"new_beginning");
                }
                memory.remove("SleptAt");
                state.markDirty();
            }
            for (var level : world.getServer().getWorlds()) {
                var dog=level.getEntity(memory.getUuid("Daisy"));
                if (dog==null) continue;
                long pos=dog.getBlockPos().asLong();
                String dimension=level.getRegistryKey().getValue().toString();
                if (pos!=memory.getLong("DaisyPos") || !dimension.equals(memory.getString("DaisyWorld"))) {
                    memory.putLong("DaisyPos",pos);
                    memory.putString("DaisyWorld",dimension);
                    state.markDirty();
                }
                break;
            }
            return;
        }
        if (world.getRegistryKey()!=World.OVERWORLD) return;
        var bed=player.getSpawnPointPosition();
        boolean home=bed!=null && player.getSpawnPointDimension()==World.OVERWORLD;
        if (home) {
            // Wait for the player to load home instead of forcing a distant chunk.
            if (!world.isChunkLoaded(bed)) return;
            home=world.getBlockState(bed).getBlock() instanceof BedBlock;
        }
        var center=home ? bed : player.getBlockPos();
        var dog=EntityType.WOLF.create(world);
        if (dog==null) return;
        for (int attempt=0;attempt<(home?4:7);attempt++) {
            int radius=home ? 1+attempt : 9-attempt;
            for (var candidate:BlockPos.iterateOutwards(center,radius,3,radius)) {
                if (Math.max(Math.abs(candidate.getX()-center.getX()),Math.abs(candidate.getZ()-center.getZ()))!=radius
                        || !world.getWorldBorder().contains(candidate) || !world.isChunkLoaded(candidate)
                        || !world.isAir(candidate) || !world.isAir(candidate.up())) continue;
                var floor=candidate.down();
                var block=world.getBlockState(floor);
                if (!block.isSideSolidFullSquare(world,floor,Direction.UP)
                        || !block.isSolidBlock(world,floor) || block.isOf(net.minecraft.block.Blocks.MAGMA_BLOCK)) continue;
                dog.refreshPositionAndAngles(candidate.getX()+.5,candidate.getY(),candidate.getZ()+.5,0,0);
                if (!world.isSpaceEmpty(dog)) continue;
                dog.setOwner(player);
                dog.setSitting(false);
                dog.setCustomName(Text.translatable("story.lycanitesreborn.daisy"));
                dog.setPersistent();
                if (!world.spawnEntity(dog)) return;
                memory.putUuid("Daisy",dog.getUuid());
                memory.putLong("DaisyPos",dog.getBlockPos().asLong());
                memory.putString("DaisyWorld",world.getRegistryKey().getValue().toString());
                player.giveItemStack(LycanitesFabric.CLOSED_VESSEL.getDefaultStack());
                state.markDirty();
                if (!home) dog.getNavigation().startMovingTo(player,1.1);
                KrakenEncounter.grant(player,"clossed_vexel");
                player.sendMessage(Text.translatable("story.lycanitesreborn.shrine_hint"),false);
                return;
            }
        }
    }
}
