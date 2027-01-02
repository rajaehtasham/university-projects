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
import java.awt.GraphicsEnvironment;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Phase 7 High-Resolution PBR Texture Suite:
 * Generates crisp mipmapped albedo, OpenGL (+Y) tangent-space normal maps, and packed
 * AO(R) + Roughness(G) + Metallic(B) maps across every floor, wall, equipment metal,
 * powder-coat, vulcanized rubber, stitched leather, Olympic weight plate, knurled steel,
 * foliage, signage, console display, clock face, and upscaled bodybuilding legend poster.
 */
public final class GymTextureGenerator {

    private static int defaultAnisotropy = 8;

    private static final float[] SRGB_TO_LINEAR_LUT = new float[256];
    private static volatile Map<String, Font> installedFontMap;

    private enum FontRole {
        DISPLAY_CONDENSED,
        DISPLAY_BOLD,
        SUPPORT_SEMIBOLD,
        BODY_CLEAN
    }

    static {
        for (int i = 0; i < 256; i++) {
            float c = i / 255.0f;
            SRGB_TO_LINEAR_LUT[i] = (c <= 0.04045f)
                    ? (c / 12.92f)
                    : (float) Math.pow((c + 0.055f) / 1.055f, 2.4);
        }
    }

    private GymTextureGenerator() {
    }

    public static void setDefaultAnisotropy(int anisotropy) {
        defaultAnisotropy = Math.max(1, anisotropy);
    }

    public static int getDefaultAnisotropy() {
        return defaultAnisotropy;
    }

    // =========================================================================
    // COMMERCIAL FLOORING (ALBEDO + NORMAL + PACKED AO/ROUGHNESS/METALLIC)
    // =========================================================================

