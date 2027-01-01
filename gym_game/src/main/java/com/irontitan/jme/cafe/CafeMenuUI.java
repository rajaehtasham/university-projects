package com.irontitan.jme.cafe;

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
        int h = 470;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color gold = new Color(230, 168, 76);

        // Sleek dark panel matching NpcDialogueUI design language
        g.setColor(new Color(14, 16, 22, 236));
        g.fillRoundRect(4, 4, w - 8, h - 8, 22, 22);
        g.setColor(gold);
        g.setStroke(new BasicStroke(3.2f));
        g.drawRoundRect(4, 4, w - 8, h - 8, 22, 22);

        // Header
        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        g.setColor(Color.WHITE);
        g.drawString("IRON TITAN RECOVERY CAFE", 28, 46);

        // Player Cash & Energy pills
        int cash = stats != null ? stats.getCash() : 0;
        int energy = stats != null ? (int) Math.round(stats.getEnergy()) : 100;
        int maxEnergy = stats != null ? (int) Math.round(stats.getMaxEnergy()) : 100;
        g.setColor(new Color(32, 54, 42));
        g.fillRoundRect(w - 370, 18, 130, 34, 10, 10);
        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        g.setColor(new Color(120, 235, 160));
        g.drawString("CASH: $" + cash, w - 356, 41);

        g.setColor(new Color(32, 46, 68));
        g.fillRoundRect(w - 228, 18, 198, 34, 10, 10);
        g.setColor(new Color(118, 206, 245));
        g.drawString("ENERGY: " + energy + "/" + maxEnergy, w - 214, 41);

        g.setColor(new Color(255, 255, 255, 36));
        g.fillRect(26, 62, w - 52, 2);

        // Barista line / feedback
        g.setFont(new Font("SansSerif", Font.ITALIC, 18));
        g.setColor(new Color(238, 212, 162));
        g.drawString("Sofia (Barista): \"" + feedbackLine + "\"", 28, 92);

        // Menu items [1..6]
        CafeDrinkType[] drinks = CafeDrinkType.values();
        int rowY = 132;
        int rowStep = 46;
        for (int i = 0; i < drinks.length; i++) {
            CafeDrinkType d = drinks[i];
            boolean canAfford = cash >= d.getPrice();

            g.setColor(i % 2 == 0 ? new Color(255, 255, 255, 12) : new Color(255, 255, 255, 6));
            g.fillRoundRect(26, rowY - 26, w - 52, 38, 10, 10);

            g.setFont(new Font("SansSerif", Font.BOLD, 20));
            g.setColor(canAfford ? gold : new Color(130, 130, 138));
            g.drawString("[" + (i + 1) + "]", 38, rowY);

            g.setColor(canAfford ? Color.WHITE : new Color(145, 148, 156));
            g.drawString(d.getDisplayName(), 82, rowY);

            g.setFont(new Font("SansSerif", Font.PLAIN, 15));
            g.setColor(new Color(178, 190, 206));
            g.drawString(d.getDescription(), 335, rowY - 1);

            g.setFont(new Font("SansSerif", Font.BOLD, 21));
            g.setColor(canAfford ? new Color(122, 232, 156) : new Color(224, 96, 92));
            g.drawString("$" + d.getPrice(), w - 82, rowY);

            rowY += rowStep;
        }

        // Footer actions
        g.setColor(new Color(255, 255, 255, 30));
        g.fillRect(26, h - 54, w - 52, 1);
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.setColor(new Color(176, 190, 208));
        g.drawString("[1-6] Order Drink   |   Sit at any Cafe Table/Stool [E] to Drink   |   [ESC] Leave Counter", 32, h - 22);

        g.dispose();
        return bufferedImageToTexture(img);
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
