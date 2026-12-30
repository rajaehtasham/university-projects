package com.irontitan.jme;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-logic collision world matching the 3D gym walls, equipment, and boxing ring.
 * Handles circle-vs-AABB player sliding collision and camera anti-clipping raycasts.
 */
public class GymCollisionWorld {

    public static final float HALF_WIDTH = IronTitan3DApp.GYM_WIDTH * 0.5f;
    public static final float HALF_DEPTH = IronTitan3DApp.GYM_DEPTH * 0.5f;

    public static final class BoxCollider {
        public final float minX, maxX, minY, maxY, minZ, maxZ;

        public BoxCollider(float cx, float cy, float cz, float width, float height, float depth) {
            this.minX = cx - width * 0.5f;
            this.maxX = cx + width * 0.5f;
            this.minY = cy - height * 0.5f;
            this.maxY = cy + height * 0.5f;
            this.minZ = cz - depth * 0.5f;
            this.maxZ = cz + depth * 0.5f;
        }
    }

    private final List<BoxCollider> obstacles = new ArrayList<>();

    public GymCollisionWorld() {
        populateEquipmentColliders();
    }

    private void populateEquipmentColliders() {
        // Weights area
        addFootprint(GymZoneBuilder.toWorldX(390), GymZoneBuilder.toWorldZ(120), 1.6f, 2.2f, 1.4f);
        addFootprint(GymZoneBuilder.toWorldX(350), GymZoneBuilder.toWorldZ(330), 2.1f, 0.9f, 0.7f);
        addFootprint(GymZoneBuilder.toWorldX(130), GymZoneBuilder.toWorldZ(140), 1.1f, 1.1f, 1.4f);
        addFootprint(GymZoneBuilder.toWorldX(250), GymZoneBuilder.toWorldZ(140), 1.1f, 1.1f, 1.4f);
        addFootprint(GymZoneBuilder.toWorldX(1060), GymZoneBuilder.toWorldZ(310), 1.6f, 2.2f, 1.4f);
        addFootprint(GymZoneBuilder.toWorldX(1440), GymZoneBuilder.toWorldZ(325), 2.1f, 0.9f, 0.7f);

        // Cardio zone
        addFootprint(GymZoneBuilder.toWorldX(110), GymZoneBuilder.toWorldZ(680), 0.9f, 1.3f, 1.8f);
        addFootprint(GymZoneBuilder.toWorldX(215), GymZoneBuilder.toWorldZ(680), 0.9f, 1.3f, 1.8f);
        addFootprint(GymZoneBuilder.toWorldX(335), GymZoneBuilder.toWorldZ(690), 0.7f, 1.0f, 1.1f);
        addFootprint(GymZoneBuilder.toWorldX(455), GymZoneBuilder.toWorldZ(680), 0.6f, 0.7f, 2.1f);
        addFootprint(GymZoneBuilder.toWorldX(210), GymZoneBuilder.toWorldZ(890), 0.7f, 1.0f, 1.1f);

        // Recovery & Locker lounge
        addFootprint(GymZoneBuilder.toWorldX(740), GymZoneBuilder.toWorldZ(720), 2.6f, 1.3f, 1.1f);
        addFootprint(GymZoneBuilder.toWorldX(955), GymZoneBuilder.toWorldZ(725), 2.2f, 2.1f, 0.3f);
        addFootprint(GymZoneBuilder.toWorldX(910), GymZoneBuilder.toWorldZ(1030), 2.8f, 1.9f, 1.2f);

        // Boxing & Combat zone
        addFootprint(GymZoneBuilder.toWorldX(1280), GymZoneBuilder.toWorldZ(610), 1.0f, 2.3f, 1.0f);
        addFootprint(GymZoneBuilder.toWorldX(1420), GymZoneBuilder.toWorldZ(610), 1.0f, 2.3f, 1.0f);

        // Sparring / Boxing Ring (1240, 690, 410, 340)
        float ringW = 410.0f / 50.0f;
        float ringD = 340.0f / 50.0f;
        float ringCx = GymZoneBuilder.toWorldX(1240 + 410 * 0.5f);
        float ringCz = GymZoneBuilder.toWorldZ(690 + 340 * 0.5f);
        addFootprint(ringCx, ringCz, ringW, 1.8f, ringD);
    }

    private void addFootprint(float cx, float cz, float width, float height, float depth) {
        obstacles.add(new BoxCollider(cx, height * 0.5f, cz, width, height, depth));
    }

