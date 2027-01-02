package com.irontitan.jme;

import com.irontitan.jme.cafe.CafeDrinkType;
import com.irontitan.jme.challenge.ChallengeCategory;
import com.irontitan.jme.challenge.ChallengeDefinition;
import com.irontitan.jme.character.CharacterDefinition;
import com.irontitan.jme.character.CharacterRoster;
import com.irontitan.jme.env.WeightPlateBuilder.PlateSpec;
import com.irontitan.jme.exercise.DeadliftController;
import com.irontitan.jme.exercise.ExerciseType;
import com.irontitan.jme.exercise.PecDeckController;
import com.irontitan.jme.locker.BodybuildingPose;
import com.irontitan.jme.locker.LockerRoomPosingSystem;
import com.irontitan.jme.npc.EquipmentReservationManager;
import com.irontitan.jme.npc.GymActivitySpot;
import com.irontitan.jme.npc.GymActivitySpot.SpotCategory;
import com.irontitan.jme.npc.GymNavGrid;
import com.irontitan.jme.npc.GymNavGrid.NavZone;
import com.irontitan.jme.npc.NpcDialogueLibrary;
import com.irontitan.jme.npc.NpcDialogueLibrary.DialogueOption;
import com.irontitan.jme.npc.NpcDialogueLibrary.OptionAction;
import com.irontitan.jme.npc.NpcMemory;
import com.irontitan.jme.tasks.GymTaskType;
import com.irontitan.model.CharacterStats;
import com.jme3.math.Vector3f;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Automated Phase 5 verification suite validating:
 * - Olympic weight plate specs (5/10/15/20/25 KG)
 * - Conventional deadlift biomechanics timing (leg-drive first, lockout, hip-first eccentric)
 * - Open North entrance doorway & Outdoor Street Workout collision + A* navigation
 * - Cafe menu economy, vitals restoration, seat mutual exclusion, and Barista Sofia
 * - All 10 Fitness Challenges across Strength, Endurance & Repetition categories
 * - All 5 interactive Gym Tasks
 * - All 13 playable ExerciseType definitions
 * - Phase 5 contextual social dialogue + preserved female Instagram interaction
 */
public final class Phase5VerificationTest {

    public static void main(String[] args) {
        testWeightPlateSpecs();
        testDeadliftBiomechanicsCycle();
        testOutdoorDoorwayAndNavigation();
        testCafeSystemAndEconomy();
        testFitnessChallengesCatalog();
        testGymTasksCatalog();
        testExerciseTypesCoverage();
        testPhase5ContextualSocialAndInstagram();
        testPhase8LocomotionAndMirrorPosing();
        System.out.println("PHASE 5 + PHASE 8 ALL AUTOMATED VERIFICATION CHECKS PASSED!");
    }

    private static void testWeightPlateSpecs() {
        PlateSpec[] specs = PlateSpec.values();
        assertTrue(specs.length == 5, "Expected 5 standard Olympic plate sizes (25/20/15/10/5 KG)");
        assertTrue(PlateSpec.KG_25.radius > PlateSpec.KG_20.radius, "25 KG radius must exceed 20 KG");
        assertTrue(PlateSpec.KG_20.radius > PlateSpec.KG_15.radius, "20 KG radius must exceed 15 KG");
        assertTrue(PlateSpec.KG_15.radius > PlateSpec.KG_10.radius, "15 KG radius must exceed 10 KG");
        assertTrue(PlateSpec.KG_10.radius > PlateSpec.KG_5.radius, "10 KG radius must exceed 5 KG");
        assertTrue(Math.abs(DeadliftController.PLATFORM_TOP_Y + PlateSpec.KG_25.radius - DeadliftController.BAR_REST_Y) < 0.002f,
                "Deadlift resting bar height must equal platform top + 25kg plate radius (zero floating or floor clipping)");
        System.out.println("[OK] Olympic weight plate specs (5/10/15/20/25 KG) & platform bar contact height verified.");
    }

    private static void testDeadliftBiomechanicsCycle() {
        // Stage 1: Slack pull (0..0.08) — bar stays on platform while brace tension builds
        float[] slack = DeadliftController.evaluateDeadliftCycle(0.05f);
        assertTrue(slack[0] == 0f && slack[1] == 0f && slack[2] > 0.2f,
                "Slack pull must keep hips/knees at setup while building tension");

        // Stage 2: Initial lift off floor (0.18) — knee extension leads hip extension (leg drive!)
        float[] offFloor = DeadliftController.evaluateDeadliftCycle(0.18f);
        assertTrue(offFloor[0] > offFloor[1] + 0.15f,
                "Initial lift off floor must drive knees faster than torso opens: knee=" + offFloor[0] + " hip=" + offFloor[1]);

        // Stage 3: Lockout hold (0.50) — full upright extension (1.0, 1.0)
        float[] lockout = DeadliftController.evaluateDeadliftCycle(0.50f);
        assertTrue(lockout[0] == 1f && lockout[1] == 1f,
                "Lockout must reach exact full knee & hip extension");

        // Stage 4: Controlled lowering part 1 (0.68) — hips hinge BACK before knees bend!
        float[] lowerHipFirst = DeadliftController.evaluateDeadliftCycle(0.68f);
        assertTrue(lowerHipFirst[1] < lowerHipFirst[0] - 0.15f,
                "Eccentric lowering must push hips back BEFORE bending knees: knee=" + lowerHipFirst[0] + " hip=" + lowerHipFirst[1]);

        // Stage 5: Touchdown reset (0.95) — back cleanly at (0, 0)
        float[] touch = DeadliftController.evaluateDeadliftCycle(0.95f);
        assertTrue(touch[0] == 0f && touch[1] == 0f,
                "End of rep must return cleanly to floor setup (0, 0)");

        System.out.println("[OK] Conventional barbell deadlift 5-stage biomechanics verified.");
    }

    private static void testOutdoorDoorwayAndNavigation() {
        GymCollisionWorld collision = new GymCollisionWorld();
        GymNavGrid nav = new GymNavGrid(collision);
        EquipmentReservationManager res = new EquipmentReservationManager();

        // North entrance doorway at X = -3.55 must allow seamless indoor <-> outdoor walk-through
        assertTrue(!collision.isBlocked(-3.55f, -11.55f, 0.34f),
                "North entrance doorway must be passable to outdoor street workout park!");

        // Flanking North walls must remain completely solid
        assertTrue(collision.isBlocked(-10.0f, -11.55f, 0.34f),
                "Flanking North wall outside doorway must remain solid!");

        assertTrue(!GymCollisionWorld.isOutdoors(-8.0f), "Inside reception should not be outdoors");
        assertTrue(GymCollisionWorld.isOutdoors(-16.8f), "Outdoor street workout park must report outdoors");

        // Every outdoor street workout spot & cafe bistro chair must be A* reachable from indoor reception!
        String[] outdoorSpotIds = {
                "StreetPullUp_1", "StreetPullUp_2", "StreetDipBars_1", "StreetDipBars_2",
                "StreetPushUpMat_1", "StreetPlankMat_1", "StreetSquatPad_1",
                "OutdoorBench_1", "OutdoorBench_2"
        };
        for (String id : outdoorSpotIds) {
            GymActivitySpot spot = res.getSpot(id);
            assertTrue(spot != null, "Missing outdoor spot: " + id);
            List<Vector3f> path = nav.findPath(GymNavGrid.ENTRANCE_WELCOME_MAT, spot.getApproachPos());
            assertTrue(!path.isEmpty(), "Outdoor spot unreachable via A* from indoor gym: " + id);
        }

        String[] cafeChairIds = {
                "CafeTable_1_ChairW", "CafeTable_1_ChairE",
                "CafeTable_2_ChairW", "CafeTable_2_ChairE",
                "CafeTable_3_ChairW", "CafeTable_3_ChairE"
        };
        for (String id : cafeChairIds) {
            GymActivitySpot spot = res.getSpot(id);
            assertTrue(spot != null && spot.getCategory() == SpotCategory.CAFE_SEAT, "Missing Cafe chair spot: " + id);
            List<Vector3f> path = nav.findPath(GymNavGrid.ENTRANCE_WELCOME_MAT, spot.getApproachPos());
            assertTrue(!path.isEmpty(), "Cafe chair unreachable via A*: " + id);
        }

        assertTrue(nav.findPath(GymNavGrid.ENTRANCE_WELCOME_MAT,
                nav.pickRandomPointInZone(NavZone.OUTDOOR_STREET_WORKOUT, new java.util.Random(11))).size() > 1,
                "OUTDOOR_STREET_WORKOUT nav zone must be reachable from indoor gym");

        System.out.println("[OK] Outdoor doorway passability, wall solidity, and A* paths to all 9 outdoor spots + 6 cafe chairs verified.");
    }

