package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Consumables;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.item.AlchemistsGuideItem;
import nezerx.aspectalchemy.item.MultiUseEmptyBottleItem;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;

import java.util.List;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.ITEM);

    private static Item.Properties itemProps(String name) {
        return new Item.Properties().setId(ResourceKey.create(
                Registries.ITEM,
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, name)
        ));
    }

    public static final RegistrySupplier<Item> GLASS_BOTTLE_SMALL = ITEMS.register("glass_bottle_small",
            () -> new MultiUseEmptyBottleItem(itemProps("glass_bottle_small").arch$tab(CreativeModeTabs.INGREDIENTS)));
    public static final RegistrySupplier<Item> GLASS_BOTTLE_MEDIUM = ITEMS.register("glass_bottle_medium",
            () -> new MultiUseEmptyBottleItem(itemProps("glass_bottle_medium").arch$tab(CreativeModeTabs.INGREDIENTS)));
    public static final RegistrySupplier<Item> GLASS_BOTTLE_LARGE = ITEMS.register("glass_bottle_large",
            () -> new MultiUseEmptyBottleItem(itemProps("glass_bottle_large").arch$tab(CreativeModeTabs.INGREDIENTS)));

    public static final RegistrySupplier<Item> POTION_SMALL = ITEMS.register("potion_small",
            () -> new MultiUsePotionItem(itemProps("potion_small").stacksTo(1)
                    .component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE), 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> POTION_MEDIUM = ITEMS.register("potion_medium",
            () -> new MultiUsePotionItem(itemProps("potion_medium").stacksTo(1)
                    .component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE), 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> POTION_LARGE = ITEMS.register("potion_large",
            () -> new MultiUsePotionItem(itemProps("potion_large").stacksTo(1)
                    .component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE), 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> WATER_BOTTLE_SMALL = ITEMS.register("water_bottle_small",
            () -> new MultiUseFluidBottleItem(itemProps("water_bottle_small").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.WATER, 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> WATER_BOTTLE_MEDIUM = ITEMS.register("water_bottle_medium",
            () -> new MultiUseFluidBottleItem(itemProps("water_bottle_medium").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.WATER, 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> WATER_BOTTLE_LARGE = ITEMS.register("water_bottle_large",
            () -> new MultiUseFluidBottleItem(itemProps("water_bottle_large").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.WATER, 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> HONEY_BOTTLE_SMALL = ITEMS.register("honey_bottle_small",
            () -> new MultiUseFluidBottleItem(itemProps("honey_bottle_small").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.HONEY, 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> HONEY_BOTTLE_MEDIUM = ITEMS.register("honey_bottle_medium",
            () -> new MultiUseFluidBottleItem(itemProps("honey_bottle_medium").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.HONEY, 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> HONEY_BOTTLE_LARGE = ITEMS.register("honey_bottle_large",
            () -> new MultiUseFluidBottleItem(itemProps("honey_bottle_large").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.HONEY, 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> LAVA_BOTTLE_LARGE = ITEMS.register("lava_bottle_large",
            () -> new MultiUseFluidBottleItem(itemProps("lava_bottle_large").stacksTo(1).fireResistant()
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.LAVA, 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> MILK_BOTTLE_SMALL = ITEMS.register("milk_bottle_small",
            () -> new MultiUseFluidBottleItem(itemProps("milk_bottle_small").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.MILK, 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> MILK_BOTTLE_MEDIUM = ITEMS.register("milk_bottle_medium",
            () -> new MultiUseFluidBottleItem(itemProps("milk_bottle_medium").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.MILK, 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> MILK_BOTTLE_LARGE = ITEMS.register("milk_bottle_large",
            () -> new MultiUseFluidBottleItem(itemProps("milk_bottle_large").stacksTo(1)
                    .enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE)
                    .arch$tab(CreativeModeTabs.FOOD_AND_DRINKS),
                    MultiUseFluidBottleItem.FluidKind.MILK, 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> ALCHEMISTS_GUIDE = ITEMS.register("alchemists_guide",
            () -> new AlchemistsGuideItem(itemProps("alchemists_guide")
                    .stacksTo(1)
                    .arch$tab(CreativeModeTabs.TOOLS_AND_UTILITIES)
            )
    );

    public static ItemStack createInsightPotionStack() {
        Holder<Potion> insightPotion = ModPotions.getInsightHolder().orElse(null);
        if (insightPotion == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = PotionContents.createItemStack(Items.POTION, insightPotion);
        Holder<MobEffect> insight = ModEffects.getInsightHolder().orElse(null);
        if (insight != null) {
            int duration = AlchemyConfig.get().baseEffectDuration;
            MobEffectInstance inst = new MobEffectInstance(insight, duration, 0, false, true, true);
            AlchemyEngine.BrewResult brew = AlchemyEngine.buildBrewResult(List.of(inst), null);
            stack.set(DataComponents.CUSTOM_NAME, brew.buildBrewName(false));
        }
        return stack;
    }

    public static void register() {
        ITEMS.register();
    }
}
