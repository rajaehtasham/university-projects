package com.irontitan.jme.character;

import com.irontitan.jme.GymTextureGenerator;
import com.irontitan.jme.character.CharacterAppearance.LowerGarment;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.jme3.math.ColorRGBA;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import com.jme3.util.MipMapGenerator;

import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.Map;

/**
 * Phase 7 High-Resolution (512x512) Athletic Sportswear PBR Texture Generator.
 * Shares invariant NormalMap & MetallicRoughnessMap per garment style across all colorways
 * (slashing VRAM usage by ~67% while preserving full 512px woven detail, flatlock stitching,
 * collar ribbing, realistic metallic zippers, drape folds, and packed seam/fold AO).
 */
public final class GarmentTextureGenerator {

    private static final int NPC_GARMENT_SIZE = 512;
    private static final int HERO_GARMENT_SIZE = 1024;
    private static final int SNEAKER_SIZE = 512;

    private static final Map<String, Texture2D> UPPER_NORM_CACHE = new java.util.HashMap<>();
    private static final Map<String, Texture2D> UPPER_MR_CACHE = new java.util.HashMap<>();
    private static final Map<String, Texture2D> LOWER_NORM_CACHE = new java.util.HashMap<>();
    private static final Map<String, Texture2D> LOWER_MR_CACHE = new java.util.HashMap<>();
    private static Texture2D sharedSneakerNorm;
    private static Texture2D sharedSneakerMR;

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

    public static PbrTextureSet createUpperGarmentTextures(UpperGarment style, ColorRGBA primary, ColorRGBA accent) {
        return createUpperGarmentTextures(style, primary, accent, false);
    }

