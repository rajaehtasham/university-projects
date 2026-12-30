package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Dual-pulley Cable Crossover Tower supporting chest flyes, tricep pushdowns, face pulls, and cable crunches.
 */
public class CableTower extends GymEquipment {

    public CableTower(String id, double x, double y) {
        super(
                id,
                "Cable Crossover Tower",
                EquipmentZone.MACHINES,
                x, y, 128, 76,
                List.of(
                        new Exercise("Cable Chest Flyes", MuscleGroup.CHEST, MuscleGroup.CORE,
                                8.0, 1.45, 0.45, 19, 4, 1.28,
                                Exercise.AnimationStyle.CABLE_FLY, "Bring hands together with slight elbow bend!"),
                        new Exercise("Tricep Rope Pushdowns", MuscleGroup.ARMS, MuscleGroup.SHOULDERS,
                                7.5, 1.45, 0.35, 18, 4, 1.38,
                                Exercise.AnimationStyle.TRICEP_PUSHDOWN, "Pin elbows to sides and flare the rope!"),
                        new Exercise("Cable Face Pulls", MuscleGroup.SHOULDERS, MuscleGroup.BACK,
                                7.5, 1.40, 0.50, 18, 4, 1.32,
                                Exercise.AnimationStyle.CABLE_ROW, "Pull toward forehead with external rotation!"),
                        new Exercise("Kneeling Cable Crunches", MuscleGroup.CORE, MuscleGroup.BACK,
                                8.0, 1.55, 0.35, 19, 4, 1.30,
                                Exercise.AnimationStyle.CABLE_FLY, "Curl ribs down toward hips using abs!")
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

        // Top arch beam
        g2.setColor(new Color(48, 56, 70));
        g2.fillRoundRect(ix + 6, iy + 8, 116, 14, 6, 6);

        // Left & right weight towers
        g2.setColor(new Color(32, 36, 46));
        g2.fillRoundRect(ix + 4, iy + 10, 22, 56, 6, 6);
        g2.fillRoundRect(ix + 102, iy + 10, 22, 56, 6, 6);

        // Accent stripes
        g2.setColor(new Color(46, 134, 212));
        g2.fillRect(ix + 8, iy + 16, 14, 42);
        g2.fillRect(ix + 106, iy + 16, 14, 42);

        // Cables moving inward during reps
        int pull = isOccupied() ? (int) (Math.sin(animPhase * Math.PI) * 26) : 0;
        g2.setColor(new Color(200, 210, 225));
        g2.setStroke(new BasicStroke(2f));
        g2.drawLine(ix + 24, iy + 22, ix + 34 + pull, iy + 46);
        g2.drawLine(ix + 104, iy + 22, ix + 94 - pull, iy + 46);

        // Handles
        g2.setColor(new Color(240, 190, 50));
        g2.fillOval(ix + 31 + pull, iy + 43, 6, 6);
        g2.fillOval(ix + 91 - pull, iy + 43, 6, 6);
    }
}
