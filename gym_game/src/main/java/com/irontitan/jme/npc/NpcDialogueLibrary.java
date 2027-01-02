package com.irontitan.jme.npc;

import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterDefinition;
import com.irontitan.jme.npc.NpcMemory.Attitude;
import com.irontitan.jme.npc.NpcMemory.InteractionType;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.MuscleGroup;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * Rich, repetition-guarded dialogue library for Iron Titan Gym:
 * - Funny random gym conversations & ambient multi-turn exchanges across 7 categories
 * - Role-aware, personality-driven, memory-sensitive player dialogue trees
 * - Context-sensitive Personal Trainer advice reacting to player stats
 * - Optional, natural trigger hook for the existing FemaleNpcRejectionCinematic (Instagram event)
 */
public final class NpcDialogueLibrary {

    public enum DialogueCategory {
        WORKOUT_JOKES,
        GYM_STRUGGLES,
        FITNESS_MOTIVATION,
        FUNNY_COMPLAINTS,
        EVERYDAY_CHAT,
        FRIENDLY_GREETINGS,
        TRAINER_COACHING
    }

    public enum OptionAction {
        REPLY_CONTINUE,
        ASK_WORKOUT_ADVICE,
        ASK_EQUIPMENT_HELP,
        ASK_TRAINING_PLAN,
        ASK_MOTIVATION,
        FRIENDLY_CHAT,
        FUNNY_BANTER,
        TEASE_RUDE,
        ASK_WORK_IN_EQUIPMENT,
        TRIGGER_INSTAGRAM_EVENT,
        // Phase 5 Integrated Activities (Tasks, Challenges, Cafe, Ring Sparring)
        OFFER_HELP_TASK,
        START_CHALLENGE_COMPETITION,
        OPEN_CAFE_MENU,
        START_SPARRING,
        END_CONVERSATION
    }

    public record DialogueOption(String label, OptionAction action) {}

    public record AmbientExchange(String lineA, String lineB, DialogueCategory category) {}

    private static final int RECENT_HISTORY_SIZE = 22;
    private final Deque<String> recentLines = new ArrayDeque<>();
    private final Random rng = new Random(1337);

    // =========================================================================
    // AMBIENT & FUNNY RANDOM GYM CONVERSATION LIBRARY (Repetition-Guarded)
    // =========================================================================
    private static final String[] WORKOUT_JOKES = {
            "Bro, the mirror is my biggest supporter.",
            "I came here for fitness. Now I'm just taking pictures.",
            "Protein shake is basically my personality.",
            "Leg day? Never heard of it.",
            "One more rep... I've been saying that for 10 minutes.",
            "My favorite cardio is walking to the Shake Bar.",
            "If you didn't flex in the mirror, did the workout even count?",
            "I lift heavy things so I can carry all the groceries in one trip.",
            "My pre-workout just kicked in and I can hear colors.",
            "I tried skipping leg day once, now I only train upper body spiritually."
    };

    private static final String[] GYM_STRUGGLES = {
            "Bro, how many sets are left?",
            "I've been waiting for this bench for 20 minutes.",
            "Why do the 15kg dumbbells always disappear when I need them?",
            "My arms are so pumped I can't even scratch my nose.",
            "Walking down stairs tomorrow is going to be a boss fight.",
            "I swore I counted to twelve, then realized I was only on rep six.",
            "Trying to take off a sweaty compression shirt is the hardest set of the day.",
            "Every time I finish squats, gravity feels twice as strong."
    };

    private static final String[] FITNESS_MOTIVATION = {
            "Consistency beats intensity every single week.",
            "Control the eccentric, don't let the weight drop itself.",
            "Small daily progress turns into massive strength over a year.",
            "Keep your core braced and your breathing steady on every rep.",
            "No shortcuts under the barbell—just honest reps.",
            "Hydration and sleep build as much muscle as the iron does."
    };

    private static final String[] FUNNY_COMPLAINTS = {
            "Someone put the 20kg plates behind the 5s again...",
            "I rested 60 seconds, checked one message, and suddenly it's been ten minutes.",
            "Who turned the treadmill incline up to Mount Everest?",
            "I dropped my shaker lid under the leg press. Pray for me.",
            "Why does every gym playlist skip right before my heaviest set?"
    };

