package com.irontitan.jme;

import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import com.jme3.util.MipMapGenerator;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Random;

/**
 * Generates high-resolution mipmapped PBR floor/wall textures and sharp Java2D
 * motivational murals & poster headers with anisotropic filtering for crisp distance readability.
 */
public final class GymTextureGenerator {

    private static int defaultAnisotropy = 8;

    private GymTextureGenerator() {
    }

    public static void setDefaultAnisotropy(int anisotropy) {
        defaultAnisotropy = Math.max(1, anisotropy);
    }

    public static Texture2D createRubberMatTexture() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(44, 47, 53));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(101);
        for (int i = 0; i < 14000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 34 + rng.nextInt(32);
            boolean fleck = (i % 19 == 0);
            g.setColor(fleck ? new Color(72, 76, 84) : new Color(v, v + 1, v + 3));
            g.fillRect(x, y, fleck ? 2 : 1, fleck ? 2 : 1);
        }
        // Subtle 2x2 rubber mat seams
        g.setColor(new Color(26, 28, 32));
        g.setStroke(new BasicStroke(3f));
        g.drawRect(0, 0, size - 1, size - 1);
        g.drawLine(size / 2, 0, size / 2, size);
        g.drawLine(0, size / 2, size, size / 2);
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createInterlockingTileTexture() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();

        int tile = 128;
        Random rng = new Random(303);
        for (int ty = 0; ty < size; ty += tile) {
            for (int tx = 0; tx < size; tx += tile) {
                int delta = rng.nextInt(9) - 4;
                int base = 48 + delta;
                g.setColor(new Color(base, base + 3, base + 7));
                g.fillRect(tx, ty, tile, tile);

                // Micro rubber grain per tile
                for (int i = 0; i < 700; i++) {
                    int gx = tx + rng.nextInt(tile);
                    int gy = ty + rng.nextInt(tile);
                    int gv = base - 8 + rng.nextInt(18);
                    g.setColor(new Color(gv, gv + 2, gv + 5));
                    g.fillRect(gx, gy, 2, 2);
                }

                // Clean beveled seam
                g.setColor(new Color(28, 30, 35));
                g.setStroke(new BasicStroke(2.5f));
                g.drawRect(tx + 1, ty + 1, tile - 2, tile - 2);
                g.setColor(new Color(68, 72, 80, 90));
                g.setStroke(new BasicStroke(1f));
                g.drawRect(tx + 3, ty + 3, tile - 6, tile - 6);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createFloorTileNormalMap() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        // Neutral flat normal (128, 128, 255)
        g.setColor(new Color(128, 128, 255));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(404);
        for (int i = 0; i < 12000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int nx = 122 + rng.nextInt(13);
            int ny = 122 + rng.nextInt(13);
            g.setColor(new Color(nx, ny, 250));
            g.fillRect(x, y, 2, 2);
        }
        // Subtle bevel normals along 128px tile boundaries
        int tile = 128;
        for (int k = 0; k < size; k += tile) {
            g.setColor(new Color(108, 128, 245));
            g.fillRect(k, 0, 2, size);
            g.setColor(new Color(148, 128, 245));
            g.fillRect(k + tile - 2, 0, 2, size);
            g.setColor(new Color(128, 108, 245));
            g.fillRect(0, k, size, 2);
            g.setColor(new Color(128, 148, 245));
            g.fillRect(0, k + tile - 2, size, 2);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.Linear);
    }

    public static Texture2D createWallPlasterTexture() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(220, 224, 230));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(505);
        for (int i = 0; i < 16000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 205 + rng.nextInt(32);
            g.setColor(new Color(v, v + 2, v + 5));
            g.fillRect(x, y, 2, 2);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createWoodFloorTexture() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(152, 106, 68));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(202);
        int plankH = 64;
        for (int row = 0; row < size / plankH; row++) {
            int y = row * plankH;
            int shade = rng.nextInt(22) - 11;
            g.setColor(new Color(152 + shade, 106 + shade / 2, 68 + shade / 3));
            g.fillRect(0, y, size, plankH);

            g.setColor(new Color(110, 72, 42, 65));
            for (int s = 0; s < 10; s++) {
                int gy = y + 5 + rng.nextInt(plankH - 10);
                g.drawLine(0, gy, size, gy);
            }
            g.setColor(new Color(74, 48, 28));
            g.setStroke(new BasicStroke(2f));
            g.drawLine(0, y, size, y);
            int jointX = (row % 2 == 0) ? size / 2 : size / 4;
            g.drawLine(jointX, y, jointX, y + plankH);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createCardioTileTexture() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(52, 76, 90));
        g.fillRect(0, 0, size, size);

        int tile = 128;
        for (int y = 0; y < size; y += tile) {
            for (int x = 0; x < size; x += tile) {
                boolean alt = ((x / tile + y / tile) % 2) == 0;
                g.setColor(alt ? new Color(56, 84, 98) : new Color(46, 70, 84));
                g.fillRect(x + 3, y + 3, tile - 6, tile - 6);
                g.setColor(new Color(88, 130, 150, 85));
                g.setStroke(new BasicStroke(2f));
                g.drawRect(x + 4, y + 4, tile - 8, tile - 8);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createRingMatTexture() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(44, 82, 152));
        g.fillRect(0, 0, size, size);

        g.setColor(new Color(56, 98, 174, 85));
        for (int i = 0; i < size; i += 8) {
            g.drawLine(i, 0, i, size);
            g.drawLine(0, i, size, i);
        }
        g.setColor(new Color(225, 68, 56, 200));
        g.setStroke(new BasicStroke(12f));
        g.drawOval(96, 96, size - 192, size - 192);
        g.dispose();
        return toClampTexture(img);
    }

    public static Texture2D createLogoMuralTexture() {
        int w = 2048;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        GradientPaint bg = new GradientPaint(0, 0, new Color(24, 26, 32), w, h, new Color(56, 26, 20));
        g.setPaint(bg);
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(235, 98, 36));
        g.setStroke(new BasicStroke(14f));
        g.drawRect(18, 18, w - 36, h - 36);

        g.setFont(new Font("Impact", Font.BOLD, 192));
        drawCenteredText(g, "IRON TITAN GYM", w, 278, new Color(255, 244, 232), new Color(16, 10, 8));

        g.setFont(new Font("SansSerif", Font.BOLD, 56));
        drawCenteredText(g, "STRENGTH  •  DISCIPLINE  •  POWER", w, 404, new Color(245, 152, 68), Color.BLACK);
        g.dispose();
        return toClampTexture(img);
    }

    public static Texture2D createQuoteMuralTexture(String quote, Color accentA, Color accentB) {
        int w = 2048;
        int h = 640;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        GradientPaint bg = new GradientPaint(0, 0, new Color(20, 22, 28), w, h, accentA.darker());
        g.setPaint(bg);
        g.fillRect(0, 0, w, h);

        g.setColor(accentB);
        g.setStroke(new BasicStroke(18f));
        g.drawRect(20, 20, w - 40, h - 40);

        String upper = quote.toUpperCase();
        String[] lines = splitTwoLines(upper, 20);
        if (lines.length == 1) {
            g.setFont(new Font("Impact", Font.BOLD, 164));
            drawCenteredText(g, lines[0], w, 384, new Color(250, 250, 246), new Color(0, 0, 0, 235));
        } else {
            g.setFont(new Font("Impact", Font.BOLD, 132));
            drawCenteredText(g, lines[0], w, 276, new Color(250, 250, 246), new Color(0, 0, 0, 235));
            drawCenteredText(g, lines[1], w, 464, new Color(255, 214, 102), new Color(0, 0, 0, 235));
        }
        g.dispose();
        return toClampTexture(img);
    }

    public static Texture2D createPosterHeaderTexture(String personality, String quote, Color accent) {
        int w = 2048;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        g.setPaint(new GradientPaint(0, 0, new Color(14, 16, 20), w, h, new Color(28, 24, 26)));
        g.fillRect(0, 0, w, h);

        g.setColor(accent);
        g.setStroke(new BasicStroke(18f));
        g.drawRect(14, 14, w - 28, h - 28);

        Font nameFont = new Font("SansSerif", Font.BOLD, 96);
        drawOutlinedCenteredText(g, nameFont, personality.toUpperCase(), w, 154,
                accent.brighter(), Color.BLACK, 8f);

        int quoteSize = quote.length() > 20 ? 132 : 168;
        Font quoteFont = new Font("Impact", Font.BOLD, quoteSize);
        drawOutlinedCenteredText(g, quoteFont, quote.toUpperCase(), w, 402,
                new Color(255, 232, 122), Color.BLACK, 12f);

        g.dispose();
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    public static BufferedImage loadPosterBufferedImage(String resourcePath) {
        try (InputStream in = GymTextureGenerator.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in != null) {
                return ImageIO.read(in);
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    public static Texture2D toPosterTexture(BufferedImage img) {
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    private static String[] splitTwoLines(String text, int maxFirstLine) {
        if (text.length() <= maxFirstLine) {
            return new String[]{text};
        }
        int mid = text.length() / 2;
        int bestSplit = -1;
        int bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == ' ' && Math.abs(i - mid) < bestDist) {
                bestDist = Math.abs(i - mid);
                bestSplit = i;
            }
        }
        if (bestSplit > 0) {
            return new String[]{text.substring(0, bestSplit), text.substring(bestSplit + 1)};
        }
        return new String[]{text};
    }

    private static Graphics2D prepareGraphics(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    private static void drawCenteredText(Graphics2D g, String text, int width, int y, Color fg, Color shadow) {
        FontMetrics fm = g.getFontMetrics();
        int x = (width - fm.stringWidth(text)) / 2;
        g.setColor(shadow);
        g.drawString(text, x + 5, y + 5);
        g.setColor(fg);
        g.drawString(text, x, y);
    }

    private static void drawOutlinedCenteredText(Graphics2D g, Font font, String text, int width, int y,
                                                 Color fill, Color outline, float outlineWidth) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int x = (width - fm.stringWidth(text)) / 2;
        FontRenderContext frc = g.getFontRenderContext();
        GlyphVector gv = font.createGlyphVector(frc, text);
        Shape shape = gv.getOutline(x, y);

        g.setColor(outline);
        g.setStroke(new BasicStroke(outlineWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
        g.setColor(fill);
        g.fill(shape);
    }

    private static Texture2D toRepeatedTexture(BufferedImage img, ColorSpace colorSpace) {
        Image jmeImg = toJmeImage(img, colorSpace);
        MipMapGenerator.generateMipMaps(jmeImg);
        Texture2D tex = new Texture2D(jmeImg);
        tex.setWrap(Texture.WrapMode.Repeat);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(defaultAnisotropy);
        return tex;
    }

    private static Texture2D toClampTexture(BufferedImage img) {
        Image jmeImg = toJmeImage(img, ColorSpace.sRGB);
        MipMapGenerator.generateMipMaps(jmeImg);
        Texture2D tex = new Texture2D(jmeImg);
        tex.setWrap(Texture.WrapMode.Clamp);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(defaultAnisotropy);
        return tex;
    }

    private static Image toJmeImage(BufferedImage img, ColorSpace colorSpace) {
        int w = img.getWidth();
        int h = img.getHeight();
        ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
        for (int y = h - 1; y >= 0; y--) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                buf.put((byte) ((argb >> 16) & 0xFF));
                buf.put((byte) ((argb >> 8) & 0xFF));
                buf.put((byte) (argb & 0xFF));
                buf.put((byte) ((argb >> 24) & 0xFF));
            }
        }
        buf.flip();
        return new Image(Image.Format.RGBA8, w, h, buf, null, colorSpace);
    }
}
