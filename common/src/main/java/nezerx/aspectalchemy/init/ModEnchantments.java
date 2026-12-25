package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;

import java.util.List;

public final class ModEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.ENCHANTMENT);

    public static final RegistrySupplier<Enchantment> CAPACITY = ENCHANTMENTS.register("capacity",
            () -> new BottleEnchantment(Enchantment.Rarity.UNCOMMON, 3, 5, 45, 10));

    public static final RegistrySupplier<Enchantment> ELONGATION = ENCHANTMENTS.register("elongation",
            () -> new BottleEnchantment(Enchantment.Rarity.UNCOMMON, 3, 8, 48, 10));

    public static final RegistrySupplier<Enchantment> FRUGALITY = ENCHANTMENTS.register("frugality",
            () -> new BottleEnchantment(Enchantment.Rarity.VERY_RARE, 2, 18, 68, 15));

    public static final RegistrySupplier<Enchantment> QUICK_SIP = ENCHANTMENTS.register("quick_sip",
            () -> new BottleEnchantment(Enchantment.Rarity.COMMON, 2, 1, 41, 12));

    private ModEnchantments() {}

    public static void register() {
        ENCHANTMENTS.register();
    }

    public static List<Enchantment> getAllBottleEnchantments() {
        return List.of(CAPACITY.get(), ELONGATION.get(), FRUGALITY.get(), QUICK_SIP.get());
    }

    public static final class BottleEnchantment extends Enchantment {
        private final int maxLevel;
        private final int minBaseCost;
        private final int maxBaseCost;
        private final int costPerLevel;

        public BottleEnchantment(Rarity rarity, int maxLevel, int minBaseCost, int maxBaseCost, int costPerLevel) {
            super(rarity, ModEnchantmentsPlatform.getBottleCategory(), EquipmentSlot.values());
            this.maxLevel = maxLevel;
            this.minBaseCost = minBaseCost;
            this.maxBaseCost = maxBaseCost;
            this.costPerLevel = costPerLevel;
        }

        @Override
        public int getMaxLevel() {
            return this.maxLevel;
        }

        @Override
        public int getMinCost(int level) {
            return this.minBaseCost + (level - 1) * this.costPerLevel;
        }

        @Override
        public int getMaxCost(int level) {
            return this.maxBaseCost + (level - 1) * this.costPerLevel;
        }

        @Override
        public boolean canEnchant(ItemStack stack) {
            return BottleEnchantmentHelper.isBottleItem(stack.getItem());
        }
    }
}
