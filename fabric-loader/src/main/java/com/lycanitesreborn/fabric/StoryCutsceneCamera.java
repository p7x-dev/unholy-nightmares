package com.lycanitesreborn.fabric;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;

/** Supplies a private orbiting camera for the player whose intro is playing. */
public final class StoryCutsceneCamera {
    private static volatile boolean active;
    private static volatile int targetEntityId=-1;
    private static volatile int age;
    private static volatile int duration=160;
    private static volatile int scene=-1;
    private static volatile BlockPos focus;
    record Animation(String clip,float seconds) {}

    private StoryCutsceneCamera() {}

    static void begin(int entityId,int sceneId,BlockPos focusPos,int sceneDuration) {
        targetEntityId=entityId;
        scene=sceneId;
        focus=focusPos;
        age=0;
        duration=Math.max(1,sceneDuration);
        active=true;
    }

    static void tick() { if(active) age++; }
    static void end() { active=false; targetEntityId=-1; scene=-1; focus=null; age=0; duration=160; }
    public static boolean active() { return active; }
    static int sceneAge() { return age; }
    static int sceneId() { return scene; }
    static Animation animationFor(int entityId,java.util.Map<String,Float> clips) {
        if(!active || entityId!=targetEntityId || clips.isEmpty()) return null;
        float seconds=age/20f;
        String reveal=first(clips,"emerge","rise","appear","pulse","roar","attack","strike","cast");
        String action=first(clips,"roar","attack","strike","cast","scream","pulse");
        String idle=first(clips,"idle","guard","hover","swim","walk");
        if(seconds<2.8f && reveal!=null) return new Animation(reveal,Math.min(seconds,clips.get(reveal)));
        if(seconds>=7.0f && seconds<9.0f && action!=null) {
            float actionTime=seconds-7.0f;
            if(actionTime<clips.get(action)) return new Animation(action,actionTime);
        }
        if(idle!=null) return new Animation(idle,seconds%clips.get(idle));
        String fallback=clips.keySet().iterator().next();
        return new Animation(fallback,seconds%clips.get(fallback));
    }

    private static String first(java.util.Map<String,Float> clips,String... names) {
        for(String name:names) if(clips.containsKey(name)) return name;
        return null;
    }

    public static void apply(Camera camera,Entity focused,float tickDelta) {
        if(!active) return;
        var client=MinecraftClient.getInstance();
        if(client.world==null) return;
        double t=MathHelper.clamp((age+tickDelta)/duration,0.0,1.0);
        Entity target=client.world.getEntityById(targetEntityId);
        Vec3d center;
        if(focus!=null) center=focus.toCenterPos().add(0,.35,0);
        else {
            if(target==null || !target.isAlive()) target=focused;
            if(target==null) return;
            center=target.getPos().add(0,target.getHeight()*.56,0);
        }
        double angle,radius,vertical;
        if(scene==StoryCutscene.Type.VAIRAN.ordinal() || scene==StoryCutscene.Type.DREAM.ordinal()) {
            double eased=t*t*(3-2*t);
            angle=.95+eased*1.25;
            radius=scene==StoryCutscene.Type.DREAM.ordinal()?3.8-1.0*eased:4.4-1.1*eased;
            vertical=(scene==StoryCutscene.Type.DREAM.ordinal()?2.6:3.0)-1.2*eased+Math.sin(t*Math.PI*2)*.18;
        } else if(scene>=StoryCutscene.Type.ASH_BOSS.ordinal()) {
            double eased=t*t*(3-2*t);
            double start=-Math.PI*.48,arc=2.1*Math.PI,far=11.5,near=7.4,baseY=3.0,wave=.65;
            switch(scene) {
                case 9 -> { start=-Math.PI*.15; far=10.5; near=6.8; baseY=1.8; wave=.35; }
                case 10 -> { start=-Math.PI*.62; arc=2.5*Math.PI; far=12; near=8.5; baseY=3.6; wave=.9; }
                case 11 -> { start=-Math.PI*.35; arc=1.65*Math.PI; far=13; near=9.5; baseY=4.4; wave=.3; }
                case 12 -> { start=-Math.PI*.8; arc=2.8*Math.PI; far=10; near=7.6; baseY=2.7; wave=.2; }
                case 13 -> { start=-Math.PI*.1; arc=1.8*Math.PI; far=11; near=6.7; baseY=2.0; wave=.4; }
                case 14 -> { start=-Math.PI*.55; arc=2.25*Math.PI; far=13.5; near=9; baseY=4.2; wave=.55; }
                case 15 -> { start=-Math.PI*.7; arc=2.5*Math.PI; far=10.5; near=6.2; baseY=3.1; wave=.8; }
                default -> { }
            }
            angle=start+eased*arc;
            radius=far+(near-far)*eased;
            vertical=baseY+Math.sin(t*Math.PI*2)*wave;
        } else {
            double eased=t*t*(3-2*t);
            angle=-Math.PI*.38+eased*Math.PI*1.72;
            radius=9.0-2.0*Math.sin(Math.PI*eased);
            vertical=2.2+Math.sin(t*Math.PI*2)*.7;
        }
        // Four deliberate movie shots: establish the arena, reveal the figure,
        // cut close for its gesture, then widen to leave the player with the threat.
        if(t<.24) { angle-=.32; radius+=1.8; vertical+=1.0; }
        else if(t<.52) { angle+=.58; radius-=1.0; vertical-=.65; }
        else if(t<.74) { angle+=1.42; radius-=2.15; vertical+=.35; }
        else { angle+=2.65; radius+=1.15; vertical+=.7; }
        double px=center.x+Math.cos(angle)*radius;
        double pz=center.z+Math.sin(angle)*radius;
        double py=center.y+vertical;
        CameraAccess access=(CameraAccess)camera;
        access.unholy$setThirdPerson(true);
        access.unholy$setPos(px,py,pz);
        double dx=center.x-px,dy=center.y-py,dz=center.z-pz;
        double horizontal=Math.sqrt(dx*dx+dz*dz);
        float yaw=(float)(MathHelper.atan2(dz,dx)*MathHelper.DEGREES_PER_RADIAN)-90f;
        float pitch=(float)(-MathHelper.atan2(dy,horizontal)*MathHelper.DEGREES_PER_RADIAN);
        access.unholy$setRotation(yaw,pitch);
    }

    public interface CameraAccess {
        void unholy$setPos(double x,double y,double z);
        void unholy$setRotation(float yaw,float pitch);
        void unholy$setThirdPerson(boolean thirdPerson);
    }
}
