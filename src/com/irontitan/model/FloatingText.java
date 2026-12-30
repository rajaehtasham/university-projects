package com.irontitan.model;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

/**
 * Floating world-space text indicator for stat gains, damage numbers, and cash rewards.
 */
public class FloatingText {

    private double x;
    private double y;
    private final double vy;
    private final String text;
    private final Color color;
    private double life;
    private final double maxLife;
    private final boolean boldLarge;

    public FloatingText(double x, double y, String text, Color color, double duration, boolean boldLarge) {
        this.x = x;
        this.y = y;
        this.vy = boldLarge ? -48.0 : -34.0;
        this.text = text;
        this.color = color;
        this.life = duration;
        this.maxLife = duration;
        this.boldLarge = boldLarge;
    }

    public void update(double dt) {
        y += vy * dt;
        life -= dt;
    }

    public boolean isAlive() {
        return life > 0;
    }

    public void render(Graphics2D g2) {
        float alpha = (float) Math.max(0.0, Math.min(1.0, life / maxLife));
        Font font = new Font("SansSerif", Font.BOLD, boldLarge ? 16 : 13);
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        int w = fm.stringWidth(text);
        int drawX = (int) (x - w / 2.0);
        int drawY = (int) y;

        g2.setColor(new Color(0, 0, 0, (int) (alpha * 190)));
        g2.drawString(text, drawX + 1, drawY + 1);
        g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (alpha * 255)));
        g2.drawString(text, drawX, drawY);
    }
}
