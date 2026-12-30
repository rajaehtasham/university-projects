package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Barbell Bench Press station supporting flat, incline, and close-grip pressing.
 */
public class BenchPress extends GymEquipment {

    public BenchPress(String id, double x, double y) {
        super(
                id,
                "Bench Press",
                EquipmentZone.FREE_WEIGHTS,
                x, y, 86, 108,
                List.of(
                        new Exercise("Flat Barbell Bench Press", MuscleGroup.CHEST, MuscleGroup.ARMS,
                                9.0, 1.45, 0.55, 20, 4, 1.15,
                                Exercise.AnimationStyle.BENCH_PRESS, "Drive bar cleanly off chest!"),
                        new Exercise("Incline Barbell Press", MuscleGroup.CHEST, MuscleGroup.SHOULDERS,
                                9.5, 1.35, 0.70, 22, 5, 1.22,
                                Exercise.AnimationStyle.BENCH_PRESS, "Focus upper chest & front delts!"),
                        new Exercise("Close-Grip Tricep Bench", MuscleGroup.ARMS, MuscleGroup.CHEST,
                                8.5, 1.40, 0.55, 19, 4, 1.28,
                                Exercise.AnimationStyle.BENCH_PRESS, "Keep elbows tucked for triceps!")
                )
        );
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
        // Rubber mat
        g2.setColor(new Color(32, 35, 42));
        g2.fillRoundRect(ix, iy, (int) width, (int) height, 10, 10);
        g2.setColor(new Color(65, 70, 82));
        g2.drawRoundRect(ix, iy, (int) width, (int) height, 10, 10);

        // Bench pad
        g2.setColor(new Color(165, 38, 44));
        g2.fillRoundRect(ix + 29, iy + 22, 28, 72, 8, 8);
        g2.setColor(new Color(210, 70, 76));
        g2.drawRoundRect(ix + 29, iy + 22, 28, 72, 8, 8);

        // Upright rack posts
        g2.setColor(new Color(145, 152, 165));
        g2.fillRect(ix + 16, iy + 24, 7, 16);
        g2.fillRect(ix + 63, iy + 24, 7, 16);

        // Barbell (lifts vertically during rep animation)
        int liftOffset = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 14) : 0;
        int barY = iy + 32 - liftOffset;
        g2.setColor(new Color(210, 216, 224));
        g2.setStroke(new BasicStroke(4f));
        g2.drawLine(ix + 4, barY, ix + 82, barY);

        // Weight plates
        g2.setColor(new Color(35, 120, 210));
        g2.fillRoundRect(ix + 6, barY - 11, 7, 22, 3, 3);
        g2.fillRoundRect(ix + 73, barY - 11, 7, 22, 3, 3);
        g2.setColor(new Color(220, 62, 62));
        g2.fillRoundRect(ix + 13, barY - 9, 5, 18, 2, 2);
        g2.fillRoundRect(ix + 68, barY - 9, 5, 18, 2, 2);
    }
}
