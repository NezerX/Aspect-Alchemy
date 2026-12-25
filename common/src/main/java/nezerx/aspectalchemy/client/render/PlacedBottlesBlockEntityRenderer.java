package nezerx.aspectalchemy.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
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
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class PlacedBottlesBlockEntityRenderer
        implements BlockEntityRenderer<PlacedBottlesBlockEntity, PlacedBottlesBlockEntityRenderer.PlacedBottlesRenderState> {

    private static final Identifier WATER_STILL_SPRITE =
            Identifier.withDefaultNamespace("block/water_still");
    private static final Identifier LAVA_STILL_SPRITE =
            Identifier.withDefaultNamespace("block/lava_still");
    private static final Identifier HONEY_TOP_SPRITE =
            Identifier.withDefaultNamespace("block/honey_block_top");
    private static final Identifier MILK_WHITE_SPRITE =
            Identifier.withDefaultNamespace("block/snow");

    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float BOTTOM_Z_LIFT = 0.0025f;

    public static final class PlacedBottlesRenderState extends BlockEntityRenderState {
        public List<BottleEntry> bottles = List.of();
    }

    public record LiquidSpec(
            Identifier spriteId,
            float fillRatio,
            int rgb,
            int alpha,
            boolean lava
    ) {}

    public record BottleEntry(
            BottleModelKind kind,
            float x,
            float z,
            float yawDeg,
            @Nullable LiquidSpec liquid
    ) {}

    private record BakedQuad(
            float[] x, float[] y, float[] z,
            float[] u, float[] v,
            float nx, float ny, float nz
    ) {}

    private record ModelSpec(
            Identifier modelJson,
            Identifier spriteId,
            float centerX, float centerZ,
            float liqHalfX, float liqHalfZ,
            float liqMinY, float liqMaxY
    ) {}

    private static final Map<BottleModelKind, ModelSpec> SPECS = new EnumMap<>(BottleModelKind.class);

    static {
        SPECS.put(BottleModelKind.VANILLA, new ModelSpec(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "models/block/bottle.json"),
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "block/placed_bottle_vanilla"),
                8.0f, 8.0f, 1.25f, 1.25f, 0.20f, 3.75f
        ));
        SPECS.put(BottleModelKind.SMALL, new ModelSpec(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "models/block/bottle_small.json"),
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "block/placed_bottle_small"),
                8.25f, 8.25f, 1.50f, 1.50f, 0.20f, 4.75f
        ));
        SPECS.put(BottleModelKind.MEDIUM, new ModelSpec(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "models/block/bottle_medium.json"),
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "block/placed_bottle_medium"),
                9.0f, 7.0f, 1.75f, 1.75f, 0.20f, 4.75f
        ));
        SPECS.put(BottleModelKind.LARGE, new ModelSpec(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "models/block/bottle_large.json"),
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "block/placed_bottle_large"),
                7.5f, 7.5f, 2.25f, 2.25f, 0.20f, 5.75f
        ));
    }

    private static @Nullable WeakReference<ResourceManager> cachedManagerRef = null;
    private static final Map<BottleModelKind, List<BakedQuad>> QUAD_CACHE = new EnumMap<>(BottleModelKind.class);
    private static final Set<Identifier> WARNED_MISSING_SPRITES = new HashSet<>();

    private final SpriteGetter sprites;

    public PlacedBottlesBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public PlacedBottlesRenderState createRenderState() {
        return new PlacedBottlesRenderState();
    }

    @Override
    public void extractRenderState(
            PlacedBottlesBlockEntity be,
            PlacedBottlesRenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        int[] occupied = be.getOccupiedSlotIndices();
        if (occupied.length == 0) {
            state.bottles = List.of();
            return;
        }
        List<BottleEntry> list = new ArrayList<>(occupied.length);
        for (int rank = 0; rank < occupied.length; rank++) {
            ItemStack stack = be.getSlot(occupied[rank]);
            if (stack.isEmpty()) {
                continue;
            }
            BottleModelKind kind = PlacedBottlesBlock.getModelKind(stack);
            if (kind == null) {
                continue;
            }
            SlotTransform tf = PlacedBottleLayout.getSlotTransform(be.getBlockPos(), rank, occupied.length);
            list.add(new BottleEntry(kind, tf.x(), tf.z(), tf.yawDeg(), resolveLiquid(stack)));
        }
        state.bottles = list;
    }

    @Override
    public void submit(
            PlacedBottlesRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState
    ) {
        if (state.bottles.isEmpty()) {
            return;
        }
        ensureModelsLoaded();

        int packedLight = state.lightCoords;
        int packedOverlay = OverlayTexture.NO_OVERLAY;

        for (BottleEntry entry : state.bottles) {
            ModelSpec spec = SPECS.get(entry.kind());
            if (spec == null) {
                continue;
            }

            poseStack.pushPose();
            poseStack.translate(entry.x(), BOTTOM_Z_LIFT, entry.z());
            poseStack.rotateDegrees(Axis.YP, -entry.yawDeg());

            LiquidSpec liquid = entry.liquid();
            if (liquid != null) {
                submitLiquid(liquid, spec, poseStack, collector, packedLight, packedOverlay);
            }

            List<BakedQuad> quads = QUAD_CACHE.getOrDefault(entry.kind(), List.of());
            if (!quads.isEmpty()) {
                TextureAtlasSprite shellSprite = resolveBlockSprite(spec.spriteId());
                RenderType shellType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
                collector.order(1).submitCustomGeometry(poseStack, shellType, (pose, vc) -> {
                    for (BakedQuad q : quads) {
                        for (int v = 0; v < 4; v++) {
                            vc.addVertex(pose, q.x[v], q.y[v], q.z[v])
                                    .setColor(255, 255, 255, 255)
                                    .setUv(shellSprite.getU(q.u[v]), shellSprite.getV(q.v[v]))
                                    .setOverlay(packedOverlay)
                                    .setLight(packedLight)
                                    .setNormal(pose, q.nx, q.ny, q.nz);
                        }
                    }
                });
            }

            poseStack.popPose();
        }
    }

    private @Nullable LiquidSpec resolveLiquid(ItemStack stack) {
        if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
            int max = Math.max(1, fluidBottle.getMaxSips(stack));
            int sips = fluidBottle.getSipsLeft(stack);
            if (sips <= 0) return null;
            float fillRatio = Math.clamp((float) sips / max, 0.0f, 1.0f);
            MultiUseFluidBottleItem.FluidKind fluidKind = fluidBottle.getFluidKind();
            if (fluidKind == MultiUseFluidBottleItem.FluidKind.LAVA) {
                return new LiquidSpec(LAVA_STILL_SPRITE, fillRatio, 0xFFFFFF, 255, true);
            } else if (fluidKind == MultiUseFluidBottleItem.FluidKind.HONEY) {
                return new LiquidSpec(HONEY_TOP_SPRITE, fillRatio, 0xFFFFFF, 245, false);
            } else if (fluidKind == MultiUseFluidBottleItem.FluidKind.MILK) {
                return new LiquidSpec(MILK_WHITE_SPRITE, fillRatio, 0xFFFFFF, 255, false);
            } else {
                return new LiquidSpec(WATER_STILL_SPRITE, fillRatio, fluidKind.getTintColor() & 0x00FFFFFF, 225, false);
            }
        }
        if (stack.getItem() instanceof MultiUsePotionItem potionItem) {
            if (PotionStackAdapter.isEmptyPotion(stack)) return null;
            int max = Math.max(1, potionItem.getMaxSips(stack));
            int sips = potionItem.getSipsLeft(stack);
            if (sips <= 0) return null;
            float fillRatio = Math.clamp((float) sips / max, 0.0f, 1.0f);
            return new LiquidSpec(WATER_STILL_SPRITE, fillRatio, PotionStackAdapter.getPotionColor(stack) & 0x00FFFFFF, 225, false);
        }
        if (stack.is(Items.POTION)) {
            int rgb = PotionStackAdapter.isWaterBottle(stack)
                    ? 0x3F76E4
                    : (PotionStackAdapter.getPotionColor(stack) & 0x00FFFFFF);
            return new LiquidSpec(WATER_STILL_SPRITE, 1.0f, rgb, 225, false);
        }
        if (stack.is(Items.HONEY_BOTTLE)) {
            return new LiquidSpec(HONEY_TOP_SPRITE, 1.0f, 0xFFFFFF, 245, false);
        }
        return null;
    }

    private void submitLiquid(
            LiquidSpec liquid,
            ModelSpec spec,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            int packedOverlay
    ) {
        float minY = spec.liqMinY() / 16.0f;
        float fullMaxY = spec.liqMaxY() / 16.0f;
        float maxY = minY + (fullMaxY - minY) * liquid.fillRatio();
        float minX = -spec.liqHalfX() / 16.0f;
        float maxX = spec.liqHalfX() / 16.0f;
        float minZ = -spec.liqHalfZ() / 16.0f;
        float maxZ = spec.liqHalfZ() / 16.0f;

        TextureAtlasSprite sprite = resolveBlockSprite(liquid.spriteId());

        int r = (liquid.rgb() >> 16) & 0xFF;
        int g = (liquid.rgb() >> 8) & 0xFF;
        int b = liquid.rgb() & 0xFF;
        int a = liquid.alpha();
        int light = liquid.lava() ? FULL_BRIGHT : packedLight;

        float uWidth = Math.clamp((spec.liqHalfX() * 2.0f) / 16.0f, 0.0f, 1.0f);
        float vHeight = Math.clamp(((maxY - minY) * 16.0f) / 16.0f, 0.0f, 1.0f);
        float vDepth = Math.clamp((spec.liqHalfZ() * 2.0f) / 16.0f, 0.0f, 1.0f);

        float u0 = sprite.getU0();
        float u1 = sprite.getU0() + (sprite.getU1() - sprite.getU0()) * uWidth;
        float v0 = sprite.getV0();
        float v1Side = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * vHeight;
        float v1Cap = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * vDepth;

        RenderType layer = liquid.lava()
                ? RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS)
                : RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

        collector.order(0).submitCustomGeometry(poseStack, layer, (pose, vc) -> {
            // Top (+Y)
            quad(vc, pose, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, u0, v0, u1, v1Cap, 0, 1, 0, r, g, b, a, light, packedOverlay);
            // Bottom (-Y)
            quad(vc, pose, minX, minY, maxZ, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, u0, v0, u1, v1Cap, 0, -1, 0, r, g, b, a, light, packedOverlay);
            // North (-Z)
            quad(vc, pose, maxX, maxY, minZ, maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, u0, v0, u1, v1Side, 0, 0, -1, r, g, b, a, light, packedOverlay);
            // South (+Z)
            quad(vc, pose, minX, maxY, maxZ, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, u0, v0, u1, v1Side, 0, 0, 1, r, g, b, a, light, packedOverlay);
            // West (-X)
            quad(vc, pose, minX, maxY, minZ, minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, u0, v0, u1, v1Side, -1, 0, 0, r, g, b, a, light, packedOverlay);
            // East (+X)
            quad(vc, pose, maxX, maxY, maxZ, maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, u0, v0, u1, v1Side, 1, 0, 0, r, g, b, a, light, packedOverlay);
        });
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

    private TextureAtlasSprite resolveBlockSprite(Identifier spriteId) {
        TextureAtlasSprite sprite = this.sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, spriteId));
        if (MissingTextureAtlasSprite.getLocation().equals(sprite.contents().name())
                && WARNED_MISSING_SPRITES.add(spriteId)) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Placed bottle sprite missing from blocks atlas: {}", spriteId);
        }
        return sprite;
    }

    private static void ensureModelsLoaded() {
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        ResourceManager cached = cachedManagerRef != null ? cachedManagerRef.get() : null;
        if (rm == cached && !QUAD_CACHE.isEmpty()) {
            return;
        }
        cachedManagerRef = new WeakReference<>(rm);
        QUAD_CACHE.clear();
        WARNED_MISSING_SPRITES.clear();
        for (Map.Entry<BottleModelKind, ModelSpec> entry : SPECS.entrySet()) {
            List<BakedQuad> quads = loadModelQuads(rm, entry.getValue());
            if (quads.isEmpty()) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Placed bottle model produced 0 quads: {}", entry.getValue().modelJson());
            }
            QUAD_CACHE.put(entry.getKey(), quads);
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
                    continue;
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
