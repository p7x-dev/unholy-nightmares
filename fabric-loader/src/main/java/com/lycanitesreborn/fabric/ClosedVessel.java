package com.lycanitesreborn.fabric;

import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class ClosedVessel extends Item {
    ClosedVessel() {
        super(new Settings().maxCount(1));
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (user instanceof ServerPlayerEntity player) {
            var state=KrakenState.get(player.getServerWorld().getServer());
            var memory=state.data.getCompound(PalaceTrial.KEY+player.getUuid());
            if (!memory.containsUuid("Daisy")) {
                player.sendMessage(Text.translatable("vessel.lycanitesreborn.unbound"),true);
            } else {
                var entity=player.getServerWorld().getEntity(memory.getUuid("Daisy"));
                if (entity instanceof WolfEntity dog && dog.isAlive() && player.getUuid().equals(dog.getOwnerUuid())
                        && !player.isSneaking() && !dog.hasVehicle() && !dog.isLeashed()) {
                    dog.setSitting(false);
                    if (dog.squaredDistanceTo(player)>36) dog.tryTeleportToOwner();
                    dog.getNavigation().startMovingTo(player,1.2);
                    dog.heal(8);
                    player.getItemCooldownManager().set(this,20*30);
                    player.sendMessage(Text.translatable("vessel.lycanitesreborn.called"),true);
                } else {
                    var pos=entity==null ? BlockPos.fromLong(memory.getLong("DaisyPos")) : entity.getBlockPos();
                    var dimension=entity==null ? memory.getString("DaisyWorld") : world.getRegistryKey().getValue().toString();
                    player.sendMessage(Text.translatable("vessel.lycanitesreborn.last",dimension,
                        pos.getX(),pos.getY(),pos.getZ()),false);
                }
            }
        }
        return TypedActionResult.success(user.getStackInHand(hand),world.isClient);
    }
}
