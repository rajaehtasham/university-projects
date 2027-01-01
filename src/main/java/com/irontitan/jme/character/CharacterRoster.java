package com.irontitan.jme.character;

import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAppearance.Accessory;
import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.HairStyle;
import com.irontitan.jme.character.CharacterAppearance.LowerGarment;
import com.irontitan.jme.character.CharacterAppearance.MuscleDefinition;
import com.irontitan.jme.character.CharacterAppearance.ShoeStyle;
import com.irontitan.jme.character.CharacterAppearance.SkinTone;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.irontitan.jme.npc.NpcPersonality;
import com.irontitan.jme.npc.NpcRole;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;

import java.util.List;

/**
 * Provides the modular player character configuration and a diverse pool of 18 visually distinct
 * gym NPCs spanning Regular Gym Members (muscular, athletic, beginner male & athletic female),
 * Professional Personal Trainers, Front Desk Receptionist, Gym Security, and rotating Casual Visitors.
 */
public final class CharacterRoster {

    private CharacterRoster() {
    }

    public static CharacterAppearance createPlayerAppearance() {
        return new CharacterAppearance(
                BodyType.MALE,
                MuscleDefinition.ATHLETIC,
                SkinTone.MEDIUM,
                HairStyle.SIMPLE_PARTED,
                false,
                new ColorRGBA(0.20f, 0.14f, 0.10f, 1f),
                UpperGarment.TRACKSUIT_JACKET,
                LowerGarment.TRACKSUIT_TROUSERS,
                ShoeStyle.MODERN_RUNNER,
                new ColorRGBA(0.15f, 0.17f, 0.22f, 1f),
                new ColorRGBA(0.24f, 0.56f, 0.88f, 1f),
                new ColorRGBA(0.12f, 0.14f, 0.18f, 1f),
                new ColorRGBA(0.24f, 0.56f, 0.88f, 1f),
                new ColorRGBA(0.18f, 0.20f, 0.24f, 1f),
                new ColorRGBA(0.92f, 0.94f, 0.96f, 1f),
                1.00f,
                Accessory.NONE
        );
    }

