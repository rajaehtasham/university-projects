package com.irontitan.jme.tasks;

/**
 * Optional interactive gym jobs & trainer assistance tasks (Part E).
 * Every task requires real physical interaction (picking up, carrying, placing, wiping,
 * or demonstrating valid exercise repetitions) — never single-press instant completion.
 */
public enum GymTaskType {

    ORGANIZE_WEIGHT_PLATES(
            "Organize Misplaced Weight Plates",
            "Trainer Devon",
            "Pick up the 3 loose Olympic plates on the floor and rack them on the Weight Plate Tree.",
            3, 18, 55, 15
    ),
    RETURN_STRAY_DUMBBELLS(
            "Return Stray Dumbbells",
            "Coach Maya",
            "Pick up the 2 misplaced 15 KG dumbbells near the benches and return them to Dumbbell Rack #1.",
            2, 15, 45, 12
    ),
    BRING_DUMBBELL_TO_TRAINER(
            "Bring Dumbbell to Coach Kai",
            "Coach Kai",
            "Grab a 15 KG dumbbell from a Dumbbell Rack and carry it over to Coach Kai.",
            1, 14, 45, 14
    ),
    CLEAN_WORKOUT_BENCH(
            "Clean & Prepare Bench #2",
            "Coach Maya",
            "Grab a towel & sanitizer at the Weight Cleaning Station, then wipe down Bench Press #2.",
            1, 12, 40, 10
    ),
    DEMONSTRATE_DEADLIFT_FORM(
            "Demonstrate Deadlift Form",
            "Trainer Devon",
            "Perform 3 valid Conventional Barbell Deadlifts on the Olympic Platform to teach beginners!",
            3, 22, 65, 18
    );

    private final String title;
    private final String giverName;
    private final String summary;
    private final int requiredSteps;
    private final int rewardCash;
    private final int rewardXp;
    private final int rewardRespect;

    GymTaskType(String title, String giverName, String summary, int requiredSteps,
                int rewardCash, int rewardXp, int rewardRespect) {
        this.title = title;
        this.giverName = giverName;
        this.summary = summary;
        this.requiredSteps = requiredSteps;
        this.rewardCash = rewardCash;
        this.rewardXp = rewardXp;
        this.rewardRespect = rewardRespect;
    }

    public String getTitle() { return title; }
    public String getGiverName() { return giverName; }
    public String getSummary() { return summary; }
    public int getRequiredSteps() { return requiredSteps; }
    public int getRewardCash() { return rewardCash; }
    public int getRewardXp() { return rewardXp; }
    public int getRewardRespect() { return rewardRespect; }
}
