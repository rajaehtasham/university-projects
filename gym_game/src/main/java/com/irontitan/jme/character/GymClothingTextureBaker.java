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
import java.awt.Polygon;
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

        Graphics2D gBase = baseImg.createGraphics();
        Graphics2D gRough = roughImg.createGraphics();
        gBase.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        gRough.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        float waistY = (bodyType == BodyType.FEMALE) ? 0.92f : 0.95f;
        float collarY = (bodyType == BodyType.FEMALE) ? 1.41f : 1.46f;
        float sleeveX = switch (style) {
            case TANK_SHORTS, TANK_JOGGERS, TANK_LEGGINGS -> 0.21f;
            case TSHIRT_SHORTS, TSHIRT_JOGGERS -> 0.36f;
            case COMPRESSION_JOGGERS, COMPRESSION_LEGGINGS -> 0.56f;
        };
        float bottomMinY = switch (style) {
            case TANK_SHORTS, TSHIRT_SHORTS -> 0.50f;
            case TANK_JOGGERS, COMPRESSION_JOGGERS, TSHIRT_JOGGERS, TANK_LEGGINGS, COMPRESSION_LEGGINGS -> 0.14f;
        };
        int topRough = (style == OutfitStyle.COMPRESSION_JOGGERS || style == OutfitStyle.COMPRESSION_LEGGINGS) ? 155 : 215;
        int bottomRough = (style == OutfitStyle.TANK_LEGGINGS || style == OutfitStyle.COMPRESSION_LEGGINGS) ? 165 : 205;

        int triCount = idxBuf.size() / 3;
        for (int t = 0; t < triCount; t++) {
            int i0 = idxBuf.get(t * 3);
            int i1 = idxBuf.get(t * 3 + 1);
            int i2 = idxBuf.get(t * 3 + 2);

            float cx = (pos.get(i0 * 3) + pos.get(i1 * 3) + pos.get(i2 * 3)) / 3f;
            float cy = (pos.get(i0 * 3 + 1) + pos.get(i1 * 3 + 1) + pos.get(i2 * 3 + 1)) / 3f;
            float cz = (pos.get(i0 * 3 + 2) + pos.get(i1 * 3 + 2) + pos.get(i2 * 3 + 2)) / 3f;

            ColorRGBA chosenColor = null;
            int chosenRough = 200;

            if (cy < 0.125f) {
                // Gym shoes (white sole at very bottom, shoe color on upper)
                chosenColor = (cy < 0.032f) ? new ColorRGBA(0.88f, 0.88f, 0.90f, 1f) : shoeColor;
                chosenRough = (cy < 0.032f) ? 180 : 115;
            } else if (cy >= bottomMinY && cy < waistY) {
                // Waistband accent
                boolean waistband = (cy >= waistY - 0.045f);
                boolean logoMark = (cz > 0.03f && cx >= 0.10f && cx <= 0.16f && cy >= 0.65f && cy <= 0.71f);
                if (waistband) {
                    chosenColor = bottomColor.mult(0.55f);
                } else if (logoMark) {
                    chosenColor = new ColorRGBA(0.90f, 0.92f, 0.94f, 1f);
                } else {
                    chosenColor = bottomColor;
                }
                chosenRough = bottomRough;
            } else if (cy >= waistY && cy <= collarY && Math.abs(cx) < sleeveX) {
                // Exclude neck opening
                boolean isNeck = (cy > collarY - 0.05f && Math.abs(cx) < 0.085f);
                if (!isNeck) {
                    boolean chestEmblem = (cz > 0.03f && cx >= 0.05f && cx <= 0.105f && cy >= 1.24f && cy <= 1.295f);
                    chosenColor = chestEmblem ? new ColorRGBA(0.92f, 0.94f, 0.96f, 1f) : topColor;
                    chosenRough = topRough;
                }
            }

            if (chosenColor == null) {
                continue;
            }

            int[] px = new int[3];
            int[] py = new int[3];
            px[0] = toTexX(uv.get(i0 * 2));
            py[0] = toTexY(uv.get(i0 * 2 + 1));
            px[1] = toTexX(uv.get(i1 * 2));
            py[1] = toTexY(uv.get(i1 * 2 + 1));
            px[2] = toTexX(uv.get(i2 * 2));
            py[2] = toTexY(uv.get(i2 * 2 + 1));

            // Modulate fabric color by underlying muscle/AO shading so anatomy stays crisp
            int avgX = Math.max(0, Math.min(TEX_SIZE - 1, (px[0] + px[1] + px[2]) / 3));
            int avgY = Math.max(0, Math.min(TEX_SIZE - 1, (py[0] + py[1] + py[2]) / 3));
            float muscleShade = 0.72f + 0.34f * lumaGrid[avgY * TEX_SIZE + avgX];

            int r = clampByte((int) (chosenColor.r * 255f * muscleShade));
            int g = clampByte((int) (chosenColor.g * 255f * muscleShade));
            int b = clampByte((int) (chosenColor.b * 255f * muscleShade));

            Polygon poly = new Polygon(px, py, 3);
            gBase.setColor(new Color(r, g, b));
            gBase.fillPolygon(poly);

            gRough.setColor(new Color(chosenRough, chosenRough, chosenRough));
            gRough.fillPolygon(poly);
        }

        gBase.dispose();
        gRough.dispose();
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
