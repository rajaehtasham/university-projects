package com.irontitan.jme.ui;

import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Phase 8 Unified Modern Fitness-Simulator UI Design System for Iron Titan.
 * Provides consistent modern typography (Montserrat / Bahnschrift / Segoe UI / Inter),
 * dark obsidian-charcoal glass cards, subtle top sheen borders, tactile [KEY] cap badges,
 * highlighted option rows, clean progress meters, and sharp native-pixel texture upload.
 */
public final class ModernUiTheme {

    // Core Brand Palette
    public static final Color BG_TOP = new Color(16, 21, 30, 240);
    public static final Color BG_BOT = new Color(9, 12, 18, 244);
    public static final Color BORDER_SUBTLE = new Color(58, 72, 94, 190);
    public static final Color INNER_SHEEN = new Color(255, 255, 255, 24);
    public static final Color ROW_IDLE = new Color(255, 255, 255, 11);
    public static final Color ROW_ALT = new Color(255, 255, 255, 6);
    public static final Color DIVIDER = new Color(255, 255, 255, 28);

    // Semantic Accents
    public static final Color ACCENT_GOLD = new Color(238, 180, 68);
    public static final Color ACCENT_CYAN = new Color(76, 194, 240);
    public static final Color ACCENT_EMERALD = new Color(84, 224, 146);
    public static final Color ACCENT_CRIMSON = new Color(232, 74, 72);
    public static final Color ACCENT_AMBER = new Color(242, 146, 56);

    // Typography Colors
    public static final Color TEXT_PRIMARY = new Color(246, 249, 254);
    public static final Color TEXT_SECONDARY = new Color(188, 200, 218);
    public static final Color TEXT_MUTED = new Color(138, 152, 174);

    private static volatile String resolvedDisplayFamily;
    private static volatile String resolvedBodyFamily;

    private ModernUiTheme() {
    }

