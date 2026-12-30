package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.LowerGarment;
import com.irontitan.jme.character.CharacterAppearance.SkinTone;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.mesh.IndexBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/**
 * Calibrates natural, physically plausible human skin BaseColor and Roughness maps
 * from the Quaternius character textures, and paints dark under-lining onto regions
 * covered by 3D skinned garments and 3D sneakers so bare skin never flashes through seams.
 */
public final class GymClothingTextureBaker {

    private static final int TEX_SIZE = 512;

    public static final class BakedTextures {
        public final Texture2D baseColorMap;
        public final Texture2D roughnessMap;

        public BakedTextures(Texture2D baseColorMap, Texture2D roughnessMap) {
            this.baseColorMap = baseColorMap;
            this.roughnessMap = roughnessMap;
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
        BufferedImage roughImg = new BufferedImage(TEX_SIZE, TEX_SIZE, BufferedImage.TYPE_INT_ARGB);

        // 1. Calibrate natural human skin tone and authentic skin roughness (no plastic glare, no muddy orange)
        applyNaturalSkinCalibration(baseImg, srcRough, roughImg, skinTone);

        // 2. Paint neutral charcoal athletic under-lining on feet/pelvis so no bare underwear or toes ever show
        if (bodyMesh != null) {
            paintUnderGarmentLining(baseImg, roughImg, bodyMesh, bodyType);
        }

        Texture2D baseTex = toJmeTexture(baseImg, ColorSpace.sRGB);
        Texture2D roughTex = toJmeTexture(roughImg, ColorSpace.Linear);
        return new BakedTextures(baseTex, roughTex);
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

    private static void applyNaturalSkinCalibration(BufferedImage baseImg,
                                                    BufferedImage srcRough,
                                                    BufferedImage outRough,
                                                    SkinTone skinTone) {
        // Quaternius *_Light textures already have medium-warm base albedo; calibrate gently per tone
        float rMul, gMul, bMul;
        float brightnessLift;
        switch (skinTone) {
            case FAIR -> { rMul = 1.12f; gMul = 1.12f; bMul = 1.14f; brightnessLift = 14f; }
            case LIGHT -> { rMul = 1.08f; gMul = 1.07f; bMul = 1.06f; brightnessLift = 8f; }
            case TAN -> { rMul = 1.00f; gMul = 0.96f; bMul = 0.91f; brightnessLift = 2f; }
            case MEDIUM -> { rMul = 0.97f; gMul = 0.93f; bMul = 0.89f; brightnessLift = 0f; }
            case OLIVE -> { rMul = 0.94f; gMul = 0.92f; bMul = 0.85f; brightnessLift = 0f; }
            case DARK -> { rMul = 1.05f; gMul = 1.01f; bMul = 0.98f; brightnessLift = 6f; }
            default -> { rMul = 1.0f; gMul = 1.0f; bMul = 1.0f; brightnessLift = 0f; }
        }

        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int argb = baseImg.getRGB(x, y);
                int r = clampByte((int) (((argb >> 16) & 0xFF) * rMul + brightnessLift));
                int g = clampByte((int) (((argb >> 8) & 0xFF) * gMul + brightnessLift));
                int b = clampByte((int) ((argb & 0xFF) * bMul + brightnessLift));
                baseImg.setRGB(x, y, (0xFF << 24) | (r << 16) | (g << 8) | b);

                // Blend authentic Quaternius roughness map into realistic human skin range [0.46 .. 0.68]
                int rawRough = (srcRough.getRGB(x, y) >> 8) & 0xFF;
                int skinRough = clampByte((int) (118 + (rawRough / 255f) * 56));
                outRough.setRGB(x, y, (0xFF << 24) | (skinRough << 16) | (skinRough << 8) | skinRough);
            }
        }
    }

