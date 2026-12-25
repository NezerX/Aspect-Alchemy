package nezerx.aspectalchemy.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import nezerx.aspectalchemy.alchemy.EnchantmentPreviewMenuAccess;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.network.AspectAlchemyNetworking;
import nezerx.aspectalchemy.network.EnchantmentPreviewPayload;
import nezerx.aspectalchemy.network.EnchantmentPreviewPayload.SlotEnchantment;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin extends AbstractContainerMenu implements EnchantmentPreviewMenuAccess {

    @Shadow @Final private Container enchantSlots;
    @Shadow @Final private DataSlot enchantmentSeed;
    @Shadow @Final public int[] costs;

    @Accessor("enchantSlots")
    public abstract Container aspectalchemy$getEnchantSlots();

    @Accessor("access")
    public abstract ContainerLevelAccess aspectalchemy$getAccess();

    @Accessor("enchantmentSeed")
    public abstract DataSlot aspectalchemy$getEnchantmentSeed();

    @Accessor("costs")
    public abstract int[] aspectalchemy$getCosts();

    @Invoker("getEnchantmentList")
    public abstract List<EnchantmentInstance> aspectalchemy$invokeGetEnchantmentList(ItemStack stack, int slot, int cost);

    @Unique @Nullable
    private ServerPlayer aspectalchemy$player;
    @Unique
    private int aspectalchemy$lastInsightLevel = 0;
    @Unique
    private int aspectalchemy$lastSeed = Integer.MIN_VALUE;
    @Unique
    private final int[] aspectalchemy$lastCosts = new int[3];
    @Unique
    private ItemStack aspectalchemy$lastStack = ItemStack.EMPTY;

    protected EnchantmentMenuMixin(@Nullable MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
    }

    @Inject(
            method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("RETURN")
    )
    private void aspectalchemy$capturePlayer(int containerId, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
        Arrays.fill(this.aspectalchemy$lastCosts, -1);
        if (inventory.player instanceof ServerPlayer serverPlayer) {
            this.aspectalchemy$player = serverPlayer;
        }
    }

    @Inject(method = "slotsChanged", at = @At("RETURN"))
    private void aspectalchemy$onSlotsChanged(Container container, CallbackInfo ci) {
        if (container == this.enchantSlots) {
            aspectalchemy$syncEnchantmentPreviewIfChanged();
        }
    }

    @Override
    public void aspectalchemy$syncEnchantmentPreviewIfChanged() {
        ServerPlayer player = this.aspectalchemy$player;
        if (player == null || player.level().isClientSide) {
            return;
        }

        int insightLevel = ModEffects.getInsightLevel(player);
        boolean hasInsight = insightLevel > 0;
        int seed = this.enchantmentSeed.get();
        ItemStack stack = this.enchantSlots.getItem(0);

        boolean same = insightLevel == this.aspectalchemy$lastInsightLevel
                && seed == this.aspectalchemy$lastSeed
                && Arrays.equals(this.costs, this.aspectalchemy$lastCosts)
                && ItemStack.isSameItemSameTags(stack, this.aspectalchemy$lastStack);
        if (same) {
            return;
        }

        this.aspectalchemy$lastInsightLevel = insightLevel;
        this.aspectalchemy$lastSeed = seed;
        System.arraycopy(this.costs, 0, this.aspectalchemy$lastCosts, 0, 3);
        this.aspectalchemy$lastStack = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);

        if (!hasInsight) {
            List<List<SlotEnchantment>> empty = List.of(List.of(), List.of(), List.of());
            AspectAlchemyNetworking.sendEnchantmentPreview(player, new EnchantmentPreviewPayload(this.containerId, empty));
            return;
        }

        List<List<SlotEnchantment>> slots = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) {
            int cost = this.costs[i];
            if (stack.isEmpty() || cost <= 0) {
                slots.add(List.of());
                continue;
            }
            List<EnchantmentInstance> rolled = aspectalchemy$invokeGetEnchantmentList(stack, i, cost);
            if (rolled == null || rolled.isEmpty()) {
                slots.add(List.of());
                continue;
            }
            List<SlotEnchantment> entries = new ArrayList<>(rolled.size());
            for (EnchantmentInstance instance : rolled) {
                ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(instance.enchantment);
                if (id != null) {
                    entries.add(new SlotEnchantment(id, instance.level));
                }
            }
            slots.add(List.copyOf(entries));
        }

        AspectAlchemyNetworking.sendEnchantmentPreview(player, new EnchantmentPreviewPayload(this.containerId, slots));
    }
}
