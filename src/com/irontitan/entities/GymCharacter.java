package com.irontitan.entities;

import com.irontitan.equipment.GymEquipment;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.Exercise;
import com.irontitan.world.GymWorld;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

/**
 * Abstract base class for all characters inside the gym (both the Player and AI Gym Members).
 * Handles movement, collision, combat state, equipment occupancy, and procedural 2D physique rendering.
 */
public abstract class GymCharacter implements Combatant {

    public enum CharacterState {
        IDLE,
        MOVING,
        EXERCISING,
        ATTACKING,
        BLOCKING,
        FLEXING,
        KNOCKED_OUT
    }

    public enum AttackType {
        LIGHT_PUNCH,
        HEAVY_STRIKE,
        SPECIAL_SLAM
    }

    protected String name;
    protected double x;
    protected double y;
    protected double vx;
    protected double vy;
    protected double facingAngle = 0.0; // radians, 0 = right, PI/2 = down

    protected final CharacterStats stats;
    protected Color skinColor;
    protected Color shirtColor;
    protected Color shortsColor;
    protected Color hairColor;

    protected CharacterState state = CharacterState.IDLE;
    protected GymEquipment currentEquipment;
    protected Exercise currentExercise;

    // Animation & combat timers
    protected double walkCycle = 0.0;
    protected double idlePhase = 0.0;
    protected double flexTimer = 0.0;
    protected double aggressionGlow = 0.0;
    protected double attackTimer = 0.0;
    protected double attackDuration = 0.24;
    protected double attackCooldown = 0.0;
    protected AttackType activeAttackType = AttackType.LIGHT_PUNCH;
    protected boolean attackHitResolved = false;
    protected int comboStep = 0;
    protected double comboResetTimer = 0.0;

    protected double hitFlashTimer = 0.0;
    protected double koRecoveryTimer = 0.0;
    protected double knockbackVx = 0.0;
    protected double knockbackVy = 0.0;

    protected GymCharacter(
            String name,
            double x,
            double y,
            CharacterStats stats,
            Color skinColor,
            Color shirtColor,
            Color shortsColor,
            Color hairColor) {
        this.name = name;
        this.x = x;
        this.y = y;
        this.stats = stats;
        this.skinColor = skinColor;
        this.shirtColor = shirtColor;
        this.shortsColor = shortsColor;
        this.hairColor = hairColor;
        this.idlePhase = Math.random() * Math.PI * 2.0;
    }

    @Override
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @Override
    public CharacterStats getStats() {
        return stats;
    }

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public double getFacingAngle() {
        return facingAngle;
    }

    public void setFacingAngle(double facingAngle) {
        this.facingAngle = facingAngle;
    }

    public CharacterState getState() {
        return state;
    }

    public GymEquipment getCurrentEquipment() {
        return currentEquipment;
    }

    public Exercise getCurrentExercise() {
        return currentExercise;
    }

    public Color getShirtColor() {
        return shirtColor;
    }

    public void setShirtColor(Color shirtColor) {
        this.shirtColor = shirtColor;
    }

    public Color getSkinColor() {
        return skinColor;
    }

    public Color getHairColor() {
        return hairColor;
    }

    public double getAttackProgress() {
        if (state != CharacterState.ATTACKING || attackDuration <= 0) return 0.0;
        return Math.max(0.0, Math.min(1.0, 1.0 - (attackTimer / attackDuration)));
    }

    public AttackType getActiveAttackType() {
        return activeAttackType;
    }

    public int getComboStep() {
        return comboStep;
    }

    public double getWalkCycle() {
        return walkCycle;
    }

    public double getAggressionGlow() {
        return aggressionGlow;
    }

    public void triggerAggressionGlow(double amount) {
        this.aggressionGlow = Math.min(1.0, Math.max(this.aggressionGlow, amount));
    }

    @Override
    public boolean isKnockedOut() {
        return state == CharacterState.KNOCKED_OUT;
    }

    @Override
    public boolean isBlocking() {
        return state == CharacterState.BLOCKING;
    }

    public boolean isExercising() {
        return state == CharacterState.EXERCISING && currentEquipment != null;
    }

