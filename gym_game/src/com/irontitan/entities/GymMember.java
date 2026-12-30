package com.irontitan.entities;

import com.irontitan.equipment.GymEquipment;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.Exercise;
import com.irontitan.model.FloatingText;
import com.irontitan.model.MuscleGroup;
import com.irontitan.world.GymWorld;

import java.awt.Color;
import java.util.List;
import java.util.Random;

/**
 * Autonomous AI Gym Member that walks between zones, uses gym equipment,
 * chats or spars with the player, and fights back if provoked or challenged.
 */
public class GymMember extends GymCharacter {

    public enum AiGoal {
        WANDER,
        GOING_TO_EQUIPMENT,
        WORKING_OUT,
        RESTING,
        FIGHTING
    }

    private final NpcPersonality personality;
    private final String bioLine;
    private final Random rng = new Random();

    private AiGoal aiGoal = AiGoal.WANDER;
    private GymEquipment targetEquipment;
    private double aiTimer = 1.5;
    private double repProgress = 0.0;
    private double wanderTargetX;
    private double wanderTargetY;
    private GymCharacter combatTarget;
    private boolean formalSpar = false;

    public GymMember(
            String name,
            NpcPersonality personality,
            double x,
            double y,
            double startingStrength,
            Color skinColor,
            Color hairColor,
            String bioLine) {
        super(
                name,
                x, y,
                new CharacterStats(startingStrength),
                skinColor,
                personality.getShirtColor(),
                new Color(38, 42, 52),
                hairColor
        );
        this.personality = personality;
        this.bioLine = bioLine;
        this.wanderTargetX = x;
        this.wanderTargetY = y;
        this.aiTimer = 0.5 + rng.nextDouble() * 2.0;
    }

    public NpcPersonality getPersonality() {
        return personality;
    }

    public String getBioLine() {
        return bioLine;
    }

    public AiGoal getAiGoal() {
        return aiGoal;
    }

    public boolean isHostile() {
        return aiGoal == AiGoal.FIGHTING && !isKnockedOut();
    }

    public boolean isFormalSpar() {
        return formalSpar;
    }

    public void startFight(GymCharacter target, boolean isSpar) {
        if (isKnockedOut()) return;
        leaveEquipment();
        targetEquipment = null;
        this.combatTarget = target;
        this.formalSpar = isSpar;
        this.aiGoal = AiGoal.FIGHTING;
        this.aiTimer = 0.25;
    }

    public void calmDown() {
        if (aiGoal == AiGoal.FIGHTING) {
            aiGoal = AiGoal.RESTING;
            combatTarget = null;
            formalSpar = false;
            aiTimer = 3.0;
        }
    }

    public void yieldEquipmentToPlayer(GymWorld world) {
        leaveEquipment();
        targetEquipment = null;
        aiGoal = AiGoal.RESTING;
        aiTimer = 3.5;
        world.spawnFloatingText(new FloatingText(x, y - 36, "\"Sure, take it!\"", new Color(170, 235, 170), 1.4, false));
    }

    public void update(double dt, GymWorld world) {
        updateBase(dt, world);
        if (isKnockedOut()) {
            return;
        }

        switch (aiGoal) {
            case FIGHTING -> updateFighting(dt, world);
            case GOING_TO_EQUIPMENT -> updateGoingToEquipment(dt, world);
            case WORKING_OUT -> updateWorkingOut(dt, world);
            case RESTING -> updateResting(dt, world);
            case WANDER -> updateWander(dt, world);
        }
    }

