package com.irontitan.jme;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-logic collision world matching the Phase 2 3D gym walls, partitions, equipment,
 * reception desk, locker room fixtures, and boxing ring.
 * Handles circle-vs-AABB player/NPC sliding collision and camera anti-clipping raycasts.
 */
public class GymCollisionWorld {

    public static final float HALF_WIDTH = IronTitan3DApp.GYM_WIDTH * 0.5f;
    public static final float HALF_DEPTH = IronTitan3DApp.GYM_DEPTH * 0.5f;

    // Phase 5 Outdoor Street Workout Courtyard bounds (accessed seamlessly via North Entrance Doors!)
    public static final float OUTDOOR_MIN_X = -13.15f;
    public static final float OUTDOOR_MAX_X = 6.15f;
    public static final float OUTDOOR_MIN_Z = -24.10f;
    public static final float DOOR_MIN_X = -4.60f;
    public static final float DOOR_MAX_X = -2.50f;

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
        // ============================================================
        // ZONE A & C — FREE WEIGHTS & HEAVY LIFTING
        // ============================================================
        addFootprint(GymZoneBuilder.toWorldX(130), GymZoneBuilder.toWorldZ(140), 1.15f, 1.15f, 1.45f); // Bench_1
        addFootprint(GymZoneBuilder.toWorldX(250), GymZoneBuilder.toWorldZ(140), 1.15f, 1.15f, 1.45f); // Bench_2
        addFootprint(GymZoneBuilder.toWorldX(390), GymZoneBuilder.toWorldZ(120), 1.65f, 2.32f, 1.55f); // SquatRack_1
        addFootprint(GymZoneBuilder.toWorldX(350), GymZoneBuilder.toWorldZ(330), 2.30f, 0.98f, 0.78f); // DumbbellRack_1
        addFootprint(GymZoneBuilder.toWorldX(1060), GymZoneBuilder.toWorldZ(310), 1.65f, 2.32f, 1.55f); // SquatRack_2
        addFootprint(GymZoneBuilder.toWorldX(1440), GymZoneBuilder.toWorldZ(325), 2.30f, 0.98f, 0.78f); // DumbbellRack_2

        // Adjustable benches, plate trees, kettlebell rack, deadlift chalk stand
        addFootprint(-14.6f, -4.8f, 1.35f, 0.95f, 0.65f); // AdjustableBench_1 (rotated 90)
        addFootprint(14.4f, -4.6f, 1.35f, 0.65f, 0.65f);  // AdjustableBench_2
        addFootprint(-11.6f, -9.7f, 0.78f, 1.25f, 0.75f); // PlateTree_1
        addFootprint(-5.5f, -9.7f, 0.78f, 1.25f, 0.75f);  // PlateTree_2
        addFootprint(1.55f, -5.8f, 0.78f, 1.25f, 0.75f);  // PlateTree_3
        addFootprint(15.6f, -2.6f, 0.78f, 1.25f, 0.75f);  // PlateTree_4
        addFootprint(-16.8f, -2.2f, 0.65f, 0.95f, 1.48f); // KettlebellRack_1
        addFootprint(-6.02f, -10.18f, 0.45f, 1.00f, 0.45f); // Deadlift chalk stand

        // ============================================================
        // ZONE B — COMMERCIAL STRENGTH MACHINES (NE)
        // ============================================================
        addFootprint(5.4f, -9.5f, 1.05f, 2.24f, 1.55f);   // LatPulldown_1
        addFootprint(8.0f, -9.5f, 0.85f, 2.10f, 1.85f);   // SeatedCableRow_1
        addFootprint(10.8f, -9.5f, 1.05f, 1.88f, 1.45f);  // ChestPressMachine_1
        addFootprint(13.4f, -9.5f, 1.35f, 2.04f, 1.30f);  // PecDeckMachine_1
        addFootprint(16.3f, -7.8f, 0.85f, 2.38f, 3.30f);  // CableCrossover_1
        addFootprint(0.6f, -2.5f, 1.35f, 1.55f, 2.25f);   // LegPressMachine_1
        addFootprint(3.8f, -2.5f, 1.25f, 1.72f, 1.25f);   // LegExtensionMachine_1
        addFootprint(7.4f, -2.5f, 1.75f, 2.28f, 1.40f);   // SmithMachine_1
        addFootprint(11.2f, -2.5f, 1.05f, 1.94f, 1.35f);  // ShoulderPressMachine_1

