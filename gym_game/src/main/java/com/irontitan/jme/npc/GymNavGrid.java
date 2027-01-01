package com.irontitan.jme.npc;

import com.irontitan.jme.GymCollisionWorld;
import com.irontitan.jme.IronTitan3DApp;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * 2D navigation grid (NavMesh equivalent) baked directly from GymCollisionWorld obstacles.
 * Provides fast 8-connected A* pathfinding with corner-cutting prevention, line-of-sight
 * string-pulling, semantic gym zones, and entrance/exit portal landmarks.
 */
public final class GymNavGrid {

    public enum NavZone {
        ENTRANCE,
        RECEPTION,
        FREE_WEIGHTS,
        DUMBBELL_AREA,
        STRENGTH_MACHINES,
        CARDIO_SECTION,
        RESTING_LOUNGE,
        COMBAT_ZONE,
        OUTDOOR_STREET_WORKOUT
    }

    // Main double-glass entrance door portal landmarks (North Wall, X = -3.55)
    public static final Vector3f ENTRANCE_OUTSIDE = new Vector3f(-3.55f, 0f, -12.65f);
    public static final Vector3f ENTRANCE_DOOR_THRESHOLD = new Vector3f(-3.55f, 0f, -11.55f);
    public static final Vector3f ENTRANCE_WELCOME_MAT = new Vector3f(-3.55f, 0f, -10.35f);
    public static final Vector3f RECEPTION_CHECKIN = new Vector3f(-1.25f, 0f, -8.25f);
    public static final Vector3f OUTDOOR_PARK_CENTER = new Vector3f(-3.55f, 0f, -17.50f);

    private static final float CELL_SIZE = 0.40f;
    private static final float HALF_W = IronTitan3DApp.GYM_WIDTH * 0.5f;
    private static final float GRID_MIN_Z = -24.40f; // Includes Outdoor Street Workout Park!
    private static final float GRID_MAX_Z = IronTitan3DApp.GYM_DEPTH * 0.5f; // +11.60f
    private static final float NAV_AGENT_CLEARANCE = 0.44f;

    private final int cols;
    private final int rows;
    private final boolean[] walkable;
    private final GymCollisionWorld collision;
    private final Map<NavZone, List<Vector3f>> zoneWaypoints = new EnumMap<>(NavZone.class);

    // Scratch arrays reused across A* calls (single-threaded update loop -> zero GC pressure)
    private final float[] gScore;
    private final int[] parent;
    private final int[] visitStamp;
    private int currentStamp = 1;

    private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DZ = {0, 0, 1, -1, 1, -1, 1, -1};
    private static final float[] DCOST = {1f, 1f, 1f, 1f, 1.4142135f, 1.4142135f, 1.4142135f, 1.4142135f};

    public GymNavGrid(GymCollisionWorld collision) {
        this.collision = collision;
        this.cols = Math.round(IronTitan3DApp.GYM_WIDTH / CELL_SIZE);
        this.rows = Math.round((GRID_MAX_Z - GRID_MIN_Z) / CELL_SIZE);
        int total = cols * rows;
        this.walkable = new boolean[total];
        this.gScore = new float[total];
        this.parent = new int[total];
        this.visitStamp = new int[total];

        bakeWalkableCells();
        buildSemanticZoneWaypoints();
    }

    private void bakeWalkableCells() {
        for (int r = 0; r < rows; r++) {
            float wz = rowToWorldZ(r);
            for (int c = 0; c < cols; c++) {
                float wx = colToWorldX(c);
                walkable[r * cols + c] = !collision.isBlocked(wx, wz, NAV_AGENT_CLEARANCE);
            }
        }
        // Guarantee entrance doorway corridor connecting Reception <-> Outdoor Street Workout Courtyard is cleanly navigable!
        carveWalkableRect(-4.25f, -13.60f, -2.85f, -9.60f);
        // Guarantee locker room entry portal archway is cleanly navigable
        carveWalkableRect(-1.35f, 6.10f, 1.35f, 7.20f);
    }

