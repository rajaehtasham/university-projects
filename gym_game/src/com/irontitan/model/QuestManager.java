package com.irontitan.model;

import com.irontitan.audio.SoundFX;
import com.irontitan.entities.Player;

import java.awt.Color;
import java.util.EnumSet;
import java.util.Set;

/**
 * Tracks rotating Gym Quests / Challenges that reward bonus Cash, XP, and Respect
 * as the player explores different equipment, exercises, and spars.
 */
public class QuestManager {

    public enum QuestKind {
        UPPER_REPS("Upper Body Pump", "Complete 5 Chest/Back/Arm/Shoulder reps", 5, 28, 55, 6),
        LEG_REPS("Never Skip Leg Day", "Complete 4 Squat/Deadlift/Leg Press reps", 4, 30, 60, 6),
        CARDIO_REPS("Cardio Conditioning", "Complete 5 Treadmill/Bike/Rower reps", 5, 25, 50, 5),
        BAG_DRILLS("Heavy Bag Mastery", "Complete 5 Heavy Bag drills", 5, 32, 65, 8),
        SPAR_WIN("King of the Ring", "Knock out 1 Gym Member in a fight or spar", 1, 45, 90, 14),
        VARIETY_DAY("Full-Body Explorer", "Train 3 different muscle groups", 3, 40, 80, 10);

        private final String title;
        private final String description;
        private final int target;
        private final int cashReward;
        private final int xpReward;
        private final int respectReward;

        QuestKind(String title, String description, int target, int cashReward, int xpReward, int respectReward) {
            this.title = title;
            this.description = description;
            this.target = target;
            this.cashReward = cashReward;
            this.xpReward = xpReward;
            this.respectReward = respectReward;
        }

        public String getTitle() { return title; }
        public String getDescription() { return description; }
        public int getTarget() { return target; }
    }

    private int questIndex = 0;
    private int progress = 0;
    private int questsCompleted = 0;
    private final Set<MuscleGroup> trainedGroupsInQuest = EnumSet.noneOf(MuscleGroup.class);

    public QuestKind getCurrentQuest() {
        QuestKind[] all = QuestKind.values();
        return all[questIndex % all.length];
    }

    public int getProgress() {
        return progress;
    }

    public int getQuestsCompleted() {
        return questsCompleted;
    }

    public String onRepCompleted(MuscleGroup primary, Player player) {
        QuestKind q = getCurrentQuest();
        boolean advanced = false;

        switch (q) {
            case UPPER_REPS -> {
                if (primary == MuscleGroup.CHEST || primary == MuscleGroup.BACK
                        || primary == MuscleGroup.ARMS || primary == MuscleGroup.SHOULDERS) {
                    progress++;
                    advanced = true;
                }
            }
            case LEG_REPS -> {
                if (primary == MuscleGroup.LEGS) {
                    progress++;
                    advanced = true;
                }
            }
            case CARDIO_REPS -> {
                if (primary == MuscleGroup.CARDIO) {
                    progress++;
                    advanced = true;
                }
            }
            case BAG_DRILLS -> {
                if (primary == MuscleGroup.COMBAT) {
                    progress++;
                    advanced = true;
                }
            }
            case VARIETY_DAY -> {
                if (trainedGroupsInQuest.add(primary)) {
                    progress = trainedGroupsInQuest.size();
                    advanced = true;
                }
            }
            case SPAR_WIN -> {
                // Handled by onKnockout
            }
        }

        return advanced ? checkCompletion(player) : null;
    }

    public String onKnockout(Player player) {
        if (getCurrentQuest() == QuestKind.SPAR_WIN) {
            progress++;
            return checkCompletion(player);
        }
        return null;
    }

    private String checkCompletion(Player player) {
        QuestKind q = getCurrentQuest();
        if (progress < q.getTarget()) {
            return null;
        }
        questsCompleted++;
        player.getStats().addCash(q.cashReward);
        player.getStats().addRespect(q.respectReward);
        boolean leveled = player.getStats().addXp(q.xpReward);
        SoundFX.playLevelUp();

        String msg = "QUEST COMPLETE: " + q.getTitle() + "! +$" + q.cashReward + "  +" + q.xpReward + " XP  +" + q.respectReward + " Respect";
        if (leveled) {
            msg += " (LEVEL UP!)";
        }

        questIndex = (questIndex + 1) % QuestKind.values().length;
        progress = 0;
        trainedGroupsInQuest.clear();
        return msg;
    }

    public String getHudSummary() {
        QuestKind q = getCurrentQuest();
        return q.getTitle() + " (" + progress + "/" + q.getTarget() + ")";
    }

    public Color getStatusColor() {
        return progress > 0 ? new Color(110, 238, 165) : new Color(255, 210, 82);
    }
}
