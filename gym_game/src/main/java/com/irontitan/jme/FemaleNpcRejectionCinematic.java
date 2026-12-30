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
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;

/**
 * Interactive funny cinematic encounter:
 * APPROACH -> PLAYER DIALOGUE ("Hi! Can i get your instagram?") -> NPC ANGRY ("STFU!!!")
 * -> NPC SLAP (palm-to-cheek contact + synchronized camera shake & slap sound)
 * -> PLAYER FALL -> PLAYER ON GROUND -> PLAYER GETS UP -> GAMEPLAY.
 */
public class FemaleNpcRejectionCinematic {

    public enum State {
        IDLE,
        APPROACH,
        PLAYER_DIALOGUE,
        NPC_ANGRY,
        NPC_SLAP,
        PLAYER_FALL,
        PLAYER_ON_GROUND,
        PLAYER_GET_UP
    }

    private static final float TALK_DISTANCE = 0.62f;
    private static final float SHAKE_DURATION = 0.16f;
    private static final float SHAKE_AMPLITUDE = 0.075f;

    private final Node guiNode;
    private final Picture captionBox;
    private final Texture2D playerCaptionTex;
    private final Texture2D npcCaptionTex;

    private State state = State.IDLE;
    private float stateTimer = 0f;
    private NpcAgent targetNpc;
    private float npcOriginalYaw = 0f;
    private boolean impactTriggered = false;
    private float cameraShakeTimer = 0f;

    private final Vector3f playerStartPos = new Vector3f();
    private final Vector3f playerTalkPos = new Vector3f();
    private final Vector3f playerFallPos = new Vector3f();
    private float playerTalkYaw = 0f;
    private float npcTalkYaw = 0f;

