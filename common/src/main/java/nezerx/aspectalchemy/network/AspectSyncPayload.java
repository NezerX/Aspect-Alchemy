package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.data.AspectAlchemyData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record AspectSyncPayload(
        Map<Item, List<MobEffect>> aspectMap,
        Map<MobEffect, Integer> namingWeights,
        List<AlchemyEngine.OpposingPair> opposingPairs
) {
    public static final ResourceLocation ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "aspect_sync");

    public void encode(FriendlyByteBuf buf) {
        List<Map.Entry<ResourceLocation, List<ResourceLocation>>> encodedAspects = new ArrayList<>();
        for (Map.Entry<Item, List<MobEffect>> entry : aspectMap.entrySet()) {
            Item item = entry.getKey();
            if (item == null || item == Items.AIR) continue;
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            List<ResourceLocation> effectIds = new ArrayList<>(entry.getValue().size());
            for (MobEffect effect : entry.getValue()) {
                ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(effect);
                if (effectId != null) {
                    effectIds.add(effectId);
                }
            }
            if (!effectIds.isEmpty()) {
                encodedAspects.add(Map.entry(itemId, effectIds));
            }
        }

        buf.writeVarInt(encodedAspects.size());
        for (Map.Entry<ResourceLocation, List<ResourceLocation>> entry : encodedAspects) {
            buf.writeResourceLocation(entry.getKey());
            List<ResourceLocation> effectIds = entry.getValue();
            buf.writeVarInt(effectIds.size());
            for (ResourceLocation effectId : effectIds) {
                buf.writeResourceLocation(effectId);
            }
        }

        List<Map.Entry<ResourceLocation, Integer>> encodedWeights = new ArrayList<>();
        for (Map.Entry<MobEffect, Integer> entry : namingWeights.entrySet()) {
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(entry.getKey());
            if (effectId != null && entry.getValue() != null) {
                encodedWeights.add(Map.entry(effectId, entry.getValue()));
            }
        }

        buf.writeVarInt(encodedWeights.size());
        for (Map.Entry<ResourceLocation, Integer> entry : encodedWeights) {
            buf.writeResourceLocation(entry.getKey());
            buf.writeVarInt(entry.getValue());
        }

        List<AlchemyEngine.OpposingPair> validPairs = new ArrayList<>(opposingPairs.size());
        for (AlchemyEngine.OpposingPair pair : opposingPairs) {
            if (pair != null && pair.first() != null && pair.second() != null) {
                validPairs.add(pair);
            }
        }
        buf.writeVarInt(validPairs.size());
        for (AlchemyEngine.OpposingPair pair : validPairs) {
            buf.writeResourceLocation(pair.first());
            buf.writeResourceLocation(pair.second());
        }
    }

    public static AspectSyncPayload decode(FriendlyByteBuf buf) {
        int aspectCount = buf.readVarInt();
        Map<Item, List<MobEffect>> aspects = new LinkedHashMap<>(aspectCount);
        for (int i = 0; i < aspectCount; i++) {
            ResourceLocation itemId = buf.readResourceLocation();
            int effectCount = buf.readVarInt();
            List<MobEffect> effects = new ArrayList<>(effectCount);
            for (int j = 0; j < effectCount; j++) {
                ResourceLocation effectId = buf.readResourceLocation();
                MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(effectId);
                if (effect != null) {
                    effects.add(effect);
                }
            }
            Item item = BuiltInRegistries.ITEM.get(itemId);
            if (item != Items.AIR && !effects.isEmpty()) {
                aspects.put(item, effects);
            }
        }

        int weightCount = buf.readVarInt();
        Map<MobEffect, Integer> weights = new LinkedHashMap<>(weightCount);
        for (int i = 0; i < weightCount; i++) {
            ResourceLocation effectId = buf.readResourceLocation();
            int weight = buf.readVarInt();
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(effectId);
            if (effect != null) {
                weights.put(effect, weight);
            }
        }

        int pairCount = buf.readVarInt();
        List<AlchemyEngine.OpposingPair> pairs = new ArrayList<>(pairCount);
        for (int i = 0; i < pairCount; i++) {
            ResourceLocation first = buf.readResourceLocation();
            ResourceLocation second = buf.readResourceLocation();
            pairs.add(new AlchemyEngine.OpposingPair(first, second));
        }

        return new AspectSyncPayload(aspects, weights, List.copyOf(pairs));
    }

    public static void handleClient(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        AspectSyncPayload payload = decode(buf);
        context.queue(() -> {
            AlchemyEngine.replaceOpposingPairs(payload.opposingPairs());
            AspectAlchemyData.replaceAll(payload.aspectMap(), payload.namingWeights());
        });
    }
}
