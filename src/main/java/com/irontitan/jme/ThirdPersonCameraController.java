package com.irontitan.jme;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;

/**
 * PUBG / Free Fire style over-the-shoulder third-person camera with FPP toggle (V),
 * clamped mouse look, smooth follow, and obstacle/wall anti-clipping.
 */
public class ThirdPersonCameraController {

    private static final float TPP_DISTANCE = 3.1f;
    private static final float TPP_MIN_DISTANCE = 0.55f;
    private static final float TPP_SHOULDER_RIGHT = 0.45f;
    private static final float TPP_PIVOT_HEIGHT = 1.48f;
    private static final float FPP_EYE_HEIGHT = 1.62f;

    private static final float MIN_PITCH_TPP = -0.35f; // ~ -20 deg
    private static final float MAX_PITCH_TPP = 1.15f;  // ~ +66 deg
    private static final float MIN_PITCH_FPP = -1.25f; // ~ -72 deg
    private static final float MAX_PITCH_FPP = 1.25f;  // ~ +72 deg

    private static final float MOUSE_SENSITIVITY = 2.2f;

    private float yaw = FastMath.PI; // Facing -Z into the gym
    private float pitch = 0.24f;
    private boolean firstPerson = false;

    private final Vector3f smoothedPivot = new Vector3f();
    private float smoothedClearance = 1.0f;
    private boolean initialized = false;

    public void onMouseLook(float dx, float dy) {
        yaw -= dx * MOUSE_SENSITIVITY;
        if (yaw > FastMath.PI) yaw -= FastMath.TWO_PI;
        if (yaw < -FastMath.PI) yaw += FastMath.TWO_PI;

        pitch += dy * MOUSE_SENSITIVITY;
        float minP = firstPerson ? MIN_PITCH_FPP : MIN_PITCH_TPP;
        float maxP = firstPerson ? MAX_PITCH_FPP : MAX_PITCH_TPP;
        pitch = FastMath.clamp(pitch, minP, maxP);
    }

    public void toggleFirstPerson() {
        firstPerson = !firstPerson;
        float minP = firstPerson ? MIN_PITCH_FPP : MIN_PITCH_TPP;
        float maxP = firstPerson ? MAX_PITCH_FPP : MAX_PITCH_TPP;
        pitch = FastMath.clamp(pitch, minP, maxP);
        smoothedClearance = 1.0f;
    }

    public boolean isFirstPerson() {
        return firstPerson;
    }

    public float getYaw() {
        return yaw;
    }

    public void update(Camera cam, Vector3f playerPos, GymCollisionWorld collision, float tpf) {
        float sinYaw = FastMath.sin(yaw);
        float cosYaw = FastMath.cos(yaw);
        float cosPitch = FastMath.cos(pitch);
        float sinPitch = FastMath.sin(pitch);

        if (firstPerson) {
            Vector3f eyePos = new Vector3f(playerPos.x, FPP_EYE_HEIGHT, playerPos.z);
            if (!initialized) {
                smoothedPivot.set(eyePos);
                initialized = true;
            } else {
                smoothedPivot.interpolateLocal(eyePos, Math.min(1f, 24f * tpf));
            }
            Vector3f lookDir = new Vector3f(cosPitch * sinYaw, -sinPitch, cosPitch * cosYaw);
            cam.setLocation(smoothedPivot);
            cam.lookAt(smoothedPivot.add(lookDir), Vector3f.UNIT_Y);
            return;
        }

        // Over-the-right-shoulder pivot
        Vector3f camRight = new Vector3f(-cosYaw, 0f, sinYaw);
        Vector3f targetPivot = new Vector3f(
                playerPos.x + camRight.x * TPP_SHOULDER_RIGHT,
                TPP_PIVOT_HEIGHT,
                playerPos.z + camRight.z * TPP_SHOULDER_RIGHT
        );

        if (!initialized) {
            smoothedPivot.set(targetPivot);
            initialized = true;
        } else {
            smoothedPivot.interpolateLocal(targetPivot, Math.min(1f, 18f * tpf));
        }

        Vector3f backDir = new Vector3f(-cosPitch * sinYaw, sinPitch, -cosPitch * cosYaw);
        Vector3f desiredCamPos = smoothedPivot.add(backDir.mult(TPP_DISTANCE));

        float targetClearance = collision.computeCameraClearance(smoothedPivot, desiredCamPos, TPP_MIN_DISTANCE);
        float blendSpeed = (targetClearance < smoothedClearance) ? 22f : 8f;
        smoothedClearance = FastMath.interpolateLinear(Math.min(1f, blendSpeed * tpf), smoothedClearance, targetClearance);

        Vector3f finalCamPos = smoothedPivot.add(backDir.mult(TPP_DISTANCE * smoothedClearance));
        cam.setLocation(finalCamPos);

        // Look slightly ahead of the shoulder pivot for PUBG / Free Fire aiming feel
        Vector3f lookTarget = smoothedPivot.add(new Vector3f(cosPitch * sinYaw, -sinPitch, cosPitch * cosYaw).mult(4.0f));
        cam.lookAt(lookTarget, Vector3f.UNIT_Y);
    }
}
