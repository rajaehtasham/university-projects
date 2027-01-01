package com.irontitan.jme;

import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.HairStyle;
import com.irontitan.jme.character.CharacterDefinition;
import com.irontitan.jme.character.CharacterRoster;
import com.irontitan.jme.npc.EquipmentReservationManager;
import com.irontitan.jme.npc.GymActivitySpot;
import com.irontitan.jme.npc.GymActivitySpot.SpotCategory;
import com.irontitan.jme.npc.GymNavGrid;
import com.irontitan.jme.npc.GymNavGrid.NavZone;
import com.irontitan.jme.npc.NpcDialogueLibrary;
import com.irontitan.jme.npc.NpcDialogueLibrary.DialogueCategory;
import com.irontitan.jme.npc.NpcDialogueLibrary.DialogueOption;
import com.irontitan.jme.npc.NpcDialogueLibrary.OptionAction;
import com.irontitan.jme.npc.NpcMemory;
import com.irontitan.jme.npc.NpcMemory.Attitude;
import com.irontitan.jme.npc.NpcPersonality;
import com.irontitan.jme.npc.NpcRole;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.MuscleGroup;
import com.jme3.math.Vector3f;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Automated Phase 4 verification test validating character variety, NavGrid A* reachability
 * to every gym station & zone, equipment reservation mutual exclusion, personality differentiation,
 * dialogue repetition prevention, per-NPC memory, trainer context advice, and optional Instagram hook.
 */
public final class Phase4NpcVerificationTest {

    public static void main(String[] args) {
        testRosterVariety();
        testNavGridReachability();
        testEquipmentReservations();
        testPersonalitiesInfluenceBehavior();
        testDialogueMemoryAndInstagramHook();
        System.out.println("PHASE 4 ALL AUTOMATED VERIFICATION CHECKS PASSED!");
    }

    private static void testRosterVariety() {
        List<CharacterDefinition> roster = CharacterRoster.createNpcRoster();
        assertTrue(roster.size() >= 18, "Expected 18+ distinct NPCs in roster, got " + roster.size());

        Set<String> ids = new HashSet<>();
        Set<NpcRole> roles = EnumSet.noneOf(NpcRole.class);
        Set<NpcPersonality> personalities = EnumSet.noneOf(NpcPersonality.class);
        int femaleCount = 0;
        int maleCount = 0;

        for (CharacterDefinition def : roster) {
            assertTrue(ids.add(def.getId()), "Duplicate NPC ID: " + def.getId());
            assertTrue(def.getAppearance().getHairStyle() != null && def.getAppearance().getHairStyle() != HairStyle.NONE,
                    "NPC must have complete hairstyle (no unintended bald head): " + def.getId());
            roles.add(def.getNpcRole());
            personalities.add(def.getPersonality());
            if (def.getAppearance().getBodyType() == BodyType.FEMALE) femaleCount++;
            else maleCount++;
        }

        assertTrue(roles.contains(NpcRole.REGULAR_MEMBER), "Missing regular members");
        assertTrue(roles.contains(NpcRole.TRAINER), "Missing personal trainers");
        assertTrue(roles.contains(NpcRole.RECEPTIONIST), "Missing receptionist");
        assertTrue(roles.contains(NpcRole.CASUAL_VISITOR), "Missing casual visitors");
        assertTrue(personalities.size() == NpcPersonality.values().length,
                "All 6 personality types must be represented in roster");
        assertTrue(femaleCount >= 5 && maleCount >= 10,
                "Expected diverse male & female population, got M=" + maleCount + ", F=" + femaleCount);
        System.out.println("[OK] Roster variety: " + roster.size() + " distinct NPCs (" + maleCount + "M/" + femaleCount + "F), all 6 personalities & all roles covered.");
    }

