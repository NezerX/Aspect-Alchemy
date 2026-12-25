package nezerx.aspectalchemy.item;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

public class MultiUsePotionItem extends PotionItem {
    private final int maxSips;
    private final Supplier<Item> emptyBottle;

    public MultiUsePotionItem(Properties properties, int maxSips, Supplier<Item> emptyBottle) {
        super(properties);
        this.maxSips = maxSips;
        this.emptyBottle = emptyBottle;
    }

    public int getMaxSips() {
        return maxSips;
    }

    public int getMaxSips(ItemStack stack) {
        return BottleEnchantmentHelper.getEffectiveMaxSips(stack, maxSips);
    }

    public Item getEmptyBottle() {
        return emptyBottle.get();
    }

    public int getSipsLeft(ItemStack stack) {
        return PotionStackAdapter.getSipsLeft(stack, getMaxSips(stack));
    }

    public void setSipsLeft(ItemStack stack, int sips) {
        PotionStackAdapter.setSipsLeft(stack, sips, getMaxSips(stack));
    }

    @Override
    public int getEnchantmentValue() {
        return BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return BottleEnchantmentHelper.getDrinkDuration(stack, 32);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        int effectiveMax = getMaxSips(stack);
        return getSipsLeft(stack) < effectiveMax;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int effectiveMax = Math.max(1, getMaxSips(stack));
        return Math.round(13.0F * getSipsLeft(stack) / effectiveMax);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return PotionStackAdapter.getPotionColor(stack) & 0x00FFFFFF;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        Player player = user instanceof Player p ? p : null;

        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
        }

        if (!level.isClientSide) {
            float durationMultiplier = BottleEnchantmentHelper.getDurationMultiplier(stack);
            for (MobEffectInstance effect : PotionStackAdapter.getAllEffects(stack)) {
                if (effect.getEffect().isInstantenous()) {
                    effect.getEffect().applyInstantenousEffect(player, player, user, effect.getAmplifier(), 1.0D);
                } else {
                    int scaledDuration = durationMultiplier > 1.0F
                            ? Math.max(1, Math.round(effect.getDuration() * durationMultiplier))
                            : effect.getDuration();
                    user.addEffect(new MobEffectInstance(
                            effect.getEffect(),
                            scaledDuration,
                            effect.getAmplifier(),
                            effect.isAmbient(),
                            effect.isVisible(),
                            effect.showIcon()
                    ));
                }
            }
        }

        if (player != null) {
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild && !BottleEnchantmentHelper.shouldPreserveSipOnDrink(stack, level.getRandom())) {
                int sips = getSipsLeft(stack) - 1;
                if (sips <= 0) {
                    ItemStack empty = BottleEnchantmentHelper.copyPreservedNbt(stack, new ItemStack(emptyBottle.get()));
                    stack.shrink(1);
                    if (stack.isEmpty()) {
                        return empty;
                    } else if (!player.getInventory().add(empty)) {
                        player.drop(empty, false);
                    }
                } else {
                    setSipsLeft(stack, sips);
                }
            }
        }

        user.gameEvent(GameEvent.DRINK);
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        int sips = getSipsLeft(stack);
        tooltip.add(Component.translatable("item.aspectalchemy.tooltip.sips", sips, getMaxSips(stack))
                .withStyle(style -> style.withColor(0xAAAAAA)));
    }
}