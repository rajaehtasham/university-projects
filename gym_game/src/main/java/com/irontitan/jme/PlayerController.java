package com.irontitan.jme;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

/**
 * Phase 8 Ultra-Smooth Player Locomotion Controller:
 * - Camera-relative WASD movement with responsive acceleration, natural momentum deceleration & stopping steps
 * - Actual floor-displacement-coupled stride phasing (eliminates foot sliding on accel/decel/turns/walls!)
 * - Smooth angular turning with real-time turn angular velocity & banking feedback
 * - Preserved Space dash burst, Shift athletic sprint, First-Person view, and sliding circle-AABB collision.
 */
public class PlayerController {

    public static final float PLAYER_RADIUS = 0.42f;
    public static final float WALK_SPEED = 3.8f;      // 190 px/s @ 50 px/m
    public static final float SPRINT_MULTIPLIER = 1.60f;
    public static final float MAX_RUN_SPEED = WALK_SPEED * SPRINT_MULTIPLIER;
    public static final float ACCEL_RATE = 15.5f;
    public static final float DECEL_RATE = 13.5f;
    public static final float DASH_DURATION = 0.14f;
    public static final float DASH_SPEED = 13.0f;     // ~1.82m burst matching 2D 90px dash
    public static final float DASH_COOLDOWN = 0.85f;
    public static final float TURN_SPEED_WALK = 9.5f;
    public static final float TURN_SPEED_RUN = 11.8f;

    // Spawn at center-ish open area (2D: 900, 560 -> 3D: 0.0, -0.4)
    private final Vector3f position = new Vector3f(0f, 0f, -0.4f);
    private float facingYaw = FastMath.PI; // Facing -Z (into the gym)
    private float velX = 0f;
    private float velZ = 0f;
    private float actualGroundSpeed = 0f;
    private float walkCycle = 0f;
    private float turnRateRadPerSec = 0f;
    private float accelTilt = 0f;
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
        float dt = Math.max(1e-4f, Math.min(tpf, 0.05f));
        if (dashCooldownTimer > 0f) {
            dashCooldownTimer = Math.max(0f, dashCooldownTimer - dt);
        }

        // Camera forward/right on XZ plane
        float sinYaw = FastMath.sin(camYaw);
        float cosYaw = FastMath.cos(camYaw);
        float fwdInput = (forward ? 1f : 0f) - (backward ? 1f : 0f);
        float rightInput = (right ? 1f : 0f) - (left ? 1f : 0f);

        float moveX = sinYaw * fwdInput - cosYaw * rightInput;
        float moveZ = cosYaw * fwdInput + sinYaw * rightInput;
        float prevX = position.x;
        float prevZ = position.z;
        float prevSpeed = actualGroundSpeed;

        if (dashTimer > 0f) {
            dashTimer = Math.max(0f, dashTimer - dt);
            float stepDist = DASH_SPEED * dt;
            int subSteps = 3;
            for (int i = 0; i < subSteps; i++) {
                collision.resolveCircleMove(
                        position,
                        dashDir.x * (stepDist / subSteps),
                        dashDir.z * (stepDist / subSteps),
                        PLAYER_RADIUS
                );
            }
            velX = dashDir.x * MAX_RUN_SPEED;
            velZ = dashDir.z * MAX_RUN_SPEED;
            float moved = FastMath.sqrt((position.x - prevX) * (position.x - prevX) + (position.z - prevZ) * (position.z - prevZ));
            actualGroundSpeed = moved / dt;
            walkCycle += (moved / 1.05f) * FastMath.PI;
            accelTilt = 0.85f;
            turnRateRadPerSec = FastMath.interpolateLinear(Math.min(1f, 12f * dt), turnRateRadPerSec, 0f);
            moving = true;
            sprinting = true;
            turning = false;
            return;
        }

        float lenSq = moveX * moveX + moveZ * moveZ;
        boolean hasInput = lenSq > 1e-4f;
        float desiredVelX = 0f;
        float desiredVelZ = 0f;
        if (hasInput) {
            float invLen = 1f / FastMath.sqrt(lenSq);
            moveX *= invLen;
            moveZ *= invLen;
            float targetSpeed = sprint ? MAX_RUN_SPEED : WALK_SPEED;
            desiredVelX = moveX * targetSpeed;
            desiredVelZ = moveZ * targetSpeed;
        }

        // Smooth inertial velocity blending (crisp acceleration + grounded weight deceleration)
        float blendRate = hasInput ? ACCEL_RATE : DECEL_RATE;
        float velAlpha = FastMath.clamp(1.0f - FastMath.exp(-blendRate * dt), 0f, 1f);
        velX = FastMath.interpolateLinear(velAlpha, velX, desiredVelX);
        velZ = FastMath.interpolateLinear(velAlpha, velZ, desiredVelZ);

