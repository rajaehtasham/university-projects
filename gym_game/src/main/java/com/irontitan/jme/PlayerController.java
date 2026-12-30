package com.irontitan.jme;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

/**
 * Pure-logic player controller: camera-relative WASD movement, smooth character turning,
 * 2D-style dash burst (Space) + sprint (Shift), and collision resolution.
 */
public class PlayerController {

    public static final float PLAYER_RADIUS = 0.42f;
    public static final float WALK_SPEED = 3.8f;      // 190 px/s @ 50 px/m
    public static final float SPRINT_MULTIPLIER = 1.60f;
    public static final float SPEED_BLEND_RATE = 8.5f;
    public static final float DASH_DURATION = 0.14f;
    public static final float DASH_SPEED = 13.0f;     // ~1.82m burst matching 2D 90px dash
    public static final float DASH_COOLDOWN = 0.85f;
    public static final float TURN_SPEED = 12.0f;

    // Spawn at center-ish open area (2D: 900, 560 -> 3D: 0.0, -0.4)
    private final Vector3f position = new Vector3f(0f, 0f, -0.4f);
    private float facingYaw = FastMath.PI; // Facing -Z (into the gym)
    private float currentSpeed = WALK_SPEED;
    private float walkCycle = 0f;
    private boolean moving = false;
    private boolean sprinting = false;
    private boolean turning = false;

    private float dashTimer = 0f;
    private float dashCooldownTimer = 0f;
    private final Vector3f dashDir = new Vector3f(0f, 0f, -1f);

    public void update(float tpf,
                       boolean forward, boolean backward, boolean left, boolean right,
                       boolean sprint, boolean firstPerson,
                       float camYaw, GymCollisionWorld collision) {
        if (dashCooldownTimer > 0f) {
            dashCooldownTimer = Math.max(0f, dashCooldownTimer - tpf);
        }

        // Camera forward/right on XZ plane
        float sinYaw = FastMath.sin(camYaw);
        float cosYaw = FastMath.cos(camYaw);
        Vector3f camFwd = new Vector3f(sinYaw, 0f, cosYaw);
        Vector3f camRight = new Vector3f(-cosYaw, 0f, sinYaw);

        float fwdInput = (forward ? 1f : 0f) - (backward ? 1f : 0f);
        float rightInput = (right ? 1f : 0f) - (left ? 1f : 0f);

        Vector3f moveDir = new Vector3f(
                camFwd.x * fwdInput + camRight.x * rightInput,
                0f,
                camFwd.z * fwdInput + camRight.z * rightInput
        );

        if (dashTimer > 0f) {
            dashTimer = Math.max(0f, dashTimer - tpf);
            float stepDist = DASH_SPEED * tpf;
            // Sub-step dash for clean collision
            int subSteps = 3;
            for (int i = 0; i < subSteps; i++) {
                collision.resolveCircleMove(
                        position,
                        dashDir.x * (stepDist / subSteps),
                        dashDir.z * (stepDist / subSteps),
                        PLAYER_RADIUS
                );
            }
            moving = true;
            walkCycle += tpf * 20f;
            return;
        }

        float lenSq = moveDir.lengthSquared();
        if (lenSq > 1e-4f) {
            moveDir.normalizeLocal();
            float targetSpeed = WALK_SPEED * (sprint ? SPRINT_MULTIPLIER : 1.0f);
            currentSpeed = FastMath.interpolateLinear(Math.min(1f, SPEED_BLEND_RATE * tpf), currentSpeed, targetSpeed);
            collision.resolveCircleMove(position, moveDir.x * currentSpeed * tpf, moveDir.z * currentSpeed * tpf, PLAYER_RADIUS);

            if (!firstPerson) {
                float targetYaw = FastMath.atan2(moveDir.x, moveDir.z);
                float nextYaw = lerpAngle(facingYaw, targetYaw, Math.min(1f, TURN_SPEED * tpf));
                turning = Math.abs(nextYaw - facingYaw) > 0.02f;
                facingYaw = nextYaw;
            } else {
                turning = false;
                facingYaw = camYaw;
            }
            moving = true;
            sprinting = sprint;
            walkCycle += tpf * (sprint ? 16f : 12f);
        } else {
            moving = false;
            sprinting = false;
            turning = false;
            if (firstPerson) {
                facingYaw = camYaw;
            }
        }
    }

    public boolean triggerDash(boolean forward, boolean backward, boolean left, boolean right, float camYaw) {
        if (dashCooldownTimer > 0f || dashTimer > 0f) {
            return false;
        }
        float sinYaw = FastMath.sin(camYaw);
        float cosYaw = FastMath.cos(camYaw);
        float fwdInput = (forward ? 1f : 0f) - (backward ? 1f : 0f);
        float rightInput = (right ? 1f : 0f) - (left ? 1f : 0f);

        Vector3f dir = new Vector3f(
                sinYaw * fwdInput - cosYaw * rightInput,
                0f,
                cosYaw * fwdInput + sinYaw * rightInput
        );
        if (dir.lengthSquared() > 1e-4f) {
            dir.normalizeLocal();
            dashDir.set(dir);
        } else {
            dashDir.set(FastMath.sin(facingYaw), 0f, FastMath.cos(facingYaw));
        }

        dashTimer = DASH_DURATION;
        dashCooldownTimer = DASH_COOLDOWN;
        return true;
    }

    private float lerpAngle(float current, float target, float t) {
        float diff = target - current;
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return current + diff * t;
    }

    public Vector3f getPosition() {
        return position;
    }

    public float getFacingYaw() {
        return facingYaw;
    }

    public void facePoint(Vector3f target) {
        float dx = target.x - position.x;
        float dz = target.z - position.z;
        if (dx * dx + dz * dz > 1e-4f) {
            this.facingYaw = FastMath.atan2(dx, dz);
        }
    }

    public float getWalkCycle() {
        return walkCycle;
    }

    public boolean isMoving() {
        return moving;
    }

    public boolean isSprinting() {
        return sprinting;
    }

    public boolean isTurning() {
        return turning;
    }
}