        // ============================================================
        // PREMIUM RECEPTION AREA (North-Center)
        // ============================================================
        addFootprint(0.60f, -9.45f, 3.68f, 1.25f, 0.92f); // ReceptionDesk main counter
        addFootprint(2.00f, -10.30f, 0.84f, 1.10f, 1.25f); // ReceptionDesk L-return
        addFootprint(3.05f, -10.85f, 0.48f, 1.45f, 0.48f); // Water dispenser
        addFootprint(-1.95f, -8.35f, 0.56f, 1.35f, 0.40f); // Reception info stand
        addFootprint(-4.35f, -10.95f, 0.54f, 1.10f, 0.54f); // Planter W
        addFootprint(3.15f, -8.25f, 0.54f, 1.10f, 0.54f); // Planter E

        // ============================================================
        // CARDIO & GENERAL FITNESS ZONE (SW)
        // ============================================================
        addFootprint(GymZoneBuilder.toWorldX(110), GymZoneBuilder.toWorldZ(680), 0.90f, 1.38f, 1.96f); // Treadmill_1
        addFootprint(GymZoneBuilder.toWorldX(215), GymZoneBuilder.toWorldZ(680), 0.90f, 1.38f, 1.96f); // Treadmill_2
        addFootprint(GymZoneBuilder.toWorldX(335), GymZoneBuilder.toWorldZ(690), 0.65f, 1.05f, 1.08f); // SpinBike_1
        addFootprint(GymZoneBuilder.toWorldX(455), GymZoneBuilder.toWorldZ(680), 0.62f, 0.95f, 2.12f); // RowingMachine_1
        addFootprint(GymZoneBuilder.toWorldX(210), GymZoneBuilder.toWorldZ(890), 0.65f, 1.05f, 1.08f); // SpinBike_2
        addFootprint(-15.8f, 6.2f, 0.78f, 1.45f, 1.80f);  // EllipticalTrainer_1
        addFootprint(-16.8f, 9.4f, 0.58f, 1.50f, 1.20f);  // FunctionalRack_SW
        addFootprint(-5.20f, -4.40f, 0.48f, 1.10f, 0.48f); // CleaningStation_Weights
        addFootprint(-6.00f, 5.80f, 0.48f, 1.10f, 0.48f); // CleaningStation_Cardio
        addFootprint(-3.80f, -5.60f, 0.86f, 1.86f, 0.56f); // ChallengeKiosk_1

        // ============================================================
        // RECOVERY LOUNGE & DEDICATED LOCKER ROOM (South-Center)
        // ============================================================
        addFootprint(GymZoneBuilder.toWorldX(740), GymZoneBuilder.toWorldZ(720), 2.80f, 1.45f, 1.10f); // ShakeBar_1
        addFootprint(GymZoneBuilder.toWorldX(740) - 1.78f, GymZoneBuilder.toWorldZ(720) - 0.05f, 0.72f, 1.75f, 0.68f); // Fridge
        addFootprint(GymZoneBuilder.toWorldX(955), GymZoneBuilder.toWorldZ(725), 2.25f, 2.15f, 0.28f); // PhysiqueMirror_1
        // Phase 5 Cafe Bistro Tables (compact tabletop footprints leaving chair seats & aisles cleanly accessible)
        addFootprint(3.60f, 1.35f, 0.82f, 0.82f, 0.82f);  // CafeTable_1
        addFootprint(3.60f, 4.75f, 0.82f, 0.82f, 0.82f);  // CafeTable_2
        addFootprint(-3.35f, 5.45f, 0.82f, 0.82f, 0.82f); // CafeTable_3

        // Locker Room architectural partition walls (wide 3.6m entry portal X in [-1.8, +1.8] kept completely open!)
        addFootprint(-3.20f, 6.60f, 2.80f, 3.10f, 0.20f); // LockerWall_NorthLeft
        addFootprint(3.50f, 6.60f, 3.40f, 3.10f, 0.20f);  // LockerWall_NorthRight
        addFootprint(-4.60f, 9.08f, 0.20f, 3.10f, 4.95f); // LockerWall_West
        addFootprint(5.20f, 9.08f, 0.20f, 3.10f, 4.95f);  // LockerWall_East

