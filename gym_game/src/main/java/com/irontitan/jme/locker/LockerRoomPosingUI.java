package com.irontitan.jme.locker;

import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.irontitan.jme.ui.ModernUiTheme;
import com.irontitan.model.CharacterStats;
import com.jme3.asset.AssetManager;
import com.jme3.scene.Node;
import com.jme3.texture.Texture2D;
import com.jme3.ui.Picture;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Premium UI overlays for the Locker Room & Bodybuilding Posing feature,
 * styled identically to CafeMenuUI and ChallengeUI:
 * 1. Centered Locker Room Interaction Menu (Bodybuilding Posing, Freshen Up, Switch Top)
 * 2. Non-obstructing right-side Bodybuilding Posing HUD listing all 8 poses + Put Shirt Back On
 */
public final class LockerRoomPosingUI {

    private final AssetManager assetManager;
    private final Node guiNode;
    private final Picture lockerMenuCard;
    private final Picture posingPanelCard;

    private boolean lockerMenuOpen = false;
    private boolean posingPanelOpen = false;
    private String menuFeedback = "Welcome to the Locker Room. Choose an option below.";

    public LockerRoomPosingUI(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;

        int mw = 780;
        int mh = 360;
        this.lockerMenuCard = new Picture("LockerRoomMenuCard");
        this.lockerMenuCard.setWidth(mw);
        this.lockerMenuCard.setHeight(mh);
        this.lockerMenuCard.setPosition((screenW - mw) * 0.5f, (screenH - mh) * 0.5f - 10f);

        int pw = 355;
        int ph = 540;
        this.posingPanelCard = new Picture("BodybuildingPosingPanel");
        this.posingPanelCard.setWidth(pw);
        this.posingPanelCard.setHeight(ph);
        this.posingPanelCard.setPosition(screenW - pw - 20f, (screenH - ph) * 0.5f + 10f);
    }

    public boolean isLockerMenuOpen() {
        return lockerMenuOpen;
    }

    public boolean isPosingPanelOpen() {
        return posingPanelOpen;
    }

    public void openLockerMenu(CharacterStats stats, UpperGarment currentTop, boolean shirtless, String feedback) {
        this.menuFeedback = feedback != null ? feedback : "Locker Room — Grooming, Changing & Posing Area";
        this.lockerMenuOpen = true;
        refreshLockerMenu(stats, currentTop, shirtless);
        if (lockerMenuCard.getParent() == null) {
            guiNode.attachChild(lockerMenuCard);
        }
    }

    public void refreshLockerMenu(CharacterStats stats, UpperGarment currentTop, boolean shirtless) {
        if (!lockerMenuOpen) {
            return;
        }
        lockerMenuCard.setTexture(assetManager, renderLockerMenuTexture(stats, currentTop, shirtless), true);
    }

    public void setLockerFeedbackAndRefresh(CharacterStats stats, UpperGarment currentTop, boolean shirtless, String msg) {
        this.menuFeedback = msg;
        refreshLockerMenu(stats, currentTop, shirtless);
    }

    public void closeLockerMenu() {
        lockerMenuOpen = false;
        lockerMenuCard.removeFromParent();
    }

    public void openPosingPanel(BodybuildingPose activePose) {
        openPosingPanel(activePose, 0, 0);
    }

    public void openPosingPanel(BodybuildingPose activePose, int page, int camPreset) {
        posingPanelOpen = true;
        refreshPosingPanel(activePose, page, camPreset);
        if (posingPanelCard.getParent() == null) {
            guiNode.attachChild(posingPanelCard);
        }
    }

    public void refreshPosingPanel(BodybuildingPose activePose) {
        refreshPosingPanel(activePose, 0, 0);
    }

    public void refreshPosingPanel(BodybuildingPose activePose, int page, int camPreset) {
        if (!posingPanelOpen) {
            return;
        }
        posingPanelCard.setTexture(assetManager, renderPosingPanelTexture(activePose, page, camPreset), true);
    }

