package com.irontitan.jme.npc;

/**
 * Lightweight per-NPC individual memory recording interactions with the player.
 * Persisted per NPC identity across gym visits so returning members remember previous chats,
 * workout advice, friendly/rude exchanges, and optional Instagram encounters.
 */
public final class NpcMemory {

    public enum Attitude {
        NEUTRAL("Acquaintance"),
        FRIENDLY("Friendly"),
        ANNOYED("Annoyed");

        private final String label;

        Attitude(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum InteractionType {
        NONE,
        GREETING,
        WORKOUT_ADVICE,
        EQUIPMENT_HELP,
        TRAINING_PLAN,
        MOTIVATION,
        FRIENDLY_CHAT,
        FUNNY_BANTER,
        RUDE_REMARK,
        WORK_IN_REQUEST,
        INSTAGRAM_REJECTION
    }

    private boolean metPlayer = false;
    private boolean introducedSelf = false;
    private int timesTalked = 0;
    private InteractionType lastInteractionType = InteractionType.NONE;
    private boolean receivedAdvice = false;
    private String lastAdviceTopic = "";
    private Attitude attitude = Attitude.NEUTRAL;
    private boolean slappedPlayer = false;
    private int equipmentYieldedCount = 0;
    private float lastInteractionTime = -999f;

    public boolean hasMetPlayer() {
        return metPlayer;
    }

    public boolean hasIntroducedSelf() {
        return introducedSelf;
    }

    public int getTimesTalked() {
        return timesTalked;
    }

    public InteractionType getLastInteractionType() {
        return lastInteractionType;
    }

    public boolean hasReceivedAdvice() {
        return receivedAdvice;
    }

    public String getLastAdviceTopic() {
        return lastAdviceTopic;
    }

    public Attitude getAttitude() {
        return attitude;
    }

    public boolean hasSlappedPlayer() {
        return slappedPlayer;
    }

    public int getEquipmentYieldedCount() {
        return equipmentYieldedCount;
    }

    public float getLastInteractionTime() {
        return lastInteractionTime;
    }

    public void recordConversationStart(float gameTime) {
        this.metPlayer = true;
        this.introducedSelf = true;
        this.timesTalked++;
        this.lastInteractionTime = gameTime;
    }

    public void recordInteraction(InteractionType type, String topic, float gameTime) {
        this.lastInteractionType = type;
        this.lastInteractionTime = gameTime;
        if (type == InteractionType.WORKOUT_ADVICE || type == InteractionType.EQUIPMENT_HELP
                || type == InteractionType.TRAINING_PLAN) {
            this.receivedAdvice = true;
            this.lastAdviceTopic = topic != null ? topic : "";
            if (this.attitude == Attitude.NEUTRAL) {
                this.attitude = Attitude.FRIENDLY;
            }
        } else if (type == InteractionType.FRIENDLY_CHAT || type == InteractionType.MOTIVATION
                || type == InteractionType.FUNNY_BANTER) {
            this.attitude = Attitude.FRIENDLY;
        } else if (type == InteractionType.RUDE_REMARK) {
            this.attitude = Attitude.ANNOYED;
        } else if (type == InteractionType.INSTAGRAM_REJECTION) {
            this.slappedPlayer = true;
            this.attitude = Attitude.ANNOYED;
        }
    }

    public void recordEquipmentYield() {
        this.equipmentYieldedCount++;
        this.lastInteractionType = InteractionType.WORK_IN_REQUEST;
    }

    public String getBadgeText() {
        if (!metPlayer) {
            return "New Face";
        }
        if (slappedPlayer) {
            return "Not Impressed";
        }
        return attitude.getLabel() + " (" + timesTalked + "x)";
    }
}
