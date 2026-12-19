package nezerx.aspectalchemy.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.data.DiscoverySavedData.DiscoveryKey;

import java.util.List;

public class AspectDiscoveryToast implements Toast {
    private static final Identifier BACKGROUND_SPRITE =
            Identifier.withDefaultNamespace("toast/advancement");
    private static final Component TITLE =
            Component.translatable("toast.aspectalchemy.aspect_discovered");
    private static final double DISPLAY_TIME_MS = 5000.0;
    private static final int TITLE_COLOR = 0xFFFFFF00;

    private final ItemStack icon;
    private final Component subtitle;
    private final int subtitleColor;
    private Visibility wantedVisibility = Visibility.HIDE;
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
            Item item = BuiltInRegistries.ITEM.getValue(key.itemId());
            if (item == Items.AIR) continue;
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.getValue(key.effectId());
            if (effect == null) continue;
            mc.gui.toastManager().addToast(new AspectDiscoveryToast(
                    new ItemStack(item),
                    effect.getDisplayName(),
                    effect.getColor()
            ));
        }
    }

    @Override
    public Visibility getWantedVisibility() {
        return this.wantedVisibility;
    }

    @Override
    public void update(ToastManager toastManager, long fullyVisibleForMs) {
        if (!this.playedSound && fullyVisibleForMs > 0L) {
            this.playedSound = true;
            toastManager.getMinecraft().getSoundManager().play(
                    SimpleSoundInstance.forUI(
                            BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EXPERIENCE_ORB_PICKUP),
                            1.2f,
                            0.35f
                    )
            );
        }
        this.wantedVisibility = (double) fullyVisibleForMs >= DISPLAY_TIME_MS * toastManager.getNotificationDisplayTimeMultiplier()
                ? Visibility.HIDE
                : Visibility.SHOW;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs) {
        graphics.blitSprite(GuiPipeline.TEXTURED, BACKGROUND_SPRITE, 0, 0, this.width(), this.height());
        graphics.text(font, TITLE, 30, 7, TITLE_COLOR, false);

        List<FormattedCharSequence> lines = font.split(this.subtitle, 125);
        if (!lines.isEmpty()) {
            graphics.text(font, lines.get(0), 30, 18, this.subtitleColor, false);
        }

        graphics.fakeItem(this.icon, 8, 8);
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
