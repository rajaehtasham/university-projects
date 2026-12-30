package com.irontitan.jme;

import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterModelFactory;
import com.irontitan.jme.character.CharacterModelFactory.CharacterInstance;
import com.irontitan.jme.character.CharacterRoster;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

/**
 * Renders the playable human character using the Universal Base Character rig
 * and drives its skeletal animation state from PlayerController and player actions.
 */
public class PlayerModel {

    private final CharacterInstance instance;
    private final Quaternion rotScratch = new Quaternion();
    private boolean wasMoving = false;

    public PlayerModel(CharacterModelFactory factory) {
        this.instance = factory.createCharacter("Player", CharacterRoster.createPlayerAppearance());
    }

    public void updateVisual(PlayerController player, boolean firstPerson, float tpf) {
        Node root = instance.getRootNode();
        root.setLocalTranslation(player.getPosition());
        rotScratch.fromAngleAxis(player.getFacingYaw(), Vector3f.UNIT_Y);
        root.setLocalRotation(rotScratch);
        root.setCullHint(firstPerson ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);

        CharacterAnimationController anim = instance.getAnimController();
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
        anim.update(tpf);
    }

    public void triggerAction(AnimState state, float durationSeconds) {
        instance.getAnimController().triggerTimedAction(state, durationSeconds);
    }

    public Node getNode() {
        return instance.getRootNode();
    }
}
