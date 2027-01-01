package com.irontitan.jme.npc;

/**
 * Centralized configurable parameters for the Phase 4 Living Open-World NPC System.
 * Allows tuning population caps, speeds, interaction radii, activity durations,
 * spawning intervals, AI LOD distances, and developer debug overlays.
 */
public final class NpcConfig {

    // Population & controlled entrance/exit spawning
    public int maxPopulation = 14;
    public int minPopulation = 10;
    public float spawnIntervalMin = 14.0f;
    public float spawnIntervalMax = 28.0f;
    public int minActivitiesBeforeLeave = 3;
    public int maxActivitiesBeforeLeave = 6;

    // Movement & navigation
    public float baseWalkSpeed = 1.38f;
    public float baseRunSpeed = 2.85f;
    public float turnSpeed = 7.5f;
    public float npcRadius = 0.40f;
    public float separationDistance = 1.05f;
    public float arrivalThreshold = 0.28f;
    public int maxPathfindsPerFrame = 2;

    // Interaction & social tuning
    public float playerInteractDistance = 2.85f;
    public float playerNoticeDistance = 5.20f;
    public float socialPairDistance = 1.45f;
    public float conversationFrequency = 0.36f; // Probability weight per decision cycle
    public float conversationDurationMin = 7.0f;
    public float conversationDurationMax = 15.0f;
    public float ambientSubtitleRange = 7.5f;
    public float ambientSubtitleCooldown = 6.5f;

    // Exercise & rest tuning
    public float exerciseSetDurationMin = 9.0f;
    public float exerciseSetDurationMax = 17.0f;
    public int exerciseSetsMin = 2;
    public int exerciseSetsMax = 3;
    public float betweenSetRestMin = 3.5f;
    public float betweenSetRestMax = 6.5f;
    public float restDurationMin = 8.0f;
    public float restDurationMax = 16.0f;
    public float phoneDurationMin = 5.0f;
    public float phoneDurationMax = 11.0f;
    public float waitEquipmentMin = 5.5f;
    public float waitEquipmentMax = 11.0f;
    public float trainerCoachDurationMin = 6.5f;
    public float trainerCoachDurationMax = 11.5f;

    // Distance-based AI optimization (LOD tiers in meters)
    public float fullAiDistance = 14.0f;
    public float midAiDistance = 24.0f;
    public float midAiTickInterval = 0.08f;
    public float farAiTickInterval = 0.20f;

    // Developer debugging (hidden during normal gameplay; toggled with F6)
    public boolean debugOverlayEnabled = false;
}
