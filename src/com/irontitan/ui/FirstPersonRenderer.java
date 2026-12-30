package com.irontitan.ui;

import com.irontitan.entities.GymCharacter;
import com.irontitan.entities.GymMember;
import com.irontitan.entities.Player;
import com.irontitan.equipment.*;
import com.irontitan.model.Exercise;
import com.irontitan.world.GymWorld;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Real-time 3D First-Person Perspective (FPP) renderer for Iron Titan Gym.
 * Uses fast raycasting for gym walls/zone floors plus depth-sorted 3D projections
 * for equipment, animated gym members, and first-person arms/barbell/bag viewmodels.
 */
public class FirstPersonRenderer {

    private static final double FOV = Math.toRadians(68.0);
    private static final int NUM_RAYS = 180;

    private static class ProjectedSprite {
        final double distance;
        final Runnable drawTask;

        ProjectedSprite(double distance, Runnable drawTask) {
            this.distance = distance;
            this.drawTask = drawTask;
        }
    }

    public void render(Graphics2D g2, GymWorld world, int w, int h, double shakeX, double shakeY) {
        Player p = world.getPlayer();
        double px = p.getX();
        double py = p.getY();
        double dir = p.getFacingAngle();

        int baseHorizon = h / 2 + (int) shakeY;
        if (p.getState() == GymCharacter.CharacterState.MOVING) {
            baseHorizon += (int) (Math.sin(p.getWalkCycle() * 2.0) * 4.0);
        }
        final int horizon = baseHorizon;

        // Ceiling & floor gradient skybox
        GradientPaint ceilGrad = new GradientPaint(0, 0, new Color(18, 22, 30), 0, horizon, new Color(34, 40, 52));
        g2.setPaint(ceilGrad);
        g2.fillRect(0, 0, w, Math.max(0, horizon));

        // Zone-aware floor tint
        Color floorNear = getFloorColorAt(px, py);
        GradientPaint floorGrad = new GradientPaint(0, horizon, new Color(24, 26, 32), 0, h, floorNear);
        g2.setPaint(floorGrad);
        g2.fillRect(0, Math.max(0, horizon), w, Math.max(0, h - horizon));

        // Fluorescent ceiling light strips receding toward horizon
        g2.setColor(new Color(145, 205, 255, 34));
        for (int i = 1; i <= 5; i++) {
            int ly = horizon - (i * horizon / 6);
            int lw = 90 + i * 55;
            g2.fillRoundRect(w / 2 - lw / 2 + (int) shakeX, ly, lw, 6 + i, 4, 4);
        }

        // Raycast outer gym walls (x in [24..width-24], y in [24..height-24])
        double[] zBuffer = new double[NUM_RAYS];
        double colW = (double) w / NUM_RAYS;
        double projPlane = (w / 2.0) / Math.tan(FOV / 2.0);
        double worldW = world.getWidth();
        double worldH = world.getHeight();

        for (int i = 0; i < NUM_RAYS; i++) {
            double camOffset = (i + 0.5) / NUM_RAYS - 0.5;
            double rayAngle = dir + Math.atan(camOffset * 2.0 * Math.tan(FOV / 2.0));
            double cos = Math.cos(rayAngle);
            double sin = Math.sin(rayAngle);

            double distX = cos > 1e-6 ? (worldW - 24 - px) / cos : (cos < -1e-6 ? (24 - px) / cos : 1e9);
            double distY = sin > 1e-6 ? (worldH - 24 - py) / sin : (sin < -1e-6 ? (24 - py) / sin : 1e9);
            double rawDist = Math.max(12.0, Math.min(distX, distY));
            boolean hitVerticalWall = distX < distY;

            double hitX = px + cos * rawDist;
            double hitY = py + sin * rawDist;
            double wallTexCoord = hitVerticalWall ? hitY : hitX;

            double perpDist = Math.max(14.0, rawDist * Math.cos(rayAngle - dir));
            zBuffer[i] = perpDist;

            int wallH = (int) Math.min(h * 1.8, (175.0 / perpDist) * projPlane);
            int top = horizon - (int) (wallH * 0.58);
            int x0 = (int) Math.floor(i * colW + shakeX);
            int cw = (int) Math.ceil(colW) + 1;

            float shade = (float) Math.max(0.22, Math.min(1.0, 1.0 - perpDist / 1600.0));
            int stripe = (((int) (wallTexCoord / 60.0)) % 2 == 0) ? 10 : 0;
            int baseR = (hitVerticalWall ? 54 : 44) + stripe;
            int baseG = (hitVerticalWall ? 60 : 50) + stripe;
            int baseB = (hitVerticalWall ? 74 : 64) + stripe;
            g2.setColor(new Color((int) (baseR * shade), (int) (baseG * shade), (int) (baseB * shade)));
            g2.fillRect(x0, top, cw, wallH);

            // Gold gym trim stripe along upper wall & baseboard
            g2.setColor(new Color((int) (215 * shade), (int) (160 * shade), (int) (42 * shade)));
            g2.fillRect(x0, top + (int) (wallH * 0.14), cw, Math.max(2, wallH / 28));
            g2.fillRect(x0, top + wallH - Math.max(3, wallH / 22), cw, Math.max(3, wallH / 22));
        }

        // Collect all 3D billboards (Equipment & Members) and depth-sort back-to-front
        List<ProjectedSprite> sprites = new ArrayList<>();
        GymEquipment activeEq = p.isExercising() ? p.getCurrentEquipment() : null;
        GymEquipment nearEq = p.isExercising() ? null : world.findNearestEquipment(px, py);

        for (GymEquipment eq : world.getEquipmentList()) {
            if (eq == activeEq) continue; // drawn as close-up FPP viewmodel instead
            double dx = eq.getCenterX() - px;
            double dy = eq.getCenterY() - py;
            double dist = Math.hypot(dx, dy);
            if (dist < 18.0) continue;

            double relAngle = normalizeAngle(Math.atan2(dy, dx) - dir);
            if (Math.abs(relAngle) > FOV * 0.72) continue;

            double perp = Math.max(18.0, dist * Math.cos(relAngle));
            double screenX = w / 2.0 + Math.tan(relAngle) * projPlane + shakeX;
            boolean highlighted = (eq == nearEq);
            sprites.add(new ProjectedSprite(perp, () ->
                    drawEquipment3D(g2, eq, screenX, horizon, perp, projPlane, highlighted)));
        }

        for (GymMember m : world.getMembers()) {
            double dx = m.getX() - px;
            double dy = m.getY() - py;
            double dist = Math.hypot(dx, dy);
            if (dist < 14.0) continue;

            double relAngle = normalizeAngle(Math.atan2(dy, dx) - dir);
            if (Math.abs(relAngle) > FOV * 0.70) continue;

            double perp = Math.max(16.0, dist * Math.cos(relAngle));
            double screenX = w / 2.0 + Math.tan(relAngle) * projPlane + shakeX;
            boolean targeted = (m == p.getLockedTarget());
            sprites.add(new ProjectedSprite(perp, () ->
                    drawMember3D(g2, m, screenX, horizon, perp, projPlane, targeted)));
        }

        sprites.sort((a, b) -> Double.compare(b.distance, a.distance));
        for (ProjectedSprite s : sprites) {
            s.drawTask.run();
        }

        // First-Person Viewmodel (arms, gloves, active barbell/dumbbells/heavy bag)
        drawFirstPersonViewmodel(g2, p, w, h);

        // Aggression vignette during heavy lifts or low HP
        if (p.getAggressionGlow() > 0.1) {
            int alpha = (int) (p.getAggressionGlow() * 85);
            g2.setColor(new Color(220, 45, 25, alpha));
            g2.setStroke(new BasicStroke(24f));
            g2.drawRect(0, 0, w, h);
        }

        // Subtle FPP crosshair & compass
        drawCrosshairAndCompass(g2, p, w, h);
    }