    public static PbrTextureSet createUpperGarmentTextures(UpperGarment style, ColorRGBA primary, ColorRGBA accent, boolean heroHighRes) {
        int size = heroHighRes ? HERO_GARMENT_SIZE : NPC_GARMENT_SIZE;
        String cacheKey = style.name() + "_" + size;
        boolean needAux = !UPPER_NORM_CACHE.containsKey(cacheKey);
        ByteBuffer baseBuf = BufferUtils.createByteBuffer(size * size * 4);
        ByteBuffer normBuf = needAux ? BufferUtils.createByteBuffer(size * size * 4) : null;
        ByteBuffer mrBuf = needAux ? BufferUtils.createByteBuffer(size * size * 4) : null;

        boolean isJacket = (style == UpperGarment.TRACKSUIT_JACKET);
        boolean isCompression = (style == UpperGarment.COMPRESSION_TOP);
        boolean isTank = (style == UpperGarment.ATHLETIC_TANK);
        float baseRough = isCompression ? 0.68f : (isJacket ? 0.80f : 0.88f);

        for (int y = 0; y < size; y++) {
            float v = y / (float) (size - 1);
            for (int x = 0; x < size; x++) {
                float u = x / (float) (size - 1);

                // Crisp realistic fabric micro-weave (fine athletic knit / dry-fit piqué)
                float weave = computeAthleticWeave(x, y, isJacket ? 1.0f : (isCompression ? 0.60f : 0.85f));
                // Subtle natural torso tension & gravity folds
                float foldWave = (float) (Math.sin(u * Math.PI * 12.0 + Math.sin(v * Math.PI * 4.5) * 1.1) * 0.55
                        + Math.cos(v * Math.PI * 9.0 + u * Math.PI * 4.0) * 0.45);
                float waistCrease = (float) Math.exp(-Math.pow((v - 0.16f) / 0.10f, 2.0))
                        * (float) Math.sin(v * Math.PI * 36.0 + u * Math.PI * 6.0) * 0.045f;
                float fold = foldWave * 0.028f + waistCrease;

                float r = primary.r;
                float g = primary.g;
                float b = primary.b;
                float rough = baseRough + weave * 0.055f;
                float metal = 0.0f;
                float ao = 0.96f + fold * 0.85f;
                float nx = (float) (Math.cos((x + y) * 1.15) * 0.09f) + (float) (Math.cos(u * Math.PI * 12.0) * 0.06f);
                float ny = (float) (Math.sin((x - y) * 1.15) * 0.09f)
                        + (float) (Math.cos(v * Math.PI * 36.0) * 0.12f * Math.exp(-Math.pow((v - 0.16f) / 0.10f, 2.0)));
                float shade = 1.0f + weave * 0.055f + fold;

                boolean isFrontPanel = (u < 0.50f);
                float distFromFrontZip = Math.abs(u - 0.25f);

                if (isJacket) {
                    // Knit ribbed waist hem & standing athletic collar
                    if (v < 0.072f || v > 0.875f) {
                        float rib = (float) Math.sin(u * Math.PI * 140.0);
                        shade *= 0.84f + rib * 0.06f;
                        nx += rib * 0.20f;
                        ao *= 0.88f + rib * 0.06f;
                        rough = 0.90f;
                        if (v > 0.942f && v < 0.972f) {
                            r = accent.r; g = accent.g; b = accent.b;
                            shade = 1.0f;
                        }
                    }

                    // Tailored chest-to-back athletic accent band with subtle seam bevel
                    if (v > 0.575f && v < 0.612f && (!isFrontPanel || distFromFrontZip > 0.020f)) {
                        r = lerp(r, accent.r, 0.88f);
                        g = lerp(g, accent.g, 0.88f);
                        b = lerp(b, accent.b, 0.88f);
                        rough = 0.72f;
                        if (v < 0.580f || v > 0.607f) {
                            ao *= 0.78f;
                            ny += (v < 0.592f) ? -0.22f : 0.22f;
                        }
                    }

                    // Crisp twin racing stripes strictly in dedicated sleeve band [0.88..0.95]
                    if (u > 0.885f && u < 0.945f && v > 0.08f && v < 0.85f) {
                        float d = Math.abs(u - 0.915f);
                        if (d < 0.010f || (d > 0.017f && d < 0.023f)) {
                            r = lerp(r, accent.r, 0.92f);
                            g = lerp(g, accent.g, 0.92f);
                            b = lerp(b, accent.b, 0.92f);
                            rough = 0.70f;
                        }
                    }

                    // Crisp metallic front zipper ONLY on front panel (u = 0.25)
                    if (isFrontPanel && distFromFrontZip < 0.015f && v > 0.04f && v < 0.97f) {
                        if (distFromFrontZip < 0.0042f) {
                            float tooth = (float) Math.sin(v * Math.PI * 220.0);
                            r = 0.62f + tooth * 0.16f;
                            g = 0.65f + tooth * 0.16f;
                            b = 0.70f + tooth * 0.16f;
                            shade = 1.0f;
                            rough = 0.26f;
                            metal = 0.88f;
                            ny += tooth * 0.34f;
                        } else if (distFromFrontZip < 0.011f) {
                            shade *= 0.66f;
                            ao *= 0.68f;
                            rough = 0.92f;
                            nx += (u < 0.25f) ? -0.22f : 0.22f;
                        } else if ((y % 6) < 2) {
                            // Topstitch thread along zipper placket
                            shade *= 0.82f;
                            ao *= 0.86f;
                        }
                    }

                    // Brushed metallic zipper puller slider near front collar
                    if (isFrontPanel && distFromFrontZip < 0.009f && v > 0.83f && v < 0.875f) {
                        r = 0.80f; g = 0.82f; b = 0.86f;
                        shade = 1.0f; rough = 0.20f; metal = 0.92f; ao = 1.0f;
                    }

                    // Tailored front welt pocket seams
                    if (isFrontPanel && v > 0.14f && v < 0.34f && Math.abs(distFromFrontZip - 0.125f) < 0.004f) {
                        shade *= 0.65f;
                        ao *= 0.64f;
                        nx += 0.26f;
                    }

                    // Breathable technical micro-mesh side rib ventilation panels (adds authentic pro-sportswear depth!)
                    if (Math.abs(u - 0.50f) < 0.042f && v > 0.12f && v < 0.72f) {
                        int mx = x % 6;
                        int my = (y + ((x / 6) % 2) * 3) % 6;
                        boolean pore = (mx == 2 || mx == 3) && (my == 2 || my == 3);
                        shade *= pore ? 0.80f : 0.96f;
                        ao *= pore ? 0.76f : 0.96f;
                        rough = 0.86f;
                    }

                    // Embroidered athletic chevron emblem on left chest of jacket
                    if (isFrontPanel && u > 0.312f && u < 0.348f && v > 0.678f && v < 0.716f) {
                        float ex = (u - 0.330f) / 0.018f;
                        float ey = (v - 0.697f) / 0.019f;
                        boolean shield = Math.abs(ey - Math.abs(ex) * 0.52f + 0.16f) < 0.22f && Math.abs(ex) < 0.85f;
                        boolean bar = Math.abs(ey - 0.50f) < 0.15f && Math.abs(ex) < 0.72f;
                        if (shield || bar) {
                            r = lerp(r, accent.r, 0.92f);
                            g = lerp(g, accent.g, 0.92f);
                            b = lerp(b, accent.b, 0.92f);
                            rough = 0.44f;
                            shade = 1.08f;
                        }
                    }
                } else {
                    // Fitted T-shirt / Compression Top / Athletic Tank:
                    // Double-stitched waist hem + ribbed collar binding
                    if (v < 0.042f) {
                        shade *= 0.88f;
                        rough = Math.min(0.94f, rough + 0.04f);
                        if (Math.abs(v - 0.036f) < 0.003f && (x % 6) < 3) {
                            shade *= 0.78f;
                            ny += 0.18f;
                        }
                    }
                    // Subtle tailored raglan shoulder / side athletic contour flatlock seams
                    if (isFrontPanel && Math.abs(distFromFrontZip - 0.155f) < 0.0035f && v > 0.05f && v < 0.78f) {
                        shade *= 0.86f;
                        ao *= 0.82f;
                        nx += (u < 0.25f) ? 0.18f : -0.18f;
                    }
                    if (!isTank && isCompression && v > 0.42f && v < 0.435f && Math.abs(distFromFrontZip) < 0.16f) {
                        // Subtle ergonomic compression chest contour seam
                        shade *= 0.90f;
                        ao *= 0.86f;
                        ny += 0.16f;
                    }
                    // Crisp embroidered small athletic shield emblem on left chest (front panel only)
                    if (isFrontPanel && u > 0.305f && u < 0.335f && v > 0.675f && v < 0.708f) {
                        float ex = (u - 0.320f) / 0.015f;
                        float ey = (v - 0.692f) / 0.016f;
                        boolean chevron = Math.abs(ey - Math.abs(ex) * 0.55f + 0.15f) < 0.24f && Math.abs(ex) < 0.88f;
                        boolean topBar = Math.abs(ey - 0.52f) < 0.16f && Math.abs(ex) < 0.75f;
                        if (chevron || topBar) {
                            r = lerp(r, accent.r, 0.90f);
                            g = lerp(g, accent.g, 0.90f);
                            b = lerp(b, accent.b, 0.90f);
                            rough = 0.52f;
                            shade = 1.04f;
                        }
                    }
                }

                putPixel(baseBuf, clampByte(r * shade * 255f), clampByte(g * shade * 255f), clampByte(b * shade * 255f), 255);
                if (needAux) {
                    putNormal(normBuf, nx, ny, 1.0f);
                    putPixel(mrBuf, clampByte(ao * 255f), clampByte(rough * 255f), clampByte(metal * 255f), 255);
                }
            }
        }

        baseBuf.flip();
        Texture2D baseTex = makeTex(baseBuf, size, ColorSpace.sRGB);
        if (needAux) {
            normBuf.flip();
            mrBuf.flip();
            UPPER_NORM_CACHE.put(cacheKey, makeTex(normBuf, size, ColorSpace.Linear));
            UPPER_MR_CACHE.put(cacheKey, makeTex(mrBuf, size, ColorSpace.Linear));
        }
        return new PbrTextureSet(baseTex, UPPER_NORM_CACHE.get(cacheKey), UPPER_MR_CACHE.get(cacheKey));
    }