    public FemaleNpcRejectionCinematic(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.guiNode = guiNode;

        this.playerCaptionTex = renderCaptionTexture("YOU", "Hi! Can i get your instagram?", new Color(90, 195, 255));
        this.npcCaptionTex = renderCaptionTexture("FEMALE NPC", "STFU!!!", new Color(255, 85, 85));

        int boxW = 660;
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
        this.impactTriggered = false;
        this.cameraShakeTimer = 0f;

        npc.setPausedForCinematic(true);

        Vector3f npcPos = npc.getPosition();
        playerStartPos.set(player.getPosition());

        Vector3f dir = playerStartPos.subtract(npcPos);
        dir.y = 0f;
        if (dir.lengthSquared() < 1e-4f) {
            dir.set(0f, 0f, 1f);
        } else {
            dir.normalizeLocal();
        }

        // Position at 0.62m so the female NPC's palm reaches the player's cheek with natural elbow bend
        playerTalkPos.set(npcPos.x + dir.x * TALK_DISTANCE, 0f, npcPos.z + dir.z * TALK_DISTANCE);
        playerTalkYaw = FastMath.atan2(-dir.x, -dir.z);
        npcTalkYaw = FastMath.atan2(dir.x, dir.z);

        // Fall backwards/sideways away from the NPC
        playerFallPos.set(npcPos.x + dir.x * 1.40f, 0.16f, npcPos.z + dir.z * 1.40f);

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
        if (cameraShakeTimer > 0f) {
            cameraShakeTimer = Math.max(0f, cameraShakeTimer - tpf);
        }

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
                if (stateTimer >= 1.15f) {
                    state = State.NPC_SLAP;
                    stateTimer = 0f;
                }
            }
            case NPC_SLAP -> {
                // 0..0.38 windup, 0.38..0.54 swing to cheek contact, 0.54..0.68 brief hold on cheek, 0.68..1.0 retract
                float dur = 0.85f;
                float p = FastMath.clamp(stateTimer / dur, 0f, 1f);
                playerModel.setRootTransform(playerTalkPos, playerTalkYaw, 0f);
                targetNpc.setFacingYaw(npcTalkYaw);

                applyNpcSlapPose(nAnim, p);
                if (p >= 0.52f) {
                    // Single synchronized impact event: sound + camera shake + head snap
                    if (!impactTriggered) {
                        impactTriggered = true;
                        cameraShakeTimer = SHAKE_DURATION;
                        SoundFX.playSlap();
                    }
                    float hit = FastMath.clamp((p - 0.52f) / 0.26f, 0f, 1f);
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
                applyNpcRetractToIdlePose(nAnim, t);

                if (stateTimer >= dur) {
                    state = State.PLAYER_ON_GROUND;
                    stateTimer = 0f;
                    npcManager.setNpcAngryEyebrows(targetNpc, false);
                }
            }
            case PLAYER_ON_GROUND -> {
                playerModel.setRootTransform(playerFallPos, playerTalkYaw, -1.46f);
                applyPlayerFallPose(pAnim, 1f);

                // Female NPC turns away casually (no Mission failed message)
                targetNpc.setFacingYaw(lerpAngle(npcTalkYaw, npcTalkYaw + 2.2f, Math.min(1f, stateTimer * 1.6f)));
                applyNeutralNpcPose(nAnim);

                if (stateTimer >= 1.6f) {
                    state = State.PLAYER_GET_UP;
                    stateTimer = 0f;
                }
            }
            case PLAYER_GET_UP -> {
                float dur = 0.95f;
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

        updateCinematicCamera(cam, playerModel, firstPerson);
    }

    private void updateCinematicCamera(Camera cam, PlayerModel playerModel, boolean firstPerson) {
        Vector3f shakeOffset = Vector3f.ZERO;
        if (cameraShakeTimer > 0f) {
            float progress = 1f - (cameraShakeTimer / SHAKE_DURATION);
            float decay = 1f - progress;
            float jolt = FastMath.sin(progress * FastMath.TWO_PI * 2.5f) * SHAKE_AMPLITUDE * decay;
            Vector3f right = cam.getLeft().negate();
            shakeOffset = right.mult(jolt).add(0f, jolt * 0.25f, 0f);
        }

        if (firstPerson) {
            Vector3f pPos = playerModel.getNode().getLocalTranslation();
            Vector3f eye = new Vector3f(pPos.x, Math.max(0.32f, 1.60f - (pPos.y * 7.5f)), pPos.z).addLocal(shakeOffset);
            Vector3f lookAt = targetNpc.getPosition().add(0f, 1.52f, 0f);
            cam.setLocation(eye);
            cam.lookAt(lookAt, Vector3f.UNIT_Y);
            return;
        }

        Vector3f mid = targetNpc.getPosition().add(playerModel.getNode().getLocalTranslation()).multLocal(0.5f);
        mid.y = 1.25f;
        Vector3f between = playerTalkPos.subtract(targetNpc.getPosition());
        between.y = 0f;
        if (between.lengthSquared() < 1e-4f) between.set(0f, 0f, 1f);
        between.normalizeLocal();
        Vector3f side = new Vector3f(-between.z, 0f, between.x);
        Vector3f desiredCam = mid.add(side.mult(2.45f)).add(0f, 0.62f, 0f).addLocal(shakeOffset);
        cam.setLocation(desiredCam);
        cam.lookAt(mid.add(shakeOffset.mult(0.4f)), Vector3f.UNIT_Y);
    }

    private void finishCinematic(PlayerController player, PlayerModel playerModel, NpcManager npcManager) {
        player.getPosition().set(playerTalkPos.x, 0f, playerTalkPos.z);
        playerModel.getAnimController().setManualPoseMode(false);
        targetNpc.getInstance().getAnimController().setManualPoseMode(false);
        npcManager.setNpcAngryEyebrows(targetNpc, false);
        targetNpc.setPausedForCinematic(false);
        targetNpc = null;
        state = State.IDLE;
        cameraShakeTimer = 0f;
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
        anim.setFingerCurl(true, 0.10f);
        anim.setFingerCurl(false, 0.10f);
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
        // 0..0.38 windup, 0.38..0.54 arc to cheek, 0.54..0.68 brief contact hold, 0.68..1.0 retract
        float swingX;
        float abduct;
        float elbow;
        float torsoYaw;
        float wristRoll;

        // Exact cheek-contact target angles (shoulder forward + slightly across to left cheek, elbow naturally bent ~0.58 rad)
        final float contactSwingX = -1.66f;
        final float contactAbduct = 0.18f;
        final float contactElbow = 0.58f;
        final float contactTorsoYaw = 0.24f;

        if (p < 0.38f) {
            float t = smoothStep(p / 0.38f);
            swingX = FastMath.interpolateLinear(t, 0.10f, -0.45f);
            abduct = FastMath.interpolateLinear(t, 0.42f, 1.32f);
            elbow = FastMath.interpolateLinear(t, 1.45f, 1.35f);
            torsoYaw = -0.26f * t;
            wristRoll = -0.20f * t;
        } else if (p < 0.54f) {
            float t = smoothStep((p - 0.38f) / 0.16f);
            swingX = FastMath.interpolateLinear(t, -0.45f, contactSwingX);
            abduct = FastMath.interpolateLinear(t, 1.32f, contactAbduct);
            elbow = FastMath.interpolateLinear(t, 1.35f, contactElbow);
            torsoYaw = FastMath.interpolateLinear(t, -0.26f, contactTorsoYaw);
            wristRoll = FastMath.interpolateLinear(t, -0.20f, 0.28f);
        } else if (p < 0.68f) {
            // Hold palm briefly on cheek
            swingX = contactSwingX;
            abduct = contactAbduct;
            elbow = contactElbow;
            torsoYaw = contactTorsoYaw;
            wristRoll = 0.28f;
        } else {
            float t = smoothStep((p - 0.68f) / 0.32f);
            swingX = FastMath.interpolateLinear(t, contactSwingX, -0.10f);
            abduct = FastMath.interpolateLinear(t, contactAbduct, 0.10f);
            elbow = FastMath.interpolateLinear(t, contactElbow, 0.30f);
            torsoYaw = FastMath.interpolateLinear(t, contactTorsoYaw, 0f);
            wristRoll = FastMath.interpolateLinear(t, 0.28f, 0f);
        }

        anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.12f, torsoYaw, 0f);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, torsoYaw * 0.4f, 0f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.15f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.22f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.85f);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, swingX, 0.35f, CharacterAnimationController.ARM_DOWN_Z - abduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbow);
        anim.setBoneCharEuler(BoneSlot.HAND_R, -0.10f, 0f, wristRoll);
        anim.setFingerCurl(false, 0.04f); // open palm for slap
    }

    private void applyNpcRetractToIdlePose(CharacterAnimationController anim, float t) {
        anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.05f * (1f - t), 0f, 0f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.05f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.25f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.05f, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.28f);
    }

    private void applyPlayerSlapRecoilPose(CharacterAnimationController anim, float hit) {
        float h = smoothStep(hit);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.18f * h, -0.72f * h, 0.32f * h);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.22f * h, -0.28f * h, 0.16f * h);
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

        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.setColor(accent);
        g.drawString(speaker, 28, 38);
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        g.setColor(Color.WHITE);
        g.drawString(text, 28, 88);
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
