package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

record HourkeeperView(BlockPos center, boolean rewind, boolean hidden) implements CustomPayload {
    static final Id<HourkeeperView> ID = new Id<>(KrakenEncounter.id("hourkeeper"));
    static final PacketCodec<RegistryByteBuf,HourkeeperView> CODEC = PacketCodec.tuple(
        BlockPos.PACKET_CODEC, HourkeeperView::center, PacketCodecs.BOOL, HourkeeperView::rewind,
        PacketCodecs.BOOL, HourkeeperView::hidden, HourkeeperView::new);

    @Override public Id<HourkeeperView> getId() { return ID; }

    static void send(ServerPlayerEntity player, BlockPos center, boolean rewind, boolean hidden) {
        if (ServerPlayNetworking.canSend(player,ID))
            ServerPlayNetworking.send(player,new HourkeeperView(center,rewind,hidden));
    }
}
