package com.irontitan.jme;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.irontitan.jme.character.NpcManager;
import com.irontitan.jme.character.NpcManager.NpcAgent;
import com.jme3.asset.AssetManager;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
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

/**
 * Interactive funny cinematic encounter:
 * APPROACH -> PLAYER DIALOGUE ("Can I get your Instagram?") -> NPC ANGRY ("STFU!")
 * -> NPC SLAP -> PLAYER FALL -> "Mission failed 💀" -> PLAYER GETS UP -> GAMEPLAY.
 */
public class FemaleNpcRejectionCinematic {

    public enum State {
        IDLE,
        APPROACH,
        PLAYER_DIALOGUE,
        NPC_ANGRY,
        NPC_SLAP,
        PLAYER_FALL,
        MISSION_FAILED,
        PLAYER_GET_UP
    }

    private final Node guiNode;
    private final int screenW;
    private final int screenH;

    private final Picture captionBox;
    private final Texture2D playerCaptionTex;
    private final Texture2D npcCaptionTex;
    private final Texture2D missionFailedTex;

    private State state = State.IDLE;
    private float stateTimer = 0f;
    private NpcAgent targetNpc;
    private float npcOriginalYaw = 0f;
    private boolean slapSoundPlayed = false;

    private final Vector3f playerStartPos = new Vector3f();
    private final Vector3f playerTalkPos = new Vector3f();
    private final Vector3f playerFallPos = new Vector3f();
    private float playerTalkYaw = 0f;
    private float npcTalkYaw = 0f;

    public FemaleNpcRejectionCinematic(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.guiNode = guiNode;
        this.screenW = screenW;
        this.screenH = screenH;

        this.playerCaptionTex = renderCaptionTexture("YOU", "Can I get your Instagram?", new Color(90, 195, 255));
        this.npcCaptionTex = renderCaptionTexture("FEMALE NPC", "STFU!", new Color(255, 85, 85));
        this.missionFailedTex = renderCaptionTexture("", "Mission failed 💀", new Color(255, 210, 75));

        int boxW = 640;
        int boxH = 112;
        this.captionBox = new Picture("RejectionCaption");
        this.captionBox.setWidth(boxW);
        this.captionBox.setHeight(boxH);
        this.captionBox.setPosition((screenW - boxW) * 0.5f, 78f);
        this.captionBox.setTexture(assetManager, playerCaptionTex, true);
    }

    public boolean isActive() {
        return state != State.IDLE;
    }

    public State getState() {
        return state;
    }

    public boolean start(NpcAgent npc, PlayerController player, PlayerModel playerModel, NpcManager npcManager) {
        if (isActive() || npc == null) {
            return false;
        }
        this.targetNpc = npc;
        this.npcOriginalYaw = npc.getFacingYaw();
        this.slapSoundPlayed = false;

        npc.setPausedForCinematic(true);

        Vector3f npcPos = npc.getPosition();
        playerStartPos.set(player.getPosition());

        // Stand 0.95m in front of the NPC along current approach direction
        Vector3f dir = playerStartPos.subtract(npcPos);
        dir.y = 0f;
        if (dir.lengthSquared() < 1e-4f) {
            dir.set(0f, 0f, 1f);
        } else {
            dir.normalizeLocal();
        }

        playerTalkPos.set(npcPos.x + dir.x * 0.92f, 0f, npcPos.z + dir.z * 0.92f);
        playerTalkYaw = FastMath.atan2(-dir.x, -dir.z);
        npcTalkYaw = FastMath.atan2(dir.x, dir.z);

        // Fall backwards away from the NPC
        playerFallPos.set(npcPos.x + dir.x * 1.45f, 0.16f, npcPos.z + dir.z * 1.45f);

        state = State.APPROACH;
        stateTimer = 0f;
        return true;
    }

