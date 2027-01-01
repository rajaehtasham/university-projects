package com.irontitan.jme.npc;

import com.irontitan.jme.character.NpcManager;
import com.irontitan.jme.character.NpcManager.NpcAgent;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Sphere;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.ui.Picture;
import com.jme3.util.BufferUtils;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Developer-only NPC AI debugging overlay (toggleable via F6; hidden during normal gameplay).
 * Displays live NPC states, destinations, exercises, personalities, equipment reservations,
 * interaction statuses, LOD tiers, and color-coded 3D overhead state beacons.
 */
public final class NpcDebugOverlay {

    private final AssetManager assetManager;
    private final Node guiNode;
    private final Node worldRoot;
    private final Picture panel;
    private final Node beaconsRoot = new Node("NpcDebugBeacons");
    private final Map<String, Geometry> beacons = new HashMap<>();
    private final Map<NpcState, Material> stateMats = new EnumMap<>(NpcState.class);

    private boolean visible = false;
    private float refreshTimer = 0f;

    public NpcDebugOverlay(AssetManager assetManager, Node guiNode, Node worldRoot, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;
        this.worldRoot = worldRoot;

        int w = 780;
        int h = 440;
        this.panel = new Picture("NpcDebugPanel");
        this.panel.setWidth(w);
        this.panel.setHeight(h);
        this.panel.setPosition(screenW - w - 16f, screenH - h - 16f);

        initStateMaterials();
    }

    private void initStateMaterials() {
        registerMat(NpcState.IDLE, ColorRGBA.LightGray);
        registerMat(NpcState.WALKING, ColorRGBA.Cyan);
        registerMat(NpcState.RUNNING, new ColorRGBA(0.2f, 0.8f, 1f, 1f));
        registerMat(NpcState.EXERCISING, ColorRGBA.Green);
        registerMat(NpcState.RESTING, ColorRGBA.Orange);
        registerMat(NpcState.TALKING, ColorRGBA.Yellow);
        registerMat(NpcState.USING_PHONE, new ColorRGBA(0.6f, 0.5f, 1f, 1f));
        registerMat(NpcState.WAITING_FOR_EQUIPMENT, new ColorRGBA(1f, 0.5f, 0.2f, 1f));
        registerMat(NpcState.INTERACTING_WITH_TRAINER, ColorRGBA.Magenta);
        registerMat(NpcState.ENTERING_GYM, new ColorRGBA(0.3f, 1f, 0.7f, 1f));
        registerMat(NpcState.LEAVING_GYM, ColorRGBA.Red);
        registerMat(NpcState.REACTING_TO_PLAYER, ColorRGBA.White);
        registerMat(NpcState.PLAYER_DIALOGUE, new ColorRGBA(1f, 0.9f, 0.2f, 1f));
    }

    private void registerMat(NpcState state, ColorRGBA col) {
        Material m = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        m.setColor("Color", col);
        stateMats.put(state, m);
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean show, NpcManager npcManager, Vector3f playerPos) {
        this.visible = show;
        if (npcManager != null) {
            npcManager.getConfig().debugOverlayEnabled = show;
        }
        if (show) {
            if (panel.getParent() == null) guiNode.attachChild(panel);
            if (beaconsRoot.getParent() == null) worldRoot.attachChild(beaconsRoot);
            refreshTimer = 0f;
            if (npcManager != null) {
                refresh(npcManager, playerPos);
            }
        } else {
            panel.removeFromParent();
            beaconsRoot.removeFromParent();
        }
    }

    public boolean toggle(NpcManager npcManager, Vector3f playerPos) {
        setVisible(!visible, npcManager, playerPos);
        return visible;
    }

