package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.GameRules;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** One shared crossing per wreck. Both endpoints are stored in the encounter save. */
final class VeilGate {
    static final RegistryKey<World> VEIL = RegistryKey.of(RegistryKeys.WORLD, KrakenEncounter.id("veil"));
    static final String SURFACE = "VeilUndergroundGate";
    static final String ISLAND = "VeilIslandGate";

    static final GameRules.Key<GameRules.BooleanRule> ENTRY = GameRuleRegistry.register(
        "unholyVeilEntry", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));

    static void register() {
        ShrineScene.register();
        PlayerBlockBreakEvents.BEFORE.register((world,player,pos,block,entity) -> {
            if (!(world instanceof ServerWorld serverWorld) || player.isCreative()) return true;
            if (!block.isOf(Blocks.REINFORCED_DEEPSLATE) && !block.isOf(Blocks.PRISMARINE_BRICKS)) return true;
            var state = KrakenState.get(serverWorld.getServer());
            boolean island = world.getRegistryKey() == VEIL;
            var key = island ? ISLAND : SURFACE;
            if (!state.data.contains(key) || (!island && world!=serverWorld.getServer().getOverworld()))
                return true;
            var gate = BlockPos.fromLong(state.data.getLong(key));
            return !pos.equals(gate) && !(pos.getY()==gate.getY()-1
                && Math.abs(pos.getX()-gate.getX())<=2 && Math.abs(pos.getZ()-gate.getZ())<=2);
        });
        UseBlockCallback.EVENT.register((player,world,hand,hit) -> {
            var pos = hit.getBlockPos();
            if (hand != Hand.MAIN_HAND || player.isSpectator()
                    || !world.getBlockState(pos).isOf(Blocks.REINFORCED_DEEPSLATE)) return ActionResult.PASS;
            if (!(player instanceof ServerPlayerEntity p)) return ActionResult.PASS;
            var server = p.getServerWorld().getServer();
            var state = KrakenState.get(server);
            boolean returning = world.getRegistryKey() == VEIL;
            var surface = server.getOverworld();
            if (!returning && world != surface) return ActionResult.PASS;
            String source = returning ? ISLAND : SURFACE;
            if (!state.data.getBoolean("Defeated") || !state.data.contains(source)
                    || pos.asLong()!=state.data.getLong(source)) return ActionResult.PASS;
            if (!returning && p.isSneaking() && net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p,ShrineScene.ID)) {
                int token=ShrineScene.begin(p,state);
                if (token!=0) {
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,new ShrineScene(token));
                    return ActionResult.SUCCESS;
                }
            }
            ServerWorld target = returning ? surface : server.getWorld(VEIL);
            if (target == null || (!returning && (!server.getGameRules().getBoolean(ENTRY)
                    || !prepareIsland(target,state)))) {
                p.sendMessage(Text.translatable("veil.lycanitesreborn.unavailable"),true);
                return ActionResult.FAIL;
            }
            String dest = returning ? SURFACE : ISLAND;
            if (returning && !state.data.contains(dest) && state.data.contains("VeilWreckGate")) {
                dest="VeilWreckGate";
                target=KrakenEncounter.surface(server,state);
            }
            if (!state.data.contains(dest)) return ActionResult.FAIL;
            var gate = BlockPos.fromLong(state.data.getLong(dest));
            var safe = landing(target,gate);
            if (safe == null) {
                p.sendMessage(Text.translatable("veil.lycanitesreborn.blocked"),true);
                return ActionResult.FAIL;
            }
            p.stopRiding();
            p.teleport(target,safe.getX()+.5,safe.getY(),safe.getZ()+.5,p.getYaw(),0);
            if (p.getServerWorld() == target) {
                p.fallDistance = 0;
                String visited = "VeilVisited."+p.getUuid();
                if (!returning) KrakenEncounter.grant(p,"do_you_trust_tomorrow");
                if (!returning && !state.data.contains(visited)) {
                    state.data.putLong(visited,server.getOverworld().getTime());
                    state.markDirty();
                }
                p.sendMessage(Text.translatable(returning ? "veil.lycanitesreborn.home" : "veil.lycanitesreborn.arrival"),true);
            }
            return ActionResult.SUCCESS;
        });
    }

    static BlockPos landing(ServerWorld world, BlockPos gate) {
        for (int ring=1; ring<=2; ring++) {
            for (int dx=-ring; dx<=ring; dx++) for (int dz=-ring; dz<=ring; dz++) {
                if (Math.max(Math.abs(dx),Math.abs(dz))!=ring) continue;
                var pos = gate.add(dx,0,dz);
                if (world.getWorldBorder().contains(pos) && world.isAir(pos) && world.isAir(pos.up())
                        && world.getBlockState(pos.down()).isOf(Blocks.PRISMARINE_BRICKS)) return pos;
            }
        }
        return null;
    }

    static BlockPos vaultBase(BlockPos origin, int index) {
        int lane = index / 5;
        int x = (origin.getX() & ~15) + 8 + ((lane%5)-2)*16;
        int z = (origin.getZ() & ~15) + 8 + ((lane/5)-2)*16;
        return new BlockPos(x, 12 - (index%5)*14, z);
    }

    static void prepareVault(ServerWorld world, KrakenState state) {
        var data = state.data;
        if (world.getRegistryKey()!=World.OVERWORLD || !world.getServer().getGameRules().getBoolean(ENTRY)
                || !data.getBoolean("Defeated") || data.contains(SURFACE) || !data.contains("Anchor")) return;
        // The followers' settlement is a separate discovery. Keep a randomized
        // search region well away from the Kraken's wreck instead of using its anchor.
        if (!data.contains("VaultSearchOrigin")) {
            var wreck=BlockPos.fromLong(data.getLong("Anchor"));
            double angle=world.random.nextDouble()*Math.PI*2;
            int distance=400+world.random.nextInt(801);
            var origin=wreck.add((int)Math.round(Math.cos(angle)*distance),0,
                (int)Math.round(Math.sin(angle)*distance));
            data.putLong("VaultSearchOrigin",origin.asLong());
            state.markDirty();
        }
        var origin = BlockPos.fromLong(data.getLong("VaultSearchOrigin"));
        int cursor = data.contains("VaultCursor") ? data.getInt("VaultCursor") : world.random.nextInt(25)*5;
        for (int attempt=0;attempt<5;attempt++) {
            var base = vaultBase(origin, Math.floorMod(cursor++,125));
            if (!world.isChunkLoaded(base)) continue;
            var site=VairanVillage.site(world,base);
            if (site==null || !excavate(world,base)) continue;
            if (build(world,base,state,SURFACE)) {
                VairanVillage.build(world,state,site);
                data.remove("VaultCursor");
                return;
            }
        }
        data.putInt("VaultCursor",cursor%125);
    }

    // Verify the whole shell before carving. Every position belongs to the same loaded chunk.
    private static boolean excavate(ServerWorld world, BlockPos base) {
        var min=base.add(-5,-1,-5);
        var max=base.add(5,7,5);
        if (world.isOutOfHeightLimit(min) || world.isOutOfHeightLimit(max)
                || !world.getWorldBorder().contains(min) || !world.getWorldBorder().contains(max)) return false;
        for (var pos : BlockPos.iterate(min,max)) {
            var block = world.getBlockState(pos);
            if (!(block.isOf(Blocks.STONE) || block.isOf(Blocks.DEEPSLATE) || block.isOf(Blocks.TUFF)
                    || block.isOf(Blocks.ANDESITE) || block.isOf(Blocks.DIORITE) || block.isOf(Blocks.GRANITE))) return false;
        }
        for (int x=-4;x<=4;x++) for (int z=-4;z<=4;z++) for (int h=0;h<=6;h++) {
            int edge=Math.max(Math.abs(x),Math.abs(z));
            Block block=Blocks.AIR;
            if (h==6 || edge==4) {
                block=h==4 && (x==0 || z==0) ? Blocks.SEA_LANTERN :
                    Math.abs(x*z)==16 ? Blocks.DARK_PRISMARINE : Blocks.DEEPSLATE_TILES;
            } else if (h==0 && edge==3) block=Blocks.PRISMARINE_BRICKS;
            else if (Math.abs(x*z)==9) block=h==2 ? Blocks.SEA_LANTERN : Blocks.CHISELED_DEEPSLATE;
            world.setBlockState(base.add(x,h,z),block.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        return true;
    }

    static boolean prepareIsland(ServerWorld world, KrakenState state) {
        if (state.data.contains(ISLAND)) return true;
        // Bound first-use generation to a single chunk with a raised landing.
        var chunk = world.getChunk(0,0);
        int top = 0;
        for (int x=6;x<=10;x++) for (int z=6;z<=10;z++)
            top = Math.max(top,chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE,x,z)+1);
        return build(world,new BlockPos(8,top==0 ? 88 : top,8),state,ISLAND);
    }

    private static boolean build(ServerWorld world, BlockPos base, KrakenState state, String key) {
        if (world.isOutOfHeightLimit(base) || world.isOutOfHeightLimit(base.up(5))) return false;
        for (var pos : BlockPos.iterate(base.add(-2,0,-2),base.add(2,5,2))) {
            var current = world.getBlockState(pos);
            if (!world.getWorldBorder().contains(pos) || !(current.isAir() || current.isOf(Blocks.WATER))) return false;
        }
        for (int x=-2;x<=2;x++) for (int z=-2;z<=2;z++) {
            Block block = Math.abs(x*z)==4 ? Blocks.SEA_LANTERN : Blocks.PRISMARINE_BRICKS;
            world.setBlockState(base.add(x,0,z),block.getDefaultState());
        }
        for (int side : new int[]{-1,1}) {
            for (int h=1;h<=4;h++) {
                var block = h==3 ? Blocks.SEA_LANTERN : Blocks.BONE_BLOCK;
                world.setBlockState(base.add(side*2,h,0),block.getDefaultState());
            }
            world.setBlockState(base.add(side,4,0),Blocks.CRYING_OBSIDIAN.getDefaultState());
        }
        world.setBlockState(base.up(4),Blocks.SEA_LANTERN.getDefaultState());
        world.setBlockState(base.up(),Blocks.REINFORCED_DEEPSLATE.getDefaultState());
        state.data.putLong(key,base.up().asLong());
        state.markDirty();
        return true;
    }

    private VeilGate() {}
}