        // Locker Room interior fixtures (clear aisles around every bank & center bench island!)
        addFootprint(0.25f, 9.05f, 2.08f, 0.50f, 0.44f);  // LockerBench_Center
        addFootprint(-4.22f, 8.45f, 0.56f, 2.00f, 3.15f); // LockerBank_1 (West wall 6-unit)
        addFootprint(-2.95f, 8.45f, 0.42f, 0.50f, 2.05f); // ChangingBench_West
        addFootprint(4.82f, 8.55f, 0.56f, 2.00f, 3.15f);  // LockerBank_East (East wall 6-unit)
        addFootprint(3.55f, 8.55f, 0.42f, 0.50f, 2.05f);  // ChangingBench_East
        addFootprint(-3.25f, 10.78f, 2.35f, 1.90f, 1.30f); // ChangingCubicles
        addFootprint(0.30f, 11.15f, 3.20f, 1.05f, 0.62f); // Grooming Vanity
        addFootprint(2.75f, 11.10f, 0.90f, 1.80f, 0.50f); // Towel Storage Rack

        // ============================================================
        // BOXING & COMBAT ZONE (SE)
        // ============================================================
        addFootprint(GymZoneBuilder.toWorldX(1280), GymZoneBuilder.toWorldZ(610), 1.05f, 2.30f, 1.05f); // HeavyBag_1
        addFootprint(GymZoneBuilder.toWorldX(1420), GymZoneBuilder.toWorldZ(610), 1.05f, 2.30f, 1.05f); // HeavyBag_2

        // Championship Boxing Ring (1240, 690, 410, 340)
        float ringW = 410.0f / 50.0f;
        float ringD = 340.0f / 50.0f;
        float ringCx = GymZoneBuilder.toWorldX(1240 + 410 * 0.5f);
        float ringCz = GymZoneBuilder.toWorldZ(690 + 340 * 0.5f);
        addFootprint(ringCx, ringCz, ringW, 1.85f, ringD);

        // ============================================================
        // NORTH PERIMETER WALL SEGMENTS FLANKING THE OPEN ENTRANCE DOORWAY
        // (Left of door X in [-18.3, -4.75], Right of door X in [-2.35, +18.3])
        // ============================================================
        addFootprint((-18.3f + -4.75f) * 0.5f, -HALF_DEPTH - 0.18f, 13.55f, 4.80f, 0.36f);
        addFootprint((-2.35f + 18.3f) * 0.5f, -HALF_DEPTH - 0.18f, 20.65f, 4.80f, 0.36f);

