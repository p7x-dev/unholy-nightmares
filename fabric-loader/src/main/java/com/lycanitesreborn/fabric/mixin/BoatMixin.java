package com.lycanitesreborn.fabric.mixin;

import net.minecraft.entity.vehicle.BoatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BoatEntity.class)
abstract class BoatMixin {
    @Shadow private BoatEntity.Location location;
    @Shadow private boolean pressingLeft;
    @Shadow private boolean pressingRight;
    @Shadow private boolean pressingForward;
    @Shadow private float yawVelocity;
    @Unique private float unholyThrust;
    @Unique private static final boolean UNHOLY_SMOOTH = !Boolean.getBoolean("unholy.vanillaBoats");

    // Vanilla calls this only for the locally controlled boat, after water drag.
    @Inject(method = "updatePaddles", at = @At("HEAD"))
    private void unholySteer(CallbackInfo ci) {
        if (!UNHOLY_SMOOTH || location != BoatEntity.Location.IN_WATER) {
            unholyThrust = 0;
            return;
        }
        int turn = (pressingRight ? 1 : 0) - (pressingLeft ? 1 : 0);
        // Vanilla adds one more degree in the chosen direction immediately afterwards.
        yawVelocity = yawVelocity * (turn == 0 ? .55f : .96f) - turn * .28f;
        unholyThrust = pressingForward ? Math.min(1f, unholyThrust + .2f) : 0;
    }

    @ModifyConstant(method = "updatePaddles", constant = @Constant(floatValue = .04f))
    private float unholyRow(float thrust) {
        return UNHOLY_SMOOTH && location == BoatEntity.Location.IN_WATER ? thrust * unholyThrust : thrust;
    }
}
