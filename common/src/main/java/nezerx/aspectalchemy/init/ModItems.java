package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumables;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.item.AlchemistsGuideItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.ITEM);

    private static Item.Properties itemProps(String name) {
        return new Item.Properties().setId(ResourceKey.create(
                Registries.ITEM,
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, name)
        ));
    }

    public static final RegistrySupplier<Item> GLASS_BOTTLE_SMALL = ITEMS.register("glass_bottle_small",
            () -> new Item(itemProps("glass_bottle_small").arch$tab(CreativeModeTabs.INGREDIENTS)));
    public static final RegistrySupplier<Item> GLASS_BOTTLE_MEDIUM = ITEMS.register("glass_bottle_medium",
            () -> new Item(itemProps("glass_bottle_medium").arch$tab(CreativeModeTabs.INGREDIENTS)));
    public static final RegistrySupplier<Item> GLASS_BOTTLE_LARGE = ITEMS.register("glass_bottle_large",
            () -> new Item(itemProps("glass_bottle_large").arch$tab(CreativeModeTabs.INGREDIENTS)));

    public static final RegistrySupplier<Item> POTION_SMALL = ITEMS.register("potion_small",
            () -> new MultiUsePotionItem(itemProps("potion_small").stacksTo(1).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK), 2, GLASS_BOTTLE_SMALL));
    public static final RegistrySupplier<Item> POTION_MEDIUM = ITEMS.register("potion_medium",
            () -> new MultiUsePotionItem(itemProps("potion_medium").stacksTo(1).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK), 3, GLASS_BOTTLE_MEDIUM));
    public static final RegistrySupplier<Item> POTION_LARGE = ITEMS.register("potion_large",
            () -> new MultiUsePotionItem(itemProps("potion_large").stacksTo(1).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK), 4, GLASS_BOTTLE_LARGE));

    public static final RegistrySupplier<Item> ALCHEMISTS_GUIDE = ITEMS.register("alchemists_guide",
            () -> new AlchemistsGuideItem(itemProps("alchemists_guide")
                    .stacksTo(1)
                    .arch$tab(CreativeModeTabs.TOOLS_AND_UTILITIES)
            )
    );

    public static void register() {
        ITEMS.register();
    }
}
