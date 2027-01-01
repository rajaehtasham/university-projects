package com.irontitan.jme.character;

import com.irontitan.jme.GymTextureGenerator;
import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.SkinTone;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.mesh.IndexBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import com.jme3.util.MipMapGenerator;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.EnumMap;
import java.util.Map;

/**
 * Phase 7 High-Resolution (1024x1024) Realistic Human Skin & Anatomy PBR Baker.
 * Preserves Quaternius base identities while delivering:
 * - 4x higher texture resolution (1024x1024 with full mipmaps & anisotropic filtering)
 * - Physically calibrated natural human skin tones with warm subsurface-scattering (SSS)
 *   shadow bleed (preventing grey/muddy/plastic clay skin!)
 * - Exact 3D-space anatomical facial vitality (subtle natural lip coloration, cheek/nose/ear
 *   capillary warmth, delicate eyelid lash-line depth, T-zone vs cheek micro-roughness variation)
 * - Micro-pore dermis normal detail blended onto the high-res OpenGL (+Y) anatomy normal map
 * - Packed AO(R) + Roughness(G) + Metallic(B) MetallicRoughnessMap enhancing natural muscle
 *   contouring without exaggerating body proportions
 * - Clean matte dark under-lining on feet/core under 3D garments so bare skin never clips through.
 */
public final class GymClothingTextureBaker {

    private static final int TEX_SIZE = 1024;
    private static final Map<BodyType, Texture2D> SHARED_SKIN_NORMAL_CACHE = new EnumMap<>(BodyType.class);

    public static final class BakedTextures {
        public final Texture2D baseColorMap;
        public final Texture2D roughnessMap;
        public final Texture2D metallicRoughnessMap;
        public final Texture2D normalMap;

        public BakedTextures(Texture2D baseColorMap,
                             Texture2D roughnessMap,
                             Texture2D metallicRoughnessMap,
                             Texture2D normalMap) {
            this.baseColorMap = baseColorMap;
            this.roughnessMap = roughnessMap;
            this.metallicRoughnessMap = metallicRoughnessMap;
            this.normalMap = normalMap;
        }
    }

    private GymClothingTextureBaker() {
    }

    public static BakedTextures bakeCharacterSkinAndUnderlayer(Mesh bodyMesh,
                                                               BodyType bodyType,
                                                               SkinTone skinTone) {
        String baseSkinPath = resolveBaseSkinPath(bodyType, skinTone);
        String roughSkinPath = (bodyType == BodyType.FEMALE)
                ? "Models/Characters/T_Superhero_Female_Roughness.png"
                : "Models/Characters/T_Superhero_Male_Roughness.png";

        BufferedImage baseImg = loadAndResizePng(baseSkinPath, TEX_SIZE, TEX_SIZE, new Color(212, 168, 138));
        BufferedImage srcRough = loadAndResizePng(roughSkinPath, TEX_SIZE, TEX_SIZE, new Color(152, 152, 152));

        int[] basePixels = new int[TEX_SIZE * TEX_SIZE];
        int[] srcRoughPixels = new int[TEX_SIZE * TEX_SIZE];
        baseImg.getRGB(0, 0, TEX_SIZE, TEX_SIZE, basePixels, 0, TEX_SIZE);
        srcRough.getRGB(0, 0, TEX_SIZE, TEX_SIZE, srcRoughPixels, 0, TEX_SIZE);

        int[] mrPixels = new int[TEX_SIZE * TEX_SIZE];

        // 1. Calibrate natural human skin albedo with warm SSS crevice bleed, subtle pore micro-variation,
        //    and physically realistic packed AO(R) + Roughness(G) + Metallic(B=0)
        applyNaturalSkinCalibration(basePixels, srcRoughPixels, mrPixels, skinTone);

        // 2. Apply exact 3D-mapped facial vitality (natural lips, cheek warmth, eye-socket depth, T-zone sheen)
        //    and neutral dark matte athletic under-lining on feet & covered pelvis
        if (bodyMesh != null) {
            enhanceAnatomyAndPaintUnderlining(basePixels, mrPixels, bodyMesh, bodyType, skinTone);
        }

        Texture2D baseTex = pixelsToJmeTexture(basePixels, TEX_SIZE, TEX_SIZE, ColorSpace.sRGB);
        Texture2D mrTex = pixelsToJmeTexture(mrPixels, TEX_SIZE, TEX_SIZE, ColorSpace.Linear);
        Texture2D normalTex = getOrBuildEnhancedSkinNormal(bodyType);
        return new BakedTextures(baseTex, mrTex, mrTex, normalTex);
    }

