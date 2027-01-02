package com.irontitan.jme.exercise;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.boxing.BoxingMove;
import com.irontitan.jme.boxing.BoxingPoseEngine;
import com.irontitan.jme.boxing.BoxingPoseEngine.HitReactionKind;
import com.irontitan.jme.character.CharacterAnimationController;
import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Phase 4 Upgraded Realistic Heavy Punching Bag Controller:
 * - Authentic orthodox boxing stance with live footwork stepping & circling around the bag
 * - Full player-controlled strike arsenal: Jab, Cross, Left Hook, Right Hook, Uppercut, Defensive Block
 * - Combo buffering & real boxing combination detection (Double Jab, Jab-Cross, Jab-Cross-Hook,
 *   Jab-Cross-Uppercut, Hook-Cross) plus seamless automatic rhythmic drill fallback when idle
 * - Analytical 2-bone IK driving the striking glove cleanly onto the live swinging leather bag surface
 * - Timed impact markers firing 3-axis damped pendulum bag physics + synchronized leather/chain audio
 *   strictly at the actual fist-to-bag contact frame (never prematurely on punch startup)
 */
public class HeavyBagController implements ExerciseController {

    private static final float BAG_PIVOT_Y = 2.18f;
    private static final float BAG_PIVOT_LOCAL_Z = 0.05f;
    private static final float BAG_BODY_OFFSET_Y = -0.82f; // Bag world center Y = 1.36m
    private static final float BAG_RADIUS = 0.21f;
    private static final float DEFAULT_STAND_DIST = 0.80f;
    private static final float MIN_STAND_DIST = 0.72f;
    private static final float MAX_STAND_DIST = 0.94f;
    private static final float MAX_ORBIT_ANGLE = 0.65f;

    private final AssetManager assetManager;
    private final Vector3f stationPos = new Vector3f();
    private final Vector3f bagPivotWorld = new Vector3f();
    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f stancePoint = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();

    private Node bagPivot;
    private float bagAngleX = 0f;
    private float bagAngleY = 0f;
    private float bagAngleZ = 0f;
    private float bagVelX = 0f;
    private float bagVelY = 0f;
    private float bagVelZ = 0f;
    private final Quaternion bagRot = new Quaternion();

    // Footwork & boxing state
    private float footOrbitAngle = 0f;
    private float footDist = DEFAULT_STAND_DIST;
    private float footInputFwd = 0f;
    private float footInputStrafe = 0f;
    private boolean blockHeld = false;
    private float rhythmTime = 0f;
    private float manualIdleTimer = 0f;
    private boolean manualModeEngaged = false;

    // Active strike, queued combo follow-up & combo recognition
    private BoxingMove activeMove = null;
    private BoxingMove queuedMove = null;
    private float moveTimer = 0f;
    private boolean impactFiredThisMove = false;
    private float cooldownTimer = 0f;
    private int autoDrillIndex = 0;
    private final BoxingMove[] autoDrillSequence = {
            BoxingMove.JAB, BoxingMove.CROSS, BoxingMove.LEFT_HOOK, BoxingMove.UPPERCUT
    };

    private final Deque<BoxingMove> recentCombo = new ArrayDeque<>(4);
    private float comboDecayTimer = 0f;
    private String lastComboLabel = "Orthodox Guard — Press [J/K/U/4/5] to Strike";
    private int totalLandedStrikes = 0;
    private float lastImpactPower = 0f;
    private boolean verifyFreezeStrike = false;

    // Reusable scratch vectors
    private final Vector3f livePos = new Vector3f();
    private final Vector3f bagCenterWorld = new Vector3f();
    private final Vector3f impactWorld = new Vector3f();
    private final Vector3f impactChar = new Vector3f();

    public HeavyBagController(AssetManager assetManager) {
        this.assetManager = assetManager;
    }

    @Override
    public ExerciseType getType() {
        return ExerciseType.BOXING_BAG;
    }

