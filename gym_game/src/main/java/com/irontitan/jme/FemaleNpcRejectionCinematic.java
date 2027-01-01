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
 * Interactive funny Instagram rejection encounter with eligible female NPCs:
 * APPROACH -> PLAYER DIALOGUE ("Hi! Can I get your Instagram?")
 * -> NPC ANGRY ("SYBAU, you fucking creep!" + furrowed eyebrows, angry expression & body language)
 * -> NPC SLAP (fast forceful slap with palm-to-cheek contact, synchronized slap SFX & sharp player recoil)
 * -> RECOVERY (both characters naturally recover to idle and resume normal gameplay/AI).
 */
public class FemaleNpcRejectionCinematic {

    public enum State {
        IDLE,
        APPROACH,
        PLAYER_DIALOGUE,
        NPC_ANGRY,
        NPC_SLAP,
        RECOVERY
    }

    public static final String PLAYER_LINE = "Hi! Can I get your Instagram?";
    public static final String NPC_REJECTION_LINE = "SYBAU, you fucking creep!";

    private static final float BASE_TALK_DISTANCE = 0.56f;
    private static final float SHAKE_DURATION = 0.14f;
    private static final float SHAKE_AMPLITUDE = 0.055f;

    private final AssetManager assetManager;
    private final Node guiNode;
    private final Picture captionBox;
    private final Texture2D playerCaptionTex;
    private Texture2D npcCaptionTex;
    private String lastNpcSpeaker = "";

    private State state = State.IDLE;
    private float stateTimer = 0f;
    private NpcAgent targetNpc;
    private float npcOriginalYaw = 0f;
    private float npcHeightScale = 0.98f;
    private boolean impactTriggered = false;
    private float cameraShakeTimer = 0f;
    private float cameraSideSign = 1f;
    private boolean camStartCaptured = false;

    private final Vector3f camStartPos = new Vector3f();
    private final Vector3f playerStartPos = new Vector3f();
    private final Vector3f playerTalkPos = new Vector3f();
    private final Vector3f playerRecoilPos = new Vector3f();
    private final Vector3f currentPlayerPos = new Vector3f();
    private float playerTalkYaw = 0f;
    private float npcTalkYaw = 0f;
    private float fppHeadSnapYaw = 0f;
    private float fppHeadSnapRoll = 0f;

    public FemaleNpcRejectionCinematic(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.assetManager = assetManager;
        this.guiNode = guiNode;

        this.playerCaptionTex = renderCaptionTexture("YOU", PLAYER_LINE, new Color(90, 195, 255));
        this.npcCaptionTex = renderCaptionTexture("FEMALE NPC", NPC_REJECTION_LINE, new Color(255, 85, 85));

        int boxW = 720;
        int boxH = 118;
        this.captionBox = new Picture("RejectionCaption");
        this.captionBox.setWidth(boxW);
        this.captionBox.setHeight(boxH);
        this.captionBox.setPosition((screenW - boxW) * 0.5f, 68f);
        this.captionBox.setTexture(assetManager, playerCaptionTex, true);
    }

    public boolean isActive() {
        return state != State.IDLE;
    }

    public State getState() {
        return state;
    }

    public NpcAgent getTargetNpc() {
        return targetNpc;
    }

    public boolean start(NpcAgent npc, PlayerController player, PlayerModel playerModel, NpcManager npcManager) {
        return start(npc, player, playerModel, npcManager, null);
    }

