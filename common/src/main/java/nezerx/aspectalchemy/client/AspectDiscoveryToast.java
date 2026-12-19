package nezerx.aspectalchemy.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.data.DiscoverySavedData.DiscoveryKey;

import java.util.List;

public class AspectDiscoveryToast implements Toast {
    private static final ResourceLocation BACKGROUND_SPRITE =
            ResourceLocation.withDefaultNamespace("toast/advancement");
    private static final Component TITLE =
            Component.translatable("toast.aspectalchemy.aspect_discovered");
    private static final double DISPLAY_TIME_MS = 5000.0;
    private static final int TITLE_COLOR = 0xFFFFFF00;

    private final ItemStack icon;
    private final Component subtitle;
    private final int subtitleColor;
    private boolean playedSound;

    public AspectDiscoveryToast(ItemStack icon, Component subtitle, int subtitleColor) {
        this.icon = icon;
        this.subtitle = subtitle;
        this.subtitleColor = 0xFF000000 | brightenForToast(subtitleColor);
    }

    public static void showAll(List<DiscoveryKey> entries) {
        if (entries.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        for (DiscoveryKey key : entries) {
            Item item = BuiltInRegistries.ITEM.get(key.itemId());
            if (item == Items.AIR) continue;
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(key.effectId());
            if (effect == null) continue;
            mc.getToasts().addToast(new AspectDiscoveryToast(
                    new ItemStack(item),
                    effect.getDisplayName(),
                    effect.getColor()
            ));
        }
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent toastComponent, long timeSinceLastVisible) {
        graphics.blitSprite(BACKGROUND_SPRITE, 0, 0, this.width(), this.height());

        Font font = toastComponent.getMinecraft().font;
        graphics.drawString(font, TITLE, 30, 7, TITLE_COLOR, false);

        List<FormattedCharSequence> lines = font.split(this.subtitle, 125);
        if (!lines.isEmpty()) {
            graphics.drawString(font, lines.get(0), 30, 18, this.subtitleColor, false);
        }

        if (!this.playedSound && timeSinceLastVisible > 0L) {
            this.playedSound = true;
            toastComponent.getMinecraft().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2f, 0.35f)
            );
        }

        graphics.renderFakeItem(this.icon, 8, 8);
        return (double) timeSinceLastVisible >= DISPLAY_TIME_MS * toastComponent.getNotificationDisplayTimeMultiplier()
                ? Visibility.HIDE
                : Visibility.SHOW;
    }

    private static int brightenForToast(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        double luminance = 0.299 * r + 0.587 * g + 0.114 * b;
        if (luminance >= 110.0) {
            return rgb & 0x00FFFFFF;
        }
        float mix = (float) Math.min(0.65, (110.0 - luminance) / 110.0 * 0.65 + 0.15);
        r = Math.round(r + (255 - r) * mix);
        g = Math.round(g + (255 - g) * mix);
        b = Math.round(b + (255 - b) * mix);
        return (r << 16) | (g << 8) | b;
    }
}