    private static final String[] EVERYDAY_CHAT = {
            "Did you try the new whey shake at the recovery bar? Actually tastes solid.",
            "Traffic outside was wild today, glad I still made my session.",
            "Thinking of switching to an upper-lower split starting Monday.",
            "The new mirrors in the free weight zone have insane lighting.",
            "After this set I'm hitting the locker room and grabbing dinner.",
            "Honestly, the AC in here feels way better than outside."
    };

    private static final String[] FRIENDLY_GREETINGS = {
            "Hey! Good energy in here today.",
            "What's up! Crushing your session?",
            "Hey there! Nice pace on those sets.",
            "Good to see the gym lively today!",
            "Hope your workout's going great!"
    };

    private static final String[] TRAINER_COACHING = {
            "Keep your chest proud and drive smoothly through your heels—great form!",
            "Nice tempo! Slow down the lowering phase just a touch for extra control.",
            "Brace your core before you unrack—your posture looks way cleaner already.",
            "Great range of motion! Remember to breathe out on the press.",
            "Stay balanced on the midfoot and keep those shoulders packed back.",
            "Solid work! Take sixty seconds to shake out the tension before your next set."
    };

    private static final AmbientExchange[] NPC_PAIR_EXCHANGES = {
            new AmbientExchange("Bro, how many sets are left?", "Just two more... okay maybe four if I count warmups.", DialogueCategory.GYM_STRUGGLES),
            new AmbientExchange("I've been waiting for this bench for 20 minutes.", "Same, I swear Monday is International Chest Day.", DialogueCategory.GYM_STRUGGLES),
            new AmbientExchange("One more rep... I've been saying that for 10 minutes.", "Classic! Rest timer doesn't count while talking.", DialogueCategory.WORKOUT_JOKES),
            new AmbientExchange("Bro, the mirror is my biggest supporter.", "Honestly the lighting by the dumbbell rack adds five pounds of muscle.", DialogueCategory.WORKOUT_JOKES),
            new AmbientExchange("I came here for fitness. Now I'm just taking pictures.", "Hey, progress pics are part of the program!", DialogueCategory.WORKOUT_JOKES),
            new AmbientExchange("Protein shake is basically my personality.", "Vanilla whey or chocolate? Careful, this decides our friendship.", DialogueCategory.WORKOUT_JOKES),
            new AmbientExchange("Leg day? Never heard of it.", "Careful, Coach Maya hears everything within ten meters.", DialogueCategory.WORKOUT_JOKES),
            new AmbientExchange("What are you hitting today—push or pull?", "Pull day! Lat pulldowns and seated rows until my back gives out.", DialogueCategory.EVERYDAY_CHAT),
            new AmbientExchange("Did you see the new machines in the east wing?", "Yeah! That 45-degree leg press is smooth as butter.", DialogueCategory.EVERYDAY_CHAT),
            new AmbientExchange("My pre-workout is hitting way too hard right now.", "Channel it into the heavy bags before you vibrate through the floor!", DialogueCategory.FUNNY_COMPLAINTS),
            new AmbientExchange("Think we should grab shakes at the bar after this?", "100 percent. Recovery is half the gains.", DialogueCategory.EVERYDAY_CHAT),
            new AmbientExchange("You've been super consistent this month, respect.", "Appreciate it! Just trying to beat yesterday's numbers.", DialogueCategory.FITNESS_MOTIVATION),
            new AmbientExchange("Why do I always forget which set I'm on?", "Easy rule: if you forgot, do one extra just to be safe.", DialogueCategory.GYM_STRUGGLES),
            new AmbientExchange("Want a spot on your next heavy set?", "Yes please! Nothing beats confidence with a good spotter.", DialogueCategory.FITNESS_MOTIVATION),
            new AmbientExchange("Bro, are you using this bench?", "Just finishing my last two reps—then it's all yours!", DialogueCategory.GYM_STRUGGLES),
            new AmbientExchange("That protein shake looks good. What did you order?", "Chocolate protein shake from Sofia! Tastes unreal after deadlifts.", DialogueCategory.EVERYDAY_CHAT),
            new AmbientExchange("Let's see how many pull-ups you can do outside.", "Challenge accepted! Meet me at the street workout bars.", DialogueCategory.FITNESS_MOTIVATION),
            new AmbientExchange("Think you can beat my deadlift record?", "Five clean reps, full lockout—let's put it on the Challenge Board!", DialogueCategory.WORKOUT_JOKES)
    };

