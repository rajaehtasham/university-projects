package com.irontitan.entities;

import com.irontitan.audio.SoundFX;
import com.irontitan.model.AttackEffect;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.FloatingText;
import com.irontitan.world.GymWorld;

import java.awt.Color;

/**
 * The user-controlled gym character capable of walking (in both TPP and FPP modes),
 * dashing, flexing, performing every exercise, interacting with members, and fighting.
 */
public class Player extends GymCharacter {

    private boolean up, down, left, right;
    private boolean turnLeft, turnRight;
    private boolean blockingInput;
    private boolean firstPersonMode = false;

    private double dashCooldown = 0.0;
    private double flexCooldown = 0.0;
    private GymMember lockedTarget;

    public Player(String name, double x, double y) {
        super(
                name,
                x, y,
                new CharacterStats(12.0),
                new Color(236, 188, 148),
                new Color(42, 138, 236),
                new Color(32, 36, 46),
                new Color(36, 28, 24)
        );
    }

    public boolean isFirstPersonMode() {
        return firstPersonMode;
    }

    public void setFirstPersonMode(boolean firstPersonMode) {
        this.firstPersonMode = firstPersonMode;
    }

    public void setMoveInput(boolean up, boolean down, boolean left, boolean right) {
        this.up = up;
        this.down = down;
        this.left = left;
        this.right = right;
    }

    public void setTurnInput(boolean turnLeft, boolean turnRight) {
        this.turnLeft = turnLeft;
        this.turnRight = turnRight;
    }

    public void turnBy(double deltaRadians) {
        this.facingAngle += deltaRadians;
    }

    public void setBlockingInput(boolean blocking) {
        this.blockingInput = blocking;
    }

    public GymMember getLockedTarget() {
        return lockedTarget;
    }

    public void setLockedTarget(GymMember lockedTarget) {
        this.lockedTarget = lockedTarget;
    }

    public void performDash(GymWorld world) {
        if (isExercising() || isKnockedOut() || dashCooldown > 0) return;
        if (!stats.spendEnergy(6.0)) {
            world.spawnFloatingText(new FloatingText(x, y - 34, "Low Energy!", new Color(255, 165, 60), 0.7, false));
            return;
        }
        dashCooldown = 0.85;
        SoundFX.playDash();

        double dirAngle = facingAngle;
        if (!firstPersonMode) {
            double dx = (right ? 1 : 0) - (left ? 1 : 0);
            double dy = (down ? 1 : 0) - (up ? 1 : 0);
            if (dx != 0 || dy != 0) dirAngle = Math.atan2(dy, dx);
        } else {
            double fwd = (up ? 1 : 0) - (down ? 1 : 0);
            double str = (right ? 1 : 0) - (left ? 1 : 0);
            if (fwd != 0 || str != 0) {
                double rx = Math.cos(facingAngle) * fwd - Math.sin(facingAngle) * str;
                double ry = Math.sin(facingAngle) * fwd + Math.cos(facingAngle) * str;
                dirAngle = Math.atan2(ry, rx);
            }
        }

        world.spawnEffect(new AttackEffect(AttackEffect.EffectType.DASH_RING, x, y + 6, dirAngle, 26, new Color(110, 228, 255), 0.30));
        // Step in smooth increments so we never clip through equipment
        for (int step = 0; step < 5; step++) {
            world.moveCharacterWithCollision(this, Math.cos(dirAngle) * 18.0, Math.sin(dirAngle) * 18.0);
        }
        world.spawnEffect(new AttackEffect(AttackEffect.EffectType.DASH_RING, x, y + 6, dirAngle, 22, new Color(110, 228, 255), 0.25));
    }

    public void performFlex(GymWorld world) {
        if (isExercising() || isKnockedOut() || flexCooldown > 0) return;
        flexCooldown = 2.0;
        state = CharacterState.FLEXING;
        flexTimer = 1.05;
        stats.addPump(7.0);
        triggerAggressionGlow(0.7);
        SoundFX.playFlex();

        String[] lines = {"BEAST MODE!", "CHECK THE PUMP!", "PURE IRON!", "ALL DAY!"};
        String line = lines[(int) (Math.random() * lines.length)];
        world.spawnFloatingText(new FloatingText(x, y - 38, line, new Color(255, 215, 68), 1.25, true));
        world.spawnImpactSparks(x, y - 10, 8);

        for (GymMember m : world.getMembers()) {
            if (m.isKnockedOut()) continue;
            double d = Math.hypot(m.getX() - x, m.getY() - y);
            if (d < 150.0) {
                if (m.getPersonality() == NpcPersonality.RIVAL && !m.isHostile()) {
                    world.spawnFloatingText(new FloatingText(m.getX(), m.getY() - 38, "\"Show-off!\"", new Color(255, 110, 90), 1.2, false));
                } else if (m.getPersonality() == NpcPersonality.FRIENDLY || m.getPersonality() == NpcPersonality.GYM_BRO) {
                    stats.addRespect(1);
                    world.spawnFloatingText(new FloatingText(m.getX(), m.getY() - 38, "\"Looking huge!\"", new Color(120, 240, 165), 1.2, false));
                }
            }
        }
    }