    private static void testNavGridReachability() {
        GymCollisionWorld collision = new GymCollisionWorld();
        GymNavGrid nav = new GymNavGrid(collision);
        EquipmentReservationManager res = new EquipmentReservationManager();
        Random rng = new Random(7);

        // Every semantic NavZone must contain reachable waypoints
        for (NavZone z : NavZone.values()) {
            Vector3f pt = nav.pickRandomPointInZone(z, rng);
            List<Vector3f> path = nav.findPath(GymNavGrid.ENTRANCE_WELCOME_MAT, pt);
            assertTrue(!path.isEmpty(), "Entrance must be able to reach zone " + z);
        }

        // Every non-receptionist equipment/resting approach spot must be reachable from gym center & entrance!
        int spotsChecked = 0;
        for (GymActivitySpot spot : res.getAllSpots()) {
            if (spot.getCategory() == SpotCategory.RECEPTION_DESK) {
                continue;
            }
            List<Vector3f> path = nav.findPath(GymNavGrid.ENTRANCE_WELCOME_MAT, spot.getApproachPos());
            assertTrue(!path.isEmpty(), "Unreachable activity spot from entrance: " + spot.getId()
                    + " @ " + spot.getApproachPos());
            spotsChecked++;
        }

        // Locker room interior bench must be reachable through the open archway
        List<Vector3f> lockerPath = nav.findPath(new Vector3f(0f, 0f, 2.0f), new Vector3f(-0.30f, 0f, 8.20f));
        assertTrue(!lockerPath.isEmpty(), "Locker room interior must be navigable through central portal");
        System.out.println("[OK] NavGrid A* verified: all 8 zones + " + spotsChecked + " equipment/resting spots + locker portal reachable!");
    }

    private static void testEquipmentReservations() {
        EquipmentReservationManager res = new EquipmentReservationManager();

        assertTrue(res.tryReserve("Bench_1", "big_marcus"), "Marcus should reserve Bench_1");
        assertTrue(!res.tryReserve("Bench_1", "chad"), "Chad must be blocked while Bench_1 is occupied");
        assertTrue("big_marcus".equals(res.getOccupant("Bench_1")), "Bench_1 occupant must be big_marcus");

        res.release("Bench_1", "big_marcus");
        assertTrue(!res.isOccupied("Bench_1"), "Bench_1 must be free after release");
        assertTrue(res.tryReserve("Bench_1", "chad"), "Chad can reserve Bench_1 once free");

        // Player sync takes ownership cleanly
        res.release("Bench_1", "chad");
        res.syncPlayerStation("Bench_1");
        assertTrue(res.isOccupiedByOther("Bench_1", "big_marcus"), "NPC must see player-occupied Bench_1 as busy");
        res.syncPlayerStation(null);
        assertTrue(!res.isOccupied("Bench_1"), "Bench_1 must release when player finishes");

        // Verify all required equipment categories exist
        Set<SpotCategory> cats = EnumSet.noneOf(SpotCategory.class);
        for (GymActivitySpot s : res.getAllSpots()) {
            cats.add(s.getCategory());
        }
        assertTrue(cats.contains(SpotCategory.WEIGHTLIFTING), "Missing weightlifting spots");
        assertTrue(cats.contains(SpotCategory.CARDIO), "Missing cardio spots");
        assertTrue(cats.contains(SpotCategory.MACHINE), "Missing machine spots");
        assertTrue(cats.contains(SpotCategory.CAFE_SEAT), "Missing cafe stools");
        assertTrue(cats.contains(SpotCategory.REST_BENCH), "Missing resting benches");
        System.out.println("[OK] Equipment reservation mutual exclusion & player sync verified across " + res.getAllSpots().size() + " spots.");
    }

    private static void testPersonalitiesInfluenceBehavior() {
        assertTrue(NpcPersonality.SERIOUS.getExerciseWeight() > NpcPersonality.SOCIAL.getExerciseWeight(),
                "Serious NPCs must prioritize exercise more than Social NPCs");
        assertTrue(NpcPersonality.SOCIAL.getSocialWeight() > NpcPersonality.SERIOUS.getSocialWeight(),
                "Social NPCs must socialize more than Serious NPCs");
        assertTrue(NpcPersonality.SHY.getGreetPlayerChance() < NpcPersonality.FRIENDLY.getGreetPlayerChance(),
                "Shy NPCs must greet player less often than Friendly NPCs");
        assertTrue(NpcPersonality.SHY.getPhoneWeight() > NpcPersonality.CONFIDENT.getPhoneWeight(),
                "Shy NPCs should default to phone/solo time more than Confident NPCs");
        System.out.println("[OK] All 6 personality behavioural weights verified.");
    }