    @Override
    public Rectangle2D getHitbox() {
        double r = 16.0 * Math.min(1.35, stats.getPhysiqueScale() * 0.9);
        return new Rectangle2D.Double(x - r, y - r, r * 2, r * 2);
    }

    public void startExercise(GymEquipment equipment, Exercise exercise) {
        if (equipment == null) return;
        leaveEquipment();
        this.currentEquipment = equipment;
        this.currentExercise = exercise != null ? exercise : equipment.getExercises().get(0);
        equipment.occupy(this, this.currentExercise);
        this.x = equipment.getWorkoutSpotX();
        this.y = equipment.getWorkoutSpotY();
        this.vx = 0;
        this.vy = 0;
        this.state = CharacterState.EXERCISING;
        this.facingAngle = -Math.PI / 2.0;
    }

    public void leaveEquipment() {
        if (currentEquipment != null) {
            currentEquipment.vacate(this);
            this.x = currentEquipment.getApproachX();
            this.y = currentEquipment.getApproachY();
            this.currentEquipment = null;
            this.currentExercise = null;
        }
        if (state == CharacterState.EXERCISING) {
            state = CharacterState.IDLE;
        }
    }

    protected void triggerAttack(AttackType type) {
        if (isKnockedOut() || attackCooldown > 0 || state == CharacterState.EXERCISING) {
            return;
        }
        this.activeAttackType = type;
        this.state = CharacterState.ATTACKING;
        this.attackHitResolved = false;

        switch (type) {
            case LIGHT_PUNCH -> {
                this.attackDuration = 0.22;
                this.attackCooldown = 0.28;
                this.comboStep = (this.comboStep + 1) % 3;
                this.comboResetTimer = 1.1;
            }
            case HEAVY_STRIKE -> {
                this.attackDuration = 0.34;
                this.attackCooldown = 0.55;
            }
            case SPECIAL_SLAM -> {
                this.attackDuration = 0.42;
                this.attackCooldown = 0.70;
            }
        }
        this.attackTimer = this.attackDuration;
    }

    public void updateBase(double dt, GymWorld world) {
        stats.updateTimers(dt);
        idlePhase += dt * 3.0;

        if (hitFlashTimer > 0) hitFlashTimer = Math.max(0, hitFlashTimer - dt);
        if (attackCooldown > 0) attackCooldown = Math.max(0, attackCooldown - dt);
        if (aggressionGlow > 0) aggressionGlow = Math.max(0, aggressionGlow - dt * 1.4);
        if (comboResetTimer > 0) {
            comboResetTimer -= dt;
            if (comboResetTimer <= 0) comboStep = 0;
        }

        if (state == CharacterState.FLEXING) {
            flexTimer -= dt;
            if (flexTimer <= 0) {
                state = CharacterState.IDLE;
            }
        }

        if (state == CharacterState.KNOCKED_OUT) {
            koRecoveryTimer -= dt;
            applyKnockback(dt, world);
            if (koRecoveryTimer <= 0) {
                onRecoveredFromKO(world);
            }
            return;
        }

        if (state == CharacterState.IDLE || state == CharacterState.MOVING) {
            stats.restoreEnergy(stats.getEnergyRegenPerSecond() * dt);
        }

        if (state == CharacterState.ATTACKING) {
            attackTimer -= dt;
            if (!attackHitResolved && attackTimer <= attackDuration * 0.55) {
                attackHitResolved = true;
                world.resolveMeleeAttack(this, activeAttackType);
            }
            if (attackTimer <= 0) {
                state = CharacterState.IDLE;
            }
        }

        applyKnockback(dt, world);
    }

    private void applyKnockback(double dt, GymWorld world) {
        if (Math.hypot(knockbackVx, knockbackVy) > 5.0) {
            double nextX = x + knockbackVx * dt;
            double nextY = y + knockbackVy * dt;
            world.moveCharacterWithCollision(this, nextX - x, nextY - y);
            double decay = Math.pow(0.015, dt);
            knockbackVx *= decay;
            knockbackVy *= decay;
        } else {
            knockbackVx = 0;
            knockbackVy = 0;
        }
    }

