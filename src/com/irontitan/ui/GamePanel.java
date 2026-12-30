package com.irontitan.ui;

import com.irontitan.audio.SoundFX;
import com.irontitan.entities.GymMember;
import com.irontitan.entities.Player;
import com.irontitan.equipment.GymEquipment;
import com.irontitan.equipment.PhysiqueMirror;
import com.irontitan.equipment.ShakeBar;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.Exercise;
import com.irontitan.model.FloatingText;
import com.irontitan.model.GameSaveManager;
import com.irontitan.model.MuscleGroup;
import com.irontitan.world.GymWorld;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Main interactive 60 FPS game loop, input controller, camera manager, and Swing renderer.
 */
public class GamePanel extends JPanel {

    private enum ScreenMode {
        TITLE,
        PLAYING,
        HELP
    }

    private final GymWorld world = new GymWorld();
    private final WorkoutMiniGame workoutMiniGame = new WorkoutMiniGame();
    private final ModalMenu modalMenu = new ModalMenu();
    private final GameHUD hud = new GameHUD();
    private final FirstPersonRenderer fppRenderer = new FirstPersonRenderer();
    private final Random rng = new Random();

    private final Set<Integer> pressedKeys = new HashSet<>();
    private ScreenMode screenMode = ScreenMode.TITLE;
    private int lastMouseX = -1;

    private double camX = 0;
    private double camY = 0;
    private long lastTickNanos = System.nanoTime();

    private static final Color[] SHIRT_PALETTE = {
            new Color(42, 138, 236),
            new Color(220, 56, 68),
            new Color(44, 186, 128),
            new Color(235, 168, 42),
            new Color(148, 86, 224),
            new Color(28, 32, 42)
    };
    private int shirtIndex = 0;

    public GamePanel() {
        setPreferredSize(new Dimension(1280, 760));
        setBackground(new Color(18, 20, 28));
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);

        setupInputListeners();

        // Center camera initially on player
        camX = world.getPlayer().getX() - 640;
        camY = world.getPlayer().getY() - 380;

