package com.irontitan.jme.exercise;

import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Contract for a Phase 1 interactive gym exercise controller.
 */
public interface ExerciseController {

    ExerciseType getType();

    void begin(Node stationNode, Vector3f stationPos, PlayerController player, PlayerModel model,
               ExerciseProps props, Node worldRoot);

    void updatePose(ExerciseState state, float stateProgress, float repCycleProgress, float tpf,
                    PlayerController player, PlayerModel model, ExerciseProps props);

    void cleanup(Node stationNode, ExerciseProps props, PlayerModel model);

    Vector3f getApproachPoint();

    Vector3f getExitPoint();

    float getApproachYaw();
}
