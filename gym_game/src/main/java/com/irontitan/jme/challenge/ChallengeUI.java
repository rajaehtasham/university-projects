package com.irontitan.jme.challenge;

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
        int h = 480;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        Color accent = ModernUiTheme.ACCENT_AMBER;
        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 20, accent);

        g.setFont(ModernUiTheme.displayFont(25f, 0.06f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString("FITNESS CHALLENGES", 28, 43);
        ModernUiTheme.drawStatusPill(g, w - 210, 16, 182, 32,
                "BADGES  " + completedIds.size() + " / " + all.size(), ModernUiTheme.ACCENT_EMERALD);

        // Category tabs ([Tab] to switch category)
        int tabX = 28;
        for (ChallengeCategory cat : ChallengeCategory.values()) {
            boolean active = (cat == selectedCategory);
            ModernUiTheme.drawStatusPill(g, tabX, 62, 224, 34,
                    cat.getLabel().toUpperCase(), active ? accent : ModernUiTheme.TEXT_MUTED);
            tabX += 236;
        }
        ModernUiTheme.drawKeycap(g, "TAB", w - 190, 67, 24, accent);
        g.setFont(ModernUiTheme.bodyFont(13.5f, true));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("Switch Category", w - 134, 84);

        g.setFont(ModernUiTheme.bodyFont(14.5f, preferredOpp != null && !preferredOpp.isEmpty()));
        g.setColor(preferredOpp != null && !preferredOpp.isEmpty() ? ModernUiTheme.ACCENT_GOLD : ModernUiTheme.TEXT_SECONDARY);
        g.drawString(preferredOpp != null && !preferredOpp.isEmpty()
                ? "Selected Rival: " + preferredOpp + "  (Live Animated NPC Competition)"
                : "Compete head-to-head against animated gym rivals — only full completed reps count!", 28, 120);

        List<ChallengeDefinition> filtered = all.stream().filter(c -> c.getCategory() == selectedCategory).toList();
        int rowY = 136;
        for (int i = 0; i < filtered.size() && i < 4; i++) {
            ChallengeDefinition c = filtered.get(i);
            boolean done = completedIds.contains(c.getId());
            String targetTag = c.isDurationBased()
                    ? " (" + (int) c.getTargetValue() + "s)"
                    : " (" + (int) c.getTargetValue() + " reps)";
            String rewardStr = "+$" + c.getRewardCash() + "  •  +" + c.getRewardXp() + " XP" + (done ? "  [DONE]" : "");
            ModernUiTheme.drawOptionRow(g, 26, rowY, w - 52, 62,
                    String.valueOf(i + 1), c.getTitle() + targetTag, c.getDescription(), rewardStr,
                    i == 0, true, done ? ModernUiTheme.ACCENT_EMERALD : accent);
            rowY += 70;
        }

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(26, h - 48, w - 52, 1);
        int fx = 28;
        fx += ModernUiTheme.drawKeycap(g, "1-" + filtered.size(), fx, h - 38, 24, accent) + 8;
        g.setFont(ModernUiTheme.bodyFont(14f, true));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("Start Challenge", fx, h - 21);
        fx += 140;
        fx += ModernUiTheme.drawKeycap(g, "TAB", fx, h - 38, 24, ModernUiTheme.ACCENT_CYAN) + 8;
        g.drawString("Category", fx, h - 21);
        fx += 96;
        fx += ModernUiTheme.drawKeycap(g, "ESC", fx, h - 38, 24, ModernUiTheme.TEXT_MUTED) + 8;
        g.drawString("Close", fx, h - 21);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private Texture2D renderHudTexture(ChallengeDefinition def, float playerVal, float npcVal,
                                       String oppName, float timeLeft, boolean waiting) {
        int w = 440;
        int h = 210;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 3, 3, w - 6, h - 6, 16, ModernUiTheme.ACCENT_AMBER);

        g.setFont(ModernUiTheme.displayFont(17f, 0.05f));
        g.setColor(ModernUiTheme.ACCENT_GOLD);
        g.drawString(def.getTitle().toUpperCase(), 18, 29);

        ModernUiTheme.drawStatusPill(g, w - 76, 11, 60, 26,
                String.format("%.0fs", Math.max(0f, timeLeft)), ModernUiTheme.ACCENT_CYAN);

        g.setFont(ModernUiTheme.bodyFont(13.5f, false));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString(def.getObjectiveText(), 18, 52);

        String unit = def.isDurationBased() ? "s" : " reps";
        float target = Math.max(1f, def.getTargetValue());

        g.setFont(ModernUiTheme.bodyFont(14f, true));
        g.setColor(ModernUiTheme.ACCENT_EMERALD);
        String pStr = def.isDurationBased()
                ? String.format("YOU: %.1f / %.0f%s", playerVal, target, unit)
                : String.format("YOU: %d / %d%s", (int) playerVal, (int) target, unit);
        g.drawString(pStr, 18, 82);
        ModernUiTheme.drawProgressBar(g, 18, 90, w - 36, 16, playerVal / target, ModernUiTheme.ACCENT_EMERALD);

        g.setColor(ModernUiTheme.ACCENT_CRIMSON);
        String nStr = def.isDurationBased()
                ? String.format("%s: %.1f / %.0f%s", oppName.toUpperCase(), npcVal, target, unit)
                : String.format("%s: %d / %d%s", oppName.toUpperCase(), (int) npcVal, (int) target, unit);
        g.drawString(nStr, 18, 134);
        ModernUiTheme.drawProgressBar(g, 18, 142, w - 36, 16, npcVal / target, ModernUiTheme.ACCENT_CRIMSON);

        g.setFont(ModernUiTheme.bodyFont(12.5f, false));
        g.setColor(ModernUiTheme.TEXT_MUTED);
        g.drawString(waiting ? "Starting exercise..." : "Complete full reps cleanly  •  [ESC] Forfeit", 18, 188);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private Texture2D renderResultTexture(String headline, String summary, boolean victory) {
        int w = 720;
        int h = 148;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        Color border = victory ? ModernUiTheme.ACCENT_EMERALD : ModernUiTheme.ACCENT_AMBER;
        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 18, border);

        g.setFont(ModernUiTheme.displayFont(27f, 0.05f));
        g.setColor(border);
        g.drawString(headline, 28, 54);

        g.setFont(ModernUiTheme.bodyFont(18.5f, false));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString(summary, 28, 98);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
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
