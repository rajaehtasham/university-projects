package com.irontitan.jme.npc;

import com.irontitan.jme.npc.GymNavGrid.NavZone;

import java.util.List;

/**
 * Behavioural personality profiles that actively drive NPC destinations, exercise cadence,
 * social initiation rates, idle/phone habits, movement speed, player reactions, and dialogue.
 */
public enum NpcPersonality {

    FRIENDLY(
            "Friendly",
            0.42f, 0.30f, 0.20f, 0.08f,
            0.78f, 1.00f, 1.00f, 1.15f,
            List.of(NavZone.CARDIO_SECTION, NavZone.RESTING_LOUNGE, NavZone.DUMBBELL_AREA, NavZone.RECEPTION, NavZone.OUTDOOR_STREET_WORKOUT)
    ),
    SERIOUS(
            "Serious",
            0.70f, 0.06f, 0.14f, 0.10f,
            0.18f, 1.12f, 0.72f, 0.65f,
            List.of(NavZone.FREE_WEIGHTS, NavZone.STRENGTH_MACHINES, NavZone.COMBAT_ZONE, NavZone.OUTDOOR_STREET_WORKOUT)
    ),
    FUNNY(
            "Funny",
            0.38f, 0.34f, 0.18f, 0.10f,
            0.70f, 0.98f, 1.05f, 1.20f,
            List.of(NavZone.DUMBBELL_AREA, NavZone.FREE_WEIGHTS, NavZone.RESTING_LOUNGE)
    ),
    SHY(
            "Shy",
            0.44f, 0.07f, 0.24f, 0.25f,
            0.15f, 0.90f, 1.25f, 0.62f,
            List.of(NavZone.CARDIO_SECTION, NavZone.RESTING_LOUNGE, NavZone.DUMBBELL_AREA)
    ),
    CONFIDENT(
            "Confident",
            0.60f, 0.22f, 0.12f, 0.06f,
            0.62f, 1.08f, 0.85f, 1.00f,
            List.of(NavZone.FREE_WEIGHTS, NavZone.STRENGTH_MACHINES, NavZone.COMBAT_ZONE, NavZone.DUMBBELL_AREA, NavZone.OUTDOOR_STREET_WORKOUT)
    ),
    SOCIAL(
            "Social",
            0.28f, 0.44f, 0.18f, 0.10f,
            0.85f, 0.96f, 1.10f, 1.35f,
            List.of(NavZone.RESTING_LOUNGE, NavZone.RECEPTION, NavZone.CARDIO_SECTION, NavZone.ENTRANCE)
    );

    private final String label;
    private final float exerciseWeight;
    private final float socialWeight;
    private final float restCafeWeight;
    private final float phoneWeight;
    private final float greetPlayerChance;
    private final float walkSpeedMultiplier;
    private final float idleDurationMultiplier;
    private final float conversationDurationMultiplier;
    private final List<NavZone> preferredZones;

    NpcPersonality(String label,
                   float exerciseWeight,
                   float socialWeight,
                   float restCafeWeight,
                   float phoneWeight,
                   float greetPlayerChance,
                   float walkSpeedMultiplier,
                   float idleDurationMultiplier,
                   float conversationDurationMultiplier,
                   List<NavZone> preferredZones) {
        this.label = label;
        this.exerciseWeight = exerciseWeight;
        this.socialWeight = socialWeight;
        this.restCafeWeight = restCafeWeight;
        this.phoneWeight = phoneWeight;
        this.greetPlayerChance = greetPlayerChance;
        this.walkSpeedMultiplier = walkSpeedMultiplier;
        this.idleDurationMultiplier = idleDurationMultiplier;
        this.conversationDurationMultiplier = conversationDurationMultiplier;
        this.preferredZones = preferredZones;
    }

    public String getLabel() {
        return label;
    }

    public float getExerciseWeight() {
        return exerciseWeight;
    }

    public float getSocialWeight() {
        return socialWeight;
    }

    public float getRestCafeWeight() {
        return restCafeWeight;
    }

    public float getPhoneWeight() {
        return phoneWeight;
    }

    public float getGreetPlayerChance() {
        return greetPlayerChance;
    }

    public float getWalkSpeedMultiplier() {
        return walkSpeedMultiplier;
    }

    public float getIdleDurationMultiplier() {
        return idleDurationMultiplier;
    }

    public float getConversationDurationMultiplier() {
        return conversationDurationMultiplier;
    }

    public List<NavZone> getPreferredZones() {
        return preferredZones;
    }
}