    /**
     * Moves a circular character (radius r) by (dx, dz) with smooth wall and obstacle sliding.
     */
    public void resolveCircleMove(Vector3f pos, float dx, float dz, float radius) {
        pos.x += dx;
        pos.z += dz;

        // Clamp inside gym perimeter walls
        float maxX = HALF_WIDTH - radius;
        float maxZ = HALF_DEPTH - radius;
        pos.x = FastMath.clamp(pos.x, -maxX, maxX);
        pos.z = FastMath.clamp(pos.z, -maxZ, maxZ);

        // Resolve circle-vs-AABB overlaps
        for (int pass = 0; pass < 2; pass++) {
            for (BoxCollider box : obstacles) {
                float closestX = FastMath.clamp(pos.x, box.minX, box.maxX);
                float closestZ = FastMath.clamp(pos.z, box.minZ, box.maxZ);
                float distX = pos.x - closestX;
                float distZ = pos.z - closestZ;
                float distSq = distX * distX + distZ * distZ;

                if (distSq < radius * radius) {
                    if (distSq > 1e-6f) {
                        float dist = FastMath.sqrt(distSq);
                        float push = radius - dist;
                        pos.x += (distX / dist) * push;
                        pos.z += (distZ / dist) * push;
                    } else {
                        // Center is inside AABB: push out along shallowest axis
                        float leftPen = pos.x - box.minX;
                        float rightPen = box.maxX - pos.x;
                        float topPen = pos.z - box.minZ;
                        float botPen = box.maxZ - pos.z;
                        float minPen = Math.min(Math.min(leftPen, rightPen), Math.min(topPen, botPen));
                        if (minPen == leftPen) pos.x = box.minX - radius;
                        else if (minPen == rightPen) pos.x = box.maxX + radius;
                        else if (minPen == topPen) pos.z = box.minZ - radius;
                        else pos.z = box.maxZ + radius;
                    }
                }
            }
            pos.x = FastMath.clamp(pos.x, -maxX, maxX);
            pos.z = FastMath.clamp(pos.z, -maxZ, maxZ);
        }
    }

    /**
     * Returns the maximum safe fraction [minFrac..1.0] along the ray from pivot to desiredCamPos
     * so the camera never clips into perimeter walls, floor, or tall equipment.
     */
    public float computeCameraClearance(Vector3f pivot, Vector3f desiredCamPos, float minDist) {
        Vector3f dir = desiredCamPos.subtract(pivot);
        float totalDist = dir.length();
        if (totalDist < 0.001f) {
            return 1.0f;
        }
        Vector3f norm = dir.divide(totalDist);
        float maxAllowed = totalDist;
        float wallMargin = 0.25f;

        // Check perimeter walls
        maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.x, norm.x, HALF_WIDTH - wallMargin, true));
        maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.x, norm.x, -HALF_WIDTH + wallMargin, false));
        maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.z, norm.z, HALF_DEPTH - wallMargin, true));
        maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.z, norm.z, -HALF_DEPTH + wallMargin, false));

        // Check floor (keep camera above y = 0.25)
        if (norm.y < -1e-5f) {
            float tFloor = (0.25f - pivot.y) / norm.y;
            if (tFloor >= 0f) {
                maxAllowed = Math.min(maxAllowed, tFloor);
            }
        }

        // Check equipment AABBs
        for (BoxCollider box : obstacles) {
            float hit = intersectRayAABB(pivot, norm, maxAllowed, box);
            if (hit >= 0f) {
                maxAllowed = Math.min(maxAllowed, Math.max(minDist, hit - 0.18f));
            }
        }

        maxAllowed = FastMath.clamp(maxAllowed, minDist, totalDist);
        return maxAllowed / totalDist;
    }

    private float rayPlaneLimit(float origin, float dirComp, float bound, boolean positiveSide) {
        if (positiveSide && dirComp > 1e-5f) {
            float t = (bound - origin) / dirComp;
            return t >= 0f ? t : Float.POSITIVE_INFINITY;
        }
        if (!positiveSide && dirComp < -1e-5f) {
            float t = (bound - origin) / dirComp;
            return t >= 0f ? t : Float.POSITIVE_INFINITY;
        }
        return Float.POSITIVE_INFINITY;
    }

    private float intersectRayAABB(Vector3f o, Vector3f d, float maxT, BoxCollider b) {
        float tmin = 0f;
        float tmax = maxT;

        float[] origins = {o.x, o.y, o.z};
        float[] dirs = {d.x, d.y, d.z};
        float[] mins = {b.minX, b.minY, b.minZ};
        float[] maxs = {b.maxX, b.maxY, b.maxZ};

        for (int i = 0; i < 3; i++) {
            if (Math.abs(dirs[i]) < 1e-6f) {
                if (origins[i] < mins[i] || origins[i] > maxs[i]) {
                    return -1f;
                }
            } else {
                float invD = 1.0f / dirs[i];
                float t1 = (mins[i] - origins[i]) * invD;
                float t2 = (maxs[i] - origins[i]) * invD;
                if (t1 > t2) {
                    float tmp = t1;
                    t1 = t2;
                    t2 = tmp;
                }
                tmin = Math.max(tmin, t1);
                tmax = Math.min(tmax, t2);
                if (tmin > tmax) {
                    return -1f;
                }
            }
        }
        return tmin;
    }
}
