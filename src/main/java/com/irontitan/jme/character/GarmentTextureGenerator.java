package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.LowerGarment;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.jme3.math.ColorRGBA;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;

/**
 * Generates crisp, seam-free PBR sportswear textures (BaseColor, OpenGL NormalMap,
 * and MetallicRoughnessMap) matching SkinnedGarmentBuilder's front/back/sleeve UV panels.
 */
public final class GarmentTextureGenerator {

    private static final int SIZE = 256;

    public static final class PbrTextureSet {
        public final Texture2D baseColorMap;
        public final Texture2D normalMap;
        public final Texture2D metallicRoughnessMap;

        public PbrTextureSet(Texture2D baseColorMap, Texture2D normalMap, Texture2D metallicRoughnessMap) {
            this.baseColorMap = baseColorMap;
            this.normalMap = normalMap;
            this.metallicRoughnessMap = metallicRoughnessMap;
        }
    }

    private GarmentTextureGenerator() {
    }

    /**
     * Matches SkinnedGarmentBuilder seam-free upper UV panels:
     * - Front torso: u in [0.04..0.46], center front zipper at u = 0.25
     * - Back torso:  u in [0.54..0.96], clean back center at u = 0.75 (NO zipper)
     * - Outer sleeve top ridge: u near 0.87 (clean narrow athletic sleeve stripe!)
     */
    public static PbrTextureSet createUpperGarmentTextures(UpperGarment style, ColorRGBA primary, ColorRGBA accent) {
        ByteBuffer baseBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
        ByteBuffer normBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
        ByteBuffer mrBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);

        boolean isJacket = (style == UpperGarment.TRACKSUIT_JACKET);
        boolean isCompression = (style == UpperGarment.COMPRESSION_TOP);
        float baseRough = isCompression ? 0.66f : (isJacket ? 0.78f : 0.84f);

        for (int y = 0; y < SIZE; y++) {
            float v = y / (float) (SIZE - 1);
            for (int x = 0; x < SIZE; x++) {
                float u = x / (float) (SIZE - 1);

                float weave = computeFabricWeave(x, y, isJacket ? 1.0f : 0.7f);
                float fold = (float) (Math.sin(u * Math.PI * 14.0 + Math.sin(v * Math.PI * 4.0) * 0.9) * 0.5
                        + Math.cos(v * Math.PI * 10.0 + u * Math.PI * 5.0) * 0.5) * 0.032f;

                float r = primary.r;
                float g = primary.g;
                float b = primary.b;
                float rough = baseRough + weave * 0.05f;
                float metal = 0.0f;
                float nx = (float) (Math.cos((x + y) * 1.1) * 0.06f);
                float ny = (float) (Math.sin((x - y) * 1.1) * 0.06f);
                float shade = 1.0f + weave * 0.05f + fold;

                boolean isFrontPanel = (u < 0.50f);
                float distFromFrontZip = Math.abs(u - 0.25f);

                if (isJacket) {
                    // Ribbed waist hem & standing athletic collar
                    if (v < 0.075f || v > 0.875f) {
                        float rib = (float) Math.sin(u * Math.PI * 96.0);
                        shade *= 0.82f + rib * 0.05f;
                        nx += rib * 0.14f;
                        rough = 0.88f;
                        if (v > 0.94f && v < 0.975f) {
                            r = accent.r; g = accent.g; b = accent.b;
                            shade = 1.0f;
                        }
                    }

                    // Clean chest-to-back athletic accent stripe across upper chest/shoulders
                    if (v > 0.57f && v < 0.615f && (!isFrontPanel || distFromFrontZip > 0.022f)) {
                        r = lerp(r, accent.r, 0.86f);
                        g = lerp(g, accent.g, 0.86f);
                        b = lerp(b, accent.b, 0.86f);
                        rough = 0.70f;
                        ny += (v < 0.592f) ? -0.14f : 0.14f;
                    }

                    // Narrow crisp athletic stripe strictly in dedicated sleeve UV band [0.85..0.98] centered at u=0.915
                    if (u > 0.885f && u < 0.945f && v > 0.08f && v < 0.85f) {
                        float d = Math.abs(u - 0.915f);
                        if (d < 0.011f || (d > 0.017f && d < 0.023f)) {
                            r = lerp(r, accent.r, 0.90f);
                            g = lerp(g, accent.g, 0.90f);
                            b = lerp(b, accent.b, 0.90f);
                            rough = 0.68f;
                        }
                    }

                    // Detailed metallic front zipper ONLY on front panel (u = 0.25)
                    if (isFrontPanel && distFromFrontZip < 0.016f && v > 0.04f && v < 0.97f) {
                        if (distFromFrontZip < 0.005f) {
                            float tooth = (float) Math.sin(v * Math.PI * 140.0);
                            r = 0.64f + tooth * 0.12f;
                            g = 0.66f + tooth * 0.12f;
                            b = 0.70f + tooth * 0.12f;
                            shade = 1.0f;
                            rough = 0.28f;
                            metal = 0.84f;
                            ny += tooth * 0.28f;
                        } else if (distFromFrontZip < 0.012f) {
                            shade *= 0.62f;
                            rough = 0.90f;
                            nx += (u < 0.25f) ? -0.18f : 0.18f;
                        } else if ((y % 5) < 2) {
                            shade *= 0.78f;
                        }
                    }

                    // Metallic zipper puller tab near front collar
                    if (isFrontPanel && distFromFrontZip < 0.010f && v > 0.82f && v < 0.87f) {
                        r = 0.78f; g = 0.80f; b = 0.84f;
                        shade = 1.0f; rough = 0.22f; metal = 0.90f;
                    }

                    // Front side pocket seams
                    if (isFrontPanel && v > 0.14f && v < 0.34f && Math.abs(distFromFrontZip - 0.125f) < 0.0045f) {
                        shade *= 0.68f;
                        nx += 0.20f;
                    }
                } else {
                    // Fitted T-shirt / Compression / Athletic Tank: clean hem, collar, ergonomic panels
                    if (v < 0.045f || v > 0.92f) {
                        shade *= 0.86f;
                        rough = Math.min(0.92f, rough + 0.05f);
                    }
                    // Subtle minimal chest athletic emblem bar on left chest only (front panel)
                    if (isFrontPanel && u > 0.295f && u < 0.345f && v > 0.67f && v < 0.686f) {
                        r = lerp(r, accent.r, 0.88f);
                        g = lerp(g, accent.g, 0.88f);
                        b = lerp(b, accent.b, 0.88f);
                        rough = 0.56f;
                    }
                }

                putPixel(baseBuf, clampByte(r * shade * 255f), clampByte(g * shade * 255f), clampByte(b * shade * 255f), 255);
                putNormal(normBuf, nx, ny, 1.0f);
                putPixel(mrBuf, 255, clampByte(rough * 255f), clampByte(metal * 255f), 255);
            }
        }

