package com.irontitan.jme.npc;

import com.irontitan.jme.character.NpcManager;
import com.irontitan.jme.character.NpcManager.NpcAgent;
import com.irontitan.jme.npc.NpcDialogueLibrary.DialogueOption;
import com.irontitan.jme.npc.NpcDialogueLibrary.OptionAction;
import com.irontitan.model.CharacterStats;
import com.jme3.asset.AssetManager;
import com.jme3.math.Vector3f;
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
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Crisp commercial-grade 2D overlay UI for Player-NPC conversations (single active window)
 * and subtle nearby ambient gym conversation subtitles.
 */
public final class NpcDialogueUI {

    public interface Phase5DialogueCallbacks {
        void onInstagramTrigger(NpcAgent femaleNpc);
        void onOfferHelpTask(NpcAgent trainerNpc);
        void onStartChallenge(NpcAgent rivalNpc);
        void onOpenCafeMenu();
    }

    private final AssetManager assetManager;
    private final Node guiNode;
    private final int screenW;
    private final int screenH;

    private final Picture dialogueCard;
    private final Picture ambientPill;

    private boolean open = false;
    private NpcAgent activeNpc;
    private GymActivitySpot activeNpcSpotAtStart;
    private String currentText = "";
    private List<DialogueOption> currentOptions = List.of();
    private boolean yieldEquipmentOnClose = false;

    private String lastAmbientKey = "";

    public NpcDialogueUI(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;
        this.screenW = screenW;
        this.screenH = screenH;

        int cardW = 860;
        int cardH = 350;
        this.dialogueCard = new Picture("NpcDialogueCard");
        this.dialogueCard.setWidth(cardW);
        this.dialogueCard.setHeight(cardH);
        this.dialogueCard.setPosition((screenW - cardW) * 0.5f, 52f);

        int pillW = 640;
        int pillH = 64;
        this.ambientPill = new Picture("NpcAmbientSubtitle");
        this.ambientPill.setWidth(pillW);
        this.ambientPill.setHeight(pillH);
        this.ambientPill.setPosition(260f, screenH - 90f);
    }

    public boolean isOpen() {
        return open;
    }

    public NpcAgent getActiveNpc() {
        return activeNpc;
    }

    /**
     * Opens a conversation with the specified NPC. Prevents multiple simultaneous windows.
     */
    public boolean openDialogue(NpcAgent npc,
                                Vector3f playerPos,
                                NpcManager npcManager,
                                CharacterStats playerStats) {
        return openDialogue(npc, playerPos, npcManager, playerStats, false);
    }

    public boolean openDialogue(NpcAgent npc,
                                Vector3f playerPos,
                                NpcManager npcManager,
                                CharacterStats playerStats,
                                boolean playerHoldingDrink) {
        if (open || npc == null || !npc.isActiveInGym()) {
            return false;
        }
        this.activeNpc = npc;
        this.activeNpcSpotAtStart = npc.getReservedSpot();
        this.yieldEquipmentOnClose = false;

        NpcDialogueLibrary lib = npcManager.getDialogueLibrary();
        GymNavGrid.NavZone npcZone = npcManager.getNavGrid().classifyZone(npc.getPosition().x, npc.getPosition().z);
        // Build greeting BEFORE recording conversation start so first-time greetings fire properly!
        this.currentText = lib.buildOpeningGreeting(
                npc.getDefinition(), npc.getMemory(), activeNpcSpotAtStart, playerStats, npcZone, playerHoldingDrink);
        this.currentOptions = lib.buildOptionsForNpc(
                npc.getDefinition(), npc.getMemory(), activeNpcSpotAtStart);

        npcManager.beginPlayerDialogue(npc, playerPos);

        this.open = true;
        hideAmbientPill();
        refreshDialogueCard();
        if (dialogueCard.getParent() == null) {
            guiNode.attachChild(dialogueCard);
        }
        return true;
    }

    public void handleChoice(int oneBasedIndex,
                             NpcManager npcManager,
                             CharacterStats playerStats,
                             Consumer<NpcAgent> onInstagramTrigger) {
        handleChoice(oneBasedIndex, npcManager, playerStats, new Phase5DialogueCallbacks() {
            @Override public void onInstagramTrigger(NpcAgent femaleNpc) {
                if (onInstagramTrigger != null) onInstagramTrigger.accept(femaleNpc);
            }
            @Override public void onOfferHelpTask(NpcAgent trainerNpc) {}
            @Override public void onStartChallenge(NpcAgent rivalNpc) {}
            @Override public void onOpenCafeMenu() {}
        });
    }

