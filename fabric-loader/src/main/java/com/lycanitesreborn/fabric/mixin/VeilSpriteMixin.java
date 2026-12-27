package com.lycanitesreborn.fabric.mixin;

import com.lycanitesreborn.fabric.VeilTextures;
import java.util.Collection;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.SpriteOpener;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(SpriteOpener.class)
interface VeilSpriteMixin {
    @ModifyArgs(method="method_52851", at=@At(value="INVOKE",
        target="Lnet/minecraft/client/texture/SpriteContents;<init>(Lnet/minecraft/util/Identifier;Lnet/minecraft/client/texture/SpriteDimensions;Lnet/minecraft/client/texture/NativeImage;Lnet/minecraft/resource/metadata/ResourceMetadata;)V"))
    private static void unholyScaleSprite(Args args, Collection<SpriteContents> sprites, Identifier id, Resource resource) {
        SpriteDimensions frame=args.get(1);
        NativeImage pixels=args.get(2);
        NativeImage hd=VeilTextures.highDetailImage(MinecraftClient.getInstance().getResourceManager(),id);
        if (hd!=null) {
            pixels.close();
            args.set(1,new SpriteDimensions(hd.getWidth(),hd.getHeight()));
            args.set(2,hd);
            return;
        }
        if (!VeilTextures.shouldScale(id,frame.width(),frame.height())
                || pixels.getFormat()!=NativeImage.Format.RGBA) return;
        int width=VeilTextures.targetSize(frame.width(),Math.max(frame.width(),frame.height()));
        int height=VeilTextures.targetSize(frame.height(),Math.max(frame.width(),frame.height()));
        args.set(1,new SpriteDimensions(width,height));
        args.set(2,VeilTextures.resize(pixels,
            VeilTextures.targetSize(pixels.getWidth(),Math.max(frame.width(),frame.height())),
            VeilTextures.targetSize(pixels.getHeight(),Math.max(frame.width(),frame.height())),
            id.getPath().startsWith("block/")));
    }
}
