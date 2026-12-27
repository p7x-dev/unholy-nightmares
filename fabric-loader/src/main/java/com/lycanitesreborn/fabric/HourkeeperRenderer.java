package com.lycanitesreborn.fabric;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

final class HourkeeperRenderer {
    private static final Identifier PALETTE = Identifier.of(LycanitesFabric.MOD_ID,"textures/entity/hourkeeper.png");
    private static final WildModel<?> MODEL = new WildModel<>("hourkeeper","idle",64,false);
    private static BlockPos center;
    private static net.minecraft.client.world.ClientWorld scene;
    private static long expires, reversedAt;

    static void register() {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,client) -> {
            center=null;
            scene=null;
        });
        ClientPlayNetworking.registerGlobalReceiver(HourkeeperView.ID,(view,context) -> {
            var world=context.client().world;
            if (world==null || view.hidden()) {
                center=null;
                scene=null;
                return;
            }
            if (center==null || !center.equals(view.center())) reversedAt=-100;
            center=view.center();
            scene=world;
            expires=world.getTime()+(world.getRegistryKey()==VeilGate.VEIL ? 45 : 240);
            if (view.rewind()) reversedAt=world.getTime();
        });
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (center==null) return;
            var world=context.world();
            if (world!=scene || world.getTime()>expires) {
                center=null;
                scene=null;
                return;
            }
            var eye=context.camera().getPos();
            if (context.consumers()==null || !center.isWithinDistance(eye,15)) return;
            boolean visiting=world.getRegistryKey()!=VeilGate.VEIL;
            var at=visiting ? center : center.north(3).up();
            var matrices=context.matrixStack();
            float delta=context.tickCounter().getTickDelta(false);
            float elapsed=world.getTime()-reversedAt+delta;
            boolean reverse=elapsed>=0 && elapsed<30;
            int cutsceneAge=StoryCutsceneCamera.sceneAge();
            int cutscene=StoryCutsceneCamera.sceneId();
            boolean speaking=StoryCutsceneCamera.active()
                && (cutscene==StoryCutscene.Type.VAIRAN.ordinal() || cutscene==StoryCutscene.Type.DREAM.ordinal())
                && cutsceneAge>=38 && cutsceneAge<150;
            String animation=speaking || reverse ? "rewind" : "idle";
            float animationTime=speaking ? (cutsceneAge-38+delta)/20f : reverse ? elapsed/20f : world.getTime()%240+delta;
            matrices.push();
            try {
                matrices.translate(at.getX()+.5-eye.x,at.getY()+.65-eye.y,at.getZ()+.5-eye.z);
                if (visiting) matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation(
                    (float)Math.atan2(eye.x-at.getX()-.5,eye.z-at.getZ()-.5)));
                float size=visiting ? .045f : .065f;
                matrices.scale(size,size,-size);
                MODEL.renderProjection(matrices,context.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(PALETTE)),
                    animation,animationTime,
                    WorldRenderer.getLightmapCoordinates(world,at.up(2)),0xffffffff);
            } finally {
                matrices.pop();
            }
        });
    }

    static BlockPos cutsceneFocus() {
        return center==null ? null : center.north(3).up();
    }

    private HourkeeperRenderer() {}
}