    /**
     * Blends subtle high-frequency human skin pore & micro-dermis normal variation onto the
     * 1024x1024 OpenGL (+Y) Quaternius anatomical normal map (cached once per BodyType).
     */
    private static Texture2D getOrBuildEnhancedSkinNormal(BodyType bodyType) {
        return SHARED_SKIN_NORMAL_CACHE.computeIfAbsent(bodyType, type -> {
            String normalPath = (type == BodyType.FEMALE)
                    ? "Models/Characters/T_Superhero_Female_Normal.png"
                    : "Models/Characters/T_Superhero_Male_Normal.png";
            BufferedImage srcNorm = loadAndResizePng(normalPath, TEX_SIZE, TEX_SIZE, new Color(128, 128, 255));
            int[] pixels = new int[TEX_SIZE * TEX_SIZE];
            srcNorm.getRGB(0, 0, TEX_SIZE, TEX_SIZE, pixels, 0, TEX_SIZE);

            // Whiteout-style tangent-space blend of fine organic skin pores / micro-texture
            for (int y = 0; y < TEX_SIZE; y++) {
                int row = y * TEX_SIZE;
                for (int x = 0; x < TEX_SIZE; x++) {
                    int argb = pixels[row + x];
                    float nx = (((argb >> 16) & 0xFF) / 255f) * 2f - 1f;
                    float ny = (((argb >> 8) & 0xFF) / 255f) * 2f - 1f;
                    float nz = Math.max(0.05f, ((argb & 0xFF) / 255f) * 2f - 1f);

                    // Multi-octave deterministic fine skin micro-pore gradient (subtle, natural, zero noise!)
                    float hL = skinPoreHeight(x - 1, y);
                    float hR = skinPoreHeight(x + 1, y);
                    float hU = skinPoreHeight(x, y - 1);
                    float hD = skinPoreHeight(x, y + 1);
                    float pnx = (hL - hR) * 0.085f;
                    float pny = (hD - hU) * 0.085f;

                    float bx = nx + pnx;
                    float by = ny + pny;
                    float bz = nz;
                    float invLen = 1f / (float) Math.sqrt(bx * bx + by * by + bz * bz);
                    int r = clampByte(Math.round((bx * invLen * 0.5f + 0.5f) * 255f));
                    int g = clampByte(Math.round((by * invLen * 0.5f + 0.5f) * 255f));
                    int b = clampByte(Math.round((bz * invLen * 0.5f + 0.5f) * 255f));
                    pixels[row + x] = (0xFF << 24) | (r << 16) | (g << 8) | b;
                }
            }
            return pixelsToJmeTexture(pixels, TEX_SIZE, TEX_SIZE, ColorSpace.Linear);
        });
    }

    private static float skinPoreHeight(int x, int y) {
        int h = (x * 374761393) ^ (y * 668265263);
        h = (h ^ (h >>> 13)) * 1274126177;
        float fine = ((h ^ (h >>> 16)) & 0xFF) / 255f;
        float cell = FastMath.sin(x * 0.85f + y * 0.35f) * FastMath.cos(y * 0.92f - x * 0.28f) * 0.5f + 0.5f;
        return fine * 0.65f + cell * 0.35f;
    }

    private static String resolveBaseSkinPath(BodyType bodyType, SkinTone skinTone) {
        if (bodyType == BodyType.FEMALE) {
            return (skinTone == SkinTone.DARK)
                    ? "Models/Characters/T_Superhero_Female_Dark_BaseColor.png"
                    : "Models/Characters/T_Superhero_Female_Light_BaseColor.png";
        }
        return (skinTone == SkinTone.DARK)
                ? "Models/Characters/T_Superhero_Male_Dark.png"
                : "Models/Characters/T_Superhero_Male_Ligh.png";
    }

