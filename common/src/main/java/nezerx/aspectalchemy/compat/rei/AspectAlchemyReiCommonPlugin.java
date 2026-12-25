package nezerx.aspectalchemy.compat.rei;

import me.shedaniel.rei.api.common.entry.comparison.EntryComparator;
import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.entry.type.EntryTypeRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.compat.viewer.RecipeViewerDataHelper;
import nezerx.aspectalchemy.init.ModItems;

public class AspectAlchemyReiCommonPlugin implements REICommonPlugin {

    @Override
    public void registerEntryTypes(EntryTypeRegistry registry) {
        registry.register(ReiAspect.TYPE_ID, ReiAspect.DEFINITION);
    }

    @Override
    public void registerItemComparators(ItemComparatorRegistry registry) {
        EntryComparator<ItemStack> potionComparator = (context, stack) -> {
            String key = RecipeViewerDataHelper.getPotionSubtypeKey(stack);
            if (key.isEmpty()) {
                return 0L;
            }
            long hash = 0xcbf29ce484222325L;
            for (int i = 0; i < key.length(); i++) {
                hash ^= key.charAt(i);
                hash *= 0x100000001b3L;
            }
            return hash;
        };
        registry.register(potionComparator,
                ModItems.POTION_SMALL.get(),
                ModItems.POTION_MEDIUM.get(),
                ModItems.POTION_LARGE.get());
    }
}
