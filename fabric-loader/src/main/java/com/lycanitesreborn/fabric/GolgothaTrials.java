package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** Small post-Kraken trials. Arenas are only raised in clear, unclaimed natural openings. */
final class GolgothaTrials {
    static final String NETHER = "GolgothaInfernal";
    static final String END = "GolgothaEnd";

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 40 != 0) return;
            var state = KrakenState.get(server);
            if (!state.data.getBoolean("Defeated")) return;
            for (var player : server.getPlayerManager().getPlayerList()) {
                if (player.getWorld().getRegistryKey() != World.NETHER
                        && player.getWorld().getRegistryKey() != World.END) continue;
                String key = player.getWorld().getRegistryKey() == World.NETHER ? NETHER : END;
                String searchKey = "TrialSearch." + key;
                long now = player.getServerWorld().getTime();
                if (!state.data.contains(key) && now - state.data.getLong(searchKey) >= 200) {
                    state.data.putLong(searchKey, now);
                    state.markDirty();
                    buildArena(player.getServerWorld(), player.getBlockPos(), key, state);
                }
            }
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var player = handler.getPlayer();
            var progress = KrakenState.get(server);
            for (String suffix : new String[]{"infernal", "end"}) {
                if (!progress.data.getBoolean("TrialDefeated." + suffix)
                        || !progress.data.getBoolean("TrialPlayer." + suffix + "." + player.getUuid())) continue;
                KrakenEncounter.grant(player, suffix.equals("infernal") ? "golgotha" : "a_starless_crown");
            }
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity p)
                    || !(world instanceof ServerWorld serverWorld)) return ActionResult.PASS;
            String key = world.getRegistryKey() == World.NETHER ? NETHER
                    : world.getRegistryKey() == World.END ? END : null;
            if (key == null) return ActionResult.PASS;
            var state = KrakenState.get(serverWorld.getServer());
            if (!state.data.contains(key)) return ActionResult.PASS;
            var court = key.equals(NETHER) ? DungeonLord.Court.INFERNAL : DungeonLord.Court.END;
            String suffix = key.equals(NETHER) ? "infernal" : "end";
            if (suffix.equals("end") && handleEndRune(p,serverWorld,state,hit.getBlockPos())) return ActionResult.SUCCESS;
            if (!BlockPos.fromLong(state.data.getLong(key)).equals(hit.getBlockPos())) return ActionResult.PASS;
            if (state.data.getBoolean("TrialDefeated." + suffix)) {
                p.sendMessage(Text.translatable("trial.lycanitesreborn.already_complete"), true);
                return ActionResult.SUCCESS;
            }
            if (state.data.containsUuid("TrialBoss." + suffix)) {
                var existing = serverWorld.getEntity(state.data.getUuid("TrialBoss." + suffix));
                if (existing instanceof DungeonLord trialBoss && trialBoss.isAlive()) {
                    state.data.putBoolean("TrialPlayer." + suffix + "." + p.getUuid(), true);
                    state.markDirty();
                    if (key.equals(NETHER)) KrakenEncounter.grant(p, "mein_herz_in_flammen");
                    p.sendMessage(Text.translatable("trial.lycanitesreborn.boss_active"), true);
                    StoryCutscene.start(p, key.equals(NETHER) ? StoryCutscene.Type.INFERNAL : StoryCutscene.Type.END,
                        trialBoss);
                    return ActionResult.SUCCESS;
                }
                state.data.remove("TrialBoss." + suffix);
            }
            var boss = new DungeonLord(court.type, serverWorld, court);
            var center = hit.getBlockPos();
            boss.refreshPositionAndAngles(center.getX() + .5, center.getY() + 1, center.getZ() + .5, 0, 0);
            boss.addCommandTag("unholy_trial." + suffix);
            boss.setCustomName(Text.translatable("entity.lycanitesreborn." + court.id));
            boss.setCustomNameVisible(true);
            if (!serverWorld.spawnEntity(boss)) return ActionResult.FAIL;
            state.data.putUuid("TrialBoss." + suffix, boss.getUuid());
            state.data.putBoolean("TrialStarted." + suffix, true);
            state.data.putBoolean("TrialPlayer." + suffix + "." + p.getUuid(), true);
            state.markDirty();
            if (key.equals(NETHER)) {
                KrakenEncounter.grant(p, "mein_herz_in_flammen");
                p.sendMessage(Text.translatable("trial.lycanitesreborn.infernal_hint"),false);
            } else p.sendMessage(Text.translatable("trial.lycanitesreborn.end_hint"),false);
            p.sendMessage(Text.translatable("trial.lycanitesreborn.trial_awakened"), true);
            StoryCutscene.start(p, key.equals(NETHER) ? StoryCutscene.Type.INFERNAL : StoryCutscene.Type.END, boss);
            return ActionResult.SUCCESS;
        });
    }

    static void buildArena(ServerWorld world, BlockPos player, String key, KrakenState state) {
        boolean infernal = key.equals(NETHER);
        Block floor = infernal ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.END_STONE_BRICKS;
        Block trim = infernal ? Blocks.POLISHED_BASALT : Blocks.PURPUR_BLOCK;
        BlockPos center = null;
        // Search outward and require a clear 11x8 space before changing any blocks.
        for (int radius = 24; radius <= 72 && center == null; radius += 8) {
            for (int dx = -radius; dx <= radius && center == null; dx += 8) {
                for (int dz = -radius; dz <= radius; dz += 8) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = player.getX() + dx, z = player.getZ() + dz;
                    int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos candidate = new BlockPos(x, y, z);
                    if (clearSite(world, candidate)) { center = candidate; break; }
                }
            }
        }
        if (center == null) return;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            BlockPos floorPos = center.add(dx, -1, dz);
            world.setBlockState(floorPos, (Math.abs(dx) == 5 || Math.abs(dz) == 5 ? trim : floor).getDefaultState());
            if ((Math.abs(dx) == 5 || Math.abs(dz) == 5) && (dx == 0 || dz == 0))
                for (int dy = 0; dy < 4; dy++) world.setBlockState(center.add(dx, dy, dz), trim.getDefaultState());
        }
        if (!infernal) {
            int[][] directions={{0,-5},{0,5},{5,0},{-5,0}};
            for (int i=0;i<directions.length;i++) {
                BlockPos rune=center.add(directions[i][0],3,directions[i][1]);
                world.setBlockState(rune,Blocks.END_ROD.getDefaultState());
                state.data.putLong(key+".Rune."+i,rune.asLong());
            }
        }
        BlockPos altar = center;
        world.setBlockState(altar, infernal ? Blocks.CRYING_OBSIDIAN.getDefaultState() : Blocks.END_ROD.getDefaultState());
        world.setBlockState(altar.down(), infernal ? Blocks.LODESTONE.getDefaultState() : Blocks.PURPUR_PILLAR.getDefaultState());
        state.data.putLong(key, altar.asLong());
        state.markDirty();
    }

    private static boolean handleEndRune(ServerPlayerEntity player,ServerWorld world,KrakenState state,BlockPos pos) {
        int rune=-1;
        for (int i=0;i<4;i++) if (state.data.contains("GolgothaEnd.Rune."+i)
                && BlockPos.fromLong(state.data.getLong("GolgothaEnd.Rune."+i)).equals(pos)) { rune=i; break; }
        if (rune<0 || !state.data.containsUuid("TrialBoss.end")) return false;
        var entity=world.getEntity(state.data.getUuid("TrialBoss.end"));
        if (!(entity instanceof DungeonLord boss) || !boss.isAlive()) return false;
        state.data.putBoolean("TrialPlayer.end."+player.getUuid(),true);
        int progress=state.data.getInt("TrialRuneProgress");
        int[] sequence={0,2,1,3};
        if (rune==sequence[progress]) {
            progress++;
            if (progress==sequence.length) {
                progress=0;
                boss.exposeFor(100);
                player.sendMessage(Text.translatable("trial.lycanitesreborn.end_open"),true);
            } else player.sendMessage(Text.translatable("trial.lycanitesreborn.end_rune_correct",progress,sequence.length),true);
        } else {
            progress=rune==sequence[0] ? 1 : 0;
            player.sendMessage(Text.translatable("trial.lycanitesreborn.end_rune_wrong"),true);
        }
        state.data.putInt("TrialRuneProgress",progress);
        state.markDirty();
        return true;
    }

    private static boolean clearSite(ServerWorld world, BlockPos center) {
        if (!world.getWorldBorder().contains(center) || center.getY() < world.getBottomY() + 8
                || center.getY() > world.getTopY() - 10) return false;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            BlockPos ground = center.add(dx, -1, dz);
            var state = world.getBlockState(ground);
            if (!state.getFluidState().isEmpty() || state.getCollisionShape(world, ground).isEmpty()
                    || world.getBlockEntity(ground) != null) return false;
            for (int dy = 0; dy < 6; dy++) {
                BlockPos pos = center.add(dx, dy, dz);
                if (!world.isAir(pos) || world.getBlockEntity(pos) != null) return false;
            }
        }
        return true;
    }

    static void onBossDeath(DungeonLord boss, DamageSource source, DungeonLord.Court court) {
        if (!(boss.getWorld() instanceof ServerWorld world)) return;
        String suffix = boss.getCommandTags().contains("unholy_trial.infernal") ? "infernal"
                : boss.getCommandTags().contains("unholy_trial.end") ? "end" : null;
        if (suffix == null) return;
        var state = KrakenState.get(world.getServer());
        String bossKey = "TrialBoss." + suffix;
        if (!state.data.containsUuid(bossKey) || !state.data.getUuid(bossKey).equals(boss.getUuid())) return;
        state.data.remove(bossKey);
        state.data.putBoolean("TrialDefeated." + suffix, true);
        boss.dropStack(new net.minecraft.item.ItemStack(suffix.equals("infernal")
                ? LycanitesFabric.EMBER_CORE : LycanitesFabric.VOID_CROWN));
        if (source.getAttacker() instanceof ServerPlayerEntity killer)
            state.data.putBoolean("TrialPlayer." + suffix + "." + killer.getUuid(), true);
        String advancement = suffix.equals("infernal") ? "golgotha" : "a_starless_crown";
        var entry = world.getServer().getAdvancementLoader().get(KrakenEncounter.id("dungeon/" + advancement));
        for (var player : world.getPlayers()) {
            if (player.squaredDistanceTo(boss) > 48 * 48
                    || !state.data.getBoolean("TrialPlayer." + suffix + "." + player.getUuid())) continue;
            if (entry != null) player.getAdvancementTracker().grantCriterion(entry, "earned");
            VairanMemory.recordBoss(player, suffix.equals("infernal") ? "flame_witness" : "starless_warden");
            player.sendMessage(Text.translatable("trial.lycanitesreborn.trial_complete"), false);
        }
        state.markDirty();
    }
}
