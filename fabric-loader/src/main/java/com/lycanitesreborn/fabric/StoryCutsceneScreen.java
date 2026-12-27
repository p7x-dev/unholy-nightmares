package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Letterboxed in-world cinematic; the camera mixin supplies its moving view. */
final class StoryCutsceneScreen extends Screen {
    private final StoryCutscene scene;
    private int age;
    private boolean sent;

    private StoryCutsceneScreen(StoryCutscene scene) {
        super(Text.translatable("cutscene.lycanitesreborn.title"));
        this.scene=scene;
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(StoryCutscene.ID,(scene,context) -> {
            if (!VairanConfig.cutscenesEnabled) {
                ClientPlayNetworking.send(new StoryCutscene(scene.token(),scene.scene(),scene.targetEntityId(),true));
                return;
            }
            var focus=scene.scene()==StoryCutscene.Type.VAIRAN.ordinal() ? HourkeeperRenderer.cutsceneFocus() : null;
            StoryCutsceneCamera.begin(scene.targetEntityId(),scene.scene(),focus,duration(scene.scene()));
            context.client().setScreen(new StoryCutsceneScreen(scene));
        });
    }

    private static int duration(int id) {
        return id==StoryCutscene.Type.FINAL.ordinal()?240
            :id==StoryCutscene.Type.KRAKEN.ordinal() || id==StoryCutscene.Type.VAIRAN.ordinal()
                || id==StoryCutscene.Type.BELLKEEPER.ordinal() || id==StoryCutscene.Type.HEART.ordinal()
                || id>=StoryCutscene.Type.ASH_BOSS.ordinal()?200:id==StoryCutscene.Type.DREAM.ordinal()?220:160;
    }

    private static String titleKey(int id) {
        return "cutscene.lycanitesreborn.title."+switch(id) {
            case 0 -> "opening";
            case 1 -> "kraken";
            case 2 -> "infernal";
            case 3 -> "end";
            case 4 -> "final";
            case 5 -> "vairan";
            case 6 -> "dream";
            case 7 -> "bellkeeper";
            case 8 -> "heart";
            case 9 -> "ash";
            case 10 -> "thorn";
            case 11 -> "frost";
            case 12 -> "echo";
            case 13 -> "ettin";
            case 14 -> "behemophet";
            case 15 -> "apollyon";
            default -> "dungeon_boss";
        };
    }

