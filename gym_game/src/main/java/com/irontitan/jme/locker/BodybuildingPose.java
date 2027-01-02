package com.irontitan.jme.locker;

import com.jme3.math.FastMath;

/**
 * Complete Phase 8 16-Pose Bodybuilding Library for Mirror-Based Locker Room Posing:
 * - 5 Front Poses (Front Double Biceps, Front Lat Spread, Front Relaxed, Front Most Muscular, Ab & Thigh)
 * - 4 Side Poses (Side Chest L/R, Side Triceps L/R)
 * - 3 Back Poses (Back Double Biceps, Back Lat Spread, Back Relaxed)
 * - 4 Additional Presentation Poses (Classic Vacuum, Most Muscular Crab, Hands on Hips, Classic Bodybuilding)
 *
 * Each pose carries its category, display name, coaching cue, and ideal presentation yaw offset
 * relative to facing directly into the full-length Locker Room Posing Mirror (+Z).
 */
public enum BodybuildingPose {

    // --- FRONT POSES (1-5) ---
    FRONT_DOUBLE_BICEPS(
            1, "Front", "Front Double Biceps",
            "High symmetrical peaks, wide shoulders, tight core",
            0.0f
    ),
    FRONT_LAT_SPREAD(
            2, "Front", "Front Lat Spread",
            "Hands pressed on waist, lats flared wide, chest lifted",
            0.0f
    ),
    FRONT_RELAXED(
            3, "Front", "Front Relaxed",
            "Classic quarter-turn symmetry, flared lats & proud posture",
            0.0f
    ),
    FRONT_MOST_MUSCULAR(
            4, "Front", "Front Most Muscular",
            "Hands braced at hips driving traps, delts & pec striations forward",
            0.0f
    ),
    ABDOMINAL_AND_THIGH(
            5, "Front", "Abdominal and Thigh",
            "Hands behind head, crisp ab crunch & extended quad sweep",
            0.0f
    ),

    // --- SIDE POSES (6-9) ---
    SIDE_CHEST_LEFT(
            6, "Side", "Side Chest - Left",
            "Left profile to mirror: interlocked press, deep chest & spiked calf",
            1.28f
    ),
    SIDE_CHEST_RIGHT(
            7, "Side", "Side Chest - Right",
            "Right profile to mirror: interlocked press, deep chest & spiked calf",
            -1.28f
    ),
    SIDE_TRICEPS_LEFT(
            8, "Side", "Side Triceps - Left",
            "Left profile to mirror: behind-back lock, full horseshoe triceps",
            1.34f
    ),
    SIDE_TRICEPS_RIGHT(
            9, "Side", "Side Triceps - Right",
            "Right profile to mirror: behind-back lock, full horseshoe triceps",
            -1.34f
    ),

    // --- BACK POSES (10-12) ---
    BACK_DOUBLE_BICEPS(
            10, "Back", "Back Double Biceps",
            "Back to mirror: pinched traps, rear delts, lats & spiked calf",
            FastMath.PI
    ),
    BACK_LAT_SPREAD(
            11, "Back", "Back Lat Spread",
            "Back to mirror: maximized lat wing span & V-taper",
            FastMath.PI
    ),
    BACK_RELAXED(
            12, "Back", "Back Relaxed",
            "Back to mirror: wide rear quarter-turn, glutes & calves set",
            FastMath.PI
    ),

    // --- ADDITIONAL PRESENTATION POSES (13-16) ---
    CLASSIC_VACUUM(
            13, "Classic", "Classic Vacuum",
            "Golden-era ribcage expansion, raised arms & razor-tight waist",
            0.0f
    ),
    MOST_MUSCULAR_CRAB(
            14, "Classic", "Most Muscular - Crab",
            "Aggressive forward crab clamp bursting traps, shoulders & pecs",
            0.0f
    ),
    HANDS_ON_HIPS(
            15, "Classic", "Hands on Hips",
            "Balanced athletic poise: knuckles on iliac crest, lats & chest open",
            0.0f
    ),
    CLASSIC_BODYBUILDING_POSE(
            16, "Classic", "Classic Bodybuilding Pose",
            "Golden-era 3/4 archer victory pose: high peak curl & sweeping diagonal",
            0.42f
    );

    private final int slotNumber;
    private final String category;
    private final String displayName;
    private final String subtitle;
    private final float idealBodyYawOffset;

    BodybuildingPose(int slotNumber, String category, String displayName, String subtitle, float idealBodyYawOffset) {
        this.slotNumber = slotNumber;
        this.category = category;
        this.displayName = displayName;
        this.subtitle = subtitle;
        this.idealBodyYawOffset = idealBodyYawOffset;
    }

    public int getSlotNumber() {
        return slotNumber;
    }

    public String getCategory() {
        return category;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public float getIdealBodyYawOffset() {
        return idealBodyYawOffset;
    }

    public BodybuildingPose next() {
        BodybuildingPose[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public BodybuildingPose previous() {
        BodybuildingPose[] all = values();
        return all[(ordinal() - 1 + all.length) % all.length];
    }

    public static BodybuildingPose fromSlotNumber(int slot) {
        for (BodybuildingPose pose : values()) {
            if (pose.slotNumber == slot) {
                return pose;
            }
        }
        return null;
    }
}
