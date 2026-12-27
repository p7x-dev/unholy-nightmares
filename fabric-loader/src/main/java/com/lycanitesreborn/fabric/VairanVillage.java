package com.lycanitesreborn.fabric;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

final class VairanVillage {
    static final String SITE = "VairanVillage";

    static BlockPos site(ServerWorld world, BlockPos base) {
        int top = world.getBottomY();
        int low = world.getTopY();
        for (int x=-7;x<=7;x++) for (int z=-7;z<=7;z++) {
            int y=world.getTopY(Heightmap.Type.WORLD_SURFACE,base.getX()+x,base.getZ()+z);
            top=Math.max(top,y);
            low=Math.min(low,y);
        }
        var site=base.withY(top);
        if (top-low>3 || top<=base.getY()+8 || world.isOutOfHeightLimit(top+6)
                || !world.getWorldBorder().contains(site.add(-7,0,-7))
                || !world.getWorldBorder().contains(site.add(7,0,7))) return null;
        return site;
    }

    private static void place(ServerWorld w,BlockPos pos,Block block) {
        w.setBlockState(pos,block.getDefaultState(),Block.NOTIFY_LISTENERS);
    }

    static void build(ServerWorld w,KrakenState state,BlockPos c) {
        for (int x=-7;x<=7;x++) for (int z=-7;z<=7;z++) {
            var floor=c.add(x,0,z);
            place(w,floor,Math.abs(x)<=1 || Math.abs(z)<=1 ? Blocks.DARK_PRISMARINE : Blocks.SPRUCE_PLANKS);
            if (Math.max(Math.abs(x),Math.abs(z))==7 && Math.min(Math.abs(x),Math.abs(z))>1)
                place(w,floor.up(),Blocks.SPRUCE_FENCE);
            if (Math.abs(x)%3==0 && Math.abs(z)%3==0)
                for (int n=1;n<=10 && (w.isAir(floor.down(n)) || w.getBlockState(floor.down(n)).isOf(Blocks.WATER));n++)
                    place(w,floor.down(n),Blocks.SPRUCE_LOG);
        }
        int market=w.random.nextInt(4);
        for (int i=0;i<4;i++) {
            int sx=i%2==0 ? -1 : 1, sz=i<2 ? -1 : 1;
            var house=c.add(sx*4,0,sz*4);
            for (int x=-2;x<=2;x++) for (int z=-2;z<=2;z++) {
                boolean corner=Math.abs(x)==2 && Math.abs(z)==2;
                boolean edge=Math.abs(x)==2 || Math.abs(z)==2;
                for (int h=1;h<=3;h++) {
                    if (corner) place(w,house.add(x,h,z),Blocks.STRIPPED_SPRUCE_LOG);
                    else if (i!=market && edge && !(x==0 && z==-2*sz && h<=2))
                        place(w,house.add(x,h,z),h==2 && (x==0 || z==0) ? Blocks.CYAN_STAINED_GLASS : Blocks.SPRUCE_PLANKS);
                }
                place(w,house.add(x,4,z),edge ? Blocks.DEEPSLATE_TILES : Blocks.PRISMARINE_BRICKS);
            }
            place(w,house.up(5),Blocks.SEA_LANTERN);
            place(w,house.add(1,1,1),i==market ? Blocks.BARREL : Blocks.LECTERN);
            place(w,house.add(-1,1,1),Blocks.LANTERN);
            var villager=EntityType.VILLAGER.create(w);
            if (villager!=null) {
                villager.refreshPositionAndAngles(house.getX()+.5,house.getY()+1,house.getZ()+.5,sz>0?180:0,0);
                villager.setCustomName(Text.translatable("story.lycanitesreborn.follower"));
                villager.setPersistent();
                w.spawnEntity(villager);
            }
        }
        place(w,c.up(),Blocks.CHISELED_DEEPSLATE);
        place(w,c.up(2),Blocks.SEA_LANTERN);
        place(w,c.up(3),Blocks.AMETHYST_CLUSTER);
        state.data.putLong(SITE,c.asLong());
        state.markDirty();
    }

    static void tick(ServerWorld w,KrakenState state,BlockPos gate) {
        if (!w.isChunkLoaded(gate)) return;
        if (!state.data.contains(SITE)) {
            var site=site(w,gate.down());
            if (site==null) return;
            build(w,state,site);
        }
        if (w.getTime()%40!=0) return;
        var c=BlockPos.fromLong(state.data.getLong(SITE));
        for (var p:w.getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double distance=p.squaredDistanceTo(c.getX()+.5,c.getY()+1,c.getZ()+.5);
            if (distance<144) KrakenEncounter.grant(p,"on_the_way");
            if (distance<25) KrakenEncounter.grant(p,"the_prayers");
        }
    }
}
