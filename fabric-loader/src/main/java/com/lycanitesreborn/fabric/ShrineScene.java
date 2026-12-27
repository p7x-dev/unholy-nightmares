package com.lycanitesreborn.fabric;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/** Playback belongs to a single connected player and is never saved mid-scene. */
record ShrineScene(int token) implements CustomPayload {
    static final int LENGTH=240;
    static final Id<ShrineScene> ID=new Id<>(KrakenEncounter.id("shrine_scene"));
    static final PacketCodec<RegistryByteBuf,ShrineScene> CODEC=PacketCodec.tuple(
        PacketCodecs.VAR_INT,ShrineScene::token,ShrineScene::new);

    @Override public Id<ShrineScene> getId() { return ID; }

    private record Playback(int token, int start, long startedAt, BlockPos gate) {}
    private static final Map<UUID,Playback> playing=new HashMap<>();

    static void register() {
        PayloadTypeRegistry.playS2C().register(ID,CODEC);
        PayloadTypeRegistry.playC2S().register(ID,CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID,(packet,ctx) -> finish(ctx.player(),packet.token()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> playing.remove(handler.player.getUuid()));
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            if (world.getRegistryKey()!=net.minecraft.world.World.OVERWORLD || world.getTime()%10!=0) return;
            var state=KrakenState.get(world.getServer());
            if (!state.data.contains(VeilGate.SURFACE)) return;
            for (var player:world.getPlayers()) {
                if (!ServerPlayNetworking.canSend(player,ID)) continue;
                int token=begin(player,state);
                if (token!=0) ServerPlayNetworking.send(player,new ShrineScene(token));
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> playing.entrySet().removeIf(entry -> {
            var p=server.getPlayerManager().getPlayer(entry.getKey());
            var scene=entry.getValue();
            return p==null || !inside(p,scene.gate()) || server.getTicks()-scene.start()>LENGTH+600;
        }));
    }

    private static boolean inside(ServerPlayerEntity p,BlockPos gate) {
        var pos=p.getBlockPos();
        return p.isAlive() && !p.isSpectator() && p.getServerWorld()==p.getServerWorld().getServer().getOverworld()
            && Math.abs(pos.getX()-gate.getX())<=3 && Math.abs(pos.getZ()-gate.getZ())<=3
            && pos.getY()>=gate.getY() && pos.getY()<gate.getY()+5;
    }

    static int begin(ServerPlayerEntity p,KrakenState state) {
        var memory=state.data.getCompound(PalaceTrial.KEY+p.getUuid());
        if (playing.containsKey(p.getUuid()) || !memory.getBoolean("Won") || !memory.containsUuid("Daisy") || memory.getBoolean("Epilogue")
                || !state.data.contains(VeilGate.SURFACE)) return 0;
        var gate=BlockPos.fromLong(state.data.getLong(VeilGate.SURFACE));
        if (!inside(p,gate)) return 0;
        int token=p.getRandom().nextInt(Integer.MAX_VALUE-1)+1;
        playing.put(p.getUuid(),new Playback(token,p.getServerWorld().getServer().getTicks(),net.minecraft.util.Util.getMeasuringTimeMs(),gate));
        KrakenEncounter.grant(p,"dear_god");
        return token;
    }

    static void finish(ServerPlayerEntity p,int token) {
        var scene=playing.get(p.getUuid());
        if (scene==null || scene.token()!=token) return;
        var server=p.getServerWorld().getServer();
        // Under server lag the client can finish twelve seconds before 240 server ticks elapse.
        long elapsed=net.minecraft.util.Util.getMeasuringTimeMs()-scene.startedAt();
        if (!inside(p,scene.gate()) || (server.getTicks()-scene.start()<LENGTH && elapsed<LENGTH*50L)) return;
        playing.remove(p.getUuid());
        var state=KrakenState.get(server);
        var memory=state.data.getCompound(PalaceTrial.KEY+p.getUuid());
        if (!memory.getBoolean("Won") || !memory.containsUuid("Daisy")
                || state.data.getLong(VeilGate.SURFACE)!=scene.gate().asLong()) return;
        KrakenEncounter.grant(p,"best_player");
        memory.putBoolean("Epilogue",true);
        state.markDirty();
    }
}