    public static PbrTextureSet createLowerGarmentTextures(LowerGarment style, ColorRGBA primary, ColorRGBA accent) {
        return createLowerGarmentTextures(style, primary, accent, false);
    }

    public static PbrTextureSet createLowerGarmentTextures(LowerGarment style, ColorRGBA primary, ColorRGBA accent, boolean heroHighRes) {
        int size = heroHighRes ? HERO_GARMENT_SIZE : NPC_GARMENT_SIZE;
        String cacheKey = style.name() + "_" + size;
        boolean needAux = !LOWER_NORM_CACHE.containsKey(cacheKey);
        ByteBuffer baseBuf = BufferUtils.createByteBuffer(size * size * 4);
        ByteBuffer normBuf = needAux ? BufferUtils.createByteBuffer(size * size * 4) : null;
        ByteBuffer mrBuf = needAux ? BufferUtils.createByteBuffer(size * size * 4) : null;

        boolean isTracksuit = (style == LowerGarment.TRACKSUIT_TROUSERS);
        boolean isLeggings = (style == LowerGarment.ATHLETIC_LEGGINGS);
        float baseRough = isLeggings ? 0.70f : (isTracksuit ? 0.82f : 0.88f);

        for (int y = 0; y < size; y++) {
            float v = y / (float) (size - 1);
            for (int x = 0; x < size; x++) {
                float u = x / (float) (size - 1);

                float weave = computeAthleticWeave(x, y, isLeggings ? 0.52f : 0.92f);
                float kneeBand = (float) Math.exp(-Math.pow((v - 0.48f) / 0.095f, 2.0));
                float kneeFold = (float) Math.sin(v * Math.PI * 32.0 + u * Math.PI * 4.0) * 0.044f * kneeBand;
                float hipCrease = (float) Math.exp(-Math.pow((v - 0.80f) / 0.08f, 2.0))
                        * (float) Math.sin(v * Math.PI * 28.0 + u * Math.PI * 8.0) * 0.032f;

                float r = primary.r;
                float g = primary.g;
                float b = primary.b;
                float shade = 1.0f + weave * 0.055f + kneeFold + hipCrease;
                float ao = 0.96f + (kneeFold + hipCrease) * 0.9f;
                float rough = baseRough + weave * 0.045f;
                float nx = (float) (Math.cos((x + y) * 1.05) * 0.075f);
                float ny = (float) (Math.sin((x - y) * 1.05) * 0.075f
                        + Math.cos(v * Math.PI * 32.0) * 0.11f * kneeBand);

                // Elastic athletic waistband with knit ribbing
                if (v > 0.915f) {
                    float rib = (float) Math.sin(u * Math.PI * 130.0);
                    shade *= 0.80f + rib * 0.05f;
                    ao *= 0.86f;
                    nx += rib * 0.18f;
                    rough = 0.90f;
                }

                // Ribbed ankle cuff / short hem double-stitching
                if (v < 0.062f) {
                    float rib = (float) Math.sin(u * Math.PI * 120.0);
                    shade *= 0.84f + rib * 0.05f;
                    ao *= 0.88f;
                    nx += rib * 0.16f;
                    rough = 0.90f;
                }

                // Outer lateral athletic panel / tracksuit stripe + crisp outseam stitching
                float panelCenter = (u < 0.50f) ? 0.25f : 0.75f;
                float distFromCenter = Math.abs(u - panelCenter);
                if (isTracksuit && v > 0.062f && v < 0.915f && distFromCenter > 0.174f && distFromCenter < 0.204f) {
                    r = lerp(r, accent.r, 0.92f);
                    g = lerp(g, accent.g, 0.92f);
                    b = lerp(b, accent.b, 0.92f);
                    rough = 0.70f;
                } else if (isLeggings && v < 0.91f && distFromCenter > 0.168f) {
                    r = lerp(r, accent.r, 0.18f);
                    g = lerp(g, accent.g, 0.18f);
                    b = lerp(b, accent.b, 0.18f);
                    rough = 0.64f;
                    if (Math.abs(distFromCenter - 0.170f) < 0.004f) {
                        ao *= 0.76f;
                        nx += 0.20f;
                    }
                } else if (Math.abs(distFromCenter - 0.185f) < 0.0035f && v > 0.07f && v < 0.91f) {
                    // Clean tailored trouser side seam
                    shade *= 0.84f;
                    ao *= 0.80f;
                    nx += 0.18f;
                }

                putPixel(baseBuf, clampByte(r * shade * 255f), clampByte(g * shade * 255f), clampByte(b * shade * 255f), 255);
                if (needAux) {
                    putNormal(normBuf, nx, ny, 1.0f);
                    putPixel(mrBuf, clampByte(ao * 255f), clampByte(rough * 255f), 0, 255);
                }
            }
        }

        baseBuf.flip();
        Texture2D baseTex = makeTex(baseBuf, size, ColorSpace.sRGB);
        if (needAux) {
            normBuf.flip();
            mrBuf.flip();
            LOWER_NORM_CACHE.put(cacheKey, makeTex(normBuf, size, ColorSpace.Linear));
            LOWER_MR_CACHE.put(cacheKey, makeTex(mrBuf, size, ColorSpace.Linear));
        }
        return new PbrTextureSet(baseTex, LOWER_NORM_CACHE.get(cacheKey), LOWER_MR_CACHE.get(cacheKey));
    }

