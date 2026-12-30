package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Motorized Treadmill with animated belt track for jogging and HIIT sprints.
 */
public class Treadmill extends GymEquipment {

    private double beltScroll = 0.0;

    public Treadmill(String id, double x, double y) {
        super(
                id,
                "Pro Treadmill",
                EquipmentZone.CARDIO,
                x, y, 66, 108,
                List.of(
                        new Exercise("Steady Endurance Run", MuscleGroup.CARDIO, MuscleGroup.LEGS,
                                7.5, 1.55, 0.45, 19, 4, 1.45,
                                Exercise.AnimationStyle.RUN, "Keep rhythmic breathing and stride!"),
                        new Exercise("HIIT Sprint Intervals", MuscleGroup.CARDIO, MuscleGroup.CORE,
                                10.0, 1.75, 0.60, 24, 6, 1.75,
                                Exercise.AnimationStyle.RUN, "Explosive knee drive at full speed!")
                )
        );
    }

    @Override
    public void update(double dt) {
        super.update(dt);
        if (isOccupied()) {
            beltScroll = (beltScroll + dt * 65.0) % 16.0;
        }
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        return y + 66;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Deck frame
        g2.setColor(new Color(40, 46, 56));
        g2.fillRoundRect(ix + 6, iy + 8, 54, 92, 10, 10);

        // Moving rubber belt
        g2.setColor(new Color(22, 24, 28));
        g2.fillRect(ix + 13, iy + 26, 40, 68);
        g2.setColor(new Color(62, 68, 78));
        for (int s = (int) beltScroll; s < 64; s += 16) {
            g2.fillRect(ix + 15, iy + 28 + s, 36, 3);
        }

        // Console & handles
        g2.setColor(new Color(28, 32, 42));
        g2.fillRoundRect(ix + 8, iy + 6, 50, 22, 6, 6);
        g2.setColor(isOccupied() ? new Color(64, 225, 168) : new Color(48, 120, 110));
        g2.fillRect(ix + 16, iy + 10, 34, 12);
    }
}