    private Color getFloorColorAt(double x, double y) {
        if (x > 1220 && y > 670) return new Color(36, 56, 98); // Sparring ring canvas
        if (x < 630 && y < 540) return new Color(46, 48, 58);  // Free weights
        if (x >= 640 && y < 540) return new Color(38, 44, 56); // Machines
        if (x < 630 && y >= 550) return new Color(32, 48, 54); // Cardio
        if (x >= 1200) return new Color(58, 32, 38);           // Combat
        return new Color(40, 48, 44);                          // Recovery
    }

    private void drawEquipment3D(Graphics2D g2, GymEquipment eq, double sx, int horizon,
                                 double dist, double projPlane, boolean highlighted) {
        double scale = Math.min(2.6, projPlane / dist);
        int eqW = (int) Math.max(16, eq.getWidth() * 0.85 * scale);
        int eqH = (int) Math.max(18, 86 * scale);
        int x = (int) (sx - eqW / 2.0);
        int floorY = horizon + (int) (96 * scale);
        int y = floorY - eqH;

        float fog = (float) Math.max(0.28, Math.min(1.0, 1.0 - dist / 1450.0));

        // Shadow
        g2.setColor(new Color(0, 0, 0, 80));
        g2.fillOval(x + 4, floorY - (int) (6 * scale), eqW - 8, (int) Math.max(6, 14 * scale));

        if (eq instanceof HeavyBag) {
            int swing = (int) (Math.sin(eq.getAnimPhase() * Math.PI * 2.0) * 14 * scale);
            g2.setColor(shadeColor(new Color(145, 152, 165), fog));
            g2.setStroke(new BasicStroke((float) Math.max(1.5, 2.5 * scale)));
            g2.drawLine((int) sx, y - (int) (35 * scale), (int) sx + swing, y);
            g2.setColor(shadeColor(new Color(172, 34, 40), fog));
            g2.fillRoundRect(x + eqW / 4 + swing, y, eqW / 2, (int) (eqH * 0.82), 10, 10);
            g2.setColor(shadeColor(new Color(230, 185, 52), fog));
            g2.fillRect(x + eqW / 4 + swing, y + eqH / 6, eqW / 2, Math.max(3, eqH / 10));
        } else if (eq instanceof BenchPress || eq instanceof SquatRack || eq instanceof DeadliftPlatform) {
            g2.setColor(shadeColor(new Color(52, 58, 70), fog));
            g2.fillRect(x + eqW / 6, y, Math.max(3, eqW / 10), eqH);
            g2.fillRect(x + eqW - eqW / 6 - Math.max(3, eqW / 10), y, Math.max(3, eqW / 10), eqH);

            if (eq instanceof BenchPress) {
                g2.setColor(shadeColor(new Color(165, 40, 46), fog));
                g2.fillRoundRect(x + eqW / 4, floorY - (int) (eqH * 0.42), eqW / 2, (int) (eqH * 0.28), 6, 6);
            }

            int lift = eq.isOccupied() ? (int) (Math.sin(eq.getAnimPhase() * Math.PI) * 18 * scale) : 0;
            int barY = y + (int) (eqH * 0.34) - lift;
            g2.setColor(shadeColor(new Color(216, 222, 232), fog));
            g2.fillRect(x - eqW / 8, barY, eqW + eqW / 4, Math.max(3, (int) (4 * scale)));
            g2.setColor(shadeColor(new Color(38, 122, 212), fog));
            g2.fillRoundRect(x - eqW / 8, barY - (int) (10 * scale), Math.max(4, eqW / 10), (int) (22 * scale), 3, 3);
            g2.fillRoundRect(x + eqW + eqW / 16, barY - (int) (10 * scale), Math.max(4, eqW / 10), (int) (22 * scale), 3, 3);
        } else if (eq instanceof ShakeBar) {
            g2.setColor(shadeColor(new Color(92, 58, 38), fog));
            g2.fillRoundRect(x, y + eqH / 3, eqW, (int) (eqH * 0.67), 8, 8);
            g2.setColor(shadeColor(new Color(62, 205, 145), fog));
            g2.fillRoundRect(x + eqW / 5, y + eqH / 10, eqW / 7, eqH / 4, 4, 4);
            g2.setColor(shadeColor(new Color(242, 145, 52), fog));
            g2.fillRoundRect(x + eqW / 2, y + eqH / 10, eqW / 7, eqH / 4, 4, 4);
        } else if (eq instanceof PhysiqueMirror) {
            g2.setColor(shadeColor(new Color(48, 56, 72), fog));
            g2.fillRoundRect(x, y - eqH / 4, eqW, (int) (eqH * 1.25), 8, 8);
            g2.setColor(shadeColor(new Color(140, 215, 245), fog));
            g2.fillRoundRect(x + 5, y - eqH / 4 + 6, Math.max(6, eqW - 10), (int) (eqH * 1.05), 6, 6);
        } else {
            // Machines, Cardio, Dumbbells
            Color accent = eq.getZone() == EquipmentZone.CARDIO ? new Color(46, 185, 155)
                    : (eq.getZone() == EquipmentZone.MACHINES ? new Color(52, 134, 212) : new Color(175, 182, 195));
            g2.setColor(shadeColor(new Color(44, 50, 62), fog));
            g2.fillRoundRect(x, y + eqH / 8, eqW, (int) (eqH * 0.88), 8, 8);
            g2.setColor(shadeColor(accent, fog));
            g2.fillRoundRect(x + eqW / 6, y + eqH / 4, (int) (eqW * 0.66), eqH / 3, 5, 5);
        }

        if (highlighted) {
            g2.setColor(new Color(255, 214, 68, 220));
            g2.setStroke(new BasicStroke(2.2f));
            g2.drawRoundRect(x - 4, y - 4, eqW + 8, eqH + 8, 10, 10);
        }

        if (dist < 420) {
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            String label = eq.getName();
            int tw = g2.getFontMetrics().stringWidth(label);
            int lx = (int) (sx - tw / 2.0);
            int ly = y - 10;
            g2.setColor(new Color(12, 16, 24, 190));
            g2.fillRoundRect(lx - 5, ly - 12, tw + 10, 16, 6, 6);
            g2.setColor(highlighted ? new Color(255, 220, 82) : Color.WHITE);
            g2.drawString(label, lx, ly);
        }
    }