    @Override
    public void receiveDamage(double rawDamage, GymCharacter attacker, double kbX, double kbY, boolean heavy) {
        if (isKnockedOut()) return;

        if (isExercising()) {
            leaveEquipment();
        }

        double reduction = stats.getDefenseReduction();
        if (isBlocking()) {
            reduction = Math.min(0.88, reduction + 0.55);
        }
        double finalDmg = Math.max(1.0, rawDamage * (1.0 - reduction));
        stats.setHp(stats.getHp() - finalDmg);
        hitFlashTimer = 0.16;

        double kbMult = isBlocking() ? 0.35 : (heavy ? 1.25 : 0.75);
        knockbackVx += kbX * kbMult;
        knockbackVy += kbY * kbMult;

        if (stats.getHp() <= 0) {
            enterKnockedOut(attacker);
        } else {
            onDamaged(attacker, finalDmg);
        }
    }

    protected void enterKnockedOut(GymCharacter attacker) {
        leaveEquipment();
        state = CharacterState.KNOCKED_OUT;
        koRecoveryTimer = 5.5;
        vx = 0;
        vy = 0;
    }

    protected abstract void onDamaged(GymCharacter attacker, double finalDmg);

    protected abstract void onRecoveredFromKO(GymWorld world);

    public void render(Graphics2D g2, boolean showTag, boolean targeted) {
        double scale = stats.getPhysiqueScale();
        double breathScale = (state == CharacterState.IDLE) ? 1.0 + Math.sin(idlePhase) * 0.025 : 1.0;
        double shoulderW = 24.0 * scale * breathScale;
        double armRadius = 6.2 * Math.sqrt(scale);

        // Floor shadow
        g2.setColor(new Color(0, 0, 0, 85));
        g2.fillOval((int) (x - 16 * scale), (int) (y + 10), (int) (32 * scale), 14);

        if (targeted) {
            g2.setColor(new Color(255, 76, 76, 185));
            g2.setStroke(new BasicStroke(2.2f));
            g2.drawOval((int) (x - 24), (int) (y - 18), 48, 36);
        }

        if (state == CharacterState.KNOCKED_OUT) {
            renderKnockedOut(g2, scale);
            return;
        }

        Graphics2D cg = (Graphics2D) g2.create();
        cg.translate(x, y);

        // Pre-workout pump aura
        if (stats.getPreWorkoutTimer() > 0) {
            cg.setColor(new Color(255, 165, 30, 72));
            cg.fillOval((int) (-22 * scale), (int) (-22 * scale), (int) (44 * scale), (int) (44 * scale));
        }

        // Aggression / Heavy lift strain aura (especially during Bench Press, Squat, Deadlift!)
        if (aggressionGlow > 0.05) {
            int alpha = (int) (aggressionGlow * 135);
            cg.setColor(new Color(255, 64, 42, alpha));
            cg.setStroke(new BasicStroke(2.5f));
            double auraR = 23 * scale + Math.sin(idlePhase * 5.0) * 3.0;
            cg.drawOval((int) -auraR, (int) -auraR, (int) (auraR * 2), (int) (auraR * 2));
        }

        double drawAngle = facingAngle + Math.PI / 2.0;
        cg.rotate(drawAngle);

        double repWave = (state == CharacterState.EXERCISING && currentEquipment != null)
                ? Math.sin(currentEquipment.getAnimPhase() * Math.PI)
                : 0.0;

        // Squat/Deadlift torso compression pulse
        double squatCompress = 1.0;
        if (state == CharacterState.EXERCISING && currentExercise != null) {
            Exercise.AnimationStyle style = currentExercise.getAnimationStyle();
            if (style == Exercise.AnimationStyle.SQUAT || style == Exercise.AnimationStyle.DEADLIFT) {
                squatCompress = 1.0 - repWave * 0.16;
            }
        }

        // Animated legs
        double stride = 0.0;
        if (state == CharacterState.MOVING) {
            stride = Math.sin(walkCycle) * 7.5;
        } else if (state == CharacterState.EXERCISING && currentExercise != null) {
            Exercise.AnimationStyle style = currentExercise.getAnimationStyle();
            if (style == Exercise.AnimationStyle.RUN || style == Exercise.AnimationStyle.BIKE) {
                stride = Math.sin(System.nanoTime() * 1.8e-8) * 7.0;
            } else if (style == Exercise.AnimationStyle.KICK_BAG) {
                stride = repWave * 11.0;
            }
        } else if (state == CharacterState.ATTACKING && activeAttackType == AttackType.HEAVY_STRIKE) {
            stride = -Math.sin(getAttackProgress() * Math.PI) * 14.0;
        }

        cg.setColor(shortsColor);
        cg.fillRoundRect((int) (-9 * scale), (int) (-4 + stride), (int) (7 * scale), 14, 4, 4);
        cg.fillRoundRect((int) (2 * scale), (int) (-4 - stride), (int) (7 * scale), 14, 4, 4);

        // Lifting Belt gear visual
        if (stats.hasLiftingBelt()) {
            cg.setColor(new Color(224, 178, 52));
            cg.fillRoundRect((int) (-shoulderW * 0.36), 4, (int) (shoulderW * 0.72), 6, 3, 3);
        }

        // Torso / Shoulders
        Color bodyTint = hitFlashTimer > 0 ? new Color(255, 110, 110) : shirtColor;
        if (aggressionGlow > 0.2) {
            int r = Math.min(255, bodyTint.getRed() + (int) (45 * aggressionGlow));
            bodyTint = new Color(r, bodyTint.getGreen(), bodyTint.getBlue());
        }
        int torsoH = (int) (20 * squatCompress);
        cg.setColor(bodyTint);
        cg.fillRoundRect((int) (-shoulderW / 2), -torsoH / 2, (int) shoulderW, torsoH, 10, 10);
        cg.setColor(bodyTint.darker());
        cg.drawRoundRect((int) (-shoulderW / 2), -torsoH / 2, (int) shoulderW, torsoH, 10, 10);

        // Arms & Pose
        double leftArmX = -shoulderW / 2 - armRadius + 2;
        double rightArmX = shoulderW / 2 - armRadius - 2;
        double leftArmY = -6;
        double rightArmY = -6;

        if (state == CharacterState.ATTACKING) {
            double thrust = Math.sin(getAttackProgress() * Math.PI) * 19.0;
            if (activeAttackType == AttackType.LIGHT_PUNCH) {
                if (comboStep % 2 == 0) rightArmY -= thrust;
                else leftArmY -= thrust;
            } else {
                leftArmY -= thrust * 0.9;
                rightArmY -= thrust * 1.15;
            }
        } else if (state == CharacterState.BLOCKING) {
            leftArmY = -12;
            rightArmY = -12;
        } else if (state == CharacterState.FLEXING) {
            double pulse = Math.sin(idlePhase * 4.0) * 2.5;
            leftArmX -= 4;
            rightArmX += 4;
            leftArmY = -11 - pulse;
            rightArmY = -11 - pulse;
        } else if (state == CharacterState.EXERCISING && currentExercise != null) {
            switch (currentExercise.getAnimationStyle()) {
                case CURL -> {
                    leftArmY -= repWave * 12.0;
                    rightArmY -= (1.0 - repWave * 0.5) * 8.0;
                }
                case CABLE_FLY -> {
                    double spread = (1.0 - repWave) * 7.0;
                    leftArmX -= spread;
                    rightArmX += spread;
                    leftArmY -= repWave * 9.0;
                    rightArmY -= repWave * 9.0;
                }
                case PUNCH_BAG -> {
                    double alt = Math.sin(currentEquipment.getAnimPhase() * Math.PI * 2.0);
                    leftArmY -= Math.max(0, alt) * 15.0;
                    rightArmY -= Math.max(0, -alt) * 15.0;
                }
                default -> {
                    leftArmY -= repWave * 12.0;
                    rightArmY -= repWave * 12.0;
                }
            }
        }

        int armD = (int) (armRadius * 2);
        cg.setColor(skinColor);
        cg.fillOval((int) leftArmX, (int) leftArmY, armD, armD);
        cg.fillOval((int) rightArmX, (int) rightArmY, armD, armD);

        // Wrist Wraps / Pro Gloves gear visuals
        if (stats.hasProGloves()) {
            cg.setColor(new Color(188, 34, 42));
            cg.fillOval((int) leftArmX, (int) leftArmY - 2, armD, (int) (armD * 0.75));
            cg.fillOval((int) rightArmX, (int) rightArmY - 2, armD, (int) (armD * 0.75));
        } else if (stats.hasWristWraps()) {
            cg.setColor(new Color(245, 200, 62));
            cg.fillRect((int) leftArmX + 2, (int) leftArmY + armD / 2, armD - 4, 3);
            cg.fillRect((int) rightArmX + 2, (int) rightArmY + armD / 2, armD - 4, 3);
        }

        // Dumbbell props during curls / shoulder press
        if (state == CharacterState.EXERCISING && currentExercise != null
                && (currentExercise.getAnimationStyle() == Exercise.AnimationStyle.CURL
                || currentExercise.getAnimationStyle() == Exercise.AnimationStyle.SHOULDER_PRESS)) {
            cg.setColor(new Color(45, 50, 60));
            cg.fillRoundRect((int) leftArmX - 2, (int) leftArmY - 4, 14, 5, 2, 2);
            cg.fillRoundRect((int) rightArmX - 2, (int) rightArmY - 4, 14, 5, 2, 2);
        }

        // Flex sparkles
        if (state == CharacterState.FLEXING) {
            cg.setColor(new Color(255, 224, 72));
            cg.fillOval((int) leftArmX - 4, (int) leftArmY - 6, 5, 5);
            cg.fillOval((int) rightArmX + armD, (int) rightArmY - 6, 5, 5);
        }

        // Blocking shield glint
        if (state == CharacterState.BLOCKING) {
            cg.setColor(new Color(110, 205, 255, 150));
            cg.setStroke(new BasicStroke(3f));
            cg.drawArc((int) (-shoulderW * 0.6), -20, (int) (shoulderW * 1.2), 16, 15, 150);
        }

        // Head & Hair
        cg.setColor(skinColor);
        cg.fillOval(-10, -11, 20, 20);
        cg.setColor(hairColor);
        cg.fillArc(-10, -11, 20, 18, 20, 140);

        // Aggressive effort headband / brow tint when straining on heavy lifts
        if (aggressionGlow > 0.25) {
            cg.setColor(new Color(255, 76, 56));
            cg.fillRect(-9, -7, 18, 3);
        }

        cg.dispose();

        if (showTag) {
            renderOverheadTag(g2);
        }
    }

