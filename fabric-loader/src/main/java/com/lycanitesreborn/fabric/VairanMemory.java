package com.lycanitesreborn.fabric;

import java.util.UUID;
import static net.minecraft.server.command.CommandManager.literal;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.util.TypedActionResult;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;

/** Small, per-player story journal stored in the save's existing persistent state. */
final class VairanMemory {
    private static final String PREFIX="VairanMemory.";

    static void register() {
        PlayerBlockBreakEvents.AFTER.register((world,player,pos,block,entity) -> {
            if (player instanceof ServerPlayerEntity serverPlayer)
                record(serverPlayer,"block_break",net.minecraft.registry.Registries.BLOCK.getId(block.getBlock()).toString());
        });
        UseItemCallback.EVENT.register((player,world,hand) -> {
            var stack=player.getStackInHand(hand);
            if (!world.isClient && player instanceof ServerPlayerEntity serverPlayer && !stack.isEmpty())
                record(serverPlayer,"item_use",net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).toString());
            return TypedActionResult.pass(stack);
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player,from,to) -> {
            long now=player.getServer().getOverworld().getTime();
            var state=KrakenState.get(player.getServer());
            var memory=get(state,player.getUuid());
            String destination=to.getRegistryKey().getValue().toString();
            String origin=from.getRegistryKey().getValue().toString();
            record(player,"dimension",origin+" -> "+destination);
            if (to.getRegistryKey()==VeilGate.VEIL) {
                long returned=memory.getLong("LastVairanReturn");
                if (returned>0) {
                    long absence=Math.max(0,now-returned);
                    memory.putLong("LastAbsence",absence);
                    record(player,"absence",Long.toString(absence/24000));
                }
                if (!memory.contains("FirstVairanVisit")) memory.putLong("FirstVairanVisit",now);
                memory.putLong("LastVairanVisit",now);
            }
            if (from.getRegistryKey()==VeilGate.VEIL) memory.putLong("LastVairanReturn",now);
            state.markDirty();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source) -> {
            if (entity instanceof ServerPlayerEntity player) {
                record(player,"death",player.getWorld().getRegistryKey().getValue().toString());
                if (player.getWorld() instanceof net.minecraft.server.world.ServerWorld world
                        && world.getRegistryKey()!=KrakenEncounter.INSIDE) {
                    var area=player.getBoundingBox().expand(48);
                    var boss=world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,area,
                        target -> target.isAlive() && target!=player && isBoss(target))
                        .stream().min(java.util.Comparator.comparingDouble(player::squaredDistanceTo)).orElse(null);
                    if (boss!=null) recordBossFailure(player,net.minecraft.registry.Registries.ENTITY_TYPE.getId(boss.getType()).toString());
                }
            } else if (source.getAttacker() instanceof ServerPlayerEntity killer) {
                String type=net.minecraft.registry.Registries.ENTITY_TYPE.getId(entity.getType()).toString();
                record(killer,entity instanceof DungeonLord ? "boss" : "mob_kill",type);
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment) -> {
            if (VairanConfig.debugCommandEnabled) {
                dispatcher.register(literal("unholy_story").requires(source -> source.hasPermissionLevel(2))
                    .executes(context -> inspect(context.getSource().getPlayerOrThrow())));
                dispatcher.register(literal("unholy_reload_story_config").requires(source -> source.hasPermissionLevel(2))
                    .executes(context -> {
                        VairanConfig.load();
                        context.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Unholy Nightmares config reloaded"),true);
                        return 1;
                    }));
            }
        });
    }

    private static int inspect(ServerPlayerEntity player) {
        var state=KrakenState.get(player.getServer());
        var memory=get(state,player.getUuid());
        var entries=events(memory);
        player.sendMessage(net.minecraft.text.Text.literal("Story events: "+entries.size()
            +", book reads: "+memory.getInt("BookReads")+", final: "+state.data.getCompound(PalaceTrial.KEY+player.getUuid()).getBoolean("Won")),false);
        int start=Math.max(0,entries.size()-12);
        for (int i=start;i<entries.size();i++) {
            var event=entries.getCompound(i);
            player.sendMessage(net.minecraft.text.Text.literal(event.getLong("Time")+" · "+event.getString("Type")
                +" · "+event.getString("Detail")),false);
        }
        return entries.size();
    }

    static NbtCompound get(KrakenState state,UUID player) {
        String key=PREFIX+player;
        if (!state.data.contains(key)) state.data.put(key,new NbtCompound());
        return state.data.getCompound(key);
    }

    static NbtList events(NbtCompound memory) {
        return memory.getList("Events",NbtElement.COMPOUND_TYPE);
    }

    static void record(ServerPlayerEntity player,String type,String detail) {
        if (player.getServer()==null) return;
        var state=KrakenState.get(player.getServer());
        var memory=get(state,player.getUuid());
        if (state.data.getCompound(PalaceTrial.KEY+player.getUuid()).getBoolean("Won")) return;
        var entries=events(memory);
        long now=player.getServer().getOverworld().getTime();
        if (!entries.isEmpty()) {
            var previous=entries.getCompound(entries.size()-1);
            if (previous.getString("Type").equals(type) && previous.getString("Detail").equals(detail)
                    && now-previous.getLong("Time")<200) {
                previous.putLong("Time",now);
                previous.putInt("Count",previous.getInt("Count")+1);
            } else append(entries,type,detail,now);
        } else append(entries,type,detail,now);
        while (entries.size()>VairanConfig.maxRememberedEvents) entries.remove(0);
        memory.put("Events",entries);
        switch (type) {
            case "dimension" -> memory.putInt("DimensionVisits",memory.getInt("DimensionVisits")+1);
            case "death" -> memory.putInt("Deaths",memory.getInt("Deaths")+1);
            case "boss" -> memory.putInt("Bosses",memory.getInt("Bosses")+1);
            case "mob_kill" -> memory.putInt("MobKills",memory.getInt("MobKills")+1);
            case "block_break" -> memory.putInt("BlocksBroken",memory.getInt("BlocksBroken")+1);
            case "item_use" -> memory.putInt("ItemUses",memory.getInt("ItemUses")+1);
            case "book_read" -> memory.putInt("BookReads",memory.getInt("BookReads")+1);
            case "wisdom" -> memory.putInt("Wisdom",memory.getInt("Wisdom")+1);
            case "advancement" -> memory.putInt("StoryAdvancements",memory.getInt("StoryAdvancements")+1);
        }
        memory.putInt("LastStrength",strengthScore(player));
        state.markDirty();
    }

    private static void append(NbtList entries,String type,String detail,long now) {
        var event=new NbtCompound();
        event.putLong("Time",now);
        event.putString("Type",type);
        event.putString("Detail",detail);
        event.putInt("Count",1);
        entries.add(event);
    }

    static int strengthScore(ServerPlayerEntity player) {
        double attack=player.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ATTACK_DAMAGE);
        double toughness=player.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ARMOR_TOUGHNESS);
        double health=player.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH);
        int score=(int)Math.round(player.getArmor()*2.0+attack*4.0+toughness*3.0+Math.max(0,health-20));
        for (var slot:net.minecraft.entity.EquipmentSlot.values()) {
            var id=net.minecraft.registry.Registries.ITEM.getId(player.getEquippedStack(slot).getItem());
            if (id.getNamespace().equals("avaritia") || id.getNamespace().equals("avaritianeo")) score+=30;
        }
        return Math.max(0,score);
    }

    static String dreamObservation(NbtCompound memory) {
        String recent="";
        var entries=events(memory);
        if (!entries.isEmpty()) {
            var event=entries.getCompound(entries.size()-1);
            recent=switch (event.getString("Type")) {
                case "boss", "mob_kill" -> "dream.lycanitesreborn.observe.hunter";
                case "death" -> "dream.lycanitesreborn.observe.death";
                case "block_break" -> "dream.lycanitesreborn.observe.builder";
                case "dimension" -> "dream.lycanitesreborn.observe.explorer";
                case "book_read" -> "dream.lycanitesreborn.observe.reader";
                case "boss_failure" -> "dream.lycanitesreborn.observe.fall";
                case "wisdom", "decision" -> "dream.lycanitesreborn.observe.wisdom";
                default -> "";
            };
        }
        String previous=memory.getString("LastDreamObservation");
        if (!recent.isEmpty() && !recent.equals(previous)) return recent;
        if (memory.getInt("BossFailures")>=3 && !previous.endsWith("fall")) return "dream.lycanitesreborn.observe.fall";
        if (memory.getInt("Bosses")>0 && !previous.endsWith("hunter")) return "dream.lycanitesreborn.observe.hunter";
        if (memory.getInt("Deaths")>0 && !previous.endsWith("death")) return "dream.lycanitesreborn.observe.death";
        if (memory.getInt("BookReads")>0 && !previous.endsWith("reader")) return "dream.lycanitesreborn.observe.reader";
        if (memory.getInt("DimensionVisits")>1 && !previous.endsWith("explorer")) return "dream.lycanitesreborn.observe.explorer";
        if (memory.getInt("BlocksBroken")>20 && !previous.endsWith("builder")) return "dream.lycanitesreborn.observe.builder";
        return memory.getInt("DreamStrength")>=65 ? "dream.lycanitesreborn.observe.power" : "dream.lycanitesreborn.observe.wisdom";
    }

    static void recordBoss(ServerPlayerEntity player,String boss) {
        record(player,"boss",boss);
    }

    static void recordBossFailure(ServerPlayerEntity player,String boss) {
        var state=KrakenState.get(player.getServer());
        var memory=get(state,player.getUuid());
        int failures=memory.getInt("BossFailures")+1;
        memory.putInt("BossFailures",failures);
        record(player,"boss_failure",boss);
        if (failures>=3) KrakenEncounter.grant(player,"tears_dont_fall");
        state.markDirty();
    }

    private static boolean isBoss(net.minecraft.entity.LivingEntity entity) {
        if (entity instanceof KrakenHeart || entity instanceof DungeonLord || entity instanceof Bellkeeper) return true;
        if (entity.getCommandTags().stream().anyMatch(tag -> tag.startsWith("lc.random.miniboss."))) return true;
        var health=entity.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH);
        return entity instanceof net.minecraft.entity.mob.HostileEntity && health!=null && health.getBaseValue()>=80;
    }

    private VairanMemory() {}
}
