package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** Small order panel for The Shooting Star. */
final class ShootingStarScreen extends Screen {
    private final BlockPos machine;
    ShootingStarScreen(BlockPos machine) {
        super(Text.translatable("machine.lycanitesreborn.shooting_star"));
        this.machine=machine.toImmutable();
    }
    @Override protected void init() {
        int x=width/2-105, y=height/2-61;
        addDrawableChild(ButtonWidget.builder(Text.translatable("machine.lycanitesreborn.order_all"),
            button -> send(0)).dimensions(x,y,210,20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("machine.lycanitesreborn.toggle_smelt"),
            button -> send(1)).dimensions(x,y+25,210,20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("machine.lycanitesreborn.cycle_range"),
            button -> send(3)).dimensions(x,y+50,210,20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("machine.lycanitesreborn.cycle_filter"),
            button -> send(4)).dimensions(x,y+75,210,20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("machine.lycanitesreborn.collect"),
            button -> send(2)).dimensions(x,y+100,210,20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.close"),
            button -> close()).dimensions(x,y+125,210,20).build());
    }
    private void send(int action) {
        ClientPlayNetworking.send(new ShootingStarMachine.MachineAction(machine.asLong(),action));
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context,mouseX,mouseY,delta);
        context.drawCenteredTextWithShadow(textRenderer,title,width/2,height/2-91,0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,Text.translatable("machine.lycanitesreborn.order_desc"),width/2,height/2-77,0x9FEAFF);
        super.render(context,mouseX,mouseY,delta);
    }
    @Override public boolean shouldPause() { return false; }
}