    private void drawMember3D(Graphics2D g2, GymMember m, double sx, int horizon,
                              double dist, double projPlane, boolean targeted) {
        double scale = Math.min(2.8, projPlane / dist);
        double bodyScale = m.getStats().getPhysiqueScale();
        int charH = (int) Math.max(24, 118 * scale);
        int shoulderW = (int) Math.max(14, 42 * bodyScale * scale);
        int floorY = horizon + (int) (96 * scale);
        int topY = floorY - charH;

        if (m.isKnockedOut()) {
            g2.setColor(m.getShirtColor().darker());
            g2.fillRoundRect((int) (sx - charH / 3.0), floorY - (int) (18 * scale), (int) (charH * 0.66), (int) (18 * scale), 8, 8);
            g2.setColor(new Color(255, 220, 68));
            g2.fillOval((int) sx - 4, floorY - (int) (28 * scale), 8, 8);
            return;
        }

        // Shadow
        g2.setColor(new Color(0, 0, 0, 95));
        g2.fillOval((int) (sx - shoulderW * 0.6), floorY - (int) (6 * scale), (int) (shoulderW * 1.2), (int) Math.max(6, 14 * scale));

        if (targeted) {
            g2.setColor(new Color(255, 72, 72, 200));
            g2.setStroke(new BasicStroke(2f));
            g2.drawOval((int) (sx - shoulderW * 0.75), floorY - (int) (12 * scale), (int) (shoulderW * 1.5), (int) Math.max(10, 22 * scale));
        }

        // Legs
        int legW = Math.max(4, shoulderW / 4);
        int legH = (int) (charH * 0.40);
        int stride = m.getState() == GymCharacter.CharacterState.MOVING ? (int) (Math.sin(m.getWalkCycle()) * 8 * scale) : 0;
        g2.setColor(new Color(34, 38, 48));
        g2.fillRoundRect((int) (sx - shoulderW * 0.30), floorY - legH + stride / 2, legW, legH, 4, 4);
        g2.fillRoundRect((int) (sx + shoulderW * 0.30 - legW), floorY - legH - stride / 2, legW, legH, 4, 4);

        // Torso
        int torsoH = (int) (charH * 0.38);
        int torsoY = floorY - legH - torsoH + (int) (4 * scale);
        g2.setColor(m.getShirtColor());
        g2.fillRoundRect((int) (sx - shoulderW / 2.0), torsoY, shoulderW, torsoH, 10, 10);

        // Arms (animated when attacking or flexing!)
        int armW = Math.max(4, shoulderW / 4);
        int armH = (int) (torsoH * 0.92);
        int punchLift = m.getState() == GymCharacter.CharacterState.ATTACKING
                ? (int) (Math.sin(m.getAttackProgress() * Math.PI) * 26 * scale) : 0;
        int flexLift = m.getState() == GymCharacter.CharacterState.FLEXING ? (int) (18 * scale) : 0;
        g2.setColor(m.getSkinColor());
        g2.fillRoundRect((int) (sx - shoulderW / 2.0 - armW * 0.7), torsoY - flexLift, armW, armH, 6, 6);
        g2.fillRoundRect((int) (sx + shoulderW / 2.0 - armW * 0.3), torsoY - punchLift - flexLift, armW, armH, 6, 6);

        // Head
        int headD = (int) Math.max(10, 26 * scale);
        int headY = torsoY - headD + (int) (2 * scale);
        g2.setColor(m.getSkinColor());
        g2.fillOval((int) (sx - headD / 2.0), headY, headD, headD);
        g2.setColor(m.getHairColor());
        g2.fillArc((int) (sx - headD / 2.0), headY, headD, headD, 15, 150);

        // Nameplate & HP bar
        if (dist < 650) {
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            int tw = g2.getFontMetrics().stringWidth(m.getName());
            int nx = (int) (sx - tw / 2.0);
            int ny = headY - 12;
            g2.setColor(new Color(12, 16, 24, 190));
            g2.fillRoundRect(nx - 5, ny - 12, tw + 10, 15, 6, 6);
            g2.setColor(m.isHostile() ? new Color(255, 95, 95) : Color.WHITE);
            g2.drawString(m.getName(), nx, ny);

            int bw = 46;
            double ratio = Math.max(0, Math.min(1.0, m.getStats().getHp() / m.getStats().getMaxHp()));
            g2.setColor(new Color(20, 24, 30, 210));
            g2.fillRect((int) sx - bw / 2, ny + 4, bw, 5);
            g2.setColor(ratio > 0.45 ? new Color(68, 215, 118) : new Color(235, 72, 72));
            g2.fillRect((int) sx - bw / 2, ny + 4, (int) (bw * ratio), 5);
        }
    }

