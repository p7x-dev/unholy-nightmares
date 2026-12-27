package com.lycanitesreborn.fabric;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.*;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.gen.chunk.*;
import net.minecraft.world.level.LevelInfo;

/** Opt-in runClient probe. Creates its own ocean save, never opens an existing world. */
final class KrakenSmoke {
    private static final String SAVE = "Kraken-" + System.currentTimeMillis();
    private static boolean started;
    private static final String SCENARIO = System.getProperty("lycanites.krakenScenario","victory");
    private static volatile Vec3d goal;
    private static int walkTicks;

    // Each point is approached via client input. The integrated server checks
    // both height and horizontal displacement before advancing the route.
    private static boolean walk(ServerPlayerEntity player, double x, int y, double z) {
        var target = new Vec3d(x,y,z);
        if (player.squaredDistanceTo(target)<.72 && player.isOnGround()) {
            goal = null;
            walkTicks = 0;
            LycanitesFabric.LOGGER.info("Walked to {} on foot",player.getPos());
            return true;
        }
        check(++walkTicks < 300,"route blocked at "+player.getPos()+" toward "+target);
        goal = target;
        frame--;
        return false;
    }

    private static volatile String shot;
    private static volatile boolean ready;
    private static int frame;
    private static volatile boolean visible;
    private static int waitTicks;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            client.options.pauseOnLostFocus = false;
            client.options.getFov().setValue(100);
            if (!started && client.getOverlay() == null && client.currentScreen != null && client.world == null) {
                started = true;
                var info = new LevelInfo(SAVE, GameMode.CREATIVE, false, Difficulty.NORMAL, true,
                    new GameRules(), DataConfiguration.SAFE_MODE);
                client.createIntegratedServerLoader().createAndStart(SAVE,info,
                    new GeneratorOptions(345,false,false), registries -> {
                        var ocean = registries.get(RegistryKeys.BIOME).entryOf(BiomeKeys.OCEAN);
                        var flat = new FlatChunkGeneratorConfig(Optional.empty(), ocean, List.of());
                        flat.getLayers().add(new FlatChunkGeneratorLayer(1, Blocks.BEDROCK));
                        flat.getLayers().add(new FlatChunkGeneratorLayer(124, Blocks.STONE));
                        flat.getLayers().add(new FlatChunkGeneratorLayer(3, Blocks.WATER));
                        flat.updateLayerBlocks();
                        return WorldPresets.createDemoOptions(registries).with(registries, new FlatChunkGenerator(flat));
                    }, client.currentScreen);
            }
            if (client.player == null || client.currentScreen != null || client.getOverlay() != null) return;
            ready = true;
            Vec3d target = goal;
            boolean forward = false;
            if (target != null && client.world.getRegistryKey()==KrakenEncounter.INSIDE) {
                double dx = target.x-client.player.getX(), dz = target.z-client.player.getZ();
                forward = dx*dx+dz*dz > .15;
                if (forward) client.player.setYaw((float)Math.toDegrees(Math.atan2(-dx,dz)));
                client.player.setPitch(12);
            }
            client.options.forwardKey.setPressed(forward);
            if (!visible && client.world != null) {
                for (var entity : client.world.getEntities()) {
                    if (entity instanceof KrakenEntity && entity.age >= 125) {
                        visible = true;
                        LycanitesFabric.LOGGER.info("Kraken client at {}, camera at {}", entity.getPos(), client.player.getPos());
                    }
                }
            }
            String name = shot;
            if (name != null) {
                ScreenshotRecorder.saveScreenshot(client.runDirectory, name+".png", client.getFramebuffer(),
                    message -> LycanitesFabric.LOGGER.info("Kraken image {}", message.getString()));
                shot = null;
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(KrakenSmoke::step);
    }

