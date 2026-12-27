package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;

final class BellkeeperArena {
    static final String CENTER = "BellkeeperArena";
    private static final GameRules.Key<GameRules.BooleanRule> ENABLED = GameRuleRegistry.register(
        "unholyBellkeeper",GameRules.Category.MOBS,GameRuleFactory.createBooleanRule(true));

    static void register() {
        Bellkeeper.register();
        PlayerBlockBreakEvents.BEFORE.register((world,player,pos,block,entity) -> {
            if (world.getRegistryKey()!=VeilGate.VEIL || player.isCreative() || !(world instanceof ServerWorld w)) return true;
            var data=KrakenState.get(w.getServer()).data;
            if (!data.contains(CENTER)) return true;
            var c=BlockPos.fromLong(data.getLong(CENTER));
            return pos.getY()<c.getY() || pos.getY()>c.getY()+1 || c.getSquaredDistance(pos)>50;
        });
        UseBlockCallback.EVENT.register((player,world,hand,hit) -> {
            if (hand!=Hand.MAIN_HAND || world.getRegistryKey()!=VeilGate.VEIL || player.isSpectator()
                    || !(player instanceof ServerPlayerEntity p) || !(world instanceof ServerWorld w)) return ActionResult.PASS;
            var state=KrakenState.get(w.getServer());
            var data=state.data;
            if (!data.getBoolean("Defeated") || !data.contains(VeilGate.ISLAND)) return ActionResult.PASS;
            var pos=hit.getBlockPos();
            var island=BlockPos.fromLong(data.getLong(VeilGate.ISLAND));
            if (data.contains(CENTER)) {
                var c=BlockPos.fromLong(data.getLong(CENTER));
                if (pos.equals(c.south(6).up())) {
                    var dest=VeilGate.landing(w,island);
                    if (dest!=null) move(p,w,dest);
                    else p.sendMessage(Text.translatable("veil.lycanitesreborn.blocked"),true);
                    return ActionResult.SUCCESS;
                }
                if (data.containsUuid("Bellkeeper") && w.getEntity(data.getUuid("Bellkeeper")) instanceof Bellkeeper boss
                        && boss.release(p,pos)) return ActionResult.SUCCESS;
            }
            if (!pos.equals(island) || !p.getMainHandStack().isOf(Registries.ITEM.get(KrakenEncounter.id("oblivion_crystal"))))
                return ActionResult.PASS;
            if (!w.getGameRules().getBoolean(ENABLED)) return ActionResult.FAIL;
            if (!enter(w,state,p)) {
                p.sendMessage(Text.translatable("bellkeeper.lycanitesreborn.closed"),true);
                return ActionResult.FAIL;
            }
            return ActionResult.SUCCESS;
        });
    }

    private static void move(ServerPlayerEntity p,ServerWorld world,BlockPos pos) {
        p.stopRiding();
        p.teleport(world,pos.getX()+.5,pos.getY(),pos.getZ()+.5,180,0);
        p.fallDistance=0;
    }

    static boolean enter(ServerWorld world, KrakenState state, ServerPlayerEntity player) {
        var data=state.data;
        if (world.getRegistryKey()!=VeilGate.VEIL || !data.getBoolean("Defeated") || !data.contains(VeilGate.ISLAND)) return false;
        if (!data.contains(CENTER) && !build(world,state)) return false;
        var center=BlockPos.fromLong(data.getLong(CENTER));
        var entry=center.south(5).up();
        if (!world.isAir(entry) || !world.isAir(entry.up()) || !world.getBlockState(entry.down()).isSolidBlock(world,entry.down()))
            return false;
        if (!data.containsUuid("Bellkeeper") && !data.getBoolean("BellkeeperVictory."+player.getUuid())) {
            var boss=new Bellkeeper(Bellkeeper.TYPE,world);
            boss.anchor(center);
            if (!world.isSpaceEmpty(boss) || !world.spawnEntity(boss)) return false;
            data.putUuid("Bellkeeper",boss.getUuid());
            state.markDirty();
        }
        if (data.getBoolean("BellkeeperDefeated")) openRoad(world,state);
        move(player,world,entry);
        if (!VairanMemory.get(state,player.getUuid()).getBoolean("BellkeeperSceneSeen"))
            StoryCutscene.start(player,StoryCutscene.Type.BELLKEEPER,null);
        KrakenEncounter.grant(player,"bell_tolls");
        player.sendMessage(Text.translatable("bellkeeper.lycanitesreborn.arena"),true);
        return true;
    }

