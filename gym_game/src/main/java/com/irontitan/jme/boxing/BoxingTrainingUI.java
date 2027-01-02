package com.irontitan.jme.boxing;

import com.irontitan.jme.exercise.HeavyBagController;
import com.irontitan.jme.ui.ModernUiTheme;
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
import java.util.List;

/**
 * Crisp UI overlays for Phase 4 Advanced Boxing Training & Championship Ring Sparring:
 * 1. Non-obstructing right-side Heavy Bag Training HUD (live combo callout, landed hits, power meter, controls)
 * 2. Centered Boxing Ring Sparring Menu ("Start Sparring" opponent selector)
 * 3. Top Broadcast Sparring Match HUD (Player vs NPC Boxer stamina, clean hits, round timer, status banner)
 */
public final class BoxingTrainingUI {

    public record SparringOpponentEntry(String npcId, String displayName, String styleLabel, String difficultyTag) {}

    private final AssetManager assetManager;
    private final Node guiNode;
    private final Picture bagHudCard;
    private final Picture ringMenuCard;
    private final Picture sparringHudCard;

    private boolean bagHudOpen = false;
    private boolean ringMenuOpen = false;
    private boolean sparringHudOpen = false;

    private String lastBagSig = "";
    private String lastSparSig = "";

    public BoxingTrainingUI(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;

        int bw = 345;
        int bh = 315;
        this.bagHudCard = new Picture("HeavyBagBoxingHud");
        this.bagHudCard.setWidth(bw);
        this.bagHudCard.setHeight(bh);
        this.bagHudCard.setPosition(screenW - bw - 18f, screenH - bh - 54f);

        int mw = 820;
        int mh = 400;
        this.ringMenuCard = new Picture("BoxingRingMenuCard");
        this.ringMenuCard.setWidth(mw);
        this.ringMenuCard.setHeight(mh);
        this.ringMenuCard.setPosition((screenW - mw) * 0.5f, (screenH - mh) * 0.5f - 10f);

        int sw = 760;
        int sh = 148;
        this.sparringHudCard = new Picture("SparringMatchHud");
        this.sparringHudCard.setWidth(sw);
        this.sparringHudCard.setHeight(sh);
        this.sparringHudCard.setPosition((screenW - sw) * 0.5f, screenH - sh - 38f);
    }

    public boolean isRingMenuOpen() {
        return ringMenuOpen;
    }

    public void updateBagHud(HeavyBagController bag) {
        if (bag == null) {
            hideBagHud();
            return;
        }
        String moveName = bag.getActiveMove() != null ? bag.getActiveMove().getDisplayName()
                : (bag.isBlocking() ? "Guard Block" : "Orthodox Guard");
        int powBucket = Math.round(bag.getLastImpactPower() * 10f);
        String sig = bag.getTotalLandedStrikes() + "|" + moveName + "|" + bag.getLastComboLabel() + "|" + powBucket;
        if (!bagHudOpen || !sig.equals(lastBagSig)) {
            lastBagSig = sig;
            bagHudCard.setTexture(assetManager, renderBagHudTexture(bag, moveName), true);
            if (bagHudCard.getParent() == null) {
                guiNode.attachChild(bagHudCard);
            }
            bagHudOpen = true;
        }
    }

    public void hideBagHud() {
        if (bagHudOpen) {
            bagHudOpen = false;
            lastBagSig = "";
            bagHudCard.removeFromParent();
        }
    }

    public void openRingMenu(List<SparringOpponentEntry> opponents) {
        ringMenuOpen = true;
        ringMenuCard.setTexture(assetManager, renderRingMenuTexture(opponents), true);
        if (ringMenuCard.getParent() == null) {
            guiNode.attachChild(ringMenuCard);
        }
    }

    public void closeRingMenu() {
        ringMenuOpen = false;
        ringMenuCard.removeFromParent();
    }

