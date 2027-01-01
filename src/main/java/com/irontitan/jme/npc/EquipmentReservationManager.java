package com.irontitan.jme.npc;

import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.npc.GymActivitySpot.PropKind;
import com.irontitan.jme.npc.GymActivitySpot.SpotCategory;
import com.irontitan.jme.npc.GymNavGrid.NavZone;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Global equipment & seat reservation registry for Iron Titan Gym.
 * Prevents NPCs and the player from double-occupying any workout station, bench,
 * cardio machine, cafe stool, or resting mat, and maps every spot to exact physical alignment.
 */
public final class EquipmentReservationManager {

    public static final String PLAYER_ID = "PLAYER";

    private final List<GymActivitySpot> allSpots = new ArrayList<>();
    private final Map<String, GymActivitySpot> byId = new HashMap<>();
    private final Map<String, String> reservations = new HashMap<>(); // spotId -> occupantId

    public EquipmentReservationManager() {
        populateAllGymSpots();
    }

    private void populateAllGymSpots() {
        // ============================================================
        // WEIGHTLIFTING STATIONS (Bench Press, Squats, Dumbbells, Deadlift, Smith)
        // ============================================================
        float b1x = GymZoneBuilder.toWorldX(130);
        float b1z = GymZoneBuilder.toWorldZ(140);
        addSpot(new GymActivitySpot(
                "Bench_1", "Bench Press #1", "Bench_1", SpotCategory.WEIGHTLIFTING, NavZone.FREE_WEIGHTS,
                new Vector3f(b1x - 0.85f, 0f, b1z + 0.35f),
                new Vector3f(b1x, 0.56f, b1z + 1.32f),
                new Vector3f(b1x - 1.35f, 0f, b1z + 1.65f),
                0f, -FastMath.HALF_PI, AnimState.BENCH_PRESS, AnimState.BENCH_PRESS,
                PropKind.BARBELL_HANDS, true
        ));

        float b2x = GymZoneBuilder.toWorldX(250);
        float b2z = GymZoneBuilder.toWorldZ(140);
        addSpot(new GymActivitySpot(
                "Bench_2", "Bench Press #2", "Bench_2", SpotCategory.WEIGHTLIFTING, NavZone.FREE_WEIGHTS,
                new Vector3f(b2x - 0.85f, 0f, b2z + 0.35f),
                new Vector3f(b2x, 0.56f, b2z + 1.32f),
                new Vector3f(b2x + 0.95f, 0f, b2z + 1.65f),
                0f, -FastMath.HALF_PI, AnimState.BENCH_PRESS, AnimState.BENCH_PRESS,
                PropKind.BARBELL_HANDS, true
        ));

        float sq1x = GymZoneBuilder.toWorldX(390);
        float sq1z = GymZoneBuilder.toWorldZ(120);
        addSpot(new GymActivitySpot(
                "SquatRack_1", "Squat Rack #1", "SquatRack_1", SpotCategory.WEIGHTLIFTING, NavZone.FREE_WEIGHTS,
                new Vector3f(sq1x, 0f, sq1z + 1.40f),
                new Vector3f(sq1x, 0f, sq1z + 0.65f),
                new Vector3f(sq1x + 0.90f, 0f, sq1z + 2.05f),
                0f, 0f, AnimState.SQUAT, AnimState.SQUAT,
                PropKind.BARBELL_SHOULDERS, false
        ));

        float sq2x = GymZoneBuilder.toWorldX(1060);
        float sq2z = GymZoneBuilder.toWorldZ(310);
        addSpot(new GymActivitySpot(
                "SquatRack_2", "Squat Rack #2", "SquatRack_2", SpotCategory.WEIGHTLIFTING, NavZone.STRENGTH_MACHINES,
                new Vector3f(sq2x, 0f, sq2z + 1.40f),
                new Vector3f(sq2x, 0f, sq2z + 0.65f),
                new Vector3f(sq2x - 0.95f, 0f, sq2z + 2.05f),
                0f, 0f, AnimState.SQUAT, AnimState.SQUAT,
                PropKind.BARBELL_SHOULDERS, false
        ));

        float db1x = GymZoneBuilder.toWorldX(350);
        float db1z = GymZoneBuilder.toWorldZ(330);
        addSpot(new GymActivitySpot(
                "DumbbellRack_1", "Dumbbell Curls (West)", "DumbbellRack_1", SpotCategory.WEIGHTLIFTING, NavZone.DUMBBELL_AREA,
                new Vector3f(db1x - 0.45f, 0f, db1z + 1.35f),
                new Vector3f(db1x - 0.45f, 0f, db1z + 1.20f),
                new Vector3f(db1x - 1.45f, 0f, db1z + 1.80f),
                FastMath.PI, 0f, AnimState.BICEP_CURL, AnimState.SHOULDER_PRESS,
                PropKind.DUMBBELLS_BOTH, false
        ));
        addSpot(new GymActivitySpot(
                "DumbbellRack_1_Press", "Dumbbell Shoulder Press (West)", "DumbbellRack_1_Press", SpotCategory.WEIGHTLIFTING, NavZone.DUMBBELL_AREA,
                new Vector3f(db1x + 0.65f, 0f, db1z + 1.35f),
                new Vector3f(db1x + 0.65f, 0f, db1z + 1.20f),
                new Vector3f(db1x + 1.55f, 0f, db1z + 1.75f),
                FastMath.PI, 0f, AnimState.SHOULDER_PRESS, AnimState.BICEP_CURL,
                PropKind.DUMBBELLS_BOTH, false
        ));

        float db2x = GymZoneBuilder.toWorldX(1440);
        float db2z = GymZoneBuilder.toWorldZ(325);
        addSpot(new GymActivitySpot(
                "DumbbellRack_2", "Dumbbell Curls (East)", "DumbbellRack_2", SpotCategory.WEIGHTLIFTING, NavZone.DUMBBELL_AREA,
                new Vector3f(db2x - 0.45f, 0f, db2z + 1.35f),
                new Vector3f(db2x - 0.45f, 0f, db2z + 1.20f),
                new Vector3f(db2x - 1.40f, 0f, db2z + 1.80f),
                FastMath.PI, 0f, AnimState.BICEP_CURL, AnimState.SHOULDER_PRESS,
                PropKind.DUMBBELLS_BOTH, false
        ));
        addSpot(new GymActivitySpot(
                "DumbbellRack_2_Press", "Dumbbell Shoulder Press (East)", "DumbbellRack_2_Press", SpotCategory.WEIGHTLIFTING, NavZone.DUMBBELL_AREA,
                new Vector3f(db2x + 0.65f, 0f, db2z + 1.35f),
                new Vector3f(db2x + 0.65f, 0f, db2z + 1.20f),
                new Vector3f(db2x + 1.50f, 0f, db2z + 1.80f),
                FastMath.PI, 0f, AnimState.SHOULDER_PRESS, AnimState.BICEP_CURL,
                PropKind.DUMBBELLS_BOTH, false
        ));

        addSpot(new GymActivitySpot(
                "DeadliftPlatform_1", "Olympic Deadlift Platform", "DeadliftPlatform_1", SpotCategory.WEIGHTLIFTING, NavZone.FREE_WEIGHTS,
                new Vector3f(-7.2f, 0f, -7.85f),
                new Vector3f(-7.2f, 0.062f, -9.45f),
                new Vector3f(-7.2f, 0f, -7.25f),
                0f, 0f, AnimState.DEADLIFT, AnimState.DEADLIFT,
                PropKind.BARBELL_HANDS, false
        ));

        addSpot(new GymActivitySpot(
                "SmithMachine_1", "Smith Machine", "SmithMachine_1", SpotCategory.WEIGHTLIFTING, NavZone.STRENGTH_MACHINES,
                new Vector3f(7.4f, 0f, -4.05f),
                new Vector3f(7.4f, 0f, -2.95f),
                new Vector3f(6.2f, 0f, -4.25f),
                FastMath.PI, 0f, AnimState.SQUAT, AnimState.SHOULDER_PRESS,
                PropKind.NONE, false
        ));

        // ============================================================
        // CARDIO STATIONS (Treadmills, Spin Bikes, Rower, Elliptical)
        // ============================================================
        float tm1x = GymZoneBuilder.toWorldX(110);
        float tm1z = GymZoneBuilder.toWorldZ(680);
        addSpot(new GymActivitySpot(
                "Treadmill_1", "Pro Treadmill #1", "Treadmill_1", SpotCategory.CARDIO, NavZone.CARDIO_SECTION,
                new Vector3f(tm1x, 0f, tm1z + 1.48f),
                new Vector3f(tm1x, 0.18f, tm1z + 0.22f),
                new Vector3f(tm1x + 0.90f, 0f, tm1z + 1.85f),
                FastMath.PI, 0f, AnimState.RUNNING, AnimState.WALKING,
                PropKind.NONE, false
        ));

        float tm2x = GymZoneBuilder.toWorldX(215);
        float tm2z = GymZoneBuilder.toWorldZ(680);
        addSpot(new GymActivitySpot(
                "Treadmill_2", "Pro Treadmill #2", "Treadmill_2", SpotCategory.CARDIO, NavZone.CARDIO_SECTION,
                new Vector3f(tm2x, 0f, tm2z + 1.48f),
                new Vector3f(tm2x, 0.18f, tm2z + 0.22f),
                new Vector3f(tm2x + 0.90f, 0f, tm2z + 1.85f),
                FastMath.PI, 0f, AnimState.WALKING, AnimState.RUNNING,
                PropKind.NONE, false
        ));

        float sb1x = GymZoneBuilder.toWorldX(335);
        float sb1z = GymZoneBuilder.toWorldZ(690);
        addSpot(new GymActivitySpot(
                "SpinBike_1", "Spin Cycle #1", "SpinBike_1", SpotCategory.CARDIO, NavZone.CARDIO_SECTION,
                new Vector3f(sb1x + 0.85f, 0f, sb1z + 0.25f),
                new Vector3f(sb1x, 0.08f, sb1z + 0.24f),
                new Vector3f(sb1x + 1.15f, 0f, sb1z + 1.35f),
                FastMath.PI, 0f, AnimState.CYCLING, AnimState.CYCLING,
                PropKind.NONE, false
        ));

        float sb2x = GymZoneBuilder.toWorldX(210);
        float sb2z = GymZoneBuilder.toWorldZ(890);
        addSpot(new GymActivitySpot(
                "SpinBike_2", "Spin Cycle #2", "SpinBike_2", SpotCategory.CARDIO, NavZone.CARDIO_SECTION,
                new Vector3f(sb2x + 0.85f, 0f, sb2z + 0.25f),
                new Vector3f(sb2x, 0.08f, sb2z + 0.24f),
                new Vector3f(sb2x + 1.25f, 0f, sb2z + 1.25f),
                FastMath.PI, 0f, AnimState.CYCLING, AnimState.CYCLING,
                PropKind.NONE, false
        ));

        float rwX = GymZoneBuilder.toWorldX(455);
        float rwZ = GymZoneBuilder.toWorldZ(680);
        addSpot(new GymActivitySpot(
                "RowingMachine_1", "Rowing Ergometer", "RowingMachine_1", SpotCategory.CARDIO, NavZone.CARDIO_SECTION,
                new Vector3f(rwX + 0.90f, 0f, rwZ + 0.45f),
                new Vector3f(rwX, -0.02f, rwZ + 0.36f),
                new Vector3f(rwX + 1.25f, 0f, rwZ + 1.40f),
                FastMath.PI, 0f, AnimState.ROWING, AnimState.ROWING,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "EllipticalTrainer_1", "Elliptical Cross-Trainer", "EllipticalTrainer_1", SpotCategory.CARDIO, NavZone.CARDIO_SECTION,
                new Vector3f(-14.75f, 0f, 6.45f),
                new Vector3f(-15.80f, 0.28f, 6.45f),
                new Vector3f(-14.55f, 0f, 7.65f),
                FastMath.PI, 0f, AnimState.WALKING, AnimState.RUNNING,
                PropKind.NONE, false
        ));

        // ============================================================
        // COMMERCIAL STRENGTH MACHINES (Lat Pulldown, Row, Chest Press, Pec Deck, Leg Press, Leg Ext, Shoulder Press, Cable)
        // ============================================================
        addSpot(new GymActivitySpot(
                "LatPulldown_1", "Lat Pulldown Machine", "LatPulldown_1", SpotCategory.MACHINE, NavZone.STRENGTH_MACHINES,
                new Vector3f(5.4f, 0f, -7.85f),
                new Vector3f(5.4f, 0.02f, -8.88f),
                new Vector3f(4.6f, 0f, -7.35f),
                FastMath.PI, 0f, AnimState.LAT_PULLDOWN, AnimState.LAT_PULLDOWN,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "SeatedCableRow_1", "Seated Cable Row", "SeatedCableRow_1", SpotCategory.MACHINE, NavZone.STRENGTH_MACHINES,
                new Vector3f(8.0f, 0f, -7.65f),
                new Vector3f(8.0f, 0.0f, -8.82f),
                new Vector3f(7.2f, 0f, -7.25f),
                FastMath.PI, 0f, AnimState.ROWING, AnimState.ROWING,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "ChestPressMachine_1", "Chest Press Machine", "ChestPressMachine_1", SpotCategory.MACHINE, NavZone.STRENGTH_MACHINES,
                new Vector3f(10.8f, 0f, -7.85f),
                new Vector3f(10.8f, 0.06f, -9.04f),
                new Vector3f(10.0f, 0f, -7.35f),
                0f, 0f, AnimState.CHEST_PRESS_SEATED, AnimState.CHEST_PRESS_SEATED,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "PecDeckMachine_1", "Pec Deck Fly Machine", "PecDeckMachine_1", SpotCategory.MACHINE, NavZone.STRENGTH_MACHINES,
                new Vector3f(13.4f, 0f, -7.90f),
                new Vector3f(13.4f, 0.08f, -9.12f),
                new Vector3f(12.6f, 0f, -7.35f),
                0f, 0f, AnimState.PEC_DECK, AnimState.PEC_DECK,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "CableCrossover_1", "Dual Cable Crossover", "CableCrossover_1", SpotCategory.MACHINE, NavZone.STRENGTH_MACHINES,
                new Vector3f(14.85f, 0f, -7.80f),
                new Vector3f(15.20f, 0f, -7.80f),
                new Vector3f(14.30f, 0f, -6.50f),
                -FastMath.HALF_PI, 0f, AnimState.BICEP_CURL, AnimState.FLEXING,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "LegPressMachine_1", "45-Deg Leg Press Machine", "LegPressMachine_1", SpotCategory.MACHINE, NavZone.STRENGTH_MACHINES,
                new Vector3f(1.85f, 0f, -3.20f),
                new Vector3f(0.60f, -0.02f, -3.05f),
                new Vector3f(2.05f, 0f, -4.10f),
                0f, 0f, AnimState.LEG_PRESS, AnimState.LEG_PRESS,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "LegExtensionMachine_1", "Leg Extension Machine", "LegExtensionMachine_1", SpotCategory.MACHINE, NavZone.STRENGTH_MACHINES,
                new Vector3f(3.64f, 0f, -3.85f),
                new Vector3f(3.64f, 0.08f, -2.64f),
                new Vector3f(4.65f, 0f, -4.05f),
                FastMath.PI, 0f, AnimState.LEG_EXTENSION, AnimState.LEG_EXTENSION,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "ShoulderPressMachine_1", "Shoulder Press Machine", "ShoulderPressMachine_1", SpotCategory.MACHINE, NavZone.STRENGTH_MACHINES,
                new Vector3f(11.2f, 0f, -4.05f),
                new Vector3f(11.2f, 0.06f, -2.92f),
                new Vector3f(12.2f, 0f, -4.25f),
                FastMath.PI, 0f, AnimState.SHOULDER_PRESS, AnimState.SHOULDER_PRESS,
                PropKind.NONE, false
        ));

        // ============================================================
        // BOXING / COMBAT HEAVY BAGS
        // ============================================================
        float hb1x = GymZoneBuilder.toWorldX(1280);
        float hb1z = GymZoneBuilder.toWorldZ(610);
        addSpot(new GymActivitySpot(
                "HeavyBag_1", "Heavy Boxing Bag #1", "HeavyBag_1", SpotCategory.COMBAT, NavZone.COMBAT_ZONE,
                new Vector3f(hb1x, 0f, hb1z + 1.30f),
                new Vector3f(hb1x, 0f, hb1z + 0.96f),
                new Vector3f(hb1x - 1.10f, 0f, hb1z + 1.55f),
                FastMath.PI, 0f, AnimState.PUNCHING, AnimState.KICKING,
                PropKind.NONE, false
        ));

        float hb2x = GymZoneBuilder.toWorldX(1420);
        float hb2z = GymZoneBuilder.toWorldZ(610);
        addSpot(new GymActivitySpot(
                "HeavyBag_2", "Heavy Boxing Bag #2", "HeavyBag_2", SpotCategory.COMBAT, NavZone.COMBAT_ZONE,
                new Vector3f(hb2x, 0f, hb2z + 1.30f),
                new Vector3f(hb2x, 0f, hb2z + 0.96f),
                new Vector3f(hb2x + 1.10f, 0f, hb2z + 1.55f),
                FastMath.PI, 0f, AnimState.PUNCHING, AnimState.BLOCKING,
                PropKind.NONE, false
        ));

        // ============================================================
        // CAFE / SHAKE BAR STOOLS & RESTING BENCHES (Existing Facilities Only!)
        // ============================================================
        float sbX = GymZoneBuilder.toWorldX(740);
        float sbZ = GymZoneBuilder.toWorldZ(720);
        float[] stoolOffsets = {-0.85f, 0.0f, 0.85f};
        for (int i = 0; i < stoolOffsets.length; i++) {
            float sx = sbX + stoolOffsets[i];
            float sz = sbZ + 0.76f;
            addSpot(new GymActivitySpot(
                    "ShakeBar_Stool_" + (i + 1), "Shake Bar Stool #" + (i + 1), "ShakeBar_1",
                    SpotCategory.CAFE_SEAT, NavZone.RESTING_LOUNGE,
                    new Vector3f(sx, 0f, sz + 0.90f),
                    new Vector3f(sx, 0.18f, sz + 0.07f),
                    new Vector3f(sx, 0f, sz + 1.45f),
                    FastMath.PI, 0f, AnimState.SITTING_DRINKING, AnimState.SITTING_PHONE,
                    PropKind.SHAKE_CUP, false
            ));
        }

        // Phase 5 Cafe Bistro Table Chairs (6 seats across 3 tables — shared mutual exclusion for Player & NPCs!)
        float[][] cafeTables = {
                {3.60f, 1.35f},   // CafeTable_1 (East-North lounge)
                {3.60f, 4.75f},   // CafeTable_2 (East-South lounge)
                {-3.35f, 5.45f}   // CafeTable_3 (West lounge near Shake Bar)
        };
        for (int t = 0; t < cafeTables.length; t++) {
            float tx = cafeTables[t][0];
            float tz = cafeTables[t][1];
            int tNum = t + 1;
            // West Chair facing East (+HALF_PI) toward table center
            addSpot(new GymActivitySpot(
                    "CafeTable_" + tNum + "_ChairW", "Cafe Table #" + tNum + " (West Chair)", "ShakeBar_1",
                    SpotCategory.CAFE_SEAT, NavZone.RESTING_LOUNGE,
                    new Vector3f(tx - 1.15f, 0f, tz - 0.52f),
                    new Vector3f(tx - 0.72f, 0.04f, tz),
                    new Vector3f(tx - 1.45f, 0f, tz - 0.75f),
                    FastMath.HALF_PI, 0f, AnimState.SITTING_DRINKING, AnimState.SITTING_PHONE,
                    PropKind.SHAKE_CUP, false
            ));
            // East Chair facing West (-HALF_PI) toward table center
            addSpot(new GymActivitySpot(
                    "CafeTable_" + tNum + "_ChairE", "Cafe Table #" + tNum + " (East Chair)", "ShakeBar_1",
                    SpotCategory.CAFE_SEAT, NavZone.RESTING_LOUNGE,
                    new Vector3f(tx + 1.15f, 0f, tz - 0.52f),
                    new Vector3f(tx + 0.72f, 0.04f, tz),
                    new Vector3f(tx + 1.45f, 0f, tz - 0.75f),
                    -FastMath.HALF_PI, 0f, AnimState.SITTING_DRINKING, AnimState.SITTING_IDLE,
                    PropKind.SHAKE_CUP, false
            ));
        }

        // Cafe Barista Station behind ShakeBar_1 counter
        addSpot(new GymActivitySpot(
                "Cafe_Barista_Counter", "Recovery Cafe Counter", "ShakeBar_1",
                SpotCategory.RECEPTION_DESK, NavZone.RESTING_LOUNGE,
                new Vector3f(sbX, 0f, sbZ - 0.72f),
                new Vector3f(sbX, 0f, sbZ - 0.72f),
                new Vector3f(sbX, 0f, sbZ + 1.55f),
                0f, 0f, AnimState.IDLE, AnimState.IDLE,
                PropKind.NONE, false
        ));

        // Workout & Locker Resting Benches
        addSpot(new GymActivitySpot(
                "Rest_AdjustableBench_1", "Free-Weight Bench (West)", "AdjustableBench_1",
                SpotCategory.REST_BENCH, NavZone.DUMBBELL_AREA,
                new Vector3f(-13.45f, 0f, -4.80f),
                new Vector3f(-14.28f, 0.0f, -4.80f),
                new Vector3f(-13.00f, 0f, -4.20f),
                FastMath.HALF_PI, 0f, AnimState.SITTING_PHONE, AnimState.SITTING_IDLE,
                PropKind.SMARTPHONE, false
        ));

        addSpot(new GymActivitySpot(
                "Rest_AdjustableBench_2", "Free-Weight Bench (East)", "AdjustableBench_2",
                SpotCategory.REST_BENCH, NavZone.DUMBBELL_AREA,
                new Vector3f(13.25f, 0f, -4.60f),
                new Vector3f(14.12f, 0.0f, -4.60f),
                new Vector3f(12.90f, 0f, -4.10f),
                -FastMath.HALF_PI, 0f, AnimState.SITTING_IDLE, AnimState.SITTING_PHONE,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "Rest_LockerBench_CenterL", "Locker Room Bench", "LockerBench_Center",
                SpotCategory.REST_BENCH, NavZone.RESTING_LOUNGE,
                new Vector3f(-0.30f, 0f, 8.20f),
                new Vector3f(-0.30f, 0.0f, 8.98f),
                new Vector3f(-0.30f, 0f, 7.65f),
                FastMath.PI, 0f, AnimState.SITTING_PHONE, AnimState.SITTING_IDLE,
                PropKind.SMARTPHONE, false
        ));

        addSpot(new GymActivitySpot(
                "Rest_LockerBench_CenterR", "Locker Room Bench", "LockerBench_Center",
                SpotCategory.REST_BENCH, NavZone.RESTING_LOUNGE,
                new Vector3f(0.80f, 0f, 8.20f),
                new Vector3f(0.80f, 0.0f, 8.98f),
                new Vector3f(0.80f, 0f, 7.65f),
                FastMath.PI, 0f, AnimState.SITTING_IDLE, AnimState.SITTING_DRINKING,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "Rest_ChangingBench_West", "West Changing Bench", "ChangingBench_West",
                SpotCategory.REST_BENCH, NavZone.RESTING_LOUNGE,
                new Vector3f(-2.10f, 0f, 8.45f),
                new Vector3f(-2.85f, 0.0f, 8.45f),
                new Vector3f(-1.75f, 0f, 8.45f),
                FastMath.HALF_PI, 0f, AnimState.SITTING_IDLE, AnimState.SITTING_PHONE,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "Rest_ChangingBench_East", "East Changing Bench", "ChangingBench_East",
                SpotCategory.REST_BENCH, NavZone.RESTING_LOUNGE,
                new Vector3f(2.70f, 0f, 8.55f),
                new Vector3f(3.45f, 0.0f, 8.55f),
                new Vector3f(2.35f, 0f, 8.55f),
                -FastMath.HALF_PI, 0f, AnimState.SITTING_PHONE, AnimState.SITTING_IDLE,
                PropKind.SMARTPHONE, false
        ));

        // Functional Stretching Mats (SW Cardio Corner)
        addSpot(new GymActivitySpot(
                "Stretch_Mat_1", "Stretching Mat #1", "GymMat_1",
                SpotCategory.STRETCH_MAT, NavZone.CARDIO_SECTION,
                new Vector3f(-9.60f, 0f, 8.15f),
                new Vector3f(-9.60f, 0.02f, 9.20f),
                new Vector3f(-9.60f, 0f, 7.65f),
                FastMath.PI, 0f, AnimState.STRETCHING, AnimState.STRETCHING,
                PropKind.NONE, false
        ));

        addSpot(new GymActivitySpot(
                "Stretch_Mat_2", "Stretching Mat #2", "GymMat_2",
                SpotCategory.STRETCH_MAT, NavZone.CARDIO_SECTION,
                new Vector3f(-7.80f, 0f, 8.15f),
                new Vector3f(-7.80f, 0.02f, 9.20f),
                new Vector3f(-7.80f, 0f, 7.65f),
                FastMath.PI, 0f, AnimState.STRETCHING, AnimState.STRETCHING,
                PropKind.NONE, false
        ));

        // Reception Desk Staff Station (Behind desk facing +Z into gym)
        addSpot(new GymActivitySpot(
                "Reception_Desk_Staff", "Reception Desk", "ReceptionDesk",
                SpotCategory.RECEPTION_DESK, NavZone.RECEPTION,
                new Vector3f(0.48f, 0f, -10.14f),
                new Vector3f(0.48f, 0f, -10.14f),
                new Vector3f(0.48f, 0f, -8.10f),
                0f, 0f, AnimState.IDLE, AnimState.USING_PHONE,
                PropKind.NONE, false
        ));

        // ============================================================
        // PHASE 5 OUTDOOR STREET WORKOUT COURTYARD STATIONS
        // ============================================================
        addSpot(new GymActivitySpot(
                "StreetPullUp_1", "Outdoor Pull-Up Bar #1", "StreetPullUp_1",
                SpotCategory.WEIGHTLIFTING, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(-1.2f, 0f, -15.65f),
                new Vector3f(-1.2f, 0.24f, -16.80f),
                new Vector3f(-1.2f, 0f, -15.05f),
                0f, 0f, AnimState.PULL_UP, AnimState.PULL_UP,
                PropKind.NONE, false
        ));
        addSpot(new GymActivitySpot(
                "StreetPullUp_2", "Outdoor Pull-Up Bar #2", "StreetPullUp_2",
                SpotCategory.WEIGHTLIFTING, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(1.0f, 0f, -15.65f),
                new Vector3f(1.0f, 0.24f, -16.80f),
                new Vector3f(1.0f, 0f, -15.05f),
                0f, 0f, AnimState.PULL_UP, AnimState.PULL_UP,
                PropKind.NONE, false
        ));
        addSpot(new GymActivitySpot(
                "StreetDipBars_1", "Parallel Dip Bars #1", "StreetDipBars_1",
                SpotCategory.WEIGHTLIFTING, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(3.4f, 0f, -15.55f),
                new Vector3f(3.4f, 0.36f, -16.80f),
                new Vector3f(2.4f, 0f, -15.20f),
                0f, 0f, AnimState.DIPS, AnimState.DIPS,
                PropKind.NONE, false
        ));
        addSpot(new GymActivitySpot(
                "StreetDipBars_2", "Parallel Dip Bars #2", "StreetDipBars_2",
                SpotCategory.WEIGHTLIFTING, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(3.4f, 0f, -18.95f),
                new Vector3f(3.4f, 0.36f, -20.20f),
                new Vector3f(2.4f, 0f, -18.70f),
                0f, 0f, AnimState.DIPS, AnimState.DIPS,
                PropKind.NONE, false
        ));
        addSpot(new GymActivitySpot(
                "StreetPushUpMat_1", "Outdoor Push-Up Mat", "StreetPushUpMat_1",
                SpotCategory.CARDIO, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(-5.25f, 0f, -16.40f),
                new Vector3f(-6.20f, 0.14f, -17.25f),
                new Vector3f(-4.75f, 0f, -16.40f),
                0f, FastMath.HALF_PI - 0.18f, AnimState.PUSH_UP, AnimState.PUSH_UP,
                PropKind.NONE, false
        ));
        addSpot(new GymActivitySpot(
                "StreetPlankMat_1", "Outdoor Plank Mat", "StreetPlankMat_1",
                SpotCategory.CARDIO, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(-5.25f, 0f, -19.80f),
                new Vector3f(-6.20f, 0.12f, -20.65f),
                new Vector3f(-4.75f, 0f, -19.80f),
                0f, FastMath.HALF_PI - 0.15f, AnimState.PLANK, AnimState.PLANK,
                PropKind.NONE, false
        ));
        addSpot(new GymActivitySpot(
                "StreetSquatPad_1", "Outdoor Squat Turf Pad", "StreetSquatPad_1",
                SpotCategory.CARDIO, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(-9.80f, 0f, -16.05f),
                new Vector3f(-9.80f, 0.022f, -17.00f),
                new Vector3f(-8.85f, 0f, -16.05f),
                0f, 0f, AnimState.BODYWEIGHT_SQUAT, AnimState.BODYWEIGHT_SQUAT,
                PropKind.NONE, false
        ));
        addSpot(new GymActivitySpot(
                "OutdoorBench_1", "Outdoor Park Bench #1", "OutdoorBench_1",
                SpotCategory.REST_BENCH, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(-10.20f, 0f, -20.90f),
                new Vector3f(-10.20f, 0.04f, -21.65f),
                new Vector3f(-10.20f, 0f, -20.30f),
                0f, 0f, AnimState.SITTING_IDLE, AnimState.SITTING_DRINKING,
                PropKind.SHAKE_CUP, false
        ));
        addSpot(new GymActivitySpot(
                "OutdoorBench_2", "Outdoor Park Bench #2", "OutdoorBench_2",
                SpotCategory.REST_BENCH, NavZone.OUTDOOR_STREET_WORKOUT,
                new Vector3f(-0.20f, 0f, -20.90f),
                new Vector3f(-0.20f, 0.04f, -21.65f),
                new Vector3f(-0.20f, 0f, -20.30f),
                0f, 0f, AnimState.SITTING_PHONE, AnimState.SITTING_IDLE,
                PropKind.SMARTPHONE, false
        ));
    }

