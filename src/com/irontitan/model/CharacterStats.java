package com.irontitan.model;

import java.util.EnumMap;
import java.util.Map;

/**
 * Stores all physical, muscular, combat, and progression stats for a gym character.
 * Derived combat attributes dynamically scale as the character trains different muscle groups.
 */
public class CharacterStats {

    private final EnumMap<MuscleGroup, Double> muscles = new EnumMap<>(MuscleGroup.class);

    private int level = 1;
    private int xp = 0;
    private int xpToNextLevel = 100;
    private int cash = 40;
    private int respect = 0;
    private int knockouts = 0;
    private int workoutsCompleted = 0;

    private double hp;
    private double energy;
    private double pumpMeter = 0; // 0..100 special attack meter
    private double preWorkoutTimer = 0; // temporary buff duration in seconds

    // Permanent gym gear upgrades bought at the Shake Bar / Pro Shop
    private boolean hasWristWraps = false;   // +20% workout muscle & XP gains
    private boolean hasProGloves = false;    // +22% punch & heavy bag strike damage
    private boolean hasLiftingBelt = false;  // +30 Max HP & +10% defense

    public CharacterStats(double startingMuscleLevel) {
        for (MuscleGroup mg : MuscleGroup.values()) {
            muscles.put(mg, startingMuscleLevel);
        }
        this.hp = getMaxHp();
        this.energy = getMaxEnergy();
    }

    public double getMuscle(MuscleGroup group) {
        return muscles.getOrDefault(group, 10.0);
    }

    public void setMuscle(MuscleGroup group, double value) {
        muscles.put(group, Math.max(1.0, value));
    }

    public Map<MuscleGroup, Double> getAllMuscles() {
        return muscles;
    }

    public void addMuscleGain(MuscleGroup group, double amount) {
        double mult = 1.0;
        if (preWorkoutTimer > 0) mult += 0.35;
        if (hasWristWraps) mult += 0.20;
        muscles.put(group, getMuscle(group) + amount * mult);
        clampVitals();
    }

    public double getOverallStrength() {
        return (getMuscle(MuscleGroup.CHEST)
                + getMuscle(MuscleGroup.BACK)
                + getMuscle(MuscleGroup.ARMS)
                + getMuscle(MuscleGroup.SHOULDERS)
                + getMuscle(MuscleGroup.LEGS)) / 5.0;
    }

    public double getMaxHp() {
        double bonus = hasLiftingBelt ? 30.0 : 0.0;
        return 90.0 + bonus + getMuscle(MuscleGroup.CORE) * 2.5 + getMuscle(MuscleGroup.BACK) * 1.2 + (level - 1) * 12.0;
    }

    public double getMaxEnergy() {
        return 85.0 + getMuscle(MuscleGroup.CARDIO) * 2.8 + (level - 1) * 6.0;
    }

    public double getPunchDamage() {
        double base = 6.0
                + getMuscle(MuscleGroup.ARMS) * 0.45
                + getMuscle(MuscleGroup.CHEST) * 0.35
                + getMuscle(MuscleGroup.SHOULDERS) * 0.25;
        double mult = (preWorkoutTimer > 0 ? 1.25 : 1.0) * (hasProGloves ? 1.22 : 1.0);
        return base * mult;
    }

    public double getHeavyStrikeDamage() {
        double base = 11.0
                + getMuscle(MuscleGroup.LEGS) * 0.55
                + getMuscle(MuscleGroup.BACK) * 0.45
                + getMuscle(MuscleGroup.CORE) * 0.25;
        double mult = (preWorkoutTimer > 0 ? 1.25 : 1.0) * (hasProGloves ? 1.15 : 1.0);
        return base * mult;
    }

    public double getSpecialDamage() {
        return (getPunchDamage() + getHeavyStrikeDamage()) * 1.35 + getMuscle(MuscleGroup.COMBAT) * 0.4;
    }

    public double getDefenseReduction() {
        // Up to 60% damage reduction from toughness, core, and lifting belt
        double raw = (getMuscle(MuscleGroup.CORE) + getMuscle(MuscleGroup.SHOULDERS)) * 0.004
                + (hasLiftingBelt ? 0.10 : 0.0);
        return Math.min(0.60, raw);
    }

    public double getCritChance() {
        return Math.min(0.45, 0.05 + getMuscle(MuscleGroup.COMBAT) * 0.006);
    }

    public double getMoveSpeed() {
        return 190.0 + Math.min(130.0, getMuscle(MuscleGroup.LEGS) * 1.4 + getMuscle(MuscleGroup.CARDIO) * 1.1);
    }

    public double getEnergyRegenPerSecond() {
        return 4.5 + getMuscle(MuscleGroup.CARDIO) * 0.18;
    }

