package com.lycanitesreborn.fabric;

import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.village.VillagerProfession;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

/** Private, harmless monologues triggered by sleep after the first visit to Vairan's realm. */
final class VairanDreams {
    static final RegistryKey<World> DREAM=RegistryKey.of(RegistryKeys.WORLD,KrakenEncounter.id("quiet_dream"));
    static final GameRules.Key<GameRules.BooleanRule> DREAMS=GameRuleRegistry.register("unholyVairanDreams",
        GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    static final GameRules.Key<GameRules.BooleanRule> MESSAGES=GameRuleRegistry.register("unholyVairanMessages",
        GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    private static final String STATE="DreamState";

    static void register() {
        EntitySleepEvents.START_SLEEPING.register((entity,bed) -> {
            if (!(entity instanceof ServerPlayerEntity player) || player.getServerWorld().getRegistryKey()!=World.OVERWORLD) return;
            var state=KrakenState.get(player.getServer());
            var memory=VairanMemory.get(state,player.getUuid());
            var trial=state.data.getCompound(PalaceTrial.KEY+player.getUuid());
            if (!VairanConfig.nightmaresEnabled || !player.getServerWorld().getGameRules().getBoolean(DREAMS)
                    || !memory.contains("FirstVairanVisit") || memory.getBoolean("VairanSilent")
                    || trial.getBoolean("Won") || trial.getBoolean("Playing")
                    || memory.getString(STATE).equals("active") || memory.getString(STATE).equals("returning")) return;
            memory.putString(STATE,"pending");
            memory.putLong("DreamBed",bed.asLong());
            memory.putString("DreamWorld",player.getServerWorld().getRegistryKey().getValue().toString());
            memory.putFloat("DreamYaw",player.getYaw());
            memory.putFloat("DreamPitch",player.getPitch());
            state.markDirty();
        });
        EntitySleepEvents.STOP_SLEEPING.register((entity,bed) -> {
            if (entity instanceof ServerPlayerEntity player) finishWake(player);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity,source,amount) ->
            entity.getWorld().getRegistryKey()!=DREAM);
        PlayerBlockBreakEvents.BEFORE.register((world,player,pos,block,entity) -> world.getRegistryKey()!=DREAM);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> {
            var state=KrakenState.get(server);
            var memory=VairanMemory.get(state,handler.player.getUuid());
            String phase=memory.getString(STATE);
            if (phase.equals("active") || phase.equals("returning")) {
                memory.putString(STATE,"recover");
            } else if (phase.equals("pending")) {
                memory.remove(STATE);
            }
            state.markDirty();
        });
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server) -> {
            var state=KrakenState.get(server);
            var memory=VairanMemory.get(state,handler.player.getUuid());
            String phase=memory.getString(STATE);
            if (phase.equals("active") || phase.equals("returning")) {
                memory.putString(STATE,"recover");
                state.markDirty();
            } else if (phase.equals("pending")) {
                memory.remove(STATE);
                state.markDirty();
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(VairanDreams::tick);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks()%5!=0) return;
        var state=KrakenState.get(server);
        for (var player:server.getPlayerManager().getPlayerList()) {
            var memory=VairanMemory.get(state,player.getUuid());
            String phase=memory.getString(STATE);
            if (phase.equals("pending")) {
                if (!player.isSleeping()) {
                    memory.remove(STATE);
                    state.markDirty();
                } else begin(player,state,memory);
            } else if (phase.equals("active")) {
                if (player.getServerWorld().getRegistryKey()!=DREAM) {
                    memory.putString(STATE,"recover");
                    state.markDirty();
                } else {
                    if (player.getServerWorld().getTime()%100<5)
                        HourkeeperView.send(player,privateRoom(player.getUuid()).add(0,1,0),false,false);
                    monologue(player,state,memory);
                }
            } else if (phase.equals("recover")) recover(player,state,memory);
            if (server.getTicks()%20==0) {
                checkFaint(player,state,memory);
                sendFaintServant(player,state,memory);
                tickMessage(player,state,memory);
            }
        }
    }

    private static void begin(ServerPlayerEntity player,KrakenState state,net.minecraft.nbt.NbtCompound memory) {
        if (!VairanConfig.nightmaresEnabled) { memory.remove(STATE); state.markDirty(); return; }
        var dream=player.getServer().getWorld(DREAM);
        if (dream==null) {
            player.sendMessage(Text.translatable("dream.lycanitesreborn.unavailable"),false);
            memory.remove(STATE);
            state.markDirty();
            return;
        }
        var center=privateRoom(player.getUuid());
        room(dream,center);
        memory.putInt("DreamCount",memory.getInt("DreamCount")+1);
        memory.putInt("DreamLine",0);
        memory.putInt("DreamStrength",VairanMemory.strengthScore(player));
        memory.putString("DreamLatestItem",net.minecraft.registry.Registries.ITEM.getId(player.getMainHandStack().getItem()).toString());
        memory.putBoolean("DreamLongAbsence",memory.getLong("LastAbsence")>=VairanConfig.longAbsenceDays*24000L);
        memory.putString(STATE,"active");
        memory.putBoolean("DreamCutsceneDone",false);
        KrakenEncounter.grant(player,"when_your_nightmare");
        player.wakeUp(true,true);
        player.stopRiding();
        player.teleport(dream,center.getX()+.5,center.getY()+1,center.getZ()+.5,
            memory.getFloat("DreamYaw"),memory.getFloat("DreamPitch"));
        player.fallDistance=0;
        memory.putLong("DreamStarted",dream.getTime());
        HourkeeperView.send(player,center.add(0,1,0),false,false);
        StoryCutscene.start(player,StoryCutscene.Type.DREAM,null);
        state.markDirty();
    }

    private static void monologue(ServerPlayerEntity player,KrakenState state,net.minecraft.nbt.NbtCompound memory) {
        if (!memory.getBoolean("DreamCutsceneDone")) return;
        long elapsed=player.getServerWorld().getTime()-memory.getLong("DreamStarted");
        int line=memory.getInt("DreamLine");
        while (line<3 && elapsed>=line*(long)VairanConfig.monologueLineIntervalTicks) {
            String monologue=lineKey(memory,line);
            player.sendMessage(Text.translatable(monologue),false);
            if (line==0 && memory.getInt("DreamCount")>=3) memory.putString("LastDreamObservation",monologue);
            VairanMemory.record(player,"monologue",monologue);
            if (line==0 && memory.getInt("DreamCount")==1) KrakenEncounter.grant(player,"do_you_hear_this_calling");
            if (line==0 && memory.getInt("DreamCount")==2) KrakenEncounter.grant(player,"what_if_you_were_nothing");
            line++;
            memory.putInt("DreamLine",line);
            state.markDirty();
        }
        if (elapsed>=VairanConfig.monologueDurationTicks) returnToBed(player,state,memory);
    }

    private static String lineKey(net.minecraft.nbt.NbtCompound memory,int line) {
        int dream=memory.getInt("DreamCount");
        if (dream==1) return "dream.lycanitesreborn.calling."+(line+1);
        if (dream==2) return "dream.lycanitesreborn.nothing."+(line+1);
        if (dream>=3 && line==0) return VairanMemory.dreamObservation(memory);
        if (dream>=3 && line==1) return memory.getInt("DreamStrength")>=65
            ? "dream.lycanitesreborn.observe.strong" : "dream.lycanitesreborn.observe.unarmed";
        if (dream==6 && line==2) return "dream.lycanitesreborn.six.3";
        if (dream>=3 && line==2) return memory.getInt("Wisdom")>0
            ? "dream.lycanitesreborn.observe.wisdom_followup" : "dream.lycanitesreborn.observe.silence";
        if (dream==3) return "dream.lycanitesreborn.victory."+(line+1);
        if (dream==4 && memory.getBoolean("DreamLongAbsence")) return "dream.lycanitesreborn.absence."+(line+1);
        if (dream==4) return "dream.lycanitesreborn.death."+(line+1);
        if (dream==5) return "dream.lycanitesreborn.choice."+(line+1);
        if (dream==6) return "dream.lycanitesreborn.six."+(line+1);
        int cycle=Math.floorMod(dream-7,3);
        return (cycle==0 ? "dream.lycanitesreborn.victory." : cycle==1 ? "dream.lycanitesreborn.death." : "dream.lycanitesreborn.choice.")+(line+1);
    }

    private static void returnToBed(ServerPlayerEntity player,KrakenState state,net.minecraft.nbt.NbtCompound memory) {
        HourkeeperView.send(player,player.getBlockPos(),false,true);
        var world=player.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD,
            Identifier.tryParse(memory.getString("DreamWorld"))));
        if (world==null) world=player.getServer().getOverworld();
        var bed=BlockPos.fromLong(memory.getLong("DreamBed"));
        BlockPos landing=world.getBlockState(bed).getBlock() instanceof BedBlock ? bed.up()
            : world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,bed);
        if (!world.isAir(landing) || !world.isAir(landing.up())) landing=world.getTopPosition(
            net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,bed);
        player.teleport(world,landing.getX()+.5,landing.getY(),landing.getZ()+.5,
            memory.getFloat("DreamYaw"),memory.getFloat("DreamPitch"));
        player.fallDistance=0;
        memory.putString(STATE,"returning");
        memory.putLong("LastDreamReturn",world.getTime());
        state.markDirty();
        if (world.getBlockState(bed).getBlock() instanceof BedBlock && player.trySleep(bed).left().isEmpty()) return;
        finishWake(player);
    }

    private static void recover(ServerPlayerEntity player,KrakenState state,net.minecraft.nbt.NbtCompound memory) {
        HourkeeperView.send(player,player.getBlockPos(),false,true);
        var server=player.getServer();
        var world=server.getWorld(RegistryKey.of(RegistryKeys.WORLD,
            Identifier.tryParse(memory.getString("DreamWorld"))));
        if (world==null) world=server.getOverworld();
        var bed=BlockPos.fromLong(memory.getLong("DreamBed"));
        var landing=world.getBlockState(bed).getBlock() instanceof BedBlock ? bed.up()
            : world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,bed);
        player.teleport(world,landing.getX()+.5,landing.getY(),landing.getZ()+.5,
            memory.getFloat("DreamYaw"),memory.getFloat("DreamPitch"));
        player.fallDistance=0;
        memory.putString(STATE,"returning");
        finishWake(player);
        state.markDirty();
    }

    private static void finishWake(ServerPlayerEntity player) {
        if (player.getServer()==null) return;
        var state=KrakenState.get(player.getServer());
        var memory=VairanMemory.get(state,player.getUuid());
        if (!memory.getString(STATE).equals("returning")) return;
        memory.putString(STATE,"done");
        memory.putInt("DreamsCompleted",memory.getInt("DreamsCompleted")+1);
        state.markDirty();
        VairanMemory.record(player,"dream_wake",Integer.toString(memory.getInt("DreamsCompleted")));
        KrakenEncounter.grant(player,"i_awake_because_of_you");
        if (memory.getInt("DreamCount")==6) KrakenEncounter.grant(player,"six");
        if (memory.getBoolean("DreamLongAbsence")) {
            KrakenEncounter.grant(player,"everybodys_doing_their_time");
            queueMessage(player,memory,"fear");
        }
        memory.putBoolean("DreamLongAbsence",false);
    }

    static void queueMessage(ServerPlayerEntity player,net.minecraft.nbt.NbtCompound memory,String kind) {
        var state=KrakenState.get(player.getServer());
        if (!VairanConfig.messagesEnabled || !player.getServerWorld().getGameRules().getBoolean(MESSAGES)
                || memory.getBoolean("VairanSilent")
                || state.data.getCompound(PalaceTrial.KEY+player.getUuid()).getBoolean("Won")
                || memory.contains("DelayedMessageDue")) return;
        long now=player.getServer().getOverworld().getTime();
        long previous=memory.getLong("LastVairanMessage");
        long earliest=Math.max(now,previous+VairanConfig.messageMinimumIntervalTicks);
        int span=VairanConfig.messageDelayMaxTicks-VairanConfig.messageDelayMinTicks+1;
        memory.putLong("DelayedMessageDue",earliest+VairanConfig.messageDelayMinTicks+player.getRandom().nextInt(span));
        memory.putString("DelayedMessageKind",kind);
        state.markDirty();
    }

    /** After a long absence, Vairan falls silent at sunset and schedules his servant. */
    private static void checkFaint(ServerPlayerEntity player,KrakenState state,net.minecraft.nbt.NbtCompound memory) {
        if (!VairanConfig.messagesEnabled || !player.getServerWorld().getGameRules().getBoolean(MESSAGES)
                || !memory.contains("FirstVairanVisit") || !memory.contains("LastVairanReturn")
                || memory.getBoolean("FaintEventQueued") || player.getServerWorld().getRegistryKey()!=World.OVERWORLD
                || state.data.getCompound(PalaceTrial.KEY+player.getUuid()).getBoolean("Won")) return;
        ServerWorld world=player.getServerWorld();
        long now=world.getTime();
        if (now-memory.getLong("LastVairanReturn")<VairanConfig.longAbsenceDays*24000L
                || Math.floorMod(world.getTimeOfDay(),24000L)<12000
                || Math.floorMod(world.getTimeOfDay(),24000L)>=13000) return;
        memory.putBoolean("FaintEventQueued",true);
        memory.putBoolean("VairanSilent",true);
        memory.putLong("FaintServantDue",now+VairanConfig.messageDelayMinTicks
            +player.getRandom().nextInt(VairanConfig.messageDelayMaxTicks-VairanConfig.messageDelayMinTicks+1));
        if (memory.getString("DelayedMessageKind").equals("book") || memory.getString("DelayedMessageKind").equals("fear")) {
            memory.remove("DelayedMessageDue");
            memory.remove("DelayedMessageKind");
        }
        KrakenEncounter.grant(player,"sun_goes_down");
        player.sendMessage(Text.translatable("message.vairan.silence"),false);
        VairanMemory.record(player,"event","sun_goes_down");
        state.markDirty();
    }

    private static void sendFaintServant(ServerPlayerEntity player,KrakenState state,net.minecraft.nbt.NbtCompound memory) {
        if (!memory.getBoolean("FaintEventQueued") || memory.getBoolean("FaintEventSeen")
                || !memory.contains("FaintServantDue") || player.getServerWorld().getRegistryKey()!=World.OVERWORLD
                || player.getServerWorld().getTime()<memory.getLong("FaintServantDue") || !player.isAlive()
                || player.isSpectator() || player.isSleeping()
                || state.data.getCompound(PalaceTrial.KEY+player.getUuid()).getBoolean("Won")) return;
        ServerWorld world=player.getServerWorld();
        var area=player.getBoundingBox().expand(VairanConfig.messageSafeRadius);
        if (!world.getEntitiesByClass(HostileEntity.class,area,HostileEntity::isAlive).isEmpty()) return;
        BlockPos landing=null;
        BlockPos origin=player.getBlockPos();
        for (int radius=3;radius<=8 && landing==null;radius++) {
            for (int dx=-radius;dx<=radius && landing==null;dx++) for (int dz=-radius;dz<=radius;dz++) {
                if (Math.max(Math.abs(dx),Math.abs(dz))!=radius) continue;
                int x=origin.getX()+dx,z=origin.getZ()+dz;
                int y=world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);
                BlockPos candidate=new BlockPos(x,y,z);
                if (world.getWorldBorder().contains(candidate) && world.isChunkLoaded(candidate)
                        && world.getBlockState(candidate.down()).isSolidBlock(world,candidate.down())
                        && world.getFluidState(candidate).isEmpty() && world.isAir(candidate) && world.isAir(candidate.up())) {
                    landing=candidate;
                    break;
                }
            }
        }
        if (landing==null) return;
        VillagerEntity servant=net.minecraft.entity.EntityType.VILLAGER.create(world);
        if (servant==null) return;
        servant.setVillagerData(servant.getVillagerData().withProfession(VillagerProfession.CLERIC));
        servant.refreshPositionAndAngles(landing.getX()+.5,landing.getY(),landing.getZ()+.5,player.getYaw()+180,0);
        servant.setCustomName(Text.translatable("entity.lycanitesreborn.vairan_servant"));
        servant.setCustomNameVisible(true);
        servant.addCommandTag("unholy_vairan_servant");
        servant.setPersistent();
        if (!world.spawnEntity(servant)) return;
        player.sendMessage(Text.translatable("message.vairan.faint"),false);
        memory.putBoolean("FaintEventSeen",true);
        memory.remove("FaintServantDue");
        VairanMemory.record(player,"event","faint");
        state.markDirty();
    }

    private static void tickMessage(ServerPlayerEntity player,KrakenState state,net.minecraft.nbt.NbtCompound memory) {
        if (!memory.contains("DelayedMessageDue")) return;
        if (!VairanConfig.messagesEnabled || !player.getServerWorld().getGameRules().getBoolean(MESSAGES)
                || state.data.getCompound(PalaceTrial.KEY+player.getUuid()).getBoolean("Won")) {
            memory.remove("DelayedMessageDue");
            memory.remove("DelayedMessageKind");
            state.markDirty();
            return;
        }
        long now=player.getServer().getOverworld().getTime();
        if (now<memory.getLong("DelayedMessageDue")) return;
        var world=player.getServerWorld();
        var trial=state.data.getCompound(PalaceTrial.KEY+player.getUuid());
        if (world.getRegistryKey()!=World.OVERWORLD || !player.isAlive() || player.isSpectator()
                || player.isSleeping() || trial.getBoolean("Playing") || trial.getBoolean("Present")) return;
        var area=player.getBoundingBox().expand(VairanConfig.messageSafeRadius);
        if (!world.getEntitiesByClass(HostileEntity.class,area,HostileEntity::isAlive).isEmpty()) return;
        String kind=memory.getString("DelayedMessageKind");
        String key=switch (kind) {
            case "book" -> "message.vairan.book";
            default -> "message.vairan.fear";
        };
        player.sendMessage(Text.translatable(key),false);
        memory.putLong("LastVairanMessage",now);
        memory.remove("DelayedMessageDue");
        memory.remove("DelayedMessageKind");
        state.markDirty();
    }

    private static BlockPos privateRoom(UUID id) {
        long hash=id.getMostSignificantBits()^Long.rotateLeft(id.getLeastSignificantBits(),23);
        int spacing=VairanConfig.dreamRoomSeparationChunks;
        int slots=Math.max(1,1_800_000/spacing);
        int x=(100+Math.floorMod((int)hash,slots)*spacing)*16+8;
        int z=(100+Math.floorMod((int)(hash>>>32),slots)*spacing)*16+8;
        return new BlockPos(x,64,z);
    }

    static void room(ServerWorld world,BlockPos center) {
        if (!world.isChunkLoaded(center)) world.getChunk(center);
        for (int x=-4;x<=4;x++) for (int z=-4;z<=4;z++) {
            for (int y=0;y<=4;y++) {
                BlockPos pos=center.add(x,y,z);
                boolean shell=y==0||y==4||Math.abs(x)==4||Math.abs(z)==4;
                world.setBlockState(pos,shell ? Blocks.POLISHED_BASALT.getDefaultState() : Blocks.AIR.getDefaultState());
            }
        }
        world.setBlockState(center,Blocks.CRYING_OBSIDIAN.getDefaultState());
        world.setBlockState(center.add(0,3,0),Blocks.SEA_LANTERN.getDefaultState());
    }

    private VairanDreams() {}
}
