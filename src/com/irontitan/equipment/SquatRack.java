package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Heavy Power Squat Rack for squats and overhead barbell pressing.
 */
public class SquatRack extends GymEquipment {

    public SquatRack(String id, double x, double y) {
        super(
                id,
                "Power Squat Rack",
                EquipmentZone.FREE_WEIGHTS,
                x, y, 96, 98,
                List.of(
                        new Exercise("Barbell Back Squat", MuscleGroup.LEGS, MuscleGroup.CORE,
                                11.0, 1.65, 0.70, 24, 6, 1.05,
                                Exercise.AnimationStyle.SQUAT, "Break parallel and drive through heels!"),
                        new Exercise("Front Squat", MuscleGroup.LEGS, MuscleGroup.BACK,
                                10.5, 1.55, 0.65, 23, 5, 1.15,
                                Exercise.AnimationStyle.SQUAT, "Keep elbows high and torso upright!"),
                        new Exercise("Standing Overhead Press", MuscleGroup.SHOULDERS, MuscleGroup.ARMS,
                                9.0, 1.50, 0.60, 21, 5, 1.25,
                                Exercise.AnimationStyle.SHOULDER_PRESS, "Brace core and lock out overhead!")
                )
        );
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        return y + 58;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Wood & rubber platform
        g2.setColor(new Color(128, 92, 58));
        g2.fillRoundRect(ix + 10, iy + 8, 76, 82, 8, 8);
        g2.setColor(new Color(32, 34, 40));
        g2.fillRect(ix + 2, iy + 8, 12, 82);
        g2.fillRect(ix + 82, iy + 8, 12, 82);

        // Steel cage uprights & safety bars
        g2.setColor(new Color(52, 58, 70));
        g2.fillRect(ix + 14, iy + 12, 8, 72);
        g2.fillRect(ix + 74, iy + 12, 8, 72);
        g2.setColor(new Color(224, 168, 42));
        g2.fillRect(ix + 14, iy + 10, 68, 6);
        g2.setColor(new Color(120, 128, 142));
        g2.fillRect(ix + 18, iy + 36, 4, 34);
        g2.fillRect(ix + 74, iy + 36, 4, 34);

        // Loaded barbell
        int move = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 12) : 0;
        int barY = iy + 48 - move;
        g2.setColor(new Color(220, 224, 232));
        g2.setStroke(new BasicStroke(4f));
        g2.drawLine(ix + 4, barY, ix + 92, barY);

        g2.setColor(new Color(220, 52, 52));
        g2.fillRoundRect(ix + 5, barY - 12, 8, 24, 3, 3);
        g2.fillRoundRect(ix + 83, barY - 12, 8, 24, 3, 3);
    }
}