    private static void ensureFontsResolved() {
        if (resolvedDisplayFamily != null) {
            return;
        }
        Set<String> available = new HashSet<>();
        try {
            for (String fam : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ROOT)) {
                available.add(fam.toLowerCase(Locale.ROOT));
            }
        } catch (Exception ignored) {
        }
        resolvedDisplayFamily = pickFirst(available,
                "Montserrat", "Bahnschrift", "Inter", "Segoe UI Semibold", "Segoe UI", "Roboto", "SansSerif");
        resolvedBodyFamily = pickFirst(available,
                "Inter", "Segoe UI", "Roboto", "Calibri", "Arial", "SansSerif");
    }

    private static String pickFirst(Set<String> available, String... candidates) {
        for (String c : candidates) {
            if (available.contains(c.toLowerCase(Locale.ROOT))) {
                return c;
            }
        }
        return "SansSerif";
    }

    public static Font displayFont(float size, float tracking) {
        ensureFontsResolved();
        Map<TextAttribute, Object> attrs = new HashMap<>();
        attrs.put(TextAttribute.FAMILY, resolvedDisplayFamily);
        attrs.put(TextAttribute.WEIGHT, TextAttribute.WEIGHT_BOLD);
        attrs.put(TextAttribute.SIZE, size);
        if (tracking != 0f) {
            attrs.put(TextAttribute.TRACKING, tracking);
        }
        return new Font(attrs);
    }

    public static Font headingFont(float size) {
        ensureFontsResolved();
        return new Font(resolvedDisplayFamily, Font.BOLD, Math.round(size));
    }

    public static Font bodyFont(float size, boolean bold) {
        ensureFontsResolved();
        return new Font(resolvedBodyFamily, bold ? Font.BOLD : Font.PLAIN, Math.round(size));
    }

    public static Font italicFont(float size) {
        ensureFontsResolved();
        return new Font(resolvedBodyFamily, Font.ITALIC, Math.round(size));
    }

    public static Graphics2D createQualityGraphics(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    /**
     * Draws a modern dark glassmorphic container with subtle drop shadow, top inner sheen,
     * crisp slate hairline border, and a sleek semantic accent header stripe.
     */
    public static void drawGlassCard(Graphics2D g, int x, int y, int w, int h, int radius, Color accent) {
        // Soft ambient drop shadow
        g.setColor(new Color(0, 0, 0, 88));
        g.fillRoundRect(x + 2, y + 4, w - 4, h - 4, radius + 2, radius + 2);

        // Main dark obsidian-charcoal vertical gradient fill
        g.setPaint(new GradientPaint(x, y, BG_TOP, x, y + h, BG_BOT));
        g.fillRoundRect(x, y, w, h, radius, radius);

        // Subtle glass sheen across upper third
        g.setPaint(new GradientPaint(x, y, new Color(255, 255, 255, 16), x, y + Math.max(36, h / 3), new Color(255, 255, 255, 0)));
        g.fillRoundRect(x + 2, y + 2, w - 4, Math.max(34, h / 3), radius - 2, radius - 2);

        // Sleek accent top edge bar
        if (accent != null) {
            g.setColor(accent);
            g.fillRoundRect(x + radius, y + 1, Math.max(24, w - radius * 2), 3, 2, 2);
        }

        // Crisp hairline slate outer border + faint inner bevel
        g.setColor(BORDER_SUBTLE);
        g.setStroke(new BasicStroke(1.6f));
        g.drawRoundRect(x, y, w, h, radius, radius);
        g.setColor(INNER_SHEEN);
        g.setStroke(new BasicStroke(1.0f));
        g.drawRoundRect(x + 2, y + 2, w - 4, h - 4, Math.max(4, radius - 2), Math.max(4, radius - 2));
    }

    /**
     * Draws a tactile modern keycap pill badge (e.g. "E", "1", "TAB", "ESC") with subtle bevel depth.
     */
    public static int drawKeycap(Graphics2D g, String keyLabel, int x, int y, int height, Color accent) {
        Font font = displayFont(height * 0.56f, 0.04f);
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int padX = Math.max(10, height / 3);
        int width = Math.max(height, fm.stringWidth(keyLabel) + padX * 2);

        // Tactile keycap bottom lip
        g.setColor(new Color(0, 0, 0, 140));
        g.fillRoundRect(x, y + 2, width, height, 8, 8);

        // Keycap face
        Color fillTop = accent != null
                ? new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 44)
                : new Color(46, 56, 74, 220);
        Color fillBot = accent != null
                ? new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 22)
                : new Color(28, 35, 48, 235);
        g.setPaint(new GradientPaint(x, y, fillTop, x, y + height, fillBot));
        g.fillRoundRect(x, y, width, height - 1, 8, 8);

        g.setColor(accent != null ? new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 215) : BORDER_SUBTLE);
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(x, y, width, height - 1, 8, 8);

        g.setColor(accent != null ? accent : TEXT_PRIMARY);
        int tx = x + (width - fm.stringWidth(keyLabel)) / 2;
        int ty = y + (height - 1 + fm.getAscent() - fm.getDescent()) / 2;
        g.drawString(keyLabel, tx, ty);
        return width;
    }

    /**
     * Draws a modern selectable option row with active accent left-rail, keycap badge, title & subtitle.
     */
    public static void drawOptionRow(Graphics2D g, int x, int y, int w, int h,
                                     String keyLabel, String title, String subtitle, String rightTag,
                                     boolean active, boolean enabled, Color accent) {
        Color a = accent != null ? accent : ACCENT_CYAN;
        if (active) {
            g.setPaint(new GradientPaint(x, y, new Color(a.getRed(), a.getGreen(), a.getBlue(), 48),
                    x + w, y, new Color(a.getRed(), a.getGreen(), a.getBlue(), 16)));
            g.fillRoundRect(x, y, w, h, 10, 10);
            g.setColor(new Color(a.getRed(), a.getGreen(), a.getBlue(), 180));
            g.setStroke(new BasicStroke(1.4f));
            g.drawRoundRect(x, y, w, h, 10, 10);
            // Active vertical left indicator bar
            g.setColor(a);
            g.fillRoundRect(x + 2, y + 6, 4, h - 12, 3, 3);
        } else {
            g.setColor(ROW_IDLE);
            g.fillRoundRect(x, y, w, h, 10, 10);
            g.setColor(new Color(255, 255, 255, 18));
            g.setStroke(new BasicStroke(1.0f));
            g.drawRoundRect(x, y, w, h, 10, 10);
        }

        int capH = Math.min(28, h - 10);
        int capW = drawKeycap(g, keyLabel, x + 12, y + (h - capH) / 2, capH, enabled ? (active ? a : ACCENT_CYAN) : TEXT_MUTED);
        int textX = x + 22 + capW;

        g.setFont(bodyFont(Math.min(18f, h * 0.42f), true));
        g.setColor(enabled ? TEXT_PRIMARY : TEXT_MUTED);
        FontMetrics fmTitle = g.getFontMetrics();
        int titleY = (subtitle != null && !subtitle.isEmpty() && h >= 44)
                ? (y + fmTitle.getAscent() + 6)
                : (y + (h + fmTitle.getAscent() - fmTitle.getDescent()) / 2);
        g.drawString(title, textX, titleY);

        if (subtitle != null && !subtitle.isEmpty()) {
            g.setFont(bodyFont(13.5f, false));
            g.setColor(TEXT_SECONDARY);
            if (h >= 44) {
                g.drawString(subtitle, textX, titleY + 18);
            } else {
                int subX = Math.max(textX + fmTitle.stringWidth(title) + 18, x + (int) (w * 0.42f));
                g.drawString(subtitle, subX, titleY);
            }
        }

        if (rightTag != null && !rightTag.isEmpty()) {
            g.setFont(displayFont(13.5f, 0.06f));
            FontMetrics fmTag = g.getFontMetrics();
            g.setColor(active ? a : TEXT_MUTED);
            g.drawString(rightTag, x + w - fmTag.stringWidth(rightTag) - 16,
                    y + (h + fmTag.getAscent() - fmTag.getDescent()) / 2);
        }
    }

    /** Draws a sleek rounded status pill chip (e.g. CASH, ENERGY, BADGES, PAGE 1/2). */
    public static void drawStatusPill(Graphics2D g, int x, int y, int w, int h,
                                      String label, Color tint) {
        g.setColor(new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 30));
        g.fillRoundRect(x, y, w, h, 9, 9);
        g.setColor(new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 135));
        g.setStroke(new BasicStroke(1.2f));
        g.drawRoundRect(x, y, w, h, 9, 9);

        g.setFont(displayFont(13.5f, 0.05f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(tint);
        g.drawString(label, x + (w - fm.stringWidth(label)) / 2,
                y + (h + fm.getAscent() - fm.getDescent()) / 2);
    }

    /** Draws a rounded horizontal progress meter with soft inner highlight. */
    public static void drawProgressBar(Graphics2D g, int x, int y, int w, int h, float frac01, Color fill) {
        g.setColor(new Color(26, 33, 46, 225));
        g.fillRoundRect(x, y, w, h, h, h);
        g.setColor(new Color(255, 255, 255, 24));
        g.setStroke(new BasicStroke(1.0f));
        g.drawRoundRect(x, y, w, h, h, h);

        int fw = Math.round(w * Math.max(0f, Math.min(1f, frac01)));
        if (fw > 4) {
            Color hi = new Color(
                    Math.min(255, fill.getRed() + 36),
                    Math.min(255, fill.getGreen() + 36),
                    Math.min(255, fill.getBlue() + 36));
            g.setPaint(new GradientPaint(x, y, hi, x, y + h, fill));
            g.fillRoundRect(x, y, fw, h, h, h);
        }
    }

    /** Converts a rendered Java2D ARGB image to a crisp native-pixel jME Texture2D (zero blur!). */
    public static Texture2D toUiTexture(BufferedImage img) {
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
        Texture2D tex = new Texture2D(new Image(Image.Format.RGBA8, w, h, buf, null, ColorSpace.sRGB));
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        tex.setWrap(Texture.WrapMode.EdgeClamp);
        return tex;
    }
}
