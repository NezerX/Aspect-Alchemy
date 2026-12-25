package nezerx.aspectalchemy.item;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.component.DataComponents;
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
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;

import java.util.ArrayList;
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
    public boolean isEnchantable(ItemStack stack) {
        return stack.getCount() == 1;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        int effectiveMax = getMaxSips(stack);
        return getSipsLeft(stack) < effectiveMax;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int effectiveMax = getMaxSips(stack);
        return Math.round(13.0F * getSipsLeft(stack) / Math.max(1, effectiveMax));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return BottleEnchantmentHelper.getDrinkDuration(stack, super.getUseDuration(stack, entity));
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
                if (effect.getEffect().value().isInstantenous()) {
                    effect.getEffect().value().applyInstantenousEffect(player, player, user, effect.getAmplifier(), 1.0D);
                } else {
                    int duration = Math.max(1, Math.round(effect.getDuration() * durationMultiplier));
                    user.addEffect(new MobEffectInstance(
                            effect.getEffect(),
                            duration,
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
            if (!player.getAbilities().instabuild) {
                boolean preserved = !level.isClientSide
                        && BottleEnchantmentHelper.shouldPreserveSipOnDrink(stack, level.getRandom());
                if (!preserved) {
                    int sips = getSipsLeft(stack) - 1;
                    if (sips <= 0) {
                        ItemStack empty = BottleEnchantmentHelper.copyPreservedComponents(stack, new ItemStack(emptyBottle.get()));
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
        }

        user.gameEvent(GameEvent.DRINK);
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        if (!stack.has(DataComponents.CUSTOM_NAME)) {
            List<MobEffectInstance> effects = new ArrayList<>();
            for (MobEffectInstance effect : PotionStackAdapter.getAllEffects(stack)) {
                effects.add(effect);
            }
            if (!effects.isEmpty()) {
                AlchemyEngine.BrewResult brew = AlchemyEngine.buildBrewResult(effects, null);
                if (!brew.isEmpty()) {
                    return brew.buildBrewName(false);
                }
            }
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        int sips = getSipsLeft(stack);
        int effectiveMax = getMaxSips(stack);
        tooltip.add(Component.translatable("item.aspectalchemy.tooltip.sips", sips, effectiveMax)
                .withStyle(style -> style.withColor(0xAAAAAA)));
    }
}