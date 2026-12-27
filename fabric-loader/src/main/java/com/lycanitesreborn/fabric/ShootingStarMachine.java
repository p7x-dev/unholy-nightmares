package com.lycanitesreborn.fabric;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.World;

/** Persistent, unbounded resource ledger for The Shooting Star. */
public final class ShootingStarMachine extends BlockWithEntity {
    public record MachineAction(long position, int action) implements CustomPayload {
        public static final Id<MachineAction> ID = new Id<>(Identifier.of(LycanitesFabric.MOD_ID, "shooting_star_action"));
        public static final PacketCodec<RegistryByteBuf, MachineAction> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_LONG, MachineAction::position, PacketCodecs.VAR_INT, MachineAction::action, MachineAction::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    static void register() {
        PayloadTypeRegistry.playC2S().register(MachineAction.ID, MachineAction.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MachineAction.ID, (packet, context) -> {
            BlockPos pos=BlockPos.fromLong(packet.position());
            var player=context.player();
            if (player.squaredDistanceTo(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64
                    || !(player.getWorld().getBlockEntity(pos) instanceof MachineEntity machine)) return;
            if (machine.owner != null && !machine.owner.equals(player.getUuid()) && !player.hasPermissionLevel(2)) return;
            switch (packet.action()) {
                case 0 -> machine.active=!machine.active;
                case 1 -> machine.smelting=!machine.smelting;
                case 2 -> machine.collect(player);
                case 3 -> machine.radius = machine.radius == 8 ? 12 : machine.radius == 12 ? 16 : 8;
                case 4 -> machine.filter = (machine.filter + 1) % 3;
                default -> { return; }
            }
            machine.markDirty();
            if (packet.action() == 3) player.sendMessage(net.minecraft.text.Text.translatable("machine.lycanitesreborn.range_changed", machine.radius), true);
            else if (packet.action() == 4) player.sendMessage(net.minecraft.text.Text.translatable("machine.lycanitesreborn.filter_changed", net.minecraft.text.Text.translatable("machine.lycanitesreborn.filter."+machine.filter)), true);
            else player.sendMessage(net.minecraft.text.Text.translatable("machine.lycanitesreborn.action_done"), true);
        });
    }
    private static final com.mojang.serialization.MapCodec<ShootingStarMachine> CODEC = Block.createCodec(ShootingStarMachine::new);
    public ShootingStarMachine(Settings settings) { super(settings); }
    @Override protected com.mojang.serialization.MapCodec<? extends BlockWithEntity> getCodec() { return CODEC; }
    @Override protected void appendProperties(StateManager.Builder<net.minecraft.block.Block, BlockState> builder) { }
    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new MachineEntity(pos, state);
    }
    @Override public void onPlaced(World world, BlockPos pos, BlockState state,
            net.minecraft.entity.LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!world.isClient && placer instanceof net.minecraft.server.network.ServerPlayerEntity player) {
            if (world.getBlockEntity(pos) instanceof MachineEntity machine) machine.owner = player.getUuid();
            BulkTools.grant(player, "dungeon/the_shooting_star");
            if (world instanceof ServerWorld serverWorld) machineScanPulse(serverWorld, pos);
        }
    }
    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos,
            net.minecraft.entity.player.PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (world.getBlockEntity(pos) instanceof MachineEntity machine) {
            if (machine.owner != null && !machine.owner.equals(player.getUuid())
                    && !(player instanceof net.minecraft.server.network.ServerPlayerEntity serverPlayer && serverPlayer.hasPermissionLevel(2)))
                return ActionResult.CONSUME;
            if (player.isSneaking() && player.getMainHandStack().isEmpty()) machine.collect(player);
            else if (player.isSneaking()) machine.smelting = !machine.smelting;
            else machine.active = !machine.active;
            machine.markDirty();
            player.sendMessage(net.minecraft.text.Text.translatable(machine.active
                ? "machine.lycanitesreborn.shooting_star_started" : "machine.lycanitesreborn.shooting_star_stopped"), true);
        }
        return ActionResult.CONSUME;
    }
    private static void machineScanPulse(ServerWorld world, BlockPos origin) {
        int shown = 0;
        for (BlockPos target : BlockPos.iterate(origin.add(-24,-12,-24), origin.add(24,12,24))) {
            if (!world.isChunkLoaded(target)) continue;
            var id = Registries.BLOCK.getId(world.getBlockState(target).getBlock());
            if (!id.getPath().endsWith("_ore")) continue;
            double sx=origin.getX()+.5, sy=origin.getY()+.65, sz=origin.getZ()+.5;
            double tx=target.getX()+.5, ty=target.getY()+.5, tz=target.getZ()+.5;
            for (int step=0;step<=16;step++) {
                double t=step/16.0;
                world.spawnParticles(ParticleTypes.END_ROD, sx+(tx-sx)*t, sy+(ty-sy)*t, sz+(tz-sz)*t, 1, 0,0,0,0);
            }
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, tx,ty,tz, 12,.2,.2,.2,.04);
            if (++shown >= 48) break;
        }
    }
    @Override public BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state,
            BlockEntityType<T> type) {
        if (world.isClient || type != LycanitesFabric.SHOOTING_STAR_TYPE) return null;
        return (w, p, s, entity) -> ((MachineEntity) entity).tick((ServerWorld) w);
    }

    public static final class MachineEntity extends BlockEntity {
        private boolean active;
        private boolean smelting;
        private int radius = 8;
        private int filter;
        private int cooldown;
        private java.util.UUID owner;
        private final LinkedHashMap<String, Long> stored = new LinkedHashMap<>();
        MachineEntity(BlockPos pos, BlockState state) { super(LycanitesFabric.SHOOTING_STAR_TYPE, pos, state); }
        void tick(ServerWorld world) {
            if (!active || ++cooldown < 30) return;
            cooldown = 0;
            BlockPos target = findOre(world);
            if (target == null) { active = false; markDirty(); return; }
            double sx = pos.getX()+.5, sy=pos.getY()+.8, sz=pos.getZ()+.5;
            double tx = target.getX()+.5, ty=target.getY()+.5, tz=target.getZ()+.5;
            for (int i=0;i<12;i++) {
                double t=i/12.0;
                world.spawnParticles(ParticleTypes.END_ROD, sx+(tx-sx)*t, sy+(ty-sy)*t, sz+(tz-sz)*t, 1, .02,.02,.02,.01);
                if (i%3==0) world.spawnParticles(ParticleTypes.FIREWORK, sx+(tx-sx)*t, sy+(ty-sy)*t, sz+(tz-sz)*t, 1, 0,0,0,0);
            }
            var drops = Block.getDroppedStacks(world.getBlockState(target), world, target, world.getBlockEntity(target), null, ItemStack.EMPTY);
            world.setBlockState(target, net.minecraft.block.Blocks.AIR.getDefaultState(), 3);
            for (ItemStack drop : drops) {
                ItemStack output = smelting ? smelt(world, drop) : drop;
                if (!output.isEmpty()) stored.merge(Registries.ITEM.getId(output.getItem()).toString(), (long)output.getCount(), Long::sum);
            }
            if (owner != null && world.getServer().getPlayerManager().getPlayer(owner) instanceof net.minecraft.server.network.ServerPlayerEntity player)
                BulkTools.recordOreMined(player, 1);
            markDirty();
        }
        private BlockPos findOre(ServerWorld world) {
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.iterate(pos.add(-radius,-radius,-radius), pos.add(radius,radius,radius))) {
                if (!world.isChunkLoaded(p) || p.equals(pos)) continue;
                var id=Registries.BLOCK.getId(world.getBlockState(p).getBlock());
                if (filter == 1 && !id.getNamespace().equals("minecraft")) continue;
                if (filter == 2 && id.getNamespace().equals("minecraft")) continue;
                if (!id.getPath().endsWith("_ore") || !world.getBlockState(p).isIn(net.minecraft.registry.tag.BlockTags.PICKAXE_MINEABLE)) continue;
                double distance=p.getSquaredDistance(pos);
                if (distance<bestDistance) { best=p.toImmutable(); bestDistance=distance; }
            }
            return best;
        }
        private void collect(net.minecraft.entity.player.PlayerEntity player) {
            for (var entry : new java.util.ArrayList<>(stored.entrySet())) {
                var id=Identifier.tryParse(entry.getKey());
                if (id==null || !Registries.ITEM.containsId(id)) continue;
                var item=Registries.ITEM.get(id);
                long remaining=entry.getValue();
                while (remaining>0) {
                    int amount=(int)Math.min(remaining,item.getMaxCount());
                    ItemStack stack=new ItemStack(item,amount);
                    player.getInventory().insertStack(stack);
                    int inserted=amount-stack.getCount();
                    remaining-=inserted;
                    if (stack.isEmpty()) continue;
                    break;
                }
                if (remaining==0) stored.remove(entry.getKey());
                else stored.put(entry.getKey(),remaining);
            }
            markDirty();
        }
        private ItemStack smelt(ServerWorld world, ItemStack input) {
            var recipe=world.getRecipeManager().getFirstMatch(net.minecraft.recipe.RecipeType.SMELTING,
                new net.minecraft.recipe.input.SingleStackRecipeInput(input.copyWithCount(1)), world);
            if (recipe.isEmpty()) return input;
            ItemStack cooked=recipe.get().value().craft(new net.minecraft.recipe.input.SingleStackRecipeInput(input.copyWithCount(1)), world.getRegistryManager());
            cooked.setCount(cooked.getCount()*input.getCount()); return cooked;
        }
        /** Extracts one requested item type at a time; the internal ledger has no slot or stack cap. */
        public Map<String,Long> snapshot() { return Map.copyOf(stored); }
        public long take(String id) { Long value=stored.remove(id); markDirty(); return value==null?0:value; }
        @Override protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            super.readNbt(nbt, lookup); active=nbt.getBoolean("Active"); smelting=nbt.getBoolean("Smelting");
            radius=nbt.contains("Radius")?Math.max(8,Math.min(16,nbt.getInt("Radius"))):8;
            filter=nbt.contains("OreFilter")?Math.floorMod(nbt.getInt("OreFilter"),3):0;
            if (nbt.containsUuid("Owner")) owner=nbt.getUuid("Owner");
            stored.clear(); NbtList list=nbt.getList("Stored", NbtCompound.COMPOUND_TYPE);
            for (int i=0;i<list.size();i++) { NbtCompound item=list.getCompound(i); stored.put(item.getString("id"),item.getLong("count")); }
        }
        @Override protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            super.writeNbt(nbt, lookup); nbt.putBoolean("Active",active); nbt.putBoolean("Smelting",smelting);
            nbt.putInt("Radius",radius); nbt.putInt("OreFilter",filter);
            if (owner!=null) nbt.putUuid("Owner",owner);
            NbtList list=new NbtList(); stored.forEach((id,count)->{ NbtCompound item=new NbtCompound(); item.putString("id",id); item.putLong("count",count); list.add(item); }); nbt.put("Stored",list);
        }
    }
}
