package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * 45-Degree Leg Press sled machine for massive quad and calf strength.
 */
public class LegPressMachine extends GymEquipment {

    public LegPressMachine(String id, double x, double y) {
        super(
                id,
                "Leg Press Machine",
                EquipmentZone.MACHINES,
                x, y, 86, 104,
                List.of(
                        new Exercise("Heavy 45° Leg Press", MuscleGroup.LEGS, MuscleGroup.CORE,
                                10.0, 1.65, 0.50, 22, 5, 1.15,
                                Exercise.AnimationStyle.LEG_PRESS, "Press sled explosively without locking knees!"),
                        new Exercise("Machine Calf Raises", MuscleGroup.LEGS, MuscleGroup.CARDIO,
                                7.0, 1.35, 0.45, 17, 4, 1.45,
                                Exercise.AnimationStyle.LEG_PRESS, "Full stretch and peak calf contraction!")
                )
        );
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        return y + 70;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        g2.setColor(new Color(42, 48, 60));
        g2.fillRoundRect(ix + 8, iy + 8, 70, 88, 10, 10);

        // Angled rails
        g2.setColor(new Color(145, 152, 168));
        g2.fillRect(ix + 18, iy + 14, 6, 62);
        g2.fillRect(ix + 62, iy + 14, 6, 62);

        // Moving sled plate
        int push = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 16) : 0;
        int sledY = iy + 26 - push;
        g2.setColor(new Color(60, 68, 82));
        g2.fillRoundRect(ix + 16, sledY, 54, 16, 4, 4);
        // Side weight plates on sled
        g2.setColor(new Color(220, 62, 62));
        g2.fillRoundRect(ix + 6, sledY + 2, 10, 14, 3, 3);
        g2.fillRoundRect(ix + 70, sledY + 2, 10, 14, 3, 3);

        // Backrest & seat
        g2.setColor(new Color(46, 134, 212));
        g2.fillRoundRect(ix + 24, iy + 58, 38, 32, 8, 8);
    }
}
