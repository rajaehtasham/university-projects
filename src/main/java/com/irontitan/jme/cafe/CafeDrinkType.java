package com.irontitan.jme.cafe;

import com.jme3.math.ColorRGBA;

/**
 * Interactive Recovery Cafe drink catalog integrated directly with CharacterStats currency ($Cash)
 * and vitals (Energy, HP, Muscle Recovery, Pre-Workout Boost).
 */
public enum CafeDrinkType {

    PROTEIN_SHAKE(
            "Protein Shake", 8, 36.0, 16.0, 0.0, 0.15,
            "40g Vanilla Whey Isolate (+36 Energy, +16 HP, +Recovery)",
            new ColorRGBA(0.92f, 0.89f, 0.82f, 1f),
            new ColorRGBA(0.16f, 0.18f, 0.22f, 1f),
            VesselShape.SHAKER
    ),
    CHOCOLATE_PROTEIN_SHAKE(
            "Chocolate Protein Shake", 9, 42.0, 20.0, 0.0, 0.22,
            "Rich Cocoa Whey Blend (+42 Energy, +20 HP, +Pump)",
            new ColorRGBA(0.36f, 0.22f, 0.14f, 1f),
            new ColorRGBA(0.84f, 0.56f, 0.24f, 1f),
            VesselShape.SHAKER
    ),
    BANANA_SHAKE(
            "Banana Shake", 7, 34.0, 18.0, 0.0, 0.10,
            "Fresh Banana & Oat Smoothie (+34 Energy, +18 HP)",
            new ColorRGBA(0.94f, 0.84f, 0.42f, 1f),
            new ColorRGBA(0.22f, 0.54f, 0.30f, 1f),
            VesselShape.SMOOTHIE_CUP
    ),
    COFFEE(
            "Coffee", 5, 28.0, 8.0, 45.0, 0.0,
            "Double Espresso Roast (+28 Energy, 45s Focus Boost)",
            new ColorRGBA(0.18f, 0.16f, 0.16f, 1f),
            new ColorRGBA(0.78f, 0.60f, 0.32f, 1f),
            VesselShape.COFFEE_CUP
    ),
    WATER_BOTTLE(
            "Water Bottle", 3, 24.0, 12.0, 0.0, 0.0,
            "Chilled Electrolyte Mineral Water (+24 Energy, +12 HP)",
            new ColorRGBA(0.24f, 0.62f, 0.88f, 0.78f),
            new ColorRGBA(0.12f, 0.14f, 0.18f, 1f),
            VesselShape.WATER_BOTTLE
    ),
    ENERGY_DRINK(
            "Energy Drink", 6, 46.0, 5.0, 60.0, 0.0,
            "Nitro Zero-Sugar Can (+46 Energy, 60s Strength Boost!)",
            new ColorRGBA(0.84f, 0.22f, 0.18f, 1f),
            new ColorRGBA(0.94f, 0.76f, 0.22f, 1f),
            VesselShape.ENERGY_CAN
    );

    public enum VesselShape {
        SHAKER,
        SMOOTHIE_CUP,
        COFFEE_CUP,
        WATER_BOTTLE,
        ENERGY_CAN
    }

    private final String displayName;
    private final int price;
    private final double energyRestore;
    private final double hpRestore;
    private final double preWorkoutSeconds;
    private final double recoveryBonus;
    private final String description;
    private final ColorRGBA primaryColor;
    private final ColorRGBA accentColor;
    private final VesselShape vesselShape;

    CafeDrinkType(String displayName, int price, double energyRestore, double hpRestore,
                  double preWorkoutSeconds, double recoveryBonus, String description,
                  ColorRGBA primaryColor, ColorRGBA accentColor, VesselShape vesselShape) {
        this.displayName = displayName;
        this.price = price;
        this.energyRestore = energyRestore;
        this.hpRestore = hpRestore;
        this.preWorkoutSeconds = preWorkoutSeconds;
        this.recoveryBonus = recoveryBonus;
        this.description = description;
        this.primaryColor = primaryColor;
        this.accentColor = accentColor;
        this.vesselShape = vesselShape;
    }

    public String getDisplayName() { return displayName; }
    public int getPrice() { return price; }
    public double getEnergyRestore() { return energyRestore; }
    public double getHpRestore() { return hpRestore; }
    public double getPreWorkoutSeconds() { return preWorkoutSeconds; }
    public double getRecoveryBonus() { return recoveryBonus; }
    public String getDescription() { return description; }
    public ColorRGBA getPrimaryColor() { return primaryColor; }
    public ColorRGBA getAccentColor() { return accentColor; }
    public VesselShape getVesselShape() { return vesselShape; }
}