    public String pickNonRepeating(String[] pool) {
        if (pool == null || pool.length == 0) {
            return "...";
        }
        List<String> fresh = new ArrayList<>();
        for (String line : pool) {
            if (!recentLines.contains(line)) {
                fresh.add(line);
            }
        }
        String chosen = fresh.isEmpty()
                ? pool[rng.nextInt(pool.length)]
                : fresh.get(rng.nextInt(fresh.size()));
        rememberLine(chosen);
        return chosen;
    }

    private void rememberLine(String line) {
        recentLines.addLast(line);
        while (recentLines.size() > RECENT_HISTORY_SIZE) {
            recentLines.removeFirst();
        }
    }

    public AmbientExchange pickAmbientExchange(NpcPersonality personalityA, NpcPersonality personalityB) {
        List<AmbientExchange> preferred = new ArrayList<>();
        boolean wantsHumor = (personalityA == NpcPersonality.FUNNY || personalityB == NpcPersonality.FUNNY);
        boolean wantsSerious = (personalityA == NpcPersonality.SERIOUS || personalityB == NpcPersonality.SERIOUS);

        for (AmbientExchange ex : NPC_PAIR_EXCHANGES) {
            if (recentLines.contains(ex.lineA())) {
                continue;
            }
            if (wantsHumor && (ex.category() == DialogueCategory.WORKOUT_JOKES || ex.category() == DialogueCategory.FUNNY_COMPLAINTS)) {
                preferred.add(ex);
            } else if (wantsSerious && (ex.category() == DialogueCategory.FITNESS_MOTIVATION || ex.category() == DialogueCategory.GYM_STRUGGLES)) {
                preferred.add(ex);
            } else if (!wantsHumor && !wantsSerious) {
                preferred.add(ex);
            }
        }
        AmbientExchange chosen = !preferred.isEmpty()
                ? preferred.get(rng.nextInt(preferred.size()))
                : NPC_PAIR_EXCHANGES[rng.nextInt(NPC_PAIR_EXCHANGES.length)];
        rememberLine(chosen.lineA());
        return chosen;
    }

    public String pickTrainerCoachingLine() {
        return pickNonRepeating(TRAINER_COACHING);
    }

    public String pickFunnyLineForCategory(DialogueCategory category) {
        return switch (category) {
            case WORKOUT_JOKES -> pickNonRepeating(WORKOUT_JOKES);
            case GYM_STRUGGLES -> pickNonRepeating(GYM_STRUGGLES);
            case FITNESS_MOTIVATION -> pickNonRepeating(FITNESS_MOTIVATION);
            case FUNNY_COMPLAINTS -> pickNonRepeating(FUNNY_COMPLAINTS);
            case EVERYDAY_CHAT -> pickNonRepeating(EVERYDAY_CHAT);
            case FRIENDLY_GREETINGS -> pickNonRepeating(FRIENDLY_GREETINGS);
            case TRAINER_COACHING -> pickNonRepeating(TRAINER_COACHING);
        };
    }

    // =========================================================================
    // CONTEXT-SENSITIVE PLAYER DIALOGUE GENERATION (MEMORY + ROLE + PERSONALITY)
    // =========================================================================
    public String buildOpeningGreeting(CharacterDefinition def,
                                       NpcMemory memory,
                                       GymActivitySpot currentSpot,
                                       CharacterStats playerStats) {
        return buildOpeningGreeting(def, memory, currentSpot, playerStats, null, false);
    }

