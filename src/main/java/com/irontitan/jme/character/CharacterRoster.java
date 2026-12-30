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
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;

import java.util.List;

/**
 * Provides the modular player character configuration (complete fitted athletic tracksuit + sneakers)
 * and 12 visually distinct NPC configurations with varied athletic outfits, hairstyles, and skin tones.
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
                new ColorRGBA(0.20f, 0.14f, 0.10f, 1f), // Rich dark brown hair
                UpperGarment.TRACKSUIT_JACKET,
                LowerGarment.TRACKSUIT_TROUSERS,
                ShoeStyle.MODERN_RUNNER,
                new ColorRGBA(0.15f, 0.17f, 0.22f, 1f), // Slate charcoal tracksuit jacket
                new ColorRGBA(0.24f, 0.56f, 0.88f, 1f), // Modern athletic cobalt stripe accent
                new ColorRGBA(0.12f, 0.14f, 0.18f, 1f), // Matching charcoal tracksuit trousers
                new ColorRGBA(0.24f, 0.56f, 0.88f, 1f), // Matching cobalt leg stripe accent
                new ColorRGBA(0.18f, 0.20f, 0.24f, 1f), // Dark mesh/leather modern athletic sneakers
                new ColorRGBA(0.92f, 0.94f, 0.96f, 1f), // Crisp white swoosh & laces
                1.00f,
                Accessory.NONE
        );
    }

    public static List<CharacterDefinition> createNpcRoster() {
        return List.of(
                // 1. Big Marcus — muscular powerlifter (Weights area)
                new CharacterDefinition(
                        "big_marcus", "Big Marcus", "Powerlifter",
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
                        AnimState.FLEXING
                ),
                // 2. Chad — athletic gym bro (Weights area)
                new CharacterDefinition(
                        "chad", "Chad", "Bench Bro",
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
                        AnimState.BICEP_CURL
                ),
                // 3. Elena — primary athletic female character (Cardio zone, athletic ponytail + fitted top + leggings)
                new CharacterDefinition(
                        "elena", "Elena", "Cardio Athlete",
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.LIGHT, HairStyle.ATHLETIC_PONYTAIL, false,
                                new ColorRGBA(0.34f, 0.18f, 0.12f, 1f), // Natural rich chestnut brown
                                UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_LEGGINGS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.16f, 0.48f, 0.52f, 1f), new ColorRGBA(0.90f, 0.94f, 0.95f, 1f),
                                new ColorRGBA(0.13f, 0.15f, 0.19f, 1f), new ColorRGBA(0.16f, 0.48f, 0.52f, 1f),
                                new ColorRGBA(0.86f, 0.88f, 0.90f, 1f), new ColorRGBA(0.16f, 0.48f, 0.52f, 1f),
                                0.98f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(310), GymZoneBuilder.toWorldZ(840), 0.8f,
                        "Treadmills, bikes, and rowers keep your energy regenerating fast.",
                        AnimState.IDLE_READY
                ),
                // 4. Coach Kai — muscular boxing trainer (Combat zone)
                new CharacterDefinition(
                        "coach_kai", "Coach Kai", "Sparring Boxer",
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.MUSCULAR, SkinTone.MEDIUM, HairStyle.BUZZED, false,
                                new ColorRGBA(0.15f, 0.14f, 0.15f, 1f),
                                UpperGarment.ATHLETIC_TANK, LowerGarment.TRAINING_SHORTS, ShoeStyle.HIGH_TOP_LIFTING,
                                new ColorRGBA(0.13f, 0.14f, 0.16f, 1f), new ColorRGBA(0.88f, 0.36f, 0.16f, 1f),
                                new ColorRGBA(0.62f, 0.24f, 0.12f, 1f), new ColorRGBA(0.94f, 0.90f, 0.86f, 1f),
                                new ColorRGBA(0.16f, 0.16f, 0.18f, 1f), new ColorRGBA(0.88f, 0.36f, 0.16f, 1f),
                                1.04f, Accessory.BOXING_GLOVES),
                        GymZoneBuilder.toWorldX(1340), GymZoneBuilder.toWorldZ(780), -1.2f,
                        "Hit the Heavy Bags to build Combat skill, then spar me in the ring!",
                        AnimState.PUNCHING
                ),
                // 5. Mia — athletic female crossfitter (Machines zone, natural long hair + gym jacket + leggings)
                new CharacterDefinition(
                        "mia", "Mia", "All-Rounder",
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
                        AnimState.SQUAT
                ),
                // 6. Rex — broad muscular rival (Combat zone)
                new CharacterDefinition(
                        "rex", "Rex", "Gym Rival",
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.HEAVYWEIGHT, SkinTone.TAN, HairStyle.BUZZED, true,
                                new ColorRGBA(0.16f, 0.13f, 0.12f, 1f),
                                UpperGarment.COMPRESSION_TOP, LowerGarment.TRACKSUIT_TROUSERS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.50f, 0.14f, 0.16f, 1f), new ColorRGBA(0.90f, 0.90f, 0.92f, 1f),
                                new ColorRGBA(0.12f, 0.13f, 0.16f, 1f), new ColorRGBA(0.66f, 0.16f, 0.18f, 1f),
                                new ColorRGBA(0.58f, 0.14f, 0.14f, 1f), new ColorRGBA(0.92f, 0.92f, 0.94f, 1f),
                                1.06f, Accessory.BOXING_GLOVES),
                        GymZoneBuilder.toWorldX(1490), GymZoneBuilder.toWorldZ(850), 2.1f,
                        "Don't get in my way unless you're ready to eat a heavy hook.",
                        AnimState.BLOCKING
                ),
                // 7. Tiny Tim — lean beginner (Recovery lounge)
                new CharacterDefinition(
                        "tiny_tim", "Tiny Tim", "Helpful Regular",
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.LEAN, SkinTone.LIGHT, HairStyle.SIMPLE_PARTED, false,
                                new ColorRGBA(0.42f, 0.28f, 0.16f, 1f),
                                UpperGarment.FITTED_TSHIRT, LowerGarment.TRAINING_SHORTS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.24f, 0.44f, 0.30f, 1f), new ColorRGBA(0.88f, 0.92f, 0.88f, 1f),
                                new ColorRGBA(0.18f, 0.20f, 0.24f, 1f), new ColorRGBA(0.24f, 0.44f, 0.30f, 1f),
                                new ColorRGBA(0.84f, 0.86f, 0.88f, 1f), new ColorRGBA(0.24f, 0.44f, 0.30f, 1f),
                                0.92f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(840), GymZoneBuilder.toWorldZ(860), -0.6f,
                        "I just started today! If you're hurt, grab a shake at the Shake Bar.",
                        AnimState.IDLE
                ),
                // 8. Viktor — tall muscular powerlifter (Machines/East wing)
                new CharacterDefinition(
                        "viktor", "Viktor", "Powerlifter",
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
                        AnimState.SHOULDER_PRESS
                ),
                // 9. Bouncer Tank — large security (Recovery/Entrance)
                new CharacterDefinition(
                        "bouncer_tank", "Bouncer Tank", "Gym Bouncer",
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.HEAVYWEIGHT, SkinTone.DARK, HairStyle.BUZZED, true,
                                new ColorRGBA(0.14f, 0.13f, 0.14f, 1f),
                                UpperGarment.TRACKSUIT_JACKET, LowerGarment.TRACKSUIT_TROUSERS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.12f, 0.13f, 0.16f, 1f), new ColorRGBA(0.76f, 0.62f, 0.24f, 1f),
                                new ColorRGBA(0.12f, 0.13f, 0.16f, 1f), new ColorRGBA(0.76f, 0.62f, 0.24f, 1f),
                                new ColorRGBA(0.12f, 0.12f, 0.14f, 1f), new ColorRGBA(0.76f, 0.62f, 0.24f, 1f),
                                1.12f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(900), GymZoneBuilder.toWorldZ(960), FastMath.PI,
                        "I keep the peace in Iron Titan Gym. Only fight fair spars!",
                        AnimState.IDLE_ARMS_CROSSED
                ),
                // 10. Daniel — athletic member (Cardio/Center)
                new CharacterDefinition(
                        "daniel", "Daniel", "Beginner",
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
                        AnimState.IDLE
                ),
                // 11. Alex — lean athletic member (Machines zone)
                new CharacterDefinition(
                        "alex", "Alex", "Athletic Member",
                        new CharacterAppearance(
                                BodyType.MALE, MuscleDefinition.ATHLETIC, SkinTone.TAN, HairStyle.LONG, false,
                                new ColorRGBA(0.28f, 0.19f, 0.14f, 1f),
                                UpperGarment.COMPRESSION_TOP, LowerGarment.ATHLETIC_JOGGERS, ShoeStyle.MODERN_RUNNER,
                                new ColorRGBA(0.18f, 0.32f, 0.40f, 1f), new ColorRGBA(0.84f, 0.90f, 0.92f, 1f),
                                new ColorRGBA(0.14f, 0.15f, 0.18f, 1f), new ColorRGBA(0.18f, 0.32f, 0.40f, 1f),
                                new ColorRGBA(0.82f, 0.84f, 0.86f, 1f), new ColorRGBA(0.18f, 0.32f, 0.40f, 1f),
                                1.00f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(1580), GymZoneBuilder.toWorldZ(260), -2.2f,
                        "Supersets keep the pump going all session.",
                        AnimState.DEADLIFT
                ),
                // 12. Sara — athletic female member (Recovery/Cardio, athletic ponytail + rose top + trousers)
                new CharacterDefinition(
                        "sara", "Sara", "Athletic Member",
                        new CharacterAppearance(
                                BodyType.FEMALE, MuscleDefinition.ATHLETIC, SkinTone.MEDIUM, HairStyle.ATHLETIC_PONYTAIL, false,
                                new ColorRGBA(0.66f, 0.50f, 0.26f, 1f), // Warm golden-blonde ponytail
                                UpperGarment.FITTED_TSHIRT, LowerGarment.TRACKSUIT_TROUSERS, ShoeStyle.CROSS_TRAINER,
                                new ColorRGBA(0.58f, 0.26f, 0.32f, 1f), new ColorRGBA(0.94f, 0.88f, 0.90f, 1f),
                                new ColorRGBA(0.16f, 0.18f, 0.22f, 1f), new ColorRGBA(0.76f, 0.38f, 0.46f, 1f),
                                new ColorRGBA(0.88f, 0.86f, 0.88f, 1f), new ColorRGBA(0.62f, 0.28f, 0.36f, 1f),
                                0.99f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(620), GymZoneBuilder.toWorldZ(780), 0.5f,
                        "Hydration and recovery are half the gains!",
                        AnimState.IDLE_READY
                )
        );
    }
}
