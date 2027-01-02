package com.irontitan.jme.ui;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.scene.Node;
import com.jme3.ui.Picture;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Phase 8 Modern Unified HUD & Interaction Prompt Overlay.
 * Replaces raw retro BitmapText bars with razor-sharp glassmorphic UI cards:
 * 1. Top-Left Athlete Telemetry Bar (Level badge, live Energy bar, $Cash, Zone, FPS & Quality [F4])
 * 2. Bottom-Center Tactile Interaction Prompt ([ E ] keycap badge + crisp action text + smooth fade/slide)
 * 3. Bottom-Center/Top Toast Notification Banner (reps, XP, level-up, status feedback with smooth fade)
 *
 * Uses strict signature caching so GPU textures ONLY rebuild when displayed content changes (zero FPS overhead).
 */
public final class ModernHudOverlay {

    private final AssetManager assetManager;
    private final Node guiNode;
    private final int screenW;
    private final int screenH;

    // 1. Top-Left Athlete Telemetry Bar
    private final Picture topHudCard;
    private final float topHudW = 730f;
    private final float topHudH = 52f;
    private boolean topHudVisible = true;
    private String lastTopSig = "";

    // 2. Bottom-Center Tactile Interaction Prompt Pill
    private final Picture promptCard;
    private final float promptW = 680f;
    private final float promptH = 62f;
    private String currentPrompt = "";
    private String renderedPrompt = "";
    private float promptAlpha = 0f;

    // 3. Crisp Status / Rep Toast Pill
    private final Picture toastCard;
    private final float toastW = 740f;
    private final float toastH = 44f;
    private String currentToast = "";
    private String renderedToast = "";
    private float toastTimer = 0f;
    private float toastAlpha = 0f;

    public ModernHudOverlay(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;
        this.screenW = screenW;
        this.screenH = screenH;

        this.topHudCard = new Picture("ModernTopHudBar");
        this.topHudCard.setWidth(topHudW);
        this.topHudCard.setHeight(topHudH);
        this.topHudCard.setPosition(16f, screenH - topHudH - 14f);

        this.promptCard = new Picture("ModernInteractionPrompt");
        this.promptCard.setWidth(promptW);
        this.promptCard.setHeight(promptH);
        this.promptCard.setPosition((screenW - promptW) * 0.5f, 22f);

        this.toastCard = new Picture("ModernStatusToast");
        this.toastCard.setWidth(toastW);
        this.toastCard.setHeight(toastH);
        this.toastCard.setPosition((screenW - toastW) * 0.5f, 92f);
    }

    public void setTopHudVisible(boolean visible) {
        this.topHudVisible = visible;
        if (!visible) {
            topHudCard.removeFromParent();
        } else if (topHudCard.getParent() == null && !lastTopSig.isEmpty()) {
            guiNode.attachChild(topHudCard);
        }
    }

    public boolean isTopHudVisible() {
        return topHudVisible;
    }

    public void updateTopStats(int fps, String qualityLabel, int cash, int energy, int maxEnergy, int level, String zoneTag) {
        String sig = fps + "|" + qualityLabel + "|" + cash + "|" + energy + "|" + maxEnergy + "|" + level + "|" + zoneTag;
        if (!sig.equals(lastTopSig)) {
            lastTopSig = sig;
            topHudCard.setTexture(assetManager, renderTopHudTexture(fps, qualityLabel, cash, energy, maxEnergy, level, zoneTag), true);
        }
        if (topHudVisible && topHudCard.getParent() == null) {
            guiNode.attachChild(topHudCard);
        }
    }

    public void setPromptText(String text) {
        this.currentPrompt = (text != null) ? text.trim() : "";
    }

    public void showStatusToast(String message, float durationSeconds) {
        if (message == null || message.trim().isEmpty()) {
            this.currentToast = "";
            this.toastTimer = 0f;
            return;
        }
        this.currentToast = message.trim();
        this.toastTimer = Math.max(1.2f, durationSeconds);
    }