    public static List<CharacterDefinition> createNpcRoster() {
        return List.of(
                // ============================================================
                // STAFF: RECEPTIONIST, PERSONAL TRAINERS & SECURITY (Always Active)
                // ============================================================
                // 1. Chloe — Front Desk Receptionist (behind Reception Desk facing +Z)
                new CharacterDefinition(
                        "chloe", "Chloe", "Front Desk Receptionist",
                        NpcRole.RECEPTIONIST, NpcPersonality.FRIENDLY,
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.FAIR, HairStyle.BUNS, false,
                                new ColorRGBA(0.26f, 0.16f, 0.11f, 1f),
                                UpperGarment.TRACKSUIT_JACKET, LowerGarment.TRACKSUIT_TROUSERS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.16f, 0.19f, 0.24f, 1f), new ColorRGBA(0.84f, 0.64f, 0.28f, 1f),
                                new ColorRGBA(0.13f, 0.15f, 0.19f, 1f), new ColorRGBA(0.84f, 0.64f, 0.28f, 1f),
                                new ColorRGBA(0.90f, 0.91f, 0.93f, 1f), new ColorRGBA(0.84f, 0.64f, 0.28f, 1f),
                                0.96f, Accessory.NONE),
                        0.45f, -10.28f, 0f,
                        "Welcome to Iron Titan Gym! Let me know if you need directions or a towel.",
                        AnimState.IDLE, true, true
                ),
                // 1b. Sofia — Recovery Cafe Barista / Receptionist (behind ShakeBar_1 counter facing +Z)
                new CharacterDefinition(
                        "sofia_barista", "Sofia", "Cafe Barista",
                        NpcRole.RECEPTIONIST, NpcPersonality.FRIENDLY,
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.OLIVE, HairStyle.ATHLETIC_PONYTAIL, false,
                                new ColorRGBA(0.20f, 0.12f, 0.08f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_LEGGINGS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.22f, 0.16f, 0.14f, 1f), new ColorRGBA(0.88f, 0.66f, 0.30f, 1f),
                                new ColorRGBA(0.14f, 0.14f, 0.17f, 1f), new ColorRGBA(0.88f, 0.66f, 0.30f, 1f),
                                new ColorRGBA(0.90f, 0.88f, 0.85f, 1f), new ColorRGBA(0.88f, 0.66f, 0.30f, 1f),
                                0.96f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(740), GymZoneBuilder.toWorldZ(720) - 0.72f, 0f,
                        "Welcome to the Recovery Cafe! Ready for a fresh protein shake, coffee, or smoothie?",
                        AnimState.IDLE, true, true
                ),
                // 2. Coach Kai — Muscular Boxing & Conditioning Personal Trainer
                new CharacterDefinition(
                        "coach_kai", "Coach Kai", "Personal Trainer",
                        NpcRole.TRAINER, NpcPersonality.CONFIDENT,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.MUSCULAR, SkinTone.MEDIUM, HairStyle.BUZZED, false,
                                new ColorRGBA(0.15f, 0.14f, 0.15f, 1f),
                                UpperGarment.ATHLETIC_TANK, LowerGarment.TRAINING_SHORTS, ShoeStyle.HIGH_TOP_LIFTING,
                                new ColorRGBA(0.13f, 0.14f, 0.16f, 1f), new ColorRGBA(0.88f, 0.36f, 0.16f, 1f),
                                new ColorRGBA(0.62f, 0.24f, 0.12f, 1f), new ColorRGBA(0.94f, 0.90f, 0.86f, 1f),
                                new ColorRGBA(0.16f, 0.16f, 0.18f, 1f), new ColorRGBA(0.88f, 0.36f, 0.16f, 1f),
                                1.04f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(1260), GymZoneBuilder.toWorldZ(560), -1.2f,
                        "Need help with your training today? Let's sharpen your conditioning and power!",
                        AnimState.IDLE_READY, true, true
                ),
                // 3. Coach Maya — Athletic Female Personal Trainer (Navy & Gold Staff Uniform)
                new CharacterDefinition(
                        "coach_maya", "Coach Maya", "Personal Trainer",
                        NpcRole.TRAINER, NpcPersonality.FRIENDLY,
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.OLIVE, HairStyle.ATHLETIC_PONYTAIL, false,
                                new ColorRGBA(0.16f, 0.12f, 0.10f, 1f),
                                UpperGarment.COMPRESSION_TOP, LowerGarment.ATHLETIC_LEGGINGS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.12f, 0.26f, 0.44f, 1f), new ColorRGBA(0.90f, 0.72f, 0.24f, 1f),
                                new ColorRGBA(0.12f, 0.14f, 0.18f, 1f), new ColorRGBA(0.90f, 0.72f, 0.24f, 1f),
                                new ColorRGBA(0.18f, 0.22f, 0.28f, 1f), new ColorRGBA(0.90f, 0.72f, 0.24f, 1f),
                                0.99f, Accessory.NONE),
                        -4.8f, -5.8f, 0.4f,
                        "Hey! Need a form check, workout plan, or motivation boost?",
                        AnimState.COACHING, true, true
                ),
                // 4. Trainer Devon — Strength & Hypertrophy Coach (Charcoal & Emerald Staff Kit)
                new CharacterDefinition(
                        "trainer_devon", "Trainer Devon", "Strength Coach",
                        NpcRole.TRAINER, NpcPersonality.SERIOUS,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.MUSCULAR, SkinTone.DARK, HairStyle.SIMPLE_PARTED, true,
                                new ColorRGBA(0.12f, 0.11f, 0.11f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_JOGGERS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.14f, 0.36f, 0.28f, 1f), new ColorRGBA(0.88f, 0.92f, 0.90f, 1f),
                                new ColorRGBA(0.13f, 0.14f, 0.16f, 1f), new ColorRGBA(0.18f, 0.48f, 0.36f, 1f),
                                new ColorRGBA(0.16f, 0.18f, 0.20f, 1f), new ColorRGBA(0.84f, 0.92f, 0.88f, 1f),
                                1.05f, Accessory.NONE),
                        5.2f, -5.6f, -0.5f,
                        "Clean mechanics build real strength. Ask me anytime if you want coaching.",
                        AnimState.IDLE, true, true
                ),
                // 5. Bouncer Tank — Heavyweight Gym Security
                new CharacterDefinition(
                        "bouncer_tank", "Bouncer Tank", "Gym Security",
                        NpcRole.SECURITY, NpcPersonality.SERIOUS,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.HEAVYWEIGHT, SkinTone.DARK, HairStyle.BUZZED, true,
                                new ColorRGBA(0.14f, 0.13f, 0.14f, 1f),
                                UpperGarment.TRACKSUIT_JACKET, LowerGarment.TRACKSUIT_TROUSERS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.12f, 0.13f, 0.16f, 1f), new ColorRGBA(0.76f, 0.62f, 0.24f, 1f),
                                new ColorRGBA(0.12f, 0.13f, 0.16f, 1f), new ColorRGBA(0.76f, 0.62f, 0.24f, 1f),
                                new ColorRGBA(0.12f, 0.12f, 0.14f, 1f), new ColorRGBA(0.76f, 0.62f, 0.24f, 1f),
                                1.12f, Accessory.NONE),
                        -1.6f, -7.6f, 0.1f,
                        "I keep the peace in Iron Titan Gym. Respect the equipment and other members.",
                        AnimState.IDLE_ARMS_CROSSED, true, true
                ),

                // ============================================================
                // REGULAR GYM MEMBERS (Muscular Male, Athletic Male, Beginner Male, Athletic Female)
                // ============================================================
                // 6. Big Marcus — Muscular Powerlifter (Confident)
                new CharacterDefinition(
                        "big_marcus", "Big Marcus", "Powerlifter",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.CONFIDENT,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.HEAVYWEIGHT, SkinTone.DARK, HairStyle.BUZZED, true,
                                new ColorRGBA(0.14f, 0.12f, 0.11f, 1f),
                                UpperGarment.ATHLETIC_TANK, LowerGarment.TRAINING_SHORTS, ShoeStyle.HIGH_TOP_LIFTING,
                                new ColorRGBA(0.56f, 0.14f, 0.16f, 1f), new ColorRGBA(0.88f, 0.86f, 0.84f, 1f),
                                new ColorRGBA(0.13f, 0.14f, 0.16f, 1f), new ColorRGBA(0.56f, 0.14f, 0.16f, 1f),
                                new ColorRGBA(0.16f, 0.16f, 0.18f, 1f), new ColorRGBA(0.76f, 0.18f, 0.18f, 1f),
                                1.08f, Accessory.LIFTING_BELT),
                        GymZoneBuilder.toWorldX(250), GymZoneBuilder.toWorldZ(260), 0.3f,
                        "Deadlifts and squats built these shoulders. Wanna test your power?",
                        AnimState.IDLE, true, false
                ),
                // 7. Chad — Muscular Bench Bro (Funny)
                new CharacterDefinition(
                        "chad", "Chad", "Bench Bro",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.FUNNY,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.MUSCULAR, SkinTone.TAN, HairStyle.SIMPLE_PARTED, false,
                                new ColorRGBA(0.68f, 0.52f, 0.24f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_JOGGERS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.18f, 0.36f, 0.56f, 1f), new ColorRGBA(0.88f, 0.90f, 0.94f, 1f),
                                new ColorRGBA(0.36f, 0.38f, 0.42f, 1f), new ColorRGBA(0.18f, 0.36f, 0.56f, 1f),
                                new ColorRGBA(0.22f, 0.24f, 0.28f, 1f), new ColorRGBA(0.90f, 0.92f, 0.95f, 1f),
                                1.02f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(460), GymZoneBuilder.toWorldZ(250), -0.4f,
                        "Everyday is chest day bro! Try the Bench Press or Squat Rack!",
                        AnimState.IDLE, true, false
                ),
                // 8. Elena — Athletic Female Cardio Athlete (Friendly — preserves ID for --verify-characters!)
                new CharacterDefinition(
                        "elena", "Elena", "Cardio Athlete",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.FRIENDLY,
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.LIGHT, HairStyle.ATHLETIC_PONYTAIL, false,
                                new ColorRGBA(0.34f, 0.18f, 0.12f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_LEGGINGS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.16f, 0.48f, 0.52f, 1f), new ColorRGBA(0.90f, 0.94f, 0.95f, 1f),
                                new ColorRGBA(0.13f, 0.15f, 0.19f, 1f), new ColorRGBA(0.16f, 0.48f, 0.52f, 1f),
                                new ColorRGBA(0.86f, 0.88f, 0.90f, 1f), new ColorRGBA(0.16f, 0.48f, 0.52f, 1f),
                                0.98f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(310), GymZoneBuilder.toWorldZ(840), 0.8f,
                        "Treadmills, bikes, and rowers keep your energy regenerating fast.",
                        AnimState.IDLE, true, false
                ),
                // 9. Mia — Athletic Female All-Rounder (Confident)
                new CharacterDefinition(
                        "mia", "Mia", "All-Rounder",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.CONFIDENT,
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.TAN, HairStyle.LONG, false,
                                new ColorRGBA(0.24f, 0.14f, 0.10f, 1f),
                                UpperGarment.TRACKSUIT_JACKET, LowerGarment.ATHLETIC_LEGGINGS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.42f, 0.20f, 0.38f, 1f), new ColorRGBA(0.92f, 0.78f, 0.88f, 1f),
                                new ColorRGBA(0.16f, 0.14f, 0.20f, 1f), new ColorRGBA(0.42f, 0.20f, 0.38f, 1f),
                                new ColorRGBA(0.86f, 0.84f, 0.88f, 1f), new ColorRGBA(0.46f, 0.22f, 0.42f, 1f),
                                0.97f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(880), GymZoneBuilder.toWorldZ(320), 0.1f,
                        "Pull-ups, squats, rowing—true athletes master every station.",
                        AnimState.IDLE, true, false
                ),
                // 10. Viktor — Heavyweight Powerlifter (Serious)
                new CharacterDefinition(
                        "viktor", "Viktor", "Powerlifter",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.SERIOUS,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.HEAVYWEIGHT, SkinTone.LIGHT, HairStyle.BUZZED, true,
                                new ColorRGBA(0.44f, 0.42f, 0.40f, 1f),
                                UpperGarment.TRACKSUIT_JACKET, LowerGarment.TRACKSUIT_TROUSERS, ShoeStyle.HIGH_TOP_LIFTING,
                                new ColorRGBA(0.22f, 0.25f, 0.30f, 1f), new ColorRGBA(0.86f, 0.32f, 0.18f, 1f),
                                new ColorRGBA(0.14f, 0.15f, 0.18f, 1f), new ColorRGBA(0.86f, 0.32f, 0.18f, 1f),
                                new ColorRGBA(0.22f, 0.22f, 0.25f, 1f), new ColorRGBA(0.86f, 0.32f, 0.18f, 1f),
                                1.09f, Accessory.LIFTING_BELT),
                        GymZoneBuilder.toWorldX(1200), GymZoneBuilder.toWorldZ(310), FastMath.PI,
                        "Strongest lifter in the east wing. Respect the iron.",
                        AnimState.IDLE, true, false
                ),
                // 11. Tiny Tim — Lean Beginner (Friendly)
                new CharacterDefinition(
                        "tiny_tim", "Tiny Tim", "Beginner Member",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.FRIENDLY,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.LEAN, SkinTone.LIGHT, HairStyle.SIMPLE_PARTED, false,
                                new ColorRGBA(0.42f, 0.28f, 0.16f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.TRAINING_SHORTS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.24f, 0.44f, 0.30f, 1f), new ColorRGBA(0.88f, 0.92f, 0.88f, 1f),
                                new ColorRGBA(0.18f, 0.20f, 0.24f, 1f), new ColorRGBA(0.24f, 0.44f, 0.30f, 1f),
                                new ColorRGBA(0.84f, 0.86f, 0.88f, 1f), new ColorRGBA(0.24f, 0.44f, 0.30f, 1f),
                                0.92f, Accessory.NONE),
                        -2.4f, 4.4f, -0.6f,
                        "I just started this week! Grab a shake at the Shake Bar after your workout.",
                        AnimState.IDLE, true, false
                ),
                // 12. Sara — Athletic Female Member (Social)
                new CharacterDefinition(
                        "sara", "Sara", "Fitness Member",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.SOCIAL,
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.MEDIUM, HairStyle.ATHLETIC_PONYTAIL, false,
                                new ColorRGBA(0.66f, 0.50f, 0.26f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.TRACKSUIT_TROUSERS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.58f, 0.26f, 0.32f, 1f), new ColorRGBA(0.94f, 0.88f, 0.90f, 1f),
                                new ColorRGBA(0.16f, 0.18f, 0.22f, 1f), new ColorRGBA(0.76f, 0.38f, 0.46f, 1f),
                                new ColorRGBA(0.88f, 0.86f, 0.88f, 1f), new ColorRGBA(0.62f, 0.28f, 0.36f, 1f),
                                0.99f, Accessory.NONE),
                        -0.8f, 4.5f, 0.5f,
                        "Hydration and good gym friends make every workout fly by!",
                        AnimState.IDLE, true, false
                ),
                // 13. Daniel — Lean Beginner Male (Shy)
                new CharacterDefinition(
                        "daniel", "Daniel", "Beginner Member",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.SHY,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.LEAN, SkinTone.MEDIUM, HairStyle.SIMPLE_PARTED, false,
                                new ColorRGBA(0.22f, 0.17f, 0.13f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_JOGGERS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.52f, 0.54f, 0.58f, 1f), new ColorRGBA(0.18f, 0.34f, 0.56f, 1f),
                                new ColorRGBA(0.15f, 0.22f, 0.34f, 1f), new ColorRGBA(0.84f, 0.86f, 0.90f, 1f),
                                new ColorRGBA(0.24f, 0.42f, 0.66f, 1f), new ColorRGBA(0.92f, 0.94f, 0.96f, 1f),
                                0.96f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(520), GymZoneBuilder.toWorldZ(560), 1.4f,
                        "Trying to stay consistent every day. Form comes before heavy weight!",
                        AnimState.IDLE, true, false
                ),
                // 14. Alex — Athletic Lean Member (Friendly)
                new CharacterDefinition(
                        "alex", "Alex", "Athletic Member",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.FRIENDLY,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.ATHLETIC, SkinTone.TAN, HairStyle.LONG, false,
                                new ColorRGBA(0.28f, 0.19f, 0.14f, 1f),
                                UpperGarment.COMPRESSION_TOP, LowerGarment.ATHLETIC_JOGGERS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.18f, 0.32f, 0.40f, 1f), new ColorRGBA(0.84f, 0.90f, 0.92f, 1f),
                                new ColorRGBA(0.14f, 0.15f, 0.18f, 1f), new ColorRGBA(0.18f, 0.32f, 0.40f, 1f),
                                new ColorRGBA(0.82f, 0.84f, 0.86f, 1f), new ColorRGBA(0.18f, 0.32f, 0.40f, 1f),
                                1.00f, Accessory.NONE),
                        12.8f, -5.6f, -2.2f,
                        "Supersets keep the pump going all session.",
                        AnimState.IDLE, true, false
                ),

                // ============================================================
                // POOLED MEMBERS & CASUAL VISITORS (Enter/Exit Naturally Through Main Doors!)
                // ============================================================
                // 15. Rex — Heavyweight Combat Rival (Confident — enters through doors!)
                new CharacterDefinition(
                        "rex", "Rex", "Combat Regular",
                        NpcRole.REGULAR_MEMBER, NpcPersonality.CONFIDENT,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.HEAVYWEIGHT, SkinTone.TAN, HairStyle.BUZZED, true,
                                new ColorRGBA(0.16f, 0.13f, 0.12f, 1f),
                                UpperGarment.COMPRESSION_TOP, LowerGarment.TRACKSUIT_TROUSERS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.50f, 0.14f, 0.16f, 1f), new ColorRGBA(0.90f, 0.90f, 0.92f, 1f),
                                new ColorRGBA(0.12f, 0.13f, 0.16f, 1f), new ColorRGBA(0.66f, 0.16f, 0.18f, 1f),
                                new ColorRGBA(0.58f, 0.14f, 0.14f, 1f), new ColorRGBA(0.92f, 0.92f, 0.94f, 1f),
                                1.06f, Accessory.NONE),
                        -3.55f, -12.35f, 0f,
                        "Don't get in my way unless you're ready to eat a heavy hook.",
                        AnimState.IDLE, false, false
                ),
                // 16. Jayden — Casual Visitor (Funny — loves Shake Bar, jokes, phone)
                new CharacterDefinition(
                        "jayden", "Jayden", "Casual Visitor",
                        NpcRole.CASUAL_VISITOR, NpcPersonality.FUNNY,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.ATHLETIC, SkinTone.MEDIUM, HairStyle.SIMPLE_PARTED, false,
                                new ColorRGBA(0.18f, 0.14f, 0.12f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_JOGGERS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.14f, 0.50f, 0.56f, 1f), new ColorRGBA(0.94f, 0.86f, 0.36f, 1f),
                                new ColorRGBA(0.18f, 0.20f, 0.24f, 1f), new ColorRGBA(0.14f, 0.50f, 0.56f, 1f),
                                new ColorRGBA(0.90f, 0.90f, 0.92f, 1f), new ColorRGBA(0.14f, 0.50f, 0.56f, 1f),
                                0.99f, Accessory.NONE),
                        -3.55f, -12.35f, 0f,
                        "I came here for fitness. Now I'm mostly hydrating and cracking jokes.",
                        AnimState.IDLE, false, false
                ),
                // 17. Nina — Athletic Female Casual Visitor (Social — cafe, friends, cardio)
                new CharacterDefinition(
                        "nina", "Nina", "Casual Visitor",
                        NpcRole.CASUAL_VISITOR, NpcPersonality.SOCIAL,
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.DARK, HairStyle.BUNS, false,
                                new ColorRGBA(0.14f, 0.11f, 0.10f, 1f),
                                UpperGarment.COMPRESSION_TOP, LowerGarment.ATHLETIC_LEGGINGS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.76f, 0.34f, 0.28f, 1f), new ColorRGBA(0.96f, 0.90f, 0.86f, 1f),
                                new ColorRGBA(0.14f, 0.14f, 0.17f, 1f), new ColorRGBA(0.76f, 0.34f, 0.28f, 1f),
                                new ColorRGBA(0.92f, 0.90f, 0.88f, 1f), new ColorRGBA(0.76f, 0.34f, 0.28f, 1f),
                                0.96f, Accessory.NONE),
                        -3.55f, -12.35f, 0f,
                        "Love the vibe at Iron Titan—great music, great shakes, great workouts!",
                        AnimState.IDLE, false, false
                ),
                // 18. Omar — Lean Casual Visitor (Shy — quiet workouts, resting, phone)
                new CharacterDefinition(
                        "omar", "Omar", "Casual Visitor",
                        NpcRole.CASUAL_VISITOR, NpcPersonality.SHY,
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.LEAN, SkinTone.OLIVE, HairStyle.SIMPLE_PARTED, true,
                                new ColorRGBA(0.16f, 0.13f, 0.11f, 1f),
                                UpperGarment.TRACKSUIT_JACKET, LowerGarment.TRAINING_SHORTS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.32f, 0.38f, 0.24f, 1f), new ColorRGBA(0.88f, 0.86f, 0.78f, 1f),
                                new ColorRGBA(0.16f, 0.17f, 0.19f, 1f), new ColorRGBA(0.32f, 0.38f, 0.24f, 1f),
                                new ColorRGBA(0.24f, 0.25f, 0.28f, 1f), new ColorRGBA(0.88f, 0.86f, 0.78f, 1f),
                                0.98f, Accessory.NONE),
                        -3.55f, -12.35f, 0f,
                        "Just trying to get a quiet workout in before dinner.",
                        AnimState.IDLE, false, false
                )
        );
    }
}