    private static void applyNaturalSkinCalibration(int[] basePixels,
                                                    int[] srcRoughPixels,
                                                    int[] outMrPixels,
                                                    SkinTone skinTone) {
        float rMul, gMul, bMul;
        float brightnessLift;
        float sssWarmth;
        switch (skinTone) {
            case FAIR -> { rMul = 1.13f; gMul = 1.10f; bMul = 1.10f; brightnessLift = 13f; sssWarmth = 0.085f; }
            case LIGHT -> { rMul = 1.08f; gMul = 1.05f; bMul = 1.03f; brightnessLift = 7f; sssWarmth = 0.078f; }
            case TAN -> { rMul = 1.01f; gMul = 0.95f; bMul = 0.89f; brightnessLift = 2f; sssWarmth = 0.068f; }
            case MEDIUM -> { rMul = 0.98f; gMul = 0.93f; bMul = 0.88f; brightnessLift = 0f; sssWarmth = 0.065f; }
            case OLIVE -> { rMul = 0.95f; gMul = 0.92f; bMul = 0.84f; brightnessLift = 0f; sssWarmth = 0.055f; }
            case DARK -> { rMul = 1.06f; gMul = 1.00f; bMul = 0.96f; brightnessLift = 6f; sssWarmth = 0.048f; }
            default -> { rMul = 1.0f; gMul = 1.0f; bMul = 1.0f; brightnessLift = 0f; sssWarmth = 0.06f; }
        }

        for (int y = 0; y < TEX_SIZE; y++) {
            int row = y * TEX_SIZE;
            for (int x = 0; x < TEX_SIZE; x++) {
                int idx = row + x;
                int argb = basePixels[idx];
                float sr = ((argb >> 16) & 0xFF);
                float sg = ((argb >> 8) & 0xFF);
                float sb = (argb & 0xFF);

                float r = sr * rMul + brightnessLift;
                float g = sg * gMul + brightnessLift;
                float b = sb * bMul + brightnessLift;

                // Subtle organic hemoglobin subsurface scattering bleed in mid-shadow skin valleys
                float srcLuma = (0.299f * sr + 0.587f * sg + 0.114f * sb) / 255f;
                float midShadow = FastMath.clamp(1.0f - Math.abs(srcLuma - 0.45f) * 2.4f, 0f, 1f);
                // Ultra-fine epidermal micro-tone mottling breaks up smooth plastic uniformity
                float pore = (skinPoreHeight(x, y) - 0.5f);
                r += midShadow * (255f * sssWarmth) + pore * 4.5f;
                g += midShadow * (255f * sssWarmth * 0.28f) + pore * 3.2f;
                b -= midShadow * (255f * sssWarmth * 0.16f) - pore * 2.4f;

                int cr = clampByte(Math.round(r));
                int cg = clampByte(Math.round(g));
                int cb = clampByte(Math.round(b));
                basePixels[idx] = (0xFF << 24) | (cr << 16) | (cg << 8) | cb;

                // Calibrated human skin roughness [0.46 .. 0.68] with fine micro-pore roughness breakup
                // (never shiny plastic, soft realistic satin highlights on muscles & cheekbones)
                int rawRough = (srcRoughPixels[idx] >> 8) & 0xFF;
                float rough = (122f + (rawRough / 255f) * 52f + pore * 14f);
                int roughByte = clampByte(Math.round(rough));

                // Subtle anatomical cavity AO packed in Red channel (defines musculature & face creases naturally)
                float ao = FastMath.clamp(0.74f + srcLuma * 0.36f, 0.72f, 1.0f);
                int aoByte = clampByte(Math.round(ao * 255f));
                outMrPixels[idx] = (0xFF << 24) | (aoByte << 16) | (roughByte << 8); // B=0 (dielectric)
            }
        }
    }

