package com.lycanitesreborn.fabric;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Reads the save-local story notes privately to the player holding the book. */
final class BlackBookItem extends Item {
    BlackBookItem() { super(new Settings().maxCount(1)); }

    @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity user,Hand hand) {
        if (!(user instanceof ServerPlayerEntity player))
            return TypedActionResult.success(user.getStackInHand(hand),world.isClient);
        var state=KrakenState.get(player.getServer());
        var memory=VairanMemory.get(state,player.getUuid());
        int reads=memory.getInt("BookReads")+1;
        VairanMemory.record(player,"book_read",Integer.toString(reads));
        VairanDreams.queueMessage(player,memory,"book");
        state.markDirty();

        player.sendMessage(Text.translatable("book.lycanitesreborn.title"),false);
        player.sendMessage(Text.translatable(reads==1 ? "book.lycanitesreborn.opening" : "book.lycanitesreborn.return"),false);
        var entries=VairanMemory.events(memory);
        int shown=0;
        for (int i=entries.size()-1;i>=0 && shown<6;i--) {
            var event=entries.getCompound(i);
            String type=event.getString("Type");
            if (type.equals("book_read")) continue;
            player.sendMessage(entry(type,event.getString("Detail")),false);
            shown++;
        }
        if (shown==0) player.sendMessage(Text.translatable("book.lycanitesreborn.blank"),false);
        player.sendMessage(Text.translatable(reads==1 ? "book.lycanitesreborn.reveal_first" : "book.lycanitesreborn.reveal_again"),false);
        return TypedActionResult.success(user.getStackInHand(hand),false);
    }

    private static Text entry(String type,String detail) {
        return switch (type) {
            case "dimension" -> Text.translatable("book.lycanitesreborn.dimension",detail);
            case "absence" -> Text.translatable("book.lycanitesreborn.absence",detail);
            case "death" -> Text.translatable("book.lycanitesreborn.death",detail);
            case "boss" -> Text.translatable("book.lycanitesreborn.boss",detail);
            case "decision" -> Text.translatable("book.lycanitesreborn.decision",detail);
            case "advancement" -> Text.translatable("book.lycanitesreborn.advancement",detail);
            case "monologue" -> Text.translatable("book.lycanitesreborn.monologue",Text.translatable(detail));
            case "dream_wake" -> Text.translatable("book.lycanitesreborn.dream_wake",detail);
            default -> Text.translatable("book.lycanitesreborn.event",type);
        };
    }
}