        Timer loop = new Timer(16, e -> tick());
        loop.start();
    }

    private void setupInputListeners() {
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                pressedKeys.add(code);
                handleKeyPress(code);
            }

            @Override
            public void keyReleased(KeyEvent e) {
                pressedKeys.remove(e.getKeyCode());
                syncMovementAndBlock();
            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();

                if (screenMode == ScreenMode.TITLE) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        startGame(false);
                    }
                    return;
                }
                if (screenMode == ScreenMode.HELP) {
                    screenMode = ScreenMode.PLAYING;
                    return;
                }
                if (modalMenu.isOpen()) {
                    modalMenu.handleClick(e.getX(), e.getY());
                    return;
                }
                if (workoutMiniGame.isActive()) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        workoutMiniGame.triggerRep(world.getPlayer(), world);
                    }
                    return;
                }

                // Aim toward mouse cursor when attacking in TPP free-roam
                Player p = world.getPlayer();
                if (!p.isFirstPersonMode()) {
                    double worldMouseX = e.getX() + camX;
                    double worldMouseY = e.getY() + camY;
                    p.setFacingAngle(Math.atan2(worldMouseY - p.getY(), worldMouseX - p.getX()));
                }

                if (SwingUtilities.isLeftMouseButton(e)) {
                    p.performLightPunch(world);
                } else if (SwingUtilities.isRightMouseButton(e)) {
                    p.performHeavyStrike(world);
                }
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                if (modalMenu.isOpen()) {
                    modalMenu.handleHover(e.getX(), e.getY());
                    lastMouseX = e.getX();
                    return;
                }
                if (screenMode == ScreenMode.PLAYING && world.getPlayer().isFirstPersonMode() && !workoutMiniGame.isActive()) {
                    if (lastMouseX >= 0) {
                        int dx = e.getX() - lastMouseX;
                        if (Math.abs(dx) < 120) {
                            world.getPlayer().turnBy(dx * 0.0045);
                        }
                    }
                    lastMouseX = e.getX();
                } else {
                    lastMouseX = e.getX();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                mouseMoved(e);
            }
        });
    }

    private void startGame(boolean loadSave) {
        if (loadSave && GameSaveManager.saveExists()) {
            if (GameSaveManager.load(world.getPlayer())) {
                world.notifyBanner("Loaded saved progress! Welcome back, " + world.getPlayer().getName() + "!");
            }
        }
        screenMode = ScreenMode.PLAYING;
    }

    private void handleKeyPress(int code) {
        if (screenMode == ScreenMode.TITLE) {
            if (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE) {
                startGame(false);
            } else if (code == KeyEvent.VK_L && GameSaveManager.saveExists()) {
                startGame(true);
            }
            return;
        }

        if (code == KeyEvent.VK_H) {
            screenMode = (screenMode == ScreenMode.HELP) ? ScreenMode.PLAYING : ScreenMode.HELP;
            return;
        }
        if (code == KeyEvent.VK_M) {
            SoundFX.toggleMute();
            return;
        }

        if (screenMode == ScreenMode.HELP) {
            if (code == KeyEvent.VK_ESCAPE || code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE) {
                screenMode = ScreenMode.PLAYING;
            }
            return;
        }

        if (code == KeyEvent.VK_V && screenMode == ScreenMode.PLAYING && !modalMenu.isOpen()) {
            Player p = world.getPlayer();
            p.setFirstPersonMode(!p.isFirstPersonMode());
            lastMouseX = -1;
            world.notifyBanner(p.isFirstPersonMode()
                    ? "Switched to FIRST-PERSON (FPP) Mode! Move mouse or [Left/Right Arrows] to turn."
                    : "Switched to THIRD-PERSON (TPP) Mode!");
            return;
        }

        // Modal menu navigation
        if (modalMenu.isOpen()) {
            if (code == KeyEvent.VK_ESCAPE) {
                modalMenu.close();
            } else if (code == KeyEvent.VK_UP || code == KeyEvent.VK_W) {
                modalMenu.moveSelection(-1);
            } else if (code == KeyEvent.VK_DOWN || code == KeyEvent.VK_S) {
                modalMenu.moveSelection(1);
            } else if (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE) {
                modalMenu.activateSelected();
            } else if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_9) {
                modalMenu.activateNumber(code - KeyEvent.VK_0);
            }
            return;
        }

        Player p = world.getPlayer();

        // Active workout controls
        if (workoutMiniGame.isActive()) {
            if (code == KeyEvent.VK_SPACE) {
                workoutMiniGame.triggerRep(p, world);
            } else if (code == KeyEvent.VK_E || code == KeyEvent.VK_ESCAPE) {
                workoutMiniGame.stop(p);
            } else if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_4) {
                workoutMiniGame.switchExercise(p, code - KeyEvent.VK_1);
            }
            return;
        }

        // Free-roam controls
        if (code == KeyEvent.VK_E) {
            handleEquipmentInteract();
        } else if (code == KeyEvent.VK_T) {
            handleTalkOrChallenge();
        } else if (code == KeyEvent.VK_F) {
            handleQuickChallengeOrShove();
        } else if (code == KeyEvent.VK_SPACE) {
            p.performDash(world);
        } else if (code == KeyEvent.VK_B) {
            p.performFlex(world);
        } else if (code == KeyEvent.VK_J) {
            p.performLightPunch(world);
        } else if (code == KeyEvent.VK_K) {
            p.performHeavyStrike(world);
        } else if (code == KeyEvent.VK_U) {
            p.performSpecialMove(world);
        }

        syncMovementAndBlock();
    }

    private void syncMovementAndBlock() {
        Player p = world.getPlayer();
        if (screenMode != ScreenMode.PLAYING || modalMenu.isOpen() || workoutMiniGame.isActive()) {
            p.setMoveInput(false, false, false, false);
            p.setTurnInput(false, false);
            p.setBlockingInput(false);
            return;
        }
        boolean up = pressedKeys.contains(KeyEvent.VK_W) || pressedKeys.contains(KeyEvent.VK_UP);
        boolean down = pressedKeys.contains(KeyEvent.VK_S) || pressedKeys.contains(KeyEvent.VK_DOWN);
        boolean left = pressedKeys.contains(KeyEvent.VK_A) || (!p.isFirstPersonMode() && pressedKeys.contains(KeyEvent.VK_LEFT));
        boolean right = pressedKeys.contains(KeyEvent.VK_D) || (!p.isFirstPersonMode() && pressedKeys.contains(KeyEvent.VK_RIGHT));
        boolean turnL = p.isFirstPersonMode() && pressedKeys.contains(KeyEvent.VK_LEFT);
        boolean turnR = p.isFirstPersonMode() && pressedKeys.contains(KeyEvent.VK_RIGHT);
        boolean block = pressedKeys.contains(KeyEvent.VK_L) || pressedKeys.contains(KeyEvent.VK_SHIFT);
        p.setMoveInput(up, down, left, right);
        p.setTurnInput(turnL, turnR);
        p.setBlockingInput(block);
    }

    private void handleEquipmentInteract() {
        Player p = world.getPlayer();
        GymEquipment eq = world.findNearestEquipment(p.getX(), p.getY());
        if (eq == null) {
            world.notifyBanner("Move closer to any gym equipment or station and press [E].");
            return;
        }

        if (eq instanceof ShakeBar) {
            openShakeBarMenu();
            return;
        }
        if (eq instanceof PhysiqueMirror) {
            openPhysiqueMirrorMenu();
            return;
        }

        if (eq.isOccupied() && eq.getOccupant() != p && eq.getOccupant() instanceof GymMember occupant) {
            openOccupiedEquipmentMenu(eq, occupant);
            return;
        }

        openExercisePicker(eq);
    }

    private void openExercisePicker(GymEquipment eq) {
        List<Exercise> list = eq.getExercises();
        if (list.size() == 1) {
            workoutMiniGame.start(world.getPlayer(), eq, list.get(0));
            return;
        }
        List<ModalMenu.MenuOption> opts = new ArrayList<>();
        for (Exercise ex : list) {
            String sub = String.format("Primary: %s (+%.1f)  |  Secondary: %s (+%.1f)  |  Energy: %.0f",
                    ex.getPrimaryMuscle().getDisplayName(), ex.getPrimaryGain(),
                    ex.getSecondaryMuscle().getDisplayName(), ex.getSecondaryGain(),
                    ex.getEnergyCostPerRep());
            opts.add(new ModalMenu.MenuOption(ex.getName(), sub, () -> {
                modalMenu.close();
                workoutMiniGame.start(world.getPlayer(), eq, ex);
            }));
        }
        modalMenu.openMenu(eq.getName(), "Choose which exercise to perform:", null, opts);
    }

    private void openOccupiedEquipmentMenu(GymEquipment eq, GymMember occupant) {
        Player p = world.getPlayer();
        List<String> info = List.of(
                occupant.getName() + " (" + occupant.getPersonality().getRoleLabel() + ") is using " + eq.getName() + ".",
                "Power Rating: " + occupant.getPowerRating() + "   |   Your Respect: " + p.getStats().getRespect()
        );
        List<ModalMenu.MenuOption> opts = new ArrayList<>();
        opts.add(new ModalMenu.MenuOption("Ask Politely to Work In",
                "Friendly members will usually let you take the station", () -> {
            modalMenu.close();
            if (p.getStats().getRespect() >= 10 || rng.nextDouble() > occupant.getPersonality().getAggression()) {
                occupant.yieldEquipmentToPlayer(world);
                openExercisePicker(eq);
            } else {
                world.notifyBanner(occupant.getName() + " says: \"Wait your turn, rookie!\" (Try [F] to challenge)");
            }
        }));
        opts.add(new ModalMenu.MenuOption("Challenge for the Equipment!",
                "Starts a brawl for control of the " + eq.getName(), () -> {
            modalMenu.close();
            occupant.startFight(p, false);
            world.notifyBanner(occupant.getName() + " stepped off the " + eq.getName() + " to fight you!");
        }));
        modalMenu.openMenu("Equipment Occupied", eq.getName() + " is currently in use", info, opts);
    }

    private void handleTalkOrChallenge() {
        Player p = world.getPlayer();
        GymMember m = world.findNearestMember(p.getX(), p.getY(), 86.0, true);
        if (m == null) {
            world.notifyBanner("Walk closer to a gym member and press [T] to talk or challenge.");
            return;
        }
        openMemberMenu(m);
    }

    private void handleQuickChallengeOrShove() {
        Player p = world.getPlayer();
        GymMember m = world.findNearestMember(p.getX(), p.getY(), 92.0, true);
        if (m == null) {
            world.notifyBanner("No gym member nearby to challenge.");
            return;
        }
        if (!m.isHostile()) {
            m.startFight(p, true);
            SoundFX.playBell();
            world.notifyBanner("SPAR STARTED! Fight " + m.getName() + "!");
        }
    }

    private void openMemberMenu(GymMember m) {
        Player p = world.getPlayer();
        List<String> info = List.of(
                "\"" + m.getGreetingLine(p) + "\"",
                "Role: " + m.getPersonality().getRoleLabel() + "   |   Power Rating: " + m.getPowerRating()
                        + "   |   HP: " + (int) m.getStats().getHp() + "/" + (int) m.getStats().getMaxHp()
        );
        List<ModalMenu.MenuOption> opts = new ArrayList<>();

        opts.add(new ModalMenu.MenuOption("Spot & Encourage (+Respect, +$5)",
                "Build gym friendship and earn tip cash", () -> {
            modalMenu.close();
            p.getStats().addRespect(3);
            p.getStats().addCash(5);
            SoundFX.playRepGood();
            world.spawnFloatingText(new FloatingText(m.getX(), m.getY() - 36, "+3 Respect  +$5", new Color(110, 240, 150), 1.3, false));
        }));

        opts.add(new ModalMenu.MenuOption("Challenge to a Fair Spar",
                "Earn full Respect & Cash on KO without angering Bouncer Tank", () -> {
            modalMenu.close();
            m.startFight(p, true);
            SoundFX.playBell();
            world.notifyBanner("DING DING! Fair spar against " + m.getName() + "!");
        }));

        if (m.isHostile()) {
            opts.add(new ModalMenu.MenuOption("Call Truce / Apologize ($10)",
                    "De-escalate the fight immediately", () -> {
                if (p.getStats().spendCash(10)) {
                    m.calmDown();
                    modalMenu.close();
                    world.notifyBanner("Paid $10 shake peace-offering. " + m.getName() + " cooled off.");
                } else {
                    world.notifyBanner("Need $10 for a peace shake!");
                }
            }));
        }

        modalMenu.openMenu(m.getName(), m.getPersonality().getRoleLabel(), info, opts);
    }

    private void openShakeBarMenu() {
        Player p = world.getPlayer();
        CharacterStats s = p.getStats();
        List<String> info = List.of(
                "Cash: $" + s.getCash() + "   |   HP: " + (int) s.getHp() + "/" + (int) s.getMaxHp()
                        + "   |   Energy: " + (int) s.getEnergy() + "/" + (int) s.getMaxEnergy()
        );
        List<ModalMenu.MenuOption> opts = new ArrayList<>();

        opts.add(new ModalMenu.MenuOption("Whey Protein Shake — $15",
                "Restores +50 HP & +55 Energy", () -> {
            if (s.spendCash(15)) {
                s.heal(50);
                s.restoreEnergy(55);
                SoundFX.playDrink();
                modalMenu.close();
                world.spawnFloatingText(new FloatingText(p.getX(), p.getY() - 36, "+50 HP  +55 Energy", new Color(95, 240, 155), 1.3, true));
            } else {
                world.notifyBanner("Not enough cash ($15 needed)!");
            }
        }));

        opts.add(new ModalMenu.MenuOption("Titan Pre-Workout Boost — $25",
                "45s Buff: +35% Muscle Gains, +25% Strike Damage & +40 Energy", () -> {
            if (s.spendCash(25)) {
                s.setPreWorkoutTimer(45.0);
                s.restoreEnergy(40);
                s.addPump(35);
                SoundFX.playDrink();
                modalMenu.close();
                world.notifyBanner("PRE-WORKOUT ACTIVE! +35% Gains & +25% Power for 45s!");
            } else {
                world.notifyBanner("Not enough cash ($25 needed)!");
            }
        }));

        opts.add(new ModalMenu.MenuOption("Champion Recovery Meal — $38",
                "Fully restores HP, Energy & grants +50% Pump Meter", () -> {
            if (s.spendCash(38)) {
                s.setHp(s.getMaxHp());
                s.setEnergy(s.getMaxEnergy());
                s.addPump(50);
                SoundFX.playDrink();
                modalMenu.close();
                world.spawnFloatingText(new FloatingText(p.getX(), p.getY() - 36, "FULL RECOVERY!", new Color(255, 215, 70), 1.5, true));
            } else {
                world.notifyBanner("Not enough cash ($38 needed)!");
            }
        }));

        if (!s.hasWristWraps()) {
            opts.add(new ModalMenu.MenuOption("GEAR: Heavy Wrist Wraps — $55",
                    "Permanent +20% muscle gains on all exercises", () -> {
                if (s.spendCash(55)) {
                    s.setHasWristWraps(true);
                    SoundFX.playLevelUp();
                    modalMenu.close();
                    world.notifyBanner("Equipped Heavy Wrist Wraps! +20% Muscle Gains permanently!");
                } else {
                    world.notifyBanner("Need $55 for Wrist Wraps!");
                }
            }));
        }

        if (!s.hasProGloves()) {
            opts.add(new ModalMenu.MenuOption("GEAR: Pro Leather Boxing Gloves — $75",
                    "Permanent +22% punch & +15% heavy strike damage", () -> {
                if (s.spendCash(75)) {
                    s.setHasProGloves(true);
                    SoundFX.playLevelUp();
                    modalMenu.close();
                    world.notifyBanner("Equipped Pro Boxing Gloves! Strike damage boosted!");
                } else {
                    world.notifyBanner("Need $75 for Pro Boxing Gloves!");
                }
            }));
        }

        if (!s.hasLiftingBelt()) {
            opts.add(new ModalMenu.MenuOption("GEAR: Champion Lifting Belt — $90",
                    "Permanent +30 Max HP & +10% Defense", () -> {
                if (s.spendCash(90)) {
                    s.setHasLiftingBelt(true);
                    s.heal(30);
                    SoundFX.playLevelUp();
                    modalMenu.close();
                    world.notifyBanner("Equipped Champion Lifting Belt! +30 Max HP & +10% Defense!");
                } else {
                    world.notifyBanner("Need $90 for Lifting Belt!");
                }
            }));
        }

        modalMenu.openMenu("Protein Shake Bar & Pro Shop", "Fuel your gains, recovery & permanent gym gear", info, opts);
    }

    private void openPhysiqueMirrorMenu() {
        Player p = world.getPlayer();
        CharacterStats s = p.getStats();
        List<String> info = List.of(
                String.format("Title: %s (LV.%d)  |  Punch: %.1f  |  Heavy Kick: %.1f  |  Defense: %.0f%%",
                        s.getTitle(), s.getLevel(), s.getPunchDamage(), s.getHeavyStrikeDamage(), s.getDefenseReduction() * 100),
                String.format("Chest: %.1f  Back: %.1f  Arms: %.1f  Shoulders: %.1f",
                        s.getMuscle(MuscleGroup.CHEST), s.getMuscle(MuscleGroup.BACK),
                        s.getMuscle(MuscleGroup.ARMS), s.getMuscle(MuscleGroup.SHOULDERS)),
                String.format("Legs: %.1f   Core: %.1f   Cardio: %.1f   Combat: %.1f",
                        s.getMuscle(MuscleGroup.LEGS), s.getMuscle(MuscleGroup.CORE),
                        s.getMuscle(MuscleGroup.CARDIO), s.getMuscle(MuscleGroup.COMBAT)),
                "Workouts Completed: " + s.getWorkoutsCompleted() + "  |  Knockouts: " + s.getKnockouts()
        );

        List<ModalMenu.MenuOption> opts = new ArrayList<>();
        opts.add(new ModalMenu.MenuOption("Switch Gym Tank Color",
                "Customize your character's outfit style", () -> {
            shirtIndex = (shirtIndex + 1) % SHIRT_PALETTE.length;
            p.setShirtColor(SHIRT_PALETTE[shirtIndex]);
            SoundFX.playRepGood();
        }));
        opts.add(new ModalMenu.MenuOption("Save Gym Progress",
                "Saves level, muscle stats, cash, and outfit to disk", () -> {
            boolean ok = GameSaveManager.save(p);
            modalMenu.close();
            world.notifyBanner(ok ? "Progress saved to irontitan_save.properties!" : "Failed to save progress.");
        }));
        opts.add(new ModalMenu.MenuOption("Load Saved Progress",
                GameSaveManager.saveExists() ? "Restores your last saved character" : "No save file found yet", () -> {
            if (GameSaveManager.load(p)) {
                modalMenu.close();
                world.notifyBanner("Loaded saved stats for " + p.getName() + "!");
            } else {
                world.notifyBanner("No saved game found yet.");
            }
        }));

        modalMenu.openMenu("Physique Mirror & Locker", "Inspect your build & manage save data", info, opts);
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastTickNanos) / 1_000_000_000.0);
        lastTickNanos = now;

        if (screenMode == ScreenMode.PLAYING && !modalMenu.isOpen()) {
            syncMovementAndBlock();
            world.update(dt);
            workoutMiniGame.update(dt, world.getPlayer());
        }

        // Smooth camera follow
        Player p = world.getPlayer();
        int vw = Math.max(800, getWidth());
        int vh = Math.max(600, getHeight());
        double targetCamX = Math.max(0, Math.min(world.getWidth() - vw, p.getX() - vw / 2.0));
        double targetCamY = Math.max(0, Math.min(world.getHeight() - vh, p.getY() - vh / 2.0));
        camX += (targetCamX - camX) * Math.min(1.0, dt * 8.5);
        camY += (targetCamY - camY) * Math.min(1.0, dt * 8.5);

        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        double shake = world.getScreenShakeIntensity();
        double sx = shake > 0 ? (rng.nextDouble() - 0.5) * shake * 2.0 : 0.0;
        double sy = shake > 0 ? (rng.nextDouble() - 0.5) * shake * 2.0 : 0.0;

        if (world.getPlayer().isFirstPersonMode() && screenMode == ScreenMode.PLAYING) {
            fppRenderer.render(g2, world, w, h, sx, sy);
        } else {
            world.render(g2, camX + sx, camY + sy, w, h);
        }

        if (screenMode == ScreenMode.PLAYING) {
            hud.render(g2, world, workoutMiniGame, modalMenu, w, h);
            workoutMiniGame.render(g2, w, h);
            modalMenu.render(g2, w, h);
        } else if (screenMode == ScreenMode.TITLE) {
            renderTitleOverlay(g2, w, h);
        } else if (screenMode == ScreenMode.HELP) {
            renderHelpOverlay(g2, w, h);
        }
    }

    private void renderTitleOverlay(Graphics2D g2, int w, int h) {
        g2.setColor(new Color(10, 12, 18, 210));
        g2.fillRect(0, 0, w, h);

        int bw = 640, bh = 380;
        int bx = (w - bw) / 2;
        int by = (h - bh) / 2;
        g2.setColor(new Color(20, 25, 36, 245));
        g2.fillRoundRect(bx, by, bw, bh, 22, 22);
        g2.setColor(new Color(248, 194, 52));
        g2.setStroke(new BasicStroke(3f));
        g2.drawRoundRect(bx, by, bw, bh, 22, 22);

        g2.setFont(new Font("SansSerif", Font.BOLD, 40));
        g2.setColor(new Color(255, 212, 68));
        drawCentered(g2, "IRON TITAN GYM", w, by + 76);

        g2.setFont(new Font("SansSerif", Font.BOLD, 15));
        g2.setColor(new Color(195, 210, 232));
        drawCentered(g2, "Open-Floor Gym Simulator & Brawler", w, by + 106);

        g2.setFont(new Font("SansSerif", Font.PLAIN, 14));
        g2.setColor(new Color(220, 228, 240));
        drawCentered(g2, "• Use EVERY machine & free weight (Bench, Squat, Deadlift, Cables, Cardio, Heavy Bag)", w, by + 158);
        drawCentered(g2, "• Watch your character's muscles grow physically as you train all 8 muscle groups", w, by + 184);
        drawCentered(g2, "• Interact with AI gym members who work out, talk, spot you, or spar in the ring", w, by + 210);
        drawCentered(g2, "• Real-time combat: Punch, Heavy Kick, Block, Special Slam, and Bouncer boss fights", w, by + 236);

        g2.setFont(new Font("SansSerif", Font.BOLD, 18));
        g2.setColor(new Color(92, 236, 152));
        drawCentered(g2, "Press [ENTER] or [CLICK] to Enter Gym", w, by + 302);

        if (GameSaveManager.saveExists()) {
            g2.setFont(new Font("SansSerif", Font.BOLD, 14));
            g2.setColor(new Color(110, 215, 255));
            drawCentered(g2, "Press [L] to Continue Saved Progress", w, by + 334);
        }
    }

    private void renderHelpOverlay(Graphics2D g2, int w, int h) {
        g2.setColor(new Color(8, 10, 16, 200));
        g2.fillRect(0, 0, w, h);

        int bw = 680, bh = 515;
        int bx = (w - bw) / 2;
        int by = (h - bh) / 2;
        g2.setColor(new Color(18, 24, 34, 248));
        g2.fillRoundRect(bx, by, bw, bh, 18, 18);
        g2.setColor(new Color(110, 220, 255));
        g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(bx, by, bw, bh, 18, 18);

        g2.setFont(new Font("SansSerif", Font.BOLD, 24));
        g2.setColor(new Color(255, 212, 68));
        g2.drawString("IRON TITAN GYM — PLAYER GUIDE", bx + 28, by + 44);

        String[] lines = {
                "CAMERA & MOVEMENT:",
                "  V .......................... Toggle FPP (First-Person 3D) / TPP (Top-Down)",
                "  WASD / Arrow Keys .......... Walk (or Turn Left/Right & Mouse Look in FPP)",
                "  SPACE (Free-Roam) .......... Quick Dash / Dodge Step",
                "  B .......................... Flex / Taunt Pose (+Pump & crowd reactions)",
                "  E / T / F .................. Use Equipment / Talk to Member / Quick Spar",
                "",
                "WORKOUT MINI-GAME & BENCH PRESS AGGRESSION:",
                "  SPACE / Left Click ......... Perform rep (Gold/Green zone = bonus gains!)",
                "  1 - 4 ...................... Switch exercise on multi-exercise machines",
                "  E / ESC .................... Finish set and step off equipment",
                "",
                "REAL-TIME GYM COMBAT & PRO GEAR:",
                "  J / Left Click ............. Light Punch Combo (scales with Arms & Chest)",
                "  K / Right Click ............ Heavy Kick / Strike (scales with Legs & Back)",
                "  L / Shift .................. Hold Guard / Block (reduces damage)",
                "  U .......................... Titan Special Slam (costs 50% Pump Meter)",
                "  Shake Bar [E] .............. Buy Shakes, Pre-Workout & permanent Gear!",
                "",
                "Press [H], [ESC], or Click anywhere to return to the gym."
        };
        g2.setFont(new Font("Monospaced", Font.PLAIN, 13));
        g2.setColor(new Color(216, 226, 240));
        int ly = by + 84;
        for (String line : lines) {
            g2.drawString(line, bx + 28, ly);
            ly += 20;
        }
    }

    private void drawCentered(Graphics2D g2, String text, int containerW, int y) {
        int tw = g2.getFontMetrics().stringWidth(text);
        g2.drawString(text, (containerW - tw) / 2, y);
    }
}