    private static void enhanceAnatomyAndPaintUnderlining(int[] basePixels,
                                                          int[] mrPixels,
                                                          Mesh mesh,
                                                          BodyType bodyType,
                                                          SkinTone skinTone) {
        VertexBuffer posBuf = mesh.getBuffer(VertexBuffer.Type.Position);
        VertexBuffer uvBuf = mesh.getBuffer(VertexBuffer.Type.TexCoord);
        IndexBuffer idxBuf = mesh.getIndexBuffer();
        if (posBuf == null || uvBuf == null || idxBuf == null) {
            return;
        }

        FloatBuffer pos = (FloatBuffer) posBuf.getDataReadOnly();
        FloatBuffer uv = (FloatBuffer) uvBuf.getDataReadOnly();
        boolean[] touched = new boolean[TEX_SIZE * TEX_SIZE];

        // Measure exact crown height so facial anatomical regions stay millimeter-exact on Male & Female!
        float headTopY = 0f;
        int vCount = mesh.getVertexCount();
        for (int i = 0; i < vCount; i++) {
            float vy = pos.get(i * 3 + 1);
            if (vy > headTopY) {
                headTopY = vy;
            }
        }
        boolean isFemale = (bodyType == BodyType.FEMALE);
        float collarY = isFemale ? 1.30f : 1.36f;
        // Exact anatomical vertical coordinates calibrated to Quaternius head geometry
        // Female: headTop ~1.76, eyes ~1.660, noseTip ~1.618, lips ~1.580
        // Male:   headTop ~1.84, eyes ~1.728, noseTip ~1.684, lips ~1.644
        float eyeY = isFemale ? 1.660f : (headTopY - 0.112f);
        float cheekY = eyeY - 0.036f;
        float noseY = eyeY - 0.040f;
        float lipY = eyeY - 0.080f;
        float chinY = eyeY - 0.120f;

        ColorRGBA darkLining = new ColorRGBA(0.10f, 0.11f, 0.13f, 1f);
        boolean darkSkin = (skinTone == SkinTone.DARK);

        int triCount = idxBuf.size() / 3;
        for (int t = 0; t < triCount; t++) {
            int i0 = idxBuf.get(t * 3);
            int i1 = idxBuf.get(t * 3 + 1);
            int i2 = idxBuf.get(t * 3 + 2);

            float x0 = pos.get(i0 * 3), y0 = pos.get(i0 * 3 + 1), z0 = pos.get(i0 * 3 + 2);
            float x1 = pos.get(i1 * 3), y1 = pos.get(i1 * 3 + 1), z1 = pos.get(i1 * 3 + 2);
            float x2 = pos.get(i2 * 3), y2 = pos.get(i2 * 3 + 1), z2 = pos.get(i2 * 3 + 2);

            // Fast skip if triangle is neither face/head nor foot/core lining
            float maxY = Math.max(y0, Math.max(y1, y2));
            float minY = Math.min(y0, Math.min(y1, y2));
            boolean isHeadTri = maxY > (chinY - 0.03f);
            boolean isFootTri = minY < 0.105f;
            boolean isCoreTri = maxY >= 0.52f && minY <= collarY + 0.02f;
            if (!isHeadTri && !isFootTri && !isCoreTri) {
                continue;
            }

            float fx0 = toTexFloat(uv.get(i0 * 2));
            float fy0 = toTexFloat(uv.get(i0 * 2 + 1));
            float fx1 = toTexFloat(uv.get(i1 * 2));
            float fy1 = toTexFloat(uv.get(i1 * 2 + 1));
            float fx2 = toTexFloat(uv.get(i2 * 2));
            float fy2 = toTexFloat(uv.get(i2 * 2 + 1));

            float denom = (fy1 - fy2) * (fx0 - fx2) + (fx2 - fx1) * (fy0 - fy2);
            if (Math.abs(denom) < 1e-5f) {
                continue;
            }

            int minPx = Math.max(0, (int) Math.floor(Math.min(fx0, Math.min(fx1, fx2))) - 1);
            int maxPx = Math.min(TEX_SIZE - 1, (int) Math.ceil(Math.max(fx0, Math.max(fx1, fx2))) + 1);
            int minPy = Math.max(0, (int) Math.floor(Math.min(fy0, Math.min(fy1, fy2))) - 1);
            int maxPy = Math.min(TEX_SIZE - 1, (int) Math.ceil(Math.max(fy0, Math.max(fy1, fy2))) + 1);

            for (int py = minPy; py <= maxPy; py++) {
                int row = py * TEX_SIZE;
                for (int px = minPx; px <= maxPx; px++) {
                    float w0 = ((fy1 - fy2) * (px - fx2) + (fx2 - fx1) * (py - fy2)) / denom;
                    float w1 = ((fy2 - fy0) * (px - fx2) + (fx0 - fx2) * (py - fy2)) / denom;
                    float w2 = 1.0f - w0 - w1;
                    if (w0 < -0.03f || w1 < -0.03f || w2 < -0.03f) {
                        continue;
                    }
                    float cw0 = Math.max(0f, w0), cw1 = Math.max(0f, w1), cw2 = Math.max(0f, w2);
                    float sum = cw0 + cw1 + cw2;
                    if (sum < 1e-6f) {
                        continue;
                    }
                    cw0 /= sum; cw1 /= sum; cw2 /= sum;

                    float x = cw0 * x0 + cw1 * x1 + cw2 * x2;
                    float y = cw0 * y0 + cw1 * y1 + cw2 * y2;
                    float z = cw0 * z0 + cw1 * z1 + cw2 * z2;
                    float ax = Math.abs(x);
                    int idx = row + px;

                    // 1. Dark athletic under-lining on feet (inside 3D sneakers) & covered pelvic core
                    boolean coveredFoot = (y < 0.098f);
                    boolean coveredCore = (y >= 0.54f && y <= collarY && ax < 0.165f);
                    if (coveredFoot || coveredCore) {
                        touched[idx] = true;
                        int argb = basePixels[idx];
                        float luma = (0.2126f * ((argb >> 16) & 0xFF)
                                + 0.7152f * ((argb >> 8) & 0xFF)
                                + 0.0722f * (argb & 0xFF)) / 255f;
                        float shade = 0.65f + 0.25f * luma;
                        int r = clampByte(Math.round(darkLining.r * 255f * shade));
                        int g = clampByte(Math.round(darkLining.g * 255f * shade));
                        int b = clampByte(Math.round(darkLining.b * 255f * shade));
                        basePixels[idx] = (0xFF << 24) | (r << 16) | (g << 8) | b;
                        mrPixels[idx] = (0xFF << 24) | (210 << 16) | (222 << 8);
                        continue;
                    }

                    // 2. Subtle lifelike facial skin shading & regional micro-roughness (front of face only!)
                    if (isHeadTri && z > 0.032f && y >= chinY && y <= headTopY) {
                        int argb = basePixels[idx];
                        float r = (argb >> 16) & 0xFF;
                        float g = (argb >> 8) & 0xFF;
                        float b = argb & 0xFF;
                        int mr = mrPixels[idx];
                        float ao = ((mr >> 16) & 0xFF) / 255f;
                        float rough = ((mr >> 8) & 0xFF) / 255f;
                        boolean modified = false;

                        // Natural subtle lip vitality + hydrated soft sheen
                        if (z > 0.068f && ax < 0.029f && Math.abs(y - lipY) < 0.014f) {
                            float lx = ax / 0.029f;
                            float ly = (y - lipY) / 0.013f;
                            float lipMask = FastMath.clamp(1.0f - (lx * lx * 0.9f + ly * ly * 1.1f), 0f, 1f);
                            if (lipMask > 0.02f) {
                                float lipStrength = (isFemale ? 0.34f : 0.16f) * lipMask;
                                float targetR = darkSkin ? 128f : (isFemale ? 186f : 172f);
                                float targetG = darkSkin ? 76f : (isFemale ? 104f : 108f);
                                float targetB = darkSkin ? 74f : (isFemale ? 98f : 98f);
                                r = FastMath.interpolateLinear(lipStrength, r, targetR);
                                g = FastMath.interpolateLinear(lipStrength, g, targetG);
                                b = FastMath.interpolateLinear(lipStrength, b, targetB);
                                // Subtle lip parting crease line
                                float crease = FastMath.clamp(1.0f - Math.abs(y - lipY) / 0.0022f, 0f, 1f) * (1f - lx * lx);
                                ao *= (1.0f - crease * 0.28f);
                                rough = FastMath.interpolateLinear(lipMask * 0.7f, rough, isFemale ? 0.36f : 0.44f);
                                modified = true;
                            }
                        }

                        // Delicate upper eyelid lash-line depth & eye-socket AO (makes eyes pop naturally!)
                        if (z > 0.056f && ax >= 0.014f && ax <= 0.054f && Math.abs(y - eyeY) < 0.018f) {
                            float ex = (ax - 0.033f) / 0.020f;
                            float ey = (y - (eyeY + 0.004f)) / 0.012f;
                            float socket = FastMath.clamp(1.0f - (ex * ex + ey * ey), 0f, 1f);
                            if (socket > 0.05f) {
                                float lashDark = socket * (isFemale ? 0.22f : 0.14f);
                                r *= (1.0f - lashDark * 0.65f);
                                g *= (1.0f - lashDark * 0.75f);
                                b *= (1.0f - lashDark * 0.78f);
                                ao *= (1.0f - socket * 0.24f);
                                modified = true;
                            }
                        }

                        // Natural subtle warm cheekbone & nose-tip capillary vitality
                        if (z > 0.048f && ax >= 0.020f && ax <= 0.072f && Math.abs(y - cheekY) < 0.032f) {
                            float cx = (ax - 0.046f) / 0.028f;
                            float cy = (y - cheekY) / 0.028f;
                            float blush = FastMath.clamp(1.0f - (cx * cx + cy * cy), 0f, 1f);
                            if (blush > 0.04f) {
                                float bStr = (isFemale ? 0.11f : 0.055f) * blush;
                                r = Math.min(255f, r + 24f * bStr);
                                g = Math.max(0f, g - 8f * bStr);
                                b = Math.max(0f, b - 10f * bStr);
                                rough = FastMath.interpolateLinear(blush * 0.35f, rough, 0.48f);
                                modified = true;
                            }
                        }

                        // Subtle natural sebum sheen on nose bridge & forehead T-zone (breaks flat matte mask!)
                        if (z > 0.068f && ax < 0.028f && y > noseY - 0.012f && y < eyeY + 0.045f) {
                            float tz = FastMath.clamp(1.0f - ax / 0.028f, 0f, 1f);
                            rough = FastMath.interpolateLinear(tz * 0.42f, rough, 0.44f);
                            modified = true;
                        }

                        // Subtle nostril & under-nose natural contact shadow AO
                        if (z > 0.065f && ax < 0.018f && y > lipY + 0.014f && y < noseY - 0.004f) {
                            float nw = FastMath.clamp(1.0f - ax / 0.018f, 0f, 1f);
                            ao *= (1.0f - nw * 0.24f);
                            modified = true;
                        }

                        if (modified) {
                            basePixels[idx] = (0xFF << 24)
                                    | (clampByte(Math.round(r)) << 16)
                                    | (clampByte(Math.round(g)) << 8)
                                    | clampByte(Math.round(b));
                            mrPixels[idx] = (0xFF << 24)
                                    | (clampByte(Math.round(ao * 255f)) << 16)
                                    | (clampByte(Math.round(rough * 255f)) << 8);
                        }
                    }
                }
            }
        }

        dilateUnderliningSeams(basePixels, mrPixels, touched, 2);
    }

