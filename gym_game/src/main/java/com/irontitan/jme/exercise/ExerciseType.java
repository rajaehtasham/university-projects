package com.irontitan.jme.exercise;

import com.irontitan.model.MuscleGroup;

/**
 * Defines the three Phase 1 interactive exercises and their CharacterStats progression values.
 */
public enum ExerciseType {
    BENCH_PRESS("Barbell Bench Press", MuscleGroup.CHEST, MuscleGroup.ARMS, 5.5, 0.45, 0.22, 14, 2.4f, false),
    BARBELL_SQUAT("Barbell Back Squat", MuscleGroup.LEGS, MuscleGroup.CORE, 6.5, 0.52, 0.25, 16, 2.6f, false),
    BARBELL_DEADLIFT("Conventional Barbell Deadlift", MuscleGroup.BACK, MuscleGroup.LEGS, 7.0, 0.58, 0.30, 18, 3.2f, false),
    DUMBBELL_BICEP_CURL("Dumbbell Bicep Curl", MuscleGroup.ARMS, MuscleGroup.SHOULDERS, 4.0, 0.38, 0.14, 11, 2.0f, false),
    BOXING_BAG("Heavy Bag Boxing", MuscleGroup.COMBAT, MuscleGroup.CARDIO, 5.0, 0.45, 0.25, 15, 2.8f, false),
    PEC_DECK("Pec Deck Chest Fly", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, 4.5, 0.46, 0.18, 13, 2.8f, false),
    SHOULDER_PRESS("Overhead Shoulder Press", MuscleGroup.SHOULDERS, MuscleGroup.ARMS, 5.0, 0.44, 0.20, 14, 2.3f, false),
    // Phase 5 Cardio Endurance Exercises
    TREADMILL_RUN("Pro Treadmill Run", MuscleGroup.CARDIO, MuscleGroup.LEGS, 2.5, 0.22, 0.10, 8, 2.0f, true),
    SPIN_CYCLING("Spin Cycle Endurance", MuscleGroup.CARDIO, MuscleGroup.LEGS, 2.4, 0.22, 0.12, 8, 2.0f, true),
    // Phase 5 Outdoor Street Workout Calisthenics
    PULL_UPS("Street Pull-Ups", MuscleGroup.BACK, MuscleGroup.ARMS, 5.0, 0.46, 0.24, 15, 2.4f, false),
    DIPS("Parallel Bar Dips", MuscleGroup.CHEST, MuscleGroup.ARMS, 4.8, 0.44, 0.24, 14, 2.2f, false),
    PUSH_UPS("Street Push-Ups", MuscleGroup.CHEST, MuscleGroup.CORE, 3.6, 0.36, 0.18, 12, 1.9f, false),
    PLANKS("Forearm Plank Hold", MuscleGroup.CORE, MuscleGroup.SHOULDERS, 2.0, 0.24, 0.10, 9, 2.0f, true),
    BODYWEIGHT_SQUATS("Bodyweight Squats", MuscleGroup.LEGS, MuscleGroup.CORE, 3.5, 0.36, 0.16, 11, 1.9f, false);

    private final String displayName;
    private final MuscleGroup primaryMuscle;
    private final MuscleGroup secondaryMuscle;
    private final double energyCostPerRep;
    private final double primaryGain;
    private final double secondaryGain;
    private final int xpPerRep;
    private final float repDurationSeconds;
    private final boolean durationBased;

    ExerciseType(String displayName,
                 MuscleGroup primaryMuscle,
                 MuscleGroup secondaryMuscle,
                 double energyCostPerRep,
                 double primaryGain,
                 double secondaryGain,
                 int xpPerRep,
                 float repDurationSeconds,
                 boolean durationBased) {
        this.displayName = displayName;
        this.primaryMuscle = primaryMuscle;
        this.secondaryMuscle = secondaryMuscle;
        this.energyCostPerRep = energyCostPerRep;
        this.primaryGain = primaryGain;
        this.secondaryGain = secondaryGain;
        this.xpPerRep = xpPerRep;
        this.repDurationSeconds = repDurationSeconds;
        this.durationBased = durationBased;
    }

    public boolean isDurationBased() {
        return durationBased;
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