    private void addSpot(GymActivitySpot spot) {
        allSpots.add(spot);
        byId.put(spot.getId(), spot);
    }

    public List<GymActivitySpot> getAllSpots() {
        return Collections.unmodifiableList(allSpots);
    }

    public GymActivitySpot getSpot(String spotId) {
        return byId.get(spotId);
    }

    public boolean isOccupied(String spotId) {
        return reservations.containsKey(spotId);
    }

    public boolean isOccupiedByOther(String spotId, String requesterId) {
        String occ = reservations.get(spotId);
        return occ != null && !occ.equals(requesterId);
    }

    public String getOccupant(String spotId) {
        return reservations.get(spotId);
    }

    public synchronized boolean tryReserve(String spotId, String occupantId) {
        if (!byId.containsKey(spotId)) {
            return false;
        }
        String current = reservations.get(spotId);
        if (current != null && !current.equals(occupantId)) {
            return false;
        }
        reservations.put(spotId, occupantId);
        return true;
    }

    public synchronized void release(String spotId, String occupantId) {
        if (spotId == null) {
            return;
        }
        String current = reservations.get(spotId);
        if (occupantId == null || occupantId.equals(current)) {
            reservations.remove(spotId);
        }
    }

    public synchronized void releaseAllFor(String occupantId) {
        if (occupantId == null) {
            return;
        }
        reservations.entrySet().removeIf(e -> occupantId.equals(e.getValue()));
    }