    @Override public boolean shouldPause() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public void removed() { StoryCutsceneCamera.end(); }

    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers) {
        if (keyCode==GLFW.GLFW_KEY_ESCAPE || keyCode==GLFW.GLFW_KEY_SPACE) {
            finish(true);
            return true;
        }
        return super.keyPressed(keyCode,scanCode,modifiers);
    }

    private void finish(boolean skip) {
        if (sent) return;
        sent=true;
        StoryCutsceneCamera.end();
        ClientPlayNetworking.send(new StoryCutscene(scene.token(),scene.scene(),scene.targetEntityId(),skip));
        close();
    }

    @Override public void tick() {
        age++;
        StoryCutsceneCamera.tick();
        if (age>=duration(scene.scene()) && !sent) {
            finish(false);
        }
    }

    @Override public void render(DrawContext g,int mouseX,int mouseY,float delta) {
        int id=scene.scene(), ticks=duration(id);
        float progress=Math.clamp((age+delta)/ticks,0,1);
        float fade=Math.clamp(Math.min((age+delta)/12f,(ticks-age-delta)/16f),0,1);
        int alpha=(int)(fade*255);
        int bar=(int)Math.max(9,height*.075f);
        // The game world and its actual boss model remain visible behind these bars.
        g.fill(0,0,width,bar,0xf5000000);
        g.fill(0,height-bar,width,height,0xf5000000);
        if(age<32) {
            float titleAlpha=Math.clamp(Math.min((age+delta)/8f,(32-age-delta)/8f),0,1);
            g.drawCenteredTextWithShadow(textRenderer,Text.translatable(titleKey(id)),width/2,bar+7,
                ((int)(titleAlpha*255)<<24)|0xffe6d9c5);
        }
        if(id==StoryCutscene.Type.FINAL.ordinal()) {
            float lineFade=Math.clamp((age+delta-112)/32f,0,1);
            if(lineFade>0) g.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("cutscene.lycanitesreborn.final_line"),width/2,(int)(height*.79f),
                ((int)(lineFade*255)<<24)|0xffe6e1f4);
        } else if (id==StoryCutscene.Type.VAIRAN.ordinal() || id==StoryCutscene.Type.DREAM.ordinal()) {
            boolean dream=id==StoryCutscene.Type.DREAM.ordinal();
            int[] starts=dream?new int[]{0,55,110,165}:new int[]{40,78,118,158};
            int[] ends=dream?new int[]{55,110,165,220}:new int[]{78,118,158,200};
            String prefix=dream?"cutscene.lycanitesreborn.dream.":"cutscene.lycanitesreborn.vairan.";
            int line=age<starts[0]?-1:age<starts[1]?0:age<starts[2]?1:age<starts[3]?2:3;
            if (line>=0) {
                float lineFade=Math.clamp(Math.min((age+delta-starts[line])/8f,(ends[line]-age-delta)/8f),0,1);
                g.drawCenteredTextWithShadow(textRenderer,
                    Text.translatable(prefix+(line+1)),width/2,(int)(height*.79f),
                    ((int)(lineFade*255)<<24)|0xfff0e9da);
            }
        } else if (id==StoryCutscene.Type.BELLKEEPER.ordinal() || id==StoryCutscene.Type.HEART.ordinal()
                || id>=StoryCutscene.Type.ASH_BOSS.ordinal()) {
            String prefix=switch(id) {
                case 7 -> "bellkeeper.";
                case 8 -> "heart.";
                case 9 -> "ash.";
                case 10 -> "thorn.";
                case 11 -> "frost.";
                case 12 -> "echo.";
                case 13 -> "ettin.";
                case 14 -> "behemophet.";
                case 15 -> "apollyon.";
                default -> "dungeon_boss.";
            };
            int line=age<40?-1:age<90?0:age<140?1:2;
            if(line>=0) {
                float lineFade=Math.clamp(Math.min((age+delta-(line==0?40:line==1?90:140))/8f,
                    ((line==0?90:line==1?140:200)-age-delta)/8f),0,1);
                g.drawCenteredTextWithShadow(textRenderer,
                    Text.translatable("cutscene.lycanitesreborn."+prefix+(line+1)),width/2,(int)(height*.79f),
                    ((int)(lineFade*alpha)<<24)|0xfff0e9da);
            }
        } else {
            String prefix=switch(id) {
                case 0 -> "opening";
                case 1 -> "kraken";
                case 2 -> "infernal";
                case 3 -> "end";
                default -> "opening";
            };
            int line=age<36?-1:age<78?1:age<122?2:3;
            if(line>=0) {
                int y=(int)(height*.79f);
                float lineFade=Math.clamp(Math.min((age+delta-(line==1?36:line==2?78:122))/8f,
                    ((line==1?78:line==2?122:160)-age-delta)/8f),0,1);
                g.fill(width/4,y-8,width*3/4,y-7,(int)(lineFade*alpha)<<24|0xffb9945b);
                g.drawCenteredTextWithShadow(textRenderer,Text.translatable("cutscene.lycanitesreborn."+prefix+"."+line),width/2,y,
                    ((int)(lineFade*alpha)<<24)|0xfff0e9da);
            }
        }
        if (id==StoryCutscene.Type.VAIRAN.ordinal())
            g.drawTextWithShadow(textRenderer,Text.translatable("cutscene.lycanitesreborn.skip"),width-104,height-22,0xffd0c8b8);
        float black=Math.clamp(1f-progress*5f,0,1);
        if(black>0) g.fill(0,0,width,height,((int)(black*255)<<24)|0xff000000);
        float cut=0;
        for(float point:new float[]{.24f,.52f,.74f})
            cut=Math.max(cut,Math.clamp(1f-Math.abs(progress-point)/.018f,0,1));
        if(cut>0) g.fill(0,bar,width,height-bar,((int)(cut*205)<<24)|0xff000000);
    }
}