    private void updateFighting(double dt, GymWorld world) {
        if (combatTarget == null || combatTarget.isKnockedOut()) {
            calmDown();
            return;
        }
        double dx = combatTarget.getX() - x;
        double dy = combatTarget.getY() - y;
        double dist = Math.hypot(dx, dy);

        // Give up chase if player retreats very far unless Security
        if (dist > 680 && personality != NpcPersonality.SECURITY) {
            calmDown();
            return;
        }

        facingAngle = Math.atan2(dy, dx);

        if (dist > 48.0 && state != CharacterState.ATTACKING) {
            double speed = stats.getMoveSpeed() * 0.92;
            walkCycle += dt * 12.0;
            state = CharacterState.MOVING;
            world.moveCharacterWithCollision(this, (dx / dist) * speed * dt, (dy / dist) * speed * dt);
        } else if (state != CharacterState.ATTACKING) {
            vx = 0;
            vy = 0;
            aiTimer -= dt;
            if (aiTimer <= 0) {
                double roll = rng.nextDouble();
                if (roll < 0.22) {
                    state = CharacterState.BLOCKING;
                    aiTimer = 0.45;
                } else if (roll < 0.75) {
                    state = CharacterState.IDLE;
                    triggerAttack(AttackType.LIGHT_PUNCH);
                    aiTimer = 0.42 + rng.nextDouble() * 0.35;
                } else {
                    state = CharacterState.IDLE;
                    triggerAttack(AttackType.HEAVY_STRIKE);
                    aiTimer = 0.72 + rng.nextDouble() * 0.40;
                }
            }
        }
    }

    private void updateGoingToEquipment(double dt, GymWorld world) {
        if (targetEquipment == null || (targetEquipment.isOccupied() && targetEquipment.getOccupant() != this)) {
            aiGoal = AiGoal.WANDER;
            aiTimer = 1.5;
            return;
        }
        double tx = targetEquipment.getApproachX();
        double ty = targetEquipment.getApproachY();
        double dx = tx - x;
        double dy = ty - y;
        double dist = Math.hypot(dx, dy);

        if (dist < 18.0) {
            List<Exercise> list = targetEquipment.getExercises();
            if (!list.isEmpty()) {
                Exercise chosen = list.get(rng.nextInt(list.size()));
                startExercise(targetEquipment, chosen);
                aiGoal = AiGoal.WORKING_OUT;
                aiTimer = 7.0 + rng.nextDouble() * 7.0;
                repProgress = 0.0;
                return;
            }
        }

        facingAngle = Math.atan2(dy, dx);
        double speed = stats.getMoveSpeed() * 0.76;
        walkCycle += dt * 10.0;
        state = CharacterState.MOVING;
        world.moveCharacterWithCollision(this, (dx / dist) * speed * dt, (dy / dist) * speed * dt);

        aiTimer -= dt;
        if (aiTimer <= 0) {
            // Timed out walking (blocked) -> pick new goal
            aiGoal = AiGoal.WANDER;
            aiTimer = 2.0;
        }
    }

    private void updateWorkingOut(double dt, GymWorld world) {
        if (currentEquipment == null || currentExercise == null) {
            aiGoal = AiGoal.RESTING;
            aiTimer = 2.0;
            return;
        }
        repProgress += dt * currentExercise.getRhythmSpeed() * 0.75;
        if (repProgress >= 1.0) {
            repProgress -= 1.0;
            stats.addMuscleGain(currentExercise.getPrimaryMuscle(), 0.12);
            Exercise.AnimationStyle style = currentExercise.getAnimationStyle();
            if (style == Exercise.AnimationStyle.PUNCH_BAG || style == Exercise.AnimationStyle.KICK_BAG) {
                currentEquipment.triggerImpact(3.4);
                world.spawnImpactSparks(currentEquipment.getCenterX(), currentEquipment.getCenterY(), 4);
            } else if (style == Exercise.AnimationStyle.BENCH_PRESS
                    || style == Exercise.AnimationStyle.SQUAT
                    || style == Exercise.AnimationStyle.DEADLIFT) {
                triggerAggressionGlow(0.85);
                world.spawnChalkBurst(currentEquipment.getCenterX(), currentEquipment.getCenterY(), 4);
                if (rng.nextDouble() < 0.35) {
                    String[] shouts = {"\"LIGHTWEIGHT!\"", "\"PUSH!!\"", "\"GRRRAAAH!\"", "\"LOCK OUT!\""};
                    world.spawnFloatingText(new FloatingText(x, y - 38, shouts[rng.nextInt(shouts.length)],
                            new Color(255, 130, 82), 1.05, true));
                }
            }
        }
        currentEquipment.setAnimPhase(repProgress);

        aiTimer -= dt;
        if (aiTimer <= 0) {
            leaveEquipment();
            targetEquipment = null;
            aiGoal = AiGoal.RESTING;
            aiTimer = 2.5 + rng.nextDouble() * 3.0;
        }
    }