    public String buildOpeningGreeting(CharacterDefinition def,
                                       NpcMemory memory,
                                       GymActivitySpot currentSpot,
                                       CharacterStats playerStats,
                                       GymNavGrid.NavZone npcZone,
                                       boolean playerHoldingDrink) {
        NpcRole role = def.getNpcRole();
        NpcPersonality p = def.getPersonality();
        boolean firstTime = !memory.hasMetPlayer();

        // Female NPC who previously slapped the player remembers hilariously!
        if (memory.hasSlappedPlayer()) {
            return pickNonRepeating(new String[]{
                    "Oh, it's YOU again. Please tell me we're just talking about workouts this time.",
                    "Keep it strictly gym-related this time, alright? My slap hand is still warmed up.",
                    "Hey... if you're here for actual training, we're cool. No funny business."
            });
        }

        // Memory-driven follow-up after player previously received workout advice
        if (!firstTime && memory.hasReceivedAdvice() && rng.nextFloat() < 0.65f) {
            String topic = memory.getLastAdviceTopic();
            if (!topic.isEmpty()) {
                return "Hey again! How did that " + topic + " tip work out for you?";
            }
            return "Hey again! How did that workout tip work out for you?";
        }

        // Memory-driven annoyed greeting if player was rude before
        if (!firstTime && memory.getAttitude() == Attitude.ANNOYED) {
            return switch (p) {
                case SERIOUS -> "Look, I'm focused on my set. Make it quick.";
                case SHY -> "Oh... um, hi. I'm kind of in the middle of something.";
                case CONFIDENT -> "Still talking trash, or are you actually lifting today?";
                default -> "Hey... hoping you're in a friendlier mood today.";
            };
        }

        // Role-specific openings (including Cafe Barista Sofia!)
        if (role == NpcRole.RECEPTIONIST) {
            if ("sofia_barista".equals(def.getId())) {
                return firstTime
                        ? "Welcome to the Recovery Cafe! I'm Sofia—fresh protein shakes, smoothies, and espresso ready anytime!"
                        : "Hey again! Ready for a protein shake, banana smoothie, or coffee? Grab a seat at any table!";
            }
            if (firstTime) {
                return "Welcome to Iron Titan Gym! I'm " + def.getDisplayName()
                        + " at the front desk. Let me know if you need help finding any zone or the outdoor Street Workout Park!";
            }
            return pickNonRepeating(new String[]{
                    "Welcome back to Iron Titan Gym! Ready for another strong session?",
                    "Hey again! The Recovery Cafe is open and the outdoor Street Workout Park is right outside these doors!",
                    "Good to see you back! Check out the Challenge Board or talk to our trainers for coaching and tasks."
            });
        }

        if (role == NpcRole.TRAINER) {
            if (firstTime) {
                return "Hey! I'm " + def.getDisplayName() + ", personal trainer here. Need coaching, a fitness challenge, or want to help out around the gym?";
            }
            return pickNonRepeating(new String[]{
                    "Your form looks better today. Keep it up! Want coaching, a gym task, or a fitness challenge?",
                    "Looking stronger already! Hey, can you help me organize some equipment or try a challenge?",
                    "Need help with your training today? I've got form tips and optional gym tasks if you're up for it!"
            });
        }

        if (role == NpcRole.SECURITY) {
            if (firstTime) {
                return "I'm " + def.getDisplayName() + ". I keep Iron Titan Gym safe and respectful. Train hard and have a good one.";
            }
            return "Hey again. Everything's calm inside and out at the street workout park—keep those lifts clean.";
        }

        // Contextual Phase 5 situational greetings (Cafe drink, Outdoor Street Workout, Equipment, Challenges)
        if (!firstTime && playerHoldingDrink && (npcZone == GymNavGrid.NavZone.RESTING_LOUNGE || rng.nextFloat() < 0.65f)) {
            return "That protein shake looks good. What did you order from the cafe?";
        }
        if (!firstTime && npcZone == GymNavGrid.NavZone.OUTDOOR_STREET_WORKOUT) {
            return pickNonRepeating(new String[]{
                    "Let's see how many pull-ups you can do out here!",
                    "Fresh air hits different on the parallel bars. Ready for a street workout duel?",
                    "Calisthenics outside builds serious strength—care to test your push-up or pull-up reps?"
            });
        }
        if (!firstTime && npcZone == GymNavGrid.NavZone.FREE_WEIGHTS && (p == NpcPersonality.CONFIDENT || p == NpcPersonality.SERIOUS) && rng.nextFloat() < 0.55f) {
            return pickNonRepeating(new String[]{
                    "Think you can beat my deadlift record on the platform?",
                    "Bro, are you using this bench, or are we turning this into a showdown?"
            });
        }
        if (currentSpot != null && currentSpot.isExerciseSpot() && def.getAppearance().getBodyType() == BodyType.FEMALE && rng.nextFloat() < 0.45f) {
            return "Hey! Are you waiting for the " + currentSpot.getDisplayName() + "? I only have a couple sets left.";
        }

        // First-time vs Returning personality-specific greetings
        if (firstTime) {
            return switch (p) {
                case FRIENDLY -> "Hey! I don't think we've met before—I'm " + def.getDisplayName() + ". How's your workout going?";
                case SERIOUS -> "Hey. I'm " + def.getDisplayName() + ". Staying locked in today?";
                case FUNNY -> "Hey! I'm " + def.getDisplayName() + ". " + pickFunnyLineForCategory(DialogueCategory.WORKOUT_JOKES);
                case SHY -> "Oh, hi! I'm " + def.getDisplayName() + "... I don't think we've met yet.";
                case CONFIDENT -> "What's up! I'm " + def.getDisplayName() + ". Ready to move some serious iron today?";
                case SOCIAL -> "Hey there! Always awesome meeting someone new at Iron Titan—I'm " + def.getDisplayName() + "!";
            };
        }

        return switch (p) {
            case FRIENDLY -> "Hey again! Good to see you—how's today's workout feeling?";
            case SERIOUS -> "Good to see you back. Staying consistent—I respect that.";
            case FUNNY -> "Hey again! " + pickFunnyLineForCategory(rng.nextBoolean() ? DialogueCategory.WORKOUT_JOKES : DialogueCategory.GYM_STRUGGLES);
            case SHY -> "Oh, hey again! Glad to see a familiar face around here.";
            case CONFIDENT -> "Back on the grind! Look at that dedication—what are we training today?";
            case SOCIAL -> "Heyyy, good to see you again! The gym's got such a great vibe today.";
        };
    }

