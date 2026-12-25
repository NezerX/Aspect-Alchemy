package nezerx.aspectalchemy.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.block.PlacedBottleLayout;
import nezerx.aspectalchemy.block.PlacedBottleLayout.SlotTransform;
import nezerx.aspectalchemy.block.PlacedBottlesBlock;
import nezerx.aspectalchemy.block.PlacedBottlesBlock.BottleModelKind;
import nezerx.aspectalchemy.block.entity.PlacedBottlesBlockEntity;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class PlacedBottlesBlockEntityRenderer implements BlockEntityRenderer<PlacedBottlesBlockEntity> {
    private static final ResourceLocation WATER_STILL_SPRITE =
            ResourceLocation.withDefaultNamespace("block/water_still");
    private static final ResourceLocation LAVA_STILL_SPRITE =
            ResourceLocation.withDefaultNamespace("block/lava_still");
    private static final ResourceLocation HONEY_TOP_SPRITE =
            ResourceLocation.withDefaultNamespace("block/honey_block_top");
    private static final ResourceLocation MILK_WHITE_SPRITE =
            ResourceLocation.withDefaultNamespace("block/snow");

    private static final int FULL_BRIGHT = 0xF000F0;
    // Slight vertical lift (~0.04 model pixels) to prevent bottom Z-fighting with supporting block tops
    private static final float BOTTOM_Z_LIFT = 0.0025f;

    private record BakedQuad(
            float[] x, float[] y, float[] z,
            float[] u, float[] v,
            float nx, float ny, float nz
    ) {}

    private record ModelSpec(
            ResourceLocation modelJson,
            ResourceLocation texture,
            float centerX, float centerZ,
            float liqHalfX, float liqHalfZ,
            float liqMinY, float liqMaxY
    ) {}

    private static final Map<BottleModelKind, ModelSpec> SPECS = new EnumMap<>(BottleModelKind.class);

    static {
        // Exact cavity bounds inset by 0.25 horizontally, 0.20 bottom, 0.25 top from each model's body element
        SPECS.put(BottleModelKind.VANILLA, new ModelSpec(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "models/block/bottle.json"),
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/block/placed_bottle_vanilla.png"),
                8.0f, 8.0f, 1.25f, 1.25f, 0.20f, 3.75f
        ));
        SPECS.put(BottleModelKind.SMALL, new ModelSpec(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "models/block/bottle_small.json"),
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/block/placed_bottle_small.png"),
                8.25f, 8.25f, 1.50f, 1.50f, 0.20f, 4.75f
        ));
        SPECS.put(BottleModelKind.MEDIUM, new ModelSpec(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "models/block/bottle_medium.json"),
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/block/placed_bottle_medium.png"),
                9.0f, 7.0f, 1.75f, 1.75f, 0.20f, 4.75f
        ));
        SPECS.put(BottleModelKind.LARGE, new ModelSpec(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "models/block/bottle_large.json"),
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/block/placed_bottle_large.png"),
                7.5f, 7.5f, 2.25f, 2.25f, 0.20f, 5.75f
        ));
    }

    private static @Nullable ResourceManager cachedManager = null;
    private static final Map<BottleModelKind, List<BakedQuad>> QUAD_CACHE = new EnumMap<>(BottleModelKind.class);

    public PlacedBottlesBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            PlacedBottlesBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        ensureModelsLoaded();

        int[] occupied = be.getOccupiedSlotIndices();
        for (int rank = 0; rank < occupied.length; rank++) {
            int i = occupied[rank];
            ItemStack stack = be.getSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            BottleModelKind kind = PlacedBottlesBlock.getModelKind(stack);
            if (kind == null) {
                continue;
            }
            ModelSpec spec = SPECS.get(kind);
            if (spec == null) {
                continue;
            }

            SlotTransform tf = PlacedBottleLayout.getSlotTransform(be.getBlockPos(), rank, occupied.length);

            poseStack.pushPose();
            poseStack.translate(tf.x(), BOTTOM_Z_LIFT, tf.z());
            poseStack.mulPose(Axis.YP.rotationDegrees(-tf.yawDeg()));

            // 1. Dynamic inner liquid FIRST so translucent glass shell overlays it cleanly
            renderLiquid(stack, spec, poseStack, bufferSource, packedLight, packedOverlay);

            // 2. Translucent glass + rim + cork shell from Blockbench model elements (with item foil glint if enchanted)
            List<BakedQuad> quads = QUAD_CACHE.getOrDefault(kind, List.of());
            if (!quads.isEmpty()) {
                RenderType shellType = RenderType.entityTranslucent(spec.texture());
                VertexConsumer vc = ItemRenderer.getFoilBufferDirect(bufferSource, shellType, true, stack.hasFoil());
                PoseStack.Pose pose = poseStack.last();
                for (BakedQuad q : quads) {
                    for (int v = 0; v < 4; v++) {
                        vc.addVertex(pose, q.x[v], q.y[v], q.z[v])
                                .setColor(255, 255, 255, 255)
                                .setUv(q.u[v], q.v[v])
                                .setOverlay(packedOverlay)
                                .setLight(packedLight)
                                .setNormal(pose, q.nx, q.ny, q.nz);
                    }
                }
            }

            poseStack.popPose();
        }
    }

    private static void renderLiquid(
            ItemStack stack,
            ModelSpec spec,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        float fillRatio;
        int rgb;
        int alpha = 225;
        boolean lava = false;
        ResourceLocation spriteId = WATER_STILL_SPRITE;

        if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
            int max = Math.max(1, fluidBottle.getMaxSips(stack));
            int sips = fluidBottle.getSipsLeft(stack);
            if (sips <= 0) return;
            fillRatio = Math.clamp((float) sips / max, 0.0f, 1.0f);
            MultiUseFluidBottleItem.FluidKind fluidKind = fluidBottle.getFluidKind();
            if (fluidKind == MultiUseFluidBottleItem.FluidKind.LAVA) {
                lava = true;
                spriteId = LAVA_STILL_SPRITE;
                rgb = 0xFFFFFF;
                alpha = 255;
            } else if (fluidKind == MultiUseFluidBottleItem.FluidKind.HONEY) {
                spriteId = HONEY_TOP_SPRITE;
                rgb = 0xFFFFFF;
                alpha = 245;
            } else if (fluidKind == MultiUseFluidBottleItem.FluidKind.MILK) {
                spriteId = MILK_WHITE_SPRITE;
                rgb = 0xFFFFFF;
                alpha = 255;
            } else {
                rgb = fluidKind.getTintColor() & 0x00FFFFFF;
                alpha = 225;
            }
        } else if (stack.getItem() instanceof MultiUsePotionItem potionItem) {
            if (PotionStackAdapter.isEmptyPotion(stack)) return;
            int max = Math.max(1, potionItem.getMaxSips(stack));
            int sips = potionItem.getSipsLeft(stack);
            if (sips <= 0) return;
            fillRatio = Math.clamp((float) sips / max, 0.0f, 1.0f);
            rgb = PotionStackAdapter.getPotionColor(stack) & 0x00FFFFFF;
        } else if (stack.is(Items.POTION)) {
            fillRatio = 1.0f;
            rgb = PotionStackAdapter.isWaterBottle(stack)
                    ? 0x3F76E4
                    : (PotionStackAdapter.getPotionColor(stack) & 0x00FFFFFF);
        } else if (stack.is(Items.HONEY_BOTTLE)) {
            fillRatio = 1.0f;
            spriteId = HONEY_TOP_SPRITE;
            rgb = 0xFFFFFF;
            alpha = 245;
        } else {
            // Empty bottles have no inner liquid
            return;
        }

        float minY = spec.liqMinY() / 16.0f;
        float fullMaxY = spec.liqMaxY() / 16.0f;
        float maxY = minY + (fullMaxY - minY) * fillRatio;
        float minX = -spec.liqHalfX() / 16.0f;
        float maxX = spec.liqHalfX() / 16.0f;
        float minZ = -spec.liqHalfZ() / 16.0f;
        float maxZ = spec.liqHalfZ() / 16.0f;

        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(spriteId);

        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int light = lava ? FULL_BRIGHT : packedLight;

        float uWidth = Math.clamp((spec.liqHalfX() * 2.0f) / 16.0f, 0.0f, 1.0f);
        float vHeight = Math.clamp(((maxY - minY) * 16.0f) / 16.0f, 0.0f, 1.0f);
        float vDepth = Math.clamp((spec.liqHalfZ() * 2.0f) / 16.0f, 0.0f, 1.0f);

        float u0 = sprite.getU0();
        float u1 = sprite.getU0() + (sprite.getU1() - sprite.getU0()) * uWidth;
        float v0 = sprite.getV0();
        float v1Side = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * vHeight;
        float v1Cap = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * vDepth;

        RenderType layer = lava
                ? RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS)
                : RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer vc = bufferSource.getBuffer(layer);
        PoseStack.Pose pose = poseStack.last();

        // Top (+Y)
        quad(vc, pose, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, u0, v0, u1, v1Cap, 0, 1, 0, r, g, b, alpha, light, packedOverlay);
        // Bottom (-Y)
        quad(vc, pose, minX, minY, maxZ, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, u0, v0, u1, v1Cap, 0, -1, 0, r, g, b, alpha, light, packedOverlay);
        // North (-Z)
        quad(vc, pose, maxX, maxY, minZ, maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, u0, v0, u1, v1Side, 0, 0, -1, r, g, b, alpha, light, packedOverlay);
        // South (+Z)
        quad(vc, pose, minX, maxY, maxZ, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, u0, v0, u1, v1Side, 0, 0, 1, r, g, b, alpha, light, packedOverlay);
        // West (-X)
        quad(vc, pose, minX, maxY, minZ, minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, u0, v0, u1, v1Side, -1, 0, 0, r, g, b, alpha, light, packedOverlay);
        // East (+X)
        quad(vc, pose, maxX, maxY, maxZ, maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, u0, v0, u1, v1Side, 1, 0, 0, r, g, b, alpha, light, packedOverlay);
    }

    private static void quad(
            VertexConsumer vc, PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz,
            int r, int g, int b, int a, int light, int overlay
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void ensureModelsLoaded() {
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        if (rm == cachedManager && !QUAD_CACHE.isEmpty()) {
            return;
        }
        cachedManager = rm;
        QUAD_CACHE.clear();
        for (Map.Entry<BottleModelKind, ModelSpec> entry : SPECS.entrySet()) {
            QUAD_CACHE.put(entry.getKey(), loadModelQuads(rm, entry.getValue()));
        }
    }

    private static List<BakedQuad> loadModelQuads(ResourceManager rm, ModelSpec spec) {
        Optional<Resource> resOpt = rm.getResource(spec.modelJson());
        if (resOpt.isEmpty()) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Missing placed bottle model JSON: {}", spec.modelJson());
            return List.of();
        }
        List<BakedQuad> quads = new ArrayList<>();
        try (Reader reader = resOpt.get().openAsReader()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray elements = root.getAsJsonArray("elements");
            if (elements == null) {
                return List.of();
            }
            for (JsonElement elem : elements) {
                JsonObject obj = elem.getAsJsonObject();
                String name = obj.has("name") ? obj.get("name").getAsString() : "";
                if (name.toLowerCase().contains("liquid")) {
                    continue; // Skip any static placeholder liquid cube
                }
                JsonArray fromArr = obj.getAsJsonArray("from");
                JsonArray toArr = obj.getAsJsonArray("to");
                float x0 = (fromArr.get(0).getAsFloat() - spec.centerX()) / 16.0f;
                float y0 = fromArr.get(1).getAsFloat() / 16.0f;
                float z0 = (fromArr.get(2).getAsFloat() - spec.centerZ()) / 16.0f;
                float x1 = (toArr.get(0).getAsFloat() - spec.centerX()) / 16.0f;
                float y1 = toArr.get(1).getAsFloat() / 16.0f;
                float z1 = (toArr.get(2).getAsFloat() - spec.centerZ()) / 16.0f;

                JsonObject faces = obj.getAsJsonObject("faces");
                if (faces == null) continue;
                addFaceIfPresent(quads, faces, "up", x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0);
                addFaceIfPresent(quads, faces, "down", x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0);
                addFaceIfPresent(quads, faces, "north", x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1);
                addFaceIfPresent(quads, faces, "south", x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1);
                addFaceIfPresent(quads, faces, "west", x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0);
                addFaceIfPresent(quads, faces, "east", x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0);
            }
        } catch (Exception e) {
            AspectAlchemyMod.LOGGER.error("[AspectAlchemy] Failed to parse placed bottle model {}", spec.modelJson(), e);
        }
        return quads;
    }

    private static void addFaceIfPresent(
            List<BakedQuad> out,
            JsonObject faces,
            String faceName,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz
    ) {
        if (!faces.has(faceName)) return;
        JsonArray uv = faces.getAsJsonObject(faceName).getAsJsonArray("uv");
        float u0 = uv.get(0).getAsFloat() / 16.0f;
        float v0 = uv.get(1).getAsFloat() / 16.0f;
        float u1 = uv.get(2).getAsFloat() / 16.0f;
        float v1 = uv.get(3).getAsFloat() / 16.0f;
        out.add(new BakedQuad(
                new float[]{x0, x1, x2, x3},
                new float[]{y0, y1, y2, y3},
                new float[]{z0, z1, z2, z3},
                new float[]{u0, u0, u1, u1},
                new float[]{v0, v1, v1, v0},
                nx, ny, nz
        ));
    }
}
