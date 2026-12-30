package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Olympic Deadlift Platform for deadlifts, RDLs, and heavy barbell rows.
 */
public class DeadliftPlatform extends GymEquipment {

    public DeadliftPlatform(String id, double x, double y) {
        super(
                id,
                "Deadlift Platform",
                EquipmentZone.FREE_WEIGHTS,
                x, y, 110, 84,
                List.of(
                        new Exercise("Conventional Deadlift", MuscleGroup.BACK, MuscleGroup.LEGS,
                                12.0, 1.75, 0.85, 26, 7, 1.0,
                                Exercise.AnimationStyle.DEADLIFT, "Lock lats and pull the slack out!"),
                        new Exercise("Romanian Deadlift", MuscleGroup.LEGS, MuscleGroup.BACK,
                                10.0, 1.50, 0.65, 22, 5, 1.15,
                                Exercise.AnimationStyle.DEADLIFT, "Hinge hips back with control!"),
                        new Exercise("Bent-Over Barbell Row", MuscleGroup.BACK, MuscleGroup.ARMS,
                                9.5, 1.45, 0.65, 21, 5, 1.25,
                                Exercise.AnimationStyle.CABLE_ROW, "Row bar firmly toward lower ribs!")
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
        // Platform border
        g2.setColor(new Color(28, 30, 36));
        g2.fillRoundRect(ix, iy, (int) width, (int) height, 8, 8);
        // Oak center strip
        g2.setColor(new Color(148, 108, 66));
        g2.fillRect(ix + 24, iy + 6, 62, (int) height - 12);
        g2.setColor(new Color(180, 140, 92));
        g2.drawRect(ix + 24, iy + 6, 62, (int) height - 12);

        int lift = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 14) : 0;
        int barY = iy + 38 - lift;
        g2.setColor(new Color(216, 222, 232));
        g2.setStroke(new BasicStroke(4f));
        g2.drawLine(ix + 8, barY, ix + 102, barY);

        // Bumper plates
        g2.setColor(new Color(40, 165, 92));
        g2.fillRoundRect(ix + 9, barY - 13, 8, 26, 3, 3);
        g2.fillRoundRect(ix + 93, barY - 13, 8, 26, 3, 3);
        g2.setColor(new Color(224, 184, 42));
        g2.fillRoundRect(ix + 17, barY - 11, 6, 22, 2, 2);
        g2.fillRoundRect(ix + 87, barY - 11, 6, 22, 2, 2);
    }
}
