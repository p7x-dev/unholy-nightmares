package com.lycanitesreborn.fabric.mixin;

import com.lycanitesreborn.fabric.VeilTextures;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="net.minecraft.client.texture.ResourceTexture$TextureData")
abstract class VeilTextureMixin {
    @ModifyArgs(method="load", at=@At(value="INVOKE",
        target="Lnet/minecraft/client/texture/ResourceTexture$TextureData;<init>(Lnet/minecraft/client/resource/metadata/TextureResourceMetadata;Lnet/minecraft/client/texture/NativeImage;)V"))
    private static void unholyScaleTexture(Args args, ResourceManager manager, Identifier id) {
        NativeImage image=args.get(1);
        NativeImage hd=VeilTextures.highDetailImage(manager,id);
        if (hd!=null) { image.close(); args.set(1,hd); return; }
        if (!VeilTextures.shouldScale(id,image.getWidth(),image.getHeight())
                || image.getFormat()!=NativeImage.Format.RGBA) return;
        int longest=Math.max(image.getWidth(),image.getHeight());
        args.set(1,VeilTextures.resize(image,VeilTextures.targetSize(image.getWidth(),longest),
            VeilTextures.targetSize(image.getHeight(),longest),false));
    }
}