    private static float toTexFloat(float u) {
        float wrapped = u - (float) Math.floor(u);
        return Math.max(0f, Math.min(TEX_SIZE - 1f, wrapped * (TEX_SIZE - 1f)));
    }

    private static void dilateUnderliningSeams(int[] basePixels, int[] mrPixels, boolean[] touched, int passes) {
        boolean[] current = touched.clone();
        for (int pass = 0; pass < passes; pass++) {
            boolean[] next = current.clone();
            int[] baseCopy = basePixels.clone();
            int[] mrCopy = mrPixels.clone();
            for (int y = 1; y < TEX_SIZE - 1; y++) {
                int row = y * TEX_SIZE;
                for (int x = 1; x < TEX_SIZE - 1; x++) {
                    int idx = row + x;
                    if (current[idx]) {
                        continue;
                    }
                    int nIdx = -1;
                    if (current[idx - 1]) nIdx = idx - 1;
                    else if (current[idx + 1]) nIdx = idx + 1;
                    else if (current[idx - TEX_SIZE]) nIdx = idx - TEX_SIZE;
                    else if (current[idx + TEX_SIZE]) nIdx = idx + TEX_SIZE;
                    if (nIdx >= 0) {
                        basePixels[idx] = baseCopy[nIdx];
                        mrPixels[idx] = mrCopy[nIdx];
                        next[idx] = true;
                    }
                }
            }
            current = next;
        }
    }