    private static void use(ServerPlayerEntity p, BlockPos pos) {
        p.interactionManager.interactBlock(p,p.getServerWorld(),p.getMainHandStack(),Hand.MAIN_HAND,
            new BlockHitResult(Vec3d.ofCenter(pos),Direction.NORTH,pos,false));
    }

    private static void check(boolean ok, String context) {
        if (!ok) throw new IllegalStateException("Kraken smoke failed: "+context);
    }

    private static void earned(ServerPlayerEntity p, String name) {
        var entry = p.getServerWorld().getServer().getAdvancementLoader().get(KrakenEncounter.id("dungeon/"+name));
        check(entry != null && p.getAdvancementTracker().getProgress(entry).isDone(), name);
    }

    private static void checkConfessions(ServerPlayerEntity player, boolean expected) {
        var entry = player.getServerWorld().getServer().getAdvancementLoader()
            .get(KrakenEncounter.id("dungeon/unholy_confessions"));
        check(entry != null && player.getAdvancementTracker().getProgress(entry).isDone() == expected,
            "Unholy Confessions expected "+expected);
        LycanitesFabric.LOGGER.info("Verified Unholy Confessions = {} at frame {}",expected,frame);
    }

    private static void descend(ServerPlayerEntity player, int room) {
        var world = player.getServerWorld();
        var state = KrakenState.get(world.getServer()).data;
        check(state.getInt("ClearedDecks")==room && state.containsUuid("DeckBoss"),"guardian "+room);
        var boss = (net.minecraft.entity.mob.PathAwareEntity) world.getEntity(state.getUuid("DeckBoss"));
        check(boss!=null && boss.getCommandTags().contains("lc.kraken.boss."+(room+1)), "guardian identity");
        check(world.getBlockState(KrakenDungeon.descent(room,0)).isOf(Blocks.MAGMA_BLOCK),"sealed stairs");
        check(!KrakenDungeon.heartUnlocked(state), "Heart sealed on deck "+room);
        boss.damage(player.getDamageSources().playerAttack(player),10000);
        check(state.getInt("ClearedDecks")==room+1,"guardian credit");
        check(world.getBlockState(KrakenDungeon.reward(room)).isOf(Blocks.CHEST),"deck reward");
        int rise = room==2 ? 5 : 7;
        for (int step=0; step<rise; step++) {
            var pos = KrakenDungeon.descent(room,step);
            check(world.getBlockState(pos).isOf(Blocks.BLACKSTONE_STAIRS),"stairs "+room+"/"+step);
            check(world.isAir(pos.up()) && world.isAir(pos.up(2)) && world.isAir(pos.up(3)),"headroom "+room+"/"+step);
        }
        var landing = KrakenDungeon.descent(room,rise);
        check(world.getBlockState(landing).isSolidBlock(world,landing) && world.isAir(landing.up())
            && world.isAir(landing.up(2)),"landing "+room);
        LycanitesFabric.LOGGER.info("Verified Kraken deck {} and stair landing {}",room+1,landing);
    }