    public void performLightPunch(GymWorld world) {
        if (isExercising() || isKnockedOut()) return;
        if (!stats.spendEnergy(3.5)) {
            world.spawnFloatingText(new FloatingText(x, y - 34, "Low Energy!", new Color(255, 165, 60), 0.8, false));
            return;
        }
        if (!firstPersonMode) {
            faceNearestTargetIfClose(world);
        }
        triggerAttack(AttackType.LIGHT_PUNCH);
        world.spawnEffect(new AttackEffect(AttackEffect.EffectType.SLASH_ARC, x, y, facingAngle, 42, new Color(130, 225, 255), 0.20));
    }

    public void performHeavyStrike(GymWorld world) {
        if (isExercising() || isKnockedOut()) return;
        if (!stats.spendEnergy(8.0)) {
            world.spawnFloatingText(new FloatingText(x, y - 34, "Low Energy!", new Color(255, 165, 60), 0.8, false));
            return;
        }
        if (!firstPersonMode) {
            faceNearestTargetIfClose(world);
        }
        triggerAttack(AttackType.HEAVY_STRIKE);
        world.spawnEffect(new AttackEffect(AttackEffect.EffectType.SLASH_ARC, x, y, facingAngle, 54, new Color(255, 168, 62), 0.26));
    }

    public void performSpecialMove(GymWorld world) {
        if (isExercising() || isKnockedOut()) return;
        if (stats.getPumpMeter() < 50.0) {
            world.spawnFloatingText(new FloatingText(x, y - 34, "Need 50% Pump!", new Color(255, 195, 64), 0.9, false));
            return;
        }
        stats.setPumpMeter(stats.getPumpMeter() - 50.0);
        if (!firstPersonMode) {
            faceNearestTargetIfClose(world);
        }
        triggerAttack(AttackType.SPECIAL_SLAM);
        world.spawnEffect(new AttackEffect(AttackEffect.EffectType.SHOCKWAVE, x, y, facingAngle, 92, new Color(255, 212, 58), 0.35));
    }

    private void faceNearestTargetIfClose(GymWorld world) {
        GymMember nearest = world.findNearestMember(x, y, 105.0, true);
        if (nearest != null) {
            facingAngle = Math.atan2(nearest.getY() - y, nearest.getX() - x);
        }
    }

    public void update(double dt, GymWorld world) {
        if (dashCooldown > 0) dashCooldown = Math.max(0, dashCooldown - dt);
        if (flexCooldown > 0) flexCooldown = Math.max(0, flexCooldown - dt);

        updateBase(dt, world);
        if (isKnockedOut() || isExercising()) {
            return;
        }

        if (firstPersonMode) {
            double turnSpeed = 2.65;
            if (turnLeft) facingAngle -= turnSpeed * dt;
            if (turnRight) facingAngle += turnSpeed * dt;
        }

        if (state != CharacterState.ATTACKING && state != CharacterState.FLEXING) {
            if (blockingInput) {
                state = CharacterState.BLOCKING;
            } else if (state == CharacterState.BLOCKING) {
                state = CharacterState.IDLE;
            }
        }

        double moveX = 0;
        double moveY = 0;

        if (firstPersonMode) {
            double fwd = (up ? 1 : 0) - (down ? 1 : 0);
            double strafe = (right ? 1 : 0) - (left ? 1 : 0);
            if (fwd != 0 || strafe != 0) {
                moveX = Math.cos(facingAngle) * fwd - Math.sin(facingAngle) * strafe;
                moveY = Math.sin(facingAngle) * fwd + Math.cos(facingAngle) * strafe;
            }
        } else {
            moveX = (right ? 1 : 0) - (left ? 1 : 0);
            moveY = (down ? 1 : 0) - (up ? 1 : 0);
        }

        if ((moveX != 0 || moveY != 0) && state != CharacterState.ATTACKING && state != CharacterState.FLEXING) {
            double len = Math.hypot(moveX, moveY);
            moveX /= len;
            moveY /= len;

            double speed = stats.getMoveSpeed() * (state == CharacterState.BLOCKING ? 0.45 : 1.0);
            vx = moveX * speed;
            vy = moveY * speed;
            if (!firstPersonMode) {
                facingAngle = Math.atan2(moveY, moveX);
            }
            walkCycle += dt * 13.0;
            if (state != CharacterState.BLOCKING) {
                state = CharacterState.MOVING;
            }
            world.moveCharacterWithCollision(this, vx * dt, vy * dt);
        } else {
            vx = 0;
            vy = 0;
            if (state == CharacterState.MOVING) {
                state = CharacterState.IDLE;
            }
        }
    }

    @Override
    protected void onDamaged(GymCharacter attacker, double finalDmg) {
        stats.addPump(8.0);
    }

    @Override
    protected void onRecoveredFromKO(GymWorld world) {
        state = CharacterState.IDLE;
        stats.setHp(stats.getMaxHp() * 0.75);
        stats.setEnergy(stats.getMaxEnergy() * 0.75);
        setPosition(world.getRecoverySpawnX(), world.getRecoverySpawnY());
        world.notifyBanner("Recovered at the Protein Lounge! Train harder and get back in the ring.");
    }
}
