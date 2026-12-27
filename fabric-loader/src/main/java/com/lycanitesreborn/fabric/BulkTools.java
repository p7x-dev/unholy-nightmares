package com.lycanitesreborn.fabric;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.item.AxeItem;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.text.Text;

/** Vein mining and tree felling for existing pickaxes and axes. */
final class BulkTools {
    record ToggleSmelt(boolean trigger) implements CustomPayload {
        static final Id<ToggleSmelt> ID = new Id<>(Identifier.of(LycanitesFabric.MOD_ID, "toggle_infernal_smelt"));
        static final PacketCodec<RegistryByteBuf, ToggleSmelt> CODEC = PacketCodec.tuple(
            PacketCodecs.BOOL, ToggleSmelt::trigger, ToggleSmelt::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);
    private static final Direction[] DIRECTIONS = Direction.values();

    static void register() {
        PayloadTypeRegistry.playC2S().register(ToggleSmelt.ID, ToggleSmelt.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ToggleSmelt.ID, (packet, context) -> {
            if (!packet.trigger()) return;
            if (!(context.player().getMainHandStack().getItem() instanceof PickaxeItem)) return;
            var server = context.player().getServer();
            var state = KrakenState.get(server);
            var memory = VairanMemory.get(state, context.player().getUuid());
            int mode = (memory.getInt("PickaxeMode") + 1) % 4;
            memory.putInt("PickaxeMode", mode);
            state.markDirty();
            context.player().sendMessage(Text.translatable("tool.lycanitesreborn.mode_" + mode), true);
        });
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity serverPlayer)
                    || ACTIVE.get()) return;
            var tool = player.getMainHandStack();
            int mode = VairanMemory.get(KrakenState.get(serverPlayer.getServer()), serverPlayer.getUuid())
                .getInt("PickaxeMode");
            boolean autoSmelt = mode == 2 || mode == 3;
            boolean veinMining = mode == 1 || mode == 3;
            if (autoSmelt && isOre(state)) smeltDrops(serverWorld, pos);
            if (tool.getItem() instanceof PickaxeItem && isOre(state)) {
                String pickaxeId = Registries.ITEM.getId(tool.getItem()).getPath();
                if (Registries.ITEM.getId(tool.getItem()).getNamespace().equals(LycanitesFabric.MOD_ID)
                        && pickaxeId.endsWith("pickaxe")) recordOreMined(serverPlayer, 1);
            }
            if (tool.getItem() instanceof PickaxeItem && veinMining && BulkToolConfig.veinMiningEnabled && isOre(state)) {
                ACTIVE.set(true);
                try { recordOreMined(serverPlayer, mineVein(serverWorld, serverPlayer, pos, state, tool, autoSmelt)); }
                finally { ACTIVE.set(false); }
            } else if (tool.getItem() instanceof AxeItem && BulkToolConfig.treeFellingEnabled
                    && state.isIn(BlockTags.LOGS)) {
                ACTIVE.set(true);
                try { fellTree(serverWorld, serverPlayer, pos, tool); }
                finally { ACTIVE.set(false); }
            }
        });
    }

    private static int mineVein(ServerWorld world, ServerPlayerEntity player, BlockPos origin,
                                 BlockState brokenState, ItemStack tool, boolean autoSmelt) {
        int limit = BulkToolConfig.maxVeinBlocks;
        if (limit <= 1) return 0;
        var queue = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        queue.add(origin.toImmutable());
        visited.add(origin.toImmutable());
        int mined = 1;
        while (!queue.isEmpty() && mined < limit && !tool.isEmpty()) {
            BlockPos current = queue.removeFirst();
            for (Direction direction : DIRECTIONS) {
                BlockPos next = current.offset(direction);
                if (!visited.add(next) || !world.isChunkLoaded(next)) continue;
                if (!world.getBlockState(next).isOf(brokenState.getBlock())) continue;
                if (world.breakBlock(next, true, player)) {
                    if (autoSmelt) smeltDrops(world, next);
                    tool.damage(1, player, net.minecraft.entity.EquipmentSlot.MAINHAND);
                    mined++;
                    queue.addLast(next.toImmutable());
                    if (mined >= limit || tool.isEmpty()) break;
                }
            }
        }
        return mined - 1;
    }

    static void recordOreMined(ServerPlayerEntity player, int amount) {
        if (amount <= 0) return;
        var saved = VairanMemory.get(KrakenState.get(player.getServer()), player.getUuid());
        long total = saved.getLong("ModOreBlocksMined") + amount;
        saved.putLong("ModOreBlocksMined", total);
        KrakenState.get(player.getServer()).markDirty();
        if (total >= 1_000_000) grant(player, "dungeon/misanthropy");
    }

    static void grant(ServerPlayerEntity player, String path) {
        var advancement = player.getServer().getAdvancementLoader().get(Identifier.of(LycanitesFabric.MOD_ID, path));
        if (advancement != null) player.getAdvancementTracker().grantCriterion(advancement, "earned");
    }

    private static void fellTree(ServerWorld world, ServerPlayerEntity player, BlockPos origin,
                                 net.minecraft.item.ItemStack tool) {
        int limit = BulkToolConfig.maxTreeBlocks;
        if (limit <= 1) return;
        var queue = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        queue.add(origin.toImmutable());
        visited.add(origin.toImmutable());
        while (!queue.isEmpty() && visited.size() < limit) {
            BlockPos current = queue.removeFirst();
            for (Direction direction : DIRECTIONS) {
                BlockPos next = current.offset(direction);
                if (Math.abs(next.getX() - origin.getX()) > 12 || Math.abs(next.getZ() - origin.getZ()) > 12
                        || next.getY() < origin.getY() - 2 || next.getY() > origin.getY() + 32
                        || !world.isChunkLoaded(next) || visited.contains(next)) continue;
                if (world.getBlockState(next).isIn(BlockTags.LOGS)) {
                    visited.add(next.toImmutable());
                    queue.addLast(next.toImmutable());
                    if (visited.size() >= limit) break;
                }
            }
        }
        visited.remove(origin);
        if (visited.isEmpty() || !hasNearbyLeaves(world, visited)) return;
        for (BlockPos log : visited) {
            if (tool.isEmpty()) break;
            if (world.getBlockState(log).isIn(BlockTags.LOGS) && world.breakBlock(log, true, player))
                tool.damage(1, player, net.minecraft.entity.EquipmentSlot.MAINHAND);
        }
    }

    private static boolean hasNearbyLeaves(ServerWorld world, Set<BlockPos> logs) {
        for (BlockPos log : logs) {
            for (BlockPos leaf : BlockPos.iterateOutwards(log, 2, 2, 2)) {
                if (world.isChunkLoaded(leaf) && world.getBlockState(leaf).isIn(BlockTags.LEAVES)) return true;
            }
        }
        return false;
    }

    private static boolean isOre(BlockState state) {
        return state.isIn(BlockTags.PICKAXE_MINEABLE)
            && Registries.BLOCK.getId(state.getBlock()).getPath().endsWith("_ore");
    }

    private static void smeltDrops(ServerWorld world, BlockPos pos) {
        var area = new Box(pos).expand(.45);
        for (var item : world.getEntitiesByClass(ItemEntity.class, area, entity -> entity.age <= 2)) {
            ItemStack stack = item.getStack();
            if (stack.isEmpty()) continue;
            var input = new SingleStackRecipeInput(stack.copyWithCount(1));
            var recipe = world.getRecipeManager().getFirstMatch(RecipeType.SMELTING, input, world);
            if (recipe.isEmpty()) continue;
            ItemStack cooked = recipe.get().value().craft(input, world.getRegistryManager());
            if (cooked.isEmpty()) continue;
            cooked.setCount(cooked.getCount() * stack.getCount());
            item.setStack(cooked);
        }
    }

    private BulkTools() { }
}
