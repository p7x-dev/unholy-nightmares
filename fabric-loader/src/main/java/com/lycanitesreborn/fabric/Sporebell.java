package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

final class Sporebell extends CreatureCatalog.Ground {
    private long ripeAt;

    Sporebell(EntityType<? extends Sporebell> type, World world) { super(type, world); }

    static void register(EntityType<Sporebell> type) {
        TagKey<Biome> fields = TagKey.of(RegistryKeys.BIOME, Identifier.of(LycanitesFabric.MOD_ID, "sporebell_fields"));
        SpawnRestriction.register(type, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
            (entity, world, reason, pos, random) -> world.getBlockState(pos.down()).isOf(Blocks.MYCELIUM));
        BiomeModifications.addSpawn(BiomeSelectors.tag(fields), SpawnGroup.CREATURE, type, 4, 2, 3);
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        var stack = player.getStackInHand(hand);
        var world = getWorld();
        if (!stack.isOf(Items.BONE_MEAL) || !world.getBlockState(getBlockPos().down()).isOf(Blocks.MYCELIUM))
            return super.interactMob(player, hand);
        if (world instanceof ServerWorld server) {
            if (world.getTime() < ripeAt) return ActionResult.FAIL;
            ripeAt = world.getTime() + 600;
            stack.decrementUnlessCreative(1, player);
            dropItem(random.nextBoolean() ? Items.RED_MUSHROOM : Items.BROWN_MUSHROOM);
            server.spawnParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY()+.65, getZ(), 12, .4, .2, .4, .01);
            playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, .8f, 1.4f);
        }
        return ActionResult.success(world.isClient);
    }

    @Override public void writeCustomDataToNbt(NbtCompound data) {
        super.writeCustomDataToNbt(data);
        data.putLong("RipeAt", ripeAt);
    }

    @Override public void readCustomDataFromNbt(NbtCompound data) {
        super.readCustomDataFromNbt(data);
        ripeAt = data.getLong("RipeAt");
    }
}
