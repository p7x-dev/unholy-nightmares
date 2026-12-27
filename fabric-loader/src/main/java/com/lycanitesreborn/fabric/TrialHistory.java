package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.Stats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;

/** Only in-world events. Keep counters and the latest gear, never inventories or chat. */
final class TrialHistory {
    static final GameRules.Key<GameRules.IntRule> VISIT = GameRuleRegistry.register(
        "unholyVisitAfterFailures",GameRules.Category.PLAYER,GameRuleFactory.createIntRule(3,0));

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source) -> {
            if (!(entity instanceof ServerPlayerEntity p) || p.getWorld().getRegistryKey()!=VeilGate.VEIL) return;
            var state=KrakenState.get(p.getServerWorld().getServer());
            var m=state.data.getCompound(PalaceTrial.KEY+p.getUuid());
            if (!m.getBoolean("Playing") || !m.getBoolean("Present")) return;
            m.putInt("PalaceDeaths",m.getInt("PalaceDeaths")+1);
            fail(m);
            m.remove("Present");
            state.markDirty();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks()%40!=0 || server.getGameRules().getInt(VISIT)==0) return;
            var state=KrakenState.get(server);
            if (!state.data.contains("PalaceDoor")) return;
            for (var p : server.getOverworld().getPlayers()) {
                String key=PalaceTrial.KEY+p.getUuid();
                if (state.data.contains(key)) visit(p,state,state.data.getCompound(key));
            }
        });
    }

    static void fail(NbtCompound m) {
        if (!m.getBoolean("Playing") || m.getBoolean("Won") || m.getInt("Focus")<=0) return;
        m.putInt("Focus",0);
        m.putInt("Failures",m.getInt("Failures")+1);
    }

    static void remember(ServerPlayerEntity p,NbtCompound m) {
        var hand=p.getMainHandStack();
        String item=Registries.ITEM.getId(hand.getItem()).toString();
        if (!hand.isEmpty() && item.equals(m.getString("LastHand"))) PalaceTrial.say(p,"same_hand",hand.getName());
        m.putString("LastHand",item);
        for (var slot : net.minecraft.entity.EquipmentSlot.values()) {
            if (!slot.isArmorSlot()) continue;
            m.putString("Armor."+slot.getName(),Registries.ITEM.getId(p.getEquippedStack(slot).getItem()).toString());
        }
        int deaths=p.getStatHandler().getStat(Stats.CUSTOM.getOrCreateStat(Stats.DEATHS));
        if (deaths>m.getInt("Deaths")) PalaceTrial.say(p,"deaths",deaths);
        m.putInt("Deaths",deaths);
        if (m.getBoolean("VisitedHome")) PalaceTrial.say(p,"remember_home");
        else if (m.getInt("Failures")>0) PalaceTrial.say(p,"losses",m.getInt("Failures"));
    }

    static boolean visit(ServerPlayerEntity p,KrakenState state,NbtCompound m) {
        var world=p.getServerWorld();
        int threshold=world.getGameRules().getInt(VISIT);
        if (world!=world.getServer().getOverworld() || threshold==0 || !p.isAlive() || p.isSpectator()
                || p.isSleeping() || m.getBoolean("Won") || m.getBoolean("VisitedHome")
                || m.getInt("Failures")<threshold) return false;
        var origin=p.getBlockPos();
        var direction=p.getHorizontalFacing();
        for (int distance=5;distance<=8;distance++) {
            BlockPos pos=origin.offset(direction,distance);
            if (!world.getWorldBorder().contains(pos) || !world.isChunkLoaded(pos)
                    || !world.isAir(pos.up()) || !world.isAir(pos.up(2)) || !world.isAir(pos.up(3))) continue;
            HourkeeperView.send(p,pos,false,false);
            PalaceTrial.say(p,"visit",m.getInt("Failures"));
            PalaceTrial.say(p,m.getString("Choice").equals("war") ? "visit_war" : "visit_bargain");
            m.putBoolean("VisitedHome",true);
            state.markDirty();
            return true;
        }
        return false;
    }

    private TrialHistory() {}
}
