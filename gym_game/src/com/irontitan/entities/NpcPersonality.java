package com.irontitan.entities;

import com.irontitan.equipment.EquipmentZone;

import java.awt.Color;

/**
 * Defines behavioral traits, zone preferences, and dialogue temperament for AI gym members.
 */
public enum NpcPersonality {
    POWERLIFTER("Powerlifter", EquipmentZone.FREE_WEIGHTS, new Color(210, 68, 68), 0.35),
    GYM_BRO("Bench Bro", EquipmentZone.FREE_WEIGHTS, new Color(64, 146, 224), 0.45),
    CARDIO_PRO("Cardio Athlete", EquipmentZone.CARDIO, new Color(56, 194, 152), 0.15),
    BOXER("Sparring Boxer", EquipmentZone.COMBAT, new Color(235, 136, 42), 0.65),
    CROSSFITTER("All-Rounder", EquipmentZone.MACHINES, new Color(172, 92, 220), 0.30),
    RIVAL("Gym Rival", EquipmentZone.COMBAT, new Color(225, 48, 86), 0.85),
    FRIENDLY("Helpful Regular", EquipmentZone.MACHINES, new Color(92, 188, 92), 0.10),
    SECURITY("Gym Bouncer", EquipmentZone.RECOVERY, new Color(34, 38, 48), 0.95);

    private final String roleLabel;
    private final EquipmentZone preferredZone;
    private final Color shirtColor;
    private final double aggression; // likelihood to fight back immediately or accept challenge

    NpcPersonality(String roleLabel, EquipmentZone preferredZone, Color shirtColor, double aggression) {
        this.roleLabel = roleLabel;
        this.preferredZone = preferredZone;
        this.shirtColor = shirtColor;
        this.aggression = aggression;
    }

    public String getRoleLabel() {
        return roleLabel;
    }

    public EquipmentZone getPreferredZone() {
        return preferredZone;
    }

    public Color getShirtColor() {
        return shirtColor;
    }

    public double getAggression() {
        return aggression;
    }
}
