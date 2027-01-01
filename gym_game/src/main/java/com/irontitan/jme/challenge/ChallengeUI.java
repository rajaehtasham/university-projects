package com.irontitan.jme.challenge;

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
import java.util.Set;

/**
 * Sleek UI for the Phase 5 Fitness Challenge System:
 * 1. Challenge Selection Menu (categorized Strength, Endurance, Repetition + unlocked badges)
 * 2. Compact live top-right Active Challenge HUD (Objective, Player vs NPC Opponent progress bar, timer)
 * 3. Clean Result Toast Banner announcing Winner, Scores, and Rewards
 */
public final class ChallengeUI {

    private final AssetManager assetManager;
    private final Node guiNode;
    private final Picture menuCard;
    private final Picture hudCard;
    private final Picture resultCard;

    private boolean menuOpen = false;
    private ChallengeCategory selectedCategory = ChallengeCategory.STRENGTH;
    private String lastHudSignature = "";
    private float resultTimer = 0f;

    public ChallengeUI(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;

        int mw = 880;
        int mh = 430;
        this.menuCard = new Picture("ChallengeMenuCard");
        this.menuCard.setWidth(mw);
        this.menuCard.setHeight(mh);
        this.menuCard.setPosition((screenW - mw) * 0.5f, (screenH - mh) * 0.5f - 10f);

        int hw = 390;
        int hh = 185;
        this.hudCard = new Picture("ChallengeActiveHud");
        this.hudCard.setWidth(hw);
        this.hudCard.setHeight(hh);
        this.hudCard.setPosition(screenW - hw - 18f, screenH - hh - 18f);

        int rw = 640;
        int rh = 135;
        this.resultCard = new Picture("ChallengeResultBanner");
        this.resultCard.setWidth(rw);
        this.resultCard.setHeight(rh);
        this.resultCard.setPosition((screenW - rw) * 0.5f, screenH - rh - 105f);
    }

    public boolean isMenuOpen() {
        return menuOpen;
    }

    public ChallengeCategory getSelectedCategory() {
        return selectedCategory;
    }

    public void setSelectedCategory(ChallengeCategory cat, List<ChallengeDefinition> all, Set<String> completedIds, String preferredOpponentName) {
        this.selectedCategory = cat;
        if (menuOpen) {
            refreshMenu(all, completedIds, preferredOpponentName);
        }
    }

    public void openMenu(List<ChallengeDefinition> all, Set<String> completedIds, String preferredOpponentName) {
        this.menuOpen = true;
        refreshMenu(all, completedIds, preferredOpponentName);
        if (menuCard.getParent() == null) {
            guiNode.attachChild(menuCard);
        }
    }

    public void closeMenu() {
        this.menuOpen = false;
        menuCard.removeFromParent();
    }

    public void refreshMenu(List<ChallengeDefinition> all, Set<String> completedIds, String preferredOpponentName) {
        Texture2D tex = renderMenuTexture(all, completedIds, preferredOpponentName);
        menuCard.setTexture(assetManager, tex, true);
    }

    public void updateActiveHud(ChallengeDefinition def, float playerVal, float npcVal,
                                String opponentName, float timeLeft, boolean waitingToMount) {
        String sig = def.getId() + "|" + Math.round(playerVal * 2) + "|" + Math.round(npcVal * 2)
                + "|" + Math.round(timeLeft) + "|" + waitingToMount;
        if (!sig.equals(lastHudSignature)) {
            lastHudSignature = sig;
            hudCard.setTexture(assetManager, renderHudTexture(def, playerVal, npcVal, opponentName, timeLeft, waitingToMount), true);
        }
        if (hudCard.getParent() == null) {
            guiNode.attachChild(hudCard);
        }
    }

    public void hideActiveHud() {
        lastHudSignature = "";
        hudCard.removeFromParent();
    }

    public void showResult(String headline, String summary, boolean victory) {
        resultCard.setTexture(assetManager, renderResultTexture(headline, summary, victory), true);
        resultTimer = 5.5f;
        if (resultCard.getParent() == null) {
            guiNode.attachChild(resultCard);
        }
    }

