package com.irontitan.model;

/**
 * Represents the primary muscle and skill groups trained inside the gym.
 * Training each group directly enhances related combat and athletic abilities.
 */
public enum MuscleGroup {
    CHEST("Chest", "Boosts upper-body punch power"),
    BACK("Back", "Boosts heavy strikes & grapple resilience"),
    ARMS("Arms", "Boosts jab speed & combo damage"),
    SHOULDERS("Shoulders", "Boosts guard stability & uppercuts"),
    LEGS("Legs", "Boosts movement speed & kick power"),
    CORE("Core", "Boosts max HP & knockback resistance"),
    CARDIO("Cardio", "Boosts max Energy & stamina recovery"),
    COMBAT("Combat", "Boosts critical hit chance & counter damage");

    private final String displayName;
    private final String effectDescription;

    MuscleGroup(String displayName, String effectDescription) {
        this.displayName = displayName;
        this.effectDescription = effectDescription;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getEffectDescription() {
        return effectDescription;
    }
}
