package com.irontitan.ui;

import com.irontitan.audio.SoundFX;
import com.irontitan.entities.GymMember;
import com.irontitan.entities.Player;
import com.irontitan.equipment.GymEquipment;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.MuscleGroup;
import com.irontitan.model.QuestManager;
import com.irontitan.world.GymWorld;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

/**
 * Renders the live in-game HUD: player vitals, muscle ratings, minimap,
 * context interaction prompts, banner alerts, and combat controls.
 */
public class GameHUD {

    public void render(Graphics2D g2, GymWorld world, WorkoutMiniGame workout, ModalMenu menu, int w, int h) {
        Player p = world.getPlayer();
        CharacterStats s = p.getStats();

        drawTopLeftCard(g2, p, s);
        drawQuestCard(g2, world.getQuestManager(), p);
        drawTopRightStatsAndMap(g2, world, s, w);

        // Banner alert
        String banner = world.getBannerMessage();
        if (banner != null) {
            g2.setFont(new Font("SansSerif", Font.BOLD, 13));
            FontMetrics fm = g2.getFontMetrics();
            int bw = Math.min(w - 60, fm.stringWidth(banner) + 34);
            int bx = (w - bw) / 2;
            int by = 16;
            g2.setColor(new Color(14, 18, 28, 225));
            g2.fillRoundRect(bx, by, bw, 32, 14, 14);
            g2.setColor(new Color(255, 204, 62));
            g2.setStroke(new BasicStroke(1.6f));
            g2.drawRoundRect(bx, by, bw, 32, 14, 14);
            g2.setColor(Color.WHITE);
            g2.drawString(banner, bx + 17, by + 21);
        }

        // Context interaction prompt when free-roaming
        if (!workout.isActive() && !menu.isOpen()) {
            String prompt = buildContextPrompt(world, p);
            if (prompt != null) {
                g2.setFont(new Font("SansSerif", Font.BOLD, 13));
                FontMetrics fm = g2.getFontMetrics();
                int pw = fm.stringWidth(prompt) + 30;
                int px = (w - pw) / 2;
                int py = h - 94;
                g2.setColor(new Color(16, 22, 34, 225));
                g2.fillRoundRect(px, py, pw, 30, 12, 12);
                g2.setColor(new Color(110, 225, 255));
                g2.drawRoundRect(px, py, pw, 30, 12, 12);
                g2.setColor(Color.WHITE);
                g2.drawString(prompt, px + 15, py + 20);
            }
        }

        drawControlsBar(g2, w, h);
    }

    private void drawTopLeftCard(Graphics2D g2, Player p, CharacterStats s) {
        int x = 16, y = 16, cw = 266, ch = 152;
        g2.setColor(new Color(14, 18, 28, 215));
        g2.fillRoundRect(x, y, cw, ch, 14, 14);
        g2.setColor(new Color(72, 84, 108));
        g2.setStroke(new BasicStroke(1.4f));
        g2.drawRoundRect(x, y, cw, ch, 14, 14);

        g2.setFont(new Font("SansSerif", Font.BOLD, 15));
        g2.setColor(Color.WHITE);
        g2.drawString(p.getName(), x + 14, y + 24);

        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        g2.setColor(new Color(255, 210, 68));
        g2.drawString("LV." + s.getLevel() + " " + s.getTitle(), x + 14, y + 40);

        g2.setColor(new Color(92, 232, 146));
        g2.drawString("$" + s.getCash(), x + 205, y + 24);

        // HP bar
        drawBar(g2, x + 14, y + 50, cw - 28, 14, s.getHp() / s.getMaxHp(),
                new Color(224, 62, 72), "HP " + (int) s.getHp() + "/" + (int) s.getMaxHp());

        // Energy bar
        drawBar(g2, x + 14, y + 70, cw - 28, 14, s.getEnergy() / s.getMaxEnergy(),
                new Color(52, 168, 236), "ENERGY " + (int) s.getEnergy() + "/" + (int) s.getMaxEnergy());

        // Pump / Special bar
        boolean specialReady = s.getPumpMeter() >= 50.0;
        drawBar(g2, x + 14, y + 90, cw - 28, 13, s.getPumpMeter() / 100.0,
                specialReady ? new Color(255, 192, 42) : new Color(215, 115, 42),
                specialReady ? "PUMP " + (int) s.getPumpMeter() + "% [U SPECIAL READY!]" : "PUMP " + (int) s.getPumpMeter() + "%");

        // XP bar
        drawBar(g2, x + 14, y + 109, cw - 28, 10, (double) s.getXp() / s.getXpToNextLevel(),
                new Color(152, 98, 235), "XP " + s.getXp() + "/" + s.getXpToNextLevel());

        // Footer stats
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.setColor(new Color(185, 200, 222));
        String buff = s.getPreWorkoutTimer() > 0 ? "  |  BOOST " + (int) s.getPreWorkoutTimer() + "s" : "";
        g2.drawString("Respect: " + s.getRespect() + "   |   KOs: " + s.getKnockouts() + buff, x + 14, y + 140);
    }

