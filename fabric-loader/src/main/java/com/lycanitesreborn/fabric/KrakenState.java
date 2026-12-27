package com.lycanitesreborn.fabric;

import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** One encounter for the entire save, even while the surface entity is unloaded. */
final class KrakenState extends PersistentState {
    private static final Type<KrakenState> TYPE = new Type<>(KrakenState::new, KrakenState::read, null);
    final NbtCompound data;
    int unattendedTicks;
    int missingBossTicks;

    enum Outcome { DEATH, RETREAT }

    // One shared criterion for either outcome, independent for each player.
    // Older saves may already have the vanilla advancement but no marker.
    boolean finishAttempt(UUID player, Outcome outcome, boolean alreadyEarned) {
        String attempt = "Inside."+player;
        if (data.getBoolean("Defeated") || !data.contains(attempt)) return false;
        data.remove(attempt);
        markDirty();
        String key = "UnholyConfessions."+player;
        if (data.contains(key)) return false;
        data.putString(key, alreadyEarned ? "LEGACY" : outcome.name());
        return !alreadyEarned;
    }

    boolean clearDeck(int floor, UUID boss) {
        if (floor < 1 || floor > 3 || floor != data.getInt("ClearedDecks")+1
                || !data.containsUuid("DeckBoss") || !boss.equals(data.getUuid("DeckBoss"))) return false;
        data.remove("DeckBoss");
        data.putInt("ClearedDecks",floor);
        markDirty();
        return true;
    }

    boolean maySubmerge(boolean nearby) {
        if (nearby || data.getBoolean("Defeated") || data.getKeys().stream().anyMatch(k -> k.startsWith("Inside."))) {
            unattendedTicks = 0;
            return false;
        }
        unattendedTicks += 4;
        return unattendedTicks >= 2400;
    }
    KrakenState() {
        this(new NbtCompound());
    }

    private KrakenState(NbtCompound data) {
        this.data = data;
        if (!data.containsUuid("Identity")) data.putUuid("Identity", UUID.randomUUID());
    }

    static KrakenState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "lycanites_kraken");
    }

    static KrakenState read(NbtCompound tag, RegistryWrapper.WrapperLookup lookup) {
        return new KrakenState(tag.getCompound("Encounter"));
    }

    @Override
    public NbtCompound writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup lookup) {
        tag.put("Encounter", data.copy());
        return tag;
    }
}