    @Override
    public void begin(Node stationNode, Vector3f sPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.stationPos.set(sPos);
        this.bagPivotWorld.set(sPos.x, BAG_PIVOT_Y, sPos.z + BAG_PIVOT_LOCAL_Z);
        this.approachPoint.set(sPos.x, 0f, sPos.z + 1.12f);
        this.stancePoint.set(sPos.x, 0f, sPos.z + BAG_PIVOT_LOCAL_Z + DEFAULT_STAND_DIST);
        this.exitPoint.set(sPos.x, 0f, sPos.z + 1.28f);

        Spatial pivot = stationNode != null ? stationNode.getChild("BagPivot") : null;
        this.bagPivot = (pivot instanceof Node n) ? n : null;
        this.bagAngleX = 0f;
        this.bagAngleY = 0f;
        this.bagAngleZ = 0f;
        this.bagVelX = 0f;
        this.bagVelY = 0f;
        this.bagVelZ = 0f;

        this.footOrbitAngle = 0f;
        this.footDist = DEFAULT_STAND_DIST;
        this.footInputFwd = 0f;
        this.footInputStrafe = 0f;
        this.blockHeld = false;
        this.rhythmTime = 0f;
        this.manualIdleTimer = 0f;
        this.manualModeEngaged = false;
        this.activeMove = null;
        this.queuedMove = null;
        this.moveTimer = 0f;
        this.impactFiredThisMove = false;
        this.cooldownTimer = 0f;
        this.autoDrillIndex = 0;
        this.recentCombo.clear();
        this.comboDecayTimer = 0f;
        this.lastComboLabel = "Orthodox Guard — [J] Jab | [K] Cross | [U] L-Hook | [4] R-Hook | [5] Uppercut";
        this.totalLandedStrikes = 0;
        this.lastImpactPower = 0f;
        this.verifyFreezeStrike = false;

        // Equip sleek championship crimson boxing gloves cleanly on player hands for bag training!
        if (assetManager != null && model != null) {
            BoxingPoseEngine.attachSessionGloves(
                    assetManager,
                    model.getAttachmentsNode("hand_l"),
                    model.getAttachmentsNode("hand_r"),
                    new ColorRGBA(0.46f, 0.012f, 0.015f, 1f)
            );
        }
    }

    /**
     * Player-triggered strike input (reuses [J/K/U] and [1-5]) with clean combo queueing & zero overlap.
     */
    public boolean triggerPunch(BoxingMove move) {
        if (move == null || !move.isAttack()) {
            return false;
        }
        manualModeEngaged = true;
        manualIdleTimer = 0f;
        verifyFreezeStrike = false;

        if (activeMove == null && cooldownTimer <= 0f) {
            startMove(move);
            return true;
        }
        // Buffer clean combo follow-up once current strike passes 40% execution
        if (activeMove != null && (moveTimer / activeMove.getDuration()) >= 0.40f) {
            queuedMove = move;
            return true;
        }
        return false;
    }

    public void setBlockHeld(boolean held) {
        this.blockHeld = held;
        if (held) {
            manualModeEngaged = true;
            manualIdleTimer = 0f;
        }
    }

    public void setFootworkInput(float fwd, float strafe) {
        this.footInputFwd = FastMath.clamp(fwd, -1f, 1f);
        this.footInputStrafe = FastMath.clamp(strafe, -1f, 1f);
        if (Math.abs(fwd) > 0.05f || Math.abs(strafe) > 0.05f) {
            manualModeEngaged = true;
            manualIdleTimer = 0f;
        }
    }

    public BoxingMove getActiveMove() {
        return activeMove;
    }

    public boolean isBlocking() {
        return blockHeld;
    }

    public String getLastComboLabel() {
        return lastComboLabel;
    }

    public int getTotalLandedStrikes() {
        return totalLandedStrikes;
    }

    public float getLastImpactPower() {
        return lastImpactPower;
    }

