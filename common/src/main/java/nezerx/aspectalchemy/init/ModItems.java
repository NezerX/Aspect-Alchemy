package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.item.AlchemistsGuideItem;
import nezerx.aspectalchemy.item.MultiUseEmptyBottleItem;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;

import java.util.List;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.ITEM);

    public static final RegistrySupplier<Item> GLASS_BOTTLE_SMALL = ITEMS.register("glass_bottle_small", () -> new MultiUseEmptyBottleItem(new Item.Properties()));
    public static final RegistrySupplier<Item> GLASS_BOTTLE_MEDIUM = ITEMS.register("glass_bottle_medium", () -> new MultiUseEmptyBottleItem(new Item.Properties()));
    public static final RegistrySupplier<Item> GLASS_BOTTLE_LARGE = ITEMS.register("glass_bottle_large", () -> new MultiUseEmptyBottleItem(new Item.Properties()));

    public static final RegistrySupplier<Item> POTION_SMALL = ITEMS.register("potion_small", () -> new MultiUsePotionItem(new Item.Properties().stacksTo(1), 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> POTION_MEDIUM = ITEMS.register("potion_medium", () -> new MultiUsePotionItem(new Item.Properties().stacksTo(1), 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> POTION_LARGE = ITEMS.register("potion_large", () -> new MultiUsePotionItem(new Item.Properties().stacksTo(1), 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> WATER_BOTTLE_SMALL = ITEMS.register("water_bottle_small",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.WATER, 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> WATER_BOTTLE_MEDIUM = ITEMS.register("water_bottle_medium",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.WATER, 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> WATER_BOTTLE_LARGE = ITEMS.register("water_bottle_large",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.WATER, 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> HONEY_BOTTLE_SMALL = ITEMS.register("honey_bottle_small",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.HONEY, 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> HONEY_BOTTLE_MEDIUM = ITEMS.register("honey_bottle_medium",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.HONEY, 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> HONEY_BOTTLE_LARGE = ITEMS.register("honey_bottle_large",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.HONEY, 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> LAVA_BOTTLE_LARGE = ITEMS.register("lava_bottle_large",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1).fireResistant(),
                    MultiUseFluidBottleItem.FluidKind.LAVA, 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> MILK_BOTTLE_SMALL = ITEMS.register("milk_bottle_small",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.MILK, 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> MILK_BOTTLE_MEDIUM = ITEMS.register("milk_bottle_medium",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.MILK, 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> MILK_BOTTLE_LARGE = ITEMS.register("milk_bottle_large",
            () -> new MultiUseFluidBottleItem(new Item.Properties().stacksTo(1),
                    MultiUseFluidBottleItem.FluidKind.MILK, 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> ALCHEMISTS_GUIDE = ITEMS.register("alchemists_guide",
            () -> new AlchemistsGuideItem(new Item.Properties()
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