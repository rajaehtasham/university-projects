package com.irontitan;

import com.irontitan.ui.GymGameFrame;

import javax.swing.SwingUtilities;

/**
 * Entry point for Iron Titan Gym Simulator.
 */
public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(GymGameFrame::new);
    }
}
