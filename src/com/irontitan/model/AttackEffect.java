package com.irontitan.model;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Visual combat and dash effect rendered in world space (punch arcs, shockwaves, dash trails).
 */
public class AttackEffect {

    public enum EffectType {
        SLASH_ARC,
        SHOCKWAVE,
        DASH_RING
    }

    private final EffectType type;
    private final double x;
    private final double y;
    private final double angle;
    private final double maxRadius;
    private final Color color;
    private double life;
    private final double maxLife;

    public AttackEffect(EffectType type, double x, double y, double angle, double maxRadius, Color color, double duration) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.angle = angle;
        this.maxRadius = maxRadius;
        this.color = color;
        this.life = duration;
        this.maxLife = duration;
    }

    public void update(double dt) {
        life -= dt;
    }

    public boolean isAlive() {
        return life > 0;
    }

    public double getX() { return x; }
    public double getY() { return y; }

    public void render(Graphics2D g2) {
        double progress = 1.0 - Math.max(0.0, life / maxLife);
        float alpha = (float) Math.max(0.0, Math.min(1.0, life / maxLife));
        Color c = new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (alpha * 220));
        g2.setColor(c);

        switch (type) {
            case SLASH_ARC -> {
                double r = maxRadius * (0.6 + 0.4 * progress);
                int deg = (int) Math.toDegrees(-angle);
                g2.setStroke(new BasicStroke((float) (6.0 * alpha + 1.5)));
                g2.drawArc((int) (x - r), (int) (y - r), (int) (r * 2), (int) (r * 2), deg - 48, 96);
            }
            case SHOCKWAVE -> {
                double r = maxRadius * progress;
                g2.setStroke(new BasicStroke((float) (7.0 * alpha + 1.5)));
                g2.drawOval((int) (x - r), (int) (y - r), (int) (r * 2), (int) (r * 2));
                g2.setColor(new Color(255, 255, 255, (int) (alpha * 130)));
                g2.drawOval((int) (x - r * 0.65), (int) (y - r * 0.65), (int) (r * 1.3), (int) (r * 1.3));
            }
            case DASH_RING -> {
                double r = maxRadius * (0.45 + 0.55 * progress);
                g2.setStroke(new BasicStroke(2.5f));
                g2.drawOval((int) (x - r), (int) (y - r * 0.6), (int) (r * 2), (int) (r * 1.2));
            }
        }
    }
}