    public void update(float tpf, NpcManager npcManager, Vector3f playerPos) {
        if (!visible || npcManager == null) {
            return;
        }
        // Keep 3D overhead state beacons synced every frame
        for (NpcAgent a : npcManager.getAgents()) {
            String id = a.getDefinition().getId();
            Geometry g = beacons.get(id);
            if (!a.isActiveInGym()) {
                if (g != null && g.getParent() != null) {
                    g.removeFromParent();
                }
                continue;
            }
            if (g == null) {
                g = new Geometry("Beacon_" + id, new Sphere(8, 8, 0.11f));
                g.setShadowMode(ShadowMode.Off);
                beacons.put(id, g);
            }
            if (g.getParent() == null) {
                beaconsRoot.attachChild(g);
            }
            g.setMaterial(stateMats.getOrDefault(a.getState(), stateMats.get(NpcState.IDLE)));
            g.setLocalTranslation(a.getPosition().x, a.getPosition().y + 2.15f, a.getPosition().z);
        }

        refreshTimer -= tpf;
        if (refreshTimer <= 0f) {
            refreshTimer = 0.25f;
            refresh(npcManager, playerPos);
        }
    }

    private void refresh(NpcManager npcManager, Vector3f playerPos) {
        int w = 860;
        int h = 486;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(10, 14, 20, 224));
        g.fillRoundRect(2, 2, w - 4, h - 4, 14, 14);
        g.setColor(new Color(88, 204, 240, 200));
        g.drawRoundRect(2, 2, w - 4, h - 4, 14, 14);

        NpcConfig cfg = npcManager.getConfig();
        int active = npcManager.getActiveNpcCount();
        int total = npcManager.getAgents().size();

        g.setFont(new Font("Monospaced", Font.BOLD, 16));
        g.setColor(new Color(110, 225, 255));
        g.drawString(String.format("PHASE 4 NPC DEBUG [F6]  |  Pop: %d/%d (Pool:%d)  |  Door: %d%%  |  Chats: %d",
                active, cfg.maxPopulation, total,
                Math.round(npcManager.getEntranceDoorOpenAmount() * 100f),
                npcManager.getNearbyTalkingPairs()), 14, 26);

        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.setColor(new Color(180, 195, 215));
        g.drawString("NAME          ROLE      PERS.      STATE                 ACTIVITY / RESERVATION             LOD   DIST", 14, 48);
        g.setColor(new Color(255, 255, 255, 40));
        g.fillRect(14, 54, w - 28, 1);

        g.setFont(new Font("Monospaced", Font.PLAIN, 13));
        int y = 72;
        for (NpcAgent a : npcManager.getAgents()) {
            if (!a.isActiveInGym()) {
                continue;
            }
            float dist = a.getPosition().distance(playerPos);
            String spot = a.getReservedSpot() != null ? a.getReservedSpot().getDisplayName() : a.getStatusDetail();
            if (spot.length() > 32) {
                spot = spot.substring(0, 29) + "...";
            }
            g.setColor(stateAwtColor(a.getState()));
            String line = String.format("%-13s %-9s %-10s %-21s %-34s %-4s %4.1fm",
                    clip(a.getDefinition().getDisplayName(), 12),
                    clip(a.getDefinition().getNpcRole().name(), 9),
                    clip(a.getDefinition().getPersonality().getLabel(), 9),
                    clip(a.getState().name(), 20),
                    spot,
                    a.getLodLabel(),
                    dist);
            g.drawString(line, 14, y);
            y += 22;
            if (y > h - 18) {
                break;
            }
        }

        g.dispose();

        ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
        for (int py = h - 1; py >= 0; py--) {
            for (int px = 0; px < w; px++) {
                int argb = img.getRGB(px, py);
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
        panel.setTexture(assetManager, tex, true);
    }

    private Color stateAwtColor(NpcState st) {
        return switch (st) {
            case EXERCISING -> new Color(115, 240, 138);
            case WALKING, RUNNING -> new Color(110, 224, 248);
            case TALKING, PLAYER_DIALOGUE -> new Color(252, 232, 112);
            case RESTING -> new Color(252, 182, 92);
            case INTERACTING_WITH_TRAINER -> new Color(242, 136, 248);
            case ENTERING_GYM -> new Color(102, 245, 200);
            case LEAVING_GYM -> new Color(252, 122, 122);
            default -> new Color(216, 222, 234);
        };
    }

    private String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
