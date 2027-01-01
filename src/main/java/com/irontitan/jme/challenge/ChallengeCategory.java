package com.irontitan.jme.challenge;

/**
 * High-level categories for Phase 5 Fitness Challenges.
 */
public enum ChallengeCategory {
    STRENGTH("Strength Challenge"),
    ENDURANCE("Endurance Challenge"),
    REPETITION("Repetition Challenge");

    private final String label;

    ChallengeCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