    public void closePosingPanel() {
        posingPanelOpen = false;
        posingPanelCard.removeFromParent();
    }

    public void closeAll() {
        closeLockerMenu();
        closePosingPanel();
    }

    private Texture2D renderLockerMenuTexture(CharacterStats stats, UpperGarment currentTop, boolean shirtless) {
        int w = 880;
        int h = 416;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 20, ModernUiTheme.ACCENT_CYAN);

        // Header
        g.setFont(ModernUiTheme.displayFont(25f, 0.06f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        String headerTitle = "LOCKER ROOM";
        g.drawString(headerTitle, 28, 44);
        int subX = 28 + g.getFontMetrics().stringWidth(headerTitle) + 20;
        g.setFont(ModernUiTheme.bodyFont(13.5f, false));
        g.setColor(ModernUiTheme.TEXT_MUTED);
        g.drawString("CHANGING  •  GROOMING  •  MIRROR POSING", subX, 43);

        int energy = stats != null ? (int) Math.round(stats.getEnergy()) : 100;
        int maxEnergy = stats != null ? (int) Math.round(stats.getMaxEnergy()) : 100;
        ModernUiTheme.drawStatusPill(g, w - 206, 18, 178, 32,
                "ENERGY  " + energy + " / " + maxEnergy, ModernUiTheme.ACCENT_CYAN);

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(26, 62, w - 52, 1);

        g.setFont(ModernUiTheme.italicFont(16f));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString(menuFeedback, 28, 90);

        String topLabel = formatGarmentName(currentTop);
        String[][] options = shirtless
                ? new String[][]{
                    {"1", "Mirror Bodybuilding Posing", "Face the full-length mirror & perform all 16 poses", "16 POSES"},
                    {"2", "Freshen Up at Vanity", "Wash up & towel off at the grooming sinks", "+25 ENERGY"},
                    {"3", "Switch Sportswear Top", "Current top: " + topLabel + " (cycle gym outfit)", "OUTFIT"},
                    {"4", "Put Shirt Back On", "Restore your " + topLabel + " and return to normal gameplay", "RESTORE"}
                }
                : new String[][]{
                    {"1", "Mirror Bodybuilding Posing", "Remove shirt naturally & perform all 16 mirror poses", "16 POSES"},
                    {"2", "Freshen Up at Vanity", "Wash up & towel off at the grooming sinks", "+25 ENERGY"},
                    {"3", "Switch Sportswear Top", "Current top: " + topLabel + " (cycle gym outfit)", "OUTFIT"}
                };

        int y = 112;
        int rowH = 54;
        for (int i = 0; i < options.length; i++) {
            ModernUiTheme.drawOptionRow(g, 26, y, w - 52, rowH,
                    options[i][0], options[i][1], options[i][2], options[i][3],
                    i == 0, true, i == 0 ? ModernUiTheme.ACCENT_GOLD : ModernUiTheme.ACCENT_CYAN);
            y += rowH + 10;
        }

        // Footer
        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(26, h - 48, w - 52, 1);
        int fx = 28;
        fx += ModernUiTheme.drawKeycap(g, shirtless ? "1-4" : "1-3", fx, h - 38, 24, ModernUiTheme.ACCENT_CYAN) + 10;
        g.setFont(ModernUiTheme.bodyFont(14f, true));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("Select Option", fx, h - 21);
        fx += 126;
        fx += ModernUiTheme.drawKeycap(g, "ESC", fx, h - 38, 24, ModernUiTheme.TEXT_MUTED) + 10;
        g.drawString("Close Menu", fx, h - 21);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private Texture2D renderPosingPanelTexture(BodybuildingPose activePose, int page, int camPreset) {
        int w = 440;
        int h = 710;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 20, ModernUiTheme.ACCENT_GOLD);

        // Header + Page pill
        g.setFont(ModernUiTheme.displayFont(21f, 0.06f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString("MIRROR POSING", 22, 39);
        ModernUiTheme.drawStatusPill(g, w - 154, 15, 134, 28,
                page == 0 ? "PAGE 1/2  [TAB]" : "PAGE 2/2  [TAB]", ModernUiTheme.ACCENT_CYAN);

        // Active pose showcase header
        String activeTitle = (activePose != null)
                ? ("#" + activePose.getSlotNumber() + "  " + activePose.getDisplayName())
                : "Front Relaxed";
        String activeSub = (activePose != null)
                ? activePose.getSubtitle()
                : "Select any pose [1-8] or [Q]/[R] Prev/Next";
        g.setColor(new Color(238, 180, 68, 24));
        g.fillRoundRect(20, 52, w - 40, 54, 11, 11);
        g.setColor(ModernUiTheme.ACCENT_GOLD);
        g.fillRoundRect(22, 58, 4, 42, 3, 3);
        g.setFont(ModernUiTheme.headingFont(15.5f));
        g.setColor(ModernUiTheme.ACCENT_GOLD);
        g.drawString(activeTitle, 36, 74);
        g.setFont(ModernUiTheme.bodyFont(12f, false));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString(activeSub, 36, 95);

        // Current page of 8 poses (Page 0: 1..8, Page 1: 9..16)
        BodybuildingPose[] all = BodybuildingPose.values();
        int startIdx = page * 8;
        int rowY = 116;
        for (int i = 0; i < 8 && (startIdx + i) < all.length; i++) {
            BodybuildingPose pose = all[startIdx + i];
            boolean selected = (pose == activePose);
            ModernUiTheme.drawOptionRow(g, 20, rowY, w - 40, 40,
                    String.valueOf(i + 1), pose.getDisplayName(), null,
                    pose.getCategory().toUpperCase(),
                    selected, true, ModernUiTheme.ACCENT_GOLD);
            rowY += 46;
        }

        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(20, rowY + 4, w - 40, 1);

        // Quick controls row
        int utilY = rowY + 14;
        String camName = switch (camPreset) {
            case 0 -> "Mirror 3/4";
            case 1 -> "Direct Mirror";
            default -> "360° Orbit";
        };
        int kx = 22;
        kx += ModernUiTheme.drawKeycap(g, "Q", kx, utilY, 24, ModernUiTheme.ACCENT_CYAN) + 6;
        g.setFont(ModernUiTheme.bodyFont(13f, true));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString("Prev", kx, utilY + 17);
        kx += 42;
        kx += ModernUiTheme.drawKeycap(g, "R", kx, utilY, 24, ModernUiTheme.ACCENT_CYAN) + 6;
        g.drawString("Next", kx, utilY + 17);
        kx += 44;
        kx += ModernUiTheme.drawKeycap(g, "9", kx, utilY, 24, ModernUiTheme.ACCENT_CYAN) + 6;
        g.drawString("Relax", kx, utilY + 17);
        kx += 48;
        kx += ModernUiTheme.drawKeycap(g, "V", kx, utilY, 24, ModernUiTheme.ACCENT_GOLD) + 6;
        g.drawString(camName, kx, utilY + 17);

        // Prominent Put Shirt Back On button row
        int exitY = utilY + 38;
        ModernUiTheme.drawOptionRow(g, 20, exitY, w - 40, 44,
                "0 / E", "Put Shirt Back On & Exit", null, "ESC",
                true, true, ModernUiTheme.ACCENT_EMERALD);

        g.setFont(ModernUiTheme.bodyFont(12.5f, false));
        g.setColor(ModernUiTheme.TEXT_MUTED);
        g.drawString("Move Mouse or [A]/[D] to Orbit Camera Around Mirror", 58, h - 18);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private static String formatGarmentName(UpperGarment garment) {
        if (garment == null) {
            return "Tracksuit Jacket";
        }
        return switch (garment) {
            case TRACKSUIT_JACKET -> "Tracksuit Jacket";
            case FITTED_TSHIRT -> "Fitted T-Shirt";
            case COMPRESSION_TOP -> "Compression Top";
            case ATHLETIC_TANK -> "Athletic Tank";
        };
    }
}