    public boolean start(NpcAgent npc,
                         PlayerController player,
                         PlayerModel playerModel,
                         NpcManager npcManager,
                         GymCollisionWorld collisionWorld) {
        if (isActive() || npc == null || player == null || playerModel == null || npcManager == null) {
            return false;
        }
        this.targetNpc = npc;
        this.npcOriginalYaw = npc.getFacingYaw();
        this.npcHeightScale = npc.getDefinition().getAppearance().getHeightScale();
        this.impactTriggered = false;
        this.cameraShakeTimer = 0f;
        this.camStartCaptured = false;
        this.fppHeadSnapYaw = 0f;
        this.fppHeadSnapRoll = 0f;

        String speaker = npc.getDefinition().getDisplayName().toUpperCase();
        if (!speaker.equals(lastNpcSpeaker)) {
            this.npcCaptionTex = renderCaptionTexture(speaker, NPC_REJECTION_LINE, new Color(255, 85, 85));
            this.lastNpcSpeaker = speaker;
        }

        npc.setPausedForCinematic(true);
        npc.getPosition().y = 0f;
        npc.setBodyPitch(0f);
        npcManager.setNpcAngryExpression(npc, 0f);

        Vector3f npcPos = npc.getPosition();
        playerStartPos.set(player.getPosition().x, 0f, player.getPosition().z);

        Vector3f dir = playerStartPos.subtract(npcPos);
        dir.y = 0f;
        if (dir.lengthSquared() < 1e-4f) {
            dir.set(FastMath.sin(npcOriginalYaw), 0f, FastMath.cos(npcOriginalYaw));
        } else {
            dir.normalizeLocal();
        }

        // Adapt talk distance smoothly to each female NPC's heightScale so palm lands flush on cheek
        float talkDist = BASE_TALK_DISTANCE * (npcHeightScale / 0.98f);
        Vector3f safeDir = findCollisionSafeDirection(npcPos, dir, talkDist, collisionWorld);

        playerTalkPos.set(npcPos.x + safeDir.x * talkDist, 0f, npcPos.z + safeDir.z * talkDist);
        if (collisionWorld != null) {
            collisionWorld.resolveCircleMove(playerTalkPos, 0f, 0f, 0.34f);
            // Re-sync direction after any micro-clamp so both characters face each other accurately
            Vector3f adjusted = playerTalkPos.subtract(npcPos);
            adjusted.y = 0f;
            if (adjusted.lengthSquared() > 1e-4f) {
                safeDir.set(adjusted).normalizeLocal();
            }
        }
        currentPlayerPos.set(playerStartPos);

        playerTalkYaw = FastMath.atan2(-safeDir.x, -safeDir.z);
        npcTalkYaw = FastMath.atan2(safeDir.x, safeDir.z);

        // Collision-safe brief stagger recoil position (~22 cm back & slightly toward player's right)
        Vector3f slapSide = new Vector3f(-safeDir.z, 0f, safeDir.x); // NPC right / player left
        playerRecoilPos.set(playerTalkPos);
        float recoilDx = safeDir.x * 0.22f - slapSide.x * 0.08f;
        float recoilDz = safeDir.z * 0.22f - slapSide.z * 0.08f;
        if (collisionWorld != null) {
            collisionWorld.resolveCircleMove(playerRecoilPos, recoilDx, recoilDz, PlayerController.PLAYER_RADIUS);
        } else {
            playerRecoilPos.addLocal(recoilDx, 0f, recoilDz);
        }

        // Pre-select the unobstructed camera side (preferring the open slap side showing both faces & palm contact)
        cameraSideSign = chooseUnobstructedCameraSide(npcPos, playerTalkPos, safeDir, collisionWorld);

        state = State.APPROACH;
        stateTimer = 0f;
        hideCaption();
        return true;
    }

    public void update(float tpf, PlayerController player, PlayerModel playerModel,
                       NpcManager npcManager, Camera cam, boolean firstPerson) {
        update(tpf, player, playerModel, npcManager, cam, firstPerson, null, true);
    }