    private static void testCafeSystemAndEconomy() {
        assertTrue(CafeDrinkType.values().length == 6, "Expected 6 cafe drinks on menu");
        CharacterStats stats = new CharacterStats(15.0);
        stats.setCash(12);
        stats.spendEnergy(50.0);

        // Purchase Chocolate Protein Shake ($9) -> succeeds, $3 left
        CafeDrinkType shake = CafeDrinkType.CHOCOLATE_PROTEIN_SHAKE;
        assertTrue(stats.spendCash(shake.getPrice()), "Player with $12 must be able to buy $9 shake");
        assertTrue(stats.getCash() == 3, "Cash must deduct cleanly to $3, got $" + stats.getCash());

        // Attempting to buy $8 Protein Shake with only $3 must fail cleanly
        assertTrue(!stats.spendCash(CafeDrinkType.PROTEIN_SHAKE.getPrice()),
                "Purchase must be rejected when cash is insufficient");
        assertTrue(stats.getCash() == 3, "Rejected purchase must not alter cash");

        // Consuming drink restores energy
        double beforeEnergy = stats.getEnergy();
        stats.restoreEnergy(shake.getEnergyRestore());
        assertTrue(stats.getEnergy() > beforeEnergy, "Drinking shake must restore Energy");

        // Barista Sofia must exist in roster & Cafe_Barista_Counter must exist
        List<CharacterDefinition> roster = CharacterRoster.createNpcRoster();
        assertTrue(roster.stream().anyMatch(d -> "sofia_barista".equals(d.getId())),
                "Cafe Barista Sofia must be registered in CharacterRoster");
        EquipmentReservationManager res = new EquipmentReservationManager();
        assertTrue(res.getSpot("Cafe_Barista_Counter") != null, "Cafe_Barista_Counter spot must exist");

        // Mutual exclusion on cafe chair between NPC and Player
        assertTrue(res.tryReserve("CafeTable_2_ChairW", "sara"), "Sara should reserve CafeTable_2_ChairW");
        assertTrue(!res.tryReserve("CafeTable_2_ChairW", "__PLAYER__"),
                "Player must not sit on an NPC-occupied Cafe chair");
        res.release("CafeTable_2_ChairW", "sara");
        assertTrue(res.tryReserve("CafeTable_2_ChairW", "__PLAYER__"),
                "Player can sit once NPC vacates the chair");

        System.out.println("[OK] Cafe 6-item menu, $Cash integration, energy restoration, Barista Sofia, and seat mutual exclusion verified.");
    }

    private static void testFitnessChallengesCatalog() {
        List<ChallengeDefinition> all = ChallengeDefinition.createAllChallenges();
        assertTrue(all.size() == 10, "Expected 10 Fitness Challenges, got " + all.size());
        Set<ChallengeCategory> cats = EnumSet.noneOf(ChallengeCategory.class);
        Set<ExerciseType> exTypes = EnumSet.noneOf(ExerciseType.class);
        for (ChallengeDefinition c : all) {
            cats.add(c.getCategory());
            exTypes.add(c.getExerciseType());
            assertTrue(c.getTargetValue() > 0f, "Challenge target must be positive: " + c.getId());
            assertTrue(c.getTimeLimitSeconds() > 10f, "Challenge time limit must be realistic: " + c.getId());
            assertTrue(c.getRewardCash() > 0 && c.getRewardXp() > 0, "Challenge must award Cash & XP: " + c.getId());
            assertTrue(c.getBadgeName() != null && !c.getBadgeName().isEmpty(), "Challenge needs badge: " + c.getId());
            assertTrue(c.getObjectiveText() != null && !c.getObjectiveText().isEmpty(), "Challenge needs objective text");
        }
        assertTrue(cats.size() == ChallengeCategory.values().length,
                "All 3 challenge categories (Strength, Endurance, Repetition) must be populated");
        assertTrue(exTypes.contains(ExerciseType.BENCH_PRESS) && exTypes.contains(ExerciseType.BARBELL_DEADLIFT)
                        && exTypes.contains(ExerciseType.BARBELL_SQUAT) && exTypes.contains(ExerciseType.SHOULDER_PRESS)
                        && exTypes.contains(ExerciseType.TREADMILL_RUN) && exTypes.contains(ExerciseType.SPIN_CYCLING)
                        && exTypes.contains(ExerciseType.PLANKS) && exTypes.contains(ExerciseType.PUSH_UPS)
                        && exTypes.contains(ExerciseType.PULL_UPS) && exTypes.contains(ExerciseType.BODYWEIGHT_SQUATS),
                "All 10 required challenge exercises must be represented");
        System.out.println("[OK] All 10 Fitness Challenges across Strength, Endurance & Repetition verified.");
    }

    private static void testGymTasksCatalog() {
        GymTaskType[] tasks = GymTaskType.values();
        assertTrue(tasks.length == 5, "Expected 5 playable Gym Tasks, got " + tasks.length);
        for (GymTaskType t : tasks) {
            assertTrue(t.getRequiredSteps() >= 1, "Task must have real completion steps: " + t);
            assertTrue(t.getRewardCash() > 0 && t.getRewardXp() > 0, "Task must grant rewards: " + t);
            assertTrue(t.getSummary() != null && t.getSummary().length() > 15, "Task needs clear instruction: " + t);
        }
        System.out.println("[OK] All 5 physical Gym Tasks & Trainer Assistance objectives verified.");
    }

    private static void testExerciseTypesCoverage() {
        assertTrue(ExerciseType.values().length == 14,
                "Expected 14 playable ExerciseTypes (including Pec Deck Chest Fly), got "
                        + ExerciseType.values().length);
        assertTrue(ExerciseType.PLANKS.isDurationBased(), "Planks must track duration");
        assertTrue(ExerciseType.TREADMILL_RUN.isDurationBased(), "Treadmill must track duration");
        assertTrue(ExerciseType.SPIN_CYCLING.isDurationBased(), "Spin cycling must track duration");
        assertTrue(!ExerciseType.BARBELL_DEADLIFT.isDurationBased(), "Deadlift must track valid reps");
        assertTrue(!ExerciseType.PULL_UPS.isDurationBased(), "Pull-ups must track valid reps");
        assertTrue(!ExerciseType.PEC_DECK.isDurationBased(), "Pec Deck must track valid reps");
        assertTrue(PecDeckController.evaluateFlyContractionCurve(0.0f) == 0.0f,
                "Pec Deck must begin at open start position (0.0)");
        assertTrue(PecDeckController.evaluateFlyContractionCurve(0.21f) > 0.35f
                        && PecDeckController.evaluateFlyContractionCurve(0.21f) < 0.65f,
                "Pec Deck mid-concentric must glide smoothly inward");
        assertTrue(PecDeckController.evaluateFlyContractionCurve(0.48f) == 1.0f,
                "Pec Deck peak contraction hold must reach exact 1.0");
        assertTrue(PecDeckController.evaluateFlyContractionCurve(0.96f) == 0.0f,
                "Pec Deck rep end must return cleanly to open start (0.0)");
        System.out.println("[OK] All 14 ExerciseType playable definitions & Pec Deck fly contraction curve verified.");
    }

