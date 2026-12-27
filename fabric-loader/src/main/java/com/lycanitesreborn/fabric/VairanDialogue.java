package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

/** Private dialogue choices for Vairan's palace conversation. */
record VairanDialogue(int mode,String prompt,String choices) implements CustomPayload {
    static final Id<VairanDialogue> ID=new Id<>(KrakenEncounter.id("vairan_dialogue"));
    static final PacketCodec<RegistryByteBuf,VairanDialogue> CODEC=PacketCodec.tuple(
        PacketCodecs.VAR_INT,VairanDialogue::mode,PacketCodecs.STRING,VairanDialogue::prompt,
        PacketCodecs.STRING,VairanDialogue::choices,VairanDialogue::new);

    @Override public Id<VairanDialogue> getId(){return ID;}

    static void registerServer(){
        PayloadTypeRegistry.playS2C().register(ID,CODEC);
        PayloadTypeRegistry.playC2S().register(ID,CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID,(packet,context)->{
            if(packet.mode()!=1 || packet.choices().length()>32) return;
            context.server().execute(()->PalaceTrial.act(context.player(),packet.choices()));
        });
    }

    static void open(ServerPlayerEntity player,String prompt,String... choices){
        if(ServerPlayNetworking.canSend(player,ID))
            ServerPlayNetworking.send(player,new VairanDialogue(0,prompt,String.join(";",choices)));
        else {
            PalaceTrial.say(player,prompt);
            for(String choice:choices) PalaceTrial.button(player,choice);
        }
    }
}