    public void update(float dt) {
        if (resultTimer > 0f) {
            resultTimer -= dt;
            if (resultTimer <= 0f) {
                resultCard.removeFromParent();
            }
        }
    }

    private Texture2D renderMenuTexture(List<ChallengeDefinition> all, Set<String> completedIds, String preferredOpp) {
        int w = 960;
        int h = 470;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color accent = new Color(235, 134, 52);
        g.setColor(new Color(12, 15, 22, 238));
        g.fillRoundRect(4, 4, w - 8, h - 8, 22, 22);
        g.setColor(accent);
        g.setStroke(new BasicStroke(3.2f));
        g.drawRoundRect(4, 4, w - 8, h - 8, 22, 22);

        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        g.setColor(Color.WHITE);
        g.drawString("IRON TITAN FITNESS CHALLENGES", 28, 44);

        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.setColor(new Color(134, 224, 164));
        g.drawString("BADGES EARNED: " + completedIds.size() + " / " + all.size(), w - 235, 42);

        // Category tabs ([Q] / [Tab] to switch category)
        int tabX = 28;
        for (ChallengeCategory cat : ChallengeCategory.values()) {
            boolean active = (cat == selectedCategory);
            g.setColor(active ? accent : new Color(36, 42, 56));
            g.fillRoundRect(tabX, 62, 235, 34, 10, 10);
            g.setFont(new Font("SansSerif", Font.BOLD, 16));
            g.setColor(active ? new Color(16, 18, 24) : new Color(186, 198, 214));
            g.drawString(cat.getLabel().toUpperCase(), tabX + 16, 85);
            tabX += 248;
        }
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        g.setColor(new Color(175, 188, 206));
        g.drawString("[TAB] Switch Category", w - 175, 84);

        if (preferredOpp != null && !preferredOpp.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, 15));
            g.setColor(new Color(255, 206, 112));
            g.drawString("Selected Rival: " + preferredOpp + "  (Live Animated NPC Competition!)", 28, 120);
        } else {
            g.setFont(new Font("SansSerif", Font.PLAIN, 15));
            g.setColor(new Color(186, 198, 214));
            g.drawString("Compete head-to-head against animated gym rivals — only full completed reps count!", 28, 120);
        }

        // Filtered challenges for active category
        List<ChallengeDefinition> filtered = all.stream().filter(c -> c.getCategory() == selectedCategory).toList();
        int rowY = 162;
        for (int i = 0; i < filtered.size() && i < 4; i++) {
            ChallengeDefinition c = filtered.get(i);
            boolean done = completedIds.contains(c.getId());

            g.setColor(new Color(255, 255, 255, i % 2 == 0 ? 14 : 8));
            g.fillRoundRect(26, rowY - 30, w - 52, 62, 12, 12);

            g.setFont(new Font("SansSerif", Font.BOLD, 20));
            g.setColor(accent);
            g.drawString("[" + (i + 1) + "]", 40, rowY - 2);

            String targetTag = c.isDurationBased()
                    ? "  (" + (int) c.getTargetValue() + "s)"
                    : "  (" + (int) c.getTargetValue() + " reps)";
            g.setColor(Color.WHITE);
            g.drawString(c.getTitle() + targetTag + (done ? "  [DONE]" : ""), 84, rowY - 2);

            g.setFont(new Font("SansSerif", Font.PLAIN, 14));
            g.setColor(new Color(188, 200, 216));
            g.drawString(c.getDescription(), 84, rowY + 21);

            // Clean right-aligned rewards & badge (zero overlap with left description!)
            g.setFont(new Font("SansSerif", Font.BOLD, 16));
            g.setColor(new Color(122, 232, 156));
            String rewardStr = "+$" + c.getRewardCash() + "  +" + c.getRewardXp() + " XP";
            int rw = g.getFontMetrics().stringWidth(rewardStr);
            g.drawString(rewardStr, w - 42 - rw, rowY - 2);

            g.setFont(new Font("SansSerif", Font.PLAIN, 13));
            g.setColor(new Color(235, 198, 108));
            String badgeStr = "Badge: " + c.getBadgeName();
            int bw = g.getFontMetrics().stringWidth(badgeStr);
            g.drawString(badgeStr, w - 42 - bw, rowY + 21);

            rowY += 70;
        }

        g.setColor(new Color(255, 255, 255, 28));
        g.fillRect(26, h - 46, w - 52, 1);
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.setColor(new Color(184, 196, 214));
        g.drawString("[1-" + filtered.size() + "] Start Challenge   |   [TAB] Next Category   |   [ESC] Close", 32, h - 18);

        g.dispose();
        return toTexture(img);
    }

    private Texture2D renderHudTexture(ChallengeDefinition def, float playerVal, float npcVal,
                                       String oppName, float timeLeft, boolean waiting) {
        int w = 440;
        int h = 210;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(12, 16, 24, 224));
        g.fillRoundRect(3, 3, w - 6, h - 6, 16, 16);
        g.setColor(new Color(235, 146, 56));
        g.setStroke(new BasicStroke(2.6f));
        g.drawRoundRect(3, 3, w - 6, h - 6, 16, 16);

        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        g.setColor(new Color(246, 178, 78));
        g.drawString(def.getTitle().toUpperCase(), 16, 28);

        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.setColor(Color.WHITE);
        g.drawString(String.format("%.0fs", Math.max(0f, timeLeft)), w - 54, 28);

        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        g.setColor(new Color(188, 200, 218));
        g.drawString(def.getObjectiveText(), 16, 50);

        String unit = def.isDurationBased() ? "s" : " reps";
        float target = Math.max(1f, def.getTargetValue());

        // Player progress bar
        g.setFont(new Font("SansSerif", Font.BOLD, 15));
        g.setColor(new Color(110, 232, 156));
        String pStr = def.isDurationBased()
                ? String.format("YOU: %.1f / %.0f%s", playerVal, target, unit)
                : String.format("YOU: %d / %d%s", (int) playerVal, (int) target, unit);
        g.drawString(pStr, 16, 82);
        drawProgressBar(g, 16, 90, w - 32, 18, playerVal / target, new Color(72, 214, 134));

        // NPC Opponent progress bar
        g.setColor(new Color(245, 132, 112));
        String nStr = def.isDurationBased()
                ? String.format("%s: %.1f / %.0f%s", oppName.toUpperCase(), npcVal, target, unit)
                : String.format("%s: %d / %d%s", oppName.toUpperCase(), (int) npcVal, (int) target, unit);
        g.drawString(nStr, 16, 134);
        drawProgressBar(g, 16, 142, w - 32, 18, npcVal / target, new Color(235, 96, 82));

        g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g.setColor(new Color(180, 192, 210));
        g.drawString(waiting ? "Starting exercise..." : "Complete full reps cleanly! [ESC] Forfeit", 16, 190);

        g.dispose();
        return toTexture(img);
    }

    private Texture2D renderResultTexture(String headline, String summary, boolean victory) {
        int w = 720;
        int h = 152;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color border = victory ? new Color(96, 226, 146) : new Color(238, 128, 86);
        g.setColor(new Color(12, 16, 24, 236));
        g.fillRoundRect(4, 4, w - 8, h - 8, 18, 18);
        g.setColor(border);
        g.setStroke(new BasicStroke(3.2f));
        g.drawRoundRect(4, 4, w - 8, h - 8, 18, 18);

        g.setFont(new Font("SansSerif", Font.BOLD, 30));
        g.setColor(border);
        g.drawString(headline, 28, 54);

        g.setFont(new Font("SansSerif", Font.PLAIN, 20));
        g.setColor(Color.WHITE);
        g.drawString(summary, 28, 102);

        g.dispose();
        return toTexture(img);
    }

    private void drawProgressBar(Graphics2D g, int x, int y, int w, int h, float frac, Color fill) {
        float c = Math.max(0f, Math.min(1f, frac));
        g.setColor(new Color(34, 40, 52));
        g.fillRoundRect(x, y, w, h, 8, 8);
        int fw = (int) (w * c);
        if (fw > 4) {
            g.setColor(fill);
            g.fillRoundRect(x, y, fw, h, 8, 8);
        }
    }

    private Texture2D toTexture(BufferedImage img) {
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
