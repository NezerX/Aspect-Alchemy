package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientEnchantmentPreviewCache;

import java.util.ArrayList;
import java.util.List;

public record EnchantmentPreviewPayload(
        int containerId,
        List<List<SlotEnchantment>> slots
) implements CustomPacketPayload {

    public record SlotEnchantment(ResourceLocation id, int level) {}

    public static final Type<EnchantmentPreviewPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "enchantment_preview")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, EnchantmentPreviewPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public EnchantmentPreviewPayload decode(RegistryFriendlyByteBuf buf) {
                    int containerId = buf.readVarInt();
                    int slotCount = buf.readVarInt();
                    List<List<SlotEnchantment>> slots = new ArrayList<>(slotCount);
                    for (int s = 0; s < slotCount; s++) {
                        int count = buf.readVarInt();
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

                @Override
                public void encode(RegistryFriendlyByteBuf buf, EnchantmentPreviewPayload payload) {
                    buf.writeVarInt(payload.containerId());
                    buf.writeVarInt(payload.slots().size());
                    for (List<SlotEnchantment> slotList : payload.slots()) {
                        buf.writeVarInt(slotList.size());
                        for (SlotEnchantment entry : slotList) {
                            buf.writeResourceLocation(entry.id());
                            buf.writeVarInt(entry.level());
                        }
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(EnchantmentPreviewPayload payload, NetworkManager.PacketContext context) {
        context.queue(() -> ClientEnchantmentPreviewCache.update(payload.containerId(), payload.slots()));
    }
}