    private void drawFirstPersonViewmodel(Graphics2D g2, Player p, int w, int h) {
        if (p.isKnockedOut()) return;

        // First-Person Exercise Viewmodels!
        if (p.isExercising() && p.getCurrentEquipment() != null && p.getCurrentExercise() != null) {
            drawFirstPersonExerciseView(g2, p, p.getCurrentEquipment(), p.getCurrentExercise(), w, h);
            return;
        }

        double bobX = p.getState() == GymCharacter.CharacterState.MOVING ? Math.cos(p.getWalkCycle()) * 14.0 : 0.0;
        double bobY = p.getState() == GymCharacter.CharacterState.MOVING ? Math.abs(Math.sin(p.getWalkCycle())) * 16.0 : Math.sin(System.nanoTime() * 3e-9) * 3.0;

        double leftExtend = 0;
        double rightExtend = 0;
        if (p.getState() == GymCharacter.CharacterState.ATTACKING) {
            double thrust = Math.sin(p.getAttackProgress() * Math.PI);
            if (p.getActiveAttackType() == GymCharacter.AttackType.LIGHT_PUNCH) {
                if (p.getComboStep() % 2 == 0) rightExtend = thrust * 155;
                else leftExtend = thrust * 155;
            } else {
                leftExtend = thrust * 140;
                rightExtend = thrust * 165;
            }
        }

        int guardRaise = p.getState() == GymCharacter.CharacterState.BLOCKING ? 120 : 0;
        int flexRaise = p.getState() == GymCharacter.CharacterState.FLEXING ? 85 : 0;

        Color skin = p.getSkinColor();
        Color gloveColor = p.getStats().hasProGloves() ? new Color(188, 32, 40) : skin.darker();

        // Left forearm & fist
        int lx = (int) (w * 0.16 + bobX + (guardRaise > 0 ? 110 : 0) + leftExtend * 0.55);
        int ly = (int) (h - 150 + bobY - guardRaise - flexRaise - leftExtend);
        drawFpsArm(g2, lx, ly, -0.25, skin, gloveColor, p.getStats().hasWristWraps());

        // Right forearm & fist
        int rx = (int) (w * 0.84 - 110 - bobX - (guardRaise > 0 ? 110 : 0) - rightExtend * 0.55);
        int ry = (int) (h - 150 + bobY - guardRaise - flexRaise - rightExtend);
        drawFpsArm(g2, rx, ry, 0.25, skin, gloveColor, p.getStats().hasWristWraps());
    }

