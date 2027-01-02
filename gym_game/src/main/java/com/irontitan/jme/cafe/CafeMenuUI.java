package com.irontitan.jme.cafe;

import com.irontitan.jme.ui.ModernUiTheme;
import com.irontitan.model.CharacterStats;
import com.jme3.asset.AssetManager;
import com.jme3.scene.Node;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.ui.Picture;
import com.jme3.util.BufferUtils;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;

/**
 * Clean, commercial Recovery Cafe menu overlay styled consistently with NpcDialogueUI.
 * Displays player Cash & Energy, all 6 CafeDrinkType items with prices and recovery benefits,
 * and allows ordering via keys [1-6], talking to Barista Sofia via [7], or closing with [ESC].
 */
public final class CafeMenuUI {

    private final AssetManager assetManager;
    private final Node guiNode;
    private final Picture card;
    private boolean open = false;
    private String feedbackLine = "Welcome to Iron Titan Recovery Cafe! Pick a drink to refuel.";

    public CafeMenuUI(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;

        int cardW = 860;
        int cardH = 420;
        this.card = new Picture("CafeMenuCard");
        this.card.setWidth(cardW);
        this.card.setHeight(cardH);
        this.card.setPosition((screenW - cardW) * 0.5f, (screenH - cardH) * 0.5f - 20f);
    }

    public boolean isOpen() {
        return open;
    }

    public void open(CharacterStats stats, String initialNote) {
        this.feedbackLine = initialNote != null ? initialNote : "Welcome! What can I prepare for you today?";
        this.open = true;
        refresh(stats);
        if (card.getParent() == null) {
            guiNode.attachChild(card);
        }
    }

    public void refresh(CharacterStats stats) {
        if (!open) {
            return;
        }
        Texture2D tex = renderMenuTexture(stats);
        card.setTexture(assetManager, tex, true);
    }

    public void setFeedbackAndRefresh(CharacterStats stats, String msg) {
        this.feedbackLine = msg;
        refresh(stats);
    }

    public void close() {
        open = false;
        card.removeFromParent();
    }

    private Texture2D renderMenuTexture(CharacterStats stats) {
        int w = 960;
        int h = 480;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 20, ModernUiTheme.ACCENT_GOLD);

        g.setFont(ModernUiTheme.displayFont(25f, 0.06f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString("RECOVERY CAFE", 28, 44);

        int cash = stats != null ? stats.getCash() : 0;
        int energy = stats != null ? (int) Math.round(stats.getEnergy()) : 100;
        int maxEnergy = stats != null ? (int) Math.round(stats.getMaxEnergy()) : 100;
        ModernUiTheme.drawStatusPill(g, w - 354, 18, 130, 32, "CASH  $" + cash, ModernUiTheme.ACCENT_EMERALD);
        ModernUiTheme.drawStatusPill(g, w - 214, 18, 186, 32, "ENERGY  " + energy + "/" + maxEnergy, ModernUiTheme.ACCENT_CYAN);

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(26, 62, w - 52, 1);

        g.setFont(ModernUiTheme.italicFont(16.5f));
        g.setColor(new Color(238, 212, 162));
        g.drawString("Sofia (Barista): \"" + feedbackLine + "\"", 28, 90);

        CafeDrinkType[] drinks = CafeDrinkType.values();
        int rowY = 108;
        for (int i = 0; i < drinks.length; i++) {
            CafeDrinkType d = drinks[i];
            boolean canAfford = cash >= d.getPrice();
            ModernUiTheme.drawOptionRow(g, 26, rowY, w - 52, 46,
                    String.valueOf(i + 1), d.getDisplayName(), d.getDescription(),
                    "$" + d.getPrice(), false, canAfford,
                    canAfford ? ModernUiTheme.ACCENT_EMERALD : ModernUiTheme.ACCENT_CRIMSON);
            rowY += 52;
        }

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(26, h - 50, w - 52, 1);
        int fx = 28;
        fx += ModernUiTheme.drawKeycap(g, "1-6", fx, h - 40, 24, ModernUiTheme.ACCENT_GOLD) + 8;
        g.setFont(ModernUiTheme.bodyFont(14f, true));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("Order Drink", fx, h - 23);
        fx += 116;
        fx += ModernUiTheme.drawKeycap(g, "E", fx, h - 40, 24, ModernUiTheme.ACCENT_CYAN) + 8;
        g.drawString("Sit at Cafe Table/Stool to Drink", fx, h - 23);
        fx += 248;
        fx += ModernUiTheme.drawKeycap(g, "ESC", fx, h - 40, 24, ModernUiTheme.TEXT_MUTED) + 8;
        g.drawString("Leave Counter", fx, h - 23);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private Texture2D bufferedImageToTexture(BufferedImage img) {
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
        return tex;
    }
}
