package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.data.AspectAlchemyData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record AspectSyncPayload(
        Map<Item, List<Holder<MobEffect>>> aspectMap,
        Map<Holder<MobEffect>, Integer> namingWeights,
        List<AlchemyEngine.OpposingPair> opposingPairs
) implements CustomPacketPayload {

    public static final Type<AspectSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "aspect_sync"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Map<Item, List<Holder<MobEffect>>>> ASPECT_MAP_CODEC =
            ByteBufCodecs.map(
                    HashMap::new,
                    ByteBufCodecs.registry(Registries.ITEM),
                    ByteBufCodecs.holderRegistry(Registries.MOB_EFFECT).apply(ByteBufCodecs.list())
            );

    private static final StreamCodec<RegistryFriendlyByteBuf, Map<Holder<MobEffect>, Integer>> WEIGHTS_CODEC =
            ByteBufCodecs.map(
                    HashMap::new,
                    ByteBufCodecs.holderRegistry(Registries.MOB_EFFECT),
                    ByteBufCodecs.VAR_INT
            );

    private static final StreamCodec<RegistryFriendlyByteBuf, AlchemyEngine.OpposingPair> OPPOSING_PAIR_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC, AlchemyEngine.OpposingPair::first,
                    ResourceLocation.STREAM_CODEC, AlchemyEngine.OpposingPair::second,
                    AlchemyEngine.OpposingPair::new
            );

    private static final StreamCodec<RegistryFriendlyByteBuf, List<AlchemyEngine.OpposingPair>> OPPOSING_PAIRS_CODEC =
            OPPOSING_PAIR_CODEC.apply(ByteBufCodecs.list());

    public static final StreamCodec<RegistryFriendlyByteBuf, AspectSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ASPECT_MAP_CODEC, AspectSyncPayload::aspectMap,
                    WEIGHTS_CODEC, AspectSyncPayload::namingWeights,
                    OPPOSING_PAIRS_CODEC, AspectSyncPayload::opposingPairs,
                    AspectSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(AspectSyncPayload payload, NetworkManager.PacketContext context) {
        context.queue(() -> {
            AlchemyEngine.replaceOpposingPairs(payload.opposingPairs());
            AspectAlchemyData.replaceAll(payload.aspectMap(), payload.namingWeights());
        });
    }
}
