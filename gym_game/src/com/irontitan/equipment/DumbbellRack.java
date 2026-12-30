package com.irontitan.equipment;

import com.irontitan.model.Exercise;
import com.irontitan.model.MuscleGroup;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Dumbbell Rack with mirror backdrop for arm and shoulder isolation/compound work.
 */
public class DumbbellRack extends GymEquipment {

    public DumbbellRack(String id, double x, double y) {
        super(
                id,
                "Dumbbell Rack",
                EquipmentZone.FREE_WEIGHTS,
                x, y, 130, 56,
                List.of(
                        new Exercise("Alternating Bicep Curls", MuscleGroup.ARMS, MuscleGroup.SHOULDERS,
                                7.5, 1.45, 0.35, 18, 4, 1.35,
                                Exercise.AnimationStyle.CURL, "Full squeeze at the top of each curl!"),
                        new Exercise("Hammer Curls", MuscleGroup.ARMS, MuscleGroup.CORE,
                                7.5, 1.40, 0.40, 18, 4, 1.35,
                                Exercise.AnimationStyle.CURL, "Neutral grip builds thick forearms!"),
                        new Exercise("Dumbbell Lateral Raises", MuscleGroup.SHOULDERS, MuscleGroup.ARMS,
                                7.0, 1.45, 0.35, 18, 4, 1.40,
                                Exercise.AnimationStyle.SHOULDER_PRESS, "Lead with elbows to shoulder height!"),
                        new Exercise("Arnold Shoulder Press", MuscleGroup.SHOULDERS, MuscleGroup.CHEST,
                                8.5, 1.50, 0.50, 20, 5, 1.22,
                                Exercise.AnimationStyle.SHOULDER_PRESS, "Rotate palms cleanly overhead!")
                )
        );
    }

    @Override
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    @Override
    public double getWorkoutSpotY() {
        return y + height + 24;
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Steel rack frame
        g2.setColor(new Color(44, 48, 58));
        g2.fillRoundRect(ix, iy, (int) width, (int) height, 8, 8);
        g2.setColor(new Color(110, 118, 134));
        g2.drawRoundRect(ix, iy, (int) width, (int) height, 8, 8);

        // Two tiers of dumbbells
        for (int row = 0; row < 2; row++) {
            int dy = iy + 12 + row * 22;
            for (int i = 0; i < 6; i++) {
                int dx = ix + 10 + i * 19;
                int plateSize = 4 + (i / 2);
                g2.setColor(new Color(185, 194, 206));
                g2.fillRect(dx + 4, dy + 4, 6, 3);
                g2.setColor(new Color(30, 32, 38));
                g2.fillRoundRect(dx, dy, 5, 10 + plateSize, 2, 2);
                g2.fillRoundRect(dx + 9, dy, 5, 10 + plateSize, 2, 2);
            }
        }
    }
}
