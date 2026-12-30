package com.irontitan.equipment;

import com.irontitan.entities.Player;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.Collections;

/**
 * Recovery Juice & Protein Shake Bar where players spend earned Gym Cash
 * to heal HP, restore Energy, or buy temporary Pre-Workout Pump buffs.
 */
public class ShakeBar extends GymEquipment {

    public ShakeBar(String id, double x, double y) {
        super(id, "Protein Shake Bar", EquipmentZone.RECOVERY, x, y, 160, 68, Collections.emptyList());
    }

    @Override
    public String getInteractionPrompt(Player player) {
        return "[E] Order at Protein Shake Bar (Restore HP / Energy / Boost)";
    }

    @Override
    protected void renderEquipmentVisual(Graphics2D g2) {
        int ix = (int) x;
        int iy = (int) y;
        // Countertop
        g2.setColor(new Color(78, 52, 36));
        g2.fillRoundRect(ix, iy + 8, (int) width, 52, 10, 10);
        g2.setColor(new Color(210, 218, 226));
        g2.fillRoundRect(ix + 6, iy + 12, (int) width - 12, 16, 6, 6);

        // Blenders & tubs
        g2.setColor(new Color(62, 200, 140));
        g2.fillRoundRect(ix + 20, iy + 14, 14, 18, 4, 4);
        g2.setColor(new Color(240, 140, 50));
        g2.fillRoundRect(ix + 44, iy + 14, 14, 18, 4, 4);
        g2.setColor(new Color(220, 64, 88));
        g2.fillRoundRect(ix + 114, iy + 12, 24, 22, 4, 4);

        g2.setColor(new Color(255, 224, 110));
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        g2.drawString("SHAKES & FUEL", ix + 48, iy + 48);
    }
}
