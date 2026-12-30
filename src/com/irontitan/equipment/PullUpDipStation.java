package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Calisthenics Power Tower for Pull-Ups, Chin-Ups, Dips, and Hanging Leg Raises.
 */
public class PullUpDipStation extends GymEquipment {

    public PullUpDipStation(String id, double x, double y) {
        super(
                id,
                "Pull-Up & Dip Tower",
                EquipmentZone.MACHINES,
                x, y, 76, 84,
                List.of(
                        new Exercise("Wide Pull-Ups", MuscleGroup.BACK, MuscleGroup.ARMS,
                                8.5, 1.50, 0.60, 20, 4, 1.22,
                                Exercise.AnimationStyle.PULL_UP, "Chest to bar with controlled descent!"),
                        new Exercise("Underhand Chin-Ups", MuscleGroup.ARMS, MuscleGroup.BACK,
                                8.5, 1.45, 0.65, 20, 4, 1.25,
                                Exercise.AnimationStyle.PULL_UP, "Squeeze biceps and lats at top!"),
                        new Exercise("Weighted Chest Dips", MuscleGroup.CHEST, MuscleGroup.ARMS,
                                8.5, 1.45, 0.60, 20, 4, 1.25,
                                Exercise.AnimationStyle.DIP, "Lean slightly forward for lower chest!"),
                        new Exercise("Hanging Leg Raises", MuscleGroup.CORE, MuscleGroup.BACK,
                                7.5, 1.60, 0.35, 19, 4, 1.32,
                                Exercise.AnimationStyle.PULL_UP, "Raise legs high without swinging!")
                )
        );
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        return y + 48;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Base H-frame
        g2.setColor(new Color(40, 44, 54));
        g2.fillRoundRect(ix + 10, iy + 12, 56, 62, 8, 8);

        // Dip bars
        g2.setColor(new Color(180, 188, 200));
        g2.setStroke(new BasicStroke(4f));
        g2.drawLine(ix + 16, iy + 36, ix + 16, iy + 64);
        g2.drawLine(ix + 60, iy + 36, ix + 60, iy + 64);

        // Top pull-up bar
        g2.setColor(new Color(235, 165, 42));
        g2.fillRoundRect(ix + 6, iy + 10, 64, 7, 3, 3);
    }
}
