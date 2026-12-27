package com.lycanitesreborn.fabric;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Small settings page linked from Minecraft's Options screen. */
public final class ModSettingsScreen extends Screen {
    private final Screen parent;
    private ButtonWidget cutscenes;
    private ButtonWidget veinMining;
    private ButtonWidget veinLimit;
    private ButtonWidget treeFelling;
    private ButtonWidget treeLimit;

    public ModSettingsScreen(Screen parent) {
        super(Text.translatable("options.unholy_nightmares.title"));
        this.parent = parent;
    }

    @Override protected void init() {
        int x = width / 2 - 100;
        int y = Math.max(46, height / 2 - 68);
        cutscenes = addDrawableChild(ButtonWidget.builder(cutsceneText(), button -> {
            VairanConfig.setCutscenesEnabled(!VairanConfig.cutscenesEnabled);
            button.setMessage(cutsceneText());
        }).dimensions(x, y, 200, 20).build());
        veinMining = addDrawableChild(ButtonWidget.builder(veinText(), button -> {
            BulkToolConfig.veinMiningEnabled = !BulkToolConfig.veinMiningEnabled;
            BulkToolConfig.save();
            button.setMessage(veinText());
        }).dimensions(x, y + 25, 200, 20).build());
        veinLimit = addDrawableChild(ButtonWidget.builder(veinLimitText(), button -> {
            BulkToolConfig.maxVeinBlocks = next(BulkToolConfig.maxVeinBlocks, 256);
            BulkToolConfig.save();
            button.setMessage(veinLimitText());
        }).dimensions(x, y + 50, 200, 20).build());
        treeFelling = addDrawableChild(ButtonWidget.builder(treeText(), button -> {
            BulkToolConfig.treeFellingEnabled = !BulkToolConfig.treeFellingEnabled;
            BulkToolConfig.save();
            button.setMessage(treeText());
        }).dimensions(x, y + 75, 200, 20).build());
        treeLimit = addDrawableChild(ButtonWidget.builder(treeLimitText(), button -> {
            BulkToolConfig.maxTreeBlocks = next(BulkToolConfig.maxTreeBlocks, 512);
            BulkToolConfig.save();
            button.setMessage(treeLimitText());
        }).dimensions(x, y + 100, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.back"), button -> close())
            .dimensions(x, Math.min(height - 28, y + 130), 200, 20).build());
    }

    private static int next(int current, int max) {
        int next = current * 2;
        return next > max ? 16 : next;
    }

    private static Text toggle(String key, boolean enabled) {
        return Text.translatable(key, Text.translatable(enabled ? "options.on" : "options.off"));
    }

    private static Text cutsceneText() { return toggle("options.unholy_nightmares.cutscenes", VairanConfig.cutscenesEnabled); }
    private static Text veinText() { return toggle("options.unholy_nightmares.vein_mining", BulkToolConfig.veinMiningEnabled); }
    private static Text treeText() { return toggle("options.unholy_nightmares.tree_felling", BulkToolConfig.treeFellingEnabled); }
    private static Text veinLimitText() { return Text.translatable("options.unholy_nightmares.vein_limit", BulkToolConfig.maxVeinBlocks); }
    private static Text treeLimitText() { return Text.translatable("options.unholy_nightmares.tree_limit", BulkToolConfig.maxTreeBlocks); }

    @Override public void close() {
        if (client != null) client.setScreen(parent);
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 24, 0xffffff);
        super.render(context, mouseX, mouseY, delta);
    }
}