    private static void testDialogueMemoryAndInstagramHook() {
        NpcDialogueLibrary lib = new NpcDialogueLibrary();
        List<CharacterDefinition> roster = CharacterRoster.createNpcRoster();
        CharacterDefinition maya = roster.stream().filter(d -> d.getId().equals("coach_maya")).findFirst().orElseThrow();
        CharacterDefinition elena = roster.stream().filter(d -> d.getId().equals("elena")).findFirst().orElseThrow();
        CharacterDefinition chloe = roster.stream().filter(d -> d.getId().equals("chloe")).findFirst().orElseThrow();
        CharacterDefinition chad = roster.stream().filter(d -> d.getId().equals("chad")).findFirst().orElseThrow();

        CharacterStats stats = new CharacterStats(15.0);
        stats.setMuscle(MuscleGroup.LEGS, 8.0); // Lowest muscle -> trainer advice should target LEGS!

        // 1. Trainer dialogue options & context-sensitive advice + memory isolation
        NpcMemory mayaMem = new NpcMemory();
        NpcMemory elenaMem = new NpcMemory();

        List<DialogueOption> trainerOpts = lib.buildOptionsForNpc(maya, mayaMem, null);
        assertTrue(trainerOpts.stream().anyMatch(o -> o.action() == OptionAction.ASK_WORKOUT_ADVICE), "Trainer needs workout advice option");
        assertTrue(trainerOpts.stream().anyMatch(o -> o.action() == OptionAction.ASK_EQUIPMENT_HELP), "Trainer needs equipment help option");
        assertTrue(trainerOpts.stream().anyMatch(o -> o.action() == OptionAction.ASK_TRAINING_PLAN), "Trainer needs training plan option");
        assertTrue(trainerOpts.stream().anyMatch(o -> o.action() == OptionAction.ASK_MOTIVATION), "Trainer needs motivation option");
        assertTrue(trainerOpts.stream().noneMatch(o -> o.action() == OptionAction.TRIGGER_INSTAGRAM_EVENT), "Trainer should NOT show Instagram trigger");

        mayaMem.recordConversationStart(10f);
        String advice = lib.buildResponseForAction(maya, mayaMem, OptionAction.ASK_WORKOUT_ADVICE, null, stats, 12f);
        assertTrue(advice.toLowerCase().contains("leg") || advice.toLowerCase().contains("squat"),
                "Trainer advice should adapt to lowest stat (LEGS), got: " + advice);
        assertTrue(mayaMem.hasReceivedAdvice(), "Maya memory must record advice given");
        assertTrue(!elenaMem.hasReceivedAdvice() && !elenaMem.hasMetPlayer(), "Memory must be isolated per NPC, not global");

        // 2. Female gym member exposes OPTIONAL Instagram trigger; Receptionist & Male do NOT
        List<DialogueOption> elenaOpts = lib.buildOptionsForNpc(elena, elenaMem, null);
        assertTrue(elenaOpts.stream().anyMatch(o -> o.action() == OptionAction.TRIGGER_INSTAGRAM_EVENT),
                "Female gym member must preserve optional Instagram interaction option");
        List<DialogueOption> chloeOpts = lib.buildOptionsForNpc(chloe, new NpcMemory(), null);
        assertTrue(chloeOpts.stream().noneMatch(o -> o.action() == OptionAction.TRIGGER_INSTAGRAM_EVENT),
                "Receptionist should not expose Instagram slap trigger");
        List<DialogueOption> chadOpts = lib.buildOptionsForNpc(chad, new NpcMemory(), null);
        assertTrue(chadOpts.stream().noneMatch(o -> o.action() == OptionAction.TRIGGER_INSTAGRAM_EVENT),
                "Male member should not expose Instagram slap trigger");

        // 3. First interaction vs second interaction vs rude attitude memory
        String firstGreet = lib.buildOpeningGreeting(elena, elenaMem, null, stats);
        assertTrue(firstGreet.toLowerCase().contains("met") || firstGreet.toLowerCase().contains("elena"),
                "First interaction should introduce NPC: " + firstGreet);
        elenaMem.recordConversationStart(20f);
        String secondGreet = lib.buildOpeningGreeting(elena, elenaMem, null, stats);
        assertTrue(secondGreet.toLowerCase().contains("again") || secondGreet.toLowerCase().contains("good to see"),
                "Second interaction should remember player: " + secondGreet);

        NpcMemory chadMem = new NpcMemory();
        chadMem.recordConversationStart(25f);
        lib.buildResponseForAction(chad, chadMem, OptionAction.TEASE_RUDE, null, stats, 26f);
        assertTrue(chadMem.getAttitude() == Attitude.ANNOYED, "Rude choice should record ANNOYED attitude");

        // 4. Repetition prevention across consecutive funny lines
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 8; i++) {
            String line = lib.pickFunnyLineForCategory(DialogueCategory.WORKOUT_JOKES);
            assertTrue(seen.add(line), "Repetition guard failed on line: " + line);
        }

        System.out.println("[OK] Dialogue library, repetition prevention, per-NPC memory, trainer adaptation, and optional Instagram hook verified.");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("Phase 4 Verification Failed: " + msg);
        }
    }
}