    private void drawFpsArm(Graphics2D g2, int x, int y, double tilt, Color skin, Color fistColor, boolean wraps) {
        Graphics2D ag = (Graphics2D) g2.create();
        ag.translate(x + 55, y + 60);
        ag.rotate(tilt);
        // Forearm
        ag.setColor(skin);
        ag.fillRoundRect(-34, -10, 68, 190, 26, 26);
        if (wraps) {
            ag.setColor(new Color(245, 200, 62));
            ag.fillRect(-35, 18, 70, 16);
        }
        // Fist / Glove
        ag.setColor(fistColor);
        ag.fillRoundRect(-42, -52, 84, 70, 28, 28);
        ag.setColor(new Color(255, 255, 255, 45));
        ag.drawRoundRect(-42, -52, 84, 70, 28, 28);
        ag.dispose();
    }

    private void drawFirstPersonExerciseView(Graphics2D g2, Player p, GymEquipment eq, Exercise ex, int w, int h) {
        double wave = Math.sin(eq.getAnimPhase() * Math.PI);
        Exercise.AnimationStyle style = ex.getAnimationStyle();

        if (style == Exercise.AnimationStyle.BENCH_PRESS || style == Exercise.AnimationStyle.SQUAT
                || style == Exercise.AnimationStyle.DEADLIFT || style == Exercise.AnimationStyle.SHOULDER_PRESS) {
            // Massive barbell pressing in front of your view!
            int barY = (int) (h * 0.54 - wave * 125);
            g2.setColor(new Color(210, 218, 228));
            g2.fillRoundRect(w / 2 - 310, barY, 620, 18, 8, 8);
            // Weight plates
            g2.setColor(new Color(34, 118, 212));
            g2.fillRoundRect(w / 2 - 280, barY - 62, 34, 142, 10, 10);
            g2.fillRoundRect(w / 2 + 246, barY - 62, 34, 142, 10, 10);
            g2.setColor(new Color(220, 56, 56));
            g2.fillRoundRect(w / 2 - 242, barY - 48, 24, 114, 8, 8);
            g2.fillRoundRect(w / 2 + 218, barY - 48, 24, 114, 8, 8);
            // Gripping hands
            g2.setColor(p.getSkinColor());
            g2.fillRoundRect(w / 2 - 150, barY - 12, 54, 42, 14, 14);
            g2.fillRoundRect(w / 2 + 96, barY - 12, 54, 42, 14, 14);
        } else if (style == Exercise.AnimationStyle.PUNCH_BAG || style == Exercise.AnimationStyle.KICK_BAG) {
            int swing = (int) (Math.sin(eq.getAnimPhase() * Math.PI * 2.0) * 55);
            g2.setColor(new Color(168, 32, 38));
            g2.fillRoundRect(w / 2 - 95 + swing, h / 2 - 180, 190, 320, 40, 40);
            g2.setColor(new Color(228, 184, 52));
            g2.fillRect(w / 2 - 95 + swing, h / 2 - 110, 190, 26);
            drawFpsArm(g2, w / 2 - 155, h - 190 - (int) (wave * 110), -0.2, p.getSkinColor(), new Color(195, 36, 44), true);
            drawFpsArm(g2, w / 2 + 45, h - 190 - (int) ((1.0 - wave) * 110), 0.2, p.getSkinColor(), new Color(195, 36, 44), true);
        } else if (style == Exercise.AnimationStyle.CURL) {
            int lift = (int) (wave * 115);
            g2.setColor(new Color(44, 48, 58));
            g2.fillRoundRect(w / 2 - 220, h - 220 - lift, 96, 36, 10, 10);
            g2.fillRoundRect(w / 2 + 124, h - 220 - lift, 96, 36, 10, 10);
            drawFpsArm(g2, w / 2 - 225, h - 190 - lift, -0.1, p.getSkinColor(), p.getSkinColor().darker(), p.getStats().hasWristWraps());
            drawFpsArm(g2, w / 2 + 115, h - 190 - lift, 0.1, p.getSkinColor(), p.getSkinColor().darker(), p.getStats().hasWristWraps());
        } else {
            // Cardio / Cable console view
            int bounce = (int) (wave * 16);
            g2.setColor(new Color(30, 36, 48));
            g2.fillRoundRect(w / 2 - 170, h - 230 + bounce, 340, 150, 18, 18);
            g2.setColor(new Color(44, 195, 162));
            g2.fillRoundRect(w / 2 - 140, h - 208 + bounce, 280, 68, 10, 10);
            g2.setColor(new Color(14, 24, 28));
            g2.setFont(new Font("Monospaced", Font.BOLD, 18));
            g2.drawString(ex.getName().toUpperCase(), w / 2 - 125, h - 168 + bounce);
        }
    }

