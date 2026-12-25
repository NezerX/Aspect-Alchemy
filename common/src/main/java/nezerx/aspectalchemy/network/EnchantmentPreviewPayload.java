package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientEnchantmentPreviewCache;

import java.util.ArrayList;
import java.util.List;

public record EnchantmentPreviewPayload(
        int containerId,
        List<List<SlotEnchantment>> slots
) {
    public record SlotEnchantment(ResourceLocation id, int level) {}

    public static final ResourceLocation ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "enchantment_preview");

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.containerId);
        buf.writeVarInt(this.slots.size());
        for (List<SlotEnchantment> slotList : this.slots) {
            buf.writeVarInt(slotList.size());
            for (SlotEnchantment entry : slotList) {
                buf.writeResourceLocation(entry.id());
                buf.writeVarInt(entry.level());
            }
        }
    }

    public static EnchantmentPreviewPayload decode(FriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        int slotCount = Math.max(0, Math.min(3, buf.readVarInt()));
        List<List<SlotEnchantment>> slots = new ArrayList<>(slotCount);
        for (int s = 0; s < slotCount; s++) {
            int count = Math.max(0, Math.min(64, buf.readVarInt()));
            List<SlotEnchantment> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                ResourceLocation id = buf.readResourceLocation();
                int level = buf.readVarInt();
                list.add(new SlotEnchantment(id, level));
            }
            slots.add(List.copyOf(list));
        }
        return new EnchantmentPreviewPayload(containerId, List.copyOf(slots));
    }

    public static void handleClient(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        EnchantmentPreviewPayload payload = decode(buf);
        context.queue(() -> ClientEnchantmentPreviewCache.update(payload.containerId(), payload.slots()));
    }
}
