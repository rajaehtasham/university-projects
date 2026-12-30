package com.irontitan.jme.character;

import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAppearance.Accessory;
import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.HairStyle;
import com.irontitan.jme.character.CharacterAppearance.OutfitStyle;
import com.irontitan.jme.character.CharacterAppearance.SkinTone;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;

import java.util.List;

/**
 * Provides the player character configuration and 12 distinct NPC configurations
 * wearing varied Gymshark-style training outfits, hairstyles, and natural skin tones.
 */
public final class CharacterRoster {

    private CharacterRoster() {
    }

    public static CharacterAppearance createPlayerAppearance() {
        return new CharacterAppearance(
                BodyType.MALE,
                SkinTone.MEDIUM,
                HairStyle.SIMPLE_PARTED,
                false,
                new ColorRGBA(0.14f, 0.10f, 0.08f, 1f),
                OutfitStyle.TSHIRT_JOGGERS,
                new ColorRGBA(0.14f, 0.15f, 0.18f, 1f), // Charcoal Gymshark tee
                new ColorRGBA(0.10f, 0.11f, 0.13f, 1f), // Black full-length joggers
                new ColorRGBA(0.20f, 0.21f, 0.24f, 1f), // Dark/white athletic gym shoes
                1.00f,
                Accessory.WRIST_WRAPS
        );
    }

