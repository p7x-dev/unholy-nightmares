package com.lycanitesreborn.fabric.mixin;

import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Screen.class)
public interface ScreenAccessor {
    @Accessor("width") int unholy$getWidth();
    @Accessor("height") int unholy$getHeight();
    @Invoker("addDrawableChild") <T extends Element & Drawable & Selectable> T unholy$addDrawableChild(T child);
}
