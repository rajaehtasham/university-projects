package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Spin / Stationary Bike for leg conditioning and cardio stamina.
 */
public class StationaryBike extends GymEquipment {

    private double flywheelAngle = 0.0;

    public StationaryBike(String id, double x, double y) {
        super(
                id,
                "Spin Cycle Bike",
                EquipmentZone.CARDIO,
                x, y, 62, 92,
                List.of(
                        new Exercise("Endurance Cycling", MuscleGroup.CARDIO, MuscleGroup.LEGS,
                                7.0, 1.45, 0.55, 18, 4, 1.42,
                                Exercise.AnimationStyle.BIKE, "Maintain crisp 95 RPM cadence!"),
                        new Exercise("Heavy Hill Climb", MuscleGroup.LEGS, MuscleGroup.CARDIO,
                                9.0, 1.50, 0.70, 22, 5, 1.25,
                                Exercise.AnimationStyle.BIKE, "Stand and grind heavy resistance!")
                )
        );
    }

    @Override
    public void update(double dt) {
        super.update(dt);
        if (isOccupied()) {
            flywheelAngle += dt * 10.0;
        }
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        return y + 54;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Base stabilizers
        g2.setColor(new Color(44, 50, 60));
        g2.fillRoundRect(ix + 10, iy + 14, 42, 6, 3, 3);
        g2.fillRoundRect(ix + 10, iy + 72, 42, 6, 3, 3);
        // Spine
        g2.setColor(new Color(62, 70, 84));
        g2.fillRoundRect(ix + 25, iy + 16, 12, 60, 5, 5);

        // Flywheel
        g2.setColor(new Color(205, 214, 226));
        g2.fillOval(ix + 20, iy + 18, 22, 22);
        g2.setColor(new Color(46, 195, 165));
        int sx = (int) (ix + 31 + Math.cos(flywheelAngle) * 7);
        int sy = (int) (iy + 29 + Math.sin(flywheelAngle) * 7);
        g2.drawLine(ix + 31, iy + 29, sx, sy);

        // Handlebars & seat
        g2.setColor(new Color(28, 32, 38));
        g2.setStroke(new BasicStroke(4f));
        g2.drawLine(ix + 16, iy + 26, ix + 46, iy + 26);
        g2.fillRoundRect(ix + 23, iy + 54, 16, 16, 6, 6);
    }
}