    private void updateResting(double dt, GymWorld world) {
        if (state != CharacterState.FLEXING) {
            state = CharacterState.IDLE;
            if (rng.nextDouble() < 0.008) {
                state = CharacterState.FLEXING;
                flexTimer = 0.9;
            }
        }
        aiTimer -= dt;
        if (aiTimer <= 0) {
            pickNextGoal(world);
        }
    }

    private void updateWander(double dt, GymWorld world) {
        double dx = wanderTargetX - x;
        double dy = wanderTargetY - y;
        double dist = Math.hypot(dx, dy);

        if (dist > 16.0) {
            facingAngle = Math.atan2(dy, dx);
            double speed = stats.getMoveSpeed() * 0.65;
            walkCycle += dt * 9.0;
            state = CharacterState.MOVING;
            world.moveCharacterWithCollision(this, (dx / dist) * speed * dt, (dy / dist) * speed * dt);
        } else {
            state = CharacterState.IDLE;
        }

        aiTimer -= dt;
        if (aiTimer <= 0) {
            pickNextGoal(world);
        }
    }

    private void pickNextGoal(GymWorld world) {
        if (personality != NpcPersonality.SECURITY && rng.nextDouble() < 0.72) {
            GymEquipment free = world.findAvailableEquipmentFor(personality.getPreferredZone(), rng);
            if (free != null) {
                this.targetEquipment = free;
                this.aiGoal = AiGoal.GOING_TO_EQUIPMENT;
                this.aiTimer = 11.0;
                return;
            }
        }

        // Wander within gym floor
        aiGoal = AiGoal.WANDER;
        wanderTargetX = Math.max(90, Math.min(world.getWidth() - 90, x + (rng.nextDouble() - 0.5) * 380));
        wanderTargetY = Math.max(90, Math.min(world.getHeight() - 90, y + (rng.nextDouble() - 0.5) * 300));
        aiTimer = 2.5 + rng.nextDouble() * 3.5;
    }

    @Override
    protected void onDamaged(GymCharacter attacker, double finalDmg) {
        if (attacker != null && aiGoal != AiGoal.FIGHTING) {
            startFight(attacker, false);
        }
    }

    @Override
    protected void enterKnockedOut(GymCharacter attacker) {
        super.enterKnockedOut(attacker);
        aiGoal = AiGoal.RESTING;
        combatTarget = null;
    }

    @Override
    protected void onRecoveredFromKO(GymWorld world) {
        state = CharacterState.IDLE;
        stats.setHp(stats.getMaxHp());
        stats.setEnergy(stats.getMaxEnergy());
        aiGoal = AiGoal.RESTING;
        aiTimer = 3.0;
        formalSpar = false;
        world.spawnFloatingText(new FloatingText(x, y - 34, name + " got back up!", new Color(210, 220, 235), 1.4, false));
    }

    public String getGreetingLine(Player player) {
        double pStr = player.getStats().getOverallStrength();
        return switch (personality) {
            case POWERLIFTER -> pStr > 25
                    ? "Solid frame! Let's see how much iron you can move today."
                    : "Don't skip squat day or deadlifts—that's where real power lives.";
            case GYM_BRO -> "Yo! Wanna work in, or you tryna test those arms in a spar?";
            case CARDIO_PRO -> "Keep your cardio up! Stamina wins long workouts and long fights.";
            case BOXER -> "Keep your guard up with [L] or [Shift], and watch for heavy hooks!";
            case CROSSFITTER -> "Every station in this gym builds a different edge. Mix it up!";
            case RIVAL -> "You think you run this gym? Step into the ring and prove it!";
            case FRIENDLY -> "Hit the Shake Bar if you're low on HP or want a Pre-Workout boost!";
            case SECURITY -> "Keep the sparring respectful, or I'll have to step in myself.";
        };
    }

    public double getPowerRating() {
        return Math.round((stats.getOverallStrength() + stats.getMuscle(MuscleGroup.COMBAT)) * 10.0) / 10.0;
    }
}