    private static void paintUnderGarmentLining(BufferedImage baseImg, BufferedImage roughImg,
                                                Mesh mesh, BodyType bodyType) {
        VertexBuffer posBuf = mesh.getBuffer(VertexBuffer.Type.Position);
        VertexBuffer uvBuf = mesh.getBuffer(VertexBuffer.Type.TexCoord);
        IndexBuffer idxBuf = mesh.getIndexBuffer();
        if (posBuf == null || uvBuf == null || idxBuf == null) {
            return;
        }

        FloatBuffer pos = (FloatBuffer) posBuf.getDataReadOnly();
        FloatBuffer uv = (FloatBuffer) uvBuf.getDataReadOnly();
        float[] lumaGrid = snapshotLuminance(baseImg);
        boolean[] touched = new boolean[TEX_SIZE * TEX_SIZE];

        boolean isFemale = (bodyType == BodyType.FEMALE);
        float collarY = isFemale ? 1.30f : 1.36f;
        ColorRGBA darkLining = new ColorRGBA(0.11f, 0.12f, 0.14f, 1f);

        int triCount = idxBuf.size() / 3;
        for (int t = 0; t < triCount; t++) {
            int i0 = idxBuf.get(t * 3);
            int i1 = idxBuf.get(t * 3 + 1);
            int i2 = idxBuf.get(t * 3 + 2);

            float x0 = pos.get(i0 * 3), y0 = pos.get(i0 * 3 + 1), z0 = pos.get(i0 * 3 + 2);
            float x1 = pos.get(i1 * 3), y1 = pos.get(i1 * 3 + 1), z1 = pos.get(i1 * 3 + 2);
            float x2 = pos.get(i2 * 3), y2 = pos.get(i2 * 3 + 1), z2 = pos.get(i2 * 3 + 2);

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

            int minX = Math.max(0, (int) Math.floor(Math.min(fx0, Math.min(fx1, fx2))) - 1);
            int maxX = Math.min(TEX_SIZE - 1, (int) Math.ceil(Math.max(fx0, Math.max(fx1, fx2))) + 1);
            int minY = Math.max(0, (int) Math.floor(Math.min(fy0, Math.min(fy1, fy2))) - 1);
            int maxY = Math.min(TEX_SIZE - 1, (int) Math.ceil(Math.max(fy0, Math.max(fy1, fy2))) + 1);

            for (int py = minY; py <= maxY; py++) {
                for (int px = minX; px <= maxX; px++) {
                    float w0 = ((fy1 - fy2) * (px - fx2) + (fx2 - fx1) * (py - fy2)) / denom;
                    float w1 = ((fy2 - fy0) * (px - fx2) + (fx0 - fx2) * (py - fy2)) / denom;
                    float w2 = 1.0f - w0 - w1;
                    if (w0 < -0.04f || w1 < -0.04f || w2 < -0.04f) {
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

                    int idx = py * TEX_SIZE + px;
                    touched[idx] = true;

                    // Cover feet inside sneakers + core torso/pelvis under 3D garments with dark matte under-layer
                    boolean coveredFoot = (y < 0.098f);
                    boolean coveredCore = (y >= 0.54f && y <= collarY && Math.abs(x) < 0.165f);
                    if (coveredFoot || coveredCore) {
                        float shade = 0.65f + 0.25f * lumaGrid[idx];
                        int r = clampByte((int) (darkLining.r * 255f * shade));
                        int g = clampByte((int) (darkLining.g * 255f * shade));
                        int b = clampByte((int) (darkLining.b * 255f * shade));
                        baseImg.setRGB(px, py, (0xFF << 24) | (r << 16) | (g << 8) | b);
                        roughImg.setRGB(px, py, (0xFF << 24) | (218 << 16) | (218 << 8) | 218);
                    }
                }
            }
        }

        dilateUntouchedSeams(baseImg, roughImg, touched, 2);
    }

    private static float toTexFloat(float u) {
        float wrapped = u - (float) Math.floor(u);
        return Math.max(0f, Math.min(TEX_SIZE - 1f, wrapped * (TEX_SIZE - 1f)));
    }

    private static void dilateUntouchedSeams(BufferedImage baseImg, BufferedImage roughImg,
                                             boolean[] touched, int passes) {
        boolean[] current = touched.clone();
        int[] baseCopy = new int[TEX_SIZE * TEX_SIZE];
        int[] roughCopy = new int[TEX_SIZE * TEX_SIZE];

        for (int pass = 0; pass < passes; pass++) {
            boolean[] next = current.clone();
            for (int y = 0; y < TEX_SIZE; y++) {
                for (int x = 0; x < TEX_SIZE; x++) {
                    int idx = y * TEX_SIZE + x;
                    baseCopy[idx] = baseImg.getRGB(x, y);
                    roughCopy[idx] = roughImg.getRGB(x, y);
                }
            }
            for (int y = 1; y < TEX_SIZE - 1; y++) {
                for (int x = 1; x < TEX_SIZE - 1; x++) {
                    int idx = y * TEX_SIZE + x;
                    if (current[idx]) {
                        continue;
                    }
                    int[] neighbors = {idx - 1, idx + 1, idx - TEX_SIZE, idx + TEX_SIZE};
                    for (int nIdx : neighbors) {
                        if (current[nIdx]) {
                            baseImg.setRGB(x, y, baseCopy[nIdx]);
                            roughImg.setRGB(x, y, roughCopy[nIdx]);
                            next[idx] = true;
                            break;
                        }
                    }
                }
            }
            current = next;
        }
    }

    private static float[] snapshotLuminance(BufferedImage img) {
        float[] luma = new float[TEX_SIZE * TEX_SIZE];
        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int argb = img.getRGB(x, y);
                float r = ((argb >> 16) & 0xFF) / 255f;
                float g = ((argb >> 8) & 0xFF) / 255f;
                float b = (argb & 0xFF) / 255f;
                luma[y * TEX_SIZE + x] = 0.2126f * r + 0.7152f * g + 0.0722f * b;
            }
        }
        return luma;
    }

    private static BufferedImage loadAndResizePng(String resourcePath, int w, int h, Color fallbackColor) {
        try (InputStream in = GymClothingTextureBaker.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in != null) {
                BufferedImage src = ImageIO.read(in);
                if (src != null) {
                    BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = dst.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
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

    private static Texture2D toJmeTexture(BufferedImage img, ColorSpace colorSpace) {
        int w = img.getWidth();
        int h = img.getHeight();
        ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
        // GltfLoader uses flipY=false (v=0 at top of PNG)
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                buf.put((byte) ((argb >> 16) & 0xFF));
                buf.put((byte) ((argb >> 8) & 0xFF));
                buf.put((byte) (argb & 0xFF));
                buf.put((byte) ((argb >> 24) & 0xFF));
            }
        }
        buf.flip();
        Texture2D tex = new Texture2D(new Image(Image.Format.RGBA8, w, h, buf, null, colorSpace));
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(4);
        return tex;
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