    /**
     * Synchronizes the player's currently occupied Phase 1 exercise station so NPCs
     * never reserve or walk onto a station the player is actively using.
     */
    public synchronized void syncPlayerStation(String activeSceneNodeName) {
        // Clear previous player reservations that no longer match
        reservations.entrySet().removeIf(e ->
                PLAYER_ID.equals(e.getValue()) && !e.getKey().equals(activeSceneNodeName));
        if (activeSceneNodeName != null && byId.containsKey(activeSceneNodeName)) {
            reservations.put(activeSceneNodeName, PLAYER_ID);
        }
    }

    /**
     * Returns the NPC ID currently occupying the given scene node station (e.g. "Bench_1"),
     * or null if unoccupied or occupied by the player.
     */
    public String getNpcOccupantForSceneNode(String sceneNodeName) {
        if (sceneNodeName == null) {
            return null;
        }
        for (GymActivitySpot spot : allSpots) {
            if (sceneNodeName.equals(spot.getSceneNodeName()) && spot.isExerciseSpot()) {
                String occ = reservations.get(spot.getId());
                if (occ != null && !PLAYER_ID.equals(occ)) {
                    return occ;
                }
            }
        }
        return null;
    }

    /**
     * Finds a suitable available exercise spot biased toward preferred zones and avoiding lastSpotId.
     */
    public GymActivitySpot pickAvailableExerciseSpot(String requesterId,
                                                     List<NavZone> preferredZones,
                                                     String lastSpotId,
                                                     Random rng) {
        List<GymActivitySpot> preferred = new ArrayList<>();
        List<GymActivitySpot> fallback = new ArrayList<>();
        for (GymActivitySpot spot : allSpots) {
            if (!spot.isExerciseSpot()) {
                continue;
            }
            if (isOccupiedByOther(spot.getId(), requesterId)) {
                continue;
            }
            if (spot.getId().equals(lastSpotId)) {
                continue;
            }
            if (preferredZones != null && preferredZones.contains(spot.getZone())) {
                preferred.add(spot);
            } else {
                fallback.add(spot);
            }
        }
        if (!preferred.isEmpty() && rng.nextFloat() < 0.72f) {
            return preferred.get(rng.nextInt(preferred.size()));
        }
        if (!fallback.isEmpty()) {
            return fallback.get(rng.nextInt(fallback.size()));
        }
        if (!preferred.isEmpty()) {
            return preferred.get(rng.nextInt(preferred.size()));
        }
        return null;
    }

