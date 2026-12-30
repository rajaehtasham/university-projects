package com.irontitan.jme;

import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Random;

/**
 * Generates procedural PBR floor textures and Java2D motivational wall posters/murals at startup.
 */
public final class GymTextureGenerator {

    private GymTextureGenerator() {
    }

    public static Texture2D createRubberMatTexture() {
        int size = 256;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(30, 32, 36));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(101);
        for (int i = 0; i < 2400; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 22 + rng.nextInt(32);
            g.setColor(new Color(v, v + 1, v + 3));
            g.fillRect(x, y, 2, 2);
        }
        // Subtle mat tile seams
        g.setColor(new Color(16, 17, 20));
        g.setStroke(new BasicStroke(3f));
        g.drawRect(0, 0, size - 1, size - 1);
        g.drawLine(size / 2, 0, size / 2, size);
        g.drawLine(0, size / 2, size, size / 2);
        g.dispose();
        return toRepeatedTexture(img);
    }

    public static Texture2D createWoodFloorTexture() {
        int size = 256;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(132, 88, 52));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(202);
        int plankH = 32;
        for (int row = 0; row < size / plankH; row++) {
            int y = row * plankH;
            int shade = rng.nextInt(22) - 11;
            g.setColor(new Color(132 + shade, 88 + shade / 2, 52 + shade / 3));
            g.fillRect(0, y, size, plankH);

            // Wood grain streaks
            g.setColor(new Color(98, 62, 34, 70));
            for (int s = 0; s < 6; s++) {
                int gy = y + 4 + rng.nextInt(plankH - 8);
                g.drawLine(0, gy, size, gy);
            }
            // Plank seams
            g.setColor(new Color(62, 38, 20));
            g.drawLine(0, y, size, y);
            int jointX = (row % 2 == 0) ? size / 2 : size / 4;
            g.drawLine(jointX, y, jointX, y + plankH);
        }
        g.dispose();
        return toRepeatedTexture(img);
    }

    public static Texture2D createCardioTileTexture() {
        int size = 256;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(38, 58, 68));
        g.fillRect(0, 0, size, size);

        int tile = 64;
        for (int y = 0; y < size; y += tile) {
            for (int x = 0; x < size; x += tile) {
                boolean alt = ((x / tile + y / tile) % 2) == 0;
                g.setColor(alt ? new Color(42, 65, 76) : new Color(34, 54, 64));
                g.fillRect(x + 2, y + 2, tile - 4, tile - 4);
                g.setColor(new Color(70, 110, 128, 80));
                g.drawRect(x + 3, y + 3, tile - 6, tile - 6);
            }
        }
        g.dispose();
        return toRepeatedTexture(img);
    }

    public static Texture2D createRingMatTexture() {
        int size = 256;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(34, 64, 124));
        g.fillRect(0, 0, size, size);

        // Subtle canvas weave
        g.setColor(new Color(44, 78, 144, 90));
        for (int i = 0; i < size; i += 6) {
            g.drawLine(i, 0, i, size);
            g.drawLine(0, i, size, i);
        }
        // Center emblem ring
        g.setColor(new Color(220, 60, 50, 180));
        g.setStroke(new BasicStroke(6f));
        g.drawOval(48, 48, size - 96, size - 96);
        g.dispose();
        return toClampTexture(img);
    }

    public static Texture2D createLogoMuralTexture() {
        int w = 1024;
        int h = 256;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        GradientPaint bg = new GradientPaint(0, 0, new Color(24, 26, 32), w, h, new Color(56, 22, 18));
        g.setPaint(bg);
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(235, 90, 32));
        g.setStroke(new BasicStroke(8f));
        g.drawRect(10, 10, w - 20, h - 20);

        g.setFont(new Font("Impact", Font.BOLD, 96));
        drawCenteredText(g, "IRON TITAN GYM", w, 138, new Color(255, 240, 225), new Color(20, 12, 10));

        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        drawCenteredText(g, "STRENGTH  •  DISCIPLINE  •  POWER", w, 200, new Color(240, 140, 60), Color.BLACK);
        g.dispose();
        return toClampTexture(img);
    }

    public static Texture2D createQuoteMuralTexture(String quote, Color accentA, Color accentB) {
        int w = 1024;
        int h = 320;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        // High-contrast dark backing so white/gold lettering pops from across the gym
        GradientPaint bg = new GradientPaint(0, 0, new Color(16, 18, 22), w, h, accentA.darker());
        g.setPaint(bg);
        g.fillRect(0, 0, w, h);

        // Bold accent border
        g.setColor(accentB);
        g.setStroke(new BasicStroke(10f));
        g.drawRect(10, 10, w - 20, h - 20);

        // Split long quotes into 2 crisp lines so font stays large & readable at distance
        String upper = quote.toUpperCase();
        String[] lines = splitTwoLines(upper, 20);
        if (lines.length == 1) {
            g.setFont(new Font("Impact", Font.BOLD, 82));
            drawCenteredText(g, lines[0], w, 192, new Color(248, 248, 245), new Color(0, 0, 0, 235));
        } else {
            g.setFont(new Font("Impact", Font.BOLD, 66));
            drawCenteredText(g, lines[0], w, 138, new Color(248, 248, 245), new Color(0, 0, 0, 235));
            drawCenteredText(g, lines[1], w, 232, new Color(255, 208, 92), new Color(0, 0, 0, 235));
        }
        g.dispose();
        return toClampTexture(img);
    }

    public static Texture2D createPosterHeaderTexture(String personality, String quote, Color accent) {
        int w = 768;
        int h = 192;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        g.setPaint(new GradientPaint(0, 0, new Color(14, 15, 18), w, h, new Color(28, 24, 24)));
        g.fillRect(0, 0, w, h);

        g.setColor(accent);
        g.setStroke(new BasicStroke(8f));
        g.drawRect(6, 6, w - 12, h - 12);

        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        drawCenteredText(g, personality.toUpperCase(), w, 56, accent.brighter(), Color.BLACK);

        int quoteSize = quote.length() > 22 ? 48 : 62;
        g.setFont(new Font("Impact", Font.BOLD, quoteSize));
        drawCenteredText(g, quote.toUpperCase(), w, 146, new Color(255, 224, 102), Color.BLACK);

        g.dispose();
        return toClampTexture(img);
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
        return toClampTexture(img);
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

    public static Texture2D createLightWeightBabyBannerTexture() {
        int w = 768;
        int h = 144;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        g.setPaint(new GradientPaint(0, 0, new Color(18, 18, 22), w, h, new Color(42, 20, 14)));
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(245, 170, 42));
        g.setStroke(new BasicStroke(6f));
        g.drawRect(6, 6, w - 12, h - 12);

        g.setFont(new Font("Impact", Font.BOLD, 68));
        drawCenteredText(g, "LIGHT WEIGHT BABY!", w, 98, new Color(255, 222, 95), new Color(0, 0, 0, 220));
        g.dispose();
        return toClampTexture(img);
    }

    public static Texture2D createPosterTexture(String title, String subtitle, Color top, Color bottom) {
        int w = 256;
        int h = 384;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        g.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(240, 210, 130));
        g.setStroke(new BasicStroke(8f));
        g.drawRect(8, 8, w - 16, h - 16);

        g.setFont(new Font("Impact", Font.BOLD, 34));
        drawCenteredText(g, title, w, 145, Color.WHITE, Color.BLACK);

        g.setFont(new Font("SansSerif", Font.BOLD, 20));
        drawCenteredText(g, subtitle, w, 235, new Color(255, 215, 140), Color.BLACK);
        g.dispose();
        return toClampTexture(img);
    }

    private static Graphics2D prepareGraphics(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    private static void drawCenteredText(Graphics2D g, String text, int width, int y, Color fg, Color shadow) {
        FontMetrics fm = g.getFontMetrics();
        int x = (width - fm.stringWidth(text)) / 2;
        g.setColor(shadow);
        g.drawString(text, x + 3, y + 3);
        g.setColor(fg);
        g.drawString(text, x, y);
    }

    private static Texture2D toRepeatedTexture(BufferedImage img) {
        Texture2D tex = new Texture2D(toJmeImage(img));
        tex.setWrap(Texture.WrapMode.Repeat);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        return tex;
    }

    private static Texture2D toClampTexture(BufferedImage img) {
        Texture2D tex = new Texture2D(toJmeImage(img));
        tex.setWrap(Texture.WrapMode.Clamp);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        return tex;
    }

    private static Image toJmeImage(BufferedImage img) {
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
        return new Image(Image.Format.RGBA8, w, h, buf, null, ColorSpace.sRGB);
    }
}
