package com.irontitan.equipment;

import java.awt.Color;

/**
 * Logical zones of the gym floor, each with distinct flooring and equipment types.
 */
public enum EquipmentZone {
    FREE_WEIGHTS("Free Weights Zone", new Color(45, 48, 56)),
    MACHINES("Cable & Machine Zone", new Color(38, 44, 54)),
    CARDIO("Cardio & Endurance Zone", new Color(34, 50, 56)),
    COMBAT("Boxing & Combat Zone", new Color(62, 34, 38)),
    RECOVERY("Recovery & Locker Lounge", new Color(44, 52, 46));

    private final String title;
    private final Color floorAccent;

    EquipmentZone(String title, Color floorAccent) {
        this.title = title;
        this.floorAccent = floorAccent;
    }

    public String getTitle() {
        return title;
    }

    public Color getFloorAccent() {
        return floorAccent;
    }
}
