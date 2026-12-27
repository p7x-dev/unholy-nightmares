package com.lycanitesreborn.fabric;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

final class BellkeeperRenderer extends MobEntityRenderer<Bellkeeper,WildModel<Bellkeeper>> {
    private static final Identifier TEXTURE=Identifier.of(LycanitesFabric.MOD_ID,"textures/entity/bellkeeper.png");
    private final WildModel<Bellkeeper> echo=new WildModel<>("bellkeeper","idle",56,false);

    BellkeeperRenderer(EntityRendererFactory.Context context) {
        super(context,new WildModel<>("bellkeeper","idle",56,false),1.5f);
    }

    @Override public Identifier getTexture(Bellkeeper boss) { return TEXTURE; }

    @Override public void render(Bellkeeper boss,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light) {
        super.render(boss,yaw,delta,matrices,buffers,light);
        int pattern=boss.pattern();
        if (!boss.isAlive() || pattern<1) return;
        for (int i=0;i<pattern;i++) {
            double at=Bellkeeper.echoOffset(pattern,i);
            matrices.push();
            try {
                matrices.translate(at,.35,at);
                matrices.scale(.05f,.05f,-.05f);
                echo.renderProjection(matrices,buffers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE)),
                    "pulse",(boss.age+delta)/20f,light,0x966adeff);
            } finally {
                matrices.pop();
            }
        }
    }
}
