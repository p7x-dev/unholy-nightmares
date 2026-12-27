package com.lycanitesreborn.fabric.mixin;

import com.lycanitesreborn.fabric.ModSettingsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionsScreen.class)
abstract class OptionsScreenMixin {
    @Inject(method="init", at=@At("TAIL"))
    private void unholy$addSettingsButton(CallbackInfo ci) {
        Screen parent = (Screen)(Object)this;
        var access = (ScreenAccessor)parent;
        int width = access.unholy$getWidth();
        int height = access.unholy$getHeight();
        int buttonWidth = Math.min(120, width - 8);
        int x = width - buttonWidth - 4;
        int y = 6;
        access.unholy$addDrawableChild(ButtonWidget.builder(
            Text.translatable("options.unholy_nightmares.button"),
            button -> MinecraftClient.getInstance().setScreen(new ModSettingsScreen(parent)))
            .dimensions(x, y, buttonWidth, 20).build());
    }
}
