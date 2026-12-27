package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.Direction;

public final class VeilGameTest implements FabricGameTest {
    private static void checkBoat(TestContext test, net.minecraft.server.network.ServerPlayerEntity player) {
        var boat = new net.minecraft.entity.vehicle.BoatEntity(test.getWorld(),0,0,0);
        try {
            var location = boat.getClass().getDeclaredField("location");
            var row = boat.getClass().getDeclaredMethod("updatePaddles");
            location.setAccessible(true);
            row.setAccessible(true);
            player.startRiding(boat,true);
            location.set(boat,net.minecraft.entity.vehicle.BoatEntity.Location.IN_WATER);
            boat.setInputs(false,true,true,false);
            float start = boat.getYaw();
            for (int i=1;i<=6;i++) {
                boat.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
                row.invoke(boat);
                test.assertTrue(Math.abs(boat.getVelocity().length()-.008*Math.min(i,5))<.0001,"Boat acceleration");
                if (i==1) test.assertTrue(Math.abs(boat.getYaw()-start-.72)<.001,"Boat turn");
            }
            boat.setInputs(false,false,false,false);
            float last = boat.getYaw();
            for (int i=0;i<8;i++) row.invoke(boat);
            test.assertTrue(boat.getYaw()-last<6,"Boat drift");
            location.set(boat,net.minecraft.entity.vehicle.BoatEntity.Location.ON_LAND);
            boat.setInputs(false,false,true,false);
            boat.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
            row.invoke(boat);
            test.assertTrue(Math.abs(boat.getVelocity().length()-.04)<.0001,"Land thrust changed");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            player.stopRiding();
            boat.discard();
        }
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 1300)
    public void crossing(TestContext test) {
        var world = test.getWorld();
        var group = LycanitesFabric.MAIN_GROUP;
        group.updateEntries(new net.minecraft.item.ItemGroup.DisplayContext(
            world.getEnabledFeatures(),false,world.getRegistryManager()));
        var visible = group.getDisplayStacks().stream().map(stack -> stack.getItem()).collect(java.util.stream.Collectors.toSet());
        int count = 0;
        for (var item : net.minecraft.registry.Registries.ITEM) {
            var id = net.minecraft.registry.Registries.ITEM.getId(item);
            if (!LycanitesFabric.MOD_ID.equals(id.getNamespace()) || id.getPath().equals("lycanites_reborn_icon")) continue;
            test.assertTrue(visible.contains(item),"Missing creative item "+id);
            count++;
        }
        test.assertTrue(visible.size()==count && count>=348,"Creative tab size");
        LycanitesFabric.LOGGER.info("Verified {} items in the Unholy Nightmares creative tab",count);
        var veil = world.getServer().getWorld(VeilGate.VEIL);
        test.assertTrue(veil != null,"Missing Veil dimension");
        var state = KrakenState.get(world.getServer());
        // GameTest reuses its own world between runs. Start at a new wreck, retaining any island.
        world.getServer().getGameRules().get(VeilGate.ENTRY).set(true,world.getServer());
        state.data.remove(VeilGate.SURFACE);
        state.data.putBoolean("Defeated",false);
        var anchor = test.getAbsolutePos(new net.minecraft.util.math.BlockPos(3,10,3));
        state.data.putLong("Anchor",anchor.asLong());
        state.data.putInt("Facing", Direction.SOUTH.getHorizontal());
        state.data.putBoolean("WreckageBuilt",true);
        VeilGate.prepareVault(world,state);
        test.assertTrue(!state.data.contains(VeilGate.SURFACE),"Premature gate");
        state.data.putInt("VaultCursor",0);
        var obstruction = VeilGate.vaultBase(anchor,0);
        for (int i=0;i<2;i++) {
            var base=VeilGate.vaultBase(anchor,i);
            world.getChunk(base);
            for (var stone : net.minecraft.util.math.BlockPos.iterate(base.add(-5,-1,-5),base.add(5,7,5)))
                world.setBlockState(stone,Blocks.STONE.getDefaultState());
        }
        for (var pos : net.minecraft.util.math.BlockPos.iterate(obstruction.add(-7,50,-7),obstruction.add(7,50,7)))
            world.setBlockState(pos,Blocks.STONE.getDefaultState());
        world.setBlockState(obstruction,Blocks.GOLD_BLOCK.getDefaultState());
        state.data.putBoolean("Defeated",true);
        VeilGate.prepareVault(world,state);
        test.assertTrue(world.getBlockState(obstruction).isOf(Blocks.GOLD_BLOCK),"Player block overwritten");
        test.assertTrue(state.data.contains(VeilGate.SURFACE),"Missing underground gate");
        var shrine=net.minecraft.util.math.BlockPos.fromLong(state.data.getLong(VeilGate.SURFACE));
        var village=net.minecraft.util.math.BlockPos.fromLong(state.data.getLong(VairanVillage.SITE));
        test.assertTrue(village.getX()==shrine.getX() && village.getZ()==shrine.getZ()
            && village.getY()>shrine.getY() && world.getBlockState(village.up(2)).isOf(Blocks.SEA_LANTERN),"Missing village");
        test.assertTrue(shrine.equals(VeilGate.vaultBase(anchor,1).up()),"Wrong site");
        test.assertTrue(world.getBlockState(shrine.down()).isOf(Blocks.PRISMARINE_BRICKS),"Missing floor");
        test.assertTrue(world.getBlockState(shrine.up(5)).isOf(Blocks.DEEPSLATE_TILES),"Missing ceiling");
        for (int dx : new int[]{-3,3}) for (int dz : new int[]{-3,3}) {
            test.assertTrue(world.getBlockState(shrine.add(dx,1,dz)).isOf(Blocks.SEA_LANTERN),"Missing pillar");
            test.assertTrue(world.getBlockState(shrine.add(dx,0,dz)).isOf(Blocks.CHISELED_DEEPSLATE),"Missing base");
            test.assertTrue(world.getBlockState(shrine.add(dx,0,dz+Integer.signum(dz))).isOf(Blocks.DEEPSLATE_TILES),"Missing wall");
        }
        test.assertTrue(VeilGate.prepareIsland(veil,state),"Missing island");
        for (var key : new String[]{VeilGate.SURFACE,VeilGate.ISLAND}) {
            var target = key.equals(VeilGate.SURFACE) ? world : veil;
            var pos = net.minecraft.util.math.BlockPos.fromLong(state.data.getLong(key));
            test.assertTrue(target.getBlockState(pos).isOf(Blocks.REINFORCED_DEEPSLATE),"Invalid gate "+key);
            test.assertTrue(VeilGate.landing(target,pos)!=null,"No landing "+key);
        }
        var original=state.data.copy();
        VeilGate.prepareVault(world,state);
        VeilGate.prepareIsland(veil,state);
        test.assertTrue(original.equals(state.data),"Rebuilt a gate");
        var player = test.createMockCreativeServerPlayerInWorld();
        checkBoat(test,player);
        var bell = (Sporebell)net.minecraft.registry.Registries.ENTITY_TYPE
            .get(net.minecraft.util.Identifier.of("lycanitesreborn","sporebell")).create(world);
        var patch = test.getAbsolutePos(new net.minecraft.util.math.BlockPos(1,2,1));
        world.setBlockState(patch.down(),Blocks.MYCELIUM.getDefaultState());
        bell.refreshPositionAndAngles(patch,0,0);
        player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,net.minecraft.item.Items.BONE_MEAL.getDefaultStack());
        test.assertTrue(bell.interactMob(player,net.minecraft.util.Hand.MAIN_HAND).isAccepted(),"Sporebell harvest");
        var data = new net.minecraft.nbt.NbtCompound();
        bell.writeCustomDataToNbt(data);
        var loaded = (Sporebell)bell.getType().create(world);
        loaded.refreshPositionAndAngles(patch,0,0);
        loaded.readCustomDataFromNbt(data);
        test.assertTrue(!loaded.interactMob(player,net.minecraft.util.Hand.MAIN_HAND).isAccepted(),"Harvest cooldown lost");
        checkRelic(test,player,"abyssal_scythe",23,1.1,6500);
        checkRelic(test,player,"void_blade",28,1.5,9000);
        checkRelic(test,player,"nightmare_greatsword",36,.8,14000);
        player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,net.minecraft.item.ItemStack.EMPTY);
        var surface=net.minecraft.util.math.BlockPos.fromLong(state.data.getLong(VeilGate.SURFACE));
        var safe=VeilGate.landing(world,surface);
        player.teleport(world,safe.getX()+.5,safe.getY(),safe.getZ()+.5,0,0);
        world.getServer().getGameRules().get(VeilGate.ENTRY).set(false,world.getServer());
        use(player,surface);
        test.assertTrue(player.getServerWorld()==world,"Disabled gate allowed entry");
        world.getServer().getGameRules().get(VeilGate.ENTRY).set(true,world.getServer());
        use(player,surface);
        test.assertTrue(player.getServerWorld()==veil,"Failed crossing into Veil");
        test.assertTrue(veil.getBlockState(player.getBlockPos().down()).isOf(Blocks.PRISMARINE_BRICKS),"Unsafe arrival");
        // Mock players do not reliably supply simulation tickets on a GameTest server.
        var chunk=new net.minecraft.util.math.ChunkPos(player.getBlockPos());
        for (int dx=-2;dx<=2;dx++) for (int dz=-2;dz<=2;dz++)
            veil.setChunkForced(chunk.x+dx,chunk.z+dz,true);
        // Entity tracking starts after the destination chunk becomes active.
        test.waitAndRun(30, () -> {
            if (state.data.containsUuid("Bellkeeper")) {
                var old=veil.getEntity(state.data.getUuid("Bellkeeper"));
                if (old!=null) old.discard();
            }
            state.data.remove("Bellkeeper");
            state.data.remove("BellkeeperVictory."+player.getUuid());
            var crystal=net.minecraft.registry.Registries.ITEM.get(KrakenEncounter.id("oblivion_crystal"));
            player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,crystal.getDefaultStack());
            var island=net.minecraft.util.math.BlockPos.fromLong(state.data.getLong(VeilGate.ISLAND));
            player.interactionManager.interactBlock(player,veil,player.getMainHandStack(),net.minecraft.util.Hand.MAIN_HAND,
                new net.minecraft.util.hit.BlockHitResult(net.minecraft.util.math.Vec3d.ofCenter(island),Direction.UP,island,false));
            test.assertTrue(state.data.containsUuid("Bellkeeper"),"No Bellkeeper");
            // The arena chunk can start tracking entities after the teleport.
            var bossId=state.data.getUuid("Bellkeeper");
            awaitTracking(test, () -> veil.getEntity(bossId)!=null, 400, () -> {
                var boss=(Bellkeeper)veil.getEntity(bossId);
                test.assertTrue(boss!=null,"Boss not tracked in active arena");
                test.assertTrue(!Bellkeeper.echoHit(0,-2,-2) && Bellkeeper.echoHit(1,-2,-2)
                    && !Bellkeeper.echoHit(1,2,2) && Bellkeeper.echoHit(2,3,3) && Bellkeeper.echoHit(2,-3,-3)
                    && !Bellkeeper.echoHit(2,3,-3),"Incorrect projection zones");
                var attack=player.getDamageSources().playerAttack(player);
                for (int hp : new int[]{240,120}) {
                    boss.timeUntilRegen=0;
                    boss.damage(attack,1000);
                    test.assertTrue(boss.getHealth()==hp,"Phase skipped "+boss.getHealth());
                    boss.timeUntilRegen=0;
                    test.assertTrue(!boss.damage(attack,1000),"Shield bypassed");
                    test.assertTrue(boss.release(player,boss.seal()),"Seal not released");
                }
                boss.timeUntilRegen=0;
                boss.damage(attack,1000);
                test.assertTrue(!boss.isAlive() && state.data.contains("PalaceDoor"),"Missing palace road");
                var reward=world.getServer().getAdvancementLoader().get(KrakenEncounter.id("dungeon/golgotha"));
                test.assertTrue(reward!=null && player.getAdvancementTracker().getProgress(reward).isDone(),"Missing Golgotha");
                player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,net.minecraft.item.ItemStack.EMPTY);

                var center=net.minecraft.util.math.BlockPos.fromLong(state.data.getLong(BellkeeperArena.CENTER));
                use(player,center.south(6).up());
                test.assertTrue(player.getY()<center.getY(),"Arena exit failed");
                world.getServer().getGameRules().get(VeilGate.ENTRY).set(false,world.getServer());
                use(player,island);
                test.assertTrue(player.getServerWorld()==world,"Cannot return to shrine with entry disabled");
                test.assertTrue(world.getBlockState(player.getBlockPos().down()).isOf(Blocks.PRISMARINE_BRICKS),"Unsafe return");
                world.getServer().getGameRules().get(VeilGate.ENTRY).set(true,world.getServer());
                test.assertTrue(state.data.contains("VeilVisited."+player.getUuid()),"Visit not persisted");
                var door=net.minecraft.util.math.BlockPos.fromLong(state.data.getLong("PalaceDoor"));
                var tracker=player.getAdvancementTracker();
                java.util.function.Predicate<String> earned=name -> tracker.getProgress(world.getServer().getAdvancementLoader()
                    .get(KrakenEncounter.id("dungeon/"+name))).isDone();
                test.assertTrue(earned.test("do_you_trust_tomorrow"),"No portal advancement");
                test.assertTrue(!PalaceTrial.act(player,"rewind"),"Remote rewind");
                state.data.remove("PalaceTrial."+player.getUuid());
                player.teleport(veil,door.getX()+.5,door.getY()+1,door.getZ()+.5,180,0);
                awaitTracking(test, () -> veil.shouldTickEntity(door.add(-5,0,-3))
                    && veil.shouldTickEntity(door.add(5,0,3))
                    && veil.shouldTickEntity(door.add(-5,0,3))
                    && veil.shouldTickEntity(door.add(5,0,-3)), 400, () -> {
                    PalaceTrial.tick(player,state);
                    test.assertTrue(PalaceTrial.act(player,"bargain"),"No dialogue");
                    test.assertTrue(!earned.test("to_end_the_rapture"),"Premature Rapture at dialogue");
                    var memory=state.data.getCompound("PalaceTrial."+player.getUuid());
                    int xp=player.totalExperience;
                    player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,crystal.getDefaultStack());
                    memory.putLong("Ready",0);
                    player.teleport(veil,door.getX()+3.5,door.getY()+1,door.getZ()+.5,180,0);
                    for (int t=0;t<100;t+=5) PalaceTrial.tick(player,state);
                    var originalGuard=veil.getEntity(memory.getUuid("Guard0"));
                    test.assertTrue(originalGuard instanceof SealGuard,"No first wave");
                    for (int n=1;n<=3;n++) {
                        memory.putLong("Ready",0);
                        test.assertTrue(PalaceTrial.act(player,"rewind"),"Cannot rewind");
                        test.assertTrue(originalGuard.isRemoved() && memory.getInt("Wave")==0 && memory.getInt("Round")==0
                            && memory.getInt("Failures")==0,"Incomplete rewind");
                        test.assertTrue(!PalaceTrial.act(player,"rewind"),"Cooldown bypass");
                        test.assertTrue(!earned.test("to_end_the_rapture"),"Premature Rapture at rewind");
                        test.assertTrue(memory.getInt("Rewinds")==n && memory.getInt("Focus")==3,"Rewind count");
                        test.assertTrue(earned.test("rewind_time") && earned.test("over_and_over_again")==(n==3),"Wrong milestone");
                    }
                    test.assertTrue(player.totalExperience==xp && player.getMainHandStack().getCount()==1,"Duplicated resources");
                    for (int round=0;round<3;round++) {
                        player.teleport(veil,door.getX()+.5+(round==1 ? 3 : -3),door.getY()+1,door.getZ()+.5,180,0);
                        for (int t=0;t<100-round*15;t+=5) PalaceTrial.tick(player,state);
                        test.assertTrue(Integer.bitCount(memory.getInt("Wave"))==round+1,"Wave size");
                        test.assertTrue(!PalaceTrial.act(player,"tide"),"Guarded seal unlocked");
                        for (int guardIndex=0;guardIndex<=round;guardIndex++) {
                            var guard=(SealGuard)veil.getEntity(memory.getUuid("Guard"+guardIndex));
                            test.assertTrue(!guard.shouldDropXp() && !guard.shouldDropLoot(),"Farmable guard");
                            guard.damage(attack,1000);
                            guard.discard();
                        }
                        test.assertTrue(memory.getInt("Wave")==0,"Wave failed to clear");
                    }
                    memory.putLong("Ready",0);
                    test.assertTrue(!earned.test("in_the_end") && !memory.getBoolean("Won"),"Movement alone won");
                    // Attempt four has order 021. Reject 012 and change the witnesses.
                    for (String seal : new String[]{"tide","bell","hour"})
                        test.assertTrue(PalaceTrial.act(player,seal),"Missing seal");
                    test.assertTrue(!memory.getBoolean("Won") && memory.getInt("Focus")==2,"Bad answer accepted");
                    memory.putLong("Ready",0);
                    for (String seal : new String[]{"hour","bell","tide"})
                        test.assertTrue(PalaceTrial.act(player,seal),"Correct order rejected");
                    test.assertTrue(earned.test("in_the_end") && earned.test("the_final_gates"),"Victory not recorded");
                    test.assertTrue(!earned.test("to_end_the_rapture"),"Premature Rapture at victory");
                    test.assertTrue(!PalaceTrial.act(player,"rewind"),"Post-victory rewind");
                    test.assertTrue(PalaceTrial.act(player,"leave") && player.getServerWorld()==world,"Return failed");
                    test.assertTrue(earned.test("to_end_the_rapture"),"No Rapture after successful return");
                    var visitor=new net.minecraft.nbt.NbtCompound();
                    visitor.putBoolean("Playing",true);
                    player.teleport(world,surface.getX()+.5,25,surface.getZ()+.5,0,0);
                    for (int i=1;i<=3;i++) {
                        visitor.putInt("Focus",1);
                        TrialHistory.fail(visitor);
                        TrialHistory.fail(visitor);
                        test.assertTrue(visitor.getInt("Failures")==i,"Double defeat");
                        test.assertTrue(TrialHistory.visit(player,state,visitor)==(i==3),"Wrong visit threshold");
                    }
                    test.assertTrue(!TrialHistory.visit(player,state,visitor) && !TrialHistory.visit(player,state,memory),"Repeated visit");
                    player.teleport(world,village.getX()+2.5,village.getY()+1,village.getZ()+.5,0,0);
                    Homecoming.tick(player,state);
                    test.assertTrue(memory.containsUuid("Daisy") && earned.test("clossed_vexel"),"Missing companion");
                    var dogId=memory.getUuid("Daisy");
                    var saved=KrakenState.read(state.writeNbt(new net.minecraft.nbt.NbtCompound(),null),null);
                    Homecoming.tick(player,saved);
                    test.assertTrue(saved.data.getCompound(PalaceTrial.KEY+player.getUuid()).getUuid("Daisy").equals(dogId),
                        "Duplicate dog after reload");
                    var bed=village.add(-4,1,-4);
                    world.setBlockState(bed,Blocks.RED_BED.getDefaultState(),2);
                    player.setSpawnPoint(world.getRegistryKey(),bed,0,false,false);
                    memory.remove("Daisy");
                    Homecoming.tick(player,state);
                    var companion=world.getEntity(memory.getUuid("Daisy"));
                    test.assertTrue(companion instanceof net.minecraft.entity.passive.WolfEntity wolf
                        && player.getUuid().equals(wolf.getOwnerUuid()) && wolf.getBlockPos().isWithinDistance(bed,5),
                        "Daisy did not appear at the bed");
                    var daisy=(net.minecraft.entity.passive.WolfEntity)companion;
                    daisy.setHealth(1);
                    daisy.setSitting(true);
                    var note=LycanitesFabric.CLOSED_VESSEL;
                    test.assertTrue(player.getInventory().contains(note.getDefaultStack()),"Missing note");
                    player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,note.getDefaultStack());
                    note.use(world,player,net.minecraft.util.Hand.MAIN_HAND);
                    test.assertTrue(!daisy.isSitting() && daisy.getHealth()==9 && player.getItemCooldownManager().isCoolingDown(note),
                        "Vessel failed to recall and heal Daisy");
                    test.assertTrue(earned.test("unforgettable") && earned.test("almost_easy") && earned.test("the_game"),
                        "Missing encounter achievements");
                    for (int frame=0;frame<11;frame++) VairanVillage.tick(world,state,shrine);
                    test.assertTrue(!earned.test("best_player") && ShrineScene.begin(player,state)==0,"Village bypassed shrine");
                    player.teleport(world,safe.getX()+.5,safe.getY(),safe.getZ()+.5,0,0);
                    int interrupted=ShrineScene.begin(player,state);
                    test.assertTrue(interrupted!=0,"Shrine scene unavailable");
                    ShrineScene.finish(player,interrupted);
                    test.assertTrue(!earned.test("best_player"),"Early finish accepted");
                    int session=ShrineScene.begin(player,state);
                    for (int dx=-2;dx<=2;dx++) for (int dz=-2;dz<=2;dz++)
                        veil.setChunkForced(chunk.x+dx,chunk.z+dz,false);
                    test.waitAndRun(ShrineScene.LENGTH+4, () -> {
                        test.assertTrue(!earned.test("best_player"),"Elapsed time alone awarded Best Player");
                        ShrineScene.finish(player,interrupted);
                        test.assertTrue(!earned.test("best_player"),"Stale scene accepted");
                        ShrineScene.finish(player,session);
                        test.assertTrue(earned.test("best_player"),"Missing epilogue");
                        checkSurfacing(test,player,state);
                    });
                });
            });
        });
    }

    private static void checkSurfacing(TestContext test,net.minecraft.server.network.ServerPlayerEntity player,KrakenState state) {
        var world=test.getWorld();
        var original=state.data.copy();
        var anchor=test.getAbsolutePos(new net.minecraft.util.math.BlockPos(2,2,2)).withY(100);
        var mouth=anchor.east(KrakenMaw.OFFSET);
        var swimmer=anchor.east(48).south(40);
        player.teleport(world,swimmer.getX()+.5,100,swimmer.getZ()+.5,0,0);
        player.getAbilities().flying=true;
        var stale=swimmer.east(224);
        test.assertTrue(!world.shouldTickEntity(stale),"Expected inactive chunk");
        state.data.putString("World","minecraft:overworld");
        state.data.putBoolean("Defeated",false);
        state.data.putLong("Anchor",stale.asLong());
        state.unattendedTicks=2396;
        test.waitAndRun(8, () -> {
            test.assertTrue(!state.data.contains("Anchor"),"Inactive anchor stuck near player");
            for (var point:java.util.List.of(anchor,mouth)) {
                world.getChunk(point);
                world.setBlockState(point.down(2),Blocks.STONE.getDefaultState());
                world.setBlockState(point.down(),Blocks.WATER.getDefaultState());
            }
            test.assertTrue(KrakenEncounter.selectAnchor(player,state,Direction.EAST.getHorizontal()),"No diagonal site");
            test.assertTrue(state.data.getLong("Anchor")==anchor.asLong(),"Unexpected Kraken position");
            test.waitAndRun(12, () -> {
                var body=world.getEntity(original.getUuid("Identity"));
                test.assertTrue(body instanceof KrakenEntity,"Kraken did not resurface with saved UUID");
                body.discard();
                for (String key:java.util.Set.copyOf(state.data.getKeys())) state.data.remove(key);
                state.data.copyFrom(original);
                state.markDirty();
                checkCastle(test,anchor.withY(CastleWaves.BASE));
                test.complete();
            });
        });
    }

    private static void checkCastle(TestContext test,net.minecraft.util.math.BlockPos base) {
        var world=test.getWorld();
        var state=KrakenState.get(world.getServer());
        AncientCityDungeon.buildCastle(world,base);
        for (int floor=0;floor<4;floor++) state.data.remove("lc.keep."+base.up(floor*7).asLong());
        CastleWaves.advance(world,base.up(7),1,state);
        test.assertTrue(!state.data.contains("lc.keep."+base.up(7).asLong()),"Skipped guard hall");
        for (int floor=0;floor<4;floor++) {
            var center=base.up(floor*7);
            var key="lc.keep."+center.asLong();
            test.assertTrue(world.getBlockState(center.west(5).up()).isOf(Blocks.LODESTONE),"Missing castle seal");
            for (int wave=0;wave<(floor==3?3:2);wave++) {
                CastleWaves.advance(world,center,floor,state);
                var room=state.data.getCompound(key);
                var pending=room.getCompound("Pending");
                test.assertTrue(!pending.isEmpty() && room.getInt("Wave")==wave+1,"Missing wave "+floor+"/"+wave);
                CastleWaves.advance(world,center,floor,state);
                test.assertTrue(room.getInt("Wave")==wave+1,"Repeated wave");
                for (String id:java.util.Set.copyOf(pending.getKeys())) {
                    var mob=world.getEntity(java.util.UUID.fromString(id));
                    test.assertTrue(mob!=null,"Missing castle mob");
                    if (wave==2) test.assertTrue(mob.getType()==DungeonLord.Court.ECHO.type,"Wrong regent");
                    mob.kill();
                }
                test.assertTrue(pending.isEmpty(),"Dead castle mob still tracked");
            }
            CastleWaves.advance(world,center,floor,state);
            test.assertTrue(state.data.getCompound(key).getBoolean("Cleared")
                && world.getBlockState(center.add(3,1,4)).isOf(Blocks.CHEST),"Missing castle reward");
        }
        for (var court:DungeonLord.Court.values()) {
            var boss=court.type.create(world);
            test.assertTrue(boss!=null && boss.getMaxHealth()==court.health,"Invalid attributes "+court.id);
        }
    }

    private static void use(net.minecraft.server.network.ServerPlayerEntity player,net.minecraft.util.math.BlockPos pos) {
        player.interactionManager.interactBlock(player,player.getServerWorld(),player.getMainHandStack(),
            net.minecraft.util.Hand.MAIN_HAND,new net.minecraft.util.hit.BlockHitResult(
                net.minecraft.util.math.Vec3d.ofCenter(pos),Direction.UP,pos,false));
    }

    private static void checkRelic(TestContext test, net.minecraft.server.network.ServerPlayerEntity player,
                                   String name, int damage, double speed, int durability) {
        var item = net.minecraft.registry.Registries.ITEM.get(KrakenEncounter.id(name));
        var stack = item.getDefaultStack();
        test.assertTrue(stack.getMaxDamage()==durability,name+" durability");
        double[] stats = {1,4};
        stack.applyAttributeModifiers(net.minecraft.entity.EquipmentSlot.MAINHAND,(attribute,modifier) -> {
            if (attribute.equals(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ATTACK_DAMAGE))
                stats[0] += modifier.value();
            if (attribute.equals(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ATTACK_SPEED))
                stats[1] += modifier.value();
        });
        test.assertTrue(stats[0]==damage && Math.abs(stats[1]-speed)<.0001,name+" base attributes");
        var hand = net.minecraft.util.Hand.MAIN_HAND;
        player.setStackInHand(hand,stack);
        test.assertTrue(stack.use(test.getWorld(),player,hand).getResult().isAccepted(),name+" first use");
        test.assertTrue(!stack.use(test.getWorld(),player,hand).getResult().isAccepted(),name+" cooldown");
    }

    private static void awaitTracking(TestContext test, java.util.function.BooleanSupplier tracked,
                                      int remaining, Runnable continuation) {
        if (tracked.getAsBoolean()) {
            continuation.run();
            return;
        }
        test.assertTrue(remaining > 0, "Timed out waiting for entity tracking");
        test.waitAndRun(1, () -> awaitTracking(test, tracked, remaining - 1, continuation));
    }
}