        return packSet(baseBuf, normBuf, mrBuf);
    }

    /**
     * Matches SkinnedGarmentBuilder seam-free lower UV panels:
     * - Front panel u in [0.04..0.46], Back panel u in [0.54..0.96]
     * - Outer hip/thigh/calf side seam lies at u ~ 0.05..0.09, 0.41..0.45, 0.55..0.59, 0.91..0.95!
     */
    public static PbrTextureSet createLowerGarmentTextures(LowerGarment style, ColorRGBA primary, ColorRGBA accent) {
        ByteBuffer baseBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
        ByteBuffer normBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
        ByteBuffer mrBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);

        boolean isTracksuit = (style == LowerGarment.TRACKSUIT_TROUSERS);
        boolean isLeggings = (style == LowerGarment.ATHLETIC_LEGGINGS);
        float baseRough = isLeggings ? 0.68f : (isTracksuit ? 0.80f : 0.84f);

        for (int y = 0; y < SIZE; y++) {
            float v = y / (float) (SIZE - 1);
            for (int x = 0; x < SIZE; x++) {
                float u = x / (float) (SIZE - 1);

                float weave = computeFabricWeave(x, y, isLeggings ? 0.55f : 0.95f);
                float kneeBand = (float) Math.exp(-Math.pow((v - 0.48f) / 0.10f, 2.0));
                float kneeFold = (float) Math.sin(v * Math.PI * 30.0 + u * Math.PI * 4.0) * 0.042f * kneeBand;

                float r = primary.r;
                float g = primary.g;
                float b = primary.b;
                float shade = 1.0f + weave * 0.05f + kneeFold;
                float rough = baseRough + weave * 0.04f;
                float nx = (float) (Math.cos((x + y) * 1.0) * 0.05f);
                float ny = (float) (Math.sin((x - y) * 1.0) * 0.05f + Math.cos(v * Math.PI * 30.0) * 0.08f * kneeBand);

                // Elastic waistband
                if (v > 0.915f) {
                    float rib = (float) Math.sin(u * Math.PI * 90.0);
                    shade *= 0.78f + rib * 0.04f;
                    nx += rib * 0.12f;
                    rough = 0.86f;
                }

                // Ribbed ankle cuff
                if (v < 0.065f) {
                    float rib = (float) Math.sin(u * Math.PI * 84.0);
                    shade *= 0.82f + rib * 0.05f;
                    nx += rib * 0.14f;
                    rough = 0.88f;
                }

                // Outer leg lateral side stripe (strictly on outer edge of legs, zero center-back artifacts!)
                float panelCenter = (u < 0.50f) ? 0.25f : 0.75f;
                float distFromCenter = Math.abs(u - panelCenter);
                if (isTracksuit && v > 0.065f && v < 0.915f && distFromCenter > 0.175f && distFromCenter < 0.205f) {
                    r = lerp(r, accent.r, 0.90f);
                    g = lerp(g, accent.g, 0.90f);
                    b = lerp(b, accent.b, 0.90f);
                    rough = 0.68f;
                } else if (isLeggings && v < 0.91f && distFromCenter > 0.17f) {
                    r = lerp(r, accent.r, 0.18f);
                    g = lerp(g, accent.g, 0.18f);
                    b = lerp(b, accent.b, 0.18f);
                    rough = 0.62f;
                }

                putPixel(baseBuf, clampByte(r * shade * 255f), clampByte(g * shade * 255f), clampByte(b * shade * 255f), 255);
                putNormal(normBuf, nx, ny, 1.0f);
                putPixel(mrBuf, 255, clampByte(rough * 255f), 0, 255);
            }
        }

        return packSet(baseBuf, normBuf, mrBuf);
    }

    public static PbrTextureSet createSneakerUpperTextures(ColorRGBA primary, ColorRGBA accent) {
        ByteBuffer baseBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
        ByteBuffer normBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
        ByteBuffer mrBuf = BufferUtils.createByteBuffer(SIZE * SIZE * 4);

        for (int y = 0; y < SIZE; y++) {
            float v = y / (float) (SIZE - 1);
            for (int x = 0; x < SIZE; x++) {
                float u = x / (float) (SIZE - 1);

                int cellX = x % 6;
                int cellY = (y + ((x / 6) % 2) * 3) % 6;
                float dx = (cellX - 2.5f) / 2.5f;
                float dy = (cellY - 2.5f) / 2.5f;
                float dimple = Math.max(0f, 1.0f - (dx * dx + dy * dy));

                float r = primary.r;
                float g = primary.g;
                float b = primary.b;
                float shade = 0.90f + dimple * 0.14f;
                float rough = 0.76f - dimple * 0.08f;
                float nx = -dx * 0.18f * dimple;
                float ny = -dy * 0.18f * dimple;

                // Reinforced matte synthetic-leather mudguard at sole edge
                if (v < 0.22f) {
                    shade = 0.84f;
                    rough = 0.56f;
                    nx *= 0.2f;
                    ny *= 0.2f;
                    if (v > 0.20f) {
                        shade = 0.65f;
                        ny = 0.25f;
                    }
                }

                // Dynamic side athletic accent stripe
                float stripeCenter = 0.42f + 0.12f * (float) Math.sin(u * Math.PI * 2.0);
                if (Math.abs(v - stripeCenter) < 0.055f && u > 0.18f && u < 0.80f) {
                    r = accent.r; g = accent.g; b = accent.b;
                    shade = 1.0f;
                    rough = 0.42f;
                    nx *= 0.25f;
                    ny *= 0.25f;
                }

                putPixel(baseBuf, clampByte(r * shade * 255f), clampByte(g * shade * 255f), clampByte(b * shade * 255f), 255);
                putNormal(normBuf, nx, ny, 1.0f);
                putPixel(mrBuf, 255, clampByte(rough * 255f), 10, 255);
            }
        }

        return packSet(baseBuf, normBuf, mrBuf);
    }

    private static float computeFabricWeave(int x, int y, float strength) {
        int diag = (x + y) & 3;
        int cross = (x - y) & 3;
        float pattern = (diag < 2 ? 0.5f : -0.5f) + (cross == 0 ? 0.35f : -0.15f);
        return pattern * 0.5f * strength;
    }

    private static PbrTextureSet packSet(ByteBuffer baseBuf, ByteBuffer normBuf, ByteBuffer mrBuf) {
        baseBuf.flip();
        normBuf.flip();
        mrBuf.flip();
        return new PbrTextureSet(
                makeTex(baseBuf, ColorSpace.sRGB),
                makeTex(normBuf, ColorSpace.Linear),
                makeTex(mrBuf, ColorSpace.Linear)
        );
    }

    private static Texture2D makeTex(ByteBuffer buf, ColorSpace space) {
        Texture2D tex = new Texture2D(new Image(Image.Format.RGBA8, SIZE, SIZE, buf, null, space));
        tex.setWrap(Texture.WrapMode.Repeat);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(4);
        return tex;
    }

    private static void putPixel(ByteBuffer buf, int r, int g, int b, int a) {
        buf.put((byte) r);
        buf.put((byte) g);
        buf.put((byte) b);
        buf.put((byte) a);
    }

    private static void putNormal(ByteBuffer buf, float nx, float ny, float nz) {
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-5f) len = 1f;
        int r = clampByte(((nx / len) * 0.5f + 0.5f) * 255f);
        int g = clampByte(((ny / len) * 0.5f + 0.5f) * 255f);
        int b = clampByte(((nz / len) * 0.5f + 0.5f) * 255f);
        putPixel(buf, r, g, b, 255);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static int clampByte(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }
}