    /**
     * Handles numbered choice selection [1..6], including preserved Instagram trigger and
     * Phase 5 Gym Task, Fitness Challenge, and Cafe Menu handoffs.
     */
    public void handleChoice(int oneBasedIndex,
                             NpcManager npcManager,
                             CharacterStats playerStats,
                             Phase5DialogueCallbacks callbacks) {
        if (!open || activeNpc == null) {
            return;
        }
        int idx = oneBasedIndex - 1;
        if (idx < 0 || idx >= currentOptions.size()) {
            return;
        }
        DialogueOption chosen = currentOptions.get(idx);

        if (chosen.action() == OptionAction.END_CONVERSATION) {
            closeDialogue(npcManager);
            return;
        }

        if (chosen.action() == OptionAction.TRIGGER_INSTAGRAM_EVENT) {
            NpcAgent target = activeNpc;
            closeDialogueWithoutResume();
            npcManager.recordInstagramRejection(target);
            if (callbacks != null) {
                callbacks.onInstagramTrigger(target);
            }
            return;
        }

        if (chosen.action() == OptionAction.OFFER_HELP_TASK) {
            NpcAgent trainer = activeNpc;
            closeDialogue(npcManager);
            if (callbacks != null) {
                callbacks.onOfferHelpTask(trainer);
            }
            return;
        }

        if (chosen.action() == OptionAction.START_CHALLENGE_COMPETITION) {
            NpcAgent rival = activeNpc;
            closeDialogue(npcManager);
            if (callbacks != null) {
                callbacks.onStartChallenge(rival);
            }
            return;
        }

        if (chosen.action() == OptionAction.OPEN_CAFE_MENU) {
            closeDialogue(npcManager);
            if (callbacks != null) {
                callbacks.onOpenCafeMenu();
            }
            return;
        }

        if (chosen.action() == OptionAction.ASK_WORK_IN_EQUIPMENT) {
            yieldEquipmentOnClose = true;
        }

        NpcDialogueLibrary lib = npcManager.getDialogueLibrary();
        this.currentText = lib.buildResponseForAction(
                activeNpc.getDefinition(),
                activeNpc.getMemory(),
                chosen.action(),
                activeNpcSpotAtStart,
                playerStats,
                npcManager.getGameTime()
        );

        // Keep remaining relevant options plus End Conversation
        List<DialogueOption> nextOpts = new ArrayList<>();
        for (DialogueOption opt : currentOptions) {
            if (opt.action() != chosen.action() && opt.action() != OptionAction.END_CONVERSATION) {
                nextOpts.add(opt);
            }
        }
        nextOpts.add(new DialogueOption("End conversation", OptionAction.END_CONVERSATION));
        this.currentOptions = nextOpts;
        refreshDialogueCard();
    }

    public void closeDialogue(NpcManager npcManager) {
        if (!open) {
            return;
        }
        NpcAgent target = activeNpc;
        boolean yield = yieldEquipmentOnClose;
        closeDialogueWithoutResume();
        if (target != null && npcManager != null) {
            npcManager.endPlayerDialogue(target, yield);
        }
    }

    private void closeDialogueWithoutResume() {
        open = false;
        activeNpc = null;
        activeNpcSpotAtStart = null;
        yieldEquipmentOnClose = false;
        dialogueCard.removeFromParent();
    }

    /**
     * Updates the subtle top-center ambient gym conversation subtitle when nearby NPCs talk.
     */
    public void updateAmbientSubtitle(NpcManager npcManager, boolean suppress) {
        if (open || suppress || !npcManager.hasAmbientSubtitle()) {
            hideAmbientPill();
            return;
        }
        String speaker = npcManager.getAmbientSubtitleSpeaker();
        String text = npcManager.getAmbientSubtitleText();
        String key = speaker + "|" + text;
        if (!key.equals(lastAmbientKey)) {
            lastAmbientKey = key;
            Texture2D tex = renderAmbientPillTexture(speaker, text);
            ambientPill.setTexture(assetManager, tex, true);
        }
        if (ambientPill.getParent() == null) {
            guiNode.attachChild(ambientPill);
        }
    }

    private void hideAmbientPill() {
        if (ambientPill.getParent() != null) {
            ambientPill.removeFromParent();
        }
    }

    private void refreshDialogueCard() {
        if (activeNpc == null) {
            return;
        }
        Texture2D tex = renderDialogueTexture(
                activeNpc.getDefinition().getDisplayName(),
                activeNpc.getDefinition().getNpcRole().getLabel(),
                activeNpc.getDefinition().getPersonality().getLabel(),
                activeNpc.getMemory().getBadgeText(),
                roleColor(activeNpc.getDefinition().getNpcRole()),
                currentText,
                currentOptions
        );
        dialogueCard.setTexture(assetManager, tex, true);
    }

    private Color roleColor(NpcRole role) {
        return switch (role) {
            case TRAINER -> new Color(245, 178, 52);
            case RECEPTIONIST -> new Color(92, 206, 224);
            case SECURITY -> new Color(235, 96, 82);
            case CASUAL_VISITOR -> new Color(172, 142, 240);
            default -> new Color(110, 214, 152);
        };
    }

