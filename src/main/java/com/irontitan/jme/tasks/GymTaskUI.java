package com.irontitan.jme.tasks;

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
        this.trackerCard.setPosition(14f, screenH - th - 48f);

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
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color teal = new Color(76, 198, 224);
        g.setColor(new Color(12, 16, 24, 218));
        g.fillRoundRect(3, 3, w - 6, h - 6, 14, 14);
        g.setColor(teal);
        g.setStroke(new BasicStroke(2.4f));
        g.drawRoundRect(3, 3, w - 6, h - 6, 14, 14);

        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.setColor(teal);
        g.drawString("GYM TASK  •  " + task.getGiverName().toUpperCase(), 16, 25);

        g.setFont(new Font("SansSerif", Font.BOLD, 19));
        g.setColor(Color.WHITE);
        g.drawString(task.getTitle(), 16, 52);

        g.setFont(new Font("SansSerif", Font.PLAIN, 15));
        g.setColor(new Color(204, 216, 232));
        String line = instruction.length() > 54 ? instruction.substring(0, 51) + "..." : instruction;
        g.drawString(line, 16, 78);

        // Progress bar
        g.setColor(new Color(32, 40, 54));
        g.fillRoundRect(16, 94, w - 110, 16, 8, 8);
        float frac = total > 0 ? Math.min(1f, done / (float) total) : 0f;
        int fw = (int) ((w - 110) * frac);
        if (fw > 4) {
            g.setColor(new Color(86, 222, 156));
            g.fillRoundRect(16, 94, fw, 16, 8, 8);
        }
        g.setFont(new Font("SansSerif", Font.BOLD, 15));
        g.setColor(new Color(126, 232, 168));
        g.drawString(done + " / " + total, w - 82, 108);

        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        g.setColor(new Color(156, 168, 186));
        g.drawString("Reward: +$" + task.getRewardCash() + "  +" + task.getRewardXp() + " XP  |  Follow gold ground markers", 16, 134);

        g.dispose();
        return toTexture(img);
    }

    private Texture2D renderToast(GymTaskType task) {
        int w = 640;
        int h = 108;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color green = new Color(92, 226, 148);
        g.setColor(new Color(12, 18, 24, 234));
        g.fillRoundRect(4, 4, w - 8, h - 8, 16, 16);
        g.setColor(green);
        g.setStroke(new BasicStroke(3f));
        g.drawRoundRect(4, 4, w - 8, h - 8, 16, 16);

        g.setFont(new Font("SansSerif", Font.BOLD, 24));
        g.setColor(green);
        g.drawString("TASK COMPLETED: " + task.getTitle(), 24, 44);

        g.setFont(new Font("SansSerif", Font.PLAIN, 18));
        g.setColor(Color.WHITE);
        g.drawString("Earned +$" + task.getRewardCash() + " Cash  •  +" + task.getRewardXp()
                + " XP  •  +" + task.getRewardRespect() + " Respect!", 24, 80);

        g.dispose();
        return toTexture(img);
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
