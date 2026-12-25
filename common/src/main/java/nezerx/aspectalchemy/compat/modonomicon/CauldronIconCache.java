package nezerx.aspectalchemy.compat.modonomicon;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import nezerx.aspectalchemy.AspectAlchemyMod;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Software-rasterized, Z-buffered isometric cauldron icon cache built directly from vanilla
 * {@code cauldron.json} geometry and the active resource pack's block textures.
 *
 * <p>Rendering mini cauldrons to cached {@code 64x64} textures guarantees 100% opaque iron walls,
 * depth-occluded liquid tucked cleanly inside the {@code 2/16..14/16} rim, and zero PiP texture
 * collisions across both NeoForge and Fabric (where vanilla {@code GuiRenderer} shares a single
 * {@code GuiMultiblockRenderer} per frame).
 */
final class CauldronIconCache {
    static final int MODE_WATER = 0;
    static final int MODE_LAVA = 1;
    static final int MODE_EMPTY = 2;

    private static final int ICON_SIZE = 64;
    private static final int MAX_CACHED_ICONS = 64;
    private static final float YAW_DEG = 40.0F;
    private static final float PITCH_DEG = 30.0F;
    private static final float PROJ_SCALE = ICON_SIZE * 0.60F;

    private static final Identifier TEX_SIDE = Identifier.withDefaultNamespace("textures/block/cauldron_side.png");
    private static final Identifier TEX_TOP = Identifier.withDefaultNamespace("textures/block/cauldron_top.png");
    private static final Identifier TEX_INNER = Identifier.withDefaultNamespace("textures/block/cauldron_inner.png");
    private static final Identifier TEX_BOTTOM = Identifier.withDefaultNamespace("textures/block/cauldron_bottom.png");
    private static final Identifier TEX_WATER = Identifier.withDefaultNamespace("textures/block/water_still.png");
    private static final Identifier TEX_LAVA = Identifier.withDefaultNamespace("textures/block/lava_still.png");

    private static final int DIR_UP = 0;
    private static final int DIR_DOWN = 1;
    private static final int DIR_NORTH = 2;
    private static final int DIR_SOUTH = 3;
    private static final int DIR_WEST = 4;
    private static final int DIR_EAST = 5;

    private static final int MAT_SIDE = 0;
    private static final int MAT_TOP = 1;
    private static final int MAT_INNER = 2;
    private static final int MAT_BOTTOM = 3;
    private static final int MAT_LIQUID = 4;

    private static final float[][] DIR_NORMALS = {
            {0, 1, 0}, {0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}
    };
    private static final float[] DIR_SHADE = {
            1.00F, 0.50F, 0.72F, 0.90F, 0.66F, 0.88F
    };

    private static final Face[] BASE_FACES = buildBaseFaces();
    private static final Face LIQUID_FACE = buildBoxFace(2, 4, 2, 14, 15, 14, DIR_UP, MAT_LIQUID);

    private record Face(float[] vx, float[] vy, float[] vz, float[] u, float[] v, int dir, int mat) {}

    private static final class CachedIcon {
        final Identifier textureId;
        final GpuTexture texture;
        final GpuTextureView textureView;

        CachedIcon(Identifier textureId, GpuTexture texture, GpuTextureView textureView) {
            this.textureId = textureId;
            this.texture = texture;
            this.textureView = textureView;
        }

        void destroy() {
            Minecraft.getInstance().getTextureManager().release(this.textureId);
            this.textureView.close();
            this.texture.close();
        }
    }

    private static final class SourceTextures {
        final int[][] mats; // [MAT_SIDE..MAT_BOTTOM][16*16] ARGB
        final int[] water;  // 16*16 frame 0 grayscale-source ARGB
        final int waterMin;
        final int waterMax;
        final int[] lava;   // 16*16 frame 0 ARGB

        SourceTextures(int[][] mats, int[] water, int waterMin, int waterMax, int[] lava) {
            this.mats = mats;
            this.water = water;
            this.waterMin = waterMin;
            this.waterMax = waterMax;
            this.lava = lava;
        }
    }

