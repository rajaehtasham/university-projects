package com.irontitan.equipment;

import com.irontitan.entities.Player;

/**
 * Contract for any station, equipment, or NPC in the gym that the player can interact with.
 */
public interface Interactable {
    String getName();
    String getInteractionPrompt(Player player);
    double getCenterX();
    double getCenterY();
    double getInteractionRadius();
}