    public void update(float tpf,
                       PlayerController player,
                       PlayerModel playerModel,
                       NpcManager npcManager,
                       Camera cam,
                       boolean firstPerson,
                       GymCollisionWorld collisionWorld,
                       boolean driveCamera) {
        if (state == State.IDLE || targetNpc == null) {
            return;
        }

        if (!camStartCaptured && cam != null) {
            camStartPos.set(cam.getLocation());
            camStartCaptured = true;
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
                pAnim.setManualBlendRate(14f);
                nAnim.setManualBlendRate(14f);

                float dur = 0.36f;
                float t = smoothStep(stateTimer / dur);
                currentPlayerPos.set(playerStartPos).interpolateLocal(playerTalkPos, t);
                player.getPosition().set(currentPlayerPos);
                playerModel.setRootTransform(currentPlayerPos, playerTalkYaw, 0f);
                targetNpc.setFacingYaw(lerpAngle(npcOriginalYaw, npcTalkYaw, t));
                npcManager.setNpcAngryExpression(targetNpc, 0f);

                applyCasualTalkPose(pAnim, 0f, t);
                applyNeutralNpcPose(nAnim, 0f);
                if (stateTimer >= dur) {
                    state = State.PLAYER_DIALOGUE;
                    stateTimer = 0f;
                    showCaption(playerCaptionTex);
                }
            }
            case PLAYER_DIALOGUE -> {
                pAnim.setManualBlendRate(14f);
                nAnim.setManualBlendRate(14f);

                float dur = 1.85f;
                currentPlayerPos.set(playerTalkPos);
                player.getPosition().set(playerTalkPos);
                playerModel.setRootTransform(playerTalkPos, playerTalkYaw, 0f);
                targetNpc.setFacingYaw(npcTalkYaw);

                // Subtle growing disbelief on female NPC in final 0.45s of player's line
                float disbelief = smoothStep((stateTimer - 1.35f) / 0.50f);
                npcManager.setNpcAngryExpression(targetNpc, disbelief * 0.25f);

                applyCasualTalkPose(pAnim, stateTimer, 1f);
                applyNeutralNpcPose(nAnim, disbelief);
                if (stateTimer >= dur) {
                    state = State.NPC_ANGRY;
                    stateTimer = 0f;
                    showCaption(npcCaptionTex);
                }
            }
            case NPC_ANGRY -> {
                pAnim.setManualBlendRate(14f);
                nAnim.setManualBlendRate(18f);

                float dur = 1.45f;
                currentPlayerPos.set(playerTalkPos);
                player.getPosition().set(playerTalkPos);
                playerModel.setRootTransform(playerTalkPos, playerTalkYaw, 0f);
                targetNpc.setFacingYaw(npcTalkYaw);

                // Smoothly escalate to full angry furrowed eyebrows, glaring eyes & scowling mouth
                float angerRamp = 0.25f + 0.75f * smoothStep(stateTimer / 0.30f);
                npcManager.setNpcAngryExpression(targetNpc, angerRamp);

                applyPlayerAwkwardPausePose(pAnim, smoothStep(stateTimer / 0.45f));
                applyAngryNpcReactionPose(nAnim, stateTimer, dur);
                if (stateTimer >= dur) {
                    state = State.NPC_SLAP;
                    stateTimer = 0f;
                }
            }
            case NPC_SLAP -> {
                // 0.00..0.30 windup, 0.30..0.44 fast forceful slap swing, 0.44..0.50 palm-to-cheek contact,
                // 0.50..0.66 natural follow-through, 0.66..1.00 arm return to standing
                float dur = 0.84f;
                float p = FastMath.clamp(stateTimer / dur, 0f, 1f);
                // Crisp blend rate during windup/strike/impact prevents slerp lag so slap is fast & synchronized!
                float crispRate = (p < 0.68f) ? 55f : 16f;
                nAnim.setManualBlendRate(crispRate);
                pAnim.setManualBlendRate((p >= 0.44f && p < 0.70f) ? 55f : 16f);

                targetNpc.setFacingYaw(npcTalkYaw);
                npcManager.setNpcAngryExpression(targetNpc, 1.0f);

                applyNpcSlapPose(nAnim, p);

                if (p >= 0.44f) {
                    // Single frame-accurate impact trigger: slap SFX + micro-shake + sharp head snap
                    if (!impactTriggered) {
                        impactTriggered = true;
                        cameraShakeTimer = SHAKE_DURATION;
                        SoundFX.playSlap();
                    }
                    float impactSnap = smoothStep((p - 0.44f) / 0.14f);
                    float recoilShift = smoothStep((p - 0.44f) / 0.22f);
                    float handToCheek = smoothStep((p - 0.72f) / 0.28f);

                    currentPlayerPos.set(playerTalkPos).interpolateLocal(playerRecoilPos, recoilShift);
                    player.getPosition().set(currentPlayerPos);
                    playerModel.setRootTransform(currentPlayerPos, playerTalkYaw, 0f);
                    applyPlayerSlapRecoilPose(pAnim, impactSnap, handToCheek);

                    fppHeadSnapYaw = -0.68f * impactSnap;
                    fppHeadSnapRoll = 0.22f * impactSnap;
                } else {
                    currentPlayerPos.set(playerTalkPos);
                    player.getPosition().set(playerTalkPos);
                    playerModel.setRootTransform(playerTalkPos, playerTalkYaw, 0f);
                    applyPlayerAwkwardPausePose(pAnim, 1f);
                }

                if (p >= 0.62f) {
                    hideCaption();
                }

                if (stateTimer >= dur) {
                    state = State.RECOVERY;
                    stateTimer = 0f;
                    hideCaption();
                }
            }
            case RECOVERY -> {
                pAnim.setManualBlendRate(12f);
                nAnim.setManualBlendRate(12f);

                float dur = 1.05f;
                float t = smoothStep(stateTimer / dur);

                // Player smoothly settles back upright to balanced idle footing
                currentPlayerPos.set(playerRecoilPos).interpolateLocal(playerTalkPos, t);
                player.getPosition().set(currentPlayerPos);
                playerModel.setRootTransform(currentPlayerPos, playerTalkYaw, 0f);
                applyPlayerRecoveryPose(pAnim, t);

                // Female NPC relaxes angry expression and returns cleanly to normal standing posture
                float remainAnger = 1f - smoothStep(stateTimer / 0.55f);
                npcManager.setNpcAngryExpression(targetNpc, remainAnger);
                targetNpc.setFacingYaw(npcTalkYaw);
                applyNeutralNpcPose(nAnim, 0f);

                fppHeadSnapYaw = -0.68f * (1f - t);
                fppHeadSnapRoll = 0.22f * (1f - t);

                if (stateTimer >= dur) {
                    finishCinematic(player, playerModel, npcManager, collisionWorld);
                    return;
                }
            }
            default -> {}
        }

