package com.lycanitesreborn.fabric;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.IOException;

/** Client-side magnification, only during texture loading. No vanilla pixels are stored in the pack. */
public final class VeilTextures {
    static { TextureConfig.load(); }

    public static NativeImage highDetailImage(ResourceManager manager, Identifier texture) {
        if (!TextureConfig.useHighDetailModTextures() || !texture.getNamespace().equals(LycanitesFabric.MOD_ID)) return null;
        String path = texture.getPath();
        String hdPath;
        if (path.startsWith("textures/")) {
            int extension = path.lastIndexOf('.');
            hdPath = extension < 0 ? path + "_hd.png" : path.substring(0, extension) + "_hd" + path.substring(extension);
        } else {
            hdPath = "textures/" + path + "_hd.png";
        }
        try {
            var resource = manager.getResource(Identifier.of(texture.getNamespace(), hdPath));
            if (resource.isEmpty()) return null;
            NativeImage image;
            try (var input = resource.get().getInputStream()) { image = NativeImage.read(input); }
            int max = TextureConfig.highDetailModTextureResolution();
            int longest = Math.max(image.getWidth(), image.getHeight());
            if (longest <= max) return image;
            int width = Math.max(1, image.getWidth() * max / longest);
            int height = Math.max(1, image.getHeight() * max / longest);
            return resize(image, width, height, false);
        } catch (IOException | RuntimeException error) {
            LycanitesFabric.LOGGER.warn("Could not load optional high-detail texture {}", hdPath, error);
            return null;
        }
    }

    public static boolean shouldScale(Identifier id,int width,int height) {
        int target=TextureConfig.vanillaTextureTarget();
        if (target<=0 || !id.getNamespace().equals("minecraft") || Math.max(width,height)>=target) return false;
        String path=id.getPath();
        if (path.contains("font/") || path.contains("colormap/") || path.contains("palette")
                || path.contains("lightmap") || path.contains("map_icons")) return false;
        var client=MinecraftClient.getInstance();
        if (client==null || client.getResourcePackManager()==null
                || client.getResourcePackManager().getEnabledIds().stream().noneMatch(idValue -> idValue.startsWith("file/Unholy-Nightmares-"))) return false;
        return true;
    }

    public static int targetSize(int dimension,int longest) {
        return Math.max(1,(dimension*TextureConfig.vanillaTextureTarget()+longest/2)/longest);
    }

    public static NativeImage resize(NativeImage src,int width,int height,boolean bevel) {
        int w=src.getWidth(),h=src.getHeight();
        var out=new NativeImage(width,height,false);
        for (int y=0;y<height;y++) for (int x=0;x<width;x++) {
            int sx=x*w/width,sy=y*h/height;
            int color=src.getColor(sx,sy);
            if (bevel) {
                if (y==0 || sy!=((y-1)*h/height)) color=tint(color,7);
                else if (y==height-1 || sy!=((y+1)*h/height)) color=tint(color,-9);
            }
            out.setColor(x,y,color);
        }
        src.close();
        return out;
    }

    private static int tint(int pixel,int amount) {
        int c=pixel&0xff000000;
        for(int shift=0;shift<=16;shift+=8)
            c|=Math.clamp(((pixel>>shift)&255)+amount,0,255)<<shift;
        return c;
    }
}
