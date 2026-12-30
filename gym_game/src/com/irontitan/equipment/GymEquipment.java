package com.irontitan.equipment;

import com.irontitan.entities.GymCharacter;
import com.irontitan.entities.Player;
import com.irontitan.model.Exercise;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;

/**
 * Abstract base class for all gym equipment and utility stations.
 * Subclasses define their available exercises and custom 2D procedural rendering.
 */
public abstract class GymEquipment implements Interactable {

    protected final String id;
    protected final String name;
    protected final EquipmentZone zone;
    protected final double x;
    protected final double y;
    protected final double width;
    protected final double height;
    protected final List<Exercise> exercises;

    protected GymCharacter occupant;
    protected Exercise activeExercise;
    protected double animPhase = 0.0; // 0..1 rep cycle animation
    protected double swingVelocity = 0.0; // used by dynamic equipment like heavy bags

    protected GymEquipment(
            String id,
            String name,
            EquipmentZone zone,
            double x,
            double y,
            double width,
            double height,
            List<Exercise> exercises) {
        this.id = id;
        this.name = name;
        this.zone = zone;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.exercises = Collections.unmodifiableList(exercises);
    }

    public String getId() {
        return id;
    }

    @Override
    public String getName() {
        return name;
    }

    public EquipmentZone getZone() {
        return zone;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getWidth() {
        return width;
    }

    public double getHeight() {
        return height;
    }

    @Override
    public double getCenterX() {
        return x + width / 2.0;
    }

    @Override
    public double getCenterY() {
        return y + height / 2.0;
    }

    @Override
    public double getInteractionRadius() {
        return Math.max(width, height) * 0.65 + 48.0;
    }

    public Rectangle getCollisionBounds() {
        return new Rectangle((int) x + 4, (int) y + 4, (int) width - 8, (int) height - 8);
    }

    /**
     * Returns true for utility stations (Shake Bar, Mirror) that open a menu instead of a rep workout.
     */
    public boolean isUtilityStation() {
        return exercises.isEmpty();
    }

    public List<Exercise> getExercises() {
        return exercises;
    }

    public boolean isOccupied() {
        return occupant != null;
    }

    public GymCharacter getOccupant() {
        return occupant;
    }

    public Exercise getActiveExercise() {
        return activeExercise;
    }

    public void occupy(GymCharacter character, Exercise exercise) {
        this.occupant = character;
        this.activeExercise = exercise != null ? exercise : (exercises.isEmpty() ? null : exercises.get(0));
        this.animPhase = 0.0;
    }

    public void vacate(GymCharacter character) {
        if (this.occupant == character) {
            this.occupant = null;
            this.activeExercise = null;
            this.animPhase = 0.0;
        }
    }

    public void vacateForce() {
        this.occupant = null;
        this.activeExercise = null;
        this.animPhase = 0.0;
    }

    public void setAnimPhase(double phase) {
        this.animPhase = Math.max(0.0, Math.min(1.0, phase));
    }

    public double getAnimPhase() {
        return animPhase;
    }

    public void triggerImpact(double impulse) {
        this.swingVelocity += impulse;
    }

    public void update(double dt) {
        if (Math.abs(swingVelocity) > 0.001) {
            animPhase += swingVelocity * dt;
            swingVelocity *= Math.pow(0.08, dt);
            animPhase *= Math.pow(0.18, dt);
            if (Math.abs(animPhase) < 0.005 && Math.abs(swingVelocity) < 0.02) {
                animPhase = 0;
                swingVelocity = 0;
            }
        }
    }

    /**
     * Where a character should be positioned when actively performing an exercise on this station.
     */
    public double getWorkoutSpotX() {
        return getCenterX();
    }

    public double getWorkoutSpotY() {
        return getCenterY();
    }

    /**
     * Where an AI member walks before starting the exercise.
     */
    public double getApproachX() {
        return getCenterX();
    }

    public double getApproachY() {
        return y + height + 26.0;
    }

    @Override
    public String getInteractionPrompt(Player player) {
        if (isOccupied() && occupant != player) {
            return "[E] Ask " + occupant.getName() + " for " + name + "  |  [F] Shove / Fight";
        }
        if (isUtilityStation()) {
            return "[E] Open " + name;
        }
        return "[E] Use " + name + " (" + exercises.size() + " exercises)";
    }

    public void render(Graphics2D g2, boolean highlighted) {
        // Subtle floor shadow under equipment
        g2.setColor(new Color(0, 0, 0, 75));
        g2.fillRoundRect((int) x + 4, (int) y + 6, (int) width, (int) height, 12, 12);

        renderEquipmentVisual(g2);

        if (highlighted) {
            g2.setColor(new Color(255, 208, 64, 210));
            g2.setStroke(new java.awt.BasicStroke(2.5f));
            g2.drawRoundRect((int) x - 3, (int) y - 3, (int) width + 6, (int) height + 6, 14, 14);
        }

        // Equipment nameplate
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(name);
        int lx = (int) (getCenterX() - tw / 2.0);
        int ly = (int) (y - 7);
        g2.setColor(new Color(14, 17, 24, 185));
        g2.fillRoundRect(lx - 5, ly - 11, tw + 10, 14, 6, 6);
        g2.setColor(highlighted ? new Color(255, 220, 90) : new Color(210, 218, 230));
        g2.drawString(name, lx, ly);
    }

    protected abstract void renderEquipmentVisual(Graphics2D g2);
}
