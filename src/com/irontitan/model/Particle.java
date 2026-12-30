package com.irontitan.model;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Lightweight 2D particle for sweat drops, chalk clouds, punch sparks, and KO stars.
 */
public class Particle {

    private double x;
    private double y;
    private double vx;
    private double vy;
    private final double size;
    private final Color color;
    private double life;
    private final double maxLife;
    private final boolean gravity;

    public Particle(double x, double y, double vx, double vy, double size, Color color, double life, boolean gravity) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.size = size;
        this.color = color;
        this.life = life;
        this.maxLife = life;
        this.gravity = gravity;
    }

    public void update(double dt) {
        x += vx * dt;
        y += vy * dt;
        if (gravity) {
            vy += 180.0 * dt;
        } else {
            vx *= 0.94;
            vy *= 0.94;
        }
        life -= dt;
    }

    public boolean isAlive() {
        return life > 0;
    }

    public void render(Graphics2D g2) {
        float alpha = (float) Math.max(0.0, Math.min(1.0, life / maxLife));
        g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (alpha * 230)));
        double r = size * (0.5 + 0.5 * alpha);
        g2.fillOval((int) (x - r / 2), (int) (y - r / 2), (int) Math.max(2, r), (int) Math.max(2, r));
    }
}
