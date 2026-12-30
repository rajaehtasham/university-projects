package com.irontitan.model;

/**
 * Defines a specific exercise that can be performed on gym equipment.
 * Multiple exercises can belong to the same piece of equipment.
 */
public class Exercise {

    public enum AnimationStyle {
        BENCH_PRESS,
        SQUAT,
        DEADLIFT,
        CURL,
        SHOULDER_PRESS,
        LAT_PULLDOWN,
        CABLE_ROW,
        LEG_PRESS,
        CABLE_FLY,
        TRICEP_PUSHDOWN,
        PULL_UP,
        DIP,
        RUN,
        BIKE,
        ROWING,
        PUNCH_BAG,
        KICK_BAG
    }

    private final String name;
    private final MuscleGroup primaryMuscle;
    private final MuscleGroup secondaryMuscle;
    private final double energyCostPerRep;
    private final double primaryGain;
    private final double secondaryGain;
    private final int xpPerRep;
    private final int cashPerRep;
    private final double rhythmSpeed;
    private final AnimationStyle animationStyle;
    private final String formTip;

    public Exercise(
            String name,
            MuscleGroup primaryMuscle,
            MuscleGroup secondaryMuscle,
            double energyCostPerRep,
            double primaryGain,
            double secondaryGain,
            int xpPerRep,
            int cashPerRep,
            double rhythmSpeed,
            AnimationStyle animationStyle,
            String formTip) {
        this.name = name;
        this.primaryMuscle = primaryMuscle;
        this.secondaryMuscle = secondaryMuscle;
        this.energyCostPerRep = energyCostPerRep;
        this.primaryGain = primaryGain;
        this.secondaryGain = secondaryGain;
        this.xpPerRep = xpPerRep;
        this.cashPerRep = cashPerRep;
        this.rhythmSpeed = rhythmSpeed;
        this.animationStyle = animationStyle;
        this.formTip = formTip;
    }

    public String getName() {
        return name;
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

    public int getCashPerRep() {
        return cashPerRep;
    }

    public double getRhythmSpeed() {
        return rhythmSpeed;
    }

    public AnimationStyle getAnimationStyle() {
        return animationStyle;
    }

    public String getFormTip() {
        return formTip;
    }
}