    private static BufferedImage loadAndResizePng(String resourcePath, int w, int h, Color fallbackColor) {
        try (InputStream in = GymClothingTextureBaker.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in != null) {
                BufferedImage src = ImageIO.read(in);
                if (src != null) {
                    if (src.getWidth() == w && src.getHeight() == h) {
                        return src;
                    }
                    BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = dst.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    g.drawImage(src, 0, 0, w, h, null);
                    g.dispose();
                    return dst;
                }
            }
        } catch (IOException ignored) {
        }
        BufferedImage fallback = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = fallback.createGraphics();
        g.setColor(fallbackColor);
        g.fillRect(0, 0, w, h);
        g.dispose();
        return fallback;
    }

    private static Texture2D pixelsToJmeTexture(int[] pixels, int w, int h, ColorSpace colorSpace) {
        ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
        // GltfLoader uses flipY=false (v=0 at top of PNG)
        for (int i = 0; i < w * h; i++) {
            int argb = pixels[i];
            buf.put((byte) ((argb >> 16) & 0xFF));
            buf.put((byte) ((argb >> 8) & 0xFF));
            buf.put((byte) (argb & 0xFF));
            buf.put((byte) ((argb >> 24) & 0xFF));
        }
        buf.flip();
        Image jmeImg = new Image(Image.Format.RGBA8, w, h, buf, null, colorSpace);
        MipMapGenerator.generateMipMaps(jmeImg);
        Texture2D tex = new Texture2D(jmeImg);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(GymTextureGenerator.getDefaultAnisotropy());
        return tex;
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