    private void renderKnockedOut(Graphics2D g2, double scale) {
        g2.setColor(shortsColor);
        g2.fillRoundRect((int) (x - 16), (int) (y - 4), 16, 12, 4, 4);
        g2.setColor(shirtColor);
        g2.fillRoundRect((int) (x - 4), (int) (y - 8), (int) (20 * scale * 0.8), 16, 6, 6);
        g2.setColor(skinColor);
        g2.fillOval((int) (x + 14), (int) (y - 7), 15, 15);

        double t = System.nanoTime() * 4.5e-9;
        g2.setColor(new Color(255, 224, 64));
        for (int i = 0; i < 3; i++) {
            double a = t + i * (Math.PI * 2.0 / 3.0);
            int sx = (int) (x + 18 + Math.cos(a) * 12);
            int sy = (int) (y - 16 + Math.sin(a) * 5);
            g2.fillOval(sx - 2, sy - 2, 5, 5);
        }
    }

    private void renderOverheadTag(Graphics2D g2) {
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(name);
        int tx = (int) (x - tw / 2.0);
        int ty = (int) (y - 28);

        g2.setColor(new Color(14, 16, 22, 190));
        g2.fillRoundRect(tx - 5, ty - 11, tw + 10, 14, 6, 6);
        g2.setColor(this instanceof Player ? new Color(110, 235, 255) : Color.WHITE);
        g2.drawString(name, tx, ty);

        if (!(this instanceof Player) || stats.getHp() < stats.getMaxHp()) {
            int barW = 38;
            int barX = (int) (x - barW / 2.0);
            int barY = ty + 3;
            g2.setColor(new Color(20, 20, 24, 210));
            g2.fillRect(barX, barY, barW, 4);
            double ratio = Math.max(0, Math.min(1.0, stats.getHp() / stats.getMaxHp()));
            g2.setColor(ratio > 0.45 ? new Color(68, 215, 118) : new Color(235, 72, 72));
            g2.fillRect(barX, barY, (int) (barW * ratio), 4);
        }
    }
}
