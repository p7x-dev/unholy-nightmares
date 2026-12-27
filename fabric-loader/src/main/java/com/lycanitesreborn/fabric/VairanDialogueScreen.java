package com.lycanitesreborn.fabric;

import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Focused dialogue panel with explicit player intent choices. */
final class VairanDialogueScreen extends Screen {
    private final String prompt;
    private final List<String> choices;

    private VairanDialogueScreen(VairanDialogue packet){
        super(Text.translatable("dialogue.lycanitesreborn.title"));
        prompt=packet.prompt();
        choices=Arrays.stream(packet.choices().split(";")).filter(s->!s.isBlank()).limit(5).toList();
    }

    static void register(){
        ClientPlayNetworking.registerGlobalReceiver(VairanDialogue.ID,(packet,context)->{
            if(packet.mode()!=0) return;
            context.client().setScreen(new VairanDialogueScreen(packet));
        });
    }

    @Override protected void init(){
        int width=Math.min(300,this.width-32),x=(this.width-width)/2;
        int top=this.height/2+20;
        for(int i=0;i<choices.size();i++){
            String action=choices.get(i);
            addDrawableChild(ButtonWidget.builder(Text.translatable("trial.lycanitesreborn."+action),button->{
                ClientPlayNetworking.send(new VairanDialogue(1,"",action));
                close();
            }).dimensions(x,top+i*27,width,22).build());
        }
    }

    @Override public boolean shouldPause(){return false;}
    @Override public boolean shouldCloseOnEsc(){return true;}
    @Override public void render(DrawContext context,int mouseX,int mouseY,float delta){
        renderBackground(context,mouseX,mouseY,delta);
        int width=Math.min(340,this.width-24),left=(this.width-width)/2;
        int top=this.height/2-72,bottom=this.height/2+30+choices.size()*27;
        context.fill(left,top,left+width,bottom,0xe90b1017);
        context.fill(left,top,left+width,top+2,0xffa77d50);
        context.drawCenteredTextWithShadow(textRenderer,Text.translatable("dialogue.lycanitesreborn.title")
            .formatted(Formatting.GOLD),this.width/2,top+12,0xffe6d9c5);
        Text line=Text.translatable("trial.lycanitesreborn."+prompt);
        context.drawTextWrapped(textRenderer,line,left+16,top+34,width-32,0xfff1eee8);
        super.render(context,mouseX,mouseY,delta);
    }
}