    private static void testPhase5ContextualSocialAndInstagram() {
        NpcDialogueLibrary lib = new NpcDialogueLibrary();
        List<CharacterDefinition> roster = CharacterRoster.createNpcRoster();
        CharacterDefinition sofia = roster.stream().filter(d -> d.getId().equals("sofia_barista")).findFirst().orElseThrow();
        CharacterDefinition maya = roster.stream().filter(d -> d.getId().equals("coach_maya")).findFirst().orElseThrow();
        CharacterDefinition elena = roster.stream().filter(d -> d.getId().equals("elena")).findFirst().orElseThrow();
        CharacterDefinition marcus = roster.stream().filter(d -> d.getId().equals("big_marcus")).findFirst().orElseThrow();

        // 1. Barista Sofia exposes Cafe Menu action
        List<DialogueOption> sofiaOpts = lib.buildOptionsForNpc(sofia, new NpcMemory(), null);
        assertTrue(sofiaOpts.stream().anyMatch(o -> o.action() == OptionAction.OPEN_CAFE_MENU),
                "Barista Sofia must offer OPEN_CAFE_MENU option");

        // 2. Trainer exposes Help Task & Challenge Competition alongside Phase 4 advice options
        List<DialogueOption> mayaOpts = lib.buildOptionsForNpc(maya, new NpcMemory(), null);
        assertTrue(mayaOpts.stream().anyMatch(o -> o.action() == OptionAction.OFFER_HELP_TASK),
                "Trainer must expose OFFER_HELP_TASK");
        assertTrue(mayaOpts.stream().anyMatch(o -> o.action() == OptionAction.START_CHALLENGE_COMPETITION),
                "Trainer must expose START_CHALLENGE_COMPETITION");
        assertTrue(mayaOpts.stream().anyMatch(o -> o.action() == OptionAction.ASK_WORKOUT_ADVICE),
                "Trainer must preserve Phase 4 ASK_WORKOUT_ADVICE");

        // 3. Regular male rival exposes Challenge Competition; female preserves optional Instagram interaction!
        List<DialogueOption> marcusOpts = lib.buildOptionsForNpc(marcus, new NpcMemory(), null);
        assertTrue(marcusOpts.stream().anyMatch(o -> o.action() == OptionAction.START_CHALLENGE_COMPETITION),
                "Regular NPC must expose START_CHALLENGE_COMPETITION");

        List<DialogueOption> elenaOpts = lib.buildOptionsForNpc(elena, new NpcMemory(), null);
        assertTrue(elenaOpts.stream().anyMatch(o -> o.action() == OptionAction.TRIGGER_INSTAGRAM_EVENT),
                "Female member MUST preserve optional Instagram interaction!");

        // 4. Contextual greetings react to Cafe drink & Outdoor Street Workout location!
        CharacterStats stats = new CharacterStats(15.0);
        NpcMemory mem = new NpcMemory();
        mem.recordConversationStart(10f);
        String cafeGreet = lib.buildOpeningGreeting(marcus, mem, null, stats, NavZone.RESTING_LOUNGE, true);
        assertTrue(cafeGreet.toLowerCase().contains("shake") || cafeGreet.toLowerCase().contains("cafe")
                        || cafeGreet.toLowerCase().contains("order") || cafeGreet.toLowerCase().contains("drink"),
                "Cafe contextual greeting expected when holding drink in cafe, got: " + cafeGreet);

        String outdoorGreet = lib.buildOpeningGreeting(marcus, mem, null, stats, NavZone.OUTDOOR_STREET_WORKOUT, false);
        assertTrue(outdoorGreet.toLowerCase().contains("pull-up") || outdoorGreet.toLowerCase().contains("street")
                        || outdoorGreet.toLowerCase().contains("bar") || outdoorGreet.toLowerCase().contains("outdoor"),
                "Outdoor contextual greeting expected in street workout park, got: " + outdoorGreet);

        System.out.println("[OK] Phase 5 contextual social dialogue, Barista Sofia, Trainer tasks, Challenges, and preserved Instagram interaction verified.");
    }

    private static void testPhase8LocomotionAndMirrorPosing() {
        // 1. Verify complete 16-pose bodybuilding library (Front, Side, Back & Classic presentation poses)
        BodybuildingPose[] poses = BodybuildingPose.values();
        assertTrue(poses.length == 16, "Expected all 16 Phase 8 bodybuilding poses, got " + poses.length);
        for (int slot = 1; slot <= 16; slot++) {
            BodybuildingPose p = BodybuildingPose.fromSlotNumber(slot);
            assertTrue(p != null && p.getDisplayName() != null && !p.getDisplayName().isEmpty(),
                    "Missing bodybuilding pose slot #" + slot);
        }
        assertTrue(LockerRoomPosingSystem.isInsideLockerRoom(LockerRoomPosingSystem.POSING_SPOT),
                "Mirror posing spot must lie cleanly inside locker room bounds");

        // 2. Verify inertial acceleration, displacement-coupled stride anti-sliding, and smooth deceleration
        GymCollisionWorld collision = new GymCollisionWorld();
        PlayerController pc = new PlayerController();
        pc.getPosition().set(0f, 0f, -0.4f);
        float startCycle = pc.getWalkCycle();
        // Walk forward 0.4s -> speed ramps smoothly and walkCycle tracks actual displacement
        for (int i = 0; i < 24; i++) {
            pc.update(1f / 60f, true, false, false, false, false, false, 0f, collision);
        }
        assertTrue(pc.isMoving() && pc.getActualGroundSpeed() > 2.2f,
                "Player must accelerate smoothly to walk speed, got " + pc.getActualGroundSpeed());
        assertTrue(pc.getWalkCycle() > startCycle + 1.0f,
                "Displacement-coupled stride cycle must advance proportionally with travel");

        // Release keys -> decelerates smoothly to full rest (zero endless skating)
        for (int i = 0; i < 45; i++) {
            pc.update(1f / 60f, false, false, false, false, false, false, 0f, collision);
        }
        assertTrue(!pc.isMoving() && pc.getActualGroundSpeed() < 0.08f,
                "Player must decelerate smoothly to rest, got " + pc.getActualGroundSpeed());

        System.out.println("[OK] Phase 8 16-pose mirror bodybuilding library & anti-slide biomechanical locomotion verified.");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("Phase 5 Verification Failed: " + msg);
        }
    }
}