        // ============================================================
        // PHASE 5 OUTDOOR STREET WORKOUT COURTYARD OBSTACLES
        // ============================================================
        // Entry arch posts flanking the courtyard entrance
        addFootprint(-5.20f, -13.15f, 0.22f, 3.05f, 0.22f);
        addFootprint(-1.90f, -13.15f, 0.22f, 3.05f, 0.22f);
        // Pull-up rig vertical posts (centers left completely open so player & NPCs step directly under bar!)
        addFootprint(-1.92f, -16.8f, 0.24f, 2.42f, 0.24f);
        addFootprint(-0.48f, -16.8f, 0.24f, 2.42f, 0.24f);
        addFootprint(0.28f, -16.8f, 0.24f, 2.42f, 0.24f);
        addFootprint(1.72f, -16.8f, 0.24f, 2.42f, 0.24f);
        // Parallel dip bar side rails (compact colliders leaving entry open)
        addFootprint(3.4f, -17.55f, 0.72f, 1.24f, 0.22f);
        addFootprint(3.4f, -20.95f, 0.72f, 1.24f, 0.22f);
        // Plyo box behind bodyweight squat turf pad
        addFootprint(-9.8f, -18.55f, 0.68f, 0.58f, 0.62f);
        // Outdoor park benches
        addFootprint(-10.2f, -21.8f, 1.90f, 0.94f, 0.62f);
        addFootprint(-0.2f, -21.8f, 1.90f, 0.94f, 0.62f);
        // Courtyard tree planters
        addFootprint(-12.2f, -23.5f, 0.98f, 2.6f, 0.98f);
        addFootprint(-4.8f, -23.6f, 0.98f, 2.6f, 0.98f);
        addFootprint(2.4f, -23.6f, 0.98f, 2.6f, 0.98f);
        addFootprint(5.4f, -14.4f, 0.98f, 2.6f, 0.98f);
    }

    private void addFootprint(float cx, float cz, float width, float height, float depth) {
        obstacles.add(new BoxCollider(cx, height * 0.5f, cz, width, height, depth));
    }

    public List<BoxCollider> getObstacles() {
        return Collections.unmodifiableList(obstacles);
    }

    public static boolean isOutdoors(float z) {
        return z < -HALF_DEPTH - 0.15f;
    }

    /**
     * Returns true if a circle of the given radius centered at (x, z) lies outside walls/courtyard
     * or overlaps any static gym or outdoor obstacle.
     */
    public boolean isBlocked(float x, float z, float radius) {
        float maxZ = HALF_DEPTH - radius;
        if (z > maxZ || z < OUTDOOR_MIN_Z + radius) {
            return true;
        }
        if (z < -HALF_DEPTH) {
            // Outdoor street workout courtyard bounds
            if (x < OUTDOOR_MIN_X + radius || x > OUTDOOR_MAX_X - radius) {
                return true;
            }
        } else {
            // Indoor commercial gym bounds
            float maxX = HALF_WIDTH - radius;
            if (x < -maxX || x > maxX) {
                return true;
            }
        }
        float rSq = radius * radius;
        for (BoxCollider box : obstacles) {
            float closestX = FastMath.clamp(x, box.minX, box.maxX);
            float closestZ = FastMath.clamp(z, box.minZ, box.maxZ);
            float dx = x - closestX;
            float dz = z - closestZ;
            if (dx * dx + dz * dz < rSq) {
                return true;
            }
        }
        return false;
    }

    /**
     * Sweeps samples along the XZ segment (x1,z1)->(x2,z2) to test obstacle-free line of sight.
     */
    public boolean hasClearLine(float x1, float z1, float x2, float z2, float radius) {
        float dx = x2 - x1;
        float dz = z2 - z1;
        float dist = FastMath.sqrt(dx * dx + dz * dz);
        int steps = Math.max(2, (int) Math.ceil(dist / 0.25f));
        for (int i = 1; i < steps; i++) {
            float t = i / (float) steps;
            if (isBlocked(x1 + dx * t, z1 + dz * t, radius)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Moves a circular character (radius r) by (dx, dz) with smooth wall and obstacle sliding.
     */
    public void resolveCircleMove(Vector3f pos, float dx, float dz, float radius) {
        pos.x += dx;
        pos.z += dz;

        clampToWorldBounds(pos, radius);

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
            clampToWorldBounds(pos, radius);
        }
    }

    private void clampToWorldBounds(Vector3f pos, float radius) {
        float maxZ = HALF_DEPTH - radius;
        pos.z = FastMath.clamp(pos.z, OUTDOOR_MIN_Z + radius, maxZ);
        if (pos.z < -HALF_DEPTH) {
            pos.x = FastMath.clamp(pos.x, OUTDOOR_MIN_X + radius, OUTDOOR_MAX_X - radius);
        } else {
            float maxX = HALF_WIDTH - radius;
            pos.x = FastMath.clamp(pos.x, -maxX, maxX);
        }
    }

    /**
     * Returns the maximum safe fraction [minFrac..1.0] along the ray from pivot to desiredCamPos
     * so the camera never clips into perimeter walls, floor, ceiling, or tall equipment.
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
        boolean outside = pivot.z < -HALF_DEPTH;

        if (outside) {
            maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.x, norm.x, OUTDOOR_MAX_X - wallMargin, true));
            maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.x, norm.x, OUTDOOR_MIN_X + wallMargin, false));
            maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.z, norm.z, OUTDOOR_MIN_Z + wallMargin, false));
        } else {
            maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.x, norm.x, HALF_WIDTH - wallMargin, true));
            maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.x, norm.x, -HALF_WIDTH + wallMargin, false));
            maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.z, norm.z, HALF_DEPTH - wallMargin, true));
            // Only limit against North wall if camera is NOT looking cleanly through the glass entrance doorway!
            if (pivot.x < DOOR_MIN_X || pivot.x > DOOR_MAX_X) {
                maxAllowed = Math.min(maxAllowed, rayPlaneLimit(pivot.z, norm.z, -HALF_DEPTH + wallMargin, false));
            }
        }

        if (norm.y < -1e-5f) {
            float tFloor = (0.25f - pivot.y) / norm.y;
            if (tFloor >= 0f) {
                maxAllowed = Math.min(maxAllowed, tFloor);
            }
        }
        if (norm.y > 1e-5f && !outside) {
            float tCeil = (4.45f - pivot.y) / norm.y;
            if (tCeil >= 0f) {
                maxAllowed = Math.min(maxAllowed, tCeil);
            }
        }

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