        if (driveCamera && cam != null) {
            updatePresentationCamera(cam, playerModel, firstPerson, collisionWorld);
        }
    }

    private void updatePresentationCamera(Camera cam,
                                          PlayerModel playerModel,
                                          boolean firstPerson,
                                          GymCollisionWorld collisionWorld) {
        Vector3f shakeOffset = Vector3f.ZERO;
        if (cameraShakeTimer > 0f) {
            float progress = 1f - (cameraShakeTimer / SHAKE_DURATION);
            float decay = 1f - progress;
            float jolt = FastMath.sin(progress * FastMath.TWO_PI * 2.5f) * SHAKE_AMPLITUDE * decay;
            Vector3f right = cam.getLeft().negate();
            shakeOffset = right.mult(jolt).add(0f, jolt * 0.22f, 0f);
        }

        if (firstPerson) {
            Vector3f pPos = playerModel.getNode().getLocalTranslation();
            Vector3f eye = new Vector3f(pPos.x, 1.62f, pPos.z).addLocal(shakeOffset);
            Vector3f toNpc = targetNpc.getPosition().add(0f, 1.56f, 0f).subtractLocal(eye);
            if (Math.abs(fppHeadSnapYaw) > 0.001f) {
                float c = FastMath.cos(fppHeadSnapYaw);
                float s = FastMath.sin(fppHeadSnapYaw);
                float nx = toNpc.x * c + toNpc.z * s;
                float nz = -toNpc.x * s + toNpc.z * c;
                toNpc.set(nx, toNpc.y + Math.abs(fppHeadSnapYaw) * 0.06f, nz);
            }
            Vector3f up = new Vector3f(FastMath.sin(fppHeadSnapRoll), FastMath.cos(fppHeadSnapRoll), 0f);
            cam.setLocation(eye);
            cam.lookAt(eye.add(toNpc), up);
            return;
        }

        // Clean, steady two-shot framing on the open slap side so both characters, angry face,
        // slap hand-to-cheek contact, and player recoil stay completely readable and unobstructed.
        Vector3f npcPos = targetNpc.getPosition();
        Vector3f pPos = playerModel.getNode().getLocalTranslation();
        Vector3f mid = npcPos.add(pPos).multLocal(0.5f);
        mid.y = 1.46f;

        Vector3f between = playerTalkPos.subtract(npcPos);
        between.y = 0f;
        if (between.lengthSquared() < 1e-4f) {
            between.set(0f, 0f, 1f);
        } else {
            between.normalizeLocal();
        }
        // slapSide = NPC right / player left cheek side; angled slightly behind player's shoulder
        Vector3f slapSide = new Vector3f(-between.z * cameraSideSign, 0f, between.x * cameraSideSign);
        Vector3f camDir = slapSide.mult(0.88f).addLocal(between.mult(0.46f)).normalizeLocal();

        float desiredDist = 1.98f;
        Vector3f desiredCam = mid.add(camDir.mult(desiredDist)).addLocal(0f, 0.14f, 0f);

        if (collisionWorld != null) {
            float clearance = collisionWorld.computeCameraClearance(mid, desiredCam, 0.92f);
            desiredCam = mid.add(desiredCam.subtract(mid).multLocal(clearance));
        }
        desiredCam.addLocal(shakeOffset);

        if (state == State.APPROACH) {
            float blend = smoothStep(stateTimer / 0.36f);
            Vector3f blended = new Vector3f(camStartPos).interpolateLocal(desiredCam, blend);
            cam.setLocation(blended);
        } else {
            cam.setLocation(desiredCam);
        }
        cam.lookAt(mid.add(shakeOffset.mult(0.35f)), Vector3f.UNIT_Y);
    }

    private Vector3f findCollisionSafeDirection(Vector3f npcPos,
                                                Vector3f preferredDir,
                                                float dist,
                                                GymCollisionWorld collisionWorld) {
        if (collisionWorld == null) {
            return preferredDir.clone();
        }
        float[] angleOffsets = {0f, 0.45f, -0.45f, 0.90f, -0.90f, 1.40f, -1.40f, 2.0f, -2.0f, FastMath.PI};
        float baseAngle = FastMath.atan2(preferredDir.x, preferredDir.z);
        for (float offset : angleOffsets) {
            float a = baseAngle + offset;
            float dx = FastMath.sin(a);
            float dz = FastMath.cos(a);
            float cx = npcPos.x + dx * dist;
            float cz = npcPos.z + dz * dist;
            if (!collisionWorld.isBlocked(cx, cz, 0.34f)
                    && collisionWorld.hasClearLine(npcPos.x, npcPos.z, cx, cz, 0.24f)) {
                return new Vector3f(dx, 0f, dz);
            }
        }
        return preferredDir.clone();
    }

    private float chooseUnobstructedCameraSide(Vector3f npcPos,
                                               Vector3f pTalkPos,
                                               Vector3f between,
                                               GymCollisionWorld collisionWorld) {
        if (collisionWorld == null) {
            return 1f;
        }
        Vector3f mid = npcPos.add(pTalkPos).multLocal(0.5f);
        mid.y = 1.46f;
        float bestClearA = evalSideClearance(mid, between, 1f, collisionWorld);
        float bestClearB = evalSideClearance(mid, between, -1f, collisionWorld);
        // Prefer the natural open slap side (+1) unless the opposite side is substantially clearer
        return (bestClearA >= 0.72f || bestClearA >= bestClearB - 0.12f) ? 1f : -1f;
    }

    private float evalSideClearance(Vector3f mid, Vector3f between, float sideSign, GymCollisionWorld collisionWorld) {
        Vector3f slapSide = new Vector3f(-between.z * sideSign, 0f, between.x * sideSign);
        Vector3f camDir = slapSide.mult(0.88f).addLocal(between.mult(0.46f)).normalizeLocal();
        Vector3f cand = mid.add(camDir.mult(1.98f)).addLocal(0f, 0.14f, 0f);
        return collisionWorld.computeCameraClearance(mid, cand, 0.92f);
    }

    private void finishCinematic(PlayerController player,
                                 PlayerModel playerModel,
                                 NpcManager npcManager,
                                 GymCollisionWorld collisionWorld) {
        Vector3f finalPos = new Vector3f(playerTalkPos.x, 0f, playerTalkPos.z);
        if (collisionWorld != null) {
            collisionWorld.resolveCircleMove(finalPos, 0f, 0f, PlayerController.PLAYER_RADIUS);
        }
        player.getPosition().set(finalPos);
        if (targetNpc != null) {
            player.facePoint(targetNpc.getPosition());
        }
        playerModel.setRootTransform(finalPos, player.getFacingYaw(), 0f);
        playerModel.getAnimController().setManualPoseMode(false);

        if (targetNpc != null) {
            npcManager.finishCinematicForNpc(targetNpc);
            targetNpc = null;
        }
        state = State.IDLE;
        stateTimer = 0f;
        cameraShakeTimer = 0f;
        fppHeadSnapYaw = 0f;
        fppHeadSnapRoll = 0f;
        hideCaption();
    }

    private void applyCasualTalkPose(CharacterAnimationController anim, float time, float weight) {
        float gesture = FastMath.sin(time * 4.2f) * 0.14f * weight;
        float nod = FastMath.sin(time * 2.8f) * 0.04f * weight;
        anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.04f * weight, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, nod, 0.05f * weight, -0.04f * weight);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.08f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.09f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.32f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.44f * weight + gesture, 0.10f * weight,
                CharacterAnimationController.ARM_DOWN_Z - 0.18f * weight);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.30f + 0.88f * weight + gesture);
        anim.setFingerCurl(true, 0.14f);
        anim.setFingerCurl(false, 0.08f);
    }

    private void applyPlayerAwkwardPausePose(CharacterAnimationController anim, float t) {
        anim.setBoneCharEuler(BoneSlot.SPINE_02, FastMath.interpolateLinear(t, 0.04f, -0.03f), 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.04f * t, 0f, 0f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.06f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.10f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.32f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, FastMath.interpolateLinear(t, -0.44f, -0.08f), 0f,
                CharacterAnimationController.ARM_DOWN_Z - FastMath.interpolateLinear(t, 0.18f, 0.10f));
        anim.setElbowFlex(BoneSlot.LOWERARM_R, FastMath.interpolateLinear(t, 1.15f, 0.35f));
        anim.setFingerCurl(true, 0.12f);
        anim.setFingerCurl(false, 0.12f);
    }

    private void applyNeutralNpcPose(CharacterAnimationController anim, float mildDisbelief) {
        anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.02f * mildDisbelief, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.04f * mildDisbelief, 0.08f * mildDisbelief, 0.07f * mildDisbelief);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.05f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.25f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.05f, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.25f);
        anim.setFingerCurl(true, 0.10f);
        anim.setFingerCurl(false, 0.10f);
    }

    /**
     * Human emotional escalation during "SYBAU, you fucking creep!":
     * 0.00..0.95s: disgusted head shake, forward glare, left hand on hip, sharp right-hand dismissal gesture.
     * 0.95..1.45s: tense squared-shoulder glare and subtle preparation coil right before raising arm for slap.
     */
    private void applyAngryNpcReactionPose(CharacterAnimationController anim, float time, float dur) {
        float speakPhase = FastMath.clamp(time / 0.95f, 0f, 1f);
        float prepPhase = smoothStep((time - 0.95f) / Math.max(0.01f, dur - 0.95f));

        // Emphasized disgusted head shake while yelling, then piercing steady forward glare during prep
        float headShake = FastMath.sin(speakPhase * FastMath.TWO_PI * 1.6f) * 0.20f * (1f - prepPhase);
        float headGlarePitch = 0.07f + 0.05f * prepPhase + FastMath.sin(speakPhase * FastMath.PI * 3f) * 0.03f * (1f - prepPhase);
        float torsoLean = 0.09f + 0.04f * prepPhase + FastMath.sin(time * 8.0f) * 0.018f;
        float torsoCoil = -0.14f * prepPhase;

        anim.setBoneCharEuler(BoneSlot.SPINE_01, torsoLean * 0.40f, torsoCoil * 0.45f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, torsoLean * 0.60f, torsoCoil * 0.55f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, headGlarePitch, headShake - torsoCoil * 0.7f, 0.05f * (1f - prepPhase));
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, 0f, 0.06f);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, torsoCoil * 0.4f, -0.06f);

        // Left arm tenses close by side with clenched angry fist (never reaches forward into player)
        float tenseBlend = smoothStep(time / 0.28f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, FastMath.interpolateLinear(tenseBlend, -0.05f, 0.16f), 0f,
                -CharacterAnimationController.ARM_DOWN_Z + FastMath.interpolateLinear(tenseBlend, 0.08f, 0.20f));
        anim.setElbowFlex(BoneSlot.LOWERARM_L, FastMath.interpolateLinear(tenseBlend, 0.25f, 0.68f));
        anim.setFingerCurl(true, 0.82f * tenseBlend);

        // Right arm: sharp disgusted gesture during dialogue, then opens palm & begins rising to wind up
        float disgustWave = FastMath.sin(speakPhase * FastMath.PI * 2.0f) * (1f - prepPhase);
        float rSwingX = FastMath.interpolateLinear(prepPhase, -0.58f - 0.16f * Math.abs(disgustWave), -0.42f);
        float rAbduct = FastMath.interpolateLinear(prepPhase, 0.30f + 0.14f * Math.max(0f, disgustWave), 0.76f);
        float rElbow = FastMath.interpolateLinear(prepPhase, 1.28f - 0.22f * Math.max(0f, disgustWave), 1.22f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, rSwingX, -0.10f * prepPhase,
                CharacterAnimationController.ARM_DOWN_Z - rAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, rElbow);
        anim.setBoneCharEuler(BoneSlot.HAND_R, -0.12f, 0f, -0.15f * prepPhase);
        anim.setFingerCurl(false, 0.06f);
    }

    /**
     * Mathematically calibrated humanoid face slap:
     * - 0.00..0.30: natural windup (torso coil right, right arm raised out to cheek height, open palm)
     * - 0.30..0.44: fast forceful horizontal strike straight onto player's left cheek
     * - 0.44..0.50: crisp palm-to-cheek contact (synchronized with SoundFX.playSlap() & head snap)
     * - 0.50..0.66: natural follow-through across upper chest
     * - 0.66..1.00: smooth return to upright standing posture
     */
    private void applyNpcSlapPose(CharacterAnimationController anim, float p) {
        // Scale-compensated cheek-contact joint angles verified across female scales [0.96 .. 0.99]
        float scaleDelta = 0.98f - npcHeightScale;
        final float contactSwingX = -1.80f - scaleDelta * 2.8f;
        final float contactTwistY = -0.05f;
        final float contactAbduct = 0.15f;
        final float contactElbow = 0.72f - scaleDelta * 2.2f;
        final float contactTorsoYaw = 0.48f;

        float swingX;
        float twistY;
        float abduct;
        float elbow;
        float torsoYaw;
        float torsoPitch;
        float wristPitch;
        float wristRoll;

        if (p < 0.30f) {
            // Natural windup from angry prep into cocked open-palm backswing
            float t = smoothStep(p / 0.30f);
            swingX = FastMath.interpolateLinear(t, -0.42f, -0.82f);
            twistY = FastMath.interpolateLinear(t, -0.10f, -0.26f);
            abduct = FastMath.interpolateLinear(t, 0.76f, 1.28f);
            elbow = FastMath.interpolateLinear(t, 1.22f, 1.18f);
            torsoYaw = FastMath.interpolateLinear(t, -0.14f, -0.38f);
            torsoPitch = FastMath.interpolateLinear(t, 0.13f, 0.08f);
            wristPitch = FastMath.interpolateLinear(t, -0.12f, -0.26f);
            wristRoll = FastMath.interpolateLinear(t, -0.15f, -0.28f);
        } else if (p < 0.44f) {
            // Explosive accelerating slap strike (fast & forceful, NOT a slow wave!)
            float u = FastMath.clamp((p - 0.30f) / 0.14f, 0f, 1f);
            float t = u * u * (2.2f - 1.2f * u); // Accelerates hard into cheek impact
            swingX = FastMath.interpolateLinear(t, -0.82f, contactSwingX);
            twistY = FastMath.interpolateLinear(t, -0.26f, contactTwistY);
            abduct = FastMath.interpolateLinear(t, 1.28f, contactAbduct);
            elbow = FastMath.interpolateLinear(t, 1.18f, contactElbow);
            torsoYaw = FastMath.interpolateLinear(t, -0.38f, contactTorsoYaw);
            torsoPitch = FastMath.interpolateLinear(t, 0.08f, 0.13f);
            wristPitch = FastMath.interpolateLinear(t, -0.26f, -0.02f);
            wristRoll = FastMath.interpolateLinear(t, -0.28f, 0.20f);
        } else if (p < 0.50f) {
            // Brief crisp contact hold (palm squarely against player's left cheek)
            swingX = contactSwingX;
            twistY = contactTwistY;
            abduct = contactAbduct;
            elbow = contactElbow;
            torsoYaw = contactTorsoYaw;
            torsoPitch = 0.13f;
            wristPitch = -0.02f;
            wristRoll = 0.20f;
        } else if (p < 0.66f) {
            // Natural follow-through across front of torso as player's head snaps away
            float t = smoothStep((p - 0.50f) / 0.16f);
            swingX = FastMath.interpolateLinear(t, contactSwingX, -1.42f);
            twistY = FastMath.interpolateLinear(t, contactTwistY, 0.28f);
            abduct = FastMath.interpolateLinear(t, contactAbduct, -0.08f);
            elbow = FastMath.interpolateLinear(t, contactElbow, 1.22f);
            torsoYaw = FastMath.interpolateLinear(t, contactTorsoYaw, 0.54f);
            torsoPitch = FastMath.interpolateLinear(t, 0.13f, 0.10f);
            wristPitch = FastMath.interpolateLinear(t, -0.02f, -0.14f);
            wristRoll = FastMath.interpolateLinear(t, 0.20f, 0.30f);
        } else {
            // Smooth return to normal standing arm/torso alignment
            float t = smoothStep((p - 0.66f) / 0.34f);
            swingX = FastMath.interpolateLinear(t, -1.42f, -0.05f);
            twistY = FastMath.interpolateLinear(t, 0.28f, 0f);
            abduct = FastMath.interpolateLinear(t, -0.08f, 0.08f);
            elbow = FastMath.interpolateLinear(t, 1.22f, 0.25f);
            torsoYaw = FastMath.interpolateLinear(t, 0.54f, 0f);
            torsoPitch = FastMath.interpolateLinear(t, 0.10f, 0f);
            wristPitch = FastMath.interpolateLinear(t, -0.14f, -0.06f);
            wristRoll = FastMath.interpolateLinear(t, 0.30f, 0.08f);
        }

        anim.setBoneCharEuler(BoneSlot.SPINE_01, torsoPitch * 0.42f, torsoYaw * 0.45f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, torsoPitch * 0.58f, torsoYaw * 0.55f, 0f);
        // Keep eyes locked fiercely on player's face while shoulders rotate
        anim.setBoneCharEuler(BoneSlot.HEAD, 0.04f, -torsoYaw * 0.72f, 0f);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, torsoYaw * 0.45f, 0f);

        // Counterbalancing left arm stays tucked back/side with clenched fist, then relaxes to side
        float leftRelax = smoothStep((p - 0.66f) / 0.34f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, FastMath.interpolateLinear(leftRelax, 0.18f, -0.05f), 0f,
                -CharacterAnimationController.ARM_DOWN_Z + FastMath.interpolateLinear(leftRelax, 0.20f, 0.08f));
        anim.setElbowFlex(BoneSlot.LOWERARM_L, FastMath.interpolateLinear(leftRelax, 0.68f, 0.25f));
        anim.setFingerCurl(true, FastMath.interpolateLinear(leftRelax, 0.80f, 0.10f));

        // Slapping right arm & open palm
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, swingX, twistY, CharacterAnimationController.ARM_DOWN_Z - abduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbow);
        anim.setBoneCharEuler(BoneSlot.HAND_R, wristPitch, 0f, wristRoll);
        anim.setFingerCurl(false, p < 0.68f ? 0.03f : 0.10f);
    }

    /**
     * Synchronized player impact reaction:
     * Sharp head turn away from left-cheek slap, upper-body twist & recoil, brief knee give,
     * shocked arm flinch, followed by instinctively raising left hand near the stung cheek.
     */
    private void applyPlayerSlapRecoilPose(CharacterAnimationController anim, float snap, float handToCheek) {
        // Ease slightly from extreme peak snap as hand moves up toward cheek
        float holdScale = 1f - 0.22f * handToCheek;
        float h = snap * holdScale;

        anim.setPelvisDrop(0.045f * snap * (1f - 0.35f * handToCheek));
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.16f * snap, 0f, 0.05f * snap);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.24f * snap, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.10f * snap, 0f, -0.06f * snap);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.18f * snap, 0f, 0f);

        // Sudden head snap to player's right (-Y yaw, +Z tilt, slight -X chin lift)
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.16f * h, -0.84f * h, 0.30f * h);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.10f * h, -0.10f * h, 0.06f * h);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.13f * h, -0.16f * h, 0.09f * h);
        anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.05f * h, -0.06f * h, 0.04f * h);

        // Left arm stays tucked safely down/back during impact recoil (never touches NPC), then bends elbow up to stung cheek
        float lSwing = FastMath.interpolateLinear(handToCheek, 0.30f * snap, -0.45f);
        float lTwist = FastMath.interpolateLinear(handToCheek, 0f, -0.22f);
        float lAbduct = FastMath.interpolateLinear(handToCheek, 0.05f, 0.12f);
        float lElbow = FastMath.interpolateLinear(handToCheek, 0.26f + 0.18f * snap, 2.08f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, lSwing, lTwist, -CharacterAnimationController.ARM_DOWN_Z + lAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, lElbow);
        anim.setFingerCurl(true, 0.16f);

        // Right arm flinches slightly back/out for balance
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, 0.20f * h, 0f,
                CharacterAnimationController.ARM_DOWN_Z - (0.08f + 0.22f * h));
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.24f + 0.48f * h);
        anim.setFingerCurl(false, 0.15f);
    }

    /**
     * Smoothly returns the player from stung-cheek recoil posture back to normal relaxed idle.
     */
    private void applyPlayerRecoveryPose(CharacterAnimationController anim, float recoverT) {
        float rem = 1f - recoverT;

        anim.setPelvisDrop(0.030f * rem);
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.12f * rem, 0f, 0.04f * rem);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.18f * rem, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.08f * rem, 0f, -0.04f * rem);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.14f * rem, 0f, 0f);

        anim.setBoneCharEuler(BoneSlot.HEAD, -0.12f * rem, -0.65f * rem, 0.23f * rem);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.08f * rem, -0.08f * rem, 0.05f * rem);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.10f * rem, -0.12f * rem, 0.07f * rem);
        anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.04f * rem, -0.05f * rem, 0.03f * rem);

        anim.setBoneArmPose(BoneSlot.UPPERARM_L, FastMath.interpolateLinear(recoverT, -0.45f, -0.05f),
                -0.22f * rem, -CharacterAnimationController.ARM_DOWN_Z + FastMath.interpolateLinear(recoverT, 0.12f, 0.08f));
        anim.setElbowFlex(BoneSlot.LOWERARM_L, FastMath.interpolateLinear(recoverT, 2.08f, 0.22f));
        anim.setFingerCurl(true, 0.12f);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, FastMath.interpolateLinear(recoverT, 0.16f, -0.05f),
                0f, CharacterAnimationController.ARM_DOWN_Z - FastMath.interpolateLinear(recoverT, 0.24f, 0.08f));
        anim.setElbowFlex(BoneSlot.LOWERARM_R, FastMath.interpolateLinear(recoverT, 0.60f, 0.22f));
        anim.setFingerCurl(false, 0.12f);
    }

    private void showCaption(Texture2D tex) {
        captionBox.setTexture(assetManager, tex, true);
        if (captionBox.getParent() == null) {
            guiNode.attachChild(captionBox);
        }
    }

    private void hideCaption() {
        captionBox.removeFromParent();
    }

    private Texture2D renderCaptionTexture(String speaker, String text, Color accent) {
        int w = 880;
        int h = 144;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(12, 14, 18, 226));
        g.fillRoundRect(4, 4, w - 8, h - 8, 22, 22);
        g.setColor(accent);
        g.setStroke(new BasicStroke(4f));
        g.drawRoundRect(4, 4, w - 8, h - 8, 22, 22);

        g.setFont(new Font("SansSerif", Font.BOLD, 23));
        g.setColor(accent);
        g.drawString(speaker, 30, 42);

        // Auto-fit crisp dialogue typography so text is always readable and never clipped
        int fontSize = 36;
        Font bodyFont = new Font("SansSerif", Font.BOLD, fontSize);
        g.setFont(bodyFont);
        FontMetrics fm = g.getFontMetrics();
        while (fm.stringWidth(text) > w - 60 && fontSize > 22) {
            fontSize -= 2;
            bodyFont = new Font("SansSerif", Font.BOLD, fontSize);
            g.setFont(bodyFont);
            fm = g.getFontMetrics();
        }
        g.setColor(Color.WHITE);
        g.drawString(text, 30, 98);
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
