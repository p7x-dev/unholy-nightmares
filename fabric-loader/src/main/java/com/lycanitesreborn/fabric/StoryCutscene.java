package com.lycanitesreborn.fabric;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameRules;

/** Private story scenes; progress is committed only after the client finishes playback. */
record StoryCutscene(int token, int scene, int targetEntityId, boolean skip) implements CustomPayload {
    enum Type { OPENING, KRAKEN, INFERNAL, END, FINAL, VAIRAN, DREAM, BELLKEEPER, HEART,
        ASH_BOSS, THORN_BOSS, FROST_BOSS, ECHO_BOSS, ETTIN_BOSS, BEHEMOPHET_BOSS, APOLLYON_BOSS, DUNGEON_BOSS }
    private record Playback(int token, Type type, int startedAt, long startedMs, net.minecraft.entity.mob.MobEntity boss,
                            int targetEntityId,String seenKey) {}
    private static final Map<UUID,Playback> PLAYING=new HashMap<>();
    private static final Map<UUID,Type> QUEUED=new HashMap<>();
    static final Id<StoryCutscene> ID=new Id<>(KrakenEncounter.id("story_cutscene"));
    static final PacketCodec<RegistryByteBuf,StoryCutscene> CODEC=PacketCodec.tuple(
        PacketCodecs.VAR_INT,StoryCutscene::token,PacketCodecs.VAR_INT,StoryCutscene::scene,
        PacketCodecs.VAR_INT,StoryCutscene::targetEntityId,PacketCodecs.BOOL,StoryCutscene::skip,StoryCutscene::new);
    static final GameRules.Key<GameRules.BooleanRule> ENABLED=GameRuleRegistry.register("unholyStoryCutscenes",
        GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));

    @Override public Id<StoryCutscene> getId() { return ID; }

    static void register() {
        PayloadTypeRegistry.playS2C().register(ID,CODEC);
        PayloadTypeRegistry.playC2S().register(ID,CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID,(packet,context) ->
            finish(context.player(),packet.token(),packet.skip()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> cancel(handler.player.getUuid()));
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server) -> {
            var player=handler.getPlayer();
            var state=KrakenState.get(server);
            var finale=state.data.getCompound(PalaceTrial.KEY+player.getUuid());
            if (finale.getBoolean("Won") && !finale.getBoolean("FinalSceneSeen")) {
                start(player,Type.FINAL,null);
            } else {
                var memory=VairanMemory.get(state,player.getUuid());
                if (!memory.getBoolean("OpeningSceneSeen")) start(player,Type.OPENING,null);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if(server.getTicks()%20==0) for(var world:server.getWorlds()) for(var player:world.getPlayers()) {
                if(player.isSpectator() || !player.isAlive()) continue;
                var playerMemory=VairanMemory.get(KrakenState.get(server),player.getUuid());
                var boss=world.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class,
                    player.getBoundingBox().expand(48),entity->entity.isAlive() && !(entity instanceof DungeonLord)
                        && !playerMemory.getBoolean("BossScene."+entity.getUuidAsString()) && entity.getCommandTags().stream()
                        .anyMatch(tag->tag.equals("lc.random.boss") || tag.startsWith("lc.random.miniboss.")
                            || tag.startsWith("lc.city.boss."))).stream()
                    .min(java.util.Comparator.comparingDouble(entity->entity.squaredDistanceTo(player))).orElse(null);
                if(boss!=null) start(player,Type.DUNGEON_BOSS,boss);
            }
            var it=PLAYING.entrySet().iterator();
            while (it.hasNext()) {
                var entry=it.next();
                var playback=entry.getValue();
                int elapsed=server.getTicks()-playback.startedAt();
                var player=server.getPlayerManager().getPlayer(entry.getKey());
                if(player!=null && (elapsed==56 || elapsed==140)) playBossBeat(player,playback,elapsed==56);
                if (server.getPlayerManager().getPlayer(entry.getKey())!=null
                        && elapsed<=duration(playback.type())+600) continue;
                resume(playback);
                it.remove();
                if (player!=null) {
                    var state=KrakenState.get(server);
                    complete(player,playback.type(),VairanMemory.get(state,player.getUuid()),state,playback.seenKey());
                    startQueued(player);
                }
            }
        });
    }

    static boolean start(ServerPlayerEntity player,Type type,net.minecraft.entity.mob.MobEntity boss) {
        var state=KrakenState.get(player.getServer());
        var memory=VairanMemory.get(state,player.getUuid());
        String seenKey=switch (type) {
            case OPENING -> "OpeningSceneSeen";
            case KRAKEN -> "KrakenSceneSeen";
            case INFERNAL -> "InfernalSceneSeen";
            case END -> "EndSceneSeen";
            case FINAL -> "FinalSceneSeen";
            case VAIRAN -> "VairanMeetingSceneSeen";
            case DREAM -> "DreamCutsceneDone";
            case BELLKEEPER -> "BellkeeperSceneSeen";
            case HEART -> "KrakenHeartSceneSeen";
            case ASH_BOSS -> "AshBossSceneSeen";
            case THORN_BOSS -> "ThornBossSceneSeen";
            case FROST_BOSS -> "FrostBossSceneSeen";
            case ECHO_BOSS -> "EchoBossSceneSeen";
            case ETTIN_BOSS -> "EttinBossSceneSeen";
            case BEHEMOPHET_BOSS -> "BehemophetBossSceneSeen";
            case APOLLYON_BOSS -> "ApollyonBossSceneSeen";
            case DUNGEON_BOSS -> "BossScene."+(boss==null?"none":boss.getUuidAsString());
        };
        if (type==Type.FINAL) {
            var finale=state.data.getCompound(PalaceTrial.KEY+player.getUuid());
            if (finale.getBoolean(seenKey)) return false;
        } else if (type!=Type.DREAM && memory.getBoolean(seenKey)) return false;
        if (!VairanConfig.cutscenesEnabled || !player.getServerWorld().getGameRules().getBoolean(ENABLED)
                || !ServerPlayNetworking.canSend(player,ID)) {
            complete(player,type,memory,state,seenKey);
            return false;
        }
        var current=PLAYING.get(player.getUuid());
        if (current!=null) {
            if (type==Type.VAIRAN) {
                QUEUED.put(player.getUuid(),type);
                return true;
            }
            return false;
        }
        int token=player.getRandom().nextInt(Integer.MAX_VALUE-1)+1;
        int targetId=boss==null?-1:boss.getId();
        if ((type==Type.KRAKEN || type==Type.BELLKEEPER || type==Type.HEART) && player.getWorld() instanceof net.minecraft.server.world.ServerWorld world) {
            if (type==Type.KRAKEN) {
                var targets=world.getEntitiesByClass(KrakenEntity.class,player.getBoundingBox().expand(48),entity->entity.isAlive());
                if (!targets.isEmpty()) targetId=targets.stream()
                    .min(java.util.Comparator.comparingDouble(entity->entity.squaredDistanceTo(player))).orElseThrow().getId();
            } else if (type==Type.BELLKEEPER) {
                var targets=world.getEntitiesByClass(Bellkeeper.class,player.getBoundingBox().expand(48),entity->entity.isAlive());
                if (!targets.isEmpty()) targetId=targets.stream()
                    .min(java.util.Comparator.comparingDouble(entity->entity.squaredDistanceTo(player))).orElseThrow().getId();
            } else {
                var targets=world.getEntitiesByClass(KrakenHeart.class,player.getBoundingBox().expand(48),entity->entity.isAlive());
                if (!targets.isEmpty()) targetId=targets.stream()
                    .min(java.util.Comparator.comparingDouble(entity->entity.squaredDistanceTo(player))).orElseThrow().getId();
            }
        }
        if (type==Type.KRAKEN && targetId<0 && player.getWorld() instanceof net.minecraft.server.world.ServerWorld world) {
            var krakens=world.getEntitiesByClass(KrakenEntity.class,player.getBoundingBox().expand(48),entity->entity.isAlive());
            if (!krakens.isEmpty()) targetId=krakens.stream()
                .min(java.util.Comparator.comparingDouble(entity->entity.squaredDistanceTo(player))).orElseThrow().getId();
        }
        var target=targetId<0?null:player.getServerWorld().getEntityById(targetId);
        var controlled=boss!=null?boss:target instanceof net.minecraft.entity.mob.MobEntity mob?mob:null;
        if(controlled!=null) controlled.setAiDisabled(true);
        PLAYING.put(player.getUuid(),new Playback(token,type,player.getServer().getTicks(),
            net.minecraft.util.Util.getMeasuringTimeMs(),controlled,targetId,seenKey));
        playIntro(player,type);
        ServerPlayNetworking.send(player,new StoryCutscene(token,type.ordinal(),targetId,false));
        return true;
    }

    private static int duration(Type type) {
        return type==Type.FINAL?240:type==Type.KRAKEN || type==Type.VAIRAN || type==Type.BELLKEEPER || type==Type.HEART
            || type.ordinal()>=Type.ASH_BOSS.ordinal()?200:type==Type.DREAM?220:160;
    }

    static Type forCourt(DungeonLord.Court court) {
        return switch(court) {
            case ASH -> Type.ASH_BOSS;
            case THORN -> Type.THORN_BOSS;
            case FROST -> Type.FROST_BOSS;
            case ECHO -> Type.ECHO_BOSS;
            case INFERNAL -> Type.INFERNAL;
            case END -> Type.END;
        };
    }

    private static void finish(ServerPlayerEntity player,int token,boolean skip) {
        var playback=PLAYING.get(player.getUuid());
        if (playback==null || playback.token()!=token) return;
        long elapsed=net.minecraft.util.Util.getMeasuringTimeMs()-playback.startedMs();
        if (!skip && player.getServer().getTicks()-playback.startedAt()<duration(playback.type())
                && elapsed<duration(playback.type())*50L) return;
        PLAYING.remove(player.getUuid());
        resume(playback);
        var state=KrakenState.get(player.getServer());
        complete(player,playback.type(),VairanMemory.get(state,player.getUuid()),state,playback.seenKey());
        startQueued(player);
    }

    private static void complete(ServerPlayerEntity player,Type type,net.minecraft.nbt.NbtCompound memory,KrakenState state,String seenKey) {
        switch (type) {
            case OPENING -> {
                memory.putBoolean("OpeningSceneSeen",true);
                VairanMemory.record(player,"cutscene","opening");
            }
            case KRAKEN -> {
                memory.putBoolean("KrakenSceneSeen",true);
                VairanMemory.record(player,"cutscene","kraken_emergence");
            }
            case INFERNAL -> {
                memory.putBoolean("InfernalSceneSeen",true);
                VairanMemory.record(player,"cutscene","infernal_boss");
            }
            case END -> {
                memory.putBoolean("EndSceneSeen",true);
                VairanMemory.record(player,"cutscene","end_boss");
            }
            case FINAL -> {
                var finale=state.data.getCompound(PalaceTrial.KEY+player.getUuid());
                if (!finale.getBoolean("Won")) return;
                finale.putBoolean("FinalSceneSeen",true);
                player.sendMessage(net.minecraft.text.Text.translatable("trial.lycanitesreborn.final_line"),false);
                KrakenEncounter.grant(player,"in_the_end");
            }
            case VAIRAN -> {
                memory.putBoolean("VairanMeetingSceneSeen",true);
                VairanMemory.record(player,"cutscene","vairan_first_meeting");
            }
            case DREAM -> {
                memory.putBoolean("DreamCutsceneDone",true);
                memory.putLong("DreamStarted",player.getServerWorld().getTime());
            }
            case BELLKEEPER -> {
                memory.putBoolean("BellkeeperSceneSeen",true);
                VairanMemory.record(player,"cutscene","bellkeeper_first_meeting");
            }
            case HEART -> {
                memory.putBoolean("KrakenHeartSceneSeen",true);
                VairanMemory.record(player,"cutscene","kraken_heart_revealed");
            }
            case ASH_BOSS,THORN_BOSS,FROST_BOSS,ECHO_BOSS,ETTIN_BOSS,BEHEMOPHET_BOSS,APOLLYON_BOSS -> {
                memory.putBoolean(seenKey,true);
                VairanMemory.record(player,"cutscene",type.name().toLowerCase(java.util.Locale.ROOT));
            }
            case DUNGEON_BOSS -> {
                memory.putBoolean(seenKey,true);
                VairanMemory.record(player,"cutscene","procedural_boss");
            }
        }
        state.markDirty();
        if (type==Type.VAIRAN) PalaceTrial.prompt(player,state.data.getCompound(PalaceTrial.KEY+player.getUuid()));
    }

    private static void cancel(UUID player) {
        QUEUED.remove(player);
        var playback=PLAYING.remove(player);
        if (playback!=null) resume(playback);
    }

    private static void startQueued(ServerPlayerEntity player) {
        Type type=QUEUED.remove(player.getUuid());
        if (type!=null) start(player,type,null);
    }

    private static void resume(Playback playback) {
        if (playback.boss()!=null && playback.boss().isAlive()) playback.boss().setAiDisabled(false);
    }

    private static void playIntro(ServerPlayerEntity player,Type type) {
        if(!(player.getWorld() instanceof net.minecraft.server.world.ServerWorld world)) return;
        world.playSound(null,player.getX(),player.getY(),player.getZ(),net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
            net.minecraft.sound.SoundCategory.HOSTILE,.75f,.55f);
        world.spawnParticles(player,net.minecraft.particle.ParticleTypes.SMOKE,false,player.getX(),player.getY()+1,
            player.getZ(),10,.35,.55,.35,.01);
    }

    private static void playBossBeat(ServerPlayerEntity player,Playback playback,boolean reveal) {
        if(!(player.getWorld() instanceof net.minecraft.server.world.ServerWorld world)) return;
        var target=world.getEntityById(playback.targetEntityId());
        if(target==null || !target.isAlive()) target=player;
        var type=playback.type();
        var sound=switch(type) {
            case KRAKEN,HEART,BEHEMOPHET_BOSS,APOLLYON_BOSS -> net.minecraft.sound.SoundEvents.ENTITY_WARDEN_SONIC_CHARGE;
            case INFERNAL,ASH_BOSS -> net.minecraft.sound.SoundEvents.ENTITY_BLAZE_AMBIENT;
            case BELLKEEPER,ECHO_BOSS -> net.minecraft.sound.SoundEvents.BLOCK_BELL_USE;
            default -> net.minecraft.sound.SoundEvents.ENTITY_WARDEN_HEARTBEAT;
        };
        world.playSound(null,target.getX(),target.getY(),target.getZ(),sound,net.minecraft.sound.SoundCategory.HOSTILE,
            reveal?1.05f:.7f,reveal?.65f:.85f);
        var particle=switch(type) {
            case KRAKEN,HEART,BEHEMOPHET_BOSS,APOLLYON_BOSS -> net.minecraft.particle.ParticleTypes.BUBBLE;
            case INFERNAL,ASH_BOSS -> net.minecraft.particle.ParticleTypes.FLAME;
            case THORN_BOSS -> net.minecraft.particle.ParticleTypes.SPORE_BLOSSOM_AIR;
            case FROST_BOSS -> net.minecraft.particle.ParticleTypes.SNOWFLAKE;
            case ECHO_BOSS,BELLKEEPER -> net.minecraft.particle.ParticleTypes.SOUL;
            default -> net.minecraft.particle.ParticleTypes.END_ROD;
        };
        world.spawnParticles(player,particle,false,target.getX(),target.getBodyY(.58),target.getZ(),
            reveal?34:18,.8,1.0,.8,reveal?.055:.025);
    }
}
