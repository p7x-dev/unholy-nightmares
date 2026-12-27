package com.lycanitesreborn.fabric.mixin;

import com.lycanitesreborn.fabric.StoryCutsceneCamera;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class StoryHandMixin {
    @Inject(method="renderHand",at=@At("HEAD"),cancellable=true)
    private void unholy$hideHandDuringCutscene(Camera camera,float tickDelta,Matrix4f matrix,CallbackInfo ci) {
        if(StoryCutsceneCamera.active()) ci.cancel();
    }
}