    public void update(float dt) {
        // Smooth fade + subtle 6px vertical rise on interaction prompt
        boolean wantPrompt = !currentPrompt.isEmpty();
        if (wantPrompt && !currentPrompt.equals(renderedPrompt)) {
            renderedPrompt = currentPrompt;
            promptCard.setTexture(assetManager, renderPromptTexture(renderedPrompt), true);
        }
        float targetPromptAlpha = wantPrompt ? 1.0f : 0.0f;
        promptAlpha = FastMath.interpolateLinear(FastMath.clamp(dt * 14f, 0f, 1f), promptAlpha, targetPromptAlpha);
        if (promptAlpha > 0.02f) {
            if (promptCard.getParent() == null && !renderedPrompt.isEmpty()) {
                guiNode.attachChild(promptCard);
            }
            if (promptCard.getMaterial() != null) {
                promptCard.getMaterial().setColor("Color", new ColorRGBA(1f, 1f, 1f, promptAlpha));
            }
            float slide = (1.0f - promptAlpha) * 8f;
            promptCard.setPosition((screenW - promptW) * 0.5f, 22f - slide);
        } else {
            promptAlpha = 0f;
            promptCard.removeFromParent();
        }

        // Smooth fade-in/out status toast banner
        if (toastTimer > 0f) {
            toastTimer = Math.max(0f, toastTimer - dt);
        }
        boolean wantToast = toastTimer > 0f && !currentToast.isEmpty();
        if (wantToast && !currentToast.equals(renderedToast)) {
            renderedToast = currentToast;
            toastCard.setTexture(assetManager, renderToastTexture(renderedToast), true);
        }
        float targetToastAlpha = wantToast ? 1.0f : 0.0f;
        toastAlpha = FastMath.interpolateLinear(FastMath.clamp(dt * 11f, 0f, 1f), toastAlpha, targetToastAlpha);
        if (toastAlpha > 0.02f) {
            if (toastCard.getParent() == null && !renderedToast.isEmpty()) {
                guiNode.attachChild(toastCard);
            }
            if (toastCard.getMaterial() != null) {
                toastCard.getMaterial().setColor("Color", new ColorRGBA(1f, 1f, 1f, toastAlpha));
            }
            float baseY = (promptAlpha > 0.1f) ? 94f : 32f;
            toastCard.setPosition((screenW - toastW) * 0.5f, baseY - (1f - toastAlpha) * 6f);
        } else {
            toastAlpha = 0f;
            toastCard.removeFromParent();
        }
    }

    private com.jme3.texture.Texture2D renderTopHudTexture(int fps, String qualityLabel, int cash,
                                                           int energy, int maxEnergy, int level, String zoneTag) {
        int w = 730;
        int h = 52;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 2, 2, w - 4, h - 4, 14, ModernUiTheme.ACCENT_CYAN);

        // 1. Level Gold Badge
        ModernUiTheme.drawStatusPill(g, 12, 11, 66, 30, "LV " + level, ModernUiTheme.ACCENT_GOLD);

        // 2. Live Energy Progress Meter
        int ex = 90;
        g.setFont(ModernUiTheme.displayFont(11f, 0.08f));
        g.setColor(ModernUiTheme.TEXT_MUTED);
        g.drawString("ENERGY", ex, 21);
        g.setFont(ModernUiTheme.bodyFont(12f, true));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        String eStr = energy + "/" + Math.max(1, maxEnergy);
        g.drawString(eStr, ex + 102, 21);
        float eFrac = FastMath.clamp(energy / (float) Math.max(1, maxEnergy), 0f, 1f);
        Color barColor = eFrac > 0.45f ? ModernUiTheme.ACCENT_EMERALD
                : (eFrac > 0.22f ? ModernUiTheme.ACCENT_AMBER : ModernUiTheme.ACCENT_CRIMSON);
        ModernUiTheme.drawProgressBar(g, ex, 27, 152, 11, eFrac, barColor);

        // Divider
        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(256, 12, 1, 28);

        // 3. Cash Pill
        ModernUiTheme.drawStatusPill(g, 268, 11, 84, 30, "$" + cash, ModernUiTheme.ACCENT_EMERALD);

        // 4. Location Zone Badge
        boolean outdoor = zoneTag != null && zoneTag.toLowerCase().contains("outdoor");
        ModernUiTheme.drawStatusPill(g, 362, 11, 134, 30,
                (zoneTag != null ? zoneTag : "Indoor Gym").toUpperCase(),
                outdoor ? ModernUiTheme.ACCENT_AMBER : ModernUiTheme.ACCENT_CYAN);

        // Divider
        g.setColor(ModernUiTheme.DIVIDER);
        g.fillRect(508, 12, 1, 28);

        // 5. FPS & Graphics Quality Telemetry Chip
        Color fpsCol = fps >= 50 ? ModernUiTheme.ACCENT_EMERALD
                : (fps >= 32 ? ModernUiTheme.ACCENT_GOLD : ModernUiTheme.ACCENT_AMBER);
        g.setFont(ModernUiTheme.displayFont(14f, 0.04f));
        g.setColor(fpsCol);
        g.drawString(fps + " FPS", 522, 31);