    /** Forces a specific punch right at its exact impact frame for automated Phase 4 visual verification. */
    public void setVerifyStrikeSnapshot(BoxingMove move, boolean blocking, PlayerModel model) {
        this.verifyFreezeStrike = true;
        this.blockHeld = blocking;
        this.footOrbitAngle = 0f;
        this.footDist = DEFAULT_STAND_DIST;
        this.activeMove = move;
        this.queuedMove = null;
        this.impactFiredThisMove = false;
        if (move != null && move.isAttack()) {
            this.moveTimer = move.getDuration() * move.getImpactNormTime();
            // Apply clean visible bag impact kick matching this exact strike!
            this.bagAngleX = 0f;
            this.bagAngleY = 0f;
            this.bagAngleZ = 0f;
            this.bagVelX = 0f;
            this.bagVelY = 0f;
            this.bagVelZ = 0f;
            applyBagImpactImpulse(move, false);
            updateBagPhysics(0.05f);
            this.lastComboLabel = move.getDisplayName() + " — Clean Impact!";
        } else {
            this.moveTimer = 0f;
            this.bagAngleX = 0f;
            this.bagAngleY = 0f;
            this.bagAngleZ = 0f;
            this.bagVelX = 0f;
            this.bagVelY = 0f;
            this.bagVelZ = 0f;
            if (bagPivot != null) {
                bagPivot.setLocalRotation(Quaternion.IDENTITY);
            }
            this.lastComboLabel = blocking ? "High Guard Defensive Block" : "Orthodox Boxing Stance";
        }
    }

