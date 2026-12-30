package com.irontitan.equipment;

import com.irontitan.entities.Player;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.Collections;

/**
 * Locker & Physique Mirror station to inspect full muscle breakdown, customize shirt color, and save/load.
 */
public class PhysiqueMirror extends GymEquipment {

    public PhysiqueMirror(String id, double x, double y) {
        super(id, "Physique Mirror & Locker", EquipmentZone.RECOVERY, x, y, 120, 56, Collections.emptyList());
    }

    @Override
    public String getInteractionPrompt(Player player) {
        return "[E] Inspect Physique Stats, Outfit & Save Progress";
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Locker bank
        g2.setColor(new Color(52, 62, 78));
        g2.fillRoundRect(ix, iy + 6, (int) width, 44, 8, 8);
        // Illuminated mirror glass
        g2.setColor(new Color(138, 210, 242));
        g2.fillRoundRect(ix + 18, iy + 10, 84, 26, 6, 6);
        g2.setColor(new Color(235, 250, 255, 160));
        g2.drawLine(ix + 26, iy + 14, ix + 42, iy + 32);
        g2.drawLine(ix + 38, iy + 14, ix + 54, iy + 32);

        g2.setColor(new Color(220, 228, 240));
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        g2.drawString("STATS & SAVE", ix + 24, iy + 46);
    }
}
