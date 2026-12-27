package com.lycanitesreborn.fabric;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.text.ClickEvent;
import java.util.List;

/** Each witness makes one claim. Exactly one claim is true. */
final class Seals {
    static final List<String> NAMES=List.of("tide","bell","hour");
    private static final List<String> ORDERS=List.of("012","120","201","021","210","102");

    static String order(NbtCompound m) {
        int base=m.getString("Choice").equals("war") ? 3 : 0;
        return ORDERS.get(Math.floorMod(base+m.getInt("Attempts")-1+m.getInt("Mistakes"),6));
    }

    private static Text label(char seal) {
        return Text.translatable("trial.lycanitesreborn."+NAMES.get(seal-'0'));
    }

    private static Text sequence(String picks) {
        var text=Text.empty();
        for (int i=0;i<picks.length();i++) {
            if (i>0) text.append(" → ");
            text.append(label(picks.charAt(i)));
        }
        return text;
    }

    static void ask(ServerPlayerEntity p,NbtCompound m) {
        var answer=order(m);
        PalaceTrial.say(p,"riddle");
        if (m.contains("LastAnswer")) PalaceTrial.say(p,"recall",sequence(m.getString("LastAnswer")));
        // Speak in fixed witness order so the chat order cannot give the answer away.
        boolean alternate=(m.getInt("Attempts")+m.getInt("Mistakes"))%2==0;
        for (char seal='0';seal<='2';seal++) {
            int rank=answer.indexOf(seal);
            if (alternate) {
                switch (rank) {
                    case 0 -> PalaceTrial.say(p,"before",label(seal),label(answer.charAt(2)));
                    case 1 -> PalaceTrial.say(p,"first",label(seal));
                    case 2 -> PalaceTrial.say(p,"second",label(seal));
                }
            } else {
                if (rank==0) PalaceTrial.say(p,"not_first",label(seal));
                else PalaceTrial.say(p,"before",label(seal),label(answer.charAt((rank+1)%3)));
            }
        }
        options(p,m.getString("Picks"));
    }

    private static void options(ServerPlayerEntity p,String picks) {
        var menu=Text.empty();
        if (!picks.isEmpty()) menu.append(sequence(picks)).append(" → ");
        for (int i=0;i<NAMES.size();i++) {
            char seal=(char)('0'+i);
            if (picks.indexOf(seal)>=0) continue;
            var click=new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/unholy_trial "+NAMES.get(i));
            menu.append(Text.literal("[").append(label(seal)).append("]").styled(
                style -> style.withColor(Formatting.AQUA).withClickEvent(click))).append(" ");
        }
        p.sendMessage(menu,false);
    }

    static boolean choose(ServerPlayerEntity p,KrakenState state,NbtCompound m,String action) {
        if (m.getInt("Wave")!=0 || !m.getBoolean("Playing") || m.getInt("Round")!=3 || m.getInt("Focus")<=0) return false;
        char seal=(char)('0'+NAMES.indexOf(action));
        String picks=m.getString("Picks");
        if (picks.indexOf(seal)>=0) return false;
        picks+=seal;
        state.markDirty();
        if (picks.length()<3) {
            m.putString("Picks",picks);
            options(p,picks);
            return true;
        }
        m.remove("Picks");
        m.putString("LastAnswer",picks);
        if (order(m).equals(picks)) {
            VairanMemory.record(p,"wisdom","correct_seal_sequence");
            PalaceTrial.win(p,state,m);
        } else {
            KrakenEncounter.grant(p,"almost_easy");
            m.putInt("Mistakes",m.getInt("Mistakes")+1);
            if (m.getInt("Focus")==1) TrialHistory.fail(m);
            else m.putInt("Focus",m.getInt("Focus")-1);
            m.putLong("Ready",p.getServerWorld().getTime()+15);
            PalaceTrial.say(p,"wrong");
            PalaceTrial.prompt(p,m);
        }
        return true;
    }

    private Seals() {}
}