    public static PbrTextureSet createSneakerUpperTextures(ColorRGBA primary, ColorRGBA accent) {
        int size = SNEAKER_SIZE;
        boolean needAux = (sharedSneakerNorm == null);
        ByteBuffer baseBuf = BufferUtils.createByteBuffer(size * size * 4);
        ByteBuffer normBuf = needAux ? BufferUtils.createByteBuffer(size * size * 4) : null;
        ByteBuffer mrBuf = needAux ? BufferUtils.createByteBuffer(size * size * 4) : null;

        for (int y = 0; y < size; y++) {
            float v = y / (float) (size - 1);
            for (int x = 0; x < size; x++) {
                float u = x / (float) (size - 1);

                // Engineered breathable hex-mesh knit cells
                int cellX = x % 8;
                int cellY = (y + ((x / 8) % 2) * 4) % 8;
                float dx = (cellX - 3.5f) / 3.5f;
                float dy = (cellY - 3.5f) / 3.5f;
                float dimple = Math.max(0f, 1.0f - (dx * dx + dy * dy));

                float r = primary.r;
                float g = primary.g;
                float b = primary.b;
                float shade = 0.88f + dimple * 0.16f;
                float ao = 0.78f + dimple * 0.22f;
                float rough = 0.78f - dimple * 0.08f;
                float metal = 0.03f;
                float nx = -dx * 0.24f * dimple;
                float ny = -dy * 0.24f * dimple;

                // Reinforced matte synthetic-leather mudguard & stitched welt at sole edge
                if (v < 0.22f) {
                    shade = 0.84f;
                    ao = 0.92f;
                    rough = 0.52f;
                    nx *= 0.15f;
                    ny *= 0.15f;
                    if (v > 0.195f && v < 0.215f) {
                        shade = 0.62f;
                        ao = 0.68f;
                        ny = 0.30f;
                    }
                }

                // Dynamic side athletic accent overlay stripe with crisp seam shadow
                float stripeCenter = 0.42f + 0.12f * (float) Math.sin(u * Math.PI * 2.0);
                float distStripe = Math.abs(v - stripeCenter);
                if (distStripe < 0.055f && u > 0.18f && u < 0.80f) {
                    r = accent.r; g = accent.g; b = accent.b;
                    shade = distStripe > 0.048f ? 0.76f : 1.0f;
                    ao = distStripe > 0.048f ? 0.72f : 1.0f;
                    rough = 0.38f;
                    metal = 0.08f;
                    nx *= 0.20f;
                    ny *= 0.20f;
                }

                putPixel(baseBuf, clampByte(r * shade * 255f), clampByte(g * shade * 255f), clampByte(b * shade * 255f), 255);
                if (needAux) {
                    putNormal(normBuf, nx, ny, 1.0f);
                    putPixel(mrBuf, clampByte(ao * 255f), clampByte(rough * 255f), clampByte(metal * 255f), 255);
                }
            }
        }

        baseBuf.flip();
        Texture2D baseTex = makeTex(baseBuf, size, ColorSpace.sRGB);
        if (needAux) {
            normBuf.flip();
            mrBuf.flip();
            sharedSneakerNorm = makeTex(normBuf, size, ColorSpace.Linear);
            sharedSneakerMR = makeTex(mrBuf, size, ColorSpace.Linear);
        }
        return new PbrTextureSet(baseTex, sharedSneakerNorm, sharedSneakerMR);
    }

