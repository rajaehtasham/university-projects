package com.irontitan.jme.boxing;

import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;

/**
 * Shared analytical 2-bone IK boxing animation & reaction engine driven on top of the
 * single existing CharacterAnimationController (zero competing animation controllers!).
 *
 * Implements:
 * - Authentic bladed orthodox boxing stance (staggered feet, bent knees, tucked chin, high tight guard)
 * - Rhythmic footwork shuffle responding to forward/back/lateral stepping
 * - 5 biomechanically distinct strikes (Jab, Cross, Left Hook, Right Hook, Uppercut) with exact
 *   IK contact trajectory driving the fist squarely into the bag or opponent target point
 * - High defensive guard block shell & evasive head slip weave
 * - Directional upper-body / head hit reactions (straight, left hook, right hook, uppercut, blocked)
 * - Clean attachable/removable sculpted boxing gloves for bag work & ring sparring
 */
public final class BoxingPoseEngine {

    public enum HitReactionKind {
        NONE,
        STRAIGHT_HEAD,
        HOOK_FROM_LEFT,
        HOOK_FROM_RIGHT,
        UPPERCUT_CHIN,
        BLOCKED_IMPACT
    }

    private static final String GLOVE_NODE_L = "BoxingSessionGlove_L";
    private static final String GLOVE_NODE_R = "BoxingSessionGlove_R";

    private BoxingPoseEngine() {
    }