    /**
     * Visual muscularity multiplier used by the character renderer (1.0 to 1.85).
     */
    public double getPhysiqueScale() {
        double avg = getOverallStrength();
        return Math.min(1.85, 0.92 + (avg - 10.0) * 0.015);
    }

    public String getTitle() {
        double avg = (getOverallStrength() + getMuscle(MuscleGroup.COMBAT)) / 2.0;
        if (avg >= 75) return "Titan Legend";
        if (avg >= 55) return "Apex Bodybuilder";
        if (avg >= 40) return "Heavyweight Champ";
        if (avg >= 28) return "Iron Regular";
        if (avg >= 18) return "Dedicated Lifter";
        return "Gym Novice";
    }

    public boolean addXp(int amount) {
        xp += amount;
        boolean leveledUp = false;
        while (xp >= xpToNextLevel) {
            xp -= xpToNextLevel;
            level++;
            xpToNextLevel = (int) (xpToNextLevel * 1.32 + 40);
            hp = getMaxHp();
            energy = getMaxEnergy();
            leveledUp = true;
        }
        return leveledUp;
    }

    public void clampVitals() {
        hp = Math.max(0, Math.min(getMaxHp(), hp));
        energy = Math.max(0, Math.min(getMaxEnergy(), energy));
        pumpMeter = Math.max(0, Math.min(100, pumpMeter));
    }

    public double getHp() {
        return hp;
    }

    public void setHp(double hp) {
        this.hp = hp;
        clampVitals();
    }

    public void heal(double amount) {
        setHp(this.hp + amount);
    }

    public double getEnergy() {
        return energy;
    }

    public void setEnergy(double energy) {
        this.energy = energy;
        clampVitals();
    }

    public void restoreEnergy(double amount) {
        setEnergy(this.energy + amount);
    }

    public boolean spendEnergy(double amount) {
        if (energy < amount) {
            return false;
        }
        energy -= amount;
        return true;
    }

    public double getPumpMeter() {
        return pumpMeter;
    }

    public void addPump(double amount) {
        pumpMeter = Math.min(100.0, pumpMeter + amount);
    }

    public void setPumpMeter(double pumpMeter) {
        this.pumpMeter = Math.max(0, Math.min(100.0, pumpMeter));
    }

    public double getPreWorkoutTimer() {
        return preWorkoutTimer;
    }

    public void setPreWorkoutTimer(double preWorkoutTimer) {
        this.preWorkoutTimer = Math.max(0, preWorkoutTimer);
    }

    public void updateTimers(double dt) {
        if (preWorkoutTimer > 0) {
            preWorkoutTimer = Math.max(0, preWorkoutTimer - dt);
        }
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = Math.max(1, level);
    }

    public int getXp() {
        return xp;
    }

    public void setXp(int xp) {
        this.xp = Math.max(0, xp);
    }

    public int getXpToNextLevel() {
        return xpToNextLevel;
    }

    public void setXpToNextLevel(int xpToNextLevel) {
        this.xpToNextLevel = Math.max(50, xpToNextLevel);
    }

    public int getCash() {
        return cash;
    }

    public void setCash(int cash) {
        this.cash = Math.max(0, cash);
    }

    public void addCash(int amount) {
        this.cash = Math.max(0, this.cash + amount);
    }

    public boolean spendCash(int amount) {
        if (cash < amount) return false;
        cash -= amount;
        return true;
    }

    public int getRespect() {
        return respect;
    }

    public void addRespect(int amount) {
        this.respect = Math.max(0, this.respect + amount);
    }

    public void setRespect(int respect) {
        this.respect = Math.max(0, respect);
    }

    public int getKnockouts() {
        return knockouts;
    }

    public void incrementKnockouts() {
        this.knockouts++;
    }

    public void setKnockouts(int knockouts) {
        this.knockouts = Math.max(0, knockouts);
    }

    public int getWorkoutsCompleted() {
        return workoutsCompleted;
    }

    public void incrementWorkoutsCompleted() {
        this.workoutsCompleted++;
    }

    public void setWorkoutsCompleted(int workoutsCompleted) {
        this.workoutsCompleted = Math.max(0, workoutsCompleted);
    }

    public boolean hasWristWraps() { return hasWristWraps; }
    public void setHasWristWraps(boolean hasWristWraps) { this.hasWristWraps = hasWristWraps; }

    public boolean hasProGloves() { return hasProGloves; }
    public void setHasProGloves(boolean hasProGloves) { this.hasProGloves = hasProGloves; }

    public boolean hasLiftingBelt() { return hasLiftingBelt; }
    public void setHasLiftingBelt(boolean hasLiftingBelt) {
        this.hasLiftingBelt = hasLiftingBelt;
        clampVitals();
    }
}
