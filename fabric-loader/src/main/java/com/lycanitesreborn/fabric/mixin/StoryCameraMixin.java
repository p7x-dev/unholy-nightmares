package com.lycanitesreborn.fabric.mixin;

import com.lycanitesreborn.fabric.StoryCutsceneCamera;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class StoryCameraMixin implements StoryCutsceneCamera.CameraAccess {
    @Invoker("setPos") public abstract void unholy$setPos(double x,double y,double z);
    @Invoker("setRotation") public abstract void unholy$setRotation(float yaw,float pitch);
    @Accessor("thirdPerson") public abstract void unholy$setThirdPerson(boolean thirdPerson);

    @Inject(method="update",at=@At("TAIL"))
    private void unholy$cinematicCamera(BlockView area,Entity focusedEntity,boolean thirdPerson,
                                         boolean inverseView,float tickDelta,CallbackInfo ci) {
        StoryCutsceneCamera.apply((Camera)(Object)this,focusedEntity,tickDelta);
    }
}