    public List<DialogueOption> buildOptionsForNpc(CharacterDefinition def,
                                                   NpcMemory memory,
                                                   GymActivitySpot currentSpot) {
        List<DialogueOption> options = new ArrayList<>();
        NpcRole role = def.getNpcRole();

        if (role == NpcRole.TRAINER) {
            options.add(new DialogueOption("Ask for workout advice", OptionAction.ASK_WORKOUT_ADVICE));
            options.add(new DialogueOption("Ask how to use gym equipment", OptionAction.ASK_EQUIPMENT_HELP));
            options.add(new DialogueOption("Ask about training plans", OptionAction.ASK_TRAINING_PLAN));
            options.add(new DialogueOption("Ask for motivation", OptionAction.ASK_MOTIVATION));
            options.add(new DialogueOption("Help Trainer with a gym task (+Cash/XP)", OptionAction.OFFER_HELP_TASK));
            options.add(new DialogueOption("Start a Fitness Challenge", OptionAction.START_CHALLENGE_COMPETITION));
            if (com.irontitan.jme.boxing.BoxingSparringSystem.isEligibleBoxerId(def.getId())) {
                options.add(new DialogueOption("Start Sparring (Boxing Ring)", OptionAction.START_SPARRING));
            }
            return options;
        }

        if (role == NpcRole.RECEPTIONIST) {
            if ("sofia_barista".equals(def.getId())) {
                options.add(new DialogueOption("Open Recovery Cafe Menu (Order Drink)", OptionAction.OPEN_CAFE_MENU));
            }
            options.add(new DialogueOption("Ask about gym zones & outdoor park", OptionAction.ASK_EQUIPMENT_HELP));
            options.add(new DialogueOption("Ask about workout plans & trainers", OptionAction.ASK_TRAINING_PLAN));
            options.add(new DialogueOption("Chat & compliment the gym", OptionAction.FRIENDLY_CHAT));
            options.add(new DialogueOption("End conversation", OptionAction.END_CONVERSATION));
            return options;
        }

        // If NPC is actively occupying an exercise machine, let player ask to work in / finish up!
        if (currentSpot != null && currentSpot.isExerciseSpot()) {
            options.add(new DialogueOption("Ask how many sets left / work in on " + currentSpot.getDisplayName(), OptionAction.ASK_WORK_IN_EQUIPMENT));
        }

        options.add(new DialogueOption("Chat about today's workout", OptionAction.FRIENDLY_CHAT));
        options.add(new DialogueOption("Share a gym joke", OptionAction.FUNNY_BANTER));

        // Phase 5 Head-to-Head NPC Fitness Challenge & Boxing Ring Sparring options for eligible members!
        if (role == NpcRole.REGULAR_MEMBER) {
            options.add(new DialogueOption("Challenge " + def.getDisplayName() + " to a Fitness Competition!", OptionAction.START_CHALLENGE_COMPETITION));
            if (com.irontitan.jme.boxing.BoxingSparringSystem.isEligibleBoxerId(def.getId())) {
                options.add(new DialogueOption("Start Sparring (Boxing Ring)", OptionAction.START_SPARRING));
            }
        }

        // Preserve existing funny Instagram interaction as an OPTIONAL dialogue choice on eligible female gym members!
        if (def.getAppearance().getBodyType() == BodyType.FEMALE && role != NpcRole.TRAINER && role != NpcRole.RECEPTIONIST) {
            options.add(new DialogueOption("Ask for Instagram", OptionAction.TRIGGER_INSTAGRAM_EVENT));
        } else if (role != NpcRole.SECURITY) {
            options.add(new DialogueOption("Tease them about skipping leg day", OptionAction.TEASE_RUDE));
        }

        options.add(new DialogueOption("End conversation", OptionAction.END_CONVERSATION));
        return options;
    }