    private static float computeAthleticWeave(int x, int y, float strength) {
        // Refined moire-free micro-pique technical dry-fit knit pattern (crisp up close, clean at distance!)
        float wX = (float) Math.sin(x * 1.5707963);
        float wY = (float) Math.sin(y * 1.5707963 + ((x & 2) != 0 ? 1.5707963 : 0.0));
        float knit = wX * wY * 0.62f;
        int hash = ((x * 73856093) ^ (y * 19349663)) & 255;
        float grain = (hash / 255.0f - 0.5f) * 0.36f;
        return (knit * 0.68f + grain * 0.32f) * 0.42f * strength;
    }

    private static PbrTextureSet packSet(ByteBuffer baseBuf, ByteBuffer normBuf, ByteBuffer mrBuf, int size) {
        baseBuf.flip();
        normBuf.flip();
        mrBuf.flip();
        return new PbrTextureSet(
                makeTex(baseBuf, size, ColorSpace.sRGB),
                makeTex(normBuf, size, ColorSpace.Linear),
                makeTex(mrBuf, size, ColorSpace.Linear)
        );
    }

    private static Texture2D makeTex(ByteBuffer buf, int size, ColorSpace space) {
        Image jmeImg = new Image(Image.Format.RGBA8, size, size, buf, null, space);
        MipMapGenerator.generateMipMaps(jmeImg);
        if (jmeImg.getData(0) != buf) {
            BufferUtils.destroyDirectBuffer(buf);
        }
        Texture2D tex = new Texture2D(jmeImg);
        tex.setWrap(Texture.WrapMode.Repeat);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(GymTextureGenerator.getDefaultAnisotropy());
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
