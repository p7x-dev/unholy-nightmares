package com.lycanitesreborn.fabric;

import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.item.ArmorItem.Type;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

final class Equipment {
    private static Identifier id(String path) {
        return Identifier.of(LycanitesFabric.MOD_ID, path);
    }

    private record Metal(String name, String ingredient, int durability, float speed, int bonus,
                         int enchantability) implements ToolMaterial {
        public int getDurability() { return durability; }
        public float getMiningSpeedMultiplier() { return speed; }
        public float getAttackDamage() { return bonus; }
        public int getEnchantability() { return enchantability; }
        public TagKey<Block> getInverseTag() { return BlockTags.INCORRECT_FOR_NETHERITE_TOOL; }
        public Ingredient getRepairIngredient() { return Ingredient.ofItems(Registries.ITEM.get(id(ingredient))); }
        Item.Settings settings() {
            return name.equals("infernal") ? new Item.Settings().fireproof() : new Item.Settings();
        }
        Item.Settings tool(float damage, float speed) {
            return settings().attributeModifiers(MiningToolItem.createAttributeModifiers(this, damage, speed - 4));
        }
    }

    private static final class Relic extends SwordItem {
        private final RegistryEntry<StatusEffect> effect;
        private final int duration;
        private final int cooldown;

        Relic(Metal metal, int damage, float speed, RegistryEntry<StatusEffect> effect, int duration, int cooldown) {
            super(metal, metal.settings().attributeModifiers(SwordItem.createAttributeModifiers(
                metal, damage - metal.bonus - 1, speed - 4)));
            this.effect = effect;
            this.duration = duration;
            this.cooldown = cooldown;
        }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
            var stack = player.getStackInHand(hand);
            if (player.getItemCooldownManager().isCoolingDown(this)) return TypedActionResult.fail(stack);
            if (!world.isClient) {
                player.addStatusEffect(new StatusEffectInstance(effect, duration, 0));
                player.getItemCooldownManager().set(this, cooldown);
                stack.damage(3, player, hand == Hand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
            return TypedActionResult.success(stack, world.isClient);
        }
    }

    private static void add(String name, Item item) {
        Registry.register(Registries.ITEM, id(name), item);
    }

    private static void set(Metal metal, int factor, float toughness, float resistance) {
        String prefix = metal.name + "_";
        add(prefix+"pickaxe", new PickaxeItem(metal, metal.tool(1,1.2f)));
        add(prefix+"axe", new AxeItem(metal, metal.tool(6,.9f)));
        add(prefix+"hoe", new HoeItem(metal, metal.tool(-metal.bonus,4)));
        add(prefix+"shovel", new ShovelItem(metal, metal.tool(1.5f,1)));
        var defense = Map.of(Type.HELMET,3, Type.CHESTPLATE,8, Type.LEGGINGS,6, Type.BOOTS,3, Type.BODY,0);
        var armor = Registry.registerReference(Registries.ARMOR_MATERIAL, id(metal.name),
            new ArmorMaterial(defense, metal.enchantability, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE,
                metal::getRepairIngredient, List.of(new ArmorMaterial.Layer(id(metal.name))), toughness, resistance));
        for (var type : List.of(Type.HELMET, Type.CHESTPLATE, Type.LEGGINGS, Type.BOOTS)) {
            add(prefix+type.getName(), new ArmorItem(armor, type, metal.settings().maxDamage(type.getMaxDamage(factor))));
        }
    }

    static void register() {
        var titanium = new Metal("titanium","titanium_alloy_ingot",2800,10,5,16);
        var adamantite = new Metal("adamantite","adamantite_ingot",4200,12,6,12);
        var infernal = new Metal("infernal","infernal_steel_ingot",5000,13,7,18);
        var astral = new Metal("astral","enderium_ingot",3600,11,5,22);
        var abyssal = new Metal("abyssal","abyssal_steel_ingot",6500,15,8,15);
        var voidMetal = new Metal("void","void_alloy_ingot",9000,18,9,20);
        var nightmare = new Metal("nightmare","nightmare_alloy_ingot",14000,22,10,16);
        set(abyssal,66,3.5f,.12f);
        set(voidMetal,75,4,.1f);
        set(nightmare,90,4.5f,.18f);
        add("abyssal_scythe",new Relic(abyssal,23,1.1f,StatusEffects.REGENERATION,120,600));
        add("void_blade",new Relic(voidMetal,28,1.5f,StatusEffects.INVISIBILITY,120,500));
        add("nightmare_greatsword",new Relic(nightmare,36,.8f,StatusEffects.ABSORPTION,200,700));
        set(titanium,42,2.5f,.05f);
        set(adamantite,54,4,.15f);
        set(infernal,58,3,.1f);
        set(astral,46,2,.05f);
        add("titanium_longsword",new Relic(titanium,12,1.5f,StatusEffects.SPEED,80,300));
        add("adamantite_sword",new Relic(adamantite,15,1.6f,StatusEffects.RESISTANCE,60,400));
        add("infernal_greatsword",new Relic(infernal,19,.9f,StatusEffects.FIRE_RESISTANCE,160,500));
        add("astral_glaive",new Relic(astral,24,1.3f,StatusEffects.SLOW_FALLING,120,360));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 != 0) return;
            for (var player : server.getPlayerManager().getPlayerList()) {
                if (player.isSpectator() || !player.isAlive()) continue;
                if (!(player.getEquippedStack(EquipmentSlot.HEAD).getItem() instanceof ArmorItem helmet)) continue;
                var material = helmet.getMaterial();
                var key = material.getKey();
                if (key.isEmpty() || !key.get().getValue().getNamespace().equals(LycanitesFabric.MOD_ID)) continue;
                String name = key.get().getValue().getPath();
                boolean full = true;
                for (var stack : player.getArmorItems()) {
                    if (!(stack.getItem() instanceof ArmorItem piece) || piece.getMaterial() != material) {
                        full = false;
                        break;
                    }
                }
                if (!full) continue;
                RegistryEntry<StatusEffect> effect;
                switch (name) {
                    case "infernal" -> {
                        if (player.isOnFire() && !player.isInLava())
                            player.setFireTicks(Math.max(0,player.getFireTicks()-10));
                        continue;
                    }
                    case "astral" -> effect = StatusEffects.JUMP_BOOST;
                    case "titanium" -> effect = StatusEffects.HASTE;
                    case "adamantite" -> {
                        if (player.getHealth() > player.getMaxHealth()*.35f) continue;
                        effect = StatusEffects.RESISTANCE;
                    }
                    case "abyssal" -> {
                        if (!player.isSubmergedInWater()) continue;
                        player.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING,60,0,true,false,true));
                        effect = StatusEffects.DOLPHINS_GRACE;
                    }
                    case "void" -> {
                        if (player.getWorld().getRegistryKey()!=VeilGate.VEIL) continue;
                        if (!player.isSneaking() && player.getVelocity().y < -.25)
                            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING,40,0,true,false,true));
                        effect = StatusEffects.RESISTANCE;
                    }
                    case "nightmare" -> {
                        effect = player.getHealth() <= player.getMaxHealth()*.5f
                            ? StatusEffects.RESISTANCE : StatusEffects.SPEED;
                    }
                    default -> { continue; }
                }
                player.addStatusEffect(new StatusEffectInstance(effect,45,0,true,false,true));
            }
        });
    }
}
