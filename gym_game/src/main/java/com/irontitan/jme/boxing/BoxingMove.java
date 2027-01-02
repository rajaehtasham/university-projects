package com.irontitan.jme.boxing;

/**
 * Distinct boxing strikes and defensive actions shared between Heavy Bag Training
 * and Championship Ring NPC Sparring.
 */
public enum BoxingMove {

    JAB("Jab", 0.36f, 0.38f, 1.32f, 0.65f, 9f, false),
    CROSS("Cross", 0.46f, 0.42f, 1.35f, 1.05f, 15f, true),
    LEFT_HOOK("Left Hook", 0.48f, 0.44f, 1.24f, 1.10f, 16f, true),
    RIGHT_HOOK("Right Hook", 0.52f, 0.45f, 1.24f, 1.18f, 18f, true),
    UPPERCUT("Uppercut", 0.54f, 0.46f, 1.18f, 1.22f, 19f, true),
    BLOCK("Guard Block", 0.30f, 0.0f, 0.0f, 0.0f, 0f, false),
    DODGE_SLIP("Slip Dodge", 0.38f, 0.0f, 0.0f, 0.0f, 0f, false);

    private final String displayName;
    private final float duration;
    private final float impactNormTime;
    private final float effectiveRange;
    private final float bagPower;
    private final float sparringDamage;
    private final boolean heavyStrike;

    BoxingMove(String displayName,
               float duration,
               float impactNormTime,
               float effectiveRange,
               float bagPower,
               float sparringDamage,
               boolean heavyStrike) {
        this.displayName = displayName;
        this.duration = duration;
        this.impactNormTime = impactNormTime;
        this.effectiveRange = effectiveRange;
        this.bagPower = bagPower;
        this.sparringDamage = sparringDamage;
        this.heavyStrike = heavyStrike;
    }

    public String getDisplayName() {
        return displayName;
    }

    public float getDuration() {
        return duration;
    }

    /** Normalized [0..1] marker at which the fist reaches full physical impact with the bag or opponent. */
    public float getImpactNormTime() {
        return impactNormTime;
    }

    public float getEffectiveRange() {
        return effectiveRange;
    }

    public float getBagPower() {
        return bagPower;
    }

    public float getSparringDamage() {
        return sparringDamage;
    }

    public boolean isHeavyStrike() {
        return heavyStrike;
    }

    public boolean isAttack() {
        return this == JAB || this == CROSS || this == LEFT_HOOK || this == RIGHT_HOOK || this == UPPERCUT;
    }
}
