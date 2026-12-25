package nezerx.aspectalchemy.item;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;

import java.util.Optional;
import java.util.Set;

/**
 * Shared predicate identifying vanilla potions that are unobtainable once the vanilla
 * 3-bottle Brewing Stand is replaced by Cauldron Brewing, so Creative tabs stay clean
 * without unregistering or altering any vanilla item, command, or loot table.
 */
public final class CreativePotionFilter {
    private static final Set<String> HIDDEN_POTION_PATHS = Set.of(
            "awkward",
            "thick",
            "mundane",
            "turtle_master",
            "long_turtle_master",
            "strong_turtle_master",
            "wind_charged",
            "weaving",
            "oozing",
            "infested"
    );

    private CreativePotionFilter() {}

    public static boolean shouldHideFromCreative(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
            return true;
        }
        if (!stack.is(Items.POTION) && !stack.is(Items.TIPPED_ARROW)) {
            return false;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return false;
        }
        Optional<Holder<Potion>> potionOpt = contents.potion();
        if (potionOpt.isEmpty()) {
            return false;
        }
        Identifier id = potionOpt.get().unwrapKey().map(k -> k.identifier()).orElse(null);
        if (id == null || !Identifier.DEFAULT_NAMESPACE.equals(id.getNamespace())) {
            return false;
        }
        String path = id.getPath();
        if (stack.is(Items.TIPPED_ARROW) && "water".equals(path)) {
            return true;
        }
        return path.startsWith("long_") || HIDDEN_POTION_PATHS.contains(path);
    }
}