    private static void step(MinecraftServer server) {
        if (!ready || !SAVE.equals(server.getSaveProperties().getLevelName())
                || server.getPlayerManager().getPlayerList().isEmpty() || shot != null) return;
        var p = server.getPlayerManager().getPlayerList().getFirst();
        var ocean = server.getOverworld();
        var inside = server.getWorld(KrakenEncounter.INSIDE);
        var state = KrakenState.get(server);
        var data = state.data;
        if (frame == 169 && !visible) {
            check(++waitTicks < 900, "Kraken never reached the client");
            return;
        }
        ++frame;
        if (!SCENARIO.equals("victory") && frame>=300) {
            switch (frame) {
                case 300 -> {
                    checkConfessions(p,false);
                    if (SCENARIO.equals("death")) {
                        server.getGameRules().get(GameRules.DO_IMMEDIATE_RESPAWN).set(true,server);
                        p.kill();
                    } else {
                        use(p,new BlockPos(0,84,9));
                    }
                    checkConfessions(p,true);
                }
                case 380 -> {
                    check(p.isAlive() && p.getServerWorld()==ocean,"returned to ocean");
                    checkConfessions(p,true);
                    check(!data.contains("Inside."+p.getUuid()),"attempt closed");
                    LycanitesFabric.LOGGER.info("Kraken {} check passed",SCENARIO);
                    MinecraftClient.getInstance().execute(MinecraftClient.getInstance()::scheduleStop);
                }
            }
            return;
        }
        switch (frame) {
            case 1 -> {
                check(inside != null && p.isCreative(), "creative world and interior");
                p.getAbilities().flying = true;
                p.sendAbilitiesUpdate();
                p.teleport(ocean,.5,75,88.5,180,-7);
                data.putLong("Anchor",new BlockPos(0,64,0).asLong());
                data.putInt("Facing",Direction.SOUTH.getHorizontal());
                data.putString("World",ocean.getRegistryKey().getValue().toString());
                state.markDirty();
            }
            case 170 -> shot = "01-surface";
            case 185 -> p.teleport(ocean,.5,73,86,180,-5);
            case 225 -> shot = "01-mouth";
            case 230 -> {
                p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
                p.teleport(ocean,.5,65,54.5,0,0);
            }
            case 260 -> {
                check(p.getServerWorld() == inside && p.getBlockY()==84,"spawn on first deck");
                earned(p,"holy_diver");
                checkConfessions(p,false);
            }
            case 315 -> {
                check(p.getServerWorld()==inside && p.getBlockY()==84,"still on deck one");
                checkConfessions(p,false);
                check(!p.getAbilities().flying,"flight disabled");
            }
            case 320 -> walk(p,.5,84,21);
            case 325 -> shot = "02-deck-1";
            case 330 -> descend(p,0);
            case 340 -> walk(p,7,84,23);
            case 350 -> walk(p,7,77,32.5);
            case 360 -> walk(p,.5,77,32.5);
            case 370 -> walk(p,.5,77,23);
            case 380 -> shot = "02-deck-2";
            case 390 -> descend(p,1);
            case 400 -> walk(p,-6,77,21);
            case 410 -> walk(p,-6,70,11.5);
            case 420 -> walk(p,.5,70,11.5);
            case 430 -> walk(p,.5,70,21);
            case 440 -> shot = "02-deck-3";
            case 450 -> descend(p,2);
            case 460 -> walk(p,7,70,22);
            case 470 -> walk(p,7,65,31.5);
            case 480 -> walk(p,4,65,33.5);
            case 490 -> walk(p,.5,65,38);
            case 500 -> shot = "04-arena";
            case 510 -> walk(p,.5,65,47.5);
            case 530 -> {
                check(p.getBlockY()==65 && !p.getAbilities().flying,"walked to final chamber");
                use(p,KrakenDungeon.CHEST);
                check(data.containsUuid("Heart"),"chest");
            }
            case 570 -> shot = "05-heart";
            case 610 -> {
                var heart = (KrakenHeart)inside.getEntity(data.getUuid("Heart"));
                check(heart != null,"heart persists");
                heart.damage(p.getDamageSources().playerAttack(p),1000);
            }
            case 650 -> {
                checkConfessions(p,false);
                earned(p,"to_die_for");
                earned(p,"one_step_closer");
                check(p.getServerWorld() == ocean && ocean.getEntity(data.getUuid("Identity")) == null,"victory");
                check(p.getBlockPos().getManhattanDistance(BlockPos.fromLong(data.getLong("Anchor"))) <= 24,
                    "victory returns beside the Kraken wreckage");
                LycanitesFabric.LOGGER.info("Kraken creative smoke passed");
                shot = "06-victory";
            }
            case 700 -> MinecraftClient.getInstance().execute(MinecraftClient.getInstance()::scheduleStop);
        }
    }
}
