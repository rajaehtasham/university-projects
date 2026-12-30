package com.irontitan.jme.exercise;

import com.irontitan.model.MuscleGroup;

/**
 * Defines the three Phase 1 interactive exercises and their CharacterStats progression values.
 */
public enum ExerciseType {
    BENCH_PRESS("Barbell Bench Press", MuscleGroup.CHEST, MuscleGroup.ARMS, 5.5, 0.45, 0.22, 14, 2.4f),
    BARBELL_SQUAT("Barbell Back Squat", MuscleGroup.LEGS, MuscleGroup.CORE, 6.5, 0.52, 0.25, 16, 2.6f),
    DUMBBELL_BICEP_CURL("Dumbbell Bicep Curl", MuscleGroup.ARMS, MuscleGroup.SHOULDERS, 4.0, 0.38, 0.14, 11, 2.0f),
    BOXING_BAG("Heavy Bag Boxing", MuscleGroup.COMBAT, MuscleGroup.CARDIO, 5.0, 0.45, 0.25, 15, 2.8f);

    private final String displayName;
    private final MuscleGroup primaryMuscle;
    private final MuscleGroup secondaryMuscle;
    private final double energyCostPerRep;
    private final double primaryGain;
    private final double secondaryGain;
    private final int xpPerRep;
    private final float repDurationSeconds;

    ExerciseType(String displayName,
                 MuscleGroup primaryMuscle,
                 MuscleGroup secondaryMuscle,
                 double energyCostPerRep,
                 double primaryGain,
                 double secondaryGain,
                 int xpPerRep,
                 float repDurationSeconds) {
        this.displayName = displayName;
        this.primaryMuscle = primaryMuscle;
        this.secondaryMuscle = secondaryMuscle;
        this.energyCostPerRep = energyCostPerRep;
        this.primaryGain = primaryGain;
        this.secondaryGain = secondaryGain;
        this.xpPerRep = xpPerRep;
        this.repDurationSeconds = repDurationSeconds;
    }

    public String getDisplayName() {
        return displayName;
    }

    public MuscleGroup getPrimaryMuscle() {
        return primaryMuscle;
    }

    public MuscleGroup getSecondaryMuscle() {
        return secondaryMuscle;
    }

    public double getEnergyCostPerRep() {
        return energyCostPerRep;
    }

    public double getPrimaryGain() {
        return primaryGain;
    }

    public double getSecondaryGain() {
        return secondaryGain;
    }

    public int getXpPerRep() {
        return xpPerRep;
    }

    public float getRepDurationSeconds() {
        return repDurationSeconds;
    }
}