    /**
     * Evaluates a complete full-body boxing pose (stance + footwork + active strike/defense + hit recoil)
     * in character local space (+X = Left, -X = Right, +Y = Up, +Z = Forward).
     *
     * @param anim          existing character animation controller (set to manualPoseMode by caller)
     * @param stanceBlend   0..1 entry/exit blend into boxing stance
     * @param rhythmTime    continuous clock for subtle alive guard bounce & breathing
     * @param moveFwd       normalized [-1..+1] forward/back footwork input
     * @param moveStrafe    normalized [-1..+1] left/right lateral footwork input
     * @param activeMove    current boxing move (null = active orthodox guard)
     * @param moveNormT     0..1 progress along activeMove
     * @param targetCharPos exact impact point in character space (e.g. bag surface or opponent head/chin), or null for default reach
     * @param blocking      true when holding tight defensive guard shell
     * @param slipDir       -1 (slip right) or +1 (slip left) when DODGE_SLIP is active
     * @param reactionKind  active hit reaction type
     * @param reaction01    0..1 hit reaction intensity envelope
     */
    public static void applyBoxingPose(CharacterAnimationController anim,
                                       float stanceBlend,
                                       float rhythmTime,
                                       float moveFwd,
                                       float moveStrafe,
                                       BoxingMove activeMove,
                                       float moveNormT,
                                       Vector3f targetCharPos,
                                       boolean blocking,
                                       float slipDir,
                                       HitReactionKind reactionKind,
                                       float reaction01) {
        float sb = FastMath.clamp(stanceBlend, 0f, 1f);
        float bounce = FastMath.sin(rhythmTime * 5.0f) * 0.012f * sb;
        float footSpeed = FastMath.sqrt(moveFwd * moveFwd + moveStrafe * moveStrafe);
        float stepWave = footSpeed > 0.05f ? FastMath.sin(rhythmTime * 11.5f) * Math.min(1f, footSpeed) : 0f;

        // 1. Base orthodox boxing stance (left foot leading, knees athletic, torso bladed ~26 deg right, chin tucked)
        float pelvisDrop = (0.055f + Math.max(0f, bounce) * 0.8f) * sb;
        float pelvisYaw = -0.18f * sb;
        float spine1Pitch = 0.11f * sb;
        float spine1Yaw = -0.10f * sb;
        float spine1Roll = 0f;
        float spine2Pitch = 0.08f * sb;
        float spine2Yaw = -0.16f * sb;
        float spine2Roll = 0f;
        float headPitch = 0.12f * sb;
        float headYaw = 0.34f * sb; // Look straight over lead left shoulder toward opponent/bag!
        float headRoll = -0.04f * sb;

        float clavLYaw = -0.08f * sb;
        float clavLRoll = 0.08f * sb;
        float clavRYaw = 0.06f * sb;
        float clavRRoll = -0.06f * sb;

        // Footwork leg kinematics (orthodox staggered base + crisp shuffle)
        float thighLPitch = (-0.25f + stepWave * 0.14f - moveFwd * 0.06f) * sb;
        float thighLYaw = 0.10f * sb;
        float thighLRoll = (0.12f + moveStrafe * 0.06f) * sb;
        float calfLPitch = (0.36f - stepWave * 0.08f) * sb;
        float footLPitch = -0.10f * sb;

        float thighRPitch = (0.20f - stepWave * 0.14f + moveFwd * 0.05f) * sb;
        float thighRYaw = -0.26f * sb;
        float thighRRoll = (-0.14f - moveStrafe * 0.06f) * sb;
        float calfRPitch = (0.32f + stepWave * 0.08f) * sb;
        float footRPitch = 0.06f * sb;

        // Default high tight orthodox guard hand positions in character space
        Vector3f handL = new Vector3f(0.115f, 1.43f + bounce, 0.315f);
        Vector3f handR = new Vector3f(-0.135f, 1.42f + bounce * 0.8f, 0.245f);
        Vector3f poleL = new Vector3f(0.46f, -0.82f, 0.32f);
        Vector3f poleR = new Vector3f(-0.52f, -0.82f, 0.22f);
        Vector3f fDirL = new Vector3f(-0.34f, 0.78f, 0.52f).normalizeLocal();
        Vector3f pNormL = new Vector3f(-0.82f, -0.18f, -0.54f).normalizeLocal();
        Vector3f fDirR = new Vector3f(0.32f, 0.80f, 0.50f).normalizeLocal();
        Vector3f pNormR = new Vector3f(0.82f, -0.18f, -0.54f).normalizeLocal();

        // 2. Defensive High Guard Block Shell (clamps gloves tight to brow/temples & tucks chin!)
        if (blocking && (activeMove == null || activeMove == BoxingMove.BLOCK)) {
            pelvisDrop += 0.040f * sb;
            spine1Pitch += 0.08f * sb;
            spine2Pitch += 0.09f * sb;
            spine2Yaw *= 0.45f;
            headPitch += 0.14f * sb;
            headYaw *= 0.50f;
            clavLRoll += 0.16f * sb;
            clavRRoll -= 0.16f * sb;

            handL.set(0.085f, 1.54f, 0.245f);
            handR.set(-0.085f, 1.54f, 0.245f);
            poleL.set(0.24f, -0.78f, 0.58f);
            poleR.set(-0.24f, -0.78f, 0.58f);
            fDirL.set(-0.18f, 0.94f, 0.28f).normalizeLocal();
            pNormL.set(-0.32f, -0.32f, -0.89f).normalizeLocal();
            fDirR.set(0.18f, 0.94f, 0.28f).normalizeLocal();
            pNormR.set(0.32f, -0.32f, -0.89f).normalizeLocal();
        }

        // 3. Evasive Head Slip / Weave (athletic knee dip + lateral upper-body slip off centerline)
        if (activeMove == BoxingMove.DODGE_SLIP) {
            float env = FastMath.sin(FastMath.clamp(moveNormT, 0f, 1f) * FastMath.PI);
            float dir = (slipDir >= 0f) ? 1f : -1f;
            pelvisDrop += 0.085f * env;
            spine1Pitch += 0.14f * env;
            spine1Roll -= dir * 0.18f * env;
            spine2Roll -= dir * 0.22f * env;
            spine2Yaw += dir * 0.18f * env;
            headRoll += dir * 0.12f * env;
            headYaw -= dir * 0.14f * env;
            thighLPitch -= 0.14f * env;
            calfLPitch += 0.24f * env;
            thighRPitch += 0.08f * env;
            calfRPitch += 0.22f * env;
            handL.set(0.12f + dir * 0.06f * env, 1.46f - 0.06f * env, 0.27f);
            handR.set(-0.12f + dir * 0.06f * env, 1.46f - 0.06f * env, 0.25f);
        }

        // 4. Five Biomechanically Distinct Punches (Each targeting exact impact point via analytical IK!)
        if (activeMove != null && activeMove.isAttack()) {
            float p = FastMath.clamp(moveNormT, 0f, 1f);
            float impT = activeMove.getImpactNormTime();
            // Asymmetric snap envelope: explosive acceleration to impact peak, crisp return to guard!
            float snap;
            if (p <= impT) {
                float u = p / Math.max(0.05f, impT);
                snap = smoothStep(u);
                // Fast whip burst right into impact
                snap = FastMath.pow(snap, 0.78f);
            } else {
                float u = (p - impT) / Math.max(0.05f, 1f - impT);
                snap = 1.0f - smoothStep(u);
            }

            Vector3f hitPt = (targetCharPos != null)
                    ? targetCharPos.clone()
                    : defaultTargetForMove(activeMove);

            switch (activeMove) {
                case JAB -> {
                    // Fast snapping lead straight: lead shoulder shoots forward protecting chin, rear glove glued to jaw!
                    pelvisYaw += -0.06f * snap;
                    spine1Yaw += -0.08f * snap;
                    spine2Yaw += -0.18f * snap;
                    spine2Pitch += 0.04f * snap;
                    clavLYaw += -0.24f * snap;
                    clavLRoll += 0.12f * snap;
                    headYaw += 0.18f * snap;
                    thighLPitch -= 0.08f * snap;
                    calfLPitch += 0.10f * snap;

                    handL.interpolateLocal(hitPt, snap);
                    poleL.set(0.68f, -0.72f, 0.12f);
                    // Pronated corkscrew straight fist (knuckles straight forward +Z, palm facing down)
                    fDirL.set(0f, 0.06f, 0.99f).normalizeLocal();
                    pNormL.set(-0.22f, -0.96f, 0.14f).normalizeLocal();
                    // Rear hand stays strictly high on jaw
                    handR.set(-0.125f, 1.46f, 0.24f);
                }

                case CROSS -> {
                    // Full kinetic-chain rear straight: rear foot pivots, hips & torso drive counter-clockwise, full reach!
                    pelvisYaw += 0.32f * snap;
                    spine1Yaw += 0.24f * snap;
                    spine2Yaw += 0.42f * snap;
                    spine2Pitch += 0.07f * snap;
                    clavRYaw += 0.28f * snap;
                    clavRRoll -= 0.12f * snap;
                    headYaw -= 0.34f * snap;
                    headPitch += 0.06f * snap;

                    // Rear foot pivots cleanly inward generating hip power!
                    thighRYaw += 0.42f * snap;
                    thighRPitch -= 0.16f * snap;
                    calfRPitch += 0.12f * snap;
                    footRPitch += 0.22f * snap;

                    handR.interpolateLocal(hitPt, snap);
                    poleR.set(-0.68f, -0.72f, 0.12f);
                    fDirR.set(0f, 0.06f, 0.99f).normalizeLocal();
                    pNormR.set(0.22f, -0.96f, 0.14f).normalizeLocal();
                    // Lead hand pulls tight to left cheek
                    handL.set(0.12f, 1.46f, 0.24f);
                }

                case LEFT_HOOK -> {
                    // Distinct curved horizontal power arc: quick wind-up load -> explosive clockwise torso rip!
                    float wind = (p < 0.22f) ? FastMath.sin((p / 0.22f) * FastMath.PI) : 0f;
                    pelvisYaw += 0.12f * wind - 0.30f * snap;
                    spine1Yaw += 0.10f * wind - 0.24f * snap;
                    spine2Yaw += 0.16f * wind - 0.42f * snap;
                    clavLYaw += 0.10f * wind - 0.16f * snap;
                    headYaw += 0.36f * snap;
                    thighLYaw -= 0.24f * snap; // Lead foot pivots into the hook!

                    // Curved circular trajectory around the left flank into side target!
                    Vector3f arcMid = new Vector3f(0.46f, hitPt.y, 0.24f);
                    float arcBlend = FastMath.sin(snap * FastMath.PI);
                    handL.interpolateLocal(hitPt, snap);
                    handL.x += (arcMid.x - handL.x) * arcBlend * 0.72f;
                    handL.z += (arcMid.z - handL.z) * arcBlend * 0.45f;

                    // Horizontal high elbow pole (~90-deg textbook boxing hook!)
                    poleL.set(0.92f, 0.20f, 0.34f);
                    fDirL.set(-0.88f, 0.05f, 0.46f).normalizeLocal();
                    pNormL.set(-0.44f, -0.22f, -0.87f).normalizeLocal();
                    handR.set(-0.125f, 1.47f, 0.24f);
                }

                case RIGHT_HOOK -> {
                    // Rear curved power hook sweeping around right flank into target!
                    float wind = (p < 0.22f) ? FastMath.sin((p / 0.22f) * FastMath.PI) : 0f;
                    pelvisYaw += -0.10f * wind + 0.34f * snap;
                    spine1Yaw += -0.08f * wind + 0.26f * snap;
                    spine2Yaw += -0.14f * wind + 0.44f * snap;
                    clavRYaw += -0.08f * wind + 0.18f * snap;
                    headYaw -= 0.36f * snap;
                    thighRYaw += 0.36f * snap;

                    Vector3f arcMid = new Vector3f(-0.48f, hitPt.y, 0.22f);
                    float arcBlend = FastMath.sin(snap * FastMath.PI);
                    handR.interpolateLocal(hitPt, snap);
                    handR.x += (arcMid.x - handR.x) * arcBlend * 0.72f;
                    handR.z += (arcMid.z - handR.z) * arcBlend * 0.45f;

                    poleR.set(-0.92f, 0.20f, 0.34f);
                    fDirR.set(0.88f, 0.05f, 0.46f).normalizeLocal();
                    pNormR.set(0.44f, -0.22f, -0.87f).normalizeLocal();
                    handL.set(0.125f, 1.47f, 0.24f);
                }

                case UPPERCUT -> {
                    // Explosive dip-and-drive rear uppercut: drop knees/right shoulder -> drive steeply upward!
                    float dip = (p < 0.34f) ? FastMath.sin((p / 0.34f) * FastMath.PI) : 0f;
                    pelvisDrop += 0.095f * dip - 0.030f * snap;
                    thighLPitch -= 0.14f * dip;
                    calfLPitch += 0.22f * dip;
                    thighRPitch += 0.06f * dip - 0.14f * snap;
                    calfRPitch += 0.22f * dip;
                    thighRYaw += 0.34f * snap;

                    spine1Pitch += 0.10f * dip - 0.12f * snap;
                    spine2Pitch += 0.08f * dip - 0.16f * snap;
                    spine2Roll += 0.18f * dip - 0.10f * snap;
                    spine2Yaw += -0.10f * dip + 0.34f * snap;
                    clavRYaw += 0.22f * snap;
                    headYaw -= 0.26f * snap;

                    // Scoop low during dip, then explode vertically up into lower bag/chin target!
                    Vector3f scoopPt = new Vector3f(-0.20f, 1.00f, 0.24f);
                    if (p < 0.26f) {
                        float u = smoothStep(p / 0.26f);
                        handR.interpolateLocal(scoopPt, u);
                    } else {
                        handR.set(scoopPt).interpolateLocal(hitPt, snap);
                    }
                    poleR.set(-0.34f, -0.92f, 0.18f);
                    // Palm facing UP/inward for authentic rising uppercut fist!
                    fDirR.set(0.12f, 0.88f, 0.46f).normalizeLocal();
                    pNormR.set(0.24f, 0.44f, -0.86f).normalizeLocal();
                    handL.set(0.13f, 1.48f, 0.24f);
                }

                default -> {}
            }
        }

        // 5. Realistic Directional Hit Reactions (head snap, torso recoil, never overly exaggerated)
        if (reactionKind != null && reactionKind != HitReactionKind.NONE && reaction01 > 0.005f) {
            float r = FastMath.clamp(reaction01, 0f, 1f);
            switch (reactionKind) {
                case STRAIGHT_HEAD -> {
                    headPitch -= 0.38f * r;
                    spine2Pitch -= 0.18f * r;
                    spine1Pitch -= 0.08f * r;
                    handL.z -= 0.04f * r;
                    handR.z -= 0.04f * r;
                }
                case HOOK_FROM_LEFT -> {
                    headYaw -= 0.46f * r;
                    headRoll += 0.22f * r;
                    spine2Yaw -= 0.22f * r;
                    spine2Roll += 0.10f * r;
                }
                case HOOK_FROM_RIGHT -> {
                    headYaw += 0.46f * r;
                    headRoll -= 0.22f * r;
                    spine2Yaw += 0.22f * r;
                    spine2Roll -= 0.10f * r;
                }
                case UPPERCUT_CHIN -> {
                    headPitch -= 0.48f * r;
                    spine2Pitch -= 0.22f * r;
                    pelvisDrop -= 0.025f * r;
                }
                case BLOCKED_IMPACT -> {
                    spine2Pitch -= 0.08f * r;
                    headPitch += 0.06f * r;
                    handL.z -= 0.03f * r;
                    handR.z -= 0.03f * r;
                }
                default -> {}
            }
        }

        // 6. Write full-body skeletal targets (spine/clavicles first so solveArmIK anchors exactly to live shoulders!)
        anim.setPelvisDrop(Math.max(0f, pelvisDrop));
        anim.setBoneCharEuler(BoneSlot.PELVIS, 0f, pelvisYaw, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, spine1Pitch, spine1Yaw, spine1Roll);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, spine2Pitch, spine2Yaw, spine2Roll);
        anim.setBoneCharEuler(BoneSlot.HEAD, headPitch, headYaw, headRoll);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, clavLYaw, clavLRoll);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, clavRYaw, clavRRoll);

        anim.setBoneCharEuler(BoneSlot.THIGH_L, thighLPitch, thighLYaw, thighLRoll);
        anim.setBoneCharEuler(BoneSlot.CALF_L, calfLPitch, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, footLPitch, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, thighRPitch, thighRYaw, thighRRoll);
        anim.setBoneCharEuler(BoneSlot.CALF_R, calfRPitch, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, footRPitch, 0f, 0f);

        if (sb > 0.02f) {
            anim.solveArmIK(true, handL, poleL, fDirL, pNormL, 0.0f, sb);
            anim.solveArmIK(false, handR, poleR, fDirR, pNormR, 0.0f, sb);
            anim.setGripPose(true, 0.98f * sb, 0.94f * sb);
            anim.setGripPose(false, 0.98f * sb, 0.94f * sb);
        }
    }

    private static Vector3f defaultTargetForMove(BoxingMove move) {
        return switch (move) {
            case JAB -> new Vector3f(0.04f, 1.46f, 0.64f);
            case CROSS -> new Vector3f(-0.02f, 1.46f, 0.68f);
            case LEFT_HOOK -> new Vector3f(0.02f, 1.44f, 0.56f);
            case RIGHT_HOOK -> new Vector3f(-0.02f, 1.44f, 0.56f);
            case UPPERCUT -> new Vector3f(-0.02f, 1.38f, 0.52f);
            default -> new Vector3f(0f, 1.44f, 0.40f);
        };
    }

    /**
     * Attaches sleek, properly proportioned sculpted boxing gloves to a fighter's hand_l / hand_r
     * attachment nodes for heavy bag training or ring sparring (never duplicates existing gloves).
     */
    public static void attachSessionGloves(AssetManager am, Node handL, Node handR, ColorRGBA gloveColor) {
        detachSessionGloves(handL, handR);
        if (am == null || handL == null || handR == null) {
            return;
        }
        Material leather = new Material(am, "Common/MatDefs/Light/PBRLighting.j3md");
        leather.setColor("BaseColor", gloveColor);
        leather.setFloat("Metallic", 0.04f);
        leather.setFloat("Roughness", 0.34f);
        leather.setBoolean("UseSpecularAA", true);

        Material cuff = new Material(am, "Common/MatDefs/Light/PBRLighting.j3md");
        cuff.setColor("BaseColor", new ColorRGBA(0.11f, 0.12f, 0.14f, 1f));
        cuff.setFloat("Metallic", 0.02f);
        cuff.setFloat("Roughness", 0.68f);
        cuff.setBoolean("UseSpecularAA", true);

        Material strap = new Material(am, "Common/MatDefs/Light/PBRLighting.j3md");
        strap.setColor("BaseColor", new ColorRGBA(0.92f, 0.92f, 0.94f, 1f));
        strap.setFloat("Metallic", 0.02f);
        strap.setFloat("Roughness", 0.52f);

        handL.attachChild(buildGloveNode(GLOVE_NODE_L, true, leather, cuff, strap));
        handR.attachChild(buildGloveNode(GLOVE_NODE_R, false, leather, cuff, strap));
    }

    public static void detachSessionGloves(Node handL, Node handR) {
        if (handL != null) {
            var existing = handL.getChild(GLOVE_NODE_L);
            if (existing != null) existing.removeFromParent();
        }
        if (handR != null) {
            var existing = handR.getChild(GLOVE_NODE_R);
            if (existing != null) existing.removeFromParent();
        }
    }

    private static Node buildGloveNode(String name, boolean isLeft, Material leather, Material cuff, Material strap) {
        Node glove = new Node(name);
        // Remember verified hand_l/hand_r local axes: +Y = along fingers, ±X = palm normal, +Z = thumb side!
        float palmSign = isLeft ? 1f : -1f;

        // Padded leather fist mitt centered over knuckles (y = +0.075m)
        Geometry mitt = new Geometry(name + "_Mitt", new Sphere(14, 16, 0.070f));
        mitt.setLocalScale(0.92f, 1.18f, 0.96f);
        mitt.setLocalTranslation(palmSign * 0.012f, 0.075f, 0.004f);
        mitt.setMaterial(leather);
        mitt.setShadowMode(ShadowMode.Cast);
        glove.attachChild(mitt);

        // Attached padded thumb tuck on +Z side
        Geometry thumb = new Geometry(name + "_Thumb", new Sphere(10, 12, 0.036f));
        thumb.setLocalScale(0.85f, 1.20f, 0.80f);
        thumb.setLocalTranslation(palmSign * 0.038f, 0.062f, 0.056f);
        thumb.setMaterial(leather);
        glove.attachChild(thumb);

        // Supportive wrist cuff + crisp white Velcro wrap strap at wrist (y = -0.015m)
        Geometry wristCuff = new Geometry(name + "_Cuff", new Cylinder(8, 16, 0.048f, 0.078f, true));
        wristCuff.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        wristCuff.setLocalTranslation(0f, -0.018f, 0f);
        wristCuff.setMaterial(cuff);
        wristCuff.setShadowMode(ShadowMode.Cast);
        glove.attachChild(wristCuff);

        Geometry wristStrap = new Geometry(name + "_Strap", new Cylinder(8, 16, 0.050f, 0.026f, true));
        wristStrap.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        wristStrap.setLocalTranslation(0f, -0.018f, 0f);
        wristStrap.setMaterial(strap);
        glove.attachChild(wristStrap);

        return glove;
    }

    private static float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
