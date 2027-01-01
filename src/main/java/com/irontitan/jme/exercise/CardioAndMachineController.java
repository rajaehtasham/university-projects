package com.irontitan.jme.exercise;

import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Interactive controller for Cardio & Selectorized Machine exercises used in free training
 * and Phase 5 Fitness Challenges:
 * - TREADMILL_RUN (mounts treadmill deck cleanly & runs smoothly)
 * - SPIN_CYCLING (mounts spin bike saddle & cycles smoothly)
 * - SHOULDER_PRESS (seats cleanly on Shoulder Press Machine or stands with dumbbells pressing overhead)
 */
public class CardioAndMachineController implements ExerciseController {

    private final ExerciseType type;
    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f activePoint = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();
    private final Vector3f rootScratch = new Vector3f();
    private float activeYaw = FastMath.PI;
    private boolean dumbbellsAttached = false;

    public CardioAndMachineController(ExerciseType type) {
        this.type = type;
    }

    @Override
    public ExerciseType getType() {
        return type;
    }

    @Override
    public void begin(Node stationNode, Vector3f stationPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        dumbbellsAttached = false;
        switch (type) {
            case TREADMILL_RUN -> {
                approachPoint.set(stationPos.x, 0f, stationPos.z + 1.48f);
                activePoint.set(stationPos.x, 0.18f, stationPos.z + 0.22f);
                exitPoint.set(stationPos.x, 0f, stationPos.z + 1.52f);
                activeYaw = FastMath.PI;
            }
            case SPIN_CYCLING -> {
                approachPoint.set(stationPos.x + 0.85f, 0f, stationPos.z + 0.25f);
                activePoint.set(stationPos.x, 0.08f, stationPos.z + 0.24f);
                exitPoint.set(stationPos.x + 0.90f, 0f, stationPos.z + 0.30f);
                activeYaw = FastMath.PI;
            }
            case SHOULDER_PRESS -> {
                approachPoint.set(stationPos.x, 0f, stationPos.z - 1.55f);
                activePoint.set(stationPos.x, 0.06f, stationPos.z - 0.42f);
                exitPoint.set(stationPos.x, 0f, stationPos.z - 1.60f);
                activeYaw = FastMath.PI;
            }
            default -> {
                approachPoint.set(stationPos.x, 0f, stationPos.z + 1.10f);
                activePoint.set(stationPos.x, 0f, stationPos.z);
                exitPoint.set(stationPos.x, 0f, stationPos.z + 1.15f);
                activeYaw = 0f;
            }
        }
    }

    @Override
    public void updatePose(ExerciseState state, float stateProgress, float repCycleProgress, float tpf,
                           PlayerController player, PlayerModel model, ExerciseProps props) {
        CharacterAnimationController anim = model.getAnimController();
        anim.setManualPoseMode(false);

        switch (state) {
            case APPROACHING -> {
                model.setRootTransform(player.getPosition(), player.getFacingYaw(), 0f);
                anim.setLocomotionState(AnimState.WALKING);
            }
            case POSITIONING -> {
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(approachPoint, activePoint, t);
                model.setRootTransform(rootScratch, activeYaw, 0f);
                anim.setLocomotionState(t < 0.5f ? AnimState.WALKING : targetAnim());
            }
            case READY, EXERCISING -> {
                model.setRootTransform(activePoint, activeYaw, 0f);
                anim.setLocomotionState(targetAnim());
                if (type == ExerciseType.SHOULDER_PRESS && !dumbbellsAttached) {
                    attachDumbbells(model, props);
                }
            }
            case COMPLETING -> {
                detachDumbbells(props);
                model.setRootTransform(activePoint, activeYaw, 0f);
                anim.setLocomotionState(AnimState.IDLE);
            }
            case EXITING -> {
                detachDumbbells(props);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(activePoint, exitPoint, t);
                model.setRootTransform(rootScratch, activeYaw, 0f);
                anim.setLocomotionState(AnimState.WALKING);
            }
            default -> {}
        }
    }

    private AnimState targetAnim() {
        return switch (type) {
            case TREADMILL_RUN -> AnimState.RUNNING;
            case SPIN_CYCLING -> AnimState.CYCLING;
            case SHOULDER_PRESS -> AnimState.SHOULDER_PRESS;
            default -> AnimState.IDLE;
        };
    }

    private void attachDumbbells(PlayerModel model, ExerciseProps props) {
        Node handL = model.getAttachmentsNode("hand_l");
        Node handR = model.getAttachmentsNode("hand_r");
        if (handL != null) {
            Node dbL = props.getLeftDumbbell();
            dbL.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
            dbL.setLocalTranslation(0f, 0.05f, 0.02f);
            handL.attachChild(dbL);
        }
        if (handR != null) {
            Node dbR = props.getRightDumbbell();
            dbR.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
            dbR.setLocalTranslation(0f, 0.05f, 0.02f);
            handR.attachChild(dbR);
        }
        dumbbellsAttached = true;
    }

    private void detachDumbbells(ExerciseProps props) {
        if (dumbbellsAttached) {
            props.getLeftDumbbell().removeFromParent();
            props.getRightDumbbell().removeFromParent();
            dumbbellsAttached = false;
        }
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        detachDumbbells(props);
        props.detachAll();
        model.getAnimController().setManualPoseMode(false);
        model.setRootTransform(exitPoint, activeYaw, 0f);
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
        return activeYaw;
    }

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