    private static final Map<Long, CachedIcon> CACHE = new HashMap<>();
    private static SourceTextures sourceTextures;
    private static int textureCounter = 0;
    private static boolean loadFailed = false;

    private CauldronIconCache() {}

    static Identifier getOrCreate(int mode, int rgb) {
        int cleanRgb = mode == MODE_WATER ? (rgb & 0x00FFFFFF) : 0;
        long key = (((long) mode) << 32) | cleanRgb;
        CachedIcon existing = CACHE.get(key);
        if (existing != null) {
            return existing.textureId;
        }
        if (loadFailed || CACHE.size() >= MAX_CACHED_ICONS) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        SourceTextures src = ensureSources(mc.getResourceManager());
        if (src == null) {
            return null;
        }

        NativeImage img = rasterize(src, mode, cleanRgb);
        GpuTexture texture = null;
        GpuTextureView textureView = null;
        Identifier texId = null;
        try {
            GpuDevice device = RenderSystem.getDevice();
            String label = "aspectalchemy_cauldron_icon_" + mode + "_" + Integer.toHexString(cleanRgb);
            texture = device.createTexture(() -> label, 5, GpuFormat.RGBA8_UNORM, ICON_SIZE, ICON_SIZE, 1, 1);
            textureView = device.createTextureView(texture);
            img.writeToGpuTexture(device.createCommandEncoder(), texture);
            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            texId = Identifier.fromNamespaceAndPath(
                    AspectAlchemyMod.MOD_ID,
                    "dynamic/cauldron_icon/" + (textureCounter++)
            );
            mc.getTextureManager().registerProvider(texId, new net.minecraft.client.renderer.texture.ExternalTextureProvider(
                    new net.minecraft.client.renderer.texture.TextureResources(texture, textureView, sampler)
            ));
            CACHE.put(key, new CachedIcon(texId, texture, textureView));
            return texId;
        } catch (Throwable t) {
            loadFailed = true;
            AspectAlchemyMod.LOGGER.warn("Failed creating cached mini cauldron icon: {}", t.getMessage());
            if (texId != null) {
                mc.getTextureManager().release(texId);
            }
            if (textureView != null) {
                textureView.close();
            }
            if (texture != null) {
                texture.close();
            }
            return null;
        } finally {
            img.close();
        }
    }

    static void clear() {
        for (CachedIcon icon : CACHE.values()) {
            icon.destroy();
        }
        CACHE.clear();
        sourceTextures = null;
        loadFailed = false;
    }

    private static SourceTextures ensureSources(ResourceManager rm) {
        if (sourceTextures != null) {
            return sourceTextures;
        }
        int[] side = loadBlockFrame(rm, TEX_SIDE, 0xFF4A4A4F);
        int[] top = loadBlockFrame(rm, TEX_TOP, 0xFF4A4A4F);
        int[] inner = loadBlockFrame(rm, TEX_INNER, 0xFF343438);
        int[] bottom = loadBlockFrame(rm, TEX_BOTTOM, 0xFF3A3A3E);
        int[] water = loadBlockFrame(rm, TEX_WATER, 0xFFB4B4B4);
        int[] lava = loadBlockFrame(rm, TEX_LAVA, 0xFFDF5C18);

        int wMin = 255;
        int wMax = 0;
        for (int c : water) {
            int r = (c >> 16) & 0xFF;
            if (r < wMin) wMin = r;
            if (r > wMax) wMax = r;
        }
        sourceTextures = new SourceTextures(new int[][]{side, top, inner, bottom}, water, wMin, wMax, lava);
        return sourceTextures;
    }

