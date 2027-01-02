package com.irontitan.jme.tasks;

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

/**
 * Clean, unobtrusive Task Tracker card (top-left below FPS) and Task Completion toast
 * matching Iron Titan Gym's dark-modern HUD language.
 */
public final class GymTaskUI {

    private final AssetManager assetManager;
    private final Node guiNode;
    private final Picture trackerCard;
    private final Picture toastCard;

    private String lastSignature = "";
    private float toastTimer = 0f;

    public GymTaskUI(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;

        int tw = 380;
        int th = 128;
        this.trackerCard = new Picture("GymTaskTrackerCard");
        this.trackerCard.setWidth(tw);
        this.trackerCard.setHeight(th);
        this.trackerCard.setPosition(16f, screenH - th - 76f);

        int bw = 560;
        int bh = 94;
        this.toastCard = new Picture("GymTaskCompleteToast");
        this.toastCard.setWidth(bw);
        this.toastCard.setHeight(bh);
        this.toastCard.setPosition((screenW - bw) * 0.5f, screenH - bh - 92f);
    }

    public void showActiveTask(GymTaskType task, String instruction, int doneSteps, int totalSteps) {
        String sig = task.name() + "|" + instruction + "|" + doneSteps + "/" + totalSteps;
        if (!sig.equals(lastSignature)) {
            lastSignature = sig;
            trackerCard.setTexture(assetManager, renderTracker(task, instruction, doneSteps, totalSteps), true);
        }
        if (trackerCard.getParent() == null) {
            guiNode.attachChild(trackerCard);
        }
    }

    public void hideActiveTask() {
        lastSignature = "";
        trackerCard.removeFromParent();
    }

    public void showCompletedToast(GymTaskType task) {
        toastCard.setTexture(assetManager, renderToast(task), true);
        toastTimer = 4.5f;
        if (toastCard.getParent() == null) {
            guiNode.attachChild(toastCard);
        }
    }

    public void update(float dt) {
        if (toastTimer > 0f) {
            toastTimer -= dt;
            if (toastTimer <= 0f) {
                toastCard.removeFromParent();
            }
        }
    }

    private Texture2D renderTracker(GymTaskType task, String instruction, int done, int total) {
        int w = 440;
        int h = 148;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 3, 3, w - 6, h - 6, 15, ModernUiTheme.ACCENT_CYAN);

        g.setFont(ModernUiTheme.displayFont(12.5f, 0.08f));
        g.setColor(ModernUiTheme.ACCENT_CYAN);
        g.drawString("GYM TASK  •  " + task.getGiverName().toUpperCase(), 16, 25);

        g.setFont(ModernUiTheme.headingFont(18.5f));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString(task.getTitle(), 16, 51);

        g.setFont(ModernUiTheme.bodyFont(14f, false));
        g.setColor(ModernUiTheme.TEXT_SECONDARY);
        String line = instruction.length() > 54 ? instruction.substring(0, 51) + "..." : instruction;
        g.drawString(line, 16, 76);

        float frac = total > 0 ? Math.min(1f, done / (float) total) : 0f;
        ModernUiTheme.drawProgressBar(g, 16, 92, w - 106, 15, frac, ModernUiTheme.ACCENT_EMERALD);
        g.setFont(ModernUiTheme.displayFont(14f, 0.04f));
        g.setColor(ModernUiTheme.ACCENT_EMERALD);
        g.drawString(done + " / " + total, w - 78, 105);

        g.setFont(ModernUiTheme.bodyFont(12f, false));
        g.setColor(ModernUiTheme.TEXT_MUTED);
        g.drawString("Reward: +$" + task.getRewardCash() + "  •  +" + task.getRewardXp() + " XP  •  Follow gold markers", 16, 132);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
    }

    private Texture2D renderToast(GymTaskType task) {
        int w = 640;
        int h = 108;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ModernUiTheme.createQualityGraphics(img);

        ModernUiTheme.drawGlassCard(g, 4, 4, w - 8, h - 8, 16, ModernUiTheme.ACCENT_EMERALD);

        g.setFont(ModernUiTheme.displayFont(22f, 0.05f));
        g.setColor(ModernUiTheme.ACCENT_EMERALD);
        g.drawString("TASK COMPLETED: " + task.getTitle().toUpperCase(), 24, 44);

        g.setFont(ModernUiTheme.bodyFont(17f, false));
        g.setColor(ModernUiTheme.TEXT_PRIMARY);
        g.drawString("Earned +$" + task.getRewardCash() + " Cash  •  +" + task.getRewardXp()
                + " XP  •  +" + task.getRewardRespect() + " Respect!", 24, 79);

        g.dispose();
        return ModernUiTheme.toUiTexture(img);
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