    private Texture2D renderDialogueTexture(String name,
                                            String roleLabel,
                                            String personalityLabel,
                                            String memoryBadge,
                                            Color accent,
                                            String speech,
                                            List<DialogueOption> options) {
        int w = 960;
        int h = 392;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Dark sleek translucent backdrop
        g.setColor(new Color(12, 15, 22, 232));
        g.fillRoundRect(4, 4, w - 8, h - 8, 22, 22);
        g.setColor(accent);
        g.setStroke(new BasicStroke(3.2f));
        g.drawRoundRect(4, 4, w - 8, h - 8, 22, 22);

        // Header bar: Name + Role badge + Personality + Memory indicator
        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        g.setColor(Color.WHITE);
        g.drawString(name, 26, 44);
        int cursorX = 36 + g.getFontMetrics().stringWidth(name);

        cursorX = drawBadge(g, cursorX, 20, roleLabel.toUpperCase(), accent, new Color(18, 20, 26));
        cursorX = drawBadge(g, cursorX + 10, 20, personalityLabel, new Color(48, 56, 74), new Color(224, 232, 244));
        drawBadge(g, cursorX + 10, 20, memoryBadge, new Color(34, 42, 56), new Color(172, 208, 238));

        // ESC hint right-aligned
        g.setFont(new Font("SansSerif", Font.PLAIN, 15));
        g.setColor(new Color(165, 174, 190));
        g.drawString("[1-" + options.size() + "] Choose   |   [ESC] Close", w - 255, 39);

        // Subtle divider line
        g.setColor(new Color(255, 255, 255, 34));
        g.fillRect(24, 58, w - 48, 2);

        // Word-wrapped NPC speech line
        g.setFont(new Font("SansSerif", Font.PLAIN, 22));
        g.setColor(new Color(242, 246, 252));
        int textY = drawWrappedText(g, "\"" + speech + "\"", 28, 92, w - 56, 28, 3);

        // Divider above choices
        int optStartY = Math.max(154, textY + 12);
        g.setColor(new Color(255, 255, 255, 24));
        g.fillRect(24, optStartY - 12, w - 48, 1);

        // Player numbered choices (up to 6)
        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        int rowH = 33;
        for (int i = 0; i < options.size() && i < 6; i++) {
            int y = optStartY + 18 + i * rowH;
            DialogueOption opt = options.get(i);
            boolean isInsta = (opt.action() == OptionAction.TRIGGER_INSTAGRAM_EVENT);
            boolean isEnd = (opt.action() == OptionAction.END_CONVERSATION);
            boolean isActivity = (opt.action() == OptionAction.OFFER_HELP_TASK
                    || opt.action() == OptionAction.START_CHALLENGE_COMPETITION
                    || opt.action() == OptionAction.OPEN_CAFE_MENU);

            g.setColor(isInsta ? new Color(255, 120, 170)
                    : (isActivity ? new Color(110, 232, 168) : (isEnd ? new Color(170, 180, 196) : accent)));
            g.drawString("[" + (i + 1) + "]", 28, y);

            g.setColor(isInsta ? new Color(255, 195, 218)
                    : (isActivity ? new Color(216, 252, 228) : (isEnd ? new Color(184, 192, 206) : Color.WHITE)));
            g.drawString(opt.label(), 68, y);
        }

        g.dispose();
        return bufferedImageToTexture(img);
    }

    private Texture2D renderAmbientPillTexture(String speaker, String text) {
        int w = 840;
        int h = 74;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(14, 18, 25, 192));
        g.fillRoundRect(3, 3, w - 6, h - 6, 18, 18);
        g.setColor(new Color(110, 188, 224, 165));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(3, 3, w - 6, h - 6, 18, 18);

        g.setFont(new Font("SansSerif", Font.BOLD, 17));
        g.setColor(new Color(122, 210, 245));
        g.drawString(speaker.toUpperCase() + " (NEARBY)", 20, 27);

        g.setFont(new Font("SansSerif", Font.PLAIN, 19));
        g.setColor(new Color(240, 244, 250));
        String display = "\"" + text + "\"";
        if (display.length() > 86) {
            display = display.substring(0, 83) + "...\"";
        }
        g.drawString(display, 20, 54);

        g.dispose();
        return bufferedImageToTexture(img);
    }

    private int drawBadge(Graphics2D g, int x, int y, String label, Color bg, Color fg) {
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        FontMetrics fm = g.getFontMetrics();
        int bw = fm.stringWidth(label) + 20;
        int bh = 26;
        g.setColor(bg);
        g.fillRoundRect(x, y, bw, bh, 10, 10);
        g.setColor(fg);
        g.drawString(label, x + 10, y + 18);
        return x + bw;
    }

    private int drawWrappedText(Graphics2D g, String text, int x, int startY, int maxWidth, int lineH, int maxLines) {
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int y = startY;
        int lines = 0;
        for (String word : words) {
            String probe = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(probe) > maxWidth && !line.isEmpty()) {
                g.drawString(line.toString(), x, y);
                y += lineH;
                lines++;
                if (lines >= maxLines - 1) {
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(word);
                }
                if (lines >= maxLines) {
                    return y;
                }
            } else {
                line = new StringBuilder(probe);
            }
        }
        if (!line.isEmpty() && lines < maxLines) {
            g.drawString(line.toString(), x, y);
            y += lineH;
        }
        return y;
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