    public void update(float tpf, PlayerController player, PlayerModel playerModel,
                       NpcManager npcManager, Camera cam, boolean firstPerson) {
        if (state == State.IDLE || targetNpc == null) {
            return;
        }

        stateTimer += tpf;
        CharacterAnimationController pAnim = playerModel.getAnimController();
        CharacterAnimationController nAnim = targetNpc.getInstance().getAnimController();
        pAnim.setManualPoseMode(true);
        nAnim.setManualPoseMode(true);
        pAnim.clearManualTargets();
        nAnim.clearManualTargets();

        switch (state) {
            case APPROACH -> {
                float dur = 0.45f;
                float t = smoothStep(stateTimer / dur);
                Vector3f pos = new Vector3f().interpolateLocal(playerStartPos, playerTalkPos, t);
                player.getPosition().set(pos);
                playerModel.setRootTransform(pos, playerTalkYaw, 0f);
                targetNpc.setFacingYaw(lerpAngle(npcOriginalYaw, npcTalkYaw, t));

                applyCasualTalkPose(pAnim, 0f);
                applyNeutralNpcPose(nAnim);
                if (stateTimer >= dur) {
                    state = State.PLAYER_DIALOGUE;
                    stateTimer = 0f;
                    showCaption(playerCaptionTex);
                }
            }
            case PLAYER_DIALOGUE -> {
                playerModel.setRootTransform(playerTalkPos, playerTalkYaw, 0f);
                targetNpc.setFacingYaw(npcTalkYaw);
                applyCasualTalkPose(pAnim, stateTimer);
                applyNeutralNpcPose(nAnim);
                if (stateTimer >= 2.0f) {
                    state = State.NPC_ANGRY;
                    stateTimer = 0f;
                    npcManager.setNpcAngryEyebrows(targetNpc, true);
                    showCaption(npcCaptionTex);
                }
            }
            case NPC_ANGRY -> {
                playerModel.setRootTransform(playerTalkPos, playerTalkYaw, 0f);
                targetNpc.setFacingYaw(npcTalkYaw);
                applyCasualTalkPose(pAnim, 0f);
                applyAngryNpcPose(nAnim, stateTimer);
                if (stateTimer >= 1.25f) {
                    state = State.NPC_SLAP;
                    stateTimer = 0f;
                }
            }
            case NPC_SLAP -> {
                float dur = 0.65f;
                float p = FastMath.clamp(stateTimer / dur, 0f, 1f);
                playerModel.setRootTransform(playerTalkPos, playerTalkYaw, 0f);
                targetNpc.setFacingYaw(npcTalkYaw);

                applyNpcSlapPose(nAnim, p);
                if (p >= 0.60f) {
                    if (!slapSoundPlayed) {
                        slapSoundPlayed = true;
                        SoundFX.playHeavyHit();
                    }
                    float hit = (p - 0.60f) / 0.40f;
                    applyPlayerSlapRecoilPose(pAnim, hit);
                } else {
                    applyCasualTalkPose(pAnim, 0f);
                }

                if (stateTimer >= dur) {
                    state = State.PLAYER_FALL;
                    stateTimer = 0f;
                    hideCaption();
                }
            }
            case PLAYER_FALL -> {
                float dur = 0.85f;
                float t = smoothStep(stateTimer / dur);
                Vector3f pos = new Vector3f().interpolateLocal(playerTalkPos, playerFallPos, t);
                float pitch = FastMath.interpolateLinear(t, 0f, -1.46f);
                playerModel.setRootTransform(pos, playerTalkYaw, pitch);
                applyPlayerFallPose(pAnim, t);
                applyAngryNpcPose(nAnim, stateTimer);

                if (stateTimer >= dur) {
                    state = State.MISSION_FAILED;
                    stateTimer = 0f;
                    npcManager.setNpcAngryEyebrows(targetNpc, false);
                    showCaption(missionFailedTex);
                }
            }
            case MISSION_FAILED -> {
                playerModel.setRootTransform(playerFallPos, playerTalkYaw, -1.46f);
                applyPlayerFallPose(pAnim, 1f);

                // Female NPC turns away casually
                targetNpc.setFacingYaw(lerpAngle(npcTalkYaw, npcTalkYaw + 2.2f, Math.min(1f, stateTimer * 1.5f)));
                applyNeutralNpcPose(nAnim);

                if (stateTimer >= 2.2f) {
                    state = State.PLAYER_GET_UP;
                    stateTimer = 0f;
                    hideCaption();
                }
            }
            case PLAYER_GET_UP -> {
                float dur = 1.0f;
                float t = smoothStep(stateTimer / dur);
                Vector3f pos = new Vector3f().interpolateLocal(playerFallPos, playerTalkPos, t);
                float pitch = FastMath.interpolateLinear(t, -1.46f, 0f);
                playerModel.setRootTransform(pos, playerTalkYaw, pitch);
                applyPlayerFallPose(pAnim, 1f - t);
                applyNeutralNpcPose(nAnim);

                if (stateTimer >= dur) {
                    finishCinematic(player, playerModel, npcManager);
                }
            }
            default -> {}
        }

        // Frame both characters from a clean 3/4 side angle in TPP
        if (!firstPerson) {
            Vector3f mid = targetNpc.getPosition().add(playerModel.getNode().getLocalTranslation()).multLocal(0.5f);
            mid.y = 1.15f;
            Vector3f between = playerTalkPos.subtract(targetNpc.getPosition());
            between.y = 0f;
            if (between.lengthSquared() < 1e-4f) between.set(0f, 0f, 1f);
            between.normalizeLocal();
            Vector3f side = new Vector3f(-between.z, 0f, between.x);
            Vector3f desiredCam = mid.add(side.mult(2.65f)).add(0f, 0.75f, 0f);
            cam.setLocation(desiredCam);
            cam.lookAt(mid, Vector3f.UNIT_Y);
        }
    }

