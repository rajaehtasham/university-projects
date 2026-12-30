package com.irontitan.ui;

import javax.swing.JFrame;

/**
 * Main application window hosting the Iron Titan Gym Simulator canvas.
 */
public class GymGameFrame extends JFrame {

    public GymGameFrame() {
        super("Iron Titan Gym Simulator");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(true);

        GamePanel panel = new GamePanel();
        setContentPane(panel);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
        panel.requestFocusInWindow();
    }
}
