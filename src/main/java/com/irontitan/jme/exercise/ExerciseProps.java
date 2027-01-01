package com.irontitan.jme.exercise;

import com.irontitan.jme.env.GymMaterialLibrary;
import com.irontitan.jme.env.WeightPlateBuilder;
import com.irontitan.jme.env.WeightPlateBuilder.PlateSpec;
import com.jme3.asset.AssetManager;
import com.jme3.scene.Node;

/**
 * Reusable high-detail PBR Olympic barbells (bench/squat & heavy competition deadlift bar)
 * and engraved commercial dumbbells attached to character hands or rear shoulders during exercises.
 */
public class ExerciseProps {

    private final Node activeBarbell;
    private final Node deadliftBarbell;
    private final Node leftDumbbell;
    private final Node rightDumbbell;

    public ExerciseProps(AssetManager assetManager) {
        this(new GymMaterialLibrary(assetManager));
    }

    public ExerciseProps(GymMaterialLibrary mats) {
        this.activeBarbell = WeightPlateBuilder.buildOlympicBarbell(
                "ActiveBarbell", 1.92f,
                new PlateSpec[]{PlateSpec.KG_25, PlateSpec.KG_20},
                mats
        );
        this.deadliftBarbell = WeightPlateBuilder.buildOlympicBarbell(
                "ActiveDeadliftBarbell", 2.15f,
                new PlateSpec[]{PlateSpec.KG_25, PlateSpec.KG_20, PlateSpec.KG_15},
                mats
        );
        this.leftDumbbell = WeightPlateBuilder.buildDetailedDumbbellX(
                "LeftDumbbell", 15, 0.064f, 0.052f, 0.145f, mats
        );
        this.rightDumbbell = WeightPlateBuilder.buildDetailedDumbbellX(
                "RightDumbbell", 15, 0.064f, 0.052f, 0.145f, mats
        );
    }

    public Node getActiveBarbell() {
        return activeBarbell;
    }

    public Node getDeadliftBarbell() {
        return deadliftBarbell;
    }

    public Node getLeftDumbbell() {
        return leftDumbbell;
    }

    public Node getRightDumbbell() {
        return rightDumbbell;
    }

    public void detachAll() {
        activeBarbell.removeFromParent();
        deadliftBarbell.removeFromParent();
        leftDumbbell.removeFromParent();
        rightDumbbell.removeFromParent();
    }
}