    private void finishCinematic(PlayerController player, PlayerModel playerModel, NpcManager npcManager) {
        player.getPosition().set(playerTalkPos.x, 0f, playerTalkPos.z);
        playerModel.getAnimController().setManualPoseMode(false);
        targetNpc.getInstance().getAnimController().setManualPoseMode(false);
        npcManager.setNpcAngryEyebrows(targetNpc, false);
        targetNpc.setPausedForCinematic(false);
        targetNpc = null;
        state = State.IDLE;
        hideCaption();
    }

    private void applyCasualTalkPose(CharacterAnimationController anim, float time) {
        float gesture = FastMath.sin(time * 4.5f) * 0.12f;
        anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.04f, 0f, 0f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.10f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.35f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.45f + gesture, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.16f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 1.15f + gesture);
        anim.setFingerCurl(true, 0.15f);
        anim.setFingerCurl(false, 0.10f);
    }

    private void applyNeutralNpcPose(CharacterAnimationController anim) {
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.05f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.25f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.05f, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.25f);
    }

    private void applyAngryNpcPose(CharacterAnimationController anim, float time) {
        float lean = 0.08f + FastMath.sin(time * 7f) * 0.02f;
        anim.setBoneCharEuler(BoneSlot.SPINE_02, lean, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, 0.06f, 0f, 0f);
        // Annoyed hands-on-hips posture
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, 0.10f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.42f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 1.45f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, 0.10f, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.42f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 1.45f);
    }

    private void applyNpcSlapPose(CharacterAnimationController anim, float p) {
        // 0..0.42 windup back/out; 0.42..0.72 whip across toward player's cheek; 0.72..1.0 follow-through
        float swingX;
        float abduct;
        float elbow;
        float torsoYaw;
        if (p < 0.42f) {
            float t = smoothStep(p / 0.42f);
            swingX = -0.30f * t;
            abduct = 0.35f + 0.95f * t;
            elbow = 0.40f + 1.05f * t;
            torsoYaw = -0.25f * t;
        } else if (p < 0.72f) {
            float t = smoothStep((p - 0.42f) / 0.30f);
            swingX = -0.30f - 1.15f * t;
            abduct = 1.30f - 1.05f * t;
            elbow = 1.45f - 1.05f * t;
            torsoYaw = -0.25f + 0.65f * t;
        } else {
            float t = smoothStep((p - 0.72f) / 0.28f);
            swingX = -1.45f + 0.90f * t;
            abduct = 0.25f;
            elbow = 0.40f + 0.60f * t;
            torsoYaw = 0.40f * (1f - t);
        }

        anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.08f, torsoYaw, 0f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.15f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.25f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.85f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, swingX, 0.35f, CharacterAnimationController.ARM_DOWN_Z - abduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbow);
        anim.setFingerCurl(false, 0.05f); // open slap hand
    }

    private void applyPlayerSlapRecoilPose(CharacterAnimationController anim, float hit) {
        float h = smoothStep(hit);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.18f * h, -0.65f * h, 0.28f * h);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.22f * h, -0.25f * h, 0.15f * h);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.20f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.45f * h);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.75f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.20f, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.45f * h);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.75f);
    }

    private void applyPlayerFallPose(CharacterAnimationController anim, float fallBlend) {
        anim.setBoneCharEuler(BoneSlot.HEAD, 0.15f * fallBlend, -0.35f * fallBlend, 0.15f * fallBlend);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.12f * fallBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.25f * fallBlend, 0f, 0.14f * fallBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.45f * fallBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.18f * fallBlend, 0f, -0.18f * fallBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.35f * fallBlend, 0f, 0f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.45f * fallBlend, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.65f * fallBlend);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.55f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.35f * fallBlend, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.75f * fallBlend);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.65f);
    }

    private void showCaption(Texture2D tex) {
        captionBox.getMaterial().setTexture("Texture", tex);
        if (captionBox.getParent() == null) {
            guiNode.attachChild(captionBox);
        }
    }

    private void hideCaption() {
        captionBox.removeFromParent();
    }

    private Texture2D renderCaptionTexture(String speaker, String text, Color accent) {
        int w = 768;
        int h = 136;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(12, 14, 18, 220));
        g.fillRoundRect(4, 4, w - 8, h - 8, 20, 20);
        g.setColor(accent);
        g.setStroke(new BasicStroke(4f));
        g.drawRoundRect(4, 4, w - 8, h - 8, 20, 20);

        if (speaker != null && !speaker.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, 22));
            g.setColor(accent);
            g.drawString(speaker, 28, 38);
            g.setFont(new Font("SansSerif", Font.BOLD, 34));
            g.setColor(Color.WHITE);
            g.drawString(text, 28, 88);
        } else {
            g.setFont(new Font("SansSerif", Font.BOLD, 44));
            FontMetrics fm = g.getFontMetrics();
            int x = (w - fm.stringWidth(text)) / 2;
            g.setColor(accent);
            g.drawString(text, x, 84);
        }
        g.dispose();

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

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private float lerpAngle(float current, float target, float t) {
        float diff = target - current;
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return current + diff * t;
    }
}
