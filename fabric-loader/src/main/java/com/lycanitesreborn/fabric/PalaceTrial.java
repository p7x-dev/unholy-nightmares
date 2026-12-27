package com.lycanitesreborn.fabric;

import static net.minecraft.server.command.CommandManager.literal;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import java.util.List;

/** A private, projected arena. No world snapshots or inventory restoration. */
final class PalaceTrial {
    static final GameRules.Key<GameRules.IntRule> REPEATS = GameRuleRegistry.register(
        "unholyRepeatedRewinds",GameRules.Category.PLAYER,GameRuleFactory.createIntRule(3,2));
    static final GameRules.Key<GameRules.BooleanRule> LOOPS = GameRuleRegistry.register(
        "unholyTimeLoops",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    static final String KEY="PalaceTrial.";
    private static final String[] CHOICES={"name","home","power_choice","remember_name","remember_face","place","people",
        "protect","revenge","bargain","war","ask_more","ask_vairan","ask_home","ask_price","rewind","leave","talk","surrender"};

    static void register() {
        SealGuard.register();
        TrialHistory.register();
        VairanDialogue.registerServer();
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(HourkeeperView.ID, HourkeeperView.CODEC);
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> {
            if (from.getRegistryKey()!=VeilGate.VEIL || to!=to.getServer().getOverworld()) return;
            var state=KrakenState.get(to.getServer());
            var memory=state.data.getCompound(KEY+p.getUuid());
            var story=VairanMemory.get(state,p.getUuid());
            KrakenEncounter.grant(p,"coming_home");
            if (!story.getBoolean("ComingHomeSeen")) {
                p.sendMessage(Text.translatable("story.lycanitesreborn.coming_home"),false);
                story.putBoolean("ComingHomeSeen",true);
                VairanMemory.record(p,"story","coming_home_a7x_nod");
            }
            if (memory.getBoolean("Won")) {
                KrakenEncounter.grant(p,"to_end_the_rapture");
                KrakenEncounter.grant(p,"a_new_end");
            }
            memory.remove("Present");
            state.markDirty();
        });
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment) -> {
            var root=literal("unholy_trial");
            for (String action : CHOICES)
                root.then(literal(action).executes(ctx -> act(ctx.getSource().getPlayerOrThrow(),action) ? 1 : 0));
            for (String seal : Seals.NAMES)
                root.then(literal(seal).executes(ctx -> act(ctx.getSource().getPlayerOrThrow(),seal) ? 1 : 0));
            dispatcher.register(root);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks()%5!=0) return;
            var world=server.getWorld(VeilGate.VEIL);
            if (world==null || world.getPlayers().isEmpty()) return;
            var state=KrakenState.get(server);
            if (!state.data.contains("PalaceDoor")) return;
            for (var player : world.getPlayers()) tick(player,state);
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> {
            var state=KrakenState.get(server);
            state.data.getCompound(KEY+handler.player.getUuid()).remove("Present");
            state.markDirty();
        });
    }

    static boolean inside(ServerPlayerEntity p,KrakenState state) {
        if (p.isSpectator() || !p.isAlive() || p.getWorld().getRegistryKey()!=VeilGate.VEIL
                || !state.data.contains("PalaceDoor") || !state.data.getBoolean("BellkeeperVictory."+p.getUuid())) return false;
        var delta=p.getBlockPos().subtract(BlockPos.fromLong(state.data.getLong("PalaceDoor")));
        return Math.abs(delta.getX())<=5 && Math.abs(delta.getZ())<=3 && delta.getY()>=1 && delta.getY()<=5;
    }

    static void say(ServerPlayerEntity p,String line,Object... args) {
        p.sendMessage(Text.translatable("trial.lycanitesreborn."+line,args).formatted(Formatting.LIGHT_PURPLE),false);
    }

    static void button(ServerPlayerEntity p,String choice) {
        p.sendMessage(Text.translatable("trial.lycanitesreborn."+choice).styled(style -> style
            .withColor(Formatting.AQUA).withUnderline(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/unholy_trial "+choice))),false);
    }

    static void prompt(ServerPlayerEntity p,NbtCompound memory) {
        if (!memory.getBoolean("Won")) observe(p,memory);
        if (memory.getBoolean("Won")) {
            say(p,"free");
            button(p,"leave");
        } else if (memory.getBoolean("Playing")) {
            if (memory.getInt("Focus")<=0) say(p,"failed");
            else if (memory.getInt("Wave")!=0) say(p,"wave",memory.getInt("Round"));
            else if (memory.getInt("Round")==3) Seals.ask(p,memory);
            else say(p,"rules");
            if (p.getServerWorld().getGameRules().getBoolean(LOOPS)) button(p,"rewind");
            button(p,"surrender");
        } else {
            if (!memory.getBoolean("FirstDialogueDone")) {
                switch (memory.getInt("DialogueStep")) {
                    case 0 -> {
                        VairanDialogue.open(p,"first_meeting","name","home","power_choice","impatient");
                    }
                    case 1 -> {
                        switch(memory.getString("DialogueAnswerOne")) {
                            case "name" -> VairanDialogue.open(p,"dialogue_name_followup","remember_name","remember_face","impatient");
                            case "home" -> VairanDialogue.open(p,"dialogue_home_followup","place","people","impatient");
                            default -> VairanDialogue.open(p,"dialogue_power_followup","protect","revenge","impatient");
                        }
                    }
                    case 2 -> VairanDialogue.open(p,"dialogue_question_three","bargain","war","ask_more","impatient");
                    default -> VairanDialogue.open(p,"dialogue_more_questions","ask_vairan","ask_home","ask_price","impatient");
                }
            } else {
                VairanDialogue.open(p,"ask","bargain","war","talk","impatient");
            }
        }
    }

    private static boolean dialogueChoice(ServerPlayerEntity p,NbtCompound memory,String action) {
        int step=memory.getInt("DialogueStep");
        if (step==0 && List.of("name","home","power_choice").contains(action)) {
            memory.putString("DialogueAnswerOne",action);
            VairanMemory.record(p,"decision",action);
            say(p,switch (action) {
                case "name" -> "dialogue_name_reply";
                case "home" -> "dialogue_home_reply";
                default -> "dialogue_power_reply";
            });
            memory.putInt("DialogueStep",1);
            prompt(p,memory);
            return true;
        }
        if (step==1 && List.of("remember_name","remember_face","place","people","protect","revenge").contains(action)) {
            memory.putString("DialogueAnswerTwo",action);
            VairanMemory.record(p,"decision",action);
            say(p,"dialogue_reply_"+action);
            memory.putInt("DialogueStep",2);
            prompt(p,memory);
            return true;
        }
        if (step==2 && action.equals("ask_more")) {
            memory.putInt("DialogueStep",3);
            prompt(p,memory);
            return true;
        }
        if (step==3 && List.of("ask_vairan","ask_home","ask_price").contains(action)) {
            say(p,"dialogue_reply_"+action);
            VairanMemory.record(p,"question",action);
            memory.putInt("DialogueStep",2);
            prompt(p,memory);
            return true;
        }
        return false;
    }

    private static void observe(ServerPlayerEntity p,NbtCompound memory) {
        String observation;
        if (ModIntegrations.isAvaritiaWeapon(p)) observation="avaritia_observation";
        else if (memory.getInt("BookReads")>0) observation="book_observation";
        else if (memory.getInt("Bosses")>0) observation="boss_observation";
        else if (memory.getInt("Deaths")>1) observation="death_observation";
        else if (VairanMemory.strengthScore(p)>=65) observation="strength_observation";
        else if (memory.getInt("Wisdom")>0) observation="wisdom_observation";
        else return;
        if (observation.equals(memory.getString("LastTrialObservation"))) return;
        say(p,observation);
        memory.putString("LastTrialObservation",observation);
    }

    static boolean act(ServerPlayerEntity p,String action) {
        var world=p.getServerWorld();
        var state=KrakenState.get(world.getServer());
        if (!inside(p,state)) return false;
        var memory=state.data.getCompound(KEY+p.getUuid());
        long now=world.getTime();
        if (!memory.getBoolean("Present") || now<memory.getLong("Ready")) return false;
        boolean impatient=action.equals("impatient");
        if (impatient) {
            say(p,"impatient_player");
            say(p,"impatient_reply");
            VairanMemory.record(p,"decision","impatient_war");
            KrakenEncounter.grant(p,"this_means_war");
            action="war";
        }
        if (dialogueChoice(p,memory,action)) {
            memory.putLong("Ready",now+10);
            state.markDirty();
            return true;
        }
        if (action.equals("leave") && memory.getBoolean("Won")) {
            var target=world.getServer().getOverworld();
            if (!state.data.contains(VeilGate.SURFACE)) return false;
            var dest=VeilGate.landing(target,BlockPos.fromLong(state.data.getLong(VeilGate.SURFACE)));
            if (dest==null) return false;
            p.stopRiding();
            p.teleport(target,dest.getX()+.5,dest.getY(),dest.getZ()+.5,0,0);
            if (p.getServerWorld()!=target) return false;
            p.fallDistance=0;
            memory.remove("Present");
            state.markDirty();
            return true;
        }
        if (action.equals("talk")) {
            if (!memory.getBoolean("Playing") && !memory.getBoolean("Won")) {
                memory.putBoolean("FirstDialogueDone",false);
                memory.putInt("DialogueStep",0);
            }
            prompt(p,memory);
            memory.putLong("Ready",now+10);
            state.markDirty();
            return true;
        }
        if (memory.getBoolean("Won")) return false;
        if (action.equals("surrender")) {
            if (!memory.getBoolean("Playing")) return false;
            memory.putBoolean("Playing",false);
            memory.putBoolean("Surrendered",true);
            memory.putInt("Focus",0);
            memory.putInt("Surrenders",memory.getInt("Surrenders")+1);
            VairanMemory.record(p,"decision","surrender");
            KrakenEncounter.grant(p,"given_up");
            SealGuard.clear(p,memory);
            say(p,"surrender_response");
            prompt(p,memory);
            state.markDirty();
            return true;
        }
        if (Seals.NAMES.contains(action)) return Seals.choose(p,state,memory,action);
        boolean rewind=action.equals("rewind");
        if (rewind!=memory.getBoolean("Playing")) return false;
        if (!rewind && !impatient && !memory.getBoolean("FirstDialogueDone") && memory.getInt("DialogueStep")<2) return false;
        if (!rewind && !action.equals("war") && !action.equals("bargain")) return false;
        if (rewind && !world.getGameRules().getBoolean(LOOPS)) return false;
        var origin=BlockPos.fromLong(state.data.getLong("PalaceDoor")).up();
        if (!world.isAir(origin) || !world.isAir(origin.up()) || !world.getBlockState(origin.down()).isSolidBlock(world,origin.down()))
            return false;
        if (rewind) {
            int count=memory.getInt("Rewinds")+1;
            memory.putInt("Rewinds",count);
            if (count==1) KrakenEncounter.grant(p,"rewind_time");
            if (count>=world.getGameRules().getInt(REPEATS)) KrakenEncounter.grant(p,"over_and_over_again");
            say(p,count==1 ? "returned" : "times",count);
            say(p,memory.getString("Choice").equals("war") ? "remember_war" : "remember_bargain");
        } else {
            if (!memory.getString("DialogueAnswerOne").isEmpty()) say(p,switch (memory.getString("DialogueAnswerOne")) {
                case "name" -> "reflect_name";
                case "home" -> "reflect_home";
                case "power_choice" -> "reflect_power";
                default -> "reflect_uncertain";
            });
            if (!memory.getString("DialogueAnswerTwo").isEmpty()) say(p,"reflect_"+memory.getString("DialogueAnswerTwo"));
            memory.putBoolean("FirstDialogueDone",true);
            memory.putString("Choice",action);
            memory.putBoolean("Playing",true);
            memory.putBoolean("Surrendered",false);
            VairanMemory.record(p,"decision",action);
            if (action.equals("war")) {
                say(p,"reflect_war");
                KrakenEncounter.grant(p,"you_want_a_war");
            }
            if (action.equals("bargain")) {
                say(p,"reflect_bargain");
                KrakenEncounter.grant(p,"youve_come_to_bargain");
            }
            if (action.equals("war")) {
                say(p,"power");
                say(p,"strength_hint");
            } else say(p,"trust");
        }
        SealGuard.clear(p,memory);
        SealGuard.floor(p,state,0);
        TrialHistory.remember(p,memory);
        KrakenEncounter.grant(p,"the_game");
        for (var slot : net.minecraft.entity.EquipmentSlot.values()) {
            var id=net.minecraft.registry.Registries.ITEM.getId(p.getEquippedStack(slot).getItem());
            if (ModIntegrations.isAvaritiaItem(id)) KrakenEncounter.grant(p,"avaritia");
        }
        HourkeeperView.send(p,origin.down(),rewind,false);
        memory.putInt("Attempts",memory.getInt("Attempts")+1);
        memory.putLong("Ready",now+20);
        memory.remove("Picks");
        memory.putInt("Round",0);
        memory.putInt("Focus",3);
        memory.putInt("Ticks",0);
        state.markDirty();
        p.stopRiding();
        p.teleport(world,origin.getX()+.5,origin.getY(),origin.getZ()+.5,180,0);
        p.fallDistance=0;
        prompt(p,memory);
        return true;
    }

    static void tick(ServerPlayerEntity p,KrakenState state) {
        String key=KEY+p.getUuid();
        if (!inside(p,state)) {
            if (state.data.contains(key) && state.data.getCompound(key).getBoolean("Present")) {
                state.data.getCompound(key).remove("Present");
                SealGuard.floor(p,state,0);
                state.markDirty();
            }
            return;
        }
        if (!state.data.contains(key)) state.data.put(key,new NbtCompound());
        var m=state.data.getCompound(key);
        if (!m.getBoolean("Won") && (!m.getBoolean("Present") || p.getServerWorld().getTime()%20==0))
            HourkeeperView.send(p,BlockPos.fromLong(state.data.getLong("PalaceDoor")),false,false);
        if (!m.getBoolean("Present")) {
            m.putBoolean("Present",true);
            SealGuard.floor(p,state,m.getBoolean("Playing") ? m.getInt("Round") : 0);
            state.markDirty();
            KrakenEncounter.grant(p,"temple");
            KrakenEncounter.grant(p,"come_to_bargain");
            if (m.getInt("PalaceDeaths")>=2) KrakenEncounter.grant(p,"again");
            if (m.getInt("Attempts")>0 && !m.getBoolean("Won")) say(p,"returned");
            if (state.data.contains("UnholyConfessions."+p.getUuid())) say(p,"ocean");
            var healer=HealerWorld.get(p.getServerWorld().getServer()).minds.get(p.getUuid());
            if (healer!=null && healer.lastAid>=0) say(p,"healer");
            var story=VairanMemory.get(state,p.getUuid());
            if (!story.getBoolean("VairanMeetingSceneSeen")) StoryCutscene.start(p,StoryCutscene.Type.VAIRAN,null);
            else prompt(p,m);
            return;
        }
        if (m.getBoolean("Won")) {
            var portal=BlockPos.fromLong(state.data.getLong("PalaceDoor")).north(3).up();
            if (p.getBlockPos().equals(portal)) act(p,"leave");
            return;
        }
        if (!m.getBoolean("Playing")) return;
        int round=m.getInt("Round"), focus=m.getInt("Focus"), ticks=m.getInt("Ticks");
        if (focus==0) {
            if (p.getServerWorld().getGameRules().getBoolean(LOOPS)) return;
            m.putBoolean("Playing",false);
            prompt(p,m);
            state.markDirty();
            return;
        }
        if (m.getInt("TrialTicks")<12000) {
            m.putInt("TrialTicks",m.getInt("TrialTicks")+5);
            if (m.getInt("TrialTicks")>=12000) KrakenEncounter.grant(p,"mia");
            state.markDirty();
        }
        if (m.getInt("Wave")!=0) {
            if (p.getServerWorld().getTime()%20==0) SealGuard.spawn(p,state,m);
            return;
        }
        if (round==3) return;
        int side=(round+m.getInt("Rewinds")+(m.getString("Choice").equals("war")?1:0))%2==0 ? 1 : -1;
        var tile=BlockPos.fromLong(state.data.getLong("PalaceDoor")).add(side*3,1,0);
        int limit=100-round*15;
        p.getServerWorld().spawnParticles(p,ParticleTypes.END_ROD,false,tile.getX()+.5,tile.getY()+.25,
            tile.getZ()+.5,8,.42,.18,.42,.01);
        p.sendMessage(Text.translatable("trial.lycanitesreborn."+(side>0 ? "east" : "west"),
            round+1,focus,(limit-ticks+19)/20),true);
        m.putInt("Ticks",ticks+5);
        state.markDirty();
        if (ticks+5<limit) return;
        m.putInt("Ticks",0);
        if (p.squaredDistanceTo(tile.getX()+.5,tile.getY(),tile.getZ()+.5)>2.25) {
            if (focus==1) TrialHistory.fail(m);
            else m.putInt("Focus",focus-1);
            if (focus==1) {
                say(p,"failed");
                if (p.getServerWorld().getGameRules().getBoolean(LOOPS)) button(p,"rewind");
            }
            return;
        }
        m.putInt("Round",round+1);
        m.putInt("Wave",(1<<(round+1))-1);
        SealGuard.floor(p,state,round+1);
        SealGuard.spawn(p,state,m);
        say(p,"wave",round+1);
        if (round<2) {
            say(p,round==0 ? "stronger" : "wisdom");
        }
    }

    static void win(ServerPlayerEntity p,KrakenState state,NbtCompound m) {
        HourkeeperView.send(p,BlockPos.fromLong(state.data.getLong("PalaceDoor")),false,true);
        SealGuard.floor(p,state,0);
        VairanMemory.record(p,"boss","vairan_trial");
        VairanMemory.record(p,"advancement","in_the_end");
        VairanMemory.record(p,"advancement","the_final_gates");
        VairanMemory.record(p,"monologue","trial.lycanitesreborn.final_line");
        m.putBoolean("Won",true);
        m.putBoolean("Playing",false);
        p.giveItemStack(LycanitesFabric.BLACK_BOOK.getDefaultStack());
        KrakenEncounter.grant(p,"unforgettable");
        KrakenEncounter.grant(p,"the_final_gates");
        StoryCutscene.start(p,StoryCutscene.Type.FINAL,null);
    }

    private PalaceTrial() {}
}
