package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** A personal, letterboxed pixel-art epilogue. Esc closes without a completion packet. */
final class EpilogueScreen extends Screen {
    private final ShrineScene scene;
    private int age;
    private boolean lastFrame;

    private EpilogueScreen(ShrineScene scene) {
        super(Text.translatable("story.lycanitesreborn.home"));
        this.scene=scene;
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ShrineScene.ID,(scene,ctx) ->
            ctx.client().setScreen(new EpilogueScreen(scene)));
    }

    @Override public boolean shouldPause() { return false; }

    @Override public void tick() {
        if (lastFrame) {
            ClientPlayNetworking.send(scene);
            close();
        } else if (age<ShrineScene.LENGTH) age++;
    }

    private static int blend(int a,int b,double t) {
        int result=0xff000000;
        for (int shift=0;shift<=16;shift+=8) {
            int from=(a>>shift)&255, to=(b>>shift)&255;
            result|=((int)(from+(to-from)*t))<<shift;
        }
        return result;
    }

    private static void disc(DrawContext g,int x,int y,int r,int color) {
        for (int row=-r;row<=r;row++) {
            int span=(int)Math.sqrt(r*r-row*row);
            g.fill(x-span,y+row,x+span+1,y+row+1,color);
        }
    }

    private static void hand(DrawContext g,int len,double theta) {
        for (int i=0;i<len;i++) {
            int x=160+(int)Math.round(Math.sin(theta)*i), y=68-(int)Math.round(Math.cos(theta)*i);
            g.fill(x-1,y-1,x+1,y+1,0xffffedba);
        }
    }

    private static void daisy(DrawContext g,int x,int y,int step) {
        int fur=0xff211c32;
        g.fill(x-11,y-13,x+6,y-5,fur);
        g.fill(x+3,y-20,x+12,y-10,fur);
        g.fill(x+10,y-16,x+16,y-12,fur);
        g.fill(x+4,y-23,x+7,y-18,fur);
        g.fill(x+9,y-22,x+11,y-18,fur);
        g.fill(x+4,y-12,x+11,y-10,0xffd95646);
        g.fill(x+9,y-17,x+10,y-16,0xffffdf93);
        for (int i=0;i<8;i++) g.fill(x-11-i,y-12-i/2,x-8-i,y-9-i/2,fur);
        for (int foot : new int[]{-9,3}) {
            g.fill(x+foot+step,y-6,x+foot+step+3,y,fur);
            g.fill(x+foot-step+2,y-6,x+foot-step+4,y,fur);
        }
    }

    @Override public void render(DrawContext g,int mouseX,int mouseY,float delta) {
        g.fill(0,0,width,height,0xff090915);
        float scale=Math.min(width/320f,height/180f);
        var matrices=g.getMatrices();
        matrices.push();
        matrices.translate((width-320*scale)/2,(height-180*scale)/2,0);
        matrices.scale(scale,scale,1);
        double t=Math.min(ShrineScene.LENGTH,age+delta);
        double dawn=Math.clamp((t-70)/95,0,1);
        g.fillGradient(0,14,320,151,blend(0x100e28,0x645384,dawn),blend(0x504174,0xffc182,dawn));
        for (int i=0;i<54;i++) {
            int x=(i*173)%320,y=16+(i*i*13)%75;
            if (i>=54*dawn) g.fill(x,y,x+1,y+1,0xfff6d5aa);
        }
        if (t<98) {
            int radius=(int)(33*Math.min(1,(98-t)/28));
            for (int i=0;i<12;i++) {
                double a=i*Math.PI/6;
                disc(g,160+(int)(radius*Math.sin(a)),68+(int)(radius*Math.cos(a)),i%3==0?2:1,0xffffd78b);
            }
            double a=Math.max(0,1-t/68);
            hand(g,radius-3,a*a*12);
            hand(g,radius/2,a*a*3);
        }
        int sun=119-(int)(dawn*58);
        disc(g,160,sun,16,0xffffdc8d);
        disc(g,160,sun,13,0xfffff2c9);
        for (int x=0;x<320;x++) {
            int ridge=104+(int)(9*Math.sin(x*.057)+6*Math.cos(x*.11)+3*Math.sin(x*.22));
            g.fill(x,ridge,x+1,151,0xff41345b);
        }
        g.fillGradient(0,113,320,151,0xff64557d,0xff262641);
        for (int i=0;i<14;i++) {
            int x=160+(int)(6*Math.sin(i+t*.07));
            g.fill(x-i,114+i*2,x+i+1,115+i*2,blend(0x817598,0xffda92,dawn));
        }
        g.fill(0,141,320,152,0xff18152b);
        if (t>=115) {
            int x=(int)Math.min(132,20+(t-115)*1.6);
            daisy(g,x,142,x==132?0:(int)(2*Math.sin(t*.55)));
        }
        if (t>190) {
            g.fill(185,106,194,120,0xff211c32);
            g.fill(183,116,196,134,0xff211c32);
            g.fill(184,133,188,142,0xff211c32);
            g.fill(191,133,195,142,0xff211c32);
        }
        matrices.pop();
        String key=t<85?"dawn":t<160?"silence":"home";
        g.drawCenteredTextWithShadow(textRenderer,Text.translatable("story.lycanitesreborn."+key),
            width/2,(int)(height/2+72*scale),0xfff6dfbd);
        if (age==ShrineScene.LENGTH) lastFrame=true;
    }
}