    // One chunk above the arrival arch. Never excavate terrain or player builds.
    private static boolean build(ServerWorld world,KrakenState state) {
        var gate=BlockPos.fromLong(state.data.getLong(VeilGate.ISLAND));
        var chunk=world.getChunk(gate.getX()>>4,gate.getZ()>>4);
        int y=gate.getY()+24;
        for(int x=1;x<=15;x++) for(int z=1;z<=15;z++)
            y=Math.max(y,chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE,x,z)+3);
        if (world.isOutOfHeightLimit(y+9)) return false;
        var c=new BlockPos(gate.getX(),y,gate.getZ());
        for(var pos : BlockPos.iterate(c.add(-7,0,-7),c.add(7,9,7))) {
            if (!world.getWorldBorder().contains(pos) || !world.isAir(pos)) return false;
        }
        for(int x=-7;x<=7;x++) for(int z=-7;z<=7;z++) {
            int r=x*x+z*z;
            if (r>56) continue;
            var floor=c.add(x,0,z);
            Block stone = r>=48 ? Blocks.CHISELED_POLISHED_BLACKSTONE
                : r>=13 && r<=20 ? Blocks.SHROOMLIGHT
                : Math.abs(x)<=1 || Math.abs(z)<=1 ? Blocks.RED_NETHER_BRICKS
                : Blocks.POLISHED_BLACKSTONE_BRICKS;
            world.setBlockState(floor,stone.getDefaultState(),Block.NOTIFY_LISTENERS);
            if (r>=45) world.setBlockState(floor.up(),Blocks.POLISHED_BLACKSTONE_BRICK_WALL.getDefaultState());
            if (Math.abs(x)==5 && Math.abs(z)==5) {
                for (int h=1;h<=6;h++) world.setBlockState(floor.up(h),
                    (h==5 ? Blocks.SEA_LANTERN : Blocks.BONE_BLOCK).getDefaultState());
                world.setBlockState(floor.up(7),Blocks.SOUL_LANTERN.getDefaultState());
            }
        }
        world.setBlockState(c.west(5).up(),Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState());
        world.setBlockState(c.east(5).up(),Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState());
        world.setBlockState(c.south(6).up(),Blocks.REINFORCED_DEEPSLATE.getDefaultState());
        state.data.putLong(CENTER,c.asLong());
        state.markDirty();
        return true;
    }

    // The north span and the palace entrance occupy one adjoining chunk.
    static void openRoad(ServerWorld world, KrakenState state) {
        var data=state.data;
        if (!data.getBoolean("BellkeeperDefeated") || data.contains("PalaceDoor") || !data.contains(CENTER)) return;
        var c=BlockPos.fromLong(data.getLong(CENTER));
        var door=c.north(18);
        world.getChunk(door);
        for (var pos : BlockPos.iterate(c.north(8).west(6),door.north(4).east(6).up(9))) {
            if (!world.getWorldBorder().contains(pos) || !world.isAir(pos)) return;
        }
        for (int x=-6;x<=6;x++) for (int d=8;d<=22;d++) {
            int side=Math.abs(x);
            if (d<14 && side>2) continue;
            var at=c.north(d).east(x);
            world.setBlockState(at,(side==0 ? Blocks.RED_NETHER_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS).getDefaultState());
            if (d<14 && side==2) world.setBlockState(at.up(),Blocks.POLISHED_BLACKSTONE_BRICK_WALL.getDefaultState());
            if (d<14) continue;
            if (side==6 || d==22 || (d==14 && side>2)) {
                for (int h=1;h<=7;h++) world.setBlockState(at.up(h),
                    (h==5 ? Blocks.SHROOMLIGHT : h==2 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS).getDefaultState());
            }
            if (d==14 && side==3) {
                world.setBlockState(at.up(8),Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState());
                world.setBlockState(at.up(9),Blocks.SOUL_LANTERN.getDefaultState());
            }
            world.setBlockState(at.up(7),(side==0 ? Blocks.SHROOMLIGHT : Blocks.BLACKSTONE).getDefaultState());
        }
        for (int x=-1;x<=1;x++) {
            var barrier=c.north(7).east(x).up();
            if (world.getBlockState(barrier).isOf(Blocks.POLISHED_BLACKSTONE_BRICK_WALL))
                world.removeBlock(barrier,false);
        }
        data.putLong("PalaceDoor",door.asLong());
        state.markDirty();
    }

    private BellkeeperArena() {}
}