    private void drawQuestCard(Graphics2D g2, QuestManager qm, Player p) {
        int x = 16, y = 176, cw = 266, ch = 64;
        g2.setColor(new Color(14, 18, 28, 210));
        g2.fillRoundRect(x, y, cw, ch, 12, 12);
        g2.setColor(new Color(72, 84, 108));
        g2.drawRoundRect(x, y, cw, ch, 12, 12);

        String viewLabel = p.isFirstPersonMode() ? "VIEW: FPP [V]" : "VIEW: TPP [V]";
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        g2.setColor(new Color(110, 232, 255));
        g2.drawString(viewLabel, x + 14, y + 18);

        g2.setColor(new Color(255, 210, 68));
        g2.drawString("QUEST: " + qm.getHudSummary(), x + 102, y + 18);

        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.setColor(new Color(195, 208, 228));
        g2.drawString(qm.getCurrentQuest().getDescription(), x + 14, y + 36);

        double ratio = (double) qm.getProgress() / qm.getCurrentQuest().getTarget();
        drawBar(g2, x + 14, y + 44, cw - 28, 10, ratio, qm.getStatusColor(),
                "Completed: " + qm.getQuestsCompleted());
    }

    private void drawTopRightStatsAndMap(Graphics2D g2, GymWorld world, CharacterStats s, int w) {
        // Minimap
        int mw = 180, mh = 116;
        int mx = w - mw - 16;
        int my = 16;
        g2.setColor(new Color(14, 18, 28, 215));
        g2.fillRoundRect(mx, my, mw, mh, 12, 12);
        g2.setColor(new Color(72, 84, 108));
        g2.drawRoundRect(mx, my, mw, mh, 12, 12);

        double sx = (double) mw / world.getWidth();
        double sy = (double) mh / world.getHeight();

        // Equipment dots
        g2.setColor(new Color(110, 125, 150));
        for (GymEquipment eq : world.getEquipmentList()) {
            int ex = mx + (int) (eq.getCenterX() * sx);
            int ey = my + (int) (eq.getCenterY() * sy);
            g2.fillRect(ex - 2, ey - 2, 4, 4);
        }

        // NPC dots
        for (GymMember m : world.getMembers()) {
            if (m.isKnockedOut()) continue;
            g2.setColor(m.isHostile() ? Color.RED : new Color(255, 178, 64));
            int nx = mx + (int) (m.getX() * sx);
            int ny = my + (int) (m.getY() * sy);
            g2.fillOval(nx - 2, ny - 2, 5, 5);
        }

        // Player dot
        g2.setColor(new Color(76, 240, 255));
        int px = mx + (int) (world.getPlayer().getX() * sx);
        int py = my + (int) (world.getPlayer().getY() * sy);
        g2.fillOval(px - 3, py - 3, 7, 7);

        // Compact Muscle Stats Card below Minimap
        int syCard = my + mh + 8;
        int ch = 104;
        g2.setColor(new Color(14, 18, 28, 210));
        g2.fillRoundRect(mx, syCard, mw, ch, 12, 12);
        g2.setColor(new Color(72, 84, 108));
        g2.drawRoundRect(mx, syCard, mw, ch, 12, 12);

        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        g2.setColor(new Color(255, 208, 68));
        g2.drawString("PHYSIQUE & SKILLS", mx + 10, syCard + 17);

        g2.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g2.setColor(new Color(210, 222, 238));
        MuscleGroup[] groups = MuscleGroup.values();
        for (int i = 0; i < groups.length; i++) {
            int col = i % 2;
            int row = i / 2;
            String shortName = groups[i].getDisplayName().substring(0, Math.min(4, groups[i].getDisplayName().length())).toUpperCase();
            String val = String.format("%s:%2d", shortName, (int) Math.round(s.getMuscle(groups[i])));
            g2.drawString(val, mx + 12 + col * 86, syCard + 36 + row * 17);
        }
    }

    private void drawBar(Graphics2D g2, int x, int y, int w, int h, double ratio, Color fill, String label) {
        double r = Math.max(0.0, Math.min(1.0, ratio));
        g2.setColor(new Color(28, 32, 44));
        g2.fillRoundRect(x, y, w, h, 6, 6);
        g2.setColor(fill);
        g2.fillRoundRect(x, y, (int) (w * r), h, 6, 6);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        g2.drawString(label, x + 6, y + h - 3);
    }

    private String buildContextPrompt(GymWorld world, Player p) {
        GymMember nearMember = world.findNearestMember(p.getX(), p.getY(), 76.0, true);
        GymEquipment nearEq = world.findNearestEquipment(p.getX(), p.getY());
        if (nearMember != null && nearEq != null) {
            return nearEq.getInteractionPrompt(p) + "   |   [T] Talk / Spar " + nearMember.getName();
        }
        if (nearEq != null) {
            return nearEq.getInteractionPrompt(p);
        }
        if (nearMember != null) {
            return "[T] Talk / Challenge " + nearMember.getName() + " (" + nearMember.getPersonality().getRoleLabel() + ")   |   [F] Quick Spar";
        }
        return null;
    }

    private void drawControlsBar(Graphics2D g2, int w, int h) {
        String muteStr = SoundFX.isMuted() ? "Muted" : "Sound";
        String viewStr = "V:FPP/TPP";
        String text = "[WASD] Move | [Space] Dash | [B] Flex | [" + viewStr + "] | [E] Equipment | [T] Talk | [J/K/L/U] Fight | [M] " + muteStr + " | [H] Guide";
        g2.setColor(new Color(10, 14, 22, 220));
        g2.fillRect(0, h - 30, w, 30);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.setColor(new Color(188, 200, 220));
        int tw = g2.getFontMetrics().stringWidth(text);
        g2.drawString(text, Math.max(12, (w - tw) / 2), h - 11);
    }
}