    public void updateSparringHud(String opponentName,
                                  float playerStamina, float npcStamina,
                                  int playerHits, int npcHits,
                                  float timeRemaining,
                                  String calloutLine) {
        String sig = opponentName + "|" + Math.round(playerStamina) + "|" + Math.round(npcStamina)
                + "|" + playerHits + "|" + npcHits + "|" + Math.round(timeRemaining) + "|" + calloutLine;
        if (!sparringHudOpen || !sig.equals(lastSparSig)) {
            lastSparSig = sig;
            sparringHudCard.setTexture(assetManager, renderSparringHudTexture(
                    opponentName, playerStamina, npcStamina, playerHits, npcHits, timeRemaining, calloutLine), true);
            if (sparringHudCard.getParent() == null) {
                guiNode.attachChild(sparringHudCard);
            }
            sparringHudOpen = true;
        }
    }

    public void hideSparringHud() {
        if (sparringHudOpen) {
            sparringHudOpen = false;
            lastSparSig = "";
            sparringHudCard.removeFromParent();
        }
    }

    public void hideAll() {
        hideBagHud();
        closeRingMenu();
        hideSparringHud();
    }

    private Texture2D renderBagHudTexture(HeavyBagController bag, String activeMoveName) {
        int w = 420;
        int h = 390;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 18, ModernUiTheme.ACCENT_CRIMSON);

