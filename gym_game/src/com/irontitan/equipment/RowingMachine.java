package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Concept-style Rowing Ergometer for full-body conditioning, back, and cardio.
 */
public class RowingMachine extends GymEquipment {

    public RowingMachine(String id, double x, double y) {
        super(
                id,
                "Rowing Ergometer",
                EquipmentZone.CARDIO,
                x, y, 64, 114,
                List.of(
                        new Exercise("2000m Endurance Row", MuscleGroup.CARDIO, MuscleGroup.BACK,
                                8.5, 1.45, 0.70, 21, 5, 1.30,
                                Exercise.AnimationStyle.ROWING, "Legs drive first, then pull to chest!"),
                        new Exercise("Power Sprint Strokes", MuscleGroup.BACK, MuscleGroup.CARDIO,
                                9.5, 1.45, 0.75, 23, 5, 1.45,
                                Exercise.AnimationStyle.ROWING, "Explosive leg & lat snap every stroke!")
                )
        );
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        int slide = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 16) : 0;
        return y + 54 + slide;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Flywheel housing
        g2.setColor(new Color(42, 48, 58));
        g2.fillOval(ix + 14, iy + 8, 36, 32);
        g2.setColor(new Color(52, 185, 155));
        g2.drawOval(ix + 18, iy + 12, 28, 24);

        // Monorail
        g2.setColor(new Color(175, 182, 195));
        g2.fillRect(ix + 28, iy + 36, 8, 70);

        // Sliding seat
        int slide = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 16) : 0;
        g2.setColor(new Color(32, 36, 44));
        g2.fillRoundRect(ix + 20, iy + 48 + slide, 24, 18, 6, 6);

        // Handle
        g2.setColor(new Color(235, 185, 48));
        g2.setStroke(new BasicStroke(3f));
        g2.drawLine(ix + 18, iy + 38 + slide, ix + 46, iy + 38 + slide);
    }
}
