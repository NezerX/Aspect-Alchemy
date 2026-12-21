package nezerx.aspectalchemy.alchemy;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Shared, Modonomicon-independent definitions and evaluation helpers for the
 * starter brewing examples shown in the guidebook.
 *
 * <p>All results are evaluated dynamically against {@link AspectAlchemyData} and
 * {@link AlchemyEngine#brew(List)} so datapack overrides or removals never crash.
 */
public final class GuideExampleRecipes {
    /** Tier I starter pair: sugar + feather -> Speed I. */
    public static final List<Item> TIER_1_ITEMS = List.of(
            Items.SUGAR,
            Items.FEATHER
    );

    /** Tier II trio extending Tier I: sugar + feather + rabbit's foot -> Speed II (pure). */
    public static final List<Item> TIER_2_ITEMS = List.of(
            Items.SUGAR,
            Items.FEATHER,
            Items.RABBIT_FOOT
    );

    /** Tier III trio with rare double-aspect reagent: echo shard + blaze powder + redstone -> Strength III + Speed I. */
    public static final List<Item> TIER_3_ITEMS = List.of(
            Items.ECHO_SHARD,
            Items.BLAZE_POWDER,
            Items.REDSTONE
    );

    /** Primary rare double-aspect reagent highlighted in {@link #TIER_3_ITEMS}. */
    public static final Item TIER_3_RARE_ITEM = Items.ECHO_SHARD;

    /** All items in {@link #TIER_3_ITEMS} that carry a double aspect in default 1.21.1 data. */
    public static final Set<Item> TIER_3_DOUBLE_ASPECT_ITEMS = Set.of(
            Items.ECHO_SHARD,
            Items.BLAZE_POWDER
    );

    public record ExampleBrew(
            List<Item> ingredients,
            @Nullable Item rareIngredient,
            AlchemyEngine.BrewResult result,
            ItemStack potionStack,
            List<List<AspectAlchemyData.AspectEntry>> ingredientAspects
    ) {
        public boolean isEmpty() {
            return this.result.isEmpty();
        }
    }

    private GuideExampleRecipes() {}

    public static ExampleBrew tier1() {
        return evaluate(TIER_1_ITEMS, null);
    }

    public static ExampleBrew tier2() {
        return evaluate(TIER_2_ITEMS, null);
    }

    public static ExampleBrew tier3() {
        return evaluate(TIER_3_ITEMS, TIER_3_RARE_ITEM);
    }

    public static ExampleBrew evaluate(List<Item> items, @Nullable Item rareIngredient) {
        List<Item> safeItems = new ArrayList<>(items.size());
        List<ItemStack> stacks = new ArrayList<>(items.size());
        List<List<AspectAlchemyData.AspectEntry>> aspects = new ArrayList<>(items.size());

        for (Item item : items) {
            if (item == null || item == Items.AIR) {
                continue;
            }
            safeItems.add(item);
            stacks.add(new ItemStack(item));
            aspects.add(AspectAlchemyData.getGroupedAspects(item));
        }

        AlchemyEngine.BrewResult result = stacks.isEmpty()
                ? AlchemyEngine.BrewResult.EMPTY
                : AlchemyEngine.brew(stacks);

        ItemStack potionStack = result.isEmpty()
                ? new ItemStack(Items.POTION)
                : PotionStackAdapter.createPotionStack(Items.POTION, result);

        return new ExampleBrew(
                List.copyOf(safeItems),
                rareIngredient,
                result,
                potionStack,
                List.copyOf(aspects)
        );
    }

    /** Returns true if the given item currently has any aspect with power 2 or more. */
    public static boolean hasDoubleAspect(Item item) {
        if (item == null || item == Items.AIR) {
            return false;
        }
        for (AspectAlchemyData.AspectEntry entry : AspectAlchemyData.getGroupedAspects(item)) {
            if (entry.power() >= 2) {
                return true;
            }
        }
        return false;
    }
}
