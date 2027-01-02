package com.irontitan.jme;

import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.irontitan.jme.character.CharacterModelFactory;
import com.irontitan.jme.character.CharacterModelFactory.CharacterInstance;
import com.irontitan.jme.character.CharacterRoster;
import com.jme3.anim.Joint;
import com.jme3.anim.SkinningControl;
import com.jme3.material.Material;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

/**
 * Renders the playable human character using the Universal Base Character rig
 * and drives its skeletal animation state from PlayerController and exercise controllers.
 */
public class PlayerModel {

    private final CharacterInstance instance;
    private final Quaternion rotScratch = new Quaternion();
    private boolean wasMoving = false;
    private boolean shirtless = false;
    private UpperGarment activeUpperGarment;

    public PlayerModel(CharacterModelFactory factory) {
        this.instance = factory.createCharacter("Player", CharacterRoster.createPlayerAppearance());
        this.activeUpperGarment = instance.getAppearance() != null
                ? instance.getAppearance().getUpperGarment()
                : UpperGarment.TRACKSUIT_JACKET;
        // Pre-warm the shirtless body material once so shirt removal has zero mid-animation frame hitch
        instance.getOrCreateShirtlessBodyMat();
    }

    public void updateVisual(PlayerController player, boolean firstPerson, boolean exerciseControlled, float tpf) {
        Node root = instance.getRootNode();
        root.setCullHint(firstPerson ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);

        CharacterAnimationController anim = instance.getAnimController();
        if (!exerciseControlled) {
            root.setLocalTranslation(player.getPosition());
            rotScratch.fromAngleAxis(player.getFacingYaw(), Vector3f.UNIT_Y);
            root.setLocalRotation(rotScratch);

            if (!anim.isActionLocked()) {
                anim.setContinuousLocomotion(
                        player.getActualGroundSpeed(),
                        PlayerController.WALK_SPEED,
                        PlayerController.MAX_RUN_SPEED,
                        player.getWalkCycle(),
                        player.getTurnRateRadPerSec(),
                        player.getAccelTilt(),
                        player.isDashing()
                );
                if (player.isMoving()) {
                    anim.setLocomotionState(player.isSprinting() ? AnimState.SPRINTING : AnimState.WALKING);
                    wasMoving = true;
                } else if (wasMoving) {
                    wasMoving = false;
                    anim.setLocomotionState(AnimState.IDLE);
                } else if (player.isTurning()) {
                    anim.setLocomotionState(AnimState.TURNING);
                } else {
                    anim.setLocomotionState(AnimState.IDLE);
                }
            } else {
                anim.clearContinuousLocomotion();
            }
        } else {
            anim.clearContinuousLocomotion();
        }
        anim.update(tpf);
    }

    public void setRootTransform(Vector3f position, float yaw, float pitch) {
        Node root = instance.getRootNode();
        root.setLocalTranslation(position);
        rotScratch.fromAngles(pitch, yaw, 0f);
        root.setLocalRotation(rotScratch);
    }

    public void triggerAction(AnimState state, float durationSeconds) {
        instance.getAnimController().triggerTimedAction(state, durationSeconds);
    }

    public CharacterAnimationController getAnimController() {
        return instance.getAnimController();
    }

    public Node getAttachmentsNode(String jointName) {
        SkinningControl sc = instance.getSkinningControl();
        return sc != null ? sc.getAttachmentsNode(jointName) : null;
    }

    public boolean getJointWorldPosition(String jointName, Vector3f out) {
        SkinningControl sc = instance.getSkinningControl();
        if (sc == null || sc.getArmature() == null) {
            return false;
        }
        Joint joint = sc.getArmature().getJoint(jointName);
        if (joint == null) {
            return false;
        }
        // Transform joint model-space translation into world space via character root
        Vector3f modelPos = joint.getModelTransform().getTranslation();
        instance.getRootNode().getWorldTransform().transformVector(modelPos, out);
        return true;
    }

    /**
     * Converts a world-space point into the character's unscaled local animation space
     * using the root transform just set by setRootTransform (independent of frame lag).
     */
    public Vector3f worldToCharSpace(Vector3f worldPoint, Vector3f out) {
        Node root = instance.getRootNode();
        Vector3f rootPos = root.getLocalTranslation();
        Quaternion rootRot = root.getLocalRotation();
        out.set(worldPoint).subtractLocal(rootPos);
        rootRot.inverse().multLocal(out);
        if (root.getQuantity() > 0) {
            float s = root.getChild(0).getLocalScale().y;
            if (s > 1e-4f && Math.abs(s - 1.0f) > 1e-4f) {
                out.divideLocal(s);
            }
        }
        return out;
    }

    /**
     * Toggles the player's torso skin material (natural shirtless anatomy vs clothed under-lining)
     * and GPU-skinned upper garment visibility without deleting or recreating the original garment.
     */
    public void setShirtPresentation(boolean useShirtlessBodySkin, boolean upperGarmentVisible) {
        Geometry body = instance.getMainBodyGeo();
        if (body != null) {
            Material targetMat = useShirtlessBodySkin
                    ? instance.getOrCreateShirtlessBodyMat()
                    : instance.getClothedBodyMat();
            if (targetMat != null && body.getMaterial() != targetMat) {
                body.setMaterial(targetMat);
            }
        }
        Geometry upper = instance.getUpperGarmentGeo();
        if (upper != null) {
            upper.setCullHint(upperGarmentVisible ? Spatial.CullHint.Inherit : Spatial.CullHint.Always);
        }
        this.shirtless = useShirtlessBodySkin && !upperGarmentVisible;
    }

    public void restoreClothedOutfit() {
        setShirtPresentation(false, true);
    }

    public boolean isShirtless() {
        return shirtless;
    }

    public UpperGarment getActiveUpperGarment() {
        return activeUpperGarment;
    }

    /**
     * Cycles the player's upper sportswear style inside the locker room (preserving body, face, hair, colors).
     */
    public UpperGarment cycleUpperGarment() {
        UpperGarment[] styles = UpperGarment.values();
        int nextIdx = (activeUpperGarment.ordinal() + 1) % styles.length;
        UpperGarment next = styles[nextIdx];
        if (instance.replaceUpperGarment(next)) {
            activeUpperGarment = next;
            setShirtPresentation(false, true);
        }
        return activeUpperGarment;
    }

    public Geometry getUpperGarmentGeometry() {
        return instance.getUpperGarmentGeo();
    }

    public Node getGarmentHostNode() {
        return instance.getGarmentHost();
    }

    public Node getNode() {
        return instance.getRootNode();
    }
}
