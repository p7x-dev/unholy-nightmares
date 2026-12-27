package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

final class DungeonLord extends PathAwareEntity {
    enum Court {
        ASH("kiln_lord", "volcan_reborn","volcan",36,170, BossBar.Color.RED,ParticleTypes.FLAME),
        THORN("briar_matron","triffid_reborn","triffid_violet",68,155,BossBar.Color.GREEN,ParticleTypes.SPORE_BLOSSOM_AIR),
        FROST("rime_hart","wendigo_reborn","wendigo_violet",91,180,BossBar.Color.BLUE,ParticleTypes.SNOWFLAKE),
        ECHO("hollow_regent","cryptkeeper_reborn","cryptkeeper_scarlet",35,260,BossBar.Color.PURPLE,ParticleTypes.SOUL),
        INFERNAL("flame_witness","flame_witness","cherufe_scarlet",60,300,BossBar.Color.RED,ParticleTypes.FLAME),
        END("starless_warden","starless_warden","argus_dark",70,320,BossBar.Color.PURPLE,ParticleTypes.END_ROD);

        final String id,mesh,texture;
        final int height,health;
        final BossBar.Color color;
        final ParticleEffect particle;
        EntityType<DungeonLord> type;

        Court(String id,String mesh,String texture,int height,int health,BossBar.Color color,ParticleEffect particle) {
            this.id=id;
            this.mesh=mesh;
            this.texture=texture;
            this.height=height;
            this.health=health;
            this.color=color;
            this.particle=particle;
        }
    }

    static void register() {
        for (var court:Court.values()) {
            court.type=Registry.register(Registries.ENTITY_TYPE,KrakenEncounter.id(court.id),
                FabricEntityTypeBuilder.<DungeonLord>create(SpawnGroup.MISC,(type,world)->new DungeonLord(type,world,court))
                    .dimensions(EntityDimensions.fixed(1.65f,3.2f)).trackRangeBlocks(64).build());
            FabricDefaultAttributeRegistry.register(court.type,createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH,court.health)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE,court==Court.ECHO || court==Court.END?10:7)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,.75)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE,24)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.23));
        }
    }

    private final Court court;
    private final ServerBossBar bar;
    private int cooldown=60;
    private int openTicks;
    private Vec3d mark;

    DungeonLord(EntityType<? extends DungeonLord> type,World world,Court court) {
        super(type,world);
        this.court=court;
        bar=new ServerBossBar(getDisplayName(),court.color,BossBar.Style.NOTCHED_10);
        setPersistent();
    }

    @Override protected void initGoals() {
        goalSelector.add(1,new MeleeAttackGoal(this,1,true));
        targetSelector.add(1,new ActiveTargetGoal<>(this,PlayerEntity.class,true));
    }

    @Override public void onDeath(net.minecraft.entity.damage.DamageSource source) {
        super.onDeath(source);
        GolgothaTrials.onBossDeath(this, source, court);
    }

    @Override public boolean damage(DamageSource source, float amount) {
        if ((court==Court.INFERNAL || court==Court.END) && openTicks<=0) {
            if (source.getAttacker() instanceof ServerPlayerEntity player && age%40==0)
                player.sendMessage(net.minecraft.text.Text.translatable(court==Court.INFERNAL
                    ? "trial.lycanitesreborn.infernal_closed" : "trial.lycanitesreborn.end_closed"),true);
            return false;
        }
        // Avaritia's Infinity Sword remains untouched. Its single hits are capped
        // only for these two puzzle arenas, so gear cannot skip the authored fight.
        if ((court == Court.INFERNAL || court == Court.END)
                && source.getAttacker() instanceof PlayerEntity player
                && ModIntegrations.isAvaritiaWeapon(player)) amount = Math.min(amount, 14.0f);
        boolean hit = super.damage(source, amount);
        if (hit && court == Court.INFERNAL && getWorld() instanceof ServerWorld world) {
            double x = getX();
            double y = getBodyY(0.55);
            double z = getZ();
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 22, 0.62, 0.72, 0.62, 0.12);
            world.spawnParticles(ParticleTypes.FLAME, x, y, z, 12, 0.48, 0.58, 0.48, 0.045);
            world.spawnParticles(ParticleTypes.LAVA, x, y, z, 2, 0.35, 0.45, 0.35, 0.0);
        }
        return hit;
    }

    void exposeFor(int ticks) { openTicks=Math.max(openTicks,ticks); }

    @Override public void onStoppedTrackingBy(ServerPlayerEntity p) {
        super.onStoppedTrackingBy(p);
        bar.removePlayer(p);
    }

    @Override protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld world)) return;
        if (age%40==0) {
            var scene=StoryCutscene.forCourt(court);
            for(var player:world.getPlayers()) if(!player.isSpectator() && player.isAlive()
                    && player.squaredDistanceTo(this)<48*48)
                StoryCutscene.start(player,scene,this);
        }
        if (openTicks>0) openTicks--;
        if (age%10==0) {
            bar.setPercent(Math.clamp(getHealth()/getMaxHealth(),0f,1f));
            for (var p:world.getPlayers()) {
                if (!p.isSpectator() && p.isAlive() && squaredDistanceTo(p)<18*18
                        && Math.abs(p.getY()-getY())<5 && canSee(p)) bar.addPlayer(p);
                else bar.removePlayer(p);
            }
        }
        var target=getTarget();
        if (mark==null && (target==null || !canSee(target))) return;
        if (--cooldown>30) return;
        if (mark==null) mark=court==Court.ECHO ? getPos() : target.getPos();
        double radius=court==Court.ECHO ? 4.5 : 2.4;
        if (cooldown%5==0) for (int i=0;i<20;i++) {
            double a=i*Math.PI/10;
            world.spawnParticles(court.particle,mark.x+radius*Math.cos(a),mark.y+.15,mark.z+radius*Math.sin(a),1,0,0,0,0);
        }
        if (cooldown>0) return;
        for (var p:world.getPlayers()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive() || !canSee(p)
                    || Math.abs(p.getY()-mark.y)>2 || p.getPos().subtract(mark).horizontalLengthSquared()>radius*radius) continue;
            p.damage(getDamageSources().mobAttack(this),court==Court.ECHO?9:5);
            switch (court) {
                case ASH -> p.setOnFireFor(4);
                case THORN -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,65)); heal(4); }
                case FROST -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,70,2));
                case ECHO -> {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,60));
                    p.takeKnockback(1.1,getX()-p.getX(),getZ()-p.getZ());
                }
                case INFERNAL -> p.setOnFireFor(5);
                case END -> {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,45));
                    p.takeKnockback(.7,getX()-p.getX(),getZ()-p.getZ());
                }
            }
        }
        mark=null;
        if (court==Court.INFERNAL) exposeFor(75);
        cooldown=getHealth()<getMaxHealth()*.5f?75:110;
    }
}
