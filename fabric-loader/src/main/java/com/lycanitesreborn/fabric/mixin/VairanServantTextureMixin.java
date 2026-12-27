package com.lycanitesreborn.fabric.mixin;

import net.minecraft.client.render.entity.VillagerEntityRenderer;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerEntityRenderer.class)
abstract class VairanServantTextureMixin {
    @Inject(method = "getTexture", at = @At("HEAD"), cancellable = true)
    private void lycanitesreborn$servantTexture(VillagerEntity villager, CallbackInfoReturnable<Identifier> cir) {
        if (villager.getCommandTags().contains("unholy_vairan_servant"))
            cir.setReturnValue(Identifier.of("lycanitesreborn", "textures/entity/vairan_servant.png"));
    }
}
