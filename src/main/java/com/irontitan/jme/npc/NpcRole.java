package com.irontitan.jme.npc;

/**
 * High-level functional role of each NPC in Iron Titan Gym.
 */
public enum NpcRole {
    REGULAR_MEMBER("Gym Member"),
    TRAINER("Personal Trainer"),
    RECEPTIONIST("Receptionist"),
    CASUAL_VISITOR("Casual Visitor"),
    SECURITY("Gym Security");

    private final String label;

    NpcRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
