package com.irontitan.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Clean interactive overlay menu used for choosing exercises on equipment,
 * ordering from the Shake Bar, talking/sparring with gym members, and inspecting the Physique Mirror.
 */
public class ModalMenu {

    public static class MenuOption {
        private final String label;
        private final String sublabel;
        private final Runnable action;
        private Rectangle bounds;

        public MenuOption(String label, String sublabel, Runnable action) {
            this.label = label;
            this.sublabel = sublabel;
            this.action = action;
        }
    }

    private boolean open = false;
    private String title = "";
    private String subtitle = "";
    private final List<MenuOption> options = new ArrayList<>();
    private final List<String> infoLines = new ArrayList<>();
    private int selectedIndex = 0;

    public boolean isOpen() {
        return open;
    }

    public void close() {
        open = false;
        options.clear();
        infoLines.clear();
    }

    public void openMenu(String title, String subtitle, List<String> infoLines, List<MenuOption> menuOptions) {
        this.title = title;
        this.subtitle = subtitle;
        this.infoLines.clear();
        if (infoLines != null) this.infoLines.addAll(infoLines);
        this.options.clear();
        if (menuOptions != null) this.options.addAll(menuOptions);
        this.selectedIndex = 0;
        this.open = true;
    }

    public void moveSelection(int delta) {
        if (!open || options.isEmpty()) return;
        selectedIndex = (selectedIndex + delta + options.size()) % options.size();
    }

    public void activateSelected() {
        if (!open || options.isEmpty()) return;
        MenuOption opt = options.get(selectedIndex);
        if (opt.action != null) {
            opt.action.run();
        }
    }

    public void activateNumber(int oneBasedIndex) {
        if (!open) return;
        int idx = oneBasedIndex - 1;
        if (idx >= 0 && idx < options.size()) {
            selectedIndex = idx;
            activateSelected();
        }
    }

    public void handleClick(int mx, int my) {
        if (!open) return;
        for (int i = 0; i < options.size(); i++) {
            Rectangle b = options.get(i).bounds;
            if (b != null && b.contains(mx, my)) {
                selectedIndex = i;
                activateSelected();
                return;
            }
        }
    }

    public void handleHover(int mx, int my) {
        if (!open) return;
        for (int i = 0; i < options.size(); i++) {
            Rectangle b = options.get(i).bounds;
            if (b != null && b.contains(mx, my)) {
                selectedIndex = i;
                return;
            }
        }
    }

    public void render(Graphics2D g2, int screenW, int screenH) {
        if (!open) return;

        // Backdrop dim
        g2.setColor(new Color(8, 10, 15, 165));
        g2.fillRect(0, 0, screenW, screenH);

        int boxW = Math.min(580, screenW - 60);
        int infoH = infoLines.size() * 20 + (infoLines.isEmpty() ? 0 : 12);
        int optH = options.size() * 52;
        int boxH = 104 + infoH + optH;

        int bx = (screenW - boxW) / 2;
        int by = Math.max(40, (screenH - boxH) / 2);

        g2.setColor(new Color(18, 22, 32, 245));
        g2.fillRoundRect(bx, by, boxW, boxH, 18, 18);
        g2.setColor(new Color(245, 194, 58));
        g2.setStroke(new BasicStroke(2.2f));
        g2.drawRoundRect(bx, by, boxW, boxH, 18, 18);

        g2.setFont(new Font("SansSerif", Font.BOLD, 20));
        g2.setColor(Color.WHITE);
        g2.drawString(title, bx + 24, by + 34);

        g2.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g2.setColor(new Color(175, 190, 212));
        g2.drawString(subtitle, bx + 24, by + 55);

        int curY = by + 74;
        if (!infoLines.isEmpty()) {
            g2.setColor(new Color(26, 32, 46));
            g2.fillRoundRect(bx + 20, curY - 4, boxW - 40, infoH - 4, 10, 10);
            g2.setFont(new Font("Monospaced", Font.PLAIN, 12));
            g2.setColor(new Color(188, 232, 205));
            for (String line : infoLines) {
                g2.drawString(line, bx + 32, curY + 14);
                curY += 20;
            }
            curY += 12;
        }

        for (int i = 0; i < options.size(); i++) {
            MenuOption opt = options.get(i);
            boolean sel = (i == selectedIndex);
            Rectangle rect = new Rectangle(bx + 22, curY, boxW - 44, 44);
            opt.bounds = rect;

            g2.setColor(sel ? new Color(46, 68, 108) : new Color(28, 34, 48));
            g2.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 10, 10);
            g2.setColor(sel ? new Color(255, 208, 64) : new Color(64, 74, 96));
            g2.setStroke(new BasicStroke(sel ? 2f : 1f));
            g2.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 10, 10);

            g2.setFont(new Font("SansSerif", Font.BOLD, 14));
            g2.setColor(sel ? new Color(255, 224, 96) : Color.WHITE);
            g2.drawString("[" + (i + 1) + "] " + opt.label, rect.x + 14, rect.y + 19);

            if (opt.sublabel != null && !opt.sublabel.isEmpty()) {
                g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
                g2.setColor(new Color(185, 198, 218));
                g2.drawString(opt.sublabel, rect.x + 14, rect.y + 35);
            }
            curY += 52;
        }

        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.setColor(new Color(145, 158, 180));
        g2.drawString("[1-" + options.size() + "] or Click to select   |   [ESC] Close", bx + 24, by + boxH - 12);
    }
}
