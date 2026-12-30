package com.irontitan.model;

import com.irontitan.entities.Player;

import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/**
 * Persists and restores player progression using a standard Java Properties file.
 */
public final class GameSaveManager {

    private static final String SAVE_FILE = "irontitan_save.properties";

    private GameSaveManager() {}

    public static boolean saveExists() {
        return new File(SAVE_FILE).exists();
    }

    public static boolean save(Player player) {
        Properties props = new Properties();
        CharacterStats s = player.getStats();
        props.setProperty("name", player.getName());
        props.setProperty("level", String.valueOf(s.getLevel()));
        props.setProperty("xp", String.valueOf(s.getXp()));
        props.setProperty("xpNext", String.valueOf(s.getXpToNextLevel()));
        props.setProperty("cash", String.valueOf(s.getCash()));
        props.setProperty("respect", String.valueOf(s.getRespect()));
        props.setProperty("knockouts", String.valueOf(s.getKnockouts()));
        props.setProperty("workouts", String.valueOf(s.getWorkoutsCompleted()));
        props.setProperty("shirtColor", String.valueOf(player.getShirtColor().getRGB()));
        props.setProperty("gear.wraps", String.valueOf(s.hasWristWraps()));
        props.setProperty("gear.gloves", String.valueOf(s.hasProGloves()));
        props.setProperty("gear.belt", String.valueOf(s.hasLiftingBelt()));

        for (MuscleGroup mg : MuscleGroup.values()) {
            props.setProperty("muscle." + mg.name(), String.valueOf(s.getMuscle(mg)));
        }

        try (FileOutputStream fos = new FileOutputStream(SAVE_FILE)) {
            props.store(fos, "Iron Titan Gym Simulator Save Data");
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static boolean load(Player player) {
        File file = new File(SAVE_FILE);
        if (!file.exists()) {
            return false;
        }
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(file)) {
            props.load(fis);
            CharacterStats s = player.getStats();
            player.setName(props.getProperty("name", player.getName()));
            s.setLevel(Integer.parseInt(props.getProperty("level", "1")));
            s.setXp(Integer.parseInt(props.getProperty("xp", "0")));
            s.setXpToNextLevel(Integer.parseInt(props.getProperty("xpNext", "100")));
            s.setCash(Integer.parseInt(props.getProperty("cash", "40")));
            s.setRespect(Integer.parseInt(props.getProperty("respect", "0")));
            s.setKnockouts(Integer.parseInt(props.getProperty("knockouts", "0")));
            s.setWorkoutsCompleted(Integer.parseInt(props.getProperty("workouts", "0")));
            s.setHasWristWraps(Boolean.parseBoolean(props.getProperty("gear.wraps", "false")));
            s.setHasProGloves(Boolean.parseBoolean(props.getProperty("gear.gloves", "false")));
            s.setHasLiftingBelt(Boolean.parseBoolean(props.getProperty("gear.belt", "false")));
            String shirtRgb = props.getProperty("shirtColor");
            if (shirtRgb != null) {
                player.setShirtColor(new Color(Integer.parseInt(shirtRgb)));
            }
            for (MuscleGroup mg : MuscleGroup.values()) {
                double val = Double.parseDouble(props.getProperty("muscle." + mg.name(), "10.0"));
                s.setMuscle(mg, val);
            }
            s.setHp(s.getMaxHp());
            s.setEnergy(s.getMaxEnergy());
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
