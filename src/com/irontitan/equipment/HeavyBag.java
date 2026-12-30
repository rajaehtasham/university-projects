package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Hanging Heavy Punching Bag for boxing combinations, kickboxing, and strike power.
 */
public class HeavyBag extends GymEquipment {

    public HeavyBag(String id, double x, double y) {
        super(
                id,
                "Heavy Punching Bag",
                EquipmentZone.COMBAT,
                x, y, 64, 72,
                List.of(
                        new Exercise("Boxing Combo Drills", MuscleGroup.COMBAT, MuscleGroup.ARMS,
                                8.0, 1.55, 0.55, 20, 5, 1.48,
                                Exercise.AnimationStyle.PUNCH_BAG, "Snap jab-cross-hook cleanly!"),
                        new Exercise("Heavy Power Hooks", MuscleGroup.COMBAT, MuscleGroup.SHOULDERS,
                                9.5, 1.65, 0.60, 22, 5, 1.28,
                                Exercise.AnimationStyle.PUNCH_BAG, "Pivot hips into every hook!"),
                        new Exercise("Muay Thai Kick Drills", MuscleGroup.COMBAT, MuscleGroup.LEGS,
                                9.5, 1.55, 0.65, 22, 5, 1.32,
                                Exercise.AnimationStyle.KICK_BAG, "Whip roundhouse kicks into the bag!")
                )
        );
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        return y + height + 18;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Ceiling chain bracket
        g2.setColor(new Color(140, 148, 160));
        g2.fillOval(ix + 24, iy + 2, 16, 10);

        // Swinging bag offset
        int swing = (int) (Math.sin(animPhase * Math.PI * 2.0) * 10);
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawLine(ix + 32, iy + 8, ix + 32 + swing, iy + 22);

        // Leather heavy bag
        g2.setColor(new Color(168, 32, 38));
        g2.fillRoundRect(ix + 16 + swing, iy + 20, 32, 46, 12, 12);
        g2.setColor(new Color(224, 184, 56));
        g2.fillRect(ix + 16 + swing, iy + 30, 32, 6);
        g2.setColor(new Color(210, 62, 68));
        g2.drawRoundRect(ix + 16 + swing, iy + 20, 32, 46, 12, 12);
    }
}