        float velMagSq = velX * velX + velZ * velZ;
        if (!hasInput && velMagSq < 0.015f) {
            velX = 0f;
            velZ = 0f;
            velMagSq = 0f;
        }

        if (velMagSq > 1e-5f) {
            collision.resolveCircleMove(position, velX * dt, velZ * dt, PLAYER_RADIUS);
        }

        // Actual displacement moved on the floor -> zero foot sliding even against walls or during stopping!
        float dxMoved = position.x - prevX;
        float dzMoved = position.z - prevZ;
        float actualDist = FastMath.sqrt(dxMoved * dxMoved + dzMoved * dzMoved);
        float instantSpeed = actualDist / dt;
        actualGroundSpeed = FastMath.interpolateLinear(FastMath.clamp(1f - FastMath.exp(-16f * dt), 0f, 1f),
                actualGroundSpeed, instantSpeed);
        if (!hasInput && actualGroundSpeed < 0.06f) {
            actualGroundSpeed = 0f;
        }

        // Drive gait cycle directly from real ground travel divided by anatomical half-stride length
        float runRatio = FastMath.clamp((actualGroundSpeed - WALK_SPEED * 0.85f) / Math.max(0.5f, MAX_RUN_SPEED - WALK_SPEED * 0.85f), 0f, 1f);
        float halfStrideMeters = FastMath.interpolateLinear(runRatio, 0.72f, 1.06f);
        if (actualDist > 1e-5f) {
            walkCycle += (actualDist / halfStrideMeters) * FastMath.PI;
        }

        // Smooth acceleration / braking pitch lean cue
        float rawAccel = FastMath.clamp((actualGroundSpeed - prevSpeed) / (dt * 12.0f), -1f, 1f);
        accelTilt = FastMath.interpolateLinear(FastMath.clamp(1f - FastMath.exp(-9f * dt), 0f, 1f), accelTilt, rawAccel);

        // Smooth angular character turning & banking angular velocity
        float prevYaw = facingYaw;
        if (!firstPerson) {
            if (hasInput) {
                float targetYaw = FastMath.atan2(moveX, moveZ);
                float turnRate = FastMath.interpolateLinear(runRatio, TURN_SPEED_WALK, TURN_SPEED_RUN);
                float yawAlpha = FastMath.clamp(1.0f - FastMath.exp(-turnRate * dt), 0f, 1f);
                facingYaw = lerpAngle(facingYaw, targetYaw, yawAlpha);
            } else if (velMagSq > 0.25f) {
                float targetYaw = FastMath.atan2(velX, velZ);
                float yawAlpha = FastMath.clamp(1.0f - FastMath.exp(-7.0f * dt), 0f, 1f);
                facingYaw = lerpAngle(facingYaw, targetYaw, yawAlpha);
            }
        } else {
            facingYaw = camYaw;
        }

        float deltaYaw = normalizeAngle(facingYaw - prevYaw);
        float instantTurnRate = FastMath.clamp(deltaYaw / dt, -4.5f, 4.5f);
        turnRateRadPerSec = FastMath.interpolateLinear(FastMath.clamp(1f - FastMath.exp(-10f * dt), 0f, 1f),
                turnRateRadPerSec, firstPerson ? 0f : instantTurnRate);

        moving = actualGroundSpeed > 0.14f;
        sprinting = moving && (sprint || actualGroundSpeed > WALK_SPEED * 1.12f);
        turning = Math.abs(turnRateRadPerSec) > 0.45f;
    }

    public void resetMotion() {
        velX = 0f;
        velZ = 0f;
        actualGroundSpeed = 0f;
        turnRateRadPerSec = 0f;
        accelTilt = 0f;
        moving = false;
        sprinting = false;
        turning = false;
        dashTimer = 0f;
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
        return current + normalizeAngle(target - current) * t;
    }

    private float normalizeAngle(float diff) {
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return diff;
    }

    public Vector3f getPosition() {
        return position;
    }

    public float getFacingYaw() {
        return facingYaw;
    }

    public void setFacingYaw(float yaw) {
        this.facingYaw = yaw;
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

    public float getActualGroundSpeed() {
        return actualGroundSpeed;
    }

    public float getTurnRateRadPerSec() {
        return turnRateRadPerSec;
    }

    public float getAccelTilt() {
        return accelTilt;
    }

    public boolean isDashing() {
        return dashTimer > 0f;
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