    @Override
    public void updatePose(ExerciseState state, float stateProgress, float repCycleProgress, float tpf,
                           PlayerController player, PlayerModel model, ExerciseProps props) {
        CharacterAnimationController anim = model.getAnimController();
        anim.clearManualTargets();
        rhythmTime += tpf;

        switch (state) {
            case APPROACHING -> {
                anim.setManualPoseMode(false);
                model.setRootTransform(player.getPosition(), player.getFacingYaw(), 0f);
            }
            case POSITIONING, READY -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(12.0f);
                float t = (state == ExerciseState.READY) ? 1f : smoothStep(stateProgress);
                livePos.interpolateLocal(approachPoint, stancePoint, t);
                model.setRootTransform(livePos, FastMath.PI, 0f);
                BoxingPoseEngine.applyBoxingPose(anim, t, rhythmTime, 0f, 0f, null, 0f, null, false, 0f, HitReactionKind.NONE, 0f);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(22.0f); // Fast, crisp boxing snap without sluggish arm lag!

                // 1. Live boxing footwork (smooth distance adjustment + circling arc around bag)
                if (!verifyFreezeStrike && (Math.abs(footInputFwd) > 0.05f || Math.abs(footInputStrafe) > 0.05f)) {
                    footDist = FastMath.clamp(footDist - footInputFwd * 0.65f * tpf, MIN_STAND_DIST, MAX_STAND_DIST);
                    footOrbitAngle = FastMath.clamp(footOrbitAngle + footInputStrafe * 1.15f * tpf, -MAX_ORBIT_ANGLE, MAX_ORBIT_ANGLE);
                }

                float bagBaseX = stationPos.x;
                float bagBaseZ = stationPos.z + BAG_PIVOT_LOCAL_Z;
                livePos.set(
                        bagBaseX + FastMath.sin(footOrbitAngle) * footDist,
                        0f,
                        bagBaseZ + FastMath.cos(footOrbitAngle) * footDist
                );
                float faceYaw = FastMath.PI + footOrbitAngle;
                model.setRootTransform(livePos, faceYaw, 0f);
                if (player != null) {
                    player.getPosition().set(livePos);
                    player.setFacingYaw(faceYaw);
                }

                // 2. Strike state machine, combo queue, & automatic drill fallback if idle > 3.2s
                if (!verifyFreezeStrike) {
                    updateStrikeStateMachine(tpf);
                }

                // 3. Compute exact live impact point on the swinging leather bag surface in character space!
                Vector3f targetChar = null;
                float moveNormT = 0f;
                if (activeMove != null) {
                    moveNormT = FastMath.clamp(moveTimer / activeMove.getDuration(), 0f, 1f);
                    if (activeMove.isAttack()) {
                        targetChar = computeBagImpactPointCharSpace(activeMove, model);
                    }
                }

                BoxingPoseEngine.applyBoxingPose(
                        anim, 1f, rhythmTime,
                        footInputFwd, footInputStrafe,
                        activeMove, moveNormT, targetChar,
                        blockHeld && activeMove == null, 0f,
                        HitReactionKind.NONE, 0f
                );
            }
            case COMPLETING, EXITING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(11.0f);
                float t = 1f - smoothStep(stateProgress);
                model.setRootTransform(livePos.lengthSquared() > 0.01f ? livePos : stancePoint, FastMath.PI + footOrbitAngle, 0f);
                BoxingPoseEngine.applyBoxingPose(anim, t, rhythmTime, 0f, 0f, null, 0f, null, false, 0f, HitReactionKind.NONE, 0f);
            }
            default -> {}
        }

        // Decay combo timer & power meter
        if (comboDecayTimer > 0f) {
            comboDecayTimer -= tpf;
            if (comboDecayTimer <= 0f) {
                recentCombo.clear();
            }
        }
        lastImpactPower = Math.max(0f, lastImpactPower - tpf * 1.4f);

        // Update 3-axis damped pendulum bag physics
        if (!verifyFreezeStrike) {
            updateBagPhysics(tpf);
        }
    }

    private void updateStrikeStateMachine(float dt) {
        if (cooldownTimer > 0f) {
            cooldownTimer = Math.max(0f, cooldownTimer - dt);
        }

        if (activeMove != null) {
            moveTimer += dt;
            float normT = moveTimer / activeMove.getDuration();

            // Trigger bag reaction & synchronized audio STRICTLY at the actual physical impact frame!
            if (activeMove.isAttack() && !impactFiredThisMove && normT >= activeMove.getImpactNormTime()) {
                impactFiredThisMove = true;
                applyBagImpactImpulse(activeMove, true);
                recordComboHit(activeMove);
            }

            // Smooth combo chain handoff near end of punch recovery (prevents broken overlap!)
            if (queuedMove != null && normT >= 0.84f) {
                BoxingMove next = queuedMove;
                queuedMove = null;
                startMove(next);
                return;
            }

            if (normT >= 1.0f) {
                activeMove = null;
                moveTimer = 0f;
                cooldownTimer = 0.05f;
            }
        } else if (!blockHeld) {
            manualIdleTimer += dt;
            // If player hasn't manually struck for 3.2s (or is running a Challenge), execute clean rhythmic bag drill
            float autoDelay = manualModeEngaged ? 3.2f : 0.45f;
            if (manualIdleTimer >= autoDelay && cooldownTimer <= 0f) {
                BoxingMove drillMove = autoDrillSequence[autoDrillIndex % autoDrillSequence.length];
                autoDrillIndex++;
                startMove(drillMove);
                manualIdleTimer = manualModeEngaged ? 2.65f : 0.0f;
            }
        }
    }

    private void startMove(BoxingMove move) {
        this.activeMove = move;
        this.moveTimer = 0f;
        this.impactFiredThisMove = false;
        SoundFX.playGloveWhoosh();
    }

    private void recordComboHit(BoxingMove move) {
        totalLandedStrikes++;
        lastImpactPower = FastMath.clamp(move.getBagPower() / 1.25f, 0.35f, 1.0f);
        if (recentCombo.size() >= 3) {
            recentCombo.removeFirst();
        }
        recentCombo.addLast(move);
        comboDecayTimer = 1.65f;
        lastComboLabel = identifyComboName();
    }

    private String identifyComboName() {
        BoxingMove[] seq = recentCombo.toArray(new BoxingMove[0]);
        int n = seq.length;
        if (n >= 3) {
            BoxingMove a = seq[n - 3], b = seq[n - 2], c = seq[n - 1];
            if (a == BoxingMove.JAB && b == BoxingMove.CROSS && (c == BoxingMove.LEFT_HOOK || c == BoxingMove.RIGHT_HOOK)) {
                return "COMBO: JAB -> CROSS -> HOOK!";
            }
            if (a == BoxingMove.JAB && b == BoxingMove.CROSS && c == BoxingMove.UPPERCUT) {
                return "COMBO: JAB -> CROSS -> UPPERCUT!";
            }
            if (a == BoxingMove.JAB && b == BoxingMove.JAB && c == BoxingMove.CROSS) {
                return "COMBO: DOUBLE JAB -> CROSS!";
            }
        }
        if (n >= 2) {
            BoxingMove a = seq[n - 2], b = seq[n - 1];
            if (a == BoxingMove.JAB && b == BoxingMove.JAB) {
                return "COMBO: DOUBLE JAB!";
            }
            if (a == BoxingMove.JAB && b == BoxingMove.CROSS) {
                return "COMBO: JAB -> CROSS (1-2)!";
            }
            if ((a == BoxingMove.LEFT_HOOK || a == BoxingMove.RIGHT_HOOK) && b == BoxingMove.CROSS) {
                return "COMBO: HOOK -> CROSS!";
            }
            if (a == BoxingMove.CROSS && (b == BoxingMove.LEFT_HOOK || b == BoxingMove.RIGHT_HOOK)) {
                return "COMBO: CROSS -> HOOK!";
            }
            if (a == BoxingMove.LEFT_HOOK && b == BoxingMove.RIGHT_HOOK) {
                return "COMBO: DOUBLE HOOK!";
            }
        }
        return seq[n - 1].getDisplayName().toUpperCase() + " LANDED!";
    }

    /**
     * Computes the exact live contact point on the swinging heavy bag cylinder for the active punch
     * and returns it in character space so the glove face physically meets the leather surface.
     */
    private Vector3f computeBagImpactPointCharSpace(BoxingMove move, PlayerModel model) {
        // Bag body center hangs at (0, -0.82, 0) rotated around BagPivot!
        Vector3f localBodyCenter = bagRot.mult(new Vector3f(0f, BAG_BODY_OFFSET_Y, 0f));
        bagCenterWorld.set(bagPivotWorld).addLocal(localBodyCenter);

        Vector3f toPlayer = new Vector3f(livePos.x - bagCenterWorld.x, 0f, livePos.z - bagCenterWorld.z);
        if (toPlayer.lengthSquared() < 1e-5f) {
            toPlayer.set(0f, 0f, 1f);
        } else {
            toPlayer.normalizeLocal();
        }
        // Player's local +X (left) in world space: cross(UP, forward = -toPlayer) = (toPlayer.z, 0, -toPlayer.x)
        Vector3f playerLeftWorld = new Vector3f(toPlayer.z, 0f, -toPlayer.x);

        // Place wrist target ~6.5cm back from outer leather surface so the padded glove face lands flush on the bag!
        float frontOffset = BAG_RADIUS + 0.068f;
        switch (move) {
            case JAB -> impactWorld.set(bagCenterWorld)
                    .addLocal(toPlayer.mult(frontOffset))
                    .addLocal(playerLeftWorld.mult(0.03f))
                    .addLocal(0f, 0.06f, 0f);
            case CROSS -> impactWorld.set(bagCenterWorld)
                    .addLocal(toPlayer.mult(frontOffset - 0.010f))
                    .addLocal(playerLeftWorld.mult(-0.02f))
                    .addLocal(0f, 0.04f, 0f);
            case LEFT_HOOK -> impactWorld.set(bagCenterWorld)
                    .addLocal(toPlayer.mult(BAG_RADIUS * 0.56f))
                    .addLocal(playerLeftWorld.mult(BAG_RADIUS + 0.092f))
                    .addLocal(0f, 0.04f, 0f);
            case RIGHT_HOOK -> impactWorld.set(bagCenterWorld)
                    .addLocal(toPlayer.mult(BAG_RADIUS * 0.56f))
                    .addLocal(playerLeftWorld.mult(-(BAG_RADIUS + 0.092f)))
                    .addLocal(0f, 0.04f, 0f);
            case UPPERCUT -> impactWorld.set(bagCenterWorld)
                    .addLocal(toPlayer.mult(frontOffset - 0.005f))
                    .addLocal(0f, -0.20f, 0f);
            default -> impactWorld.set(bagCenterWorld).addLocal(toPlayer.mult(frontOffset));
        }

        return model.worldToCharSpace(impactWorld, impactChar);
    }

    /**
     * Applies direction- and strength-accurate pendulum impulse to BagPivot right at impact,
     * keeping the bag anchored to its overhead swivel and avoiding exaggerated flipping.
     */
    private void applyBagImpactImpulse(BoxingMove move, boolean playAudio) {
        // Direction from player toward bag in XZ (knock bag away from the striker!)
        float dx = bagPivotWorld.x - livePos.x;
        float dz = bagPivotWorld.z - livePos.z;
        float len = FastMath.sqrt(dx * dx + dz * dz);
        float dirX = (len > 1e-4f) ? (dx / len) : 0f;
        float dirZ = (len > 1e-4f) ? (dz / len) : -1f;
        // Lateral vector (player's right = +rightX, +rightZ)
        float rightX = -dirZ;
        float rightZ = dirX;

        float fwdPush;
        float sidePush = 0f;
        float twistPush = 0f;
        switch (move) {
            case JAB -> { fwdPush = 1.95f; sidePush = -0.15f; twistPush = 0.7f; }
            case CROSS -> { fwdPush = 3.15f; sidePush = 0.20f; twistPush = -0.9f; }
            case LEFT_HOOK -> { fwdPush = 1.35f; sidePush = 2.65f; twistPush = -2.4f; }
            case RIGHT_HOOK -> { fwdPush = 1.45f; sidePush = -2.80f; twistPush = 2.5f; }
            case UPPERCUT -> { fwdPush = 2.55f; sidePush = -0.25f; twistPush = 1.1f; }
            default -> { fwdPush = 1.8f; }
        }

        // Convert world push (pushX, pushZ) into BagPivot pendulum rotations (rotX tilts -Z -> +Z, rotZ tilts +X -> -X)
        float pushX = dirX * fwdPush + rightX * sidePush;
        float pushZ = dirZ * fwdPush + rightZ * sidePush;
        bagVelX += pushZ;   // Pushing toward -Z rotates around +X negatively (swings bag away in -Z!)
        bagVelZ -= pushX;   // Pushing toward +X rotates around +Z negatively (swings bag away in +X!)
        bagVelY += twistPush;

        // Clamp max velocity so repeated rapid punches stay weighty & realistic
        bagVelX = FastMath.clamp(bagVelX, -4.6f, 4.6f);
        bagVelZ = FastMath.clamp(bagVelZ, -4.4f, 4.4f);
        bagVelY = FastMath.clamp(bagVelY, -3.5f, 3.5f);

        if (playAudio) {
            SoundFX.playBagHit(move.isHeavyStrike());
            if (move == BoxingMove.LEFT_HOOK || move == BoxingMove.RIGHT_HOOK || move == BoxingMove.CROSS) {
                SoundFX.playBagChain();
            }
        }
    }

    private void updateBagPhysics(float dt) {
        if (bagPivot == null) {
            return;
        }
        float stiffness = 22.0f;
        float damping = 3.5f;
        float accX = -stiffness * bagAngleX - damping * bagVelX;
        float accZ = -stiffness * bagAngleZ - damping * bagVelZ;
        float accY = -10.0f * bagAngleY - 4.2f * bagVelY;

        bagVelX += accX * dt;
        bagVelZ += accZ * dt;
        bagVelY += accY * dt;

        bagAngleX = FastMath.clamp(bagAngleX + bagVelX * dt, -0.44f, 0.44f);
        bagAngleZ = FastMath.clamp(bagAngleZ + bagVelZ * dt, -0.42f, 0.42f);
        bagAngleY = FastMath.clamp(bagAngleY + bagVelY * dt, -0.55f, 0.55f);

        bagRot.fromAngles(bagAngleX, bagAngleY, bagAngleZ);
        bagPivot.setLocalRotation(bagRot);
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        if (bagPivot != null) {
            bagPivot.setLocalRotation(new Quaternion());
        }
        if (model != null) {
            BoxingPoseEngine.detachSessionGloves(
                    model.getAttachmentsNode("hand_l"),
                    model.getAttachmentsNode("hand_r")
            );
            model.getAnimController().setManualPoseMode(false);
            model.setRootTransform(exitPoint, FastMath.PI, 0f);
        }
        activeMove = null;
        queuedMove = null;
        blockHeld = false;
        verifyFreezeStrike = false;
    }

    @Override
    public Vector3f getApproachPoint() {
        return approachPoint;
    }

    @Override
    public Vector3f getExitPoint() {
        return exitPoint;
    }

    @Override
    public float getApproachYaw() {
        return FastMath.PI;
    }

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