    public String buildResponseForAction(CharacterDefinition def,
                                         NpcMemory memory,
                                         OptionAction action,
                                         GymActivitySpot currentSpot,
                                         CharacterStats playerStats,
                                         float gameTime) {
        NpcPersonality p = def.getPersonality();
        switch (action) {
            case ASK_WORKOUT_ADVICE -> {
                MuscleGroup weakest = findLowestMuscle(playerStats);
                String topic = weakest.getDisplayName().toLowerCase() + " training";
                memory.recordInteraction(InteractionType.WORKOUT_ADVICE, topic, gameTime);
                return switch (weakest) {
                    case CHEST -> "Your Chest has huge growth potential! Hit 3 controlled sets on the Bench Press or Chest Press Machine—pause 1 second at the bottom.";
                    case BACK -> "Focus on your Back today—wide-grip Lat Pulldowns and Seated Cable Rows in the East wing will build serious width.";
                    case ARMS -> "Hit the Dumbbell Racks for slow, strict Bicep Curls—keep your elbows locked by your ribs without swinging.";
                    case SHOULDERS -> "Try the Shoulder Press Machine or overhead dumbbell presses. Strong delts stabilize every upper-body lift!";
                    case LEGS -> "Never skip legs! Squat Rack #1 and the 45-degree Leg Press will supercharge your overall strength and power.";
                    case CORE -> "Brace your core hard during deadlifts and squats—strong abs transfer force across every single lift.";
                    case CARDIO -> "Ten minutes on the Treadmills or Spin Bikes in the Southwest zone will boost your energy regeneration fast!";
                    case COMBAT -> "Spend a few rounds on the Heavy Bags in the Southeast arena—snappy combos build cardio and striking power together.";
                };
            }
            case ASK_EQUIPMENT_HELP -> {
                memory.recordInteraction(InteractionType.EQUIPMENT_HELP, "equipment setup", gameTime);
                if (def.getNpcRole() == NpcRole.RECEPTIONIST) {
                    return "Free Weights & Squat Racks are Northwest, Strength Machines are Northeast, Cardio is Southwest, Shake Bar & Lockers are South-Center, and Boxing is Southeast!";
                }
                return pickNonRepeating(new String[]{
                        "Walk up to any Bench Press, Squat Rack, Dumbbell Rack, or Heavy Bag and press [E] to start a full interactive set—press [E] again anytime to rack safely!",
                        "On cable machines like Lat Pulldown and Seated Row, keep the stack moving smoothly without slamming plates. Control equals gains.",
                        "When benching, plant your feet flat, retract your shoulder blades into the pad, and lower the bar steadily to mid-chest before pressing."
                });
            }
            case ASK_TRAINING_PLAN -> {
                memory.recordInteraction(InteractionType.TRAINING_PLAN, "training split", gameTime);
                if (def.getNpcRole() == NpcRole.RECEPTIONIST) {
                    return "Coach Kai runs boxing & conditioning, Coach Maya specializes in full-body athletic plans, and Trainer Devon coaches heavy strength splits!";
                }
                return pickNonRepeating(new String[]{
                        "Try a Push / Pull / Legs split: Bench + Shoulder Press Monday, Lat Pulldown + Deadlifts Wednesday, Squats + Leg Press Friday, and Cardio in between!",
                        "For balanced athletic growth: start with 1 compound lift (Squat or Bench), add 2 machine movements, finish with 5 minutes on the Treadmill or Heavy Bag.",
                        "Aim for 3 quality sets per station with 45-60 seconds rest, then refuel at the Protein Shake Bar to keep recovery high."
                });
            }
            case ASK_MOTIVATION -> {
                memory.recordInteraction(InteractionType.MOTIVATION, "motivation", gameTime);
                return pickNonRepeating(new String[]{
                        "You already beat 90% of people just by walking through those doors. Own every single rep today!",
                        "Heavy weights never get lighter—YOU just get stronger. Step up to that rack and prove it!",
                        "One focused session at a time builds an unstoppable physique. Keep pushing—I've got your back!"
                });
            }
            case FRIENDLY_CHAT -> {
                memory.recordInteraction(InteractionType.FRIENDLY_CHAT, "", gameTime);
                return switch (p) {
                    case FRIENDLY -> pickNonRepeating(new String[]{
                            "Love the positive energy! " + pickFunnyLineForCategory(DialogueCategory.EVERYDAY_CHAT),
                            "My session's feeling great today—nothing beats a clean workout and a protein shake afterward.",
                            "Always awesome chatting between sets! You've been looking super focused in here."
                    });
                    case SERIOUS -> "Short break, then right back under the weight. Keep your form sharp out there.";
                    case FUNNY -> pickNonRepeating(new String[]{
                            "I'm 30% lifting, 30% resting, and 40% picking the perfect song before each set.",
                            "Honestly I just follow the barbell wherever my heart takes me... which is never leg day.",
                            "Just surviving on caffeine, iron, and good vibes!"
                    });
                    case SHY -> "Thanks for asking... I'm still figuring out my favorite machines, but everyone here is pretty nice.";
                    case CONFIDENT -> "Feeling unstoppable today! Hit a new personal best earlier—you should push for one too.";
                    case SOCIAL -> "I was just telling my friends how awesome Iron Titan looks now! Grab a seat at the Shake Bar later if you want to hang out.";
                };
            }
            case FUNNY_BANTER -> {
                memory.recordInteraction(InteractionType.FUNNY_BANTER, "", gameTime);
                return switch (p) {
                    case SERIOUS -> "Heh... alright, that one was actually pretty funny. Now go hit your next set.";
                    case SHY -> "Haha, okay that actually made me laugh! Glad I'm not the only one who feels that way.";
                    default -> pickFunnyLineForCategory(rng.nextBoolean() ? DialogueCategory.WORKOUT_JOKES : DialogueCategory.FUNNY_COMPLAINTS);
                };
            }
            case TEASE_RUDE -> {
                memory.recordInteraction(InteractionType.RUDE_REMARK, "", gameTime);
                return switch (p) {
                    case SERIOUS -> "Keep talking like that and I'll challenge you to a 20-rep squat contest. Back off.";
                    case SHY -> "Hey, that's not very nice... I'm trying my best here.";
                    case CONFIDENT -> "Excuse me?! I squat twice your bodyweight for warmups. Watch the attitude.";
                    case FUNNY -> "Whoa, shots fired! Careful or I'll tell Coach Kai you skipped cardio.";
                    default -> "Come on, keep it respectful in the gym. I'm going back to my workout.";
                };
            }
            case ASK_WORK_IN_EQUIPMENT -> {
                String spotName = currentSpot != null ? currentSpot.getDisplayName() : "this station";
                memory.recordEquipmentYield();
                if (p == NpcPersonality.SERIOUS && memory.getAttitude() == Attitude.ANNOYED) {
                    return "I still have a set left on " + spotName + ", give me a minute—actually, I'm almost done anyway. It's yours.";
                }
                return "No problem at all! I was just wrapping up my set on " + spotName + "—go right ahead, it's all yours!";
            }
            default -> {
                return "See you around the gym!";
            }
        }
    }

    private MuscleGroup findLowestMuscle(CharacterStats stats) {
        if (stats == null) {
            return MuscleGroup.CHEST;
        }
        MuscleGroup lowest = MuscleGroup.CHEST;
        double minVal = Double.MAX_VALUE;
        for (MuscleGroup mg : MuscleGroup.values()) {
            double val = stats.getMuscle(mg);
            if (val < minVal) {
                minVal = val;
                lowest = mg;
            }
        }
        return lowest;
    }
}