    /** Heavy-duty commercial speckled rubber tile flooring (4x4 subtle rubber tiles with EPDM flecks). */
    public static Texture2D createRubberMatTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(32, 34, 39));
        g.fillRect(0, 0, size, size);

        int tile = 256;
        Random rng = new Random(101);
        for (int ty = 0; ty < size; ty += tile) {
            for (int tx = 0; tx < size; tx += tile) {
                int shade = rng.nextInt(7) - 3;
                int base = 33 + shade;
                g.setColor(new Color(base, base + 1, base + 3));
                g.fillRect(tx, ty, tile, tile);

                // Subtle directional rubber compression wear per tile
                g.setPaint(new GradientPaint(tx, ty, new Color(base + 4, base + 5, base + 7, 42),
                        tx + tile, ty + tile, new Color(base - 4, base - 4, base - 2, 42)));
                g.fillRect(tx, ty, tile, tile);
            }
        }

        // Dense commercial EPDM rubber granulate + multi-tone flecks + subtle gym wear patina
        for (int i = 0; i < 96000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int roll = rng.nextInt(100);
            if (roll < 6) {
                int v = 86 + rng.nextInt(42);
                g.setColor(new Color(v, v + 3, v + 6, 210));
                g.fillRect(x, y, 2, 2);
            } else if (roll < 10) {
                g.setColor(new Color(118, 92, 68, 165));
                g.fillRect(x, y, 2, 2);
            } else if (roll < 13) {
                g.setColor(new Color(62, 74, 88, 155));
                g.fillRect(x, y, 2, 1);
            } else {
                int v = 22 + rng.nextInt(26);
                g.setColor(new Color(v, v + 1, v + 3, 185));
                g.fillRect(x, y, 2, 2);
            }
        }

        // Subtle beveled tile seams
        for (int k = 0; k < size; k += tile) {
            g.setColor(new Color(15, 16, 19, 225));
            g.setStroke(new BasicStroke(2.4f));
            g.drawLine(k, 0, k, size);
            g.drawLine(0, k, size, k);
            g.setColor(new Color(54, 58, 66, 65));
            g.setStroke(new BasicStroke(1f));
            g.drawLine(k + 2, 0, k + 2, size);
            g.drawLine(0, k + 2, size, k + 2);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Packed AO(R) + Roughness(G) + Metallic(B) map for commercial speckled rubber tiles. */
    public static Texture2D createRubberFloorMRMap() {
        int size = 512;
        int tile = 128;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(109);
        for (int y = 0; y < size; y++) {
            int dy = Math.min(y % tile, tile - 1 - (y % tile));
            for (int x = 0; x < size; x++) {
                int dx = Math.min(x % tile, tile - 1 - (x % tile));
                int edge = Math.min(dx, dy);
                float ao = edge == 0 ? 0.48f : (edge == 1 ? 0.76f : 1.0f);
                float grain = (rng.nextFloat() - 0.5f) * 0.14f;
                float fleckSpec = rng.nextInt(32) == 0 ? -0.14f : 0f;
                float rough = clamp01((edge <= 1 ? 0.92f : 0.78f) + grain + fleckSpec);
                putMR(buf, ao, rough, 0.02f);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Dense heavy-duty free-weight rubber tiles with fine grain and subtle interlocking bevels. */
    public static Texture2D createInterlockingTileTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();

        int tile = 256;
        Random rng = new Random(303);
        for (int ty = 0; ty < size; ty += tile) {
            for (int tx = 0; tx < size; tx += tile) {
                int delta = rng.nextInt(7) - 3;
                int base = 36 + delta;
                g.setColor(new Color(base, base + 2, base + 4));
                g.fillRect(tx, ty, tile, tile);

                for (int i = 0; i < 4200; i++) {
                    int gx = tx + rng.nextInt(tile);
                    int gy = ty + rng.nextInt(tile);
                    int r = rng.nextInt(36);
                    if (r == 0) {
                        g.setColor(new Color(88, 96, 108, 180));
                        g.fillRect(gx, gy, 2, 2);
                    } else {
                        int gv = base - 8 + rng.nextInt(16);
                        g.setColor(new Color(gv, gv + 1, gv + 3, 190));
                        g.fillRect(gx, gy, 2, 2);
                    }
                }

                g.setColor(new Color(17, 19, 23, 215));
                g.setStroke(new BasicStroke(2.4f));
                g.drawRect(tx + 1, ty + 1, tile - 2, tile - 2);
                g.setColor(new Color(58, 62, 70, 58));
                g.setStroke(new BasicStroke(1f));
                g.drawRect(tx + 3, ty + 3, tile - 6, tile - 6);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Tangent-space OpenGL (+Y) normal map for commercial rubber gym tiles & micro surface grain. */
    public static Texture2D createFloorTileNormalMap() {
        int size = 512;
        BufferedImage height = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = height.createGraphics();
        g.setColor(new Color(172, 172, 172));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(404);
        for (int i = 0; i < 28000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 148 + rng.nextInt(48);
            g.setColor(new Color(v, v, v));
            g.fillRect(x, y, 2, 2);
        }
        int tile = 128;
        for (int k = 0; k < size; k += tile) {
            g.setColor(new Color(58, 58, 58));
            g.fillRect(k, 0, 2, size);
            g.fillRect(0, k, size, 2);
            g.setColor(new Color(115, 115, 115));
            g.fillRect((k + 2) % size, 0, 1, size);
            g.fillRect(0, (k + 2) % size, size, 1);
            g.fillRect((k + tile - 1) % size, 0, 1, size);
            g.fillRect(0, (k + tile - 1) % size, size, 1);
        }
        g.dispose();
        return heightMapToNormalTexture(height, 1.85f, true);
    }

    /** Polished architectural dark veined marble/stone tiles for the Premium Reception Area. */
    public static Texture2D createReceptionStoneTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        int tile = 256;
        Random rng = new Random(707);
        for (int ty = 0; ty < size; ty += tile) {
            for (int tx = 0; tx < size; tx += tile) {
                int v = 50 + rng.nextInt(12) - 6;
                g.setPaint(new GradientPaint(tx, ty, new Color(v + 8, v + 7, v + 5),
                        tx + tile, ty + tile, new Color(v - 7, v - 7, v - 6)));
                g.fillRect(tx, ty, tile, tile);

                // Layered organic calcite/gold stone veining
                for (int vIdx = 0; vIdx < 6; vIdx++) {
                    int sx = tx + rng.nextInt(tile);
                    int sy = ty + rng.nextInt(tile);
                    boolean warmVein = (vIdx == 0);
                    g.setColor(warmVein
                            ? new Color(168, 146, 112, 34 + rng.nextInt(26))
                            : new Color(128, 124, 118, 28 + rng.nextInt(28)));
                    g.setStroke(new BasicStroke(0.9f + rng.nextFloat() * 2.0f));
                    int px = sx;
                    int py = sy;
                    for (int s = 0; s < 10; s++) {
                        int nx = Math.max(tx + 4, Math.min(tx + tile - 4, px + rng.nextInt(46) - 23));
                        int ny = Math.max(ty + 4, Math.min(ty + tile - 4, py + rng.nextInt(46) - 23));
                        g.drawLine(px, py, nx, ny);
                        px = nx;
                        py = ny;
                    }
                }

                // Subtle mineral speckling
                for (int m = 0; m < 450; m++) {
                    int mx = tx + 3 + rng.nextInt(tile - 6);
                    int my = ty + 3 + rng.nextInt(tile - 6);
                    int mv = v - 6 + rng.nextInt(16);
                    g.setColor(new Color(mv, mv, mv + 2, 70));
                    g.fillRect(mx, my, 2, 2);
                }

                // Crisp architectural recessed grout joint
                g.setColor(new Color(26, 27, 30));
                g.setStroke(new BasicStroke(2.6f));
                g.drawRect(tx, ty, tile, tile);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Crisp grout normal map for polished marble reception stone tiles. */
    public static Texture2D createReceptionStoneNormalMap() {
        int size = 512;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(220, 220, 220));
        g.fillRect(0, 0, size, size);
        int tile = 128;
        for (int k = 0; k < size; k += tile) {
            g.setColor(new Color(70, 70, 70));
            g.fillRect(k, 0, 2, size);
            g.fillRect(0, k, size, 2);
        }
        g.dispose();
        return heightMapToNormalTexture(h, 1.5f, true);
    }

    /** Packed AO/Roughness/Metallic map for polished veined stone: glossy slabs + matte grout. */
    public static Texture2D createReceptionStoneMRMap() {
        int size = 512;
        int tile = 128;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(708);
        for (int y = 0; y < size; y++) {
            int dy = Math.min(y % tile, tile - 1 - (y % tile));
            for (int x = 0; x < size; x++) {
                int dx = Math.min(x % tile, tile - 1 - (x % tile));
                int edge = Math.min(dx, dy);
                boolean grout = edge <= 1;
                float ao = grout ? 0.56f : 1.0f;
                float cloud = (float) (Math.sin(x * 0.055) * Math.cos(y * 0.048) * 0.045);
                float rough = grout ? 0.82f : clamp01(0.18f + cloud + (rng.nextFloat() - 0.5f) * 0.04f);
                putMR(buf, ao, rough, 0.04f);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Moisture-resistant matte slate porcelain tiles for the Locker Room & Changing Area. */
    public static Texture2D createLockerTileTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();

        int tileW = 256;
        int tileH = 128;
        Random rng = new Random(808);
        for (int row = 0; row < size / tileH; row++) {
            int offset = (row % 2 == 0) ? 0 : tileW / 2;
            for (int col = -1; col <= size / tileW; col++) {
                int tx = col * tileW + offset;
                int ty = row * tileH;
                int v = 64 + rng.nextInt(10) - 5;
                g.setPaint(new GradientPaint(tx, ty, new Color(v, v + 4, v + 8),
                        tx + tileW, ty + tileH, new Color(v - 5, v - 1, v + 4)));
                g.fillRect(tx, ty, tileW, tileH);

                for (int i = 0; i < 850; i++) {
                    int gx = tx + rng.nextInt(tileW);
                    int gy = ty + rng.nextInt(tileH);
                    if (gx >= 0 && gx < size && gy >= 0 && gy < size) {
                        int mv = v - 6 + rng.nextInt(14);
                        g.setColor(new Color(mv, mv + 3, mv + 6, 115));
                        g.fillRect(gx, gy, 2, 2);
                    }
                }
                g.setColor(new Color(34, 38, 44));
                g.setStroke(new BasicStroke(2.6f));
                g.drawRect(tx, ty, tileW, tileH);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Offset running-bond slate tile normal map matching createLockerTileTexture. */
    public static Texture2D createLockerTileNormalMap() {
        int size = 512;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(210, 210, 210));
        g.fillRect(0, 0, size, size);
        int tileW = 128;
        int tileH = 64;
        for (int row = 0; row < size / tileH; row++) {
            int offset = (row % 2 == 0) ? 0 : tileW / 2;
            int ty = row * tileH;
            g.setColor(new Color(75, 75, 75));
            g.fillRect(0, ty, size, 2);
            for (int col = -1; col <= size / tileW; col++) {
                int tx = col * tileW + offset;
                if (tx >= 0 && tx < size) {
                    g.fillRect(tx, ty, 2, tileH);
                }
            }
        }
        g.dispose();
        return heightMapToNormalTexture(h, 1.7f, true);
    }

    /** Packed AO/Roughness/Metallic map for locker room porcelain slate tiles. */
    public static Texture2D createLockerTileMRMap() {
        int size = 512;
        int tileW = 128;
        int tileH = 64;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(811);
        for (int y = 0; y < size; y++) {
            int row = y / tileH;
            int offset = (row % 2 == 0) ? 0 : tileW / 2;
            int ly = y % tileH;
            boolean groutY = (ly <= 1 || ly >= tileH - 1);
            for (int x = 0; x < size; x++) {
                int lx = (x - offset + size) % tileW;
                boolean grout = groutY || lx <= 1 || lx >= tileW - 1;
                float ao = grout ? 0.55f : 1.0f;
                float rough = grout ? 0.85f : clamp01(0.38f + (rng.nextFloat() - 0.5f) * 0.08f);
                putMR(buf, ao, rough, 0.03f);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Rich warm oak / walnut hardwood plank flooring texture. */
    public static Texture2D createWoodFloorTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(126, 90, 58));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(202);
        int plankH = 128;
        for (int row = 0; row < size / plankH; row++) {
            int y = row * plankH;
            int shade = rng.nextInt(24) - 12;
            g.setPaint(new GradientPaint(0, y, new Color(136 + shade, 97 + shade / 2, 64 + shade / 3),
                    size, y + plankH, new Color(122 + shade, 86 + shade / 2, 56 + shade / 3)));
            g.fillRect(0, y, size, plankH);

            // Multi-layered realistic wood grain fibers & growth rings
            for (int s = 0; s < 32; s++) {
                int gy = y + 4 + rng.nextInt(plankH - 8);
                int dark = rng.nextBoolean() ? 1 : 0;
                g.setColor(dark == 1 ? new Color(76, 48, 26, 52 + rng.nextInt(45)) : new Color(168, 126, 86, 36));
                g.setStroke(new BasicStroke(1.0f + rng.nextFloat() * 1.4f));
                int py = gy;
                for (int sx = 0; sx < size; sx += 64) {
                    int ny = Math.max(y + 3, Math.min(y + plankH - 3, py + rng.nextInt(5) - 2));
                    g.drawLine(sx, py, sx + 64, ny);
                    py = ny;
                }
            }
            // Occasional subtle wood knot
            if (row % 2 == 1) {
                int kx = 140 + rng.nextInt(size - 280);
                int ky = y + 36 + rng.nextInt(plankH - 72);
                g.setColor(new Color(64, 40, 22, 85));
                g.fillOval(kx - 14, ky - 6, 28, 12);
                g.setColor(new Color(48, 28, 14, 110));
                g.drawOval(kx - 18, ky - 9, 36, 18);
            }

            // Crisp plank bevel joints
            g.setColor(new Color(52, 32, 18));
            g.setStroke(new BasicStroke(2.4f));
            g.drawLine(0, y, size, y);
            int jointX = ((row * 347) % (size - 160)) + 80;
            g.drawLine(jointX, y, jointX, y + plankH);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Wood floor plank seam + grain tangent-space normal map. */
    public static Texture2D createWoodFloorNormalMap() {
        int size = 512;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(188, 188, 188));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(203);
        int plankH = 64;
        for (int row = 0; row < size / plankH; row++) {
            int y = row * plankH;
            for (int s = 0; s < 28; s++) {
                int gy = y + 3 + rng.nextInt(plankH - 6);
                int v = 165 + rng.nextInt(40);
                g.setColor(new Color(v, v, v));
                g.drawLine(0, gy, size, gy);
            }
            g.setColor(new Color(56, 56, 56));
            g.fillRect(0, y, size, 2);
            int jointX = (((row * 347) % (1024 - 160)) + 80) / 2;
            g.fillRect(jointX, y, 2, plankH);
        }
        g.dispose();
        return heightMapToNormalTexture(h, 1.8f, true);
    }

    /** Packed AO/Roughness/Metallic map for satin varnished hardwood planks. */
    public static Texture2D createWoodFloorMRMap() {
        int size = 512;
        int plankH = 64;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(204);
        for (int y = 0; y < size; y++) {
            int row = y / plankH;
            int ly = y % plankH;
            int jointX = (((row * 347) % (1024 - 160)) + 80) / 2;
            boolean seamY = (ly <= 1 || ly >= plankH - 1);
            float grainBand = (float) Math.sin(y * 0.42 + row * 1.7) * 0.045f;
            for (int x = 0; x < size; x++) {
                boolean seam = seamY || Math.abs(x - jointX) <= 1;
                float ao = seam ? 0.50f : 1.0f;
                float rough = seam ? 0.84f : clamp01(0.40f + grainBand + (rng.nextFloat() - 0.5f) * 0.06f);
                putMR(buf, ao, rough, 0.02f);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    public static Texture2D createCardioTileTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(36, 46, 54));
        g.fillRect(0, 0, size, size);

        int tile = 256;
        Random rng = new Random(334);
        for (int y = 0; y < size; y += tile) {
            for (int x = 0; x < size; x += tile) {
                boolean alt = ((x / tile + y / tile) % 2) == 0;
                int base = alt ? 40 : 35;
                g.setColor(new Color(base, base + 9, base + 15));
                g.fillRect(x + 2, y + 2, tile - 4, tile - 4);
                for (int i = 0; i < 2400; i++) {
                    int gx = x + rng.nextInt(tile);
                    int gy = y + rng.nextInt(tile);
                    int v = base - 5 + rng.nextInt(15);
                    g.setColor(new Color(v, v + 8, v + 14, 155));
                    g.fillRect(gx, gy, 2, 2);
                }
                g.setColor(new Color(20, 26, 32));
                g.setStroke(new BasicStroke(2.2f));
                g.drawRect(x + 1, y + 1, tile - 2, tile - 2);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    // =========================================================================
    // ARCHITECTURAL WALLS (CONCRETE, PLASTER, ACOUSTIC WALNUT SLATS)
    // =========================================================================

    /** Architectural board-formed dark concrete wall texture. */
    public static Texture2D createConcreteWallTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(60, 64, 70));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(909);
        int panelH = 256;
        for (int py = 0; py < size; py += panelH) {
            int shade = rng.nextInt(10) - 5;
            g.setColor(new Color(60 + shade, 64 + shade, 70 + shade));
            g.fillRect(0, py, size, panelH);

            for (int s = 0; s < 42; s++) {
                int sx = rng.nextInt(size);
                int sw = 16 + rng.nextInt(64);
                int sv = 50 + rng.nextInt(24);
                g.setColor(new Color(sv, sv + 3, sv + 6, 28));
                g.fillRect(sx, py, sw, panelH);
            }
        }

        for (int i = 0; i < 55000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 44 + rng.nextInt(34);
            g.setColor(new Color(v, v + 2, v + 5, 115));
            g.fillRect(x, y, 2, 2);
        }

        for (int py = 0; py < size; py += panelH) {
            g.setColor(new Color(30, 33, 38, 195));
            g.setStroke(new BasicStroke(2.6f));
            g.drawLine(0, py, size, py);
            g.setColor(new Color(86, 90, 96, 68));
            g.drawLine(0, py + 2, size, py + 2);
            for (int tx = 128; tx < size; tx += 256) {
                g.setColor(new Color(30, 33, 38, 180));
                g.fillOval(tx - 5, py + panelH / 2 - 5, 10, 10);
                g.setColor(new Color(84, 88, 94, 90));
                g.drawOval(tx - 5, py + panelH / 2 - 5, 10, 10);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Concrete wall normal map matching panel joints, tie-rod dimples, & micro concrete pitting. */
    public static Texture2D createConcreteNormalMap() {
        int size = 512;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(185, 185, 185));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(910);
        for (int i = 0; i < 24000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 152 + rng.nextInt(54);
            g.setColor(new Color(v, v, v));
            g.fillRect(x, y, 2, 2);
        }
        int panelH = 128;
        for (int py = 0; py < size; py += panelH) {
            g.setColor(new Color(62, 62, 62));
            g.fillRect(0, py, size, 2);
            for (int tx = 64; tx < size; tx += 128) {
                g.setColor(new Color(68, 68, 68));
                g.fillOval(tx - 3, py + panelH / 2 - 3, 6, 6);
            }
        }
        g.dispose();
        return heightMapToNormalTexture(h, 2.0f, true);
    }

    /** Packed AO/Roughness/Metallic map for architectural board-formed concrete walls. */
    public static Texture2D createConcreteMRMap() {
        int size = 512;
        int panelH = 128;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(911);
        for (int y = 0; y < size; y++) {
            int ly = y % panelH;
            boolean seam = (ly <= 1);
            for (int x = 0; x < size; x++) {
                float ao = seam ? 0.56f : 1.0f;
                float patch = (float) (Math.sin(x * 0.04) * Math.cos(y * 0.05) * 0.05);
                float rough = clamp01(0.84f + patch + (rng.nextFloat() - 0.5f) * 0.08f);
                putMR(buf, ao, rough, 0.02f);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Vertical acoustic walnut wood slats over dark acoustic felt backing. */
    public static Texture2D createWoodSlatWallTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(14, 15, 18));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(612);
        int pitch = 64;
        int slatW = 44;
        for (int sx = 0; sx < size; sx += pitch) {
            int delta = rng.nextInt(18) - 9;
            int r = 126 + delta;
            int gr = 82 + delta / 2;
            int b = 48 + delta / 3;
            g.setPaint(new GradientPaint(sx, 0, new Color(r + 10, gr + 7, b + 5),
                    sx + slatW, 0, new Color(r - 14, gr - 10, b - 6)));
            g.fillRect(sx, 0, slatW, size);

            // Fine vertical walnut wood grain
            g.setColor(new Color(58, 34, 18, 65));
            for (int l = 0; l < 12; l++) {
                int lx = sx + 2 + rng.nextInt(slatW - 4);
                g.drawLine(lx, 0, lx, size);
            }
            g.setColor(new Color(12, 12, 14));
            g.fillRect(sx + slatW, 0, 2, size);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createWoodSlatNormalMap() {
        int size = 512;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(32, 32, 32));
        g.fillRect(0, 0, size, size);
        int pitch = 32;
        int slatW = 22;
        for (int sx = 0; sx < size; sx += pitch) {
            g.setColor(new Color(165, 165, 165));
            g.fillRect(sx, 0, slatW, size);
            g.setColor(new Color(235, 235, 235));
            g.fillRect(sx + 2, 0, slatW - 4, size);
        }
        g.dispose();
        return heightMapToNormalTexture(h, 2.8f, true);
    }

    /** Packed AO/Roughness/Metallic map for wood slat walls: deep dark shadow AO in acoustic felt grooves. */
    public static Texture2D createWoodSlatMRMap() {
        int size = 512;
        int pitch = 32;
        int slatW = 22;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(613);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int lx = x % pitch;
                boolean felt = (lx >= slatW);
                float ao = felt ? 0.22f : ((lx <= 1 || lx >= slatW - 2) ? 0.72f : 1.0f);
                float rough = felt ? 0.96f : clamp01(0.46f + (rng.nextFloat() - 0.5f) * 0.08f);
                putMR(buf, ao, rough, 0.02f);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    public static Texture2D createWallPlasterTexture() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(214, 218, 224));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(505);
        for (int i = 0; i < 28000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 198 + rng.nextInt(32);
            g.setColor(new Color(v, v + 2, v + 4));
            g.fillRect(x, y, 2, 2);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createWallPlasterNormalMap() {
        int size = 256;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(128, 128, 128));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(506);
        for (int i = 0; i < 14000; i++) {
            int v = 112 + rng.nextInt(32);
            g.setColor(new Color(v, v, v));
            g.fillRect(rng.nextInt(size), rng.nextInt(size), 2, 2);
        }
        g.dispose();
        return heightMapToNormalTexture(h, 0.9f, true);
    }

    // =========================================================================
    // EQUIPMENT METALS, POWDER-COAT, VULCANIZED RUBBER, LEATHER & FABRICS
    // =========================================================================

    /** Micro-pebbled commercial gym powder-coated steel albedo (eliminates flat untextured frames!). */
    public static Texture2D createPowderCoatAlbedo(Color base) {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(base);
        g.fillRect(0, 0, size, size);
        Random rng = new Random(base.getRGB() ^ 0x3A17);
        for (int i = 0; i < 36000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int d = rng.nextInt(14) - 7;
            int r = clampByte(base.getRed() + d);
            int gr = clampByte(base.getGreen() + d);
            int b = clampByte(base.getBlue() + d);
            g.setColor(new Color(r, gr, b, 150));
            g.fillRect(x, y, 2, 2);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Commercial electrostatic powder-coat fine hammered micro-grain normal map. */
    public static Texture2D createPowderCoatNormalMap() {
        int size = 256;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(128, 128, 128));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(4411);
        for (int i = 0; i < 20000; i++) {
            int v = 96 + rng.nextInt(64);
            g.setColor(new Color(v, v, v));
            g.fillOval(rng.nextInt(size), rng.nextInt(size), 3, 3);
        }
        g.dispose();
        return heightMapToNormalTexture(h, 1.15f, true);
    }

    /** Packed AO/Roughness/Metallic map for commercial powder-coated frames. */
    public static Texture2D createPowderCoatMRMap(float metallic, float baseRough) {
        int size = 256;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(4412 + Math.round(baseRough * 100));
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float micro = (rng.nextFloat() - 0.5f) * 0.10f;
                float smudge = (float) (Math.sin(x * 0.09) * Math.cos(y * 0.08) * 0.035);
                putMR(buf, 0.96f + micro * 0.25f, clamp01(baseRough + micro + smudge), metallic);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Fine directional brushed metal albedo (stainless steel, gunmetal, anodized aluminum, brass). */
    public static Texture2D createBrushedMetalAlbedo(Color base) {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(base);
        g.fillRect(0, 0, size, size);
        Random rng = new Random(base.getRGB() ^ 0x7711);
        for (int y = 0; y < size; y++) {
            int d = rng.nextInt(18) - 9;
            g.setColor(new Color(
                    clampByte(base.getRed() + d),
                    clampByte(base.getGreen() + d),
                    clampByte(base.getBlue() + d), 110));
            g.drawLine(0, y, size, y);
        }
        // Subtle short directional machining streaks
        for (int i = 0; i < 1600; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int len = 24 + rng.nextInt(96);
            int d = rng.nextInt(26) - 13;
            g.setColor(new Color(
                    clampByte(base.getRed() + d),
                    clampByte(base.getGreen() + d),
                    clampByte(base.getBlue() + d), 85));
            g.drawLine(x, y, Math.min(size - 1, x + len), y);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Fine horizontal brushed metal normal map. */
    public static Texture2D createBrushedMetalNormalMap() {
        int size = 256;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(128, 128, 128));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(7712);
        for (int y = 0; y < size; y++) {
            int v = 110 + rng.nextInt(36);
            g.setColor(new Color(v, v, v));
            g.drawLine(0, y, size, y);
        }
        g.dispose();
        return heightMapToNormalTexture(h, 0.85f, true);
    }

    /** Packed AO/Roughness/Metallic map for brushed metals with anisotropic streak sheen variation. */
    public static Texture2D createBrushedMetalMRMap(float metallic, float baseRough) {
        int size = 256;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(7713 + Math.round(baseRough * 100));
        for (int y = 0; y < size; y++) {
            float lineVar = (rng.nextFloat() - 0.5f) * 0.08f;
            for (int x = 0; x < size; x++) {
                float r = clamp01(baseRough + lineVar + (rng.nextFloat() - 0.5f) * 0.03f);
                putMR(buf, 0.98f, r, metallic);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Heavy vulcanized stippled gym rubber albedo (deadlift drop pads, machine grips, dumbbell heads). */
    public static Texture2D createRubberGripAlbedo(Color base) {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(base);
        g.fillRect(0, 0, size, size);
        Random rng = new Random(base.getRGB() ^ 0x9933);
        for (int i = 0; i < 42000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int d = rng.nextInt(16) - 8;
            g.setColor(new Color(
                    clampByte(base.getRed() + d),
                    clampByte(base.getGreen() + d),
                    clampByte(base.getBlue() + d), 165));
            g.fillRect(x, y, 2, 2);
        }
        // Fine molded anti-slip diamond micro-grid
        g.setColor(new Color(0, 0, 0, 36));
        for (int k = 0; k < size; k += 16) {
            g.drawLine(k, 0, size, size - k);
            g.drawLine(0, k, size - k, size);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Stippled vulcanized anti-slip rubber normal map. */
    public static Texture2D createRubberGripNormalMap() {
        int size = 256;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(120, 120, 120));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(9934);
        for (int y = 0; y < size; y += 8) {
            for (int x = 0; x < size; x += 8) {
                int ox = (y / 8) % 2 == 0 ? 0 : 4;
                int v = 185 + rng.nextInt(30);
                g.setColor(new Color(v, v, v));
                g.fillOval((x + ox) % size, y, 5, 5);
            }
        }
        g.dispose();
        return heightMapToNormalTexture(h, 1.55f, true);
    }

    /** Packed AO/Roughness/Metallic map for vulcanized matte gym rubber. */
    public static Texture2D createRubberGripMRMap(float baseRough) {
        int size = 256;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(9935);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float micro = (rng.nextFloat() - 0.5f) * 0.12f;
                putMR(buf, 0.92f + micro * 0.35f, clamp01(baseRough + micro), 0.02f);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Commercial ribbed treadmill running belt texture with crisp safety edge stripes. */
    public static Texture2D createTreadmillBeltAlbedo() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        g.setColor(new Color(26, 28, 32));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(3141);
        for (int i = 0; i < 24000; i++) {
            int v = 22 + rng.nextInt(18);
            g.setColor(new Color(v, v + 1, v + 2, 160));
            g.fillRect(rng.nextInt(size), rng.nextInt(size), 2, 2);
        }
        // Subtle horizontal anti-slip traction ribs
        g.setColor(new Color(14, 15, 18, 120));
        for (int y = 0; y < size; y += 12) {
            g.drawLine(0, y, size, y);
        }
        // Commercial amber-white edge track markings
        g.setColor(new Color(214, 146, 54, 180));
        g.fillRect(18, 0, 8, size);
        g.fillRect(size - 26, 0, 8, size);
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Woven terry / ballistic nylon fabric texture for towels & gym duffel bags. */
    public static Texture2D createFabricMicrofiberAlbedo(Color base) {
        int size = 256;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(base);
        g.fillRect(0, 0, size, size);
        Random rng = new Random(base.getRGB() ^ 0x11CE);
        for (int y = 0; y < size; y += 2) {
            for (int x = 0; x < size; x += 2) {
                int weave = (((x / 2) + (y / 2)) & 1) == 0 ? 7 : -7;
                int d = weave + rng.nextInt(9) - 4;
                g.setColor(new Color(
                        clampByte(base.getRed() + d),
                        clampByte(base.getGreen() + d),
                        clampByte(base.getBlue() + d)));
                g.fillRect(x, y, 2, 2);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createFabricMicrofiberNormalMap() {
        int size = 256;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        for (int y = 0; y < size; y += 2) {
            for (int x = 0; x < size; x += 2) {
                int v = (((x / 2) + (y / 2)) & 1) == 0 ? 175 : 95;
                g.setColor(new Color(v, v, v));
                g.fillRect(x, y, 2, 2);
            }
        }
        g.dispose();
        return heightMapToNormalTexture(h, 1.35f, true);
    }

    /** Organic layered foliage albedo for indoor planters & outdoor park trees. */
    public static Texture2D createFoliageAlbedo() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        g.setColor(new Color(38, 76, 36));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(5150);
        for (int i = 0; i < 1600; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int w = 10 + rng.nextInt(22);
            int h = 6 + rng.nextInt(14);
            int shade = rng.nextInt(44) - 18;
            g.setColor(new Color(
                    clampByte(46 + shade / 2),
                    clampByte(96 + shade),
                    clampByte(42 + shade / 3), 215));
            g.fillOval(x - w / 2, y - h / 2, w, h);
            g.setColor(new Color(clampByte(68 + shade / 2), clampByte(126 + shade), clampByte(52 + shade / 3), 120));
            g.drawLine(x - w / 3, y, x + w / 3, y);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    public static Texture2D createFoliageNormalMap() {
        int size = 256;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(95, 95, 95));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(5151);
        for (int i = 0; i < 900; i++) {
            int v = 135 + rng.nextInt(95);
            g.setColor(new Color(v, v, v));
            g.fillOval(rng.nextInt(size), rng.nextInt(size), 12 + rng.nextInt(14), 8 + rng.nextInt(10));
        }
        g.dispose();
        return heightMapToNormalTexture(h, 2.2f, true);
    }

    /** Natural organic tree bark texture for outdoor courtyard tree trunks. */
    public static Texture2D createBarkAlbedo() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(74, 54, 38));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(5152);
        for (int i = 0; i < 420; i++) {
            int x = rng.nextInt(size);
            int w = 4 + rng.nextInt(12);
            int d = rng.nextInt(28) - 14;
            g.setColor(new Color(clampByte(74 + d), clampByte(54 + d), clampByte(38 + d), 150));
            g.fillRect(x, 0, w, size);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Synthetic gym leather grain normal map for benches, seats, pads, and heavy bags. */
    public static Texture2D createLeatherNormalMap() {
        int size = 512;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(140, 140, 140));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(717);
        for (int i = 0; i < 38000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 112 + rng.nextInt(56);
            g.setColor(new Color(v, v, v));
            g.fillOval(x, y, 4, 4);
        }
        // Subtle stitch indentation grooves along bolsters matching stitched leather albedo
        g.setColor(new Color(52, 52, 52));
        g.fillRect(45, 0, 3, size);
        g.fillRect(size - 48, 0, 3, size);
        g.dispose();
        return heightMapToNormalTexture(h, 1.55f, true);
    }

    /** Packed AO/Roughness/Metallic map for commercial stitched upholstery leather. */
    public static Texture2D createStitchedLeatherMRMap() {
        int size = 512;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(718);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean stitch = (Math.abs(x - 46) <= 2 || Math.abs(x - (size - 46)) <= 2);
                float bolster = (x < 54 || x > size - 54) ? 0.86f : 1.0f;
                float ao = stitch ? 0.56f : bolster;
                float rough = stitch ? 0.82f : clamp01(0.42f + (rng.nextFloat() - 0.5f) * 0.10f);
                putMR(buf, ao, rough, 0.03f);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Stitched commercial gym leather upholstery texture with fine pebble grain and side seam lines. */
    public static Texture2D createStitchedLeatherAlbedo(Color leatherBase, Color stitchColor) {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        g.setColor(leatherBase);
        g.fillRect(0, 0, size, size);

        Random rng = new Random(leatherBase.getRGB() ^ 0x55AA);
        for (int i = 0; i < 34000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int d = rng.nextInt(14) - 7;
            g.setColor(new Color(
                    clampByte(leatherBase.getRed() + d),
                    clampByte(leatherBase.getGreen() + d),
                    clampByte(leatherBase.getBlue() + d), 165));
            g.fillOval(x, y, 3, 3);
        }

        // Subtle side bolster curvature shading
        g.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 62), 54, 0, new Color(0, 0, 0, 0)));
        g.fillRect(0, 0, 54, size);
        g.setPaint(new GradientPaint(size - 54, 0, new Color(0, 0, 0, 0), size, 0, new Color(0, 0, 0, 62)));
        g.fillRect(size - 54, 0, 54, size);

        // Crisp double-row contrast stitch seams along bolster edges
        float[] dash = {8f, 6f};
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, dash, 0f));
        g.setColor(stitchColor);
        g.drawLine(46, 0, 46, size);
        g.drawLine(size - 46, 0, size - 46, size);

        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    // =========================================================================
    // OLYMPIC WEIGHT PLATES (1024x1024), KNURLED BARBELLS & DUMBBELL CAPS
    // =========================================================================

    /**
     * Ultra-crisp 1024x1024 embossed Olympic competition bumper plate albedo map with sharp
     * weight markings (5/10/15/20/25 KG), machined brushed-steel hub flange, rivets, and fine vulcanized grain.
     */
    public static Texture2D createWeightPlateAlbedo(int kg, Color baseColor, Color textColor) {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        int cx = size / 2;
        int cy = size / 2;
        int r = size / 2;

        g.setColor(baseColor);
        g.fillRect(0, 0, size, size);

        // Fine vulcanized competition rubber / cast iron grain
        Random rng = new Random(kg * 97 + 13);
        for (int i = 0; i < 65000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int delta = rng.nextInt(18) - 9;
            g.setColor(new Color(
                    clampByte(baseColor.getRed() + delta),
                    clampByte(baseColor.getGreen() + delta),
                    clampByte(baseColor.getBlue() + delta), 145));
            g.fillRect(x, y, 2, 2);
        }

        // Recessed inner dish shading + outer raised bumper rim bevel
        g.setColor(new Color(0, 0, 0, 62));
        g.fillOval(cx - (int) (r * 0.84f), cy - (int) (r * 0.84f), (int) (r * 1.68f), (int) (r * 1.68f));

        // Subtle radial brushed sheen inside dish
        g.setStroke(new BasicStroke(8f));
        g.setColor(new Color(255, 255, 255, 42));
        g.drawOval(cx - (int) (r * 0.90f), cy - (int) (r * 0.90f), (int) (r * 1.80f), (int) (r * 1.80f));
        g.setStroke(new BasicStroke(7f));
        g.setColor(new Color(0, 0, 0, 130));
        g.drawOval(cx - (int) (r * 0.83f), cy - (int) (r * 0.83f), (int) (r * 1.66f), (int) (r * 1.66f));

        // Molded radial structural grip ribs on left & right flanks
        g.setStroke(new BasicStroke(16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0, 0, 0, 75));
        g.drawLine(cx - (int) (r * 0.74f), cy, cx - (int) (r * 0.42f), cy);
        g.drawLine(cx + (int) (r * 0.42f), cy, cx + (int) (r * 0.74f), cy);
        g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(textColor.getRed(), textColor.getGreen(), textColor.getBlue(), 165));
        g.drawLine(cx - (int) (r * 0.72f), cy - 3, cx - (int) (r * 0.44f), cy - 3);
        g.drawLine(cx + (int) (r * 0.44f), cy - 3, cx + (int) (r * 0.72f), cy - 3);

        // Razor-sharp embossed top & bottom weight markings
        String kgLabel = kg + " KG";
        Font numFont = new Font("Impact", Font.BOLD, kg >= 10 ? 148 : 156);
        drawOutlinedCenteredText(g, numFont, kgLabel, size, cy - 168, textColor, new Color(10, 12, 16, 220), 11f);

        Font brandFont = new Font("SansSerif", Font.BOLD, 68);
        drawOutlinedCenteredText(g, brandFont, "IRON TITAN", size, cy + 248, textColor, new Color(10, 12, 16, 205), 8f);

        Font subFont = new Font("SansSerif", Font.BOLD, 42);
        drawCenteredText(g, kgLabel + "  •  OLYMPIC", size, cy + 314,
                new Color(textColor.getRed(), textColor.getGreen(), textColor.getBlue(), 220), new Color(0, 0, 0, 150));

        // Machined brushed steel center collar flange around the 50mm bore
        int hubR = (int) (r * 0.255f);
        g.setPaint(new GradientPaint(cx - hubR, cy - hubR, new Color(216, 220, 228),
                cx + hubR, cy + hubR, new Color(118, 124, 134)));
        g.fillOval(cx - hubR, cy - hubR, hubR * 2, hubR * 2);
        // Turned lathe concentric machining rings on steel hub
        g.setStroke(new BasicStroke(2f));
        for (int rr = hubR - 8; rr > (int) (r * 0.12f); rr -= 10) {
            g.setColor(new Color(255, 255, 255, 24));
            g.drawOval(cx - rr, cy - rr, rr * 2, rr * 2);
        }
        g.setColor(new Color(38, 42, 48));
        g.setStroke(new BasicStroke(8f));
        g.drawOval(cx - hubR, cy - hubR, hubR * 2, hubR * 2);

        // Machined hex socket flange bolts on the steel hub ring
        for (int b = 0; b < 6; b++) {
            double ang = Math.toRadians(30 + b * 60);
            int bx = (int) (cx + Math.cos(ang) * (hubR * 0.72));
            int by = (int) (cy + Math.sin(ang) * (hubR * 0.72));
            g.setColor(new Color(44, 48, 54));
            g.fillOval(bx - 10, by - 10, 20, 20);
            g.setColor(new Color(185, 190, 198));
            g.setStroke(new BasicStroke(2.5f));
            g.drawOval(bx - 10, by - 10, 20, 20);
        }

        g.dispose();
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    /** 512x512 OpenGL (+Y) embossed normal map for Olympic weight plates (crisp relief, lean VRAM). */
    public static Texture2D createWeightPlateNormalMap(int kg) {
        int size = 512;
        BufferedImage heightImg = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = heightImg.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int cx = size / 2;
        int cy = size / 2;
        int r = size / 2;

        g.setColor(new Color(224, 224, 224));
        g.fillRect(0, 0, size, size);
        g.setColor(new Color(102, 102, 102));
        g.fillOval(cx - (int) (r * 0.84f), cy - (int) (r * 0.84f), (int) (r * 1.68f), (int) (r * 1.68f));

        Random rng = new Random(kg * 131 + 7);
        for (int i = 0; i < 12000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 92 + rng.nextInt(24);
            g.setColor(new Color(v, v, v));
            g.fillRect(x, y, 2, 2);
        }
        g.setColor(new Color(196, 196, 196));
        g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(cx - (int) (r * 0.72f), cy, cx - (int) (r * 0.44f), cy);
        g.drawLine(cx + (int) (r * 0.44f), cy, cx + (int) (r * 0.72f), cy);

        g.setColor(new Color(240, 240, 240));
        g.setFont(new Font("Impact", Font.BOLD, kg >= 10 ? 74 : 78));
        drawCenteredText(g, kg + " KG", size, cy - 84, new Color(240, 240, 240), new Color(0, 0, 0, 0));
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        drawCenteredText(g, "IRON TITAN", size, cy + 124, new Color(224, 224, 224), new Color(0, 0, 0, 0));

        int hubR = (int) (r * 0.255f);
        g.setColor(new Color(208, 208, 208));
        g.fillOval(cx - hubR, cy - hubR, hubR * 2, hubR * 2);
        for (int b = 0; b < 6; b++) {
            double ang = Math.toRadians(30 + b * 60);
            int bx = (int) (cx + Math.cos(ang) * (hubR * 0.72));
            int by = (int) (cy + Math.sin(ang) * (hubR * 0.72));
            g.setColor(new Color(70, 70, 70));
            g.fillOval(bx - 5, by - 5, 10, 10);
        }
        g.dispose();
        return heightMapToNormalTexture(heightImg, 2.8f, false);
    }

    /**
     * Packed AO(R) + Roughness(G) + Metallic(B) map for Olympic weight plates:
     * Gives real brushed chrome-steel hub (Metallic=0.90, Roughness=0.22) contrasting against
     * matte vulcanized bumper rubber (Metallic=0.04, Roughness=0.58) with recessed dish AO!
     */
    public static Texture2D createWeightPlateMRMap(int kg) {
        int size = 512;
        float half = size * 0.5f;
        boolean castIron5 = (kg == 5);
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(kg * 521 + 19);

        for (int y = 0; y < size; y++) {
            float dy = (y + 0.5f - half) / half;
            for (int x = 0; x < size; x++) {
                float dx = (x + 0.5f - half) / half;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);

                float ao;
                float rough;
                float metal;
                if (dist <= 0.255f) {
                    // Machined brushed steel center flange
                    ao = (dist > 0.235f) ? 0.65f : 0.96f;
                    rough = 0.22f + (rng.nextFloat() - 0.5f) * 0.06f;
                    metal = 0.92f;
                } else if (dist <= 0.84f) {
                    // Recessed dish with soft rim crevice AO
                    float rimDist = Math.abs(dist - 0.83f);
                    float hubDist = Math.abs(dist - 0.265f);
                    ao = 0.92f;
                    if (rimDist < 0.045f) ao *= 0.66f + 0.34f * (rimDist / 0.045f);
                    if (hubDist < 0.035f) ao *= 0.68f + 0.32f * (hubDist / 0.035f);
                    rough = (castIron5 ? 0.44f : 0.58f) + (rng.nextFloat() - 0.5f) * 0.10f;
                    metal = castIron5 ? 0.62f : 0.05f;
                } else {
                    // Raised protective rubber bumper rim
                    ao = 1.0f;
                    rough = (castIron5 ? 0.40f : 0.54f) + (rng.nextFloat() - 0.5f) * 0.08f;
                    metal = castIron5 ? 0.68f : 0.04f;
                }
                putMR(buf, ao, clamp01(rough), metal);
            }
        }
        buf.flip();
        Image jmeImg = new Image(Image.Format.RGBA8, size, size, buf, null, ColorSpace.Linear);
        MipMapGenerator.generateMipMaps(jmeImg);
        Texture2D tex = new Texture2D(jmeImg);
        tex.setWrap(Texture.WrapMode.Clamp);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    /** High-res 512x512 diamond-pattern knurled steel barbell / dumbbell grip albedo texture. */
    public static Texture2D createKnurledMetalAlbedo() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(124, 128, 136));
        g.fillRect(0, 0, size, size);
        int step = 8;
        for (int y = 0; y < size; y += step) {
            for (int x = 0; x < size; x += step) {
                g.setColor(new Color(52, 55, 62));
                g.drawLine(x, y, x + step, y + step);
                g.drawLine(x + step, y, x, y + step);
                g.setColor(new Color(192, 198, 208));
                g.fillRect(x + step / 2 - 1, y + step / 2 - 1, 3, 3);
            }
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Crisp 512x512 diamond knurling tangent-space normal map. */
    public static Texture2D createKnurledMetalNormalMap() {
        int size = 512;
        BufferedImage hImg = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = hImg.createGraphics();
        g.setColor(new Color(55, 55, 55));
        g.fillRect(0, 0, size, size);
        int step = 8;
        for (int y = 0; y < size; y += step) {
            for (int x = 0; x < size; x += step) {
                g.setColor(new Color(235, 235, 235));
                int[] px = {x + step / 2, x + step - 1, x + step / 2, x + 1};
                int[] py = {y + 1, y + step / 2, y + step - 1, y + step / 2};
                g.fillPolygon(px, py, 4);
            }
        }
        g.dispose();
        return heightMapToNormalTexture(hImg, 3.0f, true);
    }

    /** Packed AO/Roughness/Metallic map for diamond-knurled barbells (shiny peaks, matte AO valleys). */
    public static Texture2D createKnurledMetalMRMap() {
        int size = 256;
        int step = 8;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        for (int y = 0; y < size; y++) {
            int dy = Math.abs((y % step) - step / 2);
            for (int x = 0; x < size; x++) {
                int dx = Math.abs((x % step) - step / 2);
                float peak = clamp01(1.0f - (dx + dy) / (float) (step / 2));
                float ao = 0.45f + 0.55f * peak;
                float rough = 0.58f - 0.34f * peak;
                float metal = 0.72f + 0.22f * peak;
                putMR(buf, ao, rough, metal);
            }
        }
        return finishLinearRepeatedMR(buf, size, size);
    }

    /** Sharp 512x512 engraved dumbbell end-cap medallion texture displaying readable weight in KG. */
    public static Texture2D createDumbbellCapTexture(int kg) {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        int cy = size / 2;
        g.setColor(new Color(24, 26, 30));
        g.fillRect(0, 0, size, size);
        g.setPaint(new GradientPaint(48, 48, new Color(184, 190, 200), size - 48, size - 48, new Color(92, 96, 106)));
        g.fillOval(36, 36, size - 72, size - 72);
        g.setColor(new Color(22, 24, 28));
        g.fillOval(68, 68, size - 136, size - 136);
        g.setColor(new Color(216, 56, 46));
        g.setStroke(new BasicStroke(11f));
        g.drawOval(72, 72, size - 144, size - 144);

        g.setFont(new Font("Impact", Font.BOLD, 172));
        drawCenteredText(g, String.valueOf(kg), size, cy + 32, new Color(244, 246, 250), Color.BLACK);
        g.setFont(new Font("SansSerif", Font.BOLD, 68));
        drawCenteredText(g, "KG", size, cy + 124, new Color(238, 168, 68), Color.BLACK);
        g.dispose();
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    /** Crisp 512x256 commercial strength machine specification, seat-scale & safety placard. */
    public static Texture2D createEquipmentSpecPlaqueTexture() {
        int w = 512;
        int h = 256;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        g.setPaint(new GradientPaint(0, 0, new Color(24, 28, 36), w, h, new Color(16, 18, 24)));
        g.fillRoundRect(0, 0, w, h, 14, 14);
        g.setColor(new Color(142, 152, 168));
        g.setStroke(new BasicStroke(5f));
        g.drawRoundRect(5, 5, w - 10, h - 10, 12, 12);

        g.setColor(new Color(196, 44, 40));
        g.fillRect(14, 16, 12, 46);
        g.setFont(resolveModernFont(FontRole.DISPLAY_BOLD, 30f, 0.06f));
        g.setColor(new Color(242, 246, 250));
        g.drawString("IRON TITAN PRO", 38, 48);
        g.setFont(resolveModernFont(FontRole.SUPPORT_SEMIBOLD, 14f, 0.14f));
        g.setColor(new Color(218, 166, 72));
        g.drawString("COMMERCIAL SERIES", 308, 46);

        g.setColor(new Color(255, 255, 255, 42));
        g.fillRect(16, 74, w - 32, 2);

        g.setColor(new Color(32, 38, 48));
        g.fillRoundRect(18, 90, 146, 114, 10, 10);
        g.setColor(new Color(218, 62, 54));
        g.fillOval(56, 104, 70, 32);
        g.setColor(new Color(168, 178, 192));
        g.fillOval(76, 94, 30, 18);
        g.fillRoundRect(68, 138, 46, 54, 10, 10);

        g.setFont(resolveModernFont(FontRole.SUPPORT_SEMIBOLD, 16f, 0.06f));
        g.setColor(new Color(224, 232, 242));
        g.drawString("1. ADJUST SEAT & PADS", 184, 114);
        g.drawString("2. LOCK SELECTOR PIN", 184, 144);
        g.drawString("3. CONTROL FULL RANGE", 184, 174);

        for (int i = 1; i <= 5; i++) {
            int bx = 184 + (i - 1) * 58;
            g.setColor(i == 3 ? new Color(218, 166, 72) : new Color(46, 54, 68));
            g.fillRoundRect(bx, 188, 46, 22, 6, 6);
            g.setFont(resolveModernFont(FontRole.DISPLAY_BOLD, 14f, 0.04f));
            g.setColor(i == 3 ? new Color(18, 20, 24) : new Color(212, 220, 232));
            g.drawString(String.valueOf(i), bx + 18, 205);
        }

        g.setFont(resolveModernFont(FontRole.BODY_CLEAN, 12f, 0.08f));
        g.setColor(new Color(148, 158, 174));
        g.drawString("MAX LOAD 180 KG  •  INSPECT CABLE & PIN BEFORE USE", 24, 236);

        g.dispose();
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    // =========================================================================
    // RING CANVAS, SIGNAGE, DISPLAYS, CLOCKS, OUTDOOR PARK & POSTERS
    // =========================================================================

    public static Texture2D createRingMatTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        g.setColor(new Color(32, 52, 86));
        g.fillRect(0, 0, size, size);

        // Woven heavy boxing ring canvas grain
        g.setColor(new Color(44, 68, 108, 72));
        for (int i = 0; i < size; i += 6) {
            g.drawLine(i, 0, i, size);
            g.drawLine(0, i, size, i);
        }
        // Subtle canvas center footwork patina
        g.setPaint(new RadialGradientPaint(new Point2D.Float(size * 0.5f, size * 0.5f), size * 0.42f,
                new float[]{0f, 1f}, new Color[]{new Color(255, 255, 255, 16), new Color(0, 0, 0, 34)}));
        g.fillRect(0, 0, size, size);

        g.setColor(new Color(206, 58, 46, 215));
        g.setStroke(new BasicStroke(18f));
        g.drawOval(160, 160, size - 320, size - 320);
        g.setColor(new Color(232, 234, 240, 155));
        g.setStroke(new BasicStroke(6f));
        g.drawRect(56, 56, size - 112, size - 112);

        g.setFont(new Font("Impact", Font.BOLD, 92));
        drawCenteredText(g, "IRON TITAN", size, size / 2 - 12, new Color(238, 240, 246, 185), new Color(18, 26, 44, 130));
        g.setFont(new Font("SansSerif", Font.BOLD, 44));
        drawCenteredText(g, "COMBAT ARENA", size, size / 2 + 54, new Color(236, 166, 72, 195), new Color(18, 26, 44, 130));
        g.dispose();
        return toClampTexture(img);
    }

    /** Premium commercial gym flagship branding plaque for the Reception feature wall (2048x512, 4:1). */
    public static Texture2D createLogoMuralTexture() {
        int w = 2048;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        // Deep architectural matte obsidian charcoal backdrop with subtle top-to-bottom lighting gradient
        g.setPaint(new LinearGradientPaint(
                0, 0, 0, h,
                new float[]{0f, 0.50f, 1f},
                new Color[]{new Color(18, 20, 26), new Color(13, 15, 20), new Color(20, 22, 28)}
        ));
        g.fillRect(0, 0, w, h);

        // Ultra-subtle brushed metallic horizontal micro-grain
        g.setColor(new Color(255, 255, 255, 5));
        for (int y = 0; y < h; y += 6) {
            g.drawLine(0, y, w, y);
        }

        // Refined architectural metallic hairline perimeter + subtle corner registration ticks
        Color gymRed = new Color(214, 46, 42);
        Color metallic = new Color(120, 128, 142);
        g.setColor(new Color(58, 64, 76));
        g.setStroke(new BasicStroke(4f));
        g.drawRect(22, 22, w - 44, h - 44);

        // Signature architectural red vertical edge accents + crisp corner brackets
        g.setColor(gymRed);
        g.fillRect(22, 86, 10, h - 172);
        g.fillRect(w - 32, 86, 10, h - 172);
        drawCornerBrackets(g, 38, 38, w - 76, h - 76, 36, 4f, metallic);

        // Monumental modern athletic brand wordmark
        Font titleFont = resolveModernFont(FontRole.DISPLAY_BOLD, 168f, 0.08f);
        titleFont = fitFontToWidth(g, titleFont, "IRON TITAN FITNESS", w - 190, 96f);
        g.setFont(titleFont);
        drawCenteredText(g, "IRON TITAN FITNESS", w, 262, new Color(246, 248, 252), new Color(0, 0, 0, 190));

        // Precision centered crimson-to-metallic architectural rule bar
        int barW = 920;
        g.setPaint(new GradientPaint(w / 2f - barW * 0.5f, 306, gymRed, w / 2f + barW * 0.5f, 306, new Color(218, 160, 72)));
        g.fillRect(w / 2 - barW / 2, 306, barW, 6);

        // Clean wide-tracked modern commercial sub-branding
        String sub = "COMMERCIAL BODYBUILDING   •   STRENGTH   •   PERFORMANCE";
        Font subFont = resolveModernFont(FontRole.SUPPORT_SEMIBOLD, 46f, 0.14f);
        subFont = fitFontToWidth(g, subFont, sub, w - 210, 30f);
        g.setFont(subFont);
        drawCenteredText(g, sub, w, 396, new Color(204, 210, 222), new Color(0, 0, 0, 170));

        g.dispose();
        return toCrispSignageTexture(img, "Signage_ReceptionLogo");
    }

    /** Ultra-sharp modern commercial zone wayfinding plaque (default 4:1 aspect). */
    public static Texture2D createZoneSignTexture(String title, String subtitle, Color accent) {
        return createZoneSignTexture(title, subtitle, accent, 4.0f);
    }

    /**
     * Aspect-matched, power-of-two architectural zone wayfinding plaque.
     * Uses exact logical-canvas scaling so FontMetrics, centering, margins, and borders
     * remain 100% undistorted across wide lintel banners (6:1..8:1), standard wall plaques
     * (4:1..5:1), and compact reception stands (1.5:1..2.5:1).
     */
    public static Texture2D createZoneSignTexture(String title, String subtitle, Color accent, float quadAspect) {
        float clampedAspect = Math.max(1.25f, Math.min(8.5f, quadAspect));
        int w;
        int h;
        if (clampedAspect >= 6.0f) {
            w = 2048;
            h = 256;
        } else if (clampedAspect <= 2.4f) {
            w = 1024;
            h = 512;
        } else {
            w = 2048;
            h = 512;
        }
        // Render in exact quad-aspect logical coordinates scaled smoothly to power-of-two texture dimensions
        int logicalW = Math.max(256, Math.round(h * clampedAspect));

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        g.scale((double) w / (double) logicalW, 1.0);

        // Clean matte obsidian charcoal background
        g.setPaint(new LinearGradientPaint(
                0, 0, 0, h,
                new float[]{0f, 1f},
                new Color[]{new Color(18, 21, 27), new Color(12, 14, 19)}
        ));
        g.fillRect(0, 0, logicalW, h);

        // Subtle metallic hairline perimeter border (uniform thickness in world space!)
        int pad = Math.max(12, h / 28);
        g.setColor(new Color(62, 68, 80));
        g.setStroke(new BasicStroke(Math.max(3f, h / 110f)));
        g.drawRect(pad, pad, logicalW - pad * 2, h - pad * 2);

        // Signature architectural accent vertical bars on left & right edges
        int barW = Math.max(10, Math.min(20, logicalW / 72));
        Color cleanAccent = blendColor(accent, new Color(224, 54, 48), 0.18f);
        g.setColor(cleanAccent);
        g.fillRect(0, 0, barW, h);
        g.fillRect(logicalW - barW, 0, barW, h);

        // Top subtle hairline accent bar
        g.setColor(new Color(cleanAccent.getRed(), cleanAccent.getGreen(), cleanAccent.getBlue(), 190));
        g.fillRect(barW + pad, pad, logicalW - (barW + pad) * 2, Math.max(4, h / 96));

        int marginX = Math.max(48, logicalW / 14);
        int usableW = Math.max(120, logicalW - marginX * 2);
        String upperTitle = title.toUpperCase();
        String upperSub = subtitle.toUpperCase();

        // Main bold modern uppercase zone heading (exact FontMetrics width fit -> zero edge clipping!)
        float baseTitleSize = h * 0.36f;
        Font titleFont = resolveModernFont(FontRole.DISPLAY_CONDENSED, baseTitleSize, 0.06f);
        titleFont = fitFontToWidth(g, titleFont, upperTitle, usableW, h * 0.12f);
        g.setFont(titleFont);
        FontMetrics tfm = g.getFontMetrics();
        int titleY = Math.round(h * 0.43f + tfm.getAscent() * 0.36f);
        drawCenteredText(g, upperTitle, logicalW, titleY, new Color(246, 248, 252), new Color(0, 0, 0, 210));

        // Sleek horizontal precision divider rule between title and supporting tags
        int ruleY = Math.round(h * 0.625f);
        int ruleW = Math.min(usableW - 24, Math.round(logicalW * 0.62f));
        g.setColor(new Color(cleanAccent.getRed(), cleanAccent.getGreen(), cleanAccent.getBlue(), 215));
        g.fillRect((logicalW - ruleW) / 2, ruleY, ruleW, Math.max(3, h / 110));

        // Clean high-contrast tracked supporting subtitle
        float baseSubSize = h * 0.138f;
        Font subFont = resolveModernFont(FontRole.SUPPORT_SEMIBOLD, baseSubSize, 0.10f);
        subFont = fitFontToWidth(g, subFont, upperSub, usableW, h * 0.055f);
        g.setFont(subFont);
        FontMetrics sfm = g.getFontMetrics();
        int subY = Math.round(h * 0.81f + sfm.getAscent() * 0.34f);
        Color subColor = blendColor(accent.brighter(), new Color(230, 235, 242), 0.52f);
        drawCenteredText(g, upperSub, logicalW, subY, subColor, new Color(0, 0, 0, 190));

        g.dispose();
        return toCrispSignageTexture(img, "Signage_Zone_" + title.replaceAll("\\s+", "_"));
    }

    /** Ultra-crisp 1024x1024 modern gym analog wall clock dial texture. */
    public static Texture2D createWallClockFaceTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        int cx = size / 2;
        int cy = size / 2;
        int r = size / 2 - 28;

        g.setColor(new Color(0, 0, 0, 0));
        g.fillRect(0, 0, size, size);

        // Subtle recessed porcelain dial gradient
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), r,
                new float[]{0f, 0.85f, 1f},
                new Color[]{new Color(246, 247, 248), new Color(236, 238, 242), new Color(204, 208, 214)}));
        g.fillOval(cx - r, cy - r, r * 2, r * 2);

        g.setColor(new Color(28, 30, 34));
        g.setStroke(new BasicStroke(14f));
        g.drawOval(cx - r, cy - r, r * 2, r * 2);

        for (int i = 0; i < 60; i++) {
            double ang = Math.toRadians(i * 6.0 - 90.0);
            boolean major = (i % 5 == 0);
            int inner = major ? r - 68 : r - 36;
            int outer = r - 16;
            g.setStroke(new BasicStroke(major ? 14f : 5f));
            g.setColor(major ? new Color(22, 24, 28) : new Color(102, 108, 116));
            g.drawLine(
                    (int) (cx + Math.cos(ang) * inner),
                    (int) (cy + Math.sin(ang) * inner),
                    (int) (cx + Math.cos(ang) * outer),
                    (int) (cy + Math.sin(ang) * outer)
            );
        }

        g.setFont(new Font("SansSerif", Font.BOLD, 112));
        g.setColor(new Color(22, 24, 28));
        FontMetrics fm = g.getFontMetrics();
        String[] nums = {"12", "3", "6", "9"};
        double[] angles = {-90, 0, 90, 180};
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(angles[i]);
            int nx = (int) (cx + Math.cos(a) * (r - 136)) - fm.stringWidth(nums[i]) / 2;
            int ny = (int) (cy + Math.sin(a) * (r - 136)) + fm.getAscent() / 2 - 8;
            g.drawString(nums[i], nx, ny);
        }

        g.setFont(new Font("SansSerif", Font.BOLD, 42));
        drawCenteredText(g, "IRON TITAN", size, cy - 116, new Color(186, 86, 36), new Color(255, 255, 255, 0));

        g.dispose();
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    /** Crisp 1024x640 reception computer monitor check-in dashboard texture. */
    public static Texture2D createReceptionMonitorTexture() {
        int w = 1024;
        int h = 640;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        g.setColor(new Color(14, 20, 28));
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(26, 34, 46));
        g.fillRect(0, 0, w, 92);
        g.setColor(new Color(225, 134, 48));
        g.fillRect(0, 88, w, 6);
        g.setFont(new Font("SansSerif", Font.BOLD, 40));
        g.setColor(new Color(240, 244, 248));
        g.drawString("IRON TITAN  |  MEMBER CHECK-IN", 36, 60);

        int[] cardX = {36, 364, 692};
        String[] labels = {"CHECKED IN", "ACTIVE VIP", "CLASSES"};
        String[] vals = {"42", "18", "06"};
        Color[] cols = {new Color(62, 178, 128), new Color(225, 152, 54), new Color(76, 156, 226)};
        for (int i = 0; i < 3; i++) {
            g.setColor(new Color(24, 32, 44));
            g.fillRoundRect(cardX[i], 128, 296, 180, 22, 22);
            g.setColor(cols[i]);
            g.fillRect(cardX[i], 128, 296, 12);
            g.setFont(new Font("SansSerif", Font.BOLD, 26));
            g.setColor(new Color(168, 180, 196));
            g.drawString(labels[i], cardX[i] + 28, 184);
            g.setFont(new Font("SansSerif", Font.BOLD, 68));
            g.setColor(new Color(242, 246, 250));
            g.drawString(vals[i], cardX[i] + 28, 276);
        }

        g.setColor(new Color(22, 28, 38));
        g.fillRoundRect(36, 340, w - 72, 264, 22, 22);
        String[] members = {
                "BIG MARCUS   —  VIP MEMBER   [ACTIVE]",
                "ELENA R.     —  PRO MEMBER   [ACTIVE]",
                "COACH KAI    —  STAFF        [ON DUTY]"
        };
        g.setFont(new Font("Monospaced", Font.BOLD, 28));
        for (int i = 0; i < members.length; i++) {
            g.setColor(i == 0 ? new Color(110, 224, 160) : new Color(198, 212, 226));
            g.drawString(members[i], 68, 412 + i * 68);
        }

        g.dispose();
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    /** Crisp 1024x512 cardio machine digital telemetry touchscreen display texture. */
    public static Texture2D createCardioConsoleTexture() {
        int w = 1024;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        g.setPaint(new GradientPaint(0, 0, new Color(12, 16, 22), 0, h, new Color(18, 24, 34)));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(44, 156, 218));
        g.setStroke(new BasicStroke(6f));
        g.drawRoundRect(16, 16, w - 32, h - 32, 20, 20);

        for (int i = 0; i < 16; i++) {
            int bh = 60 + (int) (Math.sin(i * 0.45) * 70 + 82);
            g.setColor(i > 11 ? new Color(234, 122, 48) : new Color(56, 188, 228));
            g.fillRoundRect(56 + i * 56, 312 - bh, 38, bh, 6, 6);
        }

        g.setFont(new Font("Monospaced", Font.BOLD, 58));
        g.setColor(new Color(238, 244, 250));
        g.drawString("12.4 KM/H   148 BPM", 56, 434);

        g.dispose();
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    /** Crisp 2048x1024 Shake Bar & Cafe menu board texture with modern commercial typography. */
    public static Texture2D createShakeMenuTexture() {
        int w = 2048;
        int h = 1024;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        g.setPaint(new LinearGradientPaint(0, 0, 0, h,
                new float[]{0f, 1f}, new Color[]{new Color(18, 20, 26), new Color(12, 14, 18)}));
        g.fillRect(0, 0, w, h);

        Color gold = new Color(224, 164, 74);
        Color red = new Color(214, 48, 44);
        g.setColor(new Color(62, 68, 80));
        g.setStroke(new BasicStroke(6f));
        g.drawRect(28, 28, w - 56, h - 56);
        g.setColor(red);
        g.fillRect(28, 28, 14, h - 56);
        g.setColor(gold);
        g.fillRect(42, 28, w - 70, 8);

        Font headerFont = resolveModernFont(FontRole.DISPLAY_CONDENSED, 108f, 0.08f);
        headerFont = fitFontToWidth(g, headerFont, "NUTRITION & RECOVERY BAR", w - 220, 72f);
        g.setFont(headerFont);
        drawCenteredText(g, "NUTRITION & RECOVERY BAR", w, 166, new Color(246, 248, 252), new Color(0, 0, 0, 200));

        g.setPaint(new GradientPaint(180, 204, red, w - 180, 204, gold));
        g.fillRect(180, 204, w - 360, 6);

        String[][] items = {
                {"PROTEIN SHAKE (40G WHEY)", "$8"},
                {"CHOCOLATE PROTEIN SHAKE", "$9"},
                {"BANANA RECOVERY SHAKE", "$7"},
                {"ESPRESSO / COFFEE", "$5"},
                {"CHILLED WATER BOTTLE", "$3"},
                {"NITRO ENERGY DRINK", "$6"}
        };
        Font itemFont = resolveModernFont(FontRole.SUPPORT_SEMIBOLD, 64f, 0.04f);
        Font priceFont = resolveModernFont(FontRole.DISPLAY_BOLD, 68f, 0.03f);
        for (int i = 0; i < items.length; i++) {
            int y = 324 + i * 112;
            if (i > 0) {
                g.setColor(new Color(44, 48, 58));
                g.fillRect(136, y - 78, w - 272, 2);
            }
            g.setFont(itemFont);
            g.setColor(new Color(238, 242, 248));
            g.drawString(items[i][0], 144, y);

            g.setFont(priceFont);
            FontMetrics pfm = g.getFontMetrics();
            g.setColor(gold);
            g.drawString(items[i][1], w - 144 - pfm.stringWidth(items[i][1]), y);
        }

        g.dispose();
        return toCrispSignageTexture(img, "Signage_ShakeMenu");
    }

    /** High-res 512x1024 weight stack front index texture showing crisp numbered cast-iron plates. */
    public static Texture2D createWeightStackTexture() {
        int w = 512;
        int h = 1024;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        g.setColor(new Color(18, 20, 24));
        g.fillRect(0, 0, w, h);

        int plates = 16;
        int plateH = h / plates;
        g.setFont(new Font("SansSerif", Font.BOLD, 30));
        for (int i = 0; i < plates; i++) {
            int y = i * plateH;
            g.setPaint(new GradientPaint(20, y, new Color(50, 54, 62), 20, y + plateH - 8, new Color(34, 37, 44)));
            g.fillRoundRect(18, y + 5, w - 36, plateH - 10, 8, 8);
            g.setColor(new Color(74, 78, 88, 120));
            g.drawLine(24, y + 6, w - 24, y + 6);
            g.setColor(new Color(12, 13, 16));
            g.fillOval(w / 2 - 11, y + plateH / 2 - 11, 22, 22);
            g.setColor(new Color(115, 120, 130));
            g.setStroke(new BasicStroke(2f));
            g.drawOval(w / 2 - 11, y + plateH / 2 - 11, 22, 22);

            int kg = (i + 1) * 5;
            g.setColor(new Color(234, 162, 62));
            g.drawString(kg + " KG", 42, y + plateH / 2 + 11);
            g.setColor(new Color(148, 156, 168));
            g.drawString((kg * 2) + " LB", w - 148, y + plateH / 2 + 11);
        }
        g.dispose();
        Texture2D tex = toClampTexture(img);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    /** Outdoor street-workout safety EPDM poured rubber courtyard surface texture. */
    public static Texture2D createOutdoorParkRubberTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(48, 52, 58));
        g.fillRect(0, 0, size, size);

        int tile = 256;
        Random rng = new Random(5512);
        for (int ty = 0; ty < size; ty += tile) {
            for (int tx = 0; tx < size; tx += tile) {
                int sh = rng.nextInt(8) - 4;
                g.setColor(new Color(50 + sh, 54 + sh, 60 + sh));
                g.fillRect(tx, ty, tile, tile);
                g.setColor(new Color(30, 33, 38, 168));
                g.setStroke(new BasicStroke(2.2f));
                g.drawRect(tx, ty, tile, tile);
            }
        }
        for (int i = 0; i < 75000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int r = rng.nextInt(100);
            if (r < 10) {
                g.setColor(new Color(172, 92, 60, 175));
            } else if (r < 18) {
                g.setColor(new Color(132, 136, 144, 170));
            } else {
                int v = 38 + rng.nextInt(28);
                g.setColor(new Color(v, v + 2, v + 5, 170));
            }
            g.fillRect(x, y, 2, 2);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Outdoor functional calisthenics green athletic turf texture with crisp lane markings. */
    public static Texture2D createOutdoorTurfTexture() {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(42, 94, 48));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(7741);
        for (int i = 0; i < 54000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int gv = 74 + rng.nextInt(52);
            g.setColor(new Color(30 + rng.nextInt(20), gv, 34 + rng.nextInt(22), 190));
            g.fillRect(x, y, 2, 3);
        }
        g.setColor(new Color(238, 242, 238, 220));
        g.fillRect(0, 12, size, 6);
        g.fillRect(0, size - 18, size, 6);
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Grass blade micro-normal map for outdoor calisthenics turf. */
    public static Texture2D createOutdoorTurfNormalMap() {
        int size = 256;
        BufferedImage h = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = h.createGraphics();
        g.setColor(new Color(120, 120, 120));
        g.fillRect(0, 0, size, size);
        Random rng = new Random(7742);
        for (int i = 0; i < 18000; i++) {
            int v = 70 + rng.nextInt(150);
            g.setColor(new Color(v, v, v));
            g.fillRect(rng.nextInt(size), rng.nextInt(size), 1, 3);
        }
        g.dispose();
        return heightMapToNormalTexture(h, 2.0f, true);
    }

    /** Outdoor urban concrete paving slab texture for courtyard border & walkway. */
    public static Texture2D createOutdoorConcreteTexture() {
        int size = 1024;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(138, 142, 146));
        g.fillRect(0, 0, size, size);

        Random rng = new Random(8821);
        int tile = 256;
        for (int ty = 0; ty < size; ty += tile) {
            for (int tx = 0; tx < size; tx += tile) {
                int sh = rng.nextInt(14) - 7;
                g.setColor(new Color(138 + sh, 142 + sh, 146 + sh));
                g.fillRect(tx, ty, tile, tile);
                g.setColor(new Color(92, 96, 102));
                g.setStroke(new BasicStroke(3f));
                g.drawRect(tx, ty, tile, tile);
            }
        }
        for (int i = 0; i < 55000; i++) {
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            int v = 114 + rng.nextInt(48);
            g.setColor(new Color(v, v + 1, v + 2, 135));
            g.fillRect(x, y, 2, 2);
        }
        g.dispose();
        return toRepeatedTexture(img, ColorSpace.sRGB);
    }

    /** Rich 2048x1024 seamless sunlit afternoon sky & atmospheric urban skyline panorama for outdoor courtyard. */
    public static Texture2D createOutdoorSkyBackdropTexture() {
        int w = 2048;
        int h = 1024;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        // Single smooth continuous 5-stop atmospheric sky gradient (zero horizontal bands, seamless corner edges!)
        g.setPaint(new LinearGradientPaint(
                0, 0, 0, h,
                new float[]{0.00f, 0.42f, 0.66f, 0.80f, 1.00f},
                new Color[]{
                        new Color(74, 138, 214),
                        new Color(142, 190, 232),
                        new Color(204, 224, 240),
                        new Color(234, 232, 224),
                        new Color(166, 176, 188)
                }
        ));
        g.fillRect(0, 0, w, h);

        // Soft sunlit atmospheric glow kept comfortably inside horizontal bounds so corners match seamlessly
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w * 0.48f, h * 0.30f), 400f,
                new float[]{0f, 0.35f, 1f},
                new Color[]{new Color(255, 252, 236, 195), new Color(255, 242, 208, 75), new Color(255, 242, 208, 0)}));
        g.fillOval((int) (w * 0.48f - 400), (int) (h * 0.30f - 400), 800, 800);

        // Soft layered cumulus cloud banks kept clear of edges for seamless corner wrap
        Random rng = new Random(2027);
        for (int c = 0; c < 12; c++) {
            int cx = 210 + c * 142 + rng.nextInt(45);
            int cy = 185 + rng.nextInt(235);
            int cw = 175 + rng.nextInt(210);
            int ch = 42 + rng.nextInt(44);
            g.setColor(new Color(255, 255, 255, 58 + rng.nextInt(48)));
            g.fillOval(cx - cw / 2, cy - ch / 2, cw, ch);
            g.setColor(new Color(255, 252, 244, 72));
            g.fillOval(cx - cw / 3, cy - ch / 2 - 14, (int) (cw * 0.65f), (int) (ch * 0.85f));
            g.setColor(new Color(176, 194, 214, 38));
            g.fillOval(cx - cw / 2 + 12, cy + 8, cw - 24, ch / 2);
        }

        // Distant atmospheric mist skyline with uniform low haze at edges so wall corners join invisibly
        int bx = 64;
        while (bx < w - 120) {
            int bw = 54 + rng.nextInt(82);
            int bh = 110 + rng.nextInt(195);
            g.setColor(new Color(152, 168, 186, 110));
            g.fillRect(bx, h - bh, bw - 5, bh);
            bx += bw;
        }
        bx = 80;
        while (bx < w - 130) {
            int bw = 48 + rng.nextInt(76);
            int bh = 78 + rng.nextInt(142);
            g.setPaint(new GradientPaint(bx, h - bh, new Color(122, 136, 154, 152),
                    bx + bw, h, new Color(148, 160, 174, 138)));
            g.fillRect(bx, h - bh, bw - 6, bh);
            // Subtle glass window reflection bands
            g.setColor(new Color(218, 232, 244, 48));
            for (int wy = h - bh + 16; wy < h - 22; wy += 18) {
                g.fillRect(bx + 8, wy, bw - 22, 6);
            }
            bx += bw + 12;
        }
        // Soft ground mist band unifying base of skyline seamlessly around all walls
        g.setPaint(new LinearGradientPaint(0, h - 120, 0, h,
                new float[]{0f, 1f}, new Color[]{new Color(166, 176, 188, 0), new Color(166, 176, 188, 210)}));
        g.fillRect(0, h - 120, w, 120);
        g.dispose();
        return toClampTexture(img);
    }

    /** High-window frosted daylight sky gradient for architectural clerestory gym windows. */
    public static Texture2D createWindowDaylightTexture() {
        int w = 512;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        g.setPaint(new GradientPaint(0, 0, new Color(148, 190, 232), 0, h, new Color(238, 230, 214)));
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(146, 164, 184, 105));
        g.fillRect(0, h - 110, w, 110);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w * 0.5f, h * 0.30f), 190f,
                new float[]{0f, 1f}, new Color[]{new Color(255, 250, 236, 130), new Color(255, 250, 236, 0)}));
        g.fillOval(w / 2 - 190, (int) (h * 0.30f - 190), 380, 380);
        g.dispose();
        return toClampTexture(img);
    }

    /** Modern editorial 2048x512 (power-of-two, 4:1) motivational commercial gym mural plaque. */
    public static Texture2D createQuoteMuralTexture(String quote, Color accentA, Color accentB) {
        int w = 2048;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        // Deep matte obsidian charcoal backdrop with subtle architectural tone shift
        g.setPaint(new LinearGradientPaint(
                0, 0, w, h,
                new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(14, 16, 21), new Color(18, 21, 28), blendColor(new Color(16, 18, 24), accentA, 0.25f)}
        ));
        g.fillRect(0, 0, w, h);

        // Refined metallic hairline frame + architectural corner marks + signature crimson/accent pillar
        Color highlight = blendColor(accentB, new Color(224, 52, 46), 0.30f);
        g.setColor(new Color(62, 68, 80));
        g.setStroke(new BasicStroke(4f));
        g.drawRect(20, 20, w - 40, h - 40);

        g.setColor(highlight);
        g.fillRect(0, 0, 20, h);
        g.fillRect(w - 20, 0, 20, h);
        drawCornerBrackets(g, 36, 36, w - 72, h - 72, 34, 4f, new Color(116, 124, 138));

        String upper = quote.toUpperCase();
        String[] lines = splitTwoLines(upper, 18);
        int usableW = w - 200;
        if (lines.length == 1) {
            Font f = resolveModernFont(FontRole.DISPLAY_CONDENSED, 168f, 0.06f);
            f = fitFontToWidth(g, f, lines[0], usableW, 92f);
            g.setFont(f);
            drawCenteredText(g, lines[0], w, 308, new Color(246, 248, 252), new Color(0, 0, 0, 210));
            g.setColor(highlight);
            g.fillRect(w / 2 - 220, 366, 440, 7);
        } else {
            Font f1 = resolveModernFont(FontRole.DISPLAY_CONDENSED, 146f, 0.06f);
            f1 = fitFontToWidth(g, f1, lines[0], usableW, 84f);
            g.setFont(f1);
            drawCenteredText(g, lines[0], w, 216, new Color(246, 248, 252), new Color(0, 0, 0, 210));

            Font f2 = resolveModernFont(FontRole.DISPLAY_CONDENSED, 146f, 0.06f);
            f2 = fitFontToWidth(g, f2, lines[1], usableW, 84f);
            g.setFont(f2);
            Color line2Color = blendColor(highlight.brighter(), new Color(244, 246, 250), 0.22f);
            drawCenteredText(g, lines[1], w, 388, line2Color, new Color(0, 0, 0, 210));

            // Minimal centered accent rule below line 2
            g.setColor(highlight);
            g.fillRect(w / 2 - 180, 424, 360, 6);
        }

        g.dispose();
        return toCrispSignageTexture(img, "Signage_Quote_" + Math.abs(quote.hashCode()));
    }

    /**
     * Premium modern commercial fitness club legend poster header plaque (2048x512, exact 4:1).
     * Preserves every legend's exact name and quote with bold athletic hierarchy, high-contrast
     * obsidian/white/metallic/accent palette, balanced tracking, and linear-light mipmaps.
     */
    public static Texture2D createPosterHeaderTexture(String personality, String quote, Color accent) {
        int w = 2048;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);

        // Deep matte obsidian charcoal architectural slate background
        g.setPaint(new LinearGradientPaint(
                0, 0, 0, h,
                new float[]{0f, 0.50f, 1f},
                new Color[]{new Color(18, 20, 26), new Color(13, 15, 20), new Color(20, 22, 28)}
        ));
        g.fillRect(0, 0, w, h);

        // Subtle brushed metallic horizontal micro-sheen
        g.setColor(new Color(255, 255, 255, 4));
        for (int y = 0; y < h; y += 6) {
            g.drawLine(0, y, w, y);
        }

        // Refined metallic charcoal perimeter border + subtle corner ticks
        Color cleanAccent = blendColor(accent, new Color(224, 52, 46), 0.16f);
        g.setColor(new Color(62, 68, 80));
        g.setStroke(new BasicStroke(4f));
        g.drawRect(18, 18, w - 36, h - 36);

        // Signature architectural vertical accent edge bars
        g.setColor(cleanAccent);
        g.fillRect(0, 0, 18, h);
        g.fillRect(w - 18, 0, 18, h);

        // Top subtle hairline stripe
        g.setColor(new Color(cleanAccent.getRed(), cleanAccent.getGreen(), cleanAccent.getBlue(), 200));
        g.fillRect(18, 18, w - 36, 5);

        int marginX = 96;
        int usableW = w - marginX * 2;
        String upperName = personality.toUpperCase();
        String upperQuote = quote.toUpperCase();

        // Kicker / Legend Name — clean wide-tracked high-contrast silver-white flanked by accent rules
        Font nameFont = resolveModernFont(FontRole.SUPPORT_SEMIBOLD, 72f, 0.18f);
        nameFont = fitFontToWidth(g, nameFont, upperName, usableW - 140, 44f);
        g.setFont(nameFont);
        FontMetrics nfm = g.getFontMetrics();
        int nameW = nfm.stringWidth(upperName);
        int nameY = 148;
        Color nameColor = blendColor(accent.brighter(), new Color(232, 236, 244), 0.58f);
        drawCenteredText(g, upperName, w, nameY, nameColor, new Color(0, 0, 0, 195));

        // Flanking sleek horizontal rules beside legend name for balanced athletic editorial composition
        int nameLeft = (w - nameW) / 2;
        int nameRight = nameLeft + nameW;
        int flankY = nameY - nfm.getAscent() / 2 + 4;
        int flankGap = 34;
        int flankLen = Math.min(180, Math.max(0, nameLeft - marginX - flankGap));
        if (flankLen >= 28) {
            g.setColor(new Color(cleanAccent.getRed(), cleanAccent.getGreen(), cleanAccent.getBlue(), 220));
            g.fillRect(nameLeft - flankGap - flankLen, flankY, flankLen, 5);
            g.fillRect(nameRight + flankGap, flankY, flankLen, 5);
        }

        // Monumental Bold Condensed Athletic Quote Headline in razor-sharp pure white
        Font quoteFont = resolveModernFont(FontRole.DISPLAY_CONDENSED, 196f, 0.045f);
        quoteFont = fitFontToWidth(g, quoteFont, upperQuote, usableW, 96f);
        g.setFont(quoteFont);
        FontMetrics qfm = g.getFontMetrics();
        int quoteY = Math.round(332f + qfm.getAscent() * 0.24f);
        drawCenteredText(g, upperQuote, w, quoteY, new Color(248, 250, 253), new Color(0, 0, 0, 225));

        // Sleek signature accent underline bar anchoring the composition cleanly
        int accentBarW = Math.min(usableW - 120, Math.max(320, Math.round(qfm.stringWidth(upperQuote) * 0.52f)));
        g.setPaint(new GradientPaint(
                w / 2f - accentBarW * 0.5f, 444, cleanAccent,
                w / 2f + accentBarW * 0.5f, 444, blendColor(cleanAccent, new Color(224, 52, 46), 0.35f)
        ));
        g.fillRect((w - accentBarW) / 2, 444, accentBarW, 8);

        g.dispose();
        return toCrispSignageTexture(img, "Signage_PosterHeader_" + personality.replaceAll("\\W+", "_"));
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

    /**
     * Enhances legend poster photographs with high-quality bicubic upscaling (to >= 1024px tall)
     * and gentle edge-preserving luminance unsharp masking, then generates linear-light mipmaps
     * with EdgeClamp + locked 16x anisotropic filtering so photos stay sharp at every distance.
     */
    public static Texture2D toPosterTexture(BufferedImage img) {
        BufferedImage enhanced = enhancePosterImage(img);
        return toCrispSignageTexture(enhanced, "Poster_Photo");
    }

    private static BufferedImage enhancePosterImage(BufferedImage src) {
        if (src == null) {
            return null;
        }
        int sw = src.getWidth();
        int sh = src.getHeight();
        int targetH = Math.max(sh, 1024);
        if (targetH > 1536) {
            targetH = sh; // Already ultra-high-res
        }
        int targetW = Math.max(1, Math.round(sw * (targetH / (float) Math.max(1, sh))));

        BufferedImage scaled = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, targetW, targetH, null);
        g.dispose();

        // Gentle edge-preserving unsharp mask on luminance (amount = 0.42) to crisp up soft JPEG photos
        int[] pixels = new int[targetW * targetH];
        scaled.getRGB(0, 0, targetW, targetH, pixels, 0, targetW);
        int[] out = pixels.clone();
        float amount = 0.42f;

        for (int y = 1; y < targetH - 1; y++) {
            int row = y * targetW;
            for (int x = 1; x < targetW - 1; x++) {
                int c = pixels[row + x];
                int cL = pixels[row + x - 1];
                int cR = pixels[row + x + 1];
                int cU = pixels[row - targetW + x];
                int cD = pixels[row + targetW + x];

                int r = (c >> 16) & 0xFF;
                int gr = (c >> 8) & 0xFF;
                int b = c & 0xFF;

                float avgR = (((cL >> 16) & 0xFF) + ((cR >> 16) & 0xFF) + ((cU >> 16) & 0xFF) + ((cD >> 16) & 0xFF)) * 0.25f;
                float avgG = (((cL >> 8) & 0xFF) + ((cR >> 8) & 0xFF) + ((cU >> 8) & 0xFF) + ((cD >> 8) & 0xFF)) * 0.25f;
                float avgB = ((cL & 0xFF) + (cR & 0xFF) + (cU & 0xFF) + (cD & 0xFF)) * 0.25f;

                float lumDiff = ((r - avgR) * 0.299f + (gr - avgG) * 0.587f + (b - avgB) * 0.114f);
                // Soft threshold prevents amplifying JPEG block noise
                if (Math.abs(lumDiff) > 2.0f) {
                    float boost = Math.max(-24f, Math.min(24f, lumDiff * amount));
                    int nr = clampByte(Math.round(r + boost));
                    int ng = clampByte(Math.round(gr + boost));
                    int nb = clampByte(Math.round(b + boost));
                    out[row + x] = (0xFF << 24) | (nr << 16) | (ng << 8) | nb;
                }
            }
        }
        BufferedImage sharpened = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
        sharpened.setRGB(0, 0, targetW, targetH, out, 0, targetW);
        return sharpened;
    }

    /** Interactive Fitness Challenge Kiosk display screen texture (power-of-two 2048x1024, logical aspect-matched to 0.88x0.58). */
    public static Texture2D createChallengeBoardTexture() {
        int w = 2048;
        int h = 1024;
        int logicalW = Math.round(h * (0.88f / 0.58f)); // 1554
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepareGraphics(img);
        g.scale((double) w / (double) logicalW, 1.0);

        g.setPaint(new LinearGradientPaint(0, 0, 0, h,
                new float[]{0f, 1f}, new Color[]{new Color(14, 17, 24), new Color(20, 24, 34)}));
        g.fillRect(0, 0, logicalW, h);

        g.setColor(new Color(216, 52, 46));
        g.fillRect(0, 0, logicalW, 168);
        g.setColor(new Color(240, 182, 74));
        g.fillRect(0, 168, logicalW, 8);

        Font topFont = resolveModernFont(FontRole.DISPLAY_CONDENSED, 96f, 0.08f);
        topFont = fitFontToWidth(g, topFont, "IRON TITAN CHALLENGES", logicalW - 120, 56f);
        g.setFont(topFont);
        drawCenteredText(g, "IRON TITAN CHALLENGES", logicalW, 118, new Color(248, 250, 253), new Color(0, 0, 0, 160));

        String[][] cols = {
                {"STRENGTH", "Bench Showdown", "Deadlift Power", "Barbell Squat", "Shoulder Press"},
                {"ENDURANCE", "Treadmill Sprint", "Spin Cycle", "Outdoor Plank", "Real Time Track"},
                {"STREET REPS", "Max Push-Ups", "Pull-Up Duel", "Turf Squats", "vs NPC Rivals"}
        };
        Color[] accents = {new Color(220, 56, 50), new Color(64, 168, 224), new Color(76, 198, 116)};
        int colW = 468;
        int gap = 36;
        int startX = (logicalW - (colW * 3 + gap * 2)) / 2;
        for (int c = 0; c < 3; c++) {
            int cx = startX + c * (colW + gap);
            g.setColor(new Color(26, 30, 42));
            g.fillRoundRect(cx, 214, colW, 608, 22, 22);
            g.setColor(new Color(58, 66, 82));
            g.setStroke(new BasicStroke(3f));
            g.drawRoundRect(cx, 214, colW, 608, 22, 22);
            g.setColor(accents[c]);
            g.fillRoundRect(cx, 214, colW, 92, 22, 22);

            Font catFont = resolveModernFont(FontRole.DISPLAY_CONDENSED, 52f, 0.08f);
            g.setFont(catFont);
            g.setColor(Color.WHITE);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(cols[c][0], cx + (colW - fm.stringWidth(cols[c][0])) / 2, 278);

            Font rowFont = resolveModernFont(FontRole.SUPPORT_SEMIBOLD, 40f, 0.03f);
            g.setFont(rowFont);
            for (int r = 1; r < cols[c].length; r++) {
                g.setColor(new Color(232, 238, 246));
                g.drawString("•  " + cols[c][r], cx + 32, 344 + r * 106);
            }
        }

        g.setColor(new Color(30, 36, 48));
        g.fillRoundRect(110, 862, logicalW - 220, 114, 24, 24);
        g.setColor(new Color(240, 182, 74));
        g.setStroke(new BasicStroke(4f));
        g.drawRoundRect(110, 862, logicalW - 220, 114, 24, 24);
        Font footFont = resolveModernFont(FontRole.SUPPORT_SEMIBOLD, 44f, 0.07f);
        footFont = fitFontToWidth(g, footFont, "PRESS [E] OR [C] TO COMPETE & WIN PRIZES", logicalW - 280, 28f);
        g.setFont(footFont);
        drawCenteredText(g, "PRESS [E] OR [C] TO COMPETE & WIN PRIZES", logicalW, 936,
                new Color(248, 206, 88), new Color(0, 0, 0, 160));

        g.dispose();
        return toCrispSignageTexture(img, "Signage_ChallengeBoard");
    }

    // =========================================================================
    // INTERNAL IMAGE / NORMAL / MR HELPERS
    // =========================================================================

    private static Texture2D heightMapToNormalTexture(BufferedImage heightImg, float strength, boolean repeat) {
        int w = heightImg.getWidth();
        int h = heightImg.getHeight();
        ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
        int[] raw = new int[w * h];
        heightImg.getRGB(0, 0, w, h, raw, 0, w);

        // Image row y=h-1 -> 0 matches OpenGL bottom-to-top upload (V increases upward -> +Y OpenGL normal!)
        for (int y = h - 1; y >= 0; y--) {
            int ym = repeat ? (y - 1 + h) % h : Math.max(0, y - 1);
            int yp = repeat ? (y + 1) % h : Math.min(h - 1, y + 1);
            for (int x = 0; x < w; x++) {
                int xm = repeat ? (x - 1 + w) % w : Math.max(0, x - 1);
                int xp = repeat ? (x + 1) % w : Math.min(w - 1, x + 1);
                float hL = (raw[y * w + xm] & 0xFF) / 255f;
                float hR = (raw[y * w + xp] & 0xFF) / 255f;
                float hU = (raw[ym * w + x] & 0xFF) / 255f; // smaller y = higher V (+Y)
                float hD = (raw[yp * w + x] & 0xFF) / 255f; // larger y = lower V (-Y)

                float nx = (hL - hR) * strength;
                float ny = (hD - hU) * strength;
                float nz = 1.0f;
                float invLen = (float) (1.0 / Math.sqrt(nx * nx + ny * ny + nz * nz));
                buf.put((byte) clampByte(Math.round((nx * invLen * 0.5f + 0.5f) * 255f)));
                buf.put((byte) clampByte(Math.round((ny * invLen * 0.5f + 0.5f) * 255f)));
                buf.put((byte) clampByte(Math.round((nz * invLen * 0.5f + 0.5f) * 255f)));
                buf.put((byte) 255);
            }
        }
        buf.flip();
        Image jmeImg = new Image(Image.Format.RGBA8, w, h, buf, null, ColorSpace.Linear);
        MipMapGenerator.generateMipMaps(jmeImg);
        Texture2D tex = new Texture2D(jmeImg);
        tex.setWrap(repeat ? Texture.WrapMode.Repeat : Texture.WrapMode.Clamp);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(defaultAnisotropy);
        return tex;
    }

    private static Texture2D finishLinearRepeatedMR(ByteBuffer buf, int w, int h) {
        buf.flip();
        Image jmeImg = new Image(Image.Format.RGBA8, w, h, buf, null, ColorSpace.Linear);
        MipMapGenerator.generateMipMaps(jmeImg);
        Texture2D tex = new Texture2D(jmeImg);
        tex.setWrap(Texture.WrapMode.Repeat);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(defaultAnisotropy);
        return tex;
    }

    private static void putMR(ByteBuffer buf, float ao, float rough, float metal) {
        buf.put((byte) clampByte(Math.round(clamp01(ao) * 255f)));
        buf.put((byte) clampByte(Math.round(clamp01(rough) * 255f)));
        buf.put((byte) clampByte(Math.round(clamp01(metal) * 255f)));
        buf.put((byte) 255);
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
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    private static Map<String, Font> getInstalledFonts() {
        Map<String, Font> map = installedFontMap;
        if (map != null) {
            return map;
        }
        Map<String, Font> loaded = new HashMap<>();
        try {
            Font[] all = GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts();
            for (Font f : all) {
                loaded.putIfAbsent(f.getFontName().toLowerCase(), f);
                loaded.putIfAbsent(f.getFamily().toLowerCase(), f);
            }
        } catch (Throwable ignored) {
        }
        installedFontMap = loaded;
        return loaded;
    }

    private static Font resolveModernFont(FontRole role, float size, float tracking) {
        String[] candidates = switch (role) {
            case DISPLAY_CONDENSED -> new String[]{
                    "Bebas Neue", "Oswald Bold", "Oswald", "Anton", "Montserrat ExtraBold",
                    "Franklin Gothic Demi Cond", "Franklin Gothic Heavy", "Segoe UI Black", "Bahnschrift"
            };
            case DISPLAY_BOLD -> new String[]{
                    "Montserrat ExtraBold", "Montserrat Bold", "Montserrat", "Inter ExtraBold", "Inter Bold",
                    "Segoe UI Black", "Franklin Gothic Heavy", "Segoe UI Bold", "Bahnschrift"
            };
            case SUPPORT_SEMIBOLD -> new String[]{
                    "Montserrat SemiBold", "Montserrat Medium", "Inter SemiBold", "Inter Medium",
                    "Segoe UI Semibold", "Franklin Gothic Medium", "Segoe UI Bold", "Bahnschrift"
            };
            case BODY_CLEAN -> new String[]{
                    "Inter", "Montserrat", "Segoe UI", "Bahnschrift"
            };
        };

        Map<String, Font> fonts = getInstalledFonts();
        Font chosen = null;
        for (String name : candidates) {
            Font f = fonts.get(name.toLowerCase());
            if (f != null) {
                chosen = f;
                break;
            }
        }
        if (chosen == null) {
            chosen = new Font(Font.SANS_SERIF, Font.BOLD, Math.round(size));
        }

        Map<TextAttribute, Object> attrs = new HashMap<>();
        attrs.put(TextAttribute.SIZE, size);
        attrs.put(TextAttribute.TRACKING, tracking);
        attrs.put(TextAttribute.KERNING, TextAttribute.KERNING_ON);
        return chosen.deriveFont(attrs);
    }

    private static Font fitFontToWidth(Graphics2D g, Font font, String text, int maxWidth, float minSize) {
        Font cur = font;
        float size = cur.getSize2D();
        g.setFont(cur);
        int textW = g.getFontMetrics().stringWidth(text);
        if (textW > maxWidth && textW > 0) {
            float ratio = (float) maxWidth / (float) textW;
            float nextSize = Math.max(minSize, size * ratio * 0.985f);
            cur = cur.deriveFont(nextSize);
            g.setFont(cur);
            while (g.getFontMetrics().stringWidth(text) > maxWidth && nextSize > minSize) {
                nextSize = Math.max(minSize, nextSize - 2f);
                cur = cur.deriveFont(nextSize);
                g.setFont(cur);
            }
        }
        return cur;
    }

    private static void drawCornerBrackets(Graphics2D g, int x, int y, int w, int h,
                                           int len, float stroke, Color color) {
        g.setColor(color);
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        // Top-left
        g.drawLine(x, y, x + len, y);
        g.drawLine(x, y, x, y + len);
        // Top-right
        g.drawLine(x + w - len, y, x + w, y);
        g.drawLine(x + w, y, x + w, y + len);
        // Bottom-left
        g.drawLine(x, y + h - len, x, y + h);
        g.drawLine(x, y + h, x + len, y + h);
        // Bottom-right
        g.drawLine(x + w - len, y + h, x + w, y + h);
        g.drawLine(x + w, y + h - len, x + w, y + h);
    }

    private static Color blendColor(Color a, Color b, float t) {
        float k = clamp01(t);
        int r = clampByte(Math.round(a.getRed() * (1f - k) + b.getRed() * k));
        int gr = clampByte(Math.round(a.getGreen() * (1f - k) + b.getGreen() * k));
        int bl = clampByte(Math.round(a.getBlue() * (1f - k) + b.getBlue() * k));
        return new Color(r, gr, bl);
    }

    private static void drawCenteredText(Graphics2D g, String text, int width, int y, Color fg, Color shadow) {
        FontMetrics fm = g.getFontMetrics();
        int x = (width - fm.stringWidth(text)) / 2;
        if (shadow.getAlpha() > 0) {
            g.setColor(shadow);
            g.drawString(text, x + 4, y + 5);
        }
        g.setColor(fg);
        g.drawString(text, x, y);
    }

    /**
     * Generates a true linear-light mipmap pyramid for posters & signage so bright typography on
     * dark backgrounds never darkens, shimmers, or vanishes at medium/far camera distances.
     * Tagged with "Signage_..." / "Poster_..." and locked at 16x anisotropic filtering.
     */
    public static Texture2D toCrispSignageTexture(BufferedImage img, String textureName) {
        int w = img.getWidth();
        int h = img.getHeight();

        // Compute total mip chain dimensions & buffer size
        List<int[]> dims = new ArrayList<>();
        int cw = w;
        int ch = h;
        int totalBytes = 0;
        while (true) {
            dims.add(new int[]{cw, ch});
            totalBytes += cw * ch * 4;
            if (cw == 1 && ch == 1) {
                break;
            }
            cw = Math.max(1, cw >> 1);
            ch = Math.max(1, ch >> 1);
        }

        int[] mipSizes = new int[dims.size()];
        ByteBuffer buf = BufferUtils.createByteBuffer(totalBytes);

        // Level 0: decode sRGB pixels into linear working arrays and write level 0 bottom-to-top
        int[] raw = new int[w * h];
        img.getRGB(0, 0, w, h, raw, 0, w);
        float[] curR = new float[w * h];
        float[] curG = new float[w * h];
        float[] curB = new float[w * h];
        float[] curA = new float[w * h];

        for (int i = 0; i < raw.length; i++) {
            int argb = raw[i];
            curR[i] = SRGB_TO_LINEAR_LUT[(argb >> 16) & 0xFF];
            curG[i] = SRGB_TO_LINEAR_LUT[(argb >> 8) & 0xFF];
            curB[i] = SRGB_TO_LINEAR_LUT[argb & 0xFF];
            curA[i] = ((argb >> 24) & 0xFF) / 255.0f;
        }
        mipSizes[0] = w * h * 4;
        for (int y = h - 1; y >= 0; y--) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int argb = raw[row + x];
                buf.put((byte) ((argb >> 16) & 0xFF));
                buf.put((byte) ((argb >> 8) & 0xFF));
                buf.put((byte) (argb & 0xFF));
                buf.put((byte) ((argb >> 24) & 0xFF));
            }
        }

        // Subsequent mip levels: exact linear-light area box filter (handles both POT & NPOT cleanly)
        int prevW = w;
        int prevH = h;
        for (int level = 1; level < dims.size(); level++) {
            int nw = dims.get(level)[0];
            int nh = dims.get(level)[1];
            float[] nextR = new float[nw * nh];
            float[] nextG = new float[nw * nh];
            float[] nextB = new float[nw * nh];
            float[] nextA = new float[nw * nh];

            float scaleX = (float) prevW / (float) nw;
            float scaleY = (float) prevH / (float) nh;

            for (int ny = 0; ny < nh; ny++) {
                int sy0 = Math.min(prevH - 1, (int) Math.floor(ny * scaleY));
                int sy1 = Math.min(prevH, Math.max(sy0 + 1, (int) Math.ceil((ny + 1) * scaleY)));
                for (int nx = 0; nx < nw; nx++) {
                    int sx0 = Math.min(prevW - 1, (int) Math.floor(nx * scaleX));
                    int sx1 = Math.min(prevW, Math.max(sx0 + 1, (int) Math.ceil((nx + 1) * scaleX)));

                    float sr = 0f, sg = 0f, sb = 0f, sa = 0f;
                    int count = 0;
                    for (int sy = sy0; sy < sy1; sy++) {
                        int sRow = sy * prevW;
                        for (int sx = sx0; sx < sx1; sx++) {
                            int idx = sRow + sx;
                            sr += curR[idx];
                            sg += curG[idx];
                            sb += curB[idx];
                            sa += curA[idx];
                            count++;
                        }
                    }
                    float inv = 1.0f / Math.max(1, count);
                    int dstIdx = ny * nw + nx;
                    nextR[dstIdx] = sr * inv;
                    nextG[dstIdx] = sg * inv;
                    nextB[dstIdx] = sb * inv;
                    nextA[dstIdx] = sa * inv;
                }
            }

            mipSizes[level] = nw * nh * 4;
            for (int y = nh - 1; y >= 0; y--) {
                int row = y * nw;
                for (int x = 0; x < nw; x++) {
                    int idx = row + x;
                    buf.put((byte) linearToSrgbByte(nextR[idx]));
                    buf.put((byte) linearToSrgbByte(nextG[idx]));
                    buf.put((byte) linearToSrgbByte(nextB[idx]));
                    buf.put((byte) clampByte(Math.round(nextA[idx] * 255.0f)));
                }
            }

            curR = nextR;
            curG = nextG;
            curB = nextB;
            curA = nextA;
            prevW = nw;
            prevH = nh;
        }

        buf.flip();
        Image jmeImg = new Image(Image.Format.RGBA8, w, h, buf, mipSizes, ColorSpace.sRGB);
        Texture2D tex = new Texture2D(jmeImg);
        tex.setName(textureName);
        tex.setWrap(Texture.WrapMode.EdgeClamp);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(16);
        return tex;
    }

    private static int linearToSrgbByte(float lin) {
        float c = clamp01(lin);
        float srgb = (c <= 0.0031308f)
                ? (c * 12.92f)
                : (1.055f * (float) Math.pow(c, 1.0 / 2.4) - 0.055f);
        return clampByte(Math.round(srgb * 255.0f));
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
        ByteBuffer srcBuf = jmeImg.getData(0);
        MipMapGenerator.generateMipMaps(jmeImg);
        if (srcBuf != null && jmeImg.getData(0) != srcBuf) {
            BufferUtils.destroyDirectBuffer(srcBuf);
        }
        Texture2D tex = new Texture2D(jmeImg);
        tex.setWrap(Texture.WrapMode.Repeat);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(defaultAnisotropy);
        return tex;
    }

    private static Texture2D toClampTexture(BufferedImage img) {
        Image jmeImg = toJmeImage(img, ColorSpace.sRGB);
        ByteBuffer srcBuf = jmeImg.getData(0);
        MipMapGenerator.generateMipMaps(jmeImg);
        if (srcBuf != null && jmeImg.getData(0) != srcBuf) {
            BufferUtils.destroyDirectBuffer(srcBuf);
        }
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
        int[] raw = new int[w * h];
        img.getRGB(0, 0, w, h, raw, 0, w);
        for (int y = h - 1; y >= 0; y--) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int argb = raw[row + x];
                buf.put((byte) ((argb >> 16) & 0xFF));
                buf.put((byte) ((argb >> 8) & 0xFF));
                buf.put((byte) (argb & 0xFF));
                buf.put((byte) ((argb >> 24) & 0xFF));
            }
        }
        buf.flip();
        return new Image(Image.Format.RGBA8, w, h, buf, null, colorSpace);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