        g.setFont(ModernUiTheme.displayFont(20f, 0.05f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString("HEAVY BAG", 20, 38);
        ModernUiTheme.drawStatusPill(g, w - 122, 16, 102, 28,
                "HITS  " + bag.getTotalLandedStrikes(), ModernUiTheme.ACCENT_GOLD);

        // Live combo pill
        g.setColor(new Color(232, 74, 72, 28));
        g.fillRoundRect(18, 52, w - 36, 48, 10, 10);
        g.setColor(ModernUiTheme.ACCENT_CRIMSON);
        g.fillRoundRect(20, 58, 4, 36, 3, 3);
        g.setFont(ModernUiTheme.headingFont(15.5f));
        g.setColor(ModernUiTheme.ACCENT_GOLD);
        String combo = bag.getLastComboLabel();
        if (combo.length() > 36) combo = combo.substring(0, 36);
        g.drawString(combo, 32, 73);
        g.setFont(ModernUiTheme.bodyFont(12.5f, false));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("Active: " + activeMoveName, 32, 92);

        // Impact Power Meter
        g.setFont(ModernUiTheme.displayFont(12f, 0.08f));
        g.setColor(ModernUiTheme.TEXT_MUTED);
        g.drawString("IMPACT POWER", 20, 120);
        ModernUiTheme.drawProgressBar(g, 20, 128, w - 40, 14,
                Math.max(0.04f, bag.getLastImpactPower()),
                bag.getLastImpactPower() > 0.72f ? ModernUiTheme.ACCENT_CRIMSON : ModernUiTheme.ACCENT_GOLD);

        String[][] rows = {
                {"J / 1", "Lead Jab  (x2 = Double Jab)"},
                {"K / 2", "Rear Cross  (J -> K = 1-2)"},
                {"U / 3", "Left Hook  (J -> K -> U)"},
                {"4", "Right Hook  (3 -> 4 / 4 -> 2)"},
                {"5", "Power Uppercut  (J -> K -> 5)"},
                {"L", "Hold High Guard Block"},
                {"WASD", "Boxing Footwork & Circling"}
        };
        int y = 156;
        for (String[] row : rows) {
            int kw = ModernUiTheme.drawKeycap(g, row[0], 20, y, 22, ModernUiTheme.ACCENT_CYAN);
            g.setFont(ModernUiTheme.bodyFont(13.5f, false));
            g.setColor(ModernUiTheme.TEXT_PRIMARY);
            g.drawString(row[1], Math.max(96, 28 + kw), y + 16);
            y += 27;
        }

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(20, h - 42, w - 40, 1);
        int ex = 88;
        ex += ModernUiTheme.drawKeycap(g, "E", ex, h - 34, 24, ModernUiTheme.ACCENT_EMERALD) + 10;
        g.setFont(ModernUiTheme.bodyFont(14f, true));
        g.setColor(ModernUiTheme.ACCENT_EMERALD);
        g.drawString("Finish Heavy Bag Session", ex, h - 17);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private Texture2D renderRingMenuTexture(List<SparringOpponentEntry> opponents) {
        int w = 920;
        int h = 445;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 20, ModernUiTheme.ACCENT_CRIMSON);

        g.setFont(ModernUiTheme.displayFont(24f, 0.06f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString("CHAMPIONSHIP BOXING RING", 28, 43);
        ModernUiTheme.drawStatusPill(g, w - 196, 16, 168, 30, "START SPARRING", ModernUiTheme.ACCENT_CRIMSON);

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(26, 60, w - 52, 1);

        g.setFont(ModernUiTheme.italicFont(16f));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("Choose an eligible gym boxer for a controlled 60-second sparring round:", 28, 88);

        int y = 108;
        for (int i = 0; i < opponents.size(); i++) {
            SparringOpponentEntry opp = opponents.get(i);
            ModernUiTheme.drawOptionRow(g, 26, y, w - 52, 56,
                    String.valueOf(i + 1), "Start Sparring vs " + opp.displayName(),
                    opp.styleLabel(), opp.difficultyTag(),
                    i == 0, true, i == 0 ? ModernUiTheme.ACCENT_CRIMSON : ModernUiTheme.ACCENT_GOLD);
            y += 64;
        }

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(26, h - 50, w - 52, 1);
        int fx = 28;
        fx += ModernUiTheme.drawKeycap(g, "1-" + opponents.size(), fx, h - 40, 24, ModernUiTheme.ACCENT_CRIMSON) + 8;
        g.setFont(ModernUiTheme.bodyFont(14f, true));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("Start Sparring Round", fx, h - 23);
        fx += 174;
        fx += ModernUiTheme.drawKeycap(g, "ESC", fx, h - 40, 24, ModernUiTheme.TEXT_MUTED) + 8;
        g.drawString("Leave Ringside", fx, h - 23);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private Texture2D renderSparringHudTexture(String opponentName,
                                               float playerStamina, float npcStamina,
                                               int playerHits, int npcHits,
                                               float timeRemaining,
                                               String calloutLine) {
        int w = 880;
        int h = 172;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 18, ModernUiTheme.ACCENT_GOLD);

        int sec = Math.max(0, (int) Math.ceil(timeRemaining));
        String clock = String.format("0:%02d", sec);
        ModernUiTheme.drawStatusPill(g, w / 2 - 54, 16, 108, 44, clock, ModernUiTheme.ACCENT_GOLD);

        // Left: Player (Red Corner)
        g.setFont(ModernUiTheme.displayFont(17f, 0.04f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString("YOU  •  RED CORNER", 24, 34);
        g.setFont(ModernUiTheme.bodyFont(14f, true));
        g.setColor(ModernUiTheme.ACCENT_EMERALD);
        g.drawString("Hits: " + playerHits, 286, 34);
        ModernUiTheme.drawProgressBar(g, 24, 44, 336, 18, playerStamina / 100f, ModernUiTheme.ACCENT_CRIMSON);

        // Right: NPC Boxer (Blue Corner)
        g.setFont(ModernUiTheme.displayFont(17f, 0.04f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString(opponentName.toUpperCase() + "  •  BLUE", w - 360, 34);
        g.setFont(ModernUiTheme.bodyFont(14f, true));
        g.setColor(ModernUiTheme.ACCENT_CYAN);
        g.drawString("Hits: " + npcHits, w - 92, 34);
        ModernUiTheme.drawProgressBar(g, w - 360, 44, 336, 18, npcStamina / 100f, ModernUiTheme.ACCENT_CYAN);

        g.setFont(ModernUiTheme.headingFont(17f));
        g.setColor(ModernUiTheme.ACCENT_GOLD);
        g.drawString(calloutLine != null ? calloutLine : "Box! Keep your guard up.", 26, 98);

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(24, 116, w - 48, 1);
        g.setFont(ModernUiTheme.bodyFont(13f, true));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("[J/1] Jab  •  [K/2] Cross  •  [U/3] L-Hook  •  [4] R-Hook  •  [5] Uppercut  •  [L] Block  •  [Space] Slip  •  [R] Reset  •  [E/Esc] End", 24, 145);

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
