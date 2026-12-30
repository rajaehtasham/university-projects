package com.irontitan.ui;

import com.irontitan.audio.SoundFX;
import com.irontitan.entities.Player;
import com.irontitan.equipment.GymEquipment;
import com.irontitan.equipment.HeavyBag;
import com.irontitan.model.Exercise;
import com.irontitan.model.FloatingText;
import com.irontitan.world.GymWorld;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Interactive timing-bar workout controller & overlay rendered when the player is using equipment.
 * Pressing SPACE (or clicking) in the sweet spot awards boosted muscle gains, XP, and cash.
 */
public class WorkoutMiniGame {

    private boolean active = false;
    private GymEquipment equipment;
    private Exercise exercise;

    private double cursor = 0.0;
    private double direction = 1.0;
    private int repsCompleted = 0;
    private String feedbackText = "Press [SPACE] or CLICK in the Gold/Green zone!";
    private Color feedbackColor = new Color(220, 230, 245);
    private double feedbackTimer = 0.0;

    public boolean isActive() {
        return active;
    }

    public GymEquipment getEquipment() {
        return equipment;
    }

    public void start(Player player, GymEquipment eq, Exercise ex) {
        this.equipment = eq;
        this.exercise = ex;
        this.active = true;
        this.cursor = 0.15;
        this.direction = 1.0;
        this.repsCompleted = 0;
        this.feedbackText = ex.getFormTip();
        this.feedbackColor = new Color(220, 232, 248);
        this.feedbackTimer = 2.5;
        player.startExercise(eq, ex);
    }

    public void stop(Player player) {
        if (!active) return;
        active = false;
        player.leaveEquipment();
        if (repsCompleted > 0) {
            player.getStats().incrementWorkoutsCompleted();
        }
        this.equipment = null;
        this.exercise = null;
    }

    public void switchExercise(Player player, int index) {
        if (!active || equipment == null) return;
        List<Exercise> list = equipment.getExercises();
        if (index >= 0 && index < list.size()) {
            this.exercise = list.get(index);
            player.startExercise(equipment, this.exercise);
            this.feedbackText = "Switched to " + exercise.getName() + "!";
            this.feedbackColor = new Color(110, 215, 255);
            this.feedbackTimer = 1.6;
        }
    }

    public void update(double dt, Player player) {
        if (!active || equipment == null || exercise == null) return;

        if (!player.isExercising()) {
            // Player was knocked off equipment (e.g., attacked)
            active = false;
            equipment = null;
            exercise = null;
            return;
        }

        double speed = exercise.getRhythmSpeed();
        cursor += direction * speed * dt;
        if (cursor >= 1.0) {
            cursor = 1.0;
            direction = -1.0;
        } else if (cursor <= 0.0) {
            cursor = 0.0;
            direction = 1.0;
        }

        equipment.setAnimPhase(cursor);

        if (feedbackTimer > 0) {
            feedbackTimer -= dt;
        }
    }

    public void triggerRep(Player player, GymWorld world) {
        if (!active || equipment == null || exercise == null) return;

        double cost = exercise.getEnergyCostPerRep();
        if (!player.getStats().spendEnergy(cost)) {
            feedbackText = "Too tired! Drink a Shake or rest to recover Energy!";
            feedbackColor = new Color(255, 110, 90);
            feedbackTimer = 2.0;
            world.notifyBanner("Out of Energy! Step off [E] and visit the Protein Shake Bar or rest.");
            return;
        }

        double distFromCenter = Math.abs(cursor - 0.5);
        double mult;
        String rating;
        if (distFromCenter <= 0.085) {
            mult = 1.45;
            rating = "PERFECT FORM!";
            feedbackColor = new Color(255, 218, 68);
        } else if (distFromCenter <= 0.22) {
            mult = 1.05;
            rating = "GOOD REP!";
            feedbackColor = new Color(82, 232, 138);
        } else {
            mult = 0.60;
            rating = "SLOPPY REP";
            feedbackColor = new Color(240, 148, 86);
        }

        Exercise.AnimationStyle style = exercise.getAnimationStyle();
        boolean isHeavyIron = style == Exercise.AnimationStyle.BENCH_PRESS
                || style == Exercise.AnimationStyle.SQUAT
                || style == Exercise.AnimationStyle.DEADLIFT;

        if (isHeavyIron) {
            SoundFX.playBenchPressEffort(mult > 1.2);
            player.triggerAggressionGlow(mult > 1.2 ? 1.0 : 0.72);
            world.spawnChalkBurst(player.getX(), player.getY(), mult > 1.2 ? 8 : 5);
            world.triggerScreenShake(mult > 1.2 ? 4.2 : 2.2, 0.12);
        } else if (mult > 1.2) {
            SoundFX.playRepPerfect();
        } else if (mult >= 1.0) {
            SoundFX.playRepGood();
        } else {
            SoundFX.playPunch();
        }

        repsCompleted++;
        double pGain = exercise.getPrimaryGain() * mult;
        double sGain = exercise.getSecondaryGain() * mult;
        int xpGain = (int) Math.round(exercise.getXpPerRep() * mult);
        int cashGain = (int) Math.max(1, Math.round(exercise.getCashPerRep() * mult));

        player.getStats().addMuscleGain(exercise.getPrimaryMuscle(), pGain);
        player.getStats().addMuscleGain(exercise.getSecondaryMuscle(), sGain);
        player.getStats().addPump(mult > 1.2 ? 11.0 : 7.0);
        player.getStats().addCash(cashGain);
        boolean leveled = player.getStats().addXp(xpGain);

        feedbackText = String.format("%s  +%.2f %s  +$%d  +%d XP",
                rating, pGain, exercise.getPrimaryMuscle().getDisplayName(), cashGain, xpGain);
        feedbackTimer = 1.6;

        world.spawnSweatParticles(player.getX(), player.getY(), mult > 1.2 ? 7 : 4);
        if (equipment instanceof HeavyBag) {
            equipment.triggerImpact(mult > 1.2 ? 5.5 : 3.4);
            world.spawnImpactSparks(equipment.getCenterX(), equipment.getCenterY(), 7);
        }

        String popLabel = String.format("+%.1f %s", pGain, exercise.getPrimaryMuscle().getDisplayName());
        if (isHeavyIron && mult > 1.2) {
            String[] hype = {"LIGHTWEIGHT BABY!", "PUSH!!", "BEAST REP!", "LOCK IT OUT!"};
            popLabel = hype[repsCompleted % hype.length] + "  " + popLabel;
        }

        world.spawnFloatingText(new FloatingText(
                player.getX(), player.getY() - 36,
                popLabel,
                feedbackColor, 1.05, mult > 1.2 || isHeavyIron));

        if (leveled) {
            SoundFX.playLevelUp();
            world.notifyBanner("LEVEL UP! You reached Level " + player.getStats().getLevel()
                    + " (" + player.getStats().getTitle() + ")!");
            world.spawnFloatingText(new FloatingText(
                    player.getX(), player.getY() - 56,
                    "LEVEL UP! LV." + player.getStats().getLevel(),
                    new Color(95, 255, 185), 1.8, true));
        }

        String questMsg = world.getQuestManager().onRepCompleted(exercise.getPrimaryMuscle(), player);
        if (questMsg != null) {
            world.notifyBanner(questMsg);
        }
    }

