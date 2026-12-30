package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.OutfitStyle;
import com.irontitan.jme.character.CharacterAppearance.SkinTone;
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
 * Composites fitted Gymshark-style athletic clothing (tank tops, training tees,
 * compression shirts, shorts, joggers, leggings, gym shoes) and natural skin tones
 * directly onto the character's UV BaseColor and Roughness maps using 3D mesh coordinates.
 */
public final class GymClothingTextureBaker {

    private static final int TEX_SIZE = 1024;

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

    public static BakedTextures bakeCharacterTextures(Mesh bodyMesh,
                                                      BodyType bodyType,
                                                      SkinTone skinTone,
                                                      OutfitStyle outfitStyle,
                                                      ColorRGBA topColor,
                                                      ColorRGBA bottomColor,
                                                      ColorRGBA shoeColor) {
        String baseSkinPath = resolveBaseSkinPath(bodyType, skinTone);
        BufferedImage baseImg = loadAndResizePng(baseSkinPath, TEX_SIZE, TEX_SIZE);
        BufferedImage roughImg = new BufferedImage(TEX_SIZE, TEX_SIZE, BufferedImage.TYPE_INT_ARGB);

        // 1. Calibrate natural human skin tone and set base skin roughness (~0.58)
        applyNaturalSkinCalibration(baseImg, roughImg, bodyType, skinTone);

        if (bodyMesh != null && outfitStyle != null) {
            paintClothingFromMeshUV(baseImg, roughImg, bodyMesh, bodyType, outfitStyle, topColor, bottomColor, shoeColor);
        }

        Texture2D baseTex = toJmeTexture(baseImg, ColorSpace.sRGB);
        Texture2D roughTex = toJmeTexture(roughImg, ColorSpace.Linear);
        return new BakedTextures(baseTex, roughTex);
    }

    private static String resolveBaseSkinPath(BodyType bodyType, SkinTone skinTone) {
        if (bodyType == BodyType.FEMALE) {
            return (skinTone == SkinTone.DARK || skinTone == SkinTone.MEDIUM)
                    ? "Models/Characters/T_Superhero_Female_Dark_BaseColor.png"
                    : "Models/Characters/T_Superhero_Female_Light_BaseColor.png";
        }
        return (skinTone == SkinTone.DARK)
                ? "Models/Characters/T_Superhero_Male_Dark.png"
                : "Models/Characters/T_Superhero_Male_Ligh.png";
    }