    private void carveWalkableRect(float minX, float minZ, float maxX, float maxZ) {
        int c0 = clampCol(worldToCol(minX));
        int c1 = clampCol(worldToCol(maxX));
        int r0 = clampRow(worldToRow(minZ));
        int r1 = clampRow(worldToRow(maxZ));
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                if (!collision.isBlocked(colToWorldX(c), rowToWorldZ(r), 0.34f)) {
                    walkable[r * cols + c] = true;
                }
            }
        }
    }

    private void buildSemanticZoneWaypoints() {
        for (NavZone z : NavZone.values()) {
            zoneWaypoints.put(z, new ArrayList<>());
        }

        // Sample well-spaced interior waypoints every 3 cells (1.2m) and classify by gym zone
        for (int r = 2; r < rows - 2; r += 3) {
            float wz = rowToWorldZ(r);
            for (int c = 2; c < cols - 2; c += 3) {
                if (!walkable[r * cols + c]) {
                    continue;
                }
                // Prefer open spots whose cardinal neighbors are also walkable (prevents tight wall hugging)
                if (!isWalkableCell(c - 1, r) || !isWalkableCell(c + 1, r)
                        || !isWalkableCell(c, r - 1) || !isWalkableCell(c, r + 1)) {
                    continue;
                }
                float wx = colToWorldX(c);
                NavZone zone = classifyZone(wx, wz);
                zoneWaypoints.get(zone).add(new Vector3f(wx, 0f, wz));
            }
        }

        // Ensure Entrance & Reception always have crisp social/waiting anchors
        zoneWaypoints.get(NavZone.ENTRANCE).add(new Vector3f(-3.55f, 0f, -9.85f));
        zoneWaypoints.get(NavZone.ENTRANCE).add(new Vector3f(-2.75f, 0f, -9.10f));
        zoneWaypoints.get(NavZone.RECEPTION).add(new Vector3f(-1.20f, 0f, -7.85f));
        zoneWaypoints.get(NavZone.RECEPTION).add(new Vector3f(0.55f, 0f, -7.75f));
        zoneWaypoints.get(NavZone.RECEPTION).add(new Vector3f(2.15f, 0f, -7.85f));
    }

    public NavZone classifyZone(float wx, float wz) {
        if (wz < -11.6f) {
            return NavZone.OUTDOOR_STREET_WORKOUT;
        }
        if (wx >= -4.8f && wx <= -2.2f && wz <= -8.6f) {
            return NavZone.ENTRANCE;
        }
        if (wx >= -4.65f && wx <= 3.65f && wz <= -6.8f) {
            return NavZone.RECEPTION;
        }
        if (wz < -0.5f) {
            if (wx < -4.5f) {
                if (wz > -6.5f && wx > -14.2f) {
                    return NavZone.DUMBBELL_AREA;
                }
                return NavZone.FREE_WEIGHTS;
            }
            if (wx > 8.2f && wz > -6.4f) {
                return NavZone.DUMBBELL_AREA;
            }
            return NavZone.STRENGTH_MACHINES;
        }
        if (wx < -5.2f) {
            return NavZone.CARDIO_SECTION;
        }
        if (wx <= 5.4f) {
            return NavZone.RESTING_LOUNGE;
        }
        return NavZone.COMBAT_ZONE;
    }

    public Vector3f pickRandomPointInZone(NavZone zone, Random rng) {
        List<Vector3f> pts = zoneWaypoints.get(zone);
        if (pts == null || pts.isEmpty()) {
            return new Vector3f(0f, 0f, -0.5f);
        }
        return pts.get(rng.nextInt(pts.size())).clone();
    }

    public Vector3f pickSocialSpotNear(Vector3f origin, Random rng) {
        NavZone zone = classifyZone(origin.x, origin.z);
        List<Vector3f> pts = zoneWaypoints.get(zone);
        if (pts != null && !pts.isEmpty()) {
            Vector3f best = null;
            float bestScore = Float.MAX_VALUE;
            for (int i = 0; i < 8; i++) {
                Vector3f cand = pts.get(rng.nextInt(pts.size()));
                float d = cand.distance(origin);
                if (d >= 1.2f && d <= 7.5f && d < bestScore) {
                    bestScore = d;
                    best = cand;
                }
            }
            if (best != null) {
                return best.clone();
            }
        }
        return findNearestWalkable(origin.x, origin.z);
    }

    public Vector3f findNearestWalkable(float wx, float wz) {
        int sc = clampCol(worldToCol(wx));
        int sr = clampRow(worldToRow(wz));
        if (walkable[sr * cols + sc]) {
            return new Vector3f(colToWorldX(sc), 0f, rowToWorldZ(sr));
        }
        for (int radius = 1; radius <= 12; radius++) {
            int bestC = -1, bestR = -1;
            float bestDistSq = Float.MAX_VALUE;
            for (int dr = -radius; dr <= radius; dr++) {
                for (int dc = -radius; dc <= radius; dc++) {
                    if (Math.abs(dr) != radius && Math.abs(dc) != radius) {
                        continue;
                    }
                    int nc = sc + dc;
                    int nr = sr + dr;
                    if (isWalkableCell(nc, nr)) {
                        float cx = colToWorldX(nc);
                        float cz = rowToWorldZ(nr);
                        float d2 = (cx - wx) * (cx - wx) + (cz - wz) * (cz - wz);
                        if (d2 < bestDistSq) {
                            bestDistSq = d2;
                            bestC = nc;
                            bestR = nr;
                        }
                    }
                }
            }
            if (bestC >= 0) {
                return new Vector3f(colToWorldX(bestC), 0f, rowToWorldZ(bestR));
            }
        }
        return new Vector3f(0f, 0f, -0.5f);
    }

    /**
     * Computes a smoothed obstacle-free path from start to goal on the gym floor.
     * Returns an empty list only if the goal is completely unreachable.
     */
    public List<Vector3f> findPath(Vector3f start, Vector3f goal) {
        List<Vector3f> result = new ArrayList<>();

        // Fast direct line-of-sight check first
        if (!collision.isBlocked(goal.x, goal.z, 0.36f)
                && collision.hasClearLine(start.x, start.z, goal.x, goal.z, NAV_AGENT_CLEARANCE)) {
            result.add(new Vector3f(goal.x, 0f, goal.z));
            return result;
        }

        Vector3f safeStart = findNearestWalkable(start.x, start.z);
        Vector3f safeGoal = findNearestWalkable(goal.x, goal.z);
        int startC = clampCol(worldToCol(safeStart.x));
        int startR = clampRow(worldToRow(safeStart.z));
        int goalC = clampCol(worldToCol(safeGoal.x));
        int goalR = clampRow(worldToRow(safeGoal.z));

        int startIdx = startR * cols + startC;
        int goalIdx = goalR * cols + goalC;
        if (startIdx == goalIdx) {
            result.add(new Vector3f(safeGoal.x, 0f, safeGoal.z));
            return result;
        }

        currentStamp++;
        if (currentStamp == Integer.MAX_VALUE) {
            Arrays.fill(visitStamp, 0);
            currentStamp = 1;
        }
        final int stamp = currentStamp;

        PriorityQueue<long[]> open = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        gScore[startIdx] = 0f;
        parent[startIdx] = -1;
        visitStamp[startIdx] = stamp;
        open.add(new long[]{Float.floatToIntBits(heuristic(startC, startR, goalC, goalR)), startIdx});

        boolean found = false;
        int expansions = 0;
        final int maxExpansions = 4200;

        while (!open.isEmpty() && expansions < maxExpansions) {
            long[] top = open.poll();
            int curIdx = (int) top[1];
            if (curIdx == goalIdx) {
                found = true;
                break;
            }
            expansions++;

            int cc = curIdx % cols;
            int cr = curIdx / cols;
            float curG = gScore[curIdx];

            for (int d = 0; d < 8; d++) {
                int nc = cc + DX[d];
                int nr = cr + DZ[d];
                if (!isWalkableCell(nc, nr)) {
                    continue;
                }
                // Prevent diagonal corner cutting around equipment colliders
                if (d >= 4 && (!isWalkableCell(cc + DX[d], cr) || !isWalkableCell(cc, cr + DZ[d]))) {
                    continue;
                }
                int nIdx = nr * cols + nc;
                float tentativeG = curG + DCOST[d];
                if (visitStamp[nIdx] != stamp || tentativeG < gScore[nIdx]) {
                    visitStamp[nIdx] = stamp;
                    gScore[nIdx] = tentativeG;
                    parent[nIdx] = curIdx;
                    float f = tentativeG + heuristic(nc, nr, goalC, goalR);
                    open.add(new long[]{encodeSortableFloat(f), nIdx});
                }
            }
        }

        if (!found) {
            return result;
        }

        // Reconstruct raw cell centers from start -> goal
        List<Vector3f> raw = new ArrayList<>();
        int trace = goalIdx;
        while (trace != -1 && trace != startIdx) {
            raw.add(new Vector3f(colToWorldX(trace % cols), 0f, rowToWorldZ(trace / cols)));
            trace = parent[trace];
        }
        // Reverse in place
        for (int i = 0, j = raw.size() - 1; i < j; i++, j--) {
            Vector3f tmp = raw.get(i);
            raw.set(i, raw.get(j));
            raw.set(j, tmp);
        }

        // Append exact goal point if unobstructed from last nav cell
        if (!collision.isBlocked(goal.x, goal.z, 0.34f)) {
            raw.add(new Vector3f(goal.x, 0f, goal.z));
        }

        // String-pulling smooth pass so NPCs walk naturally in smooth diagonals instead of jagged zig-zags
        return smoothPath(start, raw);
    }

    private List<Vector3f> smoothPath(Vector3f start, List<Vector3f> raw) {
        if (raw.size() <= 2) {
            return raw;
        }
        List<Vector3f> smoothed = new ArrayList<>();
        Vector3f anchor = start;
        int idx = 0;
        while (idx < raw.size()) {
            int furthest = idx;
            for (int probe = raw.size() - 1; probe > idx; probe--) {
                Vector3f candidate = raw.get(probe);
                if (collision.hasClearLine(anchor.x, anchor.z, candidate.x, candidate.z, NAV_AGENT_CLEARANCE)) {
                    furthest = probe;
                    break;
                }
            }
            Vector3f chosen = raw.get(furthest);
            smoothed.add(chosen);
            anchor = chosen;
            idx = furthest + 1;
        }
        return smoothed;
    }

    private static float heuristic(int c1, int r1, int c2, int r2) {
        int dx = Math.abs(c1 - c2);
        int dz = Math.abs(r1 - r2);
        return (dx + dz) + (1.4142135f - 2.0f) * Math.min(dx, dz);
    }

    private static long encodeSortableFloat(float f) {
        return Float.floatToRawIntBits(Math.max(0f, f)) & 0xFFFFFFFFL;
    }

    private boolean isWalkableCell(int c, int r) {
        return c >= 0 && c < cols && r >= 0 && r < rows && walkable[r * cols + c];
    }

    private int worldToCol(float wx) {
        return (int) Math.floor((wx + HALF_W) / CELL_SIZE);
    }

    private int worldToRow(float wz) {
        return (int) Math.floor((wz - GRID_MIN_Z) / CELL_SIZE);
    }

    private int clampCol(int c) {
        return Math.max(0, Math.min(cols - 1, c));
    }

    private int clampRow(int r) {
        return Math.max(0, Math.min(rows - 1, r));
    }

    private float colToWorldX(int c) {
        return -HALF_W + (c + 0.5f) * CELL_SIZE;
    }

    private float rowToWorldZ(int r) {
        return GRID_MIN_Z + (r + 0.5f) * CELL_SIZE;
    }
}
