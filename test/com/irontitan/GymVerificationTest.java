package com.irontitan;

import com.irontitan.entities.GymMember;
import com.irontitan.entities.Player;
import com.irontitan.equipment.GymEquipment;
import com.irontitan.model.Exercise;
import com.irontitan.model.GameSaveManager;
import com.irontitan.model.MuscleGroup;
import com.irontitan.ui.FirstPersonRenderer;
import com.irontitan.ui.GameHUD;
import com.irontitan.ui.ModalMenu;
import com.irontitan.ui.WorkoutMiniGame;
import com.irontitan.world.GymWorld;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Automated verification suite checking all equipment, exercises, AI simulation,
 * combat, rendering, and save/load persistence.
 */
public class GymVerificationTest {

    public static void main(String[] args) {
        GymWorld world = new GymWorld();
        Player player = world.getPlayer();
        WorkoutMiniGame workout = new WorkoutMiniGame();
        ModalMenu menu = new ModalMenu();
        GameHUD hud = new GameHUD();

        assertTrue(!world.getEquipmentList().isEmpty(), "Gym must have equipment");
        assertTrue(world.getMembers().size() >= 8, "Gym must have AI members");

        // 1. Test using EVERY equipment and EVERY exercise
        int totalExercisesTested = 0;
        for (GymEquipment eq : world.getEquipmentList()) {
            if (eq.isUtilityStation()) continue;
            for (Exercise ex : eq.getExercises()) {
                player.getStats().setEnergy(player.getStats().getMaxEnergy());
                double before = player.getStats().getMuscle(ex.getPrimaryMuscle());
                workout.start(player, eq, ex);
                assertTrue(player.isExercising(), "Player should be exercising on " + eq.getName());
                workout.triggerRep(player, world);
                double after = player.getStats().getMuscle(ex.getPrimaryMuscle());
                assertTrue(after > before, "Primary muscle should increase after " + ex.getName());
                workout.stop(player);
                assertTrue(!player.isExercising(), "Player should vacate " + eq.getName());
                totalExercisesTested++;
            }
        }
        assertTrue(totalExercisesTested >= 30, "Expected 30+ exercise slots across gym stations, got " + totalExercisesTested);

        // 2. Test AI simulation over 25 simulated seconds (AI moves, picks equipment, exercises)
        for (int i = 0; i < 1500; i++) {
            world.update(1.0 / 60.0);
        }

        // 3. Test combat against a member until KO
        GymMember target = world.getMembers().get(0);
        target.leaveEquipment();
        player.setPosition(target.getX() - 30, target.getY());
        player.setFacingAngle(0);
        int strikes = 0;
        while (!target.isKnockedOut() && strikes < 60) {
            player.getStats().setEnergy(player.getStats().getMaxEnergy());
            player.performHeavyStrike(world);
            for (int f = 0; f < 40; f++) {
                world.update(1.0 / 60.0);
            }
            strikes++;
        }
        assertTrue(target.isKnockedOut(), "Target member should be knocked out after repeated strikes");
        assertTrue(player.getStats().getKnockouts() >= 1, "Player KO counter should increment");

        // 4. Test Dash, Flex, and Gear upgrades
        double pxBeforeDash = player.getX();
        player.getStats().setEnergy(player.getStats().getMaxEnergy());
        player.setFacingAngle(0);
        player.performDash(world);
        assertTrue(player.getX() > pxBeforeDash, "Dash should advance player forward");
        player.performFlex(world);
        player.getStats().setHasWristWraps(true);
        player.getStats().setHasProGloves(true);
        player.getStats().setHasLiftingBelt(true);

        // 5. Test offscreen Java2D rendering in BOTH TPP and FPP modes
        BufferedImage img = new BufferedImage(1280, 760, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        world.render(g2, 0, 0, 1280, 760);
        FirstPersonRenderer fpp = new FirstPersonRenderer();
        player.setFirstPersonMode(true);
        fpp.render(g2, world, 1280, 760, 0, 0);
        hud.render(g2, world, workout, menu, 1280, 760);
        g2.dispose();

        // 6. Test Save & Load round-trip (including gear flags)
        double chestBeforeSave = player.getStats().getMuscle(MuscleGroup.CHEST);
        assertTrue(GameSaveManager.save(player), "Save should succeed");
        player.getStats().setMuscle(MuscleGroup.CHEST, 1.0);
        player.getStats().setHasProGloves(false);
        assertTrue(GameSaveManager.load(player), "Load should succeed");
        assertTrue(Math.abs(player.getStats().getMuscle(MuscleGroup.CHEST) - chestBeforeSave) < 0.001,
                "Loaded chest stat should match saved value");
        assertTrue(player.getStats().hasProGloves(), "Loaded gear flag should persist");
        new File("irontitan_save.properties").delete();

        System.out.println("ALL VERIFICATION CHECKS PASSED! Exercises tested: " + totalExercisesTested
                + ", Equipment stations: " + world.getEquipmentList().size()
                + ", Members: " + world.getMembers().size());
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("Assertion failed: " + msg);
        }
    }
}
