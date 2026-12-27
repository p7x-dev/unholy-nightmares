package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import java.util.UUID;

/** Temporary projections. The save records remaining guards, never their loot or entities. */
final class SealGuard extends PathAwareEntity {
    static final EntityType<SealGuard> TYPE=Registry.register(Registries.ENTITY_TYPE,KrakenEncounter.id("seal_guard"),
        FabricEntityTypeBuilder.create(SpawnGroup.MISC,SealGuard::new).disableSaving().disableSummon()
            .dimensions(EntityDimensions.fixed(.75f,1.3f)).trackRangeBlocks(24).build());
    private UUID owner;
    private int attempt, slot;

    static void register() {
        FabricDefaultAttributeRegistry.register(TYPE,PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH,28)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE,5)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.29));
    }

    SealGuard(EntityType<? extends SealGuard> type,World world) {
        super(type,world);
        setPersistent();
        disableExperienceDropping();
        setCanPickUpLoot(false);
    }

    @Override protected void initGoals() { goalSelector.add(1,new MeleeAttackGoal(this,1,true)); }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropXp() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeSpectated(ServerPlayerEntity player) { return player.getUuid().equals(owner); }
    @Override public boolean canTarget(LivingEntity other) { return other.getUuid().equals(owner) && super.canTarget(other); }
    @Override public boolean damage(DamageSource source,float amount) {
        return source.getAttacker() instanceof ServerPlayerEntity p && p.getUuid().equals(owner) && super.damage(source,amount);
    }

    private boolean active(NbtCompound m) {
        return m.getInt("Attempts")==attempt && m.getBoolean("Present") && m.getInt("Focus")>0
            && getUuid().equals(id(m,slot));
    }

    @Override protected void mobTick() {
        if (age%10==0 && getWorld() instanceof ServerWorld world) {
            var state=KrakenState.get(world.getServer());
            var p=world.getServer().getPlayerManager().getPlayer(owner);
            if (p==null || !PalaceTrial.inside(p,state) || !active(state.data.getCompound(PalaceTrial.KEY+owner))
                    || squaredDistanceTo(p)>16*16) {
                discard();
                return;
            }
            if (canTarget(p)) setTarget(p);
        }
        super.mobTick();
    }

    @Override public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!(getWorld() instanceof ServerWorld world)) return;
        var state=KrakenState.get(world.getServer());
        var m=state.data.getCompound(PalaceTrial.KEY+owner);
        if (!active(m)) return;
        m.remove("Guard"+slot);
        m.putInt("Wave",m.getInt("Wave") & ~(1<<slot));
        state.markDirty();
        if (m.getInt("Wave")==0 && source.getAttacker() instanceof ServerPlayerEntity p) {
            PalaceTrial.say(p,"cleared",m.getInt("Round"));
            if (m.getInt("Round")==3) PalaceTrial.prompt(p,m);
        }
    }

    private static UUID id(NbtCompound m,int i) {
        String key="Guard"+i;
        return m.containsUuid(key) ? m.getUuid(key) : null;
    }

    static void clear(ServerPlayerEntity p,NbtCompound m) {
        for (int i=0;i<3;i++) {
            UUID uuid=id(m,i);
            if (uuid!=null && p.getServerWorld().getEntity(uuid) instanceof SealGuard guard && p.getUuid().equals(guard.owner))
                guard.discard();
            m.remove("Guard"+i);
        }
        m.remove("Wave");
    }

    static void spawn(ServerPlayerEntity p,KrakenState state,NbtCompound m) {
        var world=p.getServerWorld();
        var center=BlockPos.fromLong(state.data.getLong("PalaceDoor"));
        for (int i=0;i<3;i++) {
            if ((m.getInt("Wave") & (1<<i))==0) continue;
            var uuid=id(m,i);
            if (uuid!=null && world.getEntity(uuid) instanceof SealGuard existing && existing.isAlive()) continue;
            for (int step=0;step<6;step++) {
                int point=(i+step)%6;
                var at=center.add(4*(point%3-1),1,point<3 ? -2 : 2);
                if (!world.isAir(at) || !world.isAir(at.up()) || !world.getBlockState(at.down()).isSolidBlock(world,at.down())
                        || p.squaredDistanceTo(at.getX()+.5,at.getY(),at.getZ()+.5)<2) continue;
                var guard=new SealGuard(TYPE,world);
                guard.owner=p.getUuid();
                guard.attempt=m.getInt("Attempts");
                guard.slot=i;
                guard.refreshPositionAndAngles(at,0,0);
                if (!world.isSpaceEmpty(guard) || !world.spawnEntity(guard)) continue;
                m.putUuid("Guard"+i,guard.getUuid());
                state.markDirty();
                break;
            }
        }
    }

    // Only the floor's appearance changes. Restore actual block states, including any pack overrides.
    static void floor(ServerPlayerEntity p,KrakenState state,int round) {
        var center=BlockPos.fromLong(state.data.getLong("PalaceDoor"));
        for (int i=1;i<=3;i++) for (int x=-4;x<=4;x++) {
            var pos=center.add(x,0,2*i-4);
            var original=p.getWorld().getBlockState(pos);
            var projected=i<=round && original.isOf(Blocks.POLISHED_BLACKSTONE_BRICKS)
                ? (Math.abs(x)==3 ? Blocks.SEA_LANTERN : Blocks.CRYING_OBSIDIAN).getDefaultState() : original;
            p.networkHandler.sendPacket(new BlockUpdateS2CPacket(pos,projected));
        }
    }
}
