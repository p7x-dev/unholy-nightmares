package com.lycanitesreborn.fabric;

import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class Bellkeeper extends AbilityMob {
    static final EntityType<Bellkeeper> TYPE = Registry.register(Registries.ENTITY_TYPE,KrakenEncounter.id("bellkeeper"),
        FabricEntityTypeBuilder.create(SpawnGroup.MISC,Bellkeeper::new)
            .dimensions(EntityDimensions.fixed(3.2f,5.6f)).trackRangeBlocks(64).build());
    private static final Identifier THEME = KrakenEncounter.id("boss.bellkeeper");
    private final ServerBossBar bar = new ServerBossBar(getDisplayName(),BossBar.Color.PURPLE,BossBar.Style.NOTCHED_6);
    private final Set<UUID> participants = new HashSet<>();
    private BlockPos center;
    private int phase;
    private boolean shield;
    private static final TrackedData<Integer> PATTERN =
        DataTracker.registerData(Bellkeeper.class,TrackedDataHandlerRegistry.INTEGER);
    static final double ECHO_RADIUS=1.8;

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(PATTERN,-1);
    }

    int pattern() { return dataTracker.get(PATTERN); }
    static double echoOffset(int pattern,int index) {
        return pattern==1 ? -2 : index==0 ? -3 : 3;
    }

    static boolean echoHit(int pattern,double x,double z) {
        for (int i=0;i<pattern;i++) {
            double at=echoOffset(pattern,i);
            double dx=x-at,dz=z-at;
            if (dx*dx+dz*dz<ECHO_RADIUS*ECHO_RADIUS) return true;
        }
        return false;
    }


    static void register() {
        FabricDefaultAttributeRegistry.register(TYPE, PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH,360)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,1)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED,0));
    }

    Bellkeeper(EntityType<? extends Bellkeeper> type, World world) {
        super(type,world);
        setPersistent();
        setNoGravity(true);
    }

    @Override public boolean canUsePortals(boolean vehicles) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override int duration() { return 36; }
    @Override String animation() { return "pulse"; }

    void anchor(BlockPos at) {
        center = at.toImmutable();
        refreshPositionAndAngles(at.getX()+.5,at.getY()+1,at.getZ()+.5,0,0);
    }

    private boolean present(ServerPlayerEntity player) {
        return center!=null && player.getWorld()==getWorld() && player.isAlive() && !player.isSpectator()
            && Math.abs(player.getY()-center.getY()-1)<7
            && Math.hypot(player.getX()-center.getX()-.5,player.getZ()-center.getZ()-.5)<8;
    }

    private void join(ServerPlayerEntity player) {
        participants.add(player.getUuid());
        if (!bar.getPlayers().contains(player)) {
            bar.addPlayer(player);
            player.playSoundToPlayer(SoundEvent.of(THEME),SoundCategory.MUSIC,.65f,1);
        }
    }

    private void leave(ServerPlayerEntity player) {
        if (!bar.getPlayers().contains(player)) return;
        bar.removePlayer(player);
        player.networkHandler.sendPacket(new StopSoundS2CPacket(THEME,SoundCategory.MUSIC));
    }

    @Override public void onStoppedTrackingBy(ServerPlayerEntity player) {
        leave(player);
        super.onStoppedTrackingBy(player);
    }

    BlockPos seal() { return phase==1 ? center.west(5).up() : center.east(5).up(); }

    boolean release(ServerPlayerEntity player, BlockPos pos) {
        if (!shield || !present(player) || !seal().equals(pos)) return false;
        join(player);
        shield = false;
        getWorld().setBlockState(pos,Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState());
        getWorld().playSound(null,pos,SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK,SoundCategory.HOSTILE,1,.65f);
        return true;
    }

    @Override public boolean damage(DamageSource source, float amount) {
        if (shield || !isAlive() || !(source.getAttacker() instanceof ServerPlayerEntity player)
                || !present(player) || amount<=0 || !Float.isFinite(amount)) return false;
        float limit = (2-phase)*120;
        // This encounter is resolved by reading the projected patterns and releasing
        // the seals. Weapon stats must never skip one of its phases (or make Avaritia
        // an automatic win), and an empty hand remains a valid way to challenge it.
        float remaining = getHealth()-limit;
        if (remaining<=0) return false;
        boolean hit = super.damage(source,Math.min(8.0f,remaining));
        if (!hit || !isAlive()) return hit;
        join(player);
        if (phase<2 && getHealth()<=limit) {
            phase++;
            shield = true;
            dataTracker.set(PATTERN,-1);
            getWorld().setBlockState(seal(),Blocks.SEA_LANTERN.getDefaultState());
            for (var p : bar.getPlayers()) p.sendMessage(Text.translatable("bellkeeper.lycanitesreborn.seal"),true);
        }
        return true;
    }

    // Safe ground moves from the rim to the centre, then to the diagonals.
    static boolean exposed(int pattern, double x, double z) {
        return switch (pattern) {
            case 0 -> x*x+z*z<16;
            case 1 -> x*x+z*z>=16;
            case 2 -> Math.abs(x)<1.4 || Math.abs(z)<1.4;
            default -> false;
        };
    }

    @Override protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld world) || center==null) return;
        if (age%10==0) {
            for (var player : List.copyOf(bar.getPlayers())) if (!present(player)) leave(player);
            for (var player : world.getPlayers()) if (present(player)) join(player);
            bar.setPercent(getHealth()/getMaxHealth());
            bar.setColor(shield ? BossBar.Color.BLUE : phase==2 ? BossBar.Color.RED : BossBar.Color.PURPLE);
            if (shield) world.spawnParticles(ParticleTypes.END_ROD,seal().getX()+.5,seal().getY()+1.3,
                seal().getZ()+.5,6,.22,.35,.22,.02);
        }
        if (bar.getPlayers().isEmpty()) {
            if (pattern()>=0) dataTracker.set(PATTERN,-1);
            return;
        }
        if (cooldown==0) {
            dataTracker.set(PATTERN,phase);
            activate(104-16*phase);
            world.playSound(null,center,SoundEvents.BLOCK_BELL_USE,SoundCategory.HOSTILE,.75f,.8f+phase*.25f);
        }
        int pattern=pattern();
        if (pattern<0) return;
        if (abilityAge()<28 && abilityAge()%5==0) {
            for (int i=0;i<pattern;i++) {
                double offset=echoOffset(pattern,i);
                for (int j=0;j<12;j++) {
                    double a=Math.PI*j/6;
                    world.spawnParticles(ParticleTypes.END_ROD,getX()+offset+Math.cos(a)*ECHO_RADIUS,
                        getY()+.1,getZ()+offset+Math.sin(a)*ECHO_RADIUS,1,0,0,0,0);
                }
            }
            for (int x=-6;x<=6;x+=2) for (int z=-6;z<=6;z+=2) {
                if (x*x+z*z<=49 && exposed(pattern,x,z))
                    world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,getX()+x,getY()+.2,getZ()+z,2,.25,.1,.25,.01);
            }
        }
        if (abilityAge()>=28) {
            for (var p : List.copyOf(bar.getPlayers())) {
                double x=p.getX()-getX(), z=p.getZ()-getZ();
                if (present(p) && !p.isCreative() && (exposed(pattern,x,z) || echoHit(pattern,x,z)))
                    p.damage(getDamageSources().mobAttack(this),8+phase*2);
            }
            dataTracker.set(PATTERN,-1);
        }
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (center!=null) nbt.putLong("Arena",center.asLong());
        nbt.putInt("Phase",phase);
        nbt.putBoolean("Sealed",shield);
        var ids = new NbtCompound();
        for (var id : participants) ids.putBoolean(id.toString(),true);
        nbt.put("Participants",ids);
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("Arena")) center=BlockPos.fromLong(nbt.getLong("Arena"));
        phase=Math.clamp(nbt.getInt("Phase"),0,2);
        shield=nbt.getBoolean("Sealed");
        participants.clear();
        for (String id : nbt.getCompound("Participants").getKeys()) participants.add(UUID.fromString(id));
    }

    @Override public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!(getWorld() instanceof ServerWorld world) || world.getRegistryKey()!=VeilGate.VEIL) return;
        var state=KrakenState.get(world.getServer());
        if (!state.data.containsUuid("Bellkeeper") || !state.data.getUuid("Bellkeeper").equals(getUuid())) return;
        state.data.remove("Bellkeeper");
        state.data.putBoolean("BellkeeperDefeated",true);
        BellkeeperArena.openRoad(world,state);
        if (source.getAttacker() instanceof ServerPlayerEntity killer) participants.add(killer.getUuid());
        for (var p : world.getPlayers()) {
            leave(p);
            if (!present(p) || !participants.contains(p.getUuid())) continue;
            state.data.putBoolean("BellkeeperVictory."+p.getUuid(),true);
            VairanMemory.recordBoss(p,"bellkeeper");
        }
        state.markDirty();
        DungeonLoot.drop(world,this,source,"bosses/bellkeeper");
    }
}