        g.setFont(ModernUiTheme.bodyFont(12.5f, true));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        g.drawString(qualityLabel.toUpperCase() + " [F4]", 604, 31);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private com.jme3.texture.Texture2D renderPromptTexture(String rawPrompt) {
        int w = 680;
        int h = 62;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        // Parse primary keycap badge (default "E" if prompt mentions [E]) & clean action/subtitle text
        String keyBadge = null;
        String headline = rawPrompt;
        String subline = "";

        if (rawPrompt.startsWith("Press [E] to ")) {
            keyBadge = "E";
            headline = rawPrompt.substring("Press [E] to ".length());
        } else if (rawPrompt.startsWith("Press [E] for ")) {
            keyBadge = "E";
            headline = rawPrompt.substring("Press [E] for ".length());
        } else if (rawPrompt.startsWith("[Press E to Talk] ")) {
            keyBadge = "E";
            headline = "Talk to " + rawPrompt.substring("[Press E to Talk] ".length());
        } else if (rawPrompt.contains("|")) {
            int pipe = rawPrompt.indexOf('|');
            headline = rawPrompt.substring(0, pipe).trim();
            subline = rawPrompt.substring(pipe + 1).trim();
            if (rawPrompt.contains("[E]")) {
                keyBadge = "E";
            }
        } else if (rawPrompt.contains("[E]")) {
            keyBadge = "E";
        }

        Color accent = rawPrompt.toLowerCase().contains("sparring") || rawPrompt.toLowerCase().contains("boxing")
                ? ModernUiTheme.ACCENT_CRIMSON
                : (rawPrompt.toLowerCase().contains("posing") || rawPrompt.toLowerCase().contains("locker")
                ? ModernUiTheme.ACCENT_GOLD : ModernUiTheme.ACCENT_CYAN);

        // Compute tight centered pill width around text so box never looks bloated!
        g.setFont(ModernUiTheme.headingFont(17f));
        FontMetrics fmH = g.getFontMetrics();
        int textW = fmH.stringWidth(headline);
        if (!subline.isEmpty()) {
            g.setFont(ModernUiTheme.bodyFont(13f, false));
            textW = Math.max(textW, g.getFontMetrics().stringWidth(subline));
        }
        int pillW = Math.min(w - 16, Math.max(310, textW + (keyBadge != null ? 102 : 56)));
        int px = (w - pillW) / 2;

        ModernUiTheme.drawGlassCard(g, px, 4, pillW, h - 8, 15, accent);

        int contentX = px + 18;
        if (keyBadge != null) {
            int capW = ModernUiTheme.drawKeycap(g, keyBadge, contentX, 14, 34, accent);
            contentX += capW + 14;
        }

        g.setFont(ModernUiTheme.headingFont(16.5f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        if (subline.isEmpty()) {
            FontMetrics fm = g.getFontMetrics();
            g.drawString(headline, contentX, 4 + (h - 8 + fm.getAscent() - fm.getDescent()) / 2);
        } else {
            g.drawString(headline, contentX, 27);
            g.setFont(ModernUiTheme.bodyFont(12.5f, false));
            g.setColor(ModernUiTheme.TEXT_SECONDARY);
            g.drawString(subline, contentX, 46);
        }

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private com.jme3.texture.Texture2D renderToastTexture(String message) {
        int w = 740;
        int h = 44;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        Color accent = message.contains("LEVEL UP") || message.contains("Rep #") || message.contains("+$")
                ? ModernUiTheme.ACCENT_EMERALD
                : (message.contains("Low Energy") ? ModernUiTheme.ACCENT_CRIMSON : ModernUiTheme.ACCENT_GOLD);

        g.setFont(ModernUiTheme.bodyFont(14.5f, true));
        FontMetrics fm = g.getFontMetrics();
        String clipped = message.length() > 96 ? message.substring(0, 93) + "..." : message;
        int pillW = Math.min(w - 16, Math.max(280, fm.stringWidth(clipped) + 46));
        int px = (w - pillW) / 2;

        ModernUiTheme.drawGlassCard(g, px, 3, pillW, h - 6, 12, accent);

        // Small glowing indicator dot
        g.setColor(accent);
        g.fillOval(px + 14, h / 2 - 4, 8, 8);

        g.setFont(ModernUiTheme.bodyFont(14.5f, true));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString(clipped, px + 30, (h + fm.getAscent() - fm.getDescent()) / 2);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    public void cleanup() {
        topHudCard.removeFromParent();
        promptCard.removeFromParent();
        toastCard.removeFromParent();
    }
}