    private void drawCrosshairAndCompass(Graphics2D g2, Player p, int w, int h) {
        int cx = w / 2;
        int cy = h / 2;
        g2.setColor(new Color(255, 255, 255, 180));
        g2.setStroke(new BasicStroke(2f));
        g2.drawLine(cx - 8, cy, cx + 8, cy);
        g2.drawLine(cx, cy - 8, cx, cy + 8);

        // Mode & Compass pill at top center below banner
        int deg = (int) ((Math.toDegrees(p.getFacingAngle()) % 360 + 360) % 360);
        String cardinal = (deg >= 315 || deg < 45) ? "EAST (Combat / Machines)"
                : (deg < 135) ? "SOUTH (Cardio / Ring)"
                : (deg < 225) ? "WEST (Free Weights / Cardio)"
                : "NORTH (Weights / Machines)";
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        String badge = "FPP MODE  |  Facing: " + cardinal + "  |  [V] Switch to TPP";
        int bw = g2.getFontMetrics().stringWidth(badge) + 22;
        g2.setColor(new Color(12, 16, 24, 200));
        g2.fillRoundRect((w - bw) / 2, 54, bw, 22, 10, 10);
        g2.setColor(new Color(110, 232, 255));
        g2.drawString(badge, (w - bw) / 2 + 11, 69);
    }

    private Color shadeColor(Color base, float fog) {
        return new Color(
                Math.max(0, Math.min(255, (int) (base.getRed() * fog))),
                Math.max(0, Math.min(255, (int) (base.getGreen() * fog))),
                Math.max(0, Math.min(255, (int) (base.getBlue() * fog))));
    }

    private double normalizeAngle(double a) {
        while (a > Math.PI) a -= Math.PI * 2;
        while (a < -Math.PI) a += Math.PI * 2;
        return a;
    }
}