    private static void applyNaturalSkinCalibration(BufferedImage baseImg, BufferedImage roughImg,
                                                    BodyType bodyType, SkinTone skinTone) {
        float rMul = 1.0f, gMul = 1.0f, bMul = 1.0f;
        switch (skinTone) {
            case LIGHT -> { rMul = 1.04f; gMul = 1.00f; bMul = 0.96f; }
            case TAN -> { rMul = 0.96f; gMul = 0.86f; bMul = 0.76f; }
            case MEDIUM -> { rMul = 0.86f; gMul = 0.75f; bMul = 0.65f; }
            case DARK -> { rMul = 0.95f; gMul = 0.90f; bMul = 0.86f; }
        }
        int skinRough = 148; // ~0.58 roughness: natural skin without plastic shine

        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int argb = baseImg.getRGB(x, y);
                int r = clampByte((int) (((argb >> 16) & 0xFF) * rMul));
                int g = clampByte((int) (((argb >> 8) & 0xFF) * gMul));
                int b = clampByte((int) ((argb & 0xFF) * bMul));
                baseImg.setRGB(x, y, (0xFF << 24) | (r << 16) | (g << 8) | b);
                roughImg.setRGB(x, y, (0xFF << 24) | (skinRough << 16) | (skinRough << 8) | skinRough);
            }
        }
    }

    private static void paintClothingFromMeshUV(BufferedImage baseImg, BufferedImage roughImg,
                                                Mesh mesh, BodyType bodyType, OutfitStyle style,
                                                ColorRGBA topColor, ColorRGBA bottomColor, ColorRGBA shoeColor) {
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

        float waistY = (bodyType == BodyType.FEMALE) ? 0.94f : 0.97f;
        float collarY = (bodyType == BodyType.FEMALE) ? 1.42f : 1.47f;
        float sleeveX = switch (style) {
            case TANK_SHORTS, TANK_JOGGERS, TANK_LEGGINGS -> 0.195f;
            case TSHIRT_SHORTS, TSHIRT_JOGGERS -> 0.45f;
            case COMPRESSION_JOGGERS, COMPRESSION_LEGGINGS -> 0.64f;
        };
        float bottomMinY = switch (style) {
            case TANK_SHORTS, TSHIRT_SHORTS -> 0.50f;
            case TANK_JOGGERS, COMPRESSION_JOGGERS, TSHIRT_JOGGERS, TANK_LEGGINGS, COMPRESSION_LEGGINGS -> 0.105f;
        };
        int topRough = (style == OutfitStyle.COMPRESSION_JOGGERS || style == OutfitStyle.COMPRESSION_LEGGINGS
                || style == OutfitStyle.TANK_SHORTS || style == OutfitStyle.TANK_JOGGERS
                || style == OutfitStyle.TANK_LEGGINGS) ? 165 : 210;
        int bottomRough = (style == OutfitStyle.TANK_LEGGINGS || style == OutfitStyle.COMPRESSION_LEGGINGS) ? 165 : 200;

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

                    float cw0 = Math.max(0f, w0);
                    float cw1 = Math.max(0f, w1);
                    float cw2 = Math.max(0f, w2);
                    float sum = cw0 + cw1 + cw2;
                    if (sum < 1e-6f) {
                        continue;
                    }
                    cw0 /= sum;
                    cw1 /= sum;
                    cw2 /= sum;

                    float x = cw0 * x0 + cw1 * x1 + cw2 * x2;
                    float y = cw0 * y0 + cw1 * y1 + cw2 * y2;
                    float z = cw0 * z0 + cw1 * z1 + cw2 * z2;

                    int idx = py * TEX_SIZE + px;
                    touched[idx] = true;

                    ColorRGBA chosenColor = null;
                    int chosenRough = 148;
                    float shadeMul = 1.0f;

                    if (y < 0.115f) {
                        if (y < 0.016f) {
                            chosenColor = new ColorRGBA(0.82f, 0.83f, 0.85f, 1f);
                            chosenRough = 195;
                        } else if (y >= 0.100f) {
                            chosenColor = new ColorRGBA(0.14f, 0.15f, 0.17f, 1f);
                            chosenRough = 165;
                        } else {
                            chosenColor = shoeColor;
                            chosenRough = 122;
                        }
                    } else if (y >= bottomMinY && y < waistY) {
                        chosenColor = bottomColor;
                        chosenRough = bottomRough;
                        if (y >= waistY - 0.030f) {
                            shadeMul = 0.78f;
                        } else if (y <= bottomMinY + 0.020f) {
                            shadeMul = 0.86f;
                        }
                    } else if (y >= waistY) {
                        float absX = Math.abs(x);
                        float neckWidth = 0.082f;
                        float neckLimitY;
                        if (absX < neckWidth) {
                            float tNeck = absX / neckWidth;
                            if (z > 0.01f) {
                                neckLimitY = (collarY - 0.055f) + 0.095f * (tNeck * tNeck);
                            } else {
                                neckLimitY = (collarY + 0.035f) + 0.045f * (tNeck * tNeck);
                            }
                        } else {
                            neckLimitY = collarY + 0.085f;
                        }
                        boolean inNeckHole = absX < neckWidth && y > neckLimitY;
                        boolean inShoulderCap = absX >= neckWidth && y <= collarY + 0.085f;
                        boolean inTorsoOrSleeve = (y <= collarY + 0.080f || inShoulderCap) && absX < sleeveX;

                        if (!inNeckHole && inTorsoOrSleeve) {
                            chosenColor = topColor;
                            chosenRough = topRough;
                            if (absX > sleeveX - 0.018f || (absX < neckWidth + 0.012f && y > neckLimitY - 0.014f)) {
                                shadeMul = 0.85f;
                            }
                        }
                    }

                    if (chosenColor != null) {
                        float luma = lumaGrid[idx];
                        float muscleShade = (0.74f + 0.32f * luma) * shadeMul;
                        int r = clampByte((int) (chosenColor.r * 255f * muscleShade));
                        int g = clampByte((int) (chosenColor.g * 255f * muscleShade));
                        int b = clampByte((int) (chosenColor.b * 255f * muscleShade));
                        baseImg.setRGB(px, py, (0xFF << 24) | (r << 16) | (g << 8) | b);
                        roughImg.setRGB(px, py, (0xFF << 24) | (chosenRough << 16) | (chosenRough << 8) | chosenRough);
                    }
                }
            }
        }

        dilateUntouchedSeams(baseImg, roughImg, touched, 3);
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
                    int[] neighbors = {
                            idx - 1, idx + 1, idx - TEX_SIZE, idx + TEX_SIZE
                    };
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

    private static int toTexX(float u) {
        float wrapped = u - (float) Math.floor(u);
        return Math.max(0, Math.min(TEX_SIZE - 1, Math.round(wrapped * (TEX_SIZE - 1))));
    }

    private static int toTexY(float v) {
        float wrapped = v - (float) Math.floor(v);
        return Math.max(0, Math.min(TEX_SIZE - 1, Math.round(wrapped * (TEX_SIZE - 1))));
    }

    private static BufferedImage loadAndResizePng(String resourcePath, int w, int h) {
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
        g.setColor(new Color(205, 160, 130));
        g.fillRect(0, 0, w, h);
        g.dispose();
        return fallback;
    }

    private static Texture2D toJmeTexture(BufferedImage img, ColorSpace colorSpace) {
        int w = img.getWidth();
        int h = img.getHeight();
        ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
        // GltfLoader uses flipY=false (v=0 at top of PNG), so write rows top-to-bottom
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
        return tex;
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
