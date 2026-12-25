package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.Book;
import com.klikli_dev.modonomicon.book.entries.BookContentEntry;
import com.klikli_dev.modonomicon.book.entries.BookEntry;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.bookstate.visual.BookVisualState;
import com.klikli_dev.modonomicon.client.gui.book.BookParentScreen;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryDoublePageScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;
import com.klikli_dev.modonomicon.client.render.pip.GuiMultiblockRenderer;
import com.klikli_dev.modonomicon.client.render.state.pip.GuiMultiblockRenderState;
import com.klikli_dev.modonomicon.data.BookDataManager;
import com.klikli_dev.modonomicon.networking.SyncResearchStateMessage;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.client.render.GuideSpreadBakeContext;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.item.GuideBookmark;
import nezerx.aspectalchemy.mixin.GameRendererAccessor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;

import java.lang.reflect.Constructor;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Lazily bakes Modonomicon 2.29.0 double-page spreads into cached offscreen {@link TextureTarget}s
 * (2x logical resolution: {@code 520x334} side-by-side atlas) using a dedicated native 26.4
 * {@link GuiRenderer} + {@link GuiRenderState} (RenderPearl-safe on both OpenGL and Vulkan).
 *
 * <p>All bakes happen strictly at the start of {@code LevelRenderer#submitFeatures}, never inside
 * {@code LecternRenderer#submit}.</p>
 */
final class GuideSpreadBakery implements ClientGuideState.SpreadBakeryBridge {
    private static final Identifier GUIDE_BOOK_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");
    private static final int PAGE_W = 124;
    private static final int PAGE_H = 155;
    static final int PAD_X = 3;
    static final int PAD_TOP = 8;
    static final int PAD_BOTTOM = 4;
    static final int CELL_W = PAGE_W + PAD_X * 2;          // 130
    static final int CELL_H = PAGE_H + PAD_TOP + PAD_BOTTOM; // 167
    private static final int BAKE_SCALE = 2;
    private static final int SPREAD_LOGICAL_W = CELL_W * 2; // 260
    private static final int SPREAD_LOGICAL_H = CELL_H;     // 167
    private static final int FBO_W = SPREAD_LOGICAL_W * BAKE_SCALE; // 520
    private static final int FBO_H = SPREAD_LOGICAL_H * BAKE_SCALE; // 334
    private static final int MAX_CACHED_SPREADS = 32;
    private static final long EVICTED_COOLDOWN_MS = 1000L;
    private static final Vector4f TRANSPARENT_CLEAR = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);

    private static boolean bakingNow = false;

    private record CacheKey(
            Identifier entryId,
            int pageIndex,
            int aspectGen,
            int discoveryVersion,
            String langCode
    ) {}

    private static final class BakedEntry {
        final TextureTarget target;
        final Identifier textureId;
        final ClientGuideState.BakedSpread ref;

        BakedEntry(TextureTarget target, Identifier textureId) {
            this.target = target;
            this.textureId = textureId;
            this.ref = new ClientGuideState.BakedSpread(textureId, target.width, target.height);
        }

        void releaseToPool(Deque<TextureTarget> pool) {
            // ExternalTextureProvider#releaseTexture is a no-op, so pooled GPU textures stay alive.
            Minecraft.getInstance().getTextureManager().release(this.textureId);
            pool.addLast(this.target);
        }

        void destroy() {
            Minecraft.getInstance().getTextureManager().release(this.textureId);
            this.target.destroyBuffers();
        }
    }

    private static final class DummyBookParent implements BookParentScreen {
        private final Book book;

        DummyBookParent(Book book) {
            this.book = book;
        }

        @Override
        public Book getBook() {
            return this.book;
        }

        @Override
        public void onDisplay() {}

        @Override
        public void onClose() {}

        @Override
        public void loadState(BookVisualState state) {}

        @Override
        public void saveState(BookVisualState state) {}

        @Override
        public void onSyncResearchStateMessage(SyncResearchStateMessage message) {}
    }

    private static final class HeadlessSpreadScreen extends BookEntryDoublePageScreen {
        HeadlessSpreadScreen(BookParentScreen parent, BookContentEntry entry) {
            super(parent, entry);
            this.width = SPREAD_LOGICAL_W;
            this.height = SPREAD_LOGICAL_H;
            this.bookLeft = 0;
            this.bookTop = 0;
        }

        List<BookPage> unlockedPages() {
            return this.unlockedPages;
        }

        int resolveLeftIndex(int pageIndex) {
            int target = Math.max(0, pageIndex);
            for (int i = 0; i < this.unlockedPages.size(); i++) {
                if (this.unlockedPages.get(i).getPageNumber() == target) {
                    return i & ~1;
                }
                if (this.unlockedPages.get(i).getPageNumber() > target) {
                    break;
                }
            }
            return 0;
        }

        @Override
        public int getBookLeft() {
            return 0;
        }

        @Override
        public int getBookTop() {
            return 0;
        }

        @Override
        public void setTooltip(List<Component> tooltip) {}

        @Override
        public void setTooltipStack(ItemStack stack) {}

        @Override
        public void setTooltipStack(com.klikli_dev.modonomicon.fluid.FluidHolder stack) {}

        @Override
        public <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget) {
            return widget;
        }

        @Override
        public void removeRenderableWidgets(Collection<? extends Renderable> renderables) {}
    }

    private final Map<CacheKey, BakedEntry> cache = new LinkedHashMap<>(48, 0.75F, true);
    private final Deque<TextureTarget> targetPool = new ArrayDeque<>();
    private final Map<CacheKey, Long> evictedCooldownUntilMs = new HashMap<>();
    private final LinkedHashSet<CacheKey> pending = new LinkedHashSet<>();
    private final Set<Identifier> warnedMissing = new HashSet<>();
    private @Nullable GuiRenderState bakeRenderState = null;
    private @Nullable GuiRenderer bakeRenderer = null;
    private int textureCounter = 0;
    private boolean bakingDisabled = false;

    static boolean isBaking() {
        return bakingNow;
    }

    @Override
    public @Nullable ClientGuideState.BakedSpread requestOrGet(GuideBookmark bookmark) {
        if (this.bakingDisabled || bookmark == null || bookmark.entryId() == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return null;
        }
        CacheKey key = makeKey(bookmark.entryId(), bookmark.pageIndex());
        BakedEntry existing = this.cache.get(key);
        if (existing != null) {
            this.evictedCooldownUntilMs.remove(key);
            return existing.ref;
        }
        Long cooldownUntil = this.evictedCooldownUntilMs.get(key);
        if (cooldownUntil != null) {
            if (System.currentTimeMillis() < cooldownUntil) {
                return null;
            }
            this.evictedCooldownUntilMs.remove(key);
        }
        this.pending.add(key);
        return null;
    }

    @Override
    public void processPendingBake() {
        if (this.bakingDisabled || this.pending.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        Iterator<CacheKey> it = this.pending.iterator();
        CacheKey key = it.next();
        it.remove();
        if (this.cache.containsKey(key)) {
            return;
        }
        bakeOne(key, mc);
    }

    @Override
    public void clear() {
        this.pending.clear();
        this.evictedCooldownUntilMs.clear();
        this.warnedMissing.clear();
        for (BakedEntry entry : this.cache.values()) {
            entry.destroy();
        }
        this.cache.clear();
        while (!this.targetPool.isEmpty()) {
            this.targetPool.removeFirst().destroyBuffers();
        }
        if (this.bakeRenderer != null) {
            try {
                this.bakeRenderer.close();
            } catch (Throwable ignored) {
            }
            this.bakeRenderer = null;
        }
        this.bakeRenderState = null;
        CauldronIconCache.clear();
    }

    private static CacheKey makeKey(Identifier entryId, int pageIndex) {
        String lang = Minecraft.getInstance().getLanguageManager().getSelected();
        return new CacheKey(
                entryId,
                Math.max(0, pageIndex),
                AspectAlchemyData.getGeneration(),
                ClientDiscoveryCache.getVersion(),
                lang == null ? "en_us" : lang
        );
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List createPipRenderers() {
        if (Platform.isNeoForge()) {
            try {
                Class<?> regClass = Class.forName("net.neoforged.neoforge.client.gui.PictureInPictureRendererRegistration");
                Constructor<?> ctor = regClass.getConstructor(Class.class, Supplier.class);
                Supplier<?> factory = GuiMultiblockRenderer::new;
                return List.of(ctor.newInstance(GuiMultiblockRenderState.class, factory));
            } catch (Throwable t) {
                AspectAlchemyMod.LOGGER.warn("Failed to wrap GuiMultiblockRenderer for NeoForge; continuing without PIP: {}", t.getMessage());
                return List.of();
            }
        }
        return List.of(new GuiMultiblockRenderer());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private GuiRenderer ensureBakeRenderer(Minecraft mc) {
        if (this.bakeRenderer == null || this.bakeRenderState == null) {
            this.bakeRenderState = new GuiRenderState();
            this.bakeRenderer = new GuiRenderer(
                    this.bakeRenderState,
                    mc.gameRenderer.featureRenderDispatcher(),
                    (List) createPipRenderers()
            );
        }
        return this.bakeRenderer;
    }

    private void bakeOne(CacheKey key, Minecraft mc) {
        TextureTarget target = null;
        Identifier texId = null;
        BookPageRenderer<?> leftRenderer = null;
        BookPageRenderer<?> rightRenderer = null;
        HeadlessSpreadScreen headless = null;
        boolean projBackedUp = false;
        boolean mvPushed = false;
        boolean levelStateSaved = false;
        boolean savedRenderingLevel = false;
        boolean lightsSaved = false;
        GpuBufferSlice savedShaderLights = null;
        boolean fogSaved = false;
        GpuBufferSlice savedShaderFog = null;
        boolean uiLightmapSaved = false;
        boolean savedUseUiLightmap = false;
        GameRendererAccessor grAccessor = null;
        Matrix4fStack modelViewStack = null;

        bakingNow = true;
        try {
            Book book = BookDataManager.get().getBook(GUIDE_BOOK_ID);
            if (book == null) {
                if (this.warnedMissing.add(GUIDE_BOOK_ID)) {
                    AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Guide book not loaded in BookDataManager yet: {}", GUIDE_BOOK_ID);
                }
                return;
            }
            BookEntry rawEntry = book.getEntry(key.entryId());
            if (!(rawEntry instanceof BookContentEntry contentEntry)) {
                if (this.warnedMissing.add(key.entryId())) {
                    AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Guide spread entry missing or non-content: {}", key.entryId());
                }
                return;
            }

            headless = new HeadlessSpreadScreen(new DummyBookParent(book), contentEntry);
            List<BookPage> pages = headless.unlockedPages();
            if (pages.isEmpty()) {
                if (this.warnedMissing.add(key.entryId())) {
                    AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Guide spread entry has 0 unlocked pages: {}", key.entryId());
                }
                return;
            }
            int leftIdx = headless.resolveLeftIndex(key.pageIndex());
            if (leftIdx < 0 || leftIdx >= pages.size()) {
                leftIdx = 0;
            }
            BookPage leftPage = pages.get(leftIdx);
            BookPage rightPage = (leftIdx + 1 < pages.size()) ? pages.get(leftIdx + 1) : null;

            long nowMs = System.currentTimeMillis();
            evictIfNeeded(nowMs);

            target = this.targetPool.pollFirst();
            if (target == null || target.width != FBO_W || target.height != FBO_H) {
                if (target != null) {
                    target.destroyBuffers();
                }
                target = new TextureTarget(
                        "aspectalchemy_guide_spread",
                        FBO_W,
                        FBO_H,
                        GpuFormat.RGBA8_UNORM,
                        null
                );
            }

            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(target.getColorTexture(), TRANSPARENT_CLEAR);

            GuiRenderer renderer = ensureBakeRenderer(mc);
            this.bakeRenderState.reset();
            GuiGraphicsExtractor extractor = new GuiGraphicsExtractor(mc, this.bakeRenderState, -9999, -9999);

            if (leftPage != null) {
                leftRenderer = PageRendererRegistry.getPageRenderer(leftPage.getType()).create(leftPage);
                leftRenderer.onBeginDisplayPage(headless, PAD_X, PAD_TOP);
                extractor.pose().pushMatrix();
                extractor.pose().translate(PAD_X, PAD_TOP);
                leftRenderer.render(extractor, -9999, -9999, 0.0F);
                extractor.pose().popMatrix();
            }
            if (rightPage != null) {
                rightRenderer = PageRendererRegistry.getPageRenderer(rightPage.getType()).create(rightPage);
                rightRenderer.onBeginDisplayPage(headless, CELL_W + PAD_X, PAD_TOP);
                extractor.pose().pushMatrix();
                extractor.pose().translate(CELL_W + PAD_X, PAD_TOP);
                rightRenderer.render(extractor, -9999, -9999, 0.0F);
                extractor.pose().popMatrix();
            }

            // Isolate RenderSystem & GameRenderer state from the in-progress LevelRenderer#submitFeatures frame.
            // Without this, RenderType#prepare() bakes cameraRenderState.viewRotationMatrix into DynamicTransforms
            // for both GuiItemAtlas (ejecting items out of their 32x32 slots) and GuiMultiblockRenderer
            // (skewing/clipping 3D cauldron PiPs), while world lighting/lightmap/fog darken and tint them.
            RenderSystem.backupProjectionMatrix();
            projBackedUp = true;
            modelViewStack = RenderSystem.getModelViewStack();
            modelViewStack.pushMatrix();
            modelViewStack.identity();
            mvPushed = true;
            savedRenderingLevel = RenderSystem.isRenderingLevel;
            levelStateSaved = true;
            RenderSystem.isRenderingLevel = false;
            savedShaderLights = RenderSystem.getShaderLights();
            lightsSaved = true;
            // GuiMultiblockRenderer applies ZP(180) inside PictureInPictureRenderer's scale(s, s, -s),
            // flipping block +Y normals to (0, -0.87, +0.5). ITEMS_3D shines from +Y (leaving the
            // cauldron top rim at 0.40 ambient); ITEMS_FLAT lights the top rim at 1.00 and sides at
            // 0.67-0.78. GuiItemAtlas overrides Lighting per item inside prepareItemElements().
            mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_FLAT);
            savedShaderFog = RenderSystem.getShaderFog();
            fogSaved = true;
            grAccessor = (GameRendererAccessor) mc.gameRenderer;
            RenderSystem.setShaderFog(grAccessor.aspectalchemy$getFogRenderer().getBuffer(FogRenderer.FogMode.NONE));
            savedUseUiLightmap = grAccessor.aspectalchemy$isUseUiLightmap();
            uiLightmapSaved = true;
            grAccessor.aspectalchemy$setUseUiLightmap(true);
            GuideSpreadBakeContext.begin(target, SPREAD_LOGICAL_W, SPREAD_LOGICAL_H, BAKE_SCALE);
            renderer.render();
            renderer.endFrame();

            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            TextureResources resources = new TextureResources(target.getColorTexture(), target.getColorTextureView(), sampler);
            texId = Identifier.fromNamespaceAndPath(
                    AspectAlchemyMod.MOD_ID,
                    "dynamic/guide_spread/" + (this.textureCounter++)
            );
            mc.getTextureManager().registerProvider(texId, new ExternalTextureProvider(resources));

            this.evictedCooldownUntilMs.remove(key);
            this.cache.put(key, new BakedEntry(target, texId));
            target = null; // ownership transferred to cache
            texId = null;
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.warn("Disabling 3D lectern guide page baking after error: {}", t.getMessage(), t);
            this.bakingDisabled = true;
            if (texId != null) {
                mc.getTextureManager().release(texId);
            }
            if (target != null) {
                target.destroyBuffers();
            }
            clear();
        } finally {
            bakingNow = false;
            GuideSpreadBakeContext.end();
            if (uiLightmapSaved && grAccessor != null) {
                grAccessor.aspectalchemy$setUseUiLightmap(savedUseUiLightmap);
            }
            if (fogSaved) {
                RenderSystem.setShaderFog(savedShaderFog);
            }
            if (lightsSaved) {
                RenderSystem.setShaderLights(savedShaderLights);
            }
            if (levelStateSaved) {
                RenderSystem.isRenderingLevel = savedRenderingLevel;
            }
            if (mvPushed && modelViewStack != null) {
                modelViewStack.popMatrix();
            }
            if (projBackedUp) {
                RenderSystem.restoreProjectionMatrix();
            }
            if (leftRenderer != null && headless != null) {
                try { leftRenderer.onEndDisplayPage(headless); } catch (Throwable ignored) {}
            }
            if (rightRenderer != null && headless != null) {
                try { rightRenderer.onEndDisplayPage(headless); } catch (Throwable ignored) {}
            }
        }
    }

    private void evictIfNeeded(long nowMs) {
        if (!this.evictedCooldownUntilMs.isEmpty()) {
            this.evictedCooldownUntilMs.values().removeIf(until -> nowMs >= until);
        }
        while (this.cache.size() >= MAX_CACHED_SPREADS) {
            Iterator<Map.Entry<CacheKey, BakedEntry>> it = this.cache.entrySet().iterator();
            if (!it.hasNext()) {
                break;
            }
            Map.Entry<CacheKey, BakedEntry> oldestEntry = it.next();
            CacheKey oldestKey = oldestEntry.getKey();
            BakedEntry oldest = oldestEntry.getValue();
            it.remove();
            this.evictedCooldownUntilMs.put(oldestKey, nowMs + EVICTED_COOLDOWN_MS);
            oldest.releaseToPool(this.targetPool);
        }
    }
}
