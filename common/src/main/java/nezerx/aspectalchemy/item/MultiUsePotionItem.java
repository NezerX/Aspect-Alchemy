package nezerx.aspectalchemy.item;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Prediction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.function.Consumer;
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

    public Item getEmptyBottle() {
        return emptyBottle.get();
    }

    public int getSipsLeft(ItemStack stack) {
        return PotionStackAdapter.getSipsLeft(stack, maxSips);
    }

    public void setSipsLeft(ItemStack stack, int sips) {
        PotionStackAdapter.setSipsLeft(stack, sips, maxSips);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        Player player = user instanceof Player p ? p : null;

        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
        }

        if (level instanceof ServerLevel serverLevel) {
            for (MobEffectInstance effect : PotionStackAdapter.getAllEffects(stack)) {
                if (effect.getEffect().value().isInstantaneous()) {
                    effect.getEffect().value().applyInstantaneousEffect(serverLevel, player, player, user, effect.getAmplifier(), 1.0D);
                } else {
                    user.addEffect(new MobEffectInstance(effect));
                }
            }
        }

        if (player != null) {
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                int sips = getSipsLeft(stack) - 1;
                if (sips <= 0) {
                    stack.shrink(1);
                    ItemStack empty = new ItemStack(emptyBottle.get());
                    if (stack.isEmpty()) {
                        return empty;
                    } else if (!player.getInventory().add(empty)) {
                        player.drop(empty, false, Prediction.SERVER_ONLY);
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
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltip, flag);
        int sips = getSipsLeft(stack);
        tooltip.accept(Component.translatable("item.aspectalchemy.tooltip.sips", sips, maxSips)
                .withStyle(style -> style.withColor(0xAAAAAA)));
    }
}