    public void render(Graphics2D g2, int screenW, int screenH) {
        if (!active || equipment == null || exercise == null) return;

        int panelW = 540;
        int panelH = 148;
        int px = (screenW - panelW) / 2;
        int py = screenH - panelH - 86;

        g2.setColor(new Color(14, 18, 26, 232));
        g2.fillRoundRect(px, py, panelW, panelH, 16, 16);
        g2.setColor(new Color(245, 192, 56, 210));
        g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(px, py, panelW, panelH, 16, 16);

        // Header
        g2.setFont(new Font("SansSerif", Font.BOLD, 16));
        g2.setColor(Color.WHITE);
        g2.drawString(exercise.getName(), px + 20, py + 28);

        String repsLabel = "Reps: " + repsCompleted + "   |   "
                + exercise.getPrimaryMuscle().getDisplayName() + " + "
                + exercise.getSecondaryMuscle().getDisplayName();
        g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
        g2.setColor(new Color(180, 195, 215));
        g2.drawString(repsLabel, px + 20, py + 47);

        // Timing bar
        int barX = px + 24;
        int barY = py + 62;
        int barW = panelW - 48;
        int barH = 24;

        g2.setColor(new Color(32, 36, 46));
        g2.fillRoundRect(barX, barY, barW, barH, 12, 12);

        // Good zone (0.28..0.72)
        int goodX = barX + (int) (barW * 0.28);
        int goodW = (int) (barW * 0.44);
        g2.setColor(new Color(46, 168, 96));
        g2.fillRect(goodX, barY + 2, goodW, barH - 4);

        // Perfect zone (0.415..0.585)
        int perfX = barX + (int) (barW * 0.415);
        int perfW = (int) (barW * 0.17);
        g2.setColor(new Color(248, 200, 52));
        g2.fillRect(perfX, barY + 2, perfW, barH - 4);

        // Border
        g2.setColor(new Color(130, 145, 165));
        g2.drawRoundRect(barX, barY, barW, barH, 12, 12);

        // Moving cursor
        int cx = barX + (int) (barW * cursor);
        g2.setColor(Color.WHITE);
        g2.fillRoundRect(cx - 4, barY - 4, 8, barH + 8, 4, 4);

        // Feedback line
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        g2.setColor(feedbackColor);
        FontMetrics fm = g2.getFontMetrics();
        int fw = fm.stringWidth(feedbackText);
        g2.drawString(feedbackText, px + (panelW - fw) / 2, py + 110);

        // Exercise switcher hint
        StringBuilder switchHint = new StringBuilder("[SPACE/Click] Perform Rep   |   [E/ESC] Finish");
        List<Exercise> all = equipment.getExercises();
        if (all.size() > 1) {
            switchHint.append("   |   [1-").append(all.size()).append("] Switch Exercise");
        }
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.setColor(new Color(165, 178, 198));
        int sw = g2.getFontMetrics().stringWidth(switchHint.toString());
        g2.drawString(switchHint.toString(), px + (panelW - sw) / 2, py + 132);
    }
}
