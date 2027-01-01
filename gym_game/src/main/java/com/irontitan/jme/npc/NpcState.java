package com.irontitan.jme.npc;

/**
 * Independent finite-state machine states for every autonomous gym NPC.
 */
public enum NpcState {
    IDLE,
    WALKING,
    RUNNING,
    EXERCISING,
    RESTING,
    TALKING,
    USING_PHONE,
    WAITING_FOR_EQUIPMENT,
    INTERACTING_WITH_TRAINER,
    ENTERING_GYM,
    LEAVING_GYM,
    REACTING_TO_PLAYER,
    PLAYER_DIALOGUE
}