    /**
     * Finds an already-occupied popular exercise spot (for realistic waiting-for-equipment behaviour).
     */
    public GymActivitySpot pickOccupiedExerciseSpot(String requesterId, Random rng) {
        List<GymActivitySpot> occupied = new ArrayList<>();
        for (GymActivitySpot spot : allSpots) {
            if (!spot.isExerciseSpot()) {
                continue;
            }
            String occ = reservations.get(spot.getId());
            if (occ != null && !occ.equals(requesterId)) {
                occupied.add(spot);
            }
        }
        return occupied.isEmpty() ? null : occupied.get(rng.nextInt(occupied.size()));
    }

    /**
     * Finds an available cafe stool, bench, or stretching mat for resting / drinking / phone checking.
     */
    public GymActivitySpot pickAvailableRestSpot(String requesterId, boolean preferCafe, Random rng) {
        List<GymActivitySpot> cafe = new ArrayList<>();
        List<GymActivitySpot> benches = new ArrayList<>();
        for (GymActivitySpot spot : allSpots) {
            if (!spot.isRestOrCafeSpot() || isOccupiedByOther(spot.getId(), requesterId)) {
                continue;
            }
            if (spot.getCategory() == SpotCategory.CAFE_SEAT) {
                cafe.add(spot);
            } else {
                benches.add(spot);
            }
        }
        if (preferCafe && !cafe.isEmpty()) {
            return cafe.get(rng.nextInt(cafe.size()));
        }
        if (!benches.isEmpty() && (!preferCafe || cafe.isEmpty())) {
            if (!cafe.isEmpty() && rng.nextFloat() < 0.45f) {
                return cafe.get(rng.nextInt(cafe.size()));
            }
            return benches.get(rng.nextInt(benches.size()));
        }
        if (!cafe.isEmpty()) {
            return cafe.get(rng.nextInt(cafe.size()));
        }
        return null;
    }
}
