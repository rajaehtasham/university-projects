package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Lat Pulldown & Seated Row cable machine for back width and thickness.
 */
public class LatPulldownMachine extends GymEquipment {

    public LatPulldownMachine(String id, double x, double y) {
        super(
                id,
                "Lat Pulldown Station",
                EquipmentZone.MACHINES,
                x, y, 76, 96,
                List.of(
                        new Exercise("Wide-Grip Lat Pulldown", MuscleGroup.BACK, MuscleGroup.ARMS,
                                8.5, 1.50, 0.50, 20, 4, 1.25,
                                Exercise.AnimationStyle.LAT_PULLDOWN, "Pull elbows down toward your hips!"),
                        new Exercise("Seated Cable Row", MuscleGroup.BACK, MuscleGroup.SHOULDERS,
                                8.5, 1.45, 0.55, 20, 4, 1.25,
                                Exercise.AnimationStyle.CABLE_ROW, "Squeeze shoulder blades together!")
                )
        );
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        return y + 60;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Base frame
        g2.setColor(new Color(44, 52, 66));
        g2.fillRoundRect(ix + 10, iy + 6, 56, 84, 8, 8);
        // Weight stack tower
        g2.setColor(new Color(28, 32, 40));
        g2.fillRect(ix + 20, iy + 10, 36, 24);
        int stackLift = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 8) : 0;
        g2.setColor(new Color(95, 105, 120));
        for (int i = 0; i < 4; i++) {
            g2.fillRect(ix + 24, iy + 14 + i * 4 - stackLift / 2, 28, 3);
        }
        // Seat pad
        g2.setColor(new Color(46, 134, 212));
        g2.fillRoundRect(ix + 24, iy + 54, 28, 26, 6, 6);

        // Pulldown bar
        int pullOffset = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 16) : 0;
        int barY = iy + 38 + pullOffset;
        g2.setColor(new Color(200, 210, 224));
        g2.setStroke(new BasicStroke(3f));
        g2.drawLine(ix + 38, iy + 30, ix + 38, barY);
        g2.drawLine(ix + 16, barY, ix + 60, barY);
    }
}