    public static List<CharacterDefinition> createNpcRoster() {
        return List.of(
                // 1. Big Marcus — extremely muscular powerlifter (Weights area)
                new CharacterDefinition(
                        "big_marcus", "Big Marcus", "Powerlifter",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.DARK, HairStyle.BUZZED, true,
                                new ColorRGBA(0.08f, 0.07f, 0.07f, 1f),
                                OutfitStyle.TANK_SHORTS,
                                new ColorRGBA(0.55f, 0.12f, 0.14f, 1f), // Deep burgundy stringer tank
                                new ColorRGBA(0.12f, 0.12f, 0.14f, 1f), // Black shorts
                                new ColorRGBA(0.18f, 0.18f, 0.20f, 1f),
                                1.09f, Accessory.LIFTING_BELT),
                        GymZoneBuilder.toWorldX(250), GymZoneBuilder.toWorldZ(260), 0.3f,
                        "Deadlifts and squats built these shoulders. Wanna test your power?",
                        AnimState.FLEXING
                ),
                // 2. Chad — athletic muscular gym bro (Weights area)
                new CharacterDefinition(
                        "chad", "Chad", "Bench Bro",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.TAN, HairStyle.SIMPLE_PARTED, false,
                                new ColorRGBA(0.76f, 0.58f, 0.24f, 1f),
                                OutfitStyle.TANK_JOGGERS,
                                new ColorRGBA(0.16f, 0.32f, 0.52f, 1f), // Navy blue tank
                                new ColorRGBA(0.42f, 0.44f, 0.48f, 1f), // Heather gray joggers
                                new ColorRGBA(0.20f, 0.22f, 0.26f, 1f),
                                1.02f, Accessory.WRIST_WRAPS),
                        GymZoneBuilder.toWorldX(460), GymZoneBuilder.toWorldZ(250), -0.4f,
                        "Everyday is chest day bro! Try the Bench Press or Squat Rack!",
                        AnimState.BICEP_CURL
                ),
                // 3. Elena — athletic female cardio pro (Cardio zone)
                new CharacterDefinition(
                        "elena", "Elena", "Cardio Athlete",
                        new CharacterAppearance(
                                BodyType.FEMALE, SkinTone.LIGHT, HairStyle.BUNS, false,
                                new ColorRGBA(0.36f, 0.16f, 0.12f, 1f),
                                OutfitStyle.TANK_LEGGINGS,
                                new ColorRGBA(0.16f, 0.46f, 0.48f, 1f), // Slate-teal crop tank
                                new ColorRGBA(0.12f, 0.14f, 0.18f, 1f), // Black sports leggings
                                new ColorRGBA(0.84f, 0.86f, 0.88f, 1f),
                                0.98f, Accessory.HEADBAND),
                        GymZoneBuilder.toWorldX(310), GymZoneBuilder.toWorldZ(840), 0.8f,
                        "Treadmills, bikes, and rowers keep your energy regenerating fast.",
                        AnimState.IDLE_READY
                ),
                // 4. Coach Kai — muscular boxing trainer (Combat zone)
                new CharacterDefinition(
                        "coach_kai", "Coach Kai", "Sparring Boxer",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.MEDIUM, HairStyle.BUZZED, false,
                                new ColorRGBA(0.10f, 0.10f, 0.12f, 1f),
                                OutfitStyle.TANK_SHORTS,
                                new ColorRGBA(0.12f, 0.12f, 0.14f, 1f), // Black boxing tank
                                new ColorRGBA(0.62f, 0.24f, 0.12f, 1f), // Burnt orange shorts
                                new ColorRGBA(0.15f, 0.15f, 0.17f, 1f),
                                1.04f, Accessory.BOXING_GLOVES),
                        GymZoneBuilder.toWorldX(1340), GymZoneBuilder.toWorldZ(780), -1.2f,
                        "Hit the Heavy Bags to build Combat skill, then spar me in the ring!",
                        AnimState.PUNCHING
                ),
                // 5. Mia — athletic female crossfitter (Machines zone)
                new CharacterDefinition(
                        "mia", "Mia", "All-Rounder",
                        new CharacterAppearance(
                                BodyType.FEMALE, SkinTone.TAN, HairStyle.LONG, false,
                                new ColorRGBA(0.20f, 0.12f, 0.10f, 1f),
                                OutfitStyle.COMPRESSION_LEGGINGS,
                                new ColorRGBA(0.38f, 0.20f, 0.36f, 1f), // Plum compression top
                                new ColorRGBA(0.22f, 0.16f, 0.24f, 1f), // Dark plum leggings
                                new ColorRGBA(0.88f, 0.85f, 0.88f, 1f),
                                0.97f, Accessory.WRIST_WRAPS),
                        GymZoneBuilder.toWorldX(880), GymZoneBuilder.toWorldZ(320), 0.1f,
                        "Pull-ups, squats, rowing—true athletes master every station.",
                        AnimState.SQUAT
                ),
                // 6. Rex — broad muscular rival (Combat zone)
                new CharacterDefinition(
                        "rex", "Rex", "Gym Rival",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.TAN, HairStyle.NONE, true,
                                new ColorRGBA(0.12f, 0.10f, 0.10f, 1f),
                                OutfitStyle.COMPRESSION_JOGGERS,
                                new ColorRGBA(0.48f, 0.12f, 0.14f, 1f), // Crimson compression shirt
                                new ColorRGBA(0.11f, 0.12f, 0.14f, 1f), // Black joggers
                                new ColorRGBA(0.65f, 0.14f, 0.14f, 1f),
                                1.06f, Accessory.BOXING_GLOVES),
                        GymZoneBuilder.toWorldX(1490), GymZoneBuilder.toWorldZ(850), 2.1f,
                        "Don't get in my way unless you're ready to eat a heavy hook.",
                        AnimState.BLOCKING
                ),
                // 7. Tiny Tim — shorter lean beginner (Recovery lounge)
                new CharacterDefinition(
                        "tiny_tim", "Tiny Tim", "Helpful Regular",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.LIGHT, HairStyle.SIMPLE_PARTED, false,
                                new ColorRGBA(0.42f, 0.28f, 0.16f, 1f),
                                OutfitStyle.TSHIRT_SHORTS,
                                new ColorRGBA(0.24f, 0.42f, 0.28f, 1f), // Olive green tee
                                new ColorRGBA(0.18f, 0.20f, 0.22f, 1f), // Charcoal shorts
                                new ColorRGBA(0.85f, 0.85f, 0.85f, 1f),
                                0.90f, Accessory.NONE),
                        GymZoneBuilder.toWorldX(840), GymZoneBuilder.toWorldZ(860), -0.6f,
                        "I just started today! If you're hurt, grab a shake at the Shake Bar.",
                        AnimState.IDLE
                ),
                // 8. Viktor — tall muscular powerlifter (Machines/East wing)
                new CharacterDefinition(
                        "viktor", "Viktor", "Powerlifter",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.LIGHT, HairStyle.BUZZED, true,
                                new ColorRGBA(0.46f, 0.44f, 0.42f, 1f),
                                OutfitStyle.TSHIRT_JOGGERS,
                                new ColorRGBA(0.20f, 0.22f, 0.26f, 1f), // Steel gray tee
                                new ColorRGBA(0.12f, 0.13f, 0.15f, 1f), // Black joggers
                                new ColorRGBA(0.22f, 0.22f, 0.24f, 1f),
                                1.10f, Accessory.LIFTING_BELT),
                        GymZoneBuilder.toWorldX(1200), GymZoneBuilder.toWorldZ(310), FastMath.PI,
                        "Strongest lifter in the east wing. Respect the iron.",
                        AnimState.SHOULDER_PRESS
                ),
                // 9. Bouncer Tank — large powerful security (Recovery/Entrance)
                new CharacterDefinition(
                        "bouncer_tank", "Bouncer Tank", "Gym Bouncer",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.DARK, HairStyle.NONE, true,
                                new ColorRGBA(0.08f, 0.08f, 0.09f, 1f),
                                OutfitStyle.COMPRESSION_JOGGERS,
                                new ColorRGBA(0.10f, 0.11f, 0.13f, 1f), // All-black security compression
                                new ColorRGBA(0.14f, 0.15f, 0.18f, 1f), // Charcoal joggers
                                new ColorRGBA(0.10f, 0.10f, 0.12f, 1f),
                                1.13f, Accessory.LIFTING_BELT),
                        GymZoneBuilder.toWorldX(900), GymZoneBuilder.toWorldZ(960), FastMath.PI,
                        "I keep the peace in Iron Titan Gym. Only fight fair spars!",
                        AnimState.IDLE_ARMS_CROSSED
                ),
                // 10. Daniel — average-build beginner (Cardio/Center)
                new CharacterDefinition(
                        "daniel", "Daniel", "Beginner",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.MEDIUM, HairStyle.SIMPLE_PARTED, false,
                                new ColorRGBA(0.18f, 0.14f, 0.12f, 1f),
                                OutfitStyle.TSHIRT_SHORTS,
                                new ColorRGBA(0.52f, 0.54f, 0.58f, 1f), // Heather gray tee
                                new ColorRGBA(0.14f, 0.22f, 0.34f, 1f), // Navy shorts
                                new ColorRGBA(0.28f, 0.44f, 0.65f, 1f),
                                0.95f, Accessory.GYM_CAP),
                        GymZoneBuilder.toWorldX(520), GymZoneBuilder.toWorldZ(560), 1.4f,
                        "Trying to stay consistent every day. Form comes before heavy weight!",
                        AnimState.IDLE
                ),
                // 11. Alex — lean athletic member (Machines zone)
                new CharacterDefinition(
                        "alex", "Alex", "Athletic Member",
                        new CharacterAppearance(
                                BodyType.MALE, SkinTone.TAN, HairStyle.LONG, false,
                                new ColorRGBA(0.24f, 0.16f, 0.12f, 1f),
                                OutfitStyle.COMPRESSION_JOGGERS,
                                new ColorRGBA(0.16f, 0.28f, 0.34f, 1f), // Slate blue compression
                                new ColorRGBA(0.14f, 0.15f, 0.17f, 1f), // Black joggers
                                new ColorRGBA(0.84f, 0.84f, 0.86f, 1f),
                                1.00f, Accessory.WRIST_WRAPS),
                        GymZoneBuilder.toWorldX(1580), GymZoneBuilder.toWorldZ(260), -2.2f,
                        "Supersets keep the pump going all session.",
                        AnimState.DEADLIFT
                ),
                // 12. Sara — athletic female member (Recovery/Cardio)
                new CharacterDefinition(
                        "sara", "Sara", "Athletic Member",
                        new CharacterAppearance(
                                BodyType.FEMALE, SkinTone.MEDIUM, HairStyle.BUZZED_FEMALE, false,
                                new ColorRGBA(0.68f, 0.54f, 0.28f, 1f),
                                OutfitStyle.TANK_LEGGINGS,
                                new ColorRGBA(0.56f, 0.24f, 0.28f, 1f), // Dusty rose tank
                                new ColorRGBA(0.18f, 0.20f, 0.24f, 1f), // Charcoal leggings
                                new ColorRGBA(0.88f, 0.86f, 0.86f, 1f),
                                0.99f, Accessory.HEADBAND),
                        GymZoneBuilder.toWorldX(620), GymZoneBuilder.toWorldZ(780), 0.5f,
                        "Hydration and recovery are half the gains!",
                        AnimState.IDLE_READY
                )
        );
    }
}