    private static int[] loadBlockFrame(ResourceManager rm, Identifier id, int fallbackArgb) {
        int[] out = new int[16 * 16];
        Optional<Resource> res = rm.getResource(id);
        if (res.isPresent()) {
            try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
                int w = img.getWidth();
                int h = img.getHeight();
                for (int y = 0; y < 16; y++) {
                    int sy = Math.min(y, Math.max(0, h - 1));
                    for (int x = 0; x < 16; x++) {
                        int sx = Math.min(x, Math.max(0, w - 1));
                        out[y * 16 + x] = img.getPixel(sx, sy);
                    }
                }
                return out;
            } catch (IOException e) {
                AspectAlchemyMod.LOGGER.warn("Failed reading cauldron icon texture {}: {}", id, e.getMessage());
            }
        }
        for (int i = 0; i < out.length; i++) {
            out[i] = fallbackArgb;
        }
        return out;
    }

    private static NativeImage rasterize(SourceTextures src, int mode, int rgb) {
        NativeImage img = new NativeImage(ICON_SIZE, ICON_SIZE, true);
        float[] zbuf = new float[ICON_SIZE * ICON_SIZE];
        for (int i = 0; i < zbuf.length; i++) {
            zbuf[i] = -1.0E9F;
        }

        double yawRad = Math.toRadians(YAW_DEG);
        double pitchRad = Math.toRadians(PITCH_DEG);
        float cy = (float) Math.cos(yawRad);
        float sy = (float) Math.sin(yawRad);
        float cp = (float) Math.cos(pitchRad);
        float sp = (float) Math.sin(pitchRad);

        float[] px = new float[4];
        float[] py = new float[4];
        float[] pz = new float[4];

        for (Face f : BASE_FACES) {
            renderFace(img, zbuf, src, f, mode, rgb, cy, sy, cp, sp, px, py, pz);
        }
        if (mode != MODE_EMPTY) {
            renderFace(img, zbuf, src, LIQUID_FACE, mode, rgb, cy, sy, cp, sp, px, py, pz);
        }
        return img;
    }

    private static void renderFace(
            NativeImage img,
            float[] zbuf,
            SourceTextures src,
            Face f,
            int mode,
            int rgb,
            float cy, float sy, float cp, float sp,
            float[] px, float[] py, float[] pz
    ) {
        float[] n = DIR_NORMALS[f.dir];
        float nrz = -n[0] * sy + n[2] * cy;
        float npz = n[1] * sp + nrz * cp;
        if (npz <= 0.0F) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            float x = f.vx[i] - 0.5F;
            float y = f.vy[i] - 0.5F;
            float z = f.vz[i] - 0.5F;
            float rx = x * cy + z * sy;
            float rz = -x * sy + z * cy;
            float ry = y * cp - rz * sp;
            px[i] = ICON_SIZE * 0.5F + rx * PROJ_SCALE;
            py[i] = ICON_SIZE * 0.5F - ry * PROJ_SCALE;
            pz[i] = y * sp + rz * cp;
        }
        boolean isLiquid = (f.mat == MAT_LIQUID);
        float shade = (isLiquid && mode == MODE_LAVA)
                ? 1.0F
                : (isLiquid ? DIR_SHADE[f.dir] : Math.min(1.0F, DIR_SHADE[f.dir] * 1.12F));

        rasterTri(img, zbuf, src, f.mat, mode, rgb, shade,
                px[0], py[0], pz[0], f.u[0], f.v[0],
                px[1], py[1], pz[1], f.u[1], f.v[1],
                px[2], py[2], pz[2], f.u[2], f.v[2]);
        rasterTri(img, zbuf, src, f.mat, mode, rgb, shade,
                px[0], py[0], pz[0], f.u[0], f.v[0],
                px[2], py[2], pz[2], f.u[2], f.v[2],
                px[3], py[3], pz[3], f.u[3], f.v[3]);
    }

    private static void rasterTri(
            NativeImage img,
            float[] zbuf,
            SourceTextures src,
            int mat, int mode, int rgb, float shade,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2
    ) {
        float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
        if (Math.abs(area) < 1.0E-6F) {
            return;
        }
        int minX = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2))));
        int maxX = Math.min(ICON_SIZE - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int minY = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2))));
        int maxY = Math.min(ICON_SIZE - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));

        float invArea = 1.0F / area;
        int tintR = (rgb >> 16) & 0xFF;
        int tintG = (rgb >> 8) & 0xFF;
        int tintB = rgb & 0xFF;
        int waterSpan = Math.max(1, src.waterMax - src.waterMin);

        for (int iy = minY; iy <= maxY; iy++) {
            float cy = iy + 0.5F;
            int rowOff = iy * ICON_SIZE;
            for (int ix = minX; ix <= maxX; ix++) {
                float cx = ix + 0.5F;
                float w0 = ((x1 - cx) * (y2 - cy) - (x2 - cx) * (y1 - cy)) * invArea;
                float w1 = ((x2 - cx) * (y0 - cy) - (x0 - cx) * (y2 - cy)) * invArea;
                float w2 = 1.0F - w0 - w1;
                if (w0 < -1.0E-4F || w1 < -1.0E-4F || w2 < -1.0E-4F) {
                    continue;
                }
                float z = w0 * z0 + w1 * z1 + w2 * z2;
                int idx = rowOff + ix;
                if (z <= zbuf[idx]) {
                    continue;
                }
                float u = w0 * u0 + w1 * u1 + w2 * u2;
                float v = w0 * v0 + w1 * v1 + w2 * v2;
                int tx = Math.max(0, Math.min(15, (int) (u * 16.0F)));
                int ty = Math.max(0, Math.min(15, (int) (v * 16.0F)));
                int ti = ty * 16 + tx;

                int r;
                int g;
                int b;
                if (mat == MAT_LIQUID) {
                    if (mode == MODE_LAVA) {
                        int c = src.lava[ti];
                        r = (c >> 16) & 0xFF;
                        g = (c >> 8) & 0xFF;
                        b = c & 0xFF;
                    } else {
                        int lum = (src.water[ti] >> 16) & 0xFF;
                        float t = (lum - src.waterMin) / (float) waterSpan;
                        float f = 0.78F + 0.30F * t;
                        r = Math.min(255, (int) (tintR * f));
                        g = Math.min(255, (int) (tintG * f));
                        b = Math.min(255, (int) (tintB * f));
                    }
                } else {
                    int c = src.mats[mat][ti];
                    if (((c >> 24) & 0xFF) <= 128) {
                        continue;
                    }
                    r = Math.min(255, (int) (((c >> 16) & 0xFF) * shade));
                    g = Math.min(255, (int) (((c >> 8) & 0xFF) * shade));
                    b = Math.min(255, (int) ((c & 0xFF) * shade));
                }
                zbuf[idx] = z;
                img.setPixel(ix, iy, 0xFF000000 | (r << 16) | (g << 8) | b);
            }
        }
    }

    private static Face[] buildBaseFaces() {
        List<Face> list = new ArrayList<>(48);
        addBox(list, 0, 3, 0, 2, 16, 16, MAT_SIDE, MAT_TOP, MAT_INNER, true, true, true, true, true, true);
        addBox(list, 2, 3, 2, 14, 4, 14, -1, MAT_INNER, MAT_INNER, false, false, false, false, true, true);
        addBox(list, 14, 3, 0, 16, 16, 16, MAT_SIDE, MAT_TOP, MAT_INNER, true, true, true, true, true, true);
        addBox(list, 2, 3, 0, 14, 16, 2, MAT_SIDE, MAT_TOP, MAT_INNER, true, true, false, false, true, true);
        addBox(list, 2, 3, 14, 14, 16, 16, MAT_SIDE, MAT_TOP, MAT_INNER, true, true, false, false, true, true);
        // 4 notched corner legs (exact vanilla cauldron.json)
        addBox(list, 0, 0, 0, 4, 3, 2, MAT_SIDE, -1, MAT_BOTTOM, true, true, true, true, false, true);
        addBox(list, 0, 0, 2, 2, 3, 4, MAT_SIDE, -1, MAT_BOTTOM, false, true, true, true, false, true);
        addBox(list, 12, 0, 0, 16, 3, 2, MAT_SIDE, -1, MAT_BOTTOM, true, true, true, true, false, true);
        addBox(list, 14, 0, 2, 16, 3, 4, MAT_SIDE, -1, MAT_BOTTOM, false, true, true, true, false, true);
        addBox(list, 0, 0, 14, 4, 3, 16, MAT_SIDE, -1, MAT_BOTTOM, true, true, true, true, false, true);
        addBox(list, 0, 0, 12, 2, 3, 14, MAT_SIDE, -1, MAT_BOTTOM, true, false, true, true, false, true);
        addBox(list, 12, 0, 14, 16, 3, 16, MAT_SIDE, -1, MAT_BOTTOM, true, true, true, true, false, true);
        addBox(list, 14, 0, 12, 16, 3, 14, MAT_SIDE, -1, MAT_BOTTOM, true, false, true, true, false, true);
        return list.toArray(new Face[0]);
    }

    private static void addBox(
            List<Face> list,
            int x0, int y0, int z0, int x1, int y1, int z1,
            int sideMat, int topMat, int bottomMat,
            boolean north, boolean south, boolean west, boolean east, boolean up, boolean down
    ) {
        if (up) list.add(buildBoxFace(x0, y0, z0, x1, y1, z1, DIR_UP, topMat));
        if (down) list.add(buildBoxFace(x0, y0, z0, x1, y1, z1, DIR_DOWN, bottomMat));
        if (north) list.add(buildBoxFace(x0, y0, z0, x1, y1, z1, DIR_NORTH, sideMat));
        if (south) list.add(buildBoxFace(x0, y0, z0, x1, y1, z1, DIR_SOUTH, sideMat));
        if (west) list.add(buildBoxFace(x0, y0, z0, x1, y1, z1, DIR_WEST, sideMat));
        if (east) list.add(buildBoxFace(x0, y0, z0, x1, y1, z1, DIR_EAST, sideMat));
    }

    private static Face buildBoxFace(int x0, int y0, int z0, int x1, int y1, int z1, int dir, int mat) {
        float ax = x0 / 16.0F, ay = y0 / 16.0F, az = z0 / 16.0F;
        float bx = x1 / 16.0F, by = y1 / 16.0F, bz = z1 / 16.0F;
        return switch (dir) {
            case DIR_UP -> new Face(
                    new float[]{ax, ax, bx, bx}, new float[]{by, by, by, by}, new float[]{az, bz, bz, az},
                    new float[]{ax, ax, bx, bx}, new float[]{az, bz, bz, az}, dir, mat);
            case DIR_DOWN -> new Face(
                    new float[]{ax, ax, bx, bx}, new float[]{ay, ay, ay, ay}, new float[]{bz, az, az, bz},
                    new float[]{ax, ax, bx, bx}, new float[]{1 - bz, 1 - az, 1 - az, 1 - bz}, dir, mat);
            case DIR_NORTH -> new Face(
                    new float[]{bx, bx, ax, ax}, new float[]{by, ay, ay, by}, new float[]{az, az, az, az},
                    new float[]{1 - bx, 1 - bx, 1 - ax, 1 - ax}, new float[]{1 - by, 1 - ay, 1 - ay, 1 - by}, dir, mat);
            case DIR_SOUTH -> new Face(
                    new float[]{ax, ax, bx, bx}, new float[]{by, ay, ay, by}, new float[]{bz, bz, bz, bz},
                    new float[]{ax, ax, bx, bx}, new float[]{1 - by, 1 - ay, 1 - ay, 1 - by}, dir, mat);
            case DIR_WEST -> new Face(
                    new float[]{ax, ax, ax, ax}, new float[]{by, ay, ay, by}, new float[]{az, az, bz, bz},
                    new float[]{az, az, bz, bz}, new float[]{1 - by, 1 - ay, 1 - ay, 1 - by}, dir, mat);
            default -> new Face(
                    new float[]{bx, bx, bx, bx}, new float[]{by, ay, ay, by}, new float[]{bz, bz, az, az},
                    new float[]{1 - bz, 1 - bz, 1 - az, 1 - az}, new float[]{1 - by, 1 - ay, 1 - ay, 1 - by}, dir, mat);
        };
    }
}
