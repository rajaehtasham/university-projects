package com.irontitan.jme;

import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterModelFactory;
import com.irontitan.jme.character.CharacterModelFactory.CharacterInstance;
import com.irontitan.jme.character.CharacterRoster;
import com.jme3.anim.Joint;
import com.jme3.anim.SkinningControl;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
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

    public PlayerModel(CharacterModelFactory factory) {
        this.instance = factory.createCharacter("Player", CharacterRoster.createPlayerAppearance());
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
                if (player.isMoving()) {
                    anim.setLocomotionState(player.isSprinting() ? AnimState.SPRINTING : AnimState.WALKING);
                    wasMoving = true;
                } else if (wasMoving) {
                    wasMoving = false;
                    anim.triggerTimedAction(AnimState.STOP, 0.16f);
                } else if (player.isTurning()) {
                    anim.setLocomotionState(AnimState.TURNING);
                } else {
                    anim.setLocomotionState(AnimState.IDLE);
                }
            }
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

    public Node getNode() {
        return instance.getRootNode();
    }
}
