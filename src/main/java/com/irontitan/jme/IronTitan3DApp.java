package com.irontitan.jme;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymEquipmentRegistry.EquipmentStation;
import com.irontitan.jme.GymVisualPipeline.QualityLevel;
import com.irontitan.jme.cafe.CafeSystem;
import com.irontitan.jme.challenge.ChallengeManager;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAssetManager;
import com.irontitan.jme.character.CharacterModelFactory;
import com.irontitan.jme.character.NpcManager;
import com.irontitan.jme.character.NpcManager.NpcAgent;
import com.irontitan.jme.env.GymAmbientAudioSystem;
import com.irontitan.jme.env.GymDetailsBuilder;
import com.irontitan.jme.env.PlanarMirrorSystem;
import com.irontitan.jme.exercise.ExerciseInteractionManager;
import com.irontitan.jme.exercise.ExerciseInteractionManager.StationBinding;
import com.irontitan.jme.npc.GymActivitySpot;
import com.irontitan.jme.npc.NpcConfig;
import com.irontitan.jme.npc.NpcDebugOverlay;
import com.irontitan.jme.npc.NpcDialogueUI;
import com.irontitan.jme.npc.NpcDialogueUI.Phase5DialogueCallbacks;
import com.irontitan.jme.tasks.GymTaskManager;
import com.irontitan.jme.tasks.GymTaskType;
import com.irontitan.model.CharacterStats;
import com.jme3.app.SimpleApplication;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.material.TechniqueDef;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Quad;
import com.jme3.system.AppSettings;
import com.jme3.texture.Image;
import com.jme3.util.BufferUtils;
import com.jme3.util.TangentBinormalGenerator;

import javax.imageio.ImageIO;
import java.awt.DisplayMode;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.List;

/**
 * Iron Titan Gym 3D — Phase 2 Commercial Bodybuilding Facility:
 * Full architectural gym interior, PBR materials & IBL LightProbe, real-time planar mirrors,
 * commercial strength & free-weight equipment, reception & locker room, ambient spatial audio,
 * and preserved Phase 1 gameplay, character systems, exercises, and cinematics.
 */
public class IronTitan3DApp extends SimpleApplication {

    // 1800 x 1160 2D world mapped at 50 px = 1 meter -> 36.0m x 23.2m
    public static final float GYM_WIDTH = 36.0f;
    public static final float GYM_DEPTH = 23.2f;

    private BitmapText fpsText;
    private BitmapText statusText;
    private BitmapText promptText;
    private boolean fpsVisible = true;
    private float fpsTimer = 0f;
    private int frameCount = 0;
    private float statusClearTimer = 0f;
    private float warmupTimer = 3.0f;
    private float lowFpsDuration = 0f;
    private boolean loggedInitialFps = false;

    private Node worldSceneNode;
    private GymZoneBuilder zoneBuilder;
    private PlanarMirrorSystem mirrorSystem;
    private GymAmbientAudioSystem ambientAudio;
    private List<Node> ceilingFanRotors;
    private GymDetailsBuilder detailsBuilder;
    private float clockUpdateTimer = 0f;
    private int lastFootstepHalfCycle = 0;

    private GymCollisionWorld collisionWorld;
    private GymEquipmentRegistry equipmentRegistry;
    private CharacterStats playerStats;
    private ExerciseInteractionManager exerciseManager;
    private FemaleNpcRejectionCinematic rejectionCinematic;
    private PlayerController playerController;
    private CharacterAssetManager characterAssetManager;
    private PlayerModel playerModel;
    private NpcConfig npcConfig;
    private NpcManager npcManager;
    private NpcDialogueUI dialogueUI;
    private NpcDebugOverlay npcDebugOverlay;
    private CafeSystem cafeSystem;
    private ChallengeManager challengeManager;
    private GymTaskManager taskManager;
    private ThirdPersonCameraController cameraController;
    private GymVisualPipeline visualPipeline;

    private boolean moveFwd, moveBack, moveLeft, moveRight, sprintHeld;
    private boolean cursorCaptured = true;
    private static String verifyMode = null;
    private final java.util.ArrayDeque<ShotStep> shotQueue = new java.util.ArrayDeque<>();
    private ShotStep activeShot = null;
    private int activeShotWait = 0;
    private int verifyWarmupFrames = 0;

    private static final class ShotStep {
        final String file;
        final int waitFrames;
        final Runnable setup;

        ShotStep(String file, int waitFrames, Runnable setup) {
            this.file = file;
            this.waitFrames = waitFrames;
            this.setup = setup;
        }
    }

    public static void main(String[] args) {
        for (String arg : args) {
            if (arg.startsWith("--verify-")) {
                verifyMode = arg.substring("--verify-".length());
            }
        }
        IronTitan3DApp app = new IronTitan3DApp();
        AppSettings settings = new AppSettings(true);
        settings.setTitle("Iron Titan Gym 3D");
        int resW = 1920;
        int resH = 1080;
        if (verifyMode == null) {
            try {
                if (!GraphicsEnvironment.isHeadless()) {
                    DisplayMode dm = GraphicsEnvironment.getLocalGraphicsEnvironment()
                            .getDefaultScreenDevice().getDisplayMode();
                    if (dm != null && dm.getWidth() >= 1280 && dm.getHeight() >= 720) {
                        // Respect native display capabilities (1920x1080, 2560x1440, etc.) safely
                        resW = Math.min(dm.getWidth(), 2560);
                        resH = Math.min(dm.getHeight(), 1440);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        settings.setResolution(resW, resH);
        settings.setFrameRate(60);
        settings.setVSync(false);
        settings.setSamples(0); // Clean FXAA + SpecularAA + CAS post-pipeline (avoids integrated GPU MSAA resolve stall)
        app.setSettings(settings);
        app.setShowSettings(false);
        app.start();
    }

    @Override
    public void simpleInitApp() {
        setDisplayStatView(false);
        setDisplayFps(false);
        flyCam.setEnabled(false);
        // Single-pass PBR lighting batch size 12 cuts forward draw passes by 3x across main view + planar mirrors!
        renderManager.setPreferredLightMode(TechniqueDef.LightMode.SinglePassAndImageBased);
        renderManager.setSinglePassLightBatchSize(12);
        // Balanced modern 3D simulator perspective (48 deg FOV, optimal near/far 0.14..140m for depth precision)
        cam.setFrustumPerspective(48f, (float) cam.getWidth() / cam.getHeight(), 0.14f, 140f);
        viewPort.setBackgroundColor(new ColorRGBA(0.06f, 0.07f, 0.09f, 1.0f));
        rootNode.setShadowMode(ShadowMode.CastAndReceive);

        // World scene container (lit & reflected cleanly by PlanarMirrorSystem without mirror recursion)
        worldSceneNode = new Node("GymWorldScene");
        worldSceneNode.setShadowMode(ShadowMode.CastAndReceive);
        rootNode.attachChild(worldSceneNode);

        buildGymBaseFloor(worldSceneNode);
        zoneBuilder = new GymZoneBuilder(assetManager);
        worldSceneNode.attachChild(zoneBuilder.buildAllZones(assetManager));
        ceilingFanRotors = zoneBuilder.getCeilingFanRotors();
        detailsBuilder = zoneBuilder.getDetailsBuilder();
        detailsBuilder.updateClocks();

        // Real-time planar gym mirrors (glass quads live outside worldSceneNode -> zero recursion)
        mirrorSystem = new PlanarMirrorSystem(assetManager, renderManager, worldSceneNode);
        zoneBuilder.installPlanarMirrors(mirrorSystem);
        rootNode.attachChild(mirrorSystem.getMirrorsRoot());

        collisionWorld = new GymCollisionWorld();
        equipmentRegistry = new GymEquipmentRegistry();
        playerStats = new CharacterStats(10.0);
        playerController = new PlayerController();
        characterAssetManager = new CharacterAssetManager(assetManager);
        CharacterModelFactory characterFactory = new CharacterModelFactory(characterAssetManager);
        playerModel = new PlayerModel(characterFactory);
        worldSceneNode.attachChild(playerModel.getNode());
        exerciseManager = new ExerciseInteractionManager(assetManager, zoneBuilder.getMaterials(), worldSceneNode, playerStats);
        npcConfig = new NpcConfig();
        npcManager = new NpcManager(characterFactory, assetManager, zoneBuilder.getMaterials(), worldSceneNode, collisionWorld, npcConfig);
        worldSceneNode.attachChild(npcManager.getNpcRoot());
        cameraController = new ThirdPersonCameraController();

        // Attach Dual True-HDR LightProbes & balanced indoor/outdoor lighting directly onto worldSceneNode
        visualPipeline = new GymVisualPipeline(assetManager, viewPort, worldSceneNode, settings.getSamples());
        visualPipeline.setMirrorSystem(mirrorSystem);
        npcManager.setShadowDistance(visualPipeline.getQualityLevel().getNpcShadowDistance());

        // Continuous spatial ambient gym audio (skipped during automated screenshot verification)
        ambientAudio = new GymAmbientAudioSystem();
        if (verifyMode == null) {
            ambientAudio.start();
        }

        setupHud();
        rejectionCinematic = new FemaleNpcRejectionCinematic(
                assetManager, guiNode, settings.getWidth(), settings.getHeight());
        dialogueUI = new NpcDialogueUI(
                assetManager, guiNode, settings.getWidth(), settings.getHeight());
        npcDebugOverlay = new NpcDebugOverlay(
                assetManager, guiNode, worldSceneNode, settings.getWidth(), settings.getHeight());
        // Phase 5 Interactive Gameplay Systems (Cafe, Fitness Challenges, Optional Gym Tasks)
        cafeSystem = new CafeSystem(
                assetManager, guiNode, npcManager.getReservations(), settings.getWidth(), settings.getHeight());
        challengeManager = new ChallengeManager(
                assetManager, guiNode, exerciseManager, npcManager, playerStats, settings.getWidth(), settings.getHeight());
        taskManager = new GymTaskManager(
                assetManager, zoneBuilder.getMaterials(), worldSceneNode, guiNode,
                exerciseManager, npcManager, playerStats, settings.getWidth(), settings.getHeight());
        setupInput();
        setCursorCaptured(true);
        if (verifyMode != null) {
            planVerification(verifyMode);
        }
    }

    @Override
    public void simpleUpdate(float tpf) {
        float dt = Math.min(tpf, 0.05f);

        boolean inCinematic = rejectionCinematic.isActive();
        boolean inDialogue = dialogueUI != null && dialogueUI.isOpen();
        boolean inCafeMenu = cafeSystem != null && cafeSystem.isMenuOpen();
        boolean inCafeSeat = cafeSystem != null && cafeSystem.isSeated();
        boolean inChallengeMenu = challengeManager != null && challengeManager.isMenuOpen();
        boolean wipingBench = taskManager != null && taskManager.isWipingBench();
        boolean exercising = exerciseManager.isActive();
        boolean modalOpen = inDialogue || inCafeMenu || inChallengeMenu;

        if (!inCinematic && !exercising && !modalOpen && !inCafeSeat && !wipingBench) {
            playerController.update(
                    dt,
                    moveFwd, moveBack, moveLeft, moveRight,
                    sprintHeld,
                    cameraController.isFirstPerson(),
                    cameraController.getYaw(),
                    collisionWorld
            );
            updateFootstepAudio();
        }

        if (inCinematic) {
            rejectionCinematic.update(dt, playerController, playerModel, npcManager, cam,
                    cameraController.isFirstPerson(), collisionWorld, verifyMode == null);
        } else {
            String repMsg = exerciseManager.update(dt, playerController, playerModel);
            if (repMsg != null) {
                setStatus(repMsg);
            }
            if (cafeSystem != null) {
                String cafeMsg = cafeSystem.update(dt, playerController, playerModel, playerStats);
                if (cafeMsg != null) {
                    setStatus(cafeMsg);
                }
            }
            if (challengeManager != null) {
                String chMsg = challengeManager.update(dt);
                if (chMsg != null) {
                    setStatus(chMsg);
                }
            }
            if (taskManager != null) {
                String taskMsg = taskManager.update(dt);
                if (taskMsg != null) {
                    setStatus(taskMsg);
                }
            }
            if (verifyMode == null) {
                cameraController.update(cam, playerController.getPosition(), collisionWorld, dt);
            }
        }

        if (promptText != null) {
            if (inCinematic || modalOpen) {
                promptText.setText("");
            } else if (exercising) {
                promptText.setText(exerciseManager.getPromptHint(playerController.getPosition()));
            } else if (inCafeSeat) {
                promptText.setText(cafeSystem.getPromptHint(playerController.getPosition()));
            } else {
                promptText.setText(computeInteractionPrompt(playerController.getPosition()));
            }
        }

        playerModel.updateVisual(playerController, cameraController.isFirstPerson(),
                exercising || inCinematic || inCafeSeat, dt);
        npcManager.update(dt, collisionWorld, playerController.getPosition(), exercising, exerciseManager.getActiveStationName());

        // Animate commercial glass entrance doors smoothly as NPCs enter & exit
        if (zoneBuilder != null) {
            zoneBuilder.setEntranceDoorOpenAmount(npcManager.getEntranceDoorOpenAmount());
        }

        // Update subtle nearby NPC ambient conversation subtitles & developer debug overlay
        if (dialogueUI != null) {
            dialogueUI.updateAmbientSubtitle(npcManager, inCinematic || exercising || modalOpen);
        }
        if (npcDebugOverlay != null) {
            npcDebugOverlay.update(dt, npcManager, playerController.getPosition());
        }

        // Animate commercial ceiling fans gently & update live gym wall clocks
        if (ceilingFanRotors != null) {
            for (Node rotor : ceilingFanRotors) {
                rotor.rotate(0f, dt * 0.90f, 0f);
            }
        }
        clockUpdateTimer += dt;
        if (clockUpdateTimer >= 0.25f && detailsBuilder != null) {
            clockUpdateTimer = 0f;
            detailsBuilder.updateClocks();
        }

        // Update spatial ambient audio listener, nearby conversation murmur & real-time planar mirrors
        if (ambientAudio != null) {
            ambientAudio.updateListener(playerController.getPosition(), cameraController.getYaw());
            ambientAudio.setNearbyConversationCount(npcManager.getNearbyTalkingPairs());
        }

        if (verifyMode != null) {
            runVerifyQueue();
        }

        if (mirrorSystem != null) {
            mirrorSystem.update(cam);
        }

        if (statusClearTimer > 0f) {
            statusClearTimer -= dt;
            if (statusClearTimer <= 0f && statusText != null) {
                statusText.setText("");
            }
        }

        if (warmupTimer > 0f) {
            warmupTimer -= dt;
        }

        frameCount++;
        fpsTimer += tpf;
        if (fpsTimer >= 0.25f) {
            int fps = Math.round(frameCount / fpsTimer);
            if (!loggedInitialFps && warmupTimer <= 0f) {
                loggedInitialFps = true;
                System.out.println("INFO: Measured FPS: " + fps);
            }
            if (fpsVisible && fpsText != null) {
                int energyPct = (int) Math.round(playerStats.getEnergy());
                String zoneTag = GymCollisionWorld.isOutdoors(playerController.getPosition().z) ? "Outdoor Park" : "Indoor Gym";
                fpsText.setText("FPS: " + fps
                        + " | Quality [F4]: " + visualPipeline.getQualityLevel().getLabel()
                        + " | Cash: $" + playerStats.getCash()
                        + " | Energy: " + energyPct
                        + " | Lv " + playerStats.getLevel()
                        + " | " + zoneTag);
            }
            if (verifyMode == null && warmupTimer <= 0f
                    && visualPipeline.getQualityLevel() == QualityLevel.HIGH && fps < 28) {
                lowFpsDuration += fpsTimer;
                if (lowFpsDuration >= 4.0f) {
                    visualPipeline.setQualityLevel(QualityLevel.MEDIUM);
                    npcManager.setShadowDistance(visualPipeline.getQualityLevel().getNpcShadowDistance());
                    setStatus("Auto-switched to Medium Quality (F4) for smoother FPS");
                    lowFpsDuration = 0f;
                }
            } else {
                lowFpsDuration = 0f;
            }
            frameCount = 0;
            fpsTimer = 0f;
        }
    }

    private void updateFootstepAudio() {
        if (!playerController.isMoving() || verifyMode != null) {
            return;
        }
        int stepIndex = (int) (playerController.getWalkCycle() / FastMath.PI);
        if (stepIndex != lastFootstepHalfCycle) {
            lastFootstepHalfCycle = stepIndex;
            Vector3f p = playerController.getPosition();
            boolean outdoorConcrete = GymCollisionWorld.isOutdoors(p.z)
                    && (p.x < -11.4f || p.x > 4.4f || p.z > -13.0f || p.z < -23.0f);
            // Hard flooring in Reception stone, Recovery wood, Locker tile, or Outdoor concrete border; rubber/turf elsewhere
            boolean inReception = (p.x >= -4.65f && p.x <= 3.65f && p.z <= -7.35f && p.z >= -11.6f);
            boolean inLoungeOrLocker = (p.x >= -5.20f && p.x <= 5.40f && p.z >= -0.20f);
            SoundFX.playFootstep(inReception || inLoungeOrLocker || outdoorConcrete, playerController.isSprinting());
        }
    }

    private void setupHud() {
        guiFont = assetManager.loadFont("Interface/Fonts/Default.fnt");

        // Sleek translucent dark pills guarantee 100% readable HUD typography against any bright sky/floor
        Material hudPillMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        hudPillMat.setColor("Color", new ColorRGBA(0.04f, 0.05f, 0.07f, 0.62f));
        hudPillMat.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);

        Geometry topPill = new Geometry("HudTopBacking", new Quad(680f, 28f));
        topPill.setMaterial(hudPillMat);
        topPill.setLocalTranslation(6f, settings.getHeight() - 34f, -1f);
        guiNode.attachChild(topPill);

        Geometry botPill = new Geometry("HudBottomBacking", new Quad(940f, 56f));
        botPill.setMaterial(hudPillMat);
        botPill.setLocalTranslation(6f, 6f, -1f);
        guiNode.attachChild(botPill);

        fpsText = new BitmapText(guiFont);
        fpsText.setSize(guiFont.getCharSet().getRenderedSize());
        fpsText.setColor(new ColorRGBA(0.55f, 0.96f, 0.64f, 1f));
        fpsText.setText("FPS: --");
        fpsText.setLocalTranslation(14f, settings.getHeight() - 12f, 0f);
        guiNode.attachChild(fpsText);

        statusText = new BitmapText(guiFont);
        statusText.setSize(guiFont.getCharSet().getRenderedSize());
        statusText.setColor(new ColorRGBA(0.98f, 0.88f, 0.44f, 1f));
        statusText.setText("WASD Move | E Interact/Cafe/Workout | C Challenges | R Drink | V View | F4 Quality | F6 Debug | Esc Cursor");
        statusText.setLocalTranslation(14f, 28f, 0f);
        guiNode.attachChild(statusText);
        statusClearTimer = 5.0f;

        promptText = new BitmapText(guiFont);
        promptText.setSize(guiFont.getCharSet().getRenderedSize());
        promptText.setColor(new ColorRGBA(0.48f, 0.92f, 1.0f, 1f));
        promptText.setText("");
        promptText.setLocalTranslation(14f, 54f, 0f);
        guiNode.attachChild(promptText);
    }

    private void setStatus(String msg) {
        if (statusText != null) {
            statusText.setText(msg);
            statusClearTimer = 2.5f;
        }
    }

    private void setCursorCaptured(boolean captured) {
        cursorCaptured = captured;
        inputManager.setCursorVisible(!captured);
    }

    private void setupInput() {
        if (inputManager.hasMapping(SimpleApplication.INPUT_MAPPING_EXIT)) {
            inputManager.deleteMapping(SimpleApplication.INPUT_MAPPING_EXIT);
        }

        inputManager.addMapping("MoveFwd", new KeyTrigger(KeyInput.KEY_W), new KeyTrigger(KeyInput.KEY_UP));
        inputManager.addMapping("MoveBack", new KeyTrigger(KeyInput.KEY_S), new KeyTrigger(KeyInput.KEY_DOWN));
        inputManager.addMapping("MoveLeft", new KeyTrigger(KeyInput.KEY_A), new KeyTrigger(KeyInput.KEY_LEFT));
        inputManager.addMapping("MoveRight", new KeyTrigger(KeyInput.KEY_D), new KeyTrigger(KeyInput.KEY_RIGHT));
        inputManager.addMapping("Sprint", new KeyTrigger(KeyInput.KEY_LSHIFT), new KeyTrigger(KeyInput.KEY_RSHIFT));
        inputManager.addMapping("Dash", new KeyTrigger(KeyInput.KEY_SPACE));

        inputManager.addMapping("ToggleView", new KeyTrigger(KeyInput.KEY_V));
        inputManager.addMapping("ToggleCursor", new KeyTrigger(KeyInput.KEY_ESCAPE));
        inputManager.addMapping("ToggleFps", new KeyTrigger(KeyInput.KEY_F3));
        inputManager.addMapping("ToggleQuality", new KeyTrigger(KeyInput.KEY_F4));
        inputManager.addMapping("ToggleNpcDebug", new KeyTrigger(KeyInput.KEY_F6));

        inputManager.addMapping("Choice1", new KeyTrigger(KeyInput.KEY_1));
        inputManager.addMapping("Choice2", new KeyTrigger(KeyInput.KEY_2));
        inputManager.addMapping("Choice3", new KeyTrigger(KeyInput.KEY_3));
        inputManager.addMapping("Choice4", new KeyTrigger(KeyInput.KEY_4));
        inputManager.addMapping("Choice5", new KeyTrigger(KeyInput.KEY_5));
        inputManager.addMapping("Choice6", new KeyTrigger(KeyInput.KEY_6));
        inputManager.addMapping("DrinkSip", new KeyTrigger(KeyInput.KEY_R));
        inputManager.addMapping("OpenChallenges", new KeyTrigger(KeyInput.KEY_C));
        inputManager.addMapping("CycleCategory", new KeyTrigger(KeyInput.KEY_TAB));

        inputManager.addMapping("LookLeft", new MouseAxisTrigger(MouseInput.AXIS_X, true));
        inputManager.addMapping("LookRight", new MouseAxisTrigger(MouseInput.AXIS_X, false));
        inputManager.addMapping("LookUp", new MouseAxisTrigger(MouseInput.AXIS_Y, false));
        inputManager.addMapping("LookDown", new MouseAxisTrigger(MouseInput.AXIS_Y, true));

        inputManager.addMapping("UseEquipment", new KeyTrigger(KeyInput.KEY_E));
        inputManager.addMapping("Flex", new KeyTrigger(KeyInput.KEY_B));
        inputManager.addMapping("Talk", new KeyTrigger(KeyInput.KEY_T));
        inputManager.addMapping("FightLight", new KeyTrigger(KeyInput.KEY_J));
        inputManager.addMapping("FightHeavy", new KeyTrigger(KeyInput.KEY_K));
        inputManager.addMapping("FightBlock", new KeyTrigger(KeyInput.KEY_L));
        inputManager.addMapping("FightSpecial", new KeyTrigger(KeyInput.KEY_U));
        inputManager.addMapping("ToggleSound", new KeyTrigger(KeyInput.KEY_M));
        inputManager.addMapping("ToggleGuide", new KeyTrigger(KeyInput.KEY_H));

        inputManager.addListener((ActionListener) (name, isPressed, tpf) -> {
            switch (name) {
                case "MoveFwd" -> moveFwd = isPressed;
                case "MoveBack" -> moveBack = isPressed;
                case "MoveLeft" -> moveLeft = isPressed;
                case "MoveRight" -> moveRight = isPressed;
                case "Sprint" -> sprintHeld = isPressed;
                case "Dash" -> {
                    if (isPressed && !isPlayerActivityLocked()) {
                        if (playerController.triggerDash(moveFwd, moveBack, moveLeft, moveRight, cameraController.getYaw())) {
                            SoundFX.playDash();
                        }
                    }
                }
                case "ToggleView" -> {
                    if (isPressed && !isAnyModalOpen()) {
                        cameraController.toggleFirstPerson();
                        setStatus(cameraController.isFirstPerson() ? "First-Person View (V)" : "Third-Person View (V)");
                    }
                }
                case "ToggleCursor" -> {
                    if (isPressed) {
                        if (dialogueUI.isOpen()) {
                            dialogueUI.closeDialogue(npcManager);
                            setStatus("Ended conversation.");
                        } else if (cafeSystem != null && cafeSystem.isMenuOpen()) {
                            cafeSystem.closeMenu();
                            setStatus("Left Recovery Cafe counter.");
                        } else if (challengeManager != null && challengeManager.isMenuOpen()) {
                            challengeManager.closeMenu();
                            setStatus("Closed Fitness Challenges.");
                        } else if (challengeManager != null && challengeManager.isChallengeActive()) {
                            String msg = challengeManager.forfeitChallenge();
                            if (msg != null) setStatus(msg);
                        } else if (cafeSystem != null && cafeSystem.isSeated()) {
                            String msg = cafeSystem.standUp();
                            if (msg != null) setStatus(msg);
                        } else {
                            setCursorCaptured(!cursorCaptured);
                            setStatus(cursorCaptured ? "Cursor Captured" : "Cursor Released (Press Esc to resume)");
                        }
                    }
                }
                case "ToggleFps" -> {
                    if (isPressed) {
                        fpsVisible = !fpsVisible;
                        if (fpsVisible) {
                            guiNode.attachChild(fpsText);
                        } else {
                            fpsText.removeFromParent();
                        }
                    }
                }
                case "ToggleQuality" -> {
                    if (isPressed) {
                        QualityLevel next = visualPipeline.cycleQuality();
                        npcManager.setShadowDistance(next.getNpcShadowDistance());
                        setStatus("Graphics Quality [F4]: " + next.getLabel());
                    }
                }
                case "ToggleNpcDebug" -> {
                    if (isPressed) {
                        boolean on = npcDebugOverlay.toggle(npcManager, playerController.getPosition());
                        setStatus("NPC Developer Debug [F6]: " + (on ? "ON" : "OFF"));
                    }
                }
                case "Choice1" -> handleMenuChoiceKey(isPressed, 1);
                case "Choice2" -> handleMenuChoiceKey(isPressed, 2);
                case "Choice3" -> handleMenuChoiceKey(isPressed, 3);
                case "Choice4" -> handleMenuChoiceKey(isPressed, 4);
                case "Choice5" -> handleMenuChoiceKey(isPressed, 5);
                case "Choice6" -> handleMenuChoiceKey(isPressed, 6);
                case "DrinkSip" -> {
                    if (isPressed && cafeSystem != null && !isAnyModalOpen() && !exerciseManager.isActive() && !rejectionCinematic.isActive()) {
                        String msg = cafeSystem.triggerSip(playerModel, playerStats);
                        if (msg != null) {
                            setStatus(msg);
                        } else {
                            setStatus("[R] Order a drink at the Recovery Cafe first!");
                        }
                    }
                }
                case "OpenChallenges" -> {
                    if (isPressed && challengeManager != null && !isPlayerActivityLocked()) {
                        challengeManager.openMenu(null);
                    }
                }
                case "CycleCategory" -> {
                    if (isPressed && challengeManager != null && challengeManager.isMenuOpen()) {
                        challengeManager.cycleCategory();
                    }
                }
                case "UseEquipment" -> {
                    if (isPressed) {
                        handleUniversalInteract();
                    }
                }
                case "Flex" -> {
                    if (isPressed && !isPlayerActivityLocked()) {
                        playerModel.triggerAction(AnimState.FLEXING, 1.5f);
                        SoundFX.playFlex();
                        setStatus("[B] Flexing!");
                    }
                }
                case "Talk" -> {
                    if (isPressed && !exerciseManager.isActive() && !rejectionCinematic.isActive()
                            && !(cafeSystem != null && cafeSystem.isBusy())
                            && !(challengeManager != null && challengeManager.isMenuOpen())) {
                        if (dialogueUI.isOpen()) {
                            dialogueUI.closeDialogue(npcManager);
                        } else {
                            NpcAgent npc = npcManager.findNearestNpc(playerController.getPosition(), 3.6f);
                            if (npc != null) {
                                startDialogueWith(npc);
                            } else {
                                setStatus("[T] Move closer to a gym member to talk.");
                            }
                        }
                    }
                }
                case "FightLight" -> {
                    if (isPressed && !isPlayerActivityLocked()) {
                        playerModel.triggerAction(AnimState.PUNCHING, 0.55f);
                        SoundFX.playPunch();
                        setStatus("[J] Light Punch!");
                    }
                }
                case "FightHeavy" -> {
                    if (isPressed && !isPlayerActivityLocked()) {
                        playerModel.triggerAction(AnimState.KICKING, 0.65f);
                        SoundFX.playHeavyHit();
                        setStatus("[K] Heavy Kick!");
                    }
                }
                case "FightBlock" -> {
                    if (isPressed && !isPlayerActivityLocked()) {
                        playerModel.triggerAction(AnimState.BLOCKING, 0.8f);
                        SoundFX.playBlock();
                        setStatus("[L] Guard Block!");
                    }
                }
                case "FightSpecial" -> {
                    if (isPressed && !isPlayerActivityLocked()) {
                        playerModel.triggerAction(AnimState.SHOULDER_PRESS, 1.0f);
                        SoundFX.playPlateClang();
                        setStatus("[U] Special Move!");
                    }
                }
                case "ToggleSound" -> {
                    if (isPressed) {
                        SoundFX.toggleMute();
                        setStatus("[M] Sound: " + (SoundFX.isMuted() ? "Muted" : "On"));
                    }
                }
                case "ToggleGuide" -> {
                    if (isPressed) {
                        setStatus("WASD Move | E Interact/Cafe/Workout | C Challenges | R Drink | 1-6 Choose | Tab Category | V View | Esc Close");
                    }
                }
                default -> {}
            }
        }, "MoveFwd", "MoveBack", "MoveLeft", "MoveRight", "Sprint", "Dash",
                "ToggleView", "ToggleCursor", "ToggleFps", "ToggleQuality", "ToggleNpcDebug",
                "Choice1", "Choice2", "Choice3", "Choice4", "Choice5", "Choice6",
                "DrinkSip", "OpenChallenges", "CycleCategory",
                "UseEquipment", "Flex", "Talk", "FightLight", "FightHeavy",
                "FightBlock", "FightSpecial", "ToggleSound", "ToggleGuide");

        inputManager.addListener((AnalogListener) (name, value, tpf) -> {
            if (!cursorCaptured || isAnyModalOpen()) {
                return;
            }
            switch (name) {
                case "LookLeft" -> cameraController.onMouseLook(-value, 0f);
                case "LookRight" -> cameraController.onMouseLook(value, 0f);
                case "LookUp" -> cameraController.onMouseLook(0f, -value);
                case "LookDown" -> cameraController.onMouseLook(0f, value);
                default -> {}
            }
        }, "LookLeft", "LookRight", "LookUp", "LookDown");
    }

    private boolean isAnyModalOpen() {
        return (dialogueUI != null && dialogueUI.isOpen())
                || (cafeSystem != null && cafeSystem.isMenuOpen())
                || (challengeManager != null && challengeManager.isMenuOpen());
    }

    private boolean isPlayerActivityLocked() {
        return isAnyModalOpen()
                || exerciseManager.isActive()
                || rejectionCinematic.isActive()
                || (cafeSystem != null && cafeSystem.isSeated())
                || (taskManager != null && taskManager.isWipingBench());
    }

    private void handleMenuChoiceKey(boolean isPressed, int choiceNum) {
        if (!isPressed) {
            return;
        }
        if (dialogueUI.isOpen()) {
            dialogueUI.handleChoice(choiceNum, npcManager, playerStats, new Phase5DialogueCallbacks() {
                @Override
                public void onInstagramTrigger(NpcAgent femaleNpc) {
                    if (femaleNpc != null) {
                        rejectionCinematic.start(femaleNpc, playerController, playerModel, npcManager, collisionWorld);
                    }
                }

                @Override
                public void onOfferHelpTask(NpcAgent trainerNpc) {
                    if (taskManager != null && trainerNpc != null) {
                        String msg = taskManager.startTaskFromTrainer(trainerNpc.getDefinition().getId());
                        if (msg != null) setStatus(msg);
                    }
                }

                @Override
                public void onStartChallenge(NpcAgent rivalNpc) {
                    if (challengeManager != null) {
                        challengeManager.openMenu(rivalNpc != null ? rivalNpc.getDefinition().getId() : null);
                    }
                }

                @Override
                public void onOpenCafeMenu() {
                    if (cafeSystem != null) {
                        cafeSystem.openMenu(playerController, playerStats);
                    }
                }
            });
            return;
        }
        if (cafeSystem != null && cafeSystem.isMenuOpen()) {
            String msg = cafeSystem.handleMenuChoice(choiceNum, playerStats, playerModel);
            if (msg != null) {
                npcManager.notifyBaristaOfOrder();
                setStatus(msg);
            }
            return;
        }
        if (challengeManager != null && challengeManager.isMenuOpen()) {
            if (cafeSystem != null && cafeSystem.isHoldingDrink()) {
                cafeSystem.clearDrinkProp();
            }
            String msg = challengeManager.handleMenuSelection(choiceNum, playerController, playerModel);
            if (msg != null) {
                setStatus(msg);
            }
        }
    }

    private void startDialogueWith(NpcAgent npc) {
        if (npc == null || isPlayerActivityLocked()) {
            return;
        }
        playerController.facePoint(npc.getPosition());
        boolean holdingDrink = cafeSystem != null && cafeSystem.isHoldingDrink();
        dialogueUI.openDialogue(npc, playerController.getPosition(), npcManager, playerStats, holdingDrink);
    }

    /**
     * Prevents adjacent empty cafe chairs or the cafe counter from hijacking [E] when the player
     * is standing directly next to a gym member (e.g. a female NPC seated or hanging out in the lounge).
     */
    private NpcAgent findCloseMemberOverridingCafe(Vector3f playerPos) {
        if (cafeSystem == null || cafeSystem.isHoldingDrink()) {
            return null;
        }
        NpcAgent closeNpc = npcManager.findNearestNpc(playerPos, 1.90f);
        if (closeNpc == null || closeNpc.getDefinition().getNpcRole() == com.irontitan.jme.npc.NpcRole.RECEPTIONIST) {
            return null;
        }
        float npcDist = closeNpc.getPosition().distance(playerPos);
        GymActivitySpot seat = cafeSystem.findNearestAvailableSeat(playerPos);
        float seatDist = seat != null ? seat.getActivePos().distance(playerPos) : Float.MAX_VALUE;
        float counterDist = CafeSystem.CAFE_COUNTER_POS.distance(playerPos);
        if (npcDist < seatDist && npcDist < counterDist - 0.15f) {
            return closeNpc;
        }
        return null;
    }

    private String computeInteractionPrompt(Vector3f playerPos) {
        // 1. Active Gym Task physical pickup / dropoff / cleaning prompt takes top priority when standing on objective!
        if (taskManager != null) {
            String taskPrompt = taskManager.getPromptHint(playerPos);
            if (!taskPrompt.isEmpty()) {
                return taskPrompt;
            }
        }

        // 2. Recovery Cafe Counter / Barista Sofia / Unoccupied Cafe Seat
        //    (Yields to a closer non-staff gym member standing/sitting right next to the player when not holding a drink)
        NpcAgent closeMemberNearCafe = findCloseMemberOverridingCafe(playerPos);
        if (closeMemberNearCafe != null) {
            String roleHint = closeMemberNearCafe.getDefinition().getNpcRole().getLabel();
            if (closeMemberNearCafe.getDefinition().getNpcRole() == com.irontitan.jme.npc.NpcRole.TRAINER) {
                return "Press [E] to Talk / Help Trainer (" + closeMemberNearCafe.getDefinition().getDisplayName() + ")";
            }
            return "Press [E] to Talk to " + closeMemberNearCafe.getDefinition().getDisplayName() + " (" + roleHint + ")";
        }
        if (cafeSystem != null) {
            String cafePrompt = cafeSystem.getPromptHint(playerPos);
            if (!cafePrompt.isEmpty()) {
                return cafePrompt;
            }
        }

        // 3. Fitness Challenge Kiosk Board
        if (challengeManager != null && challengeManager.isNearKiosk(playerPos)) {
            return challengeManager.getPromptHint(playerPos);
        }

        // 4. Interactive Exercise Station (Indoor & Outdoor Street Workout!) — checks NPC occupancy cleanly
        StationBinding exStation = exerciseManager.findNearestStationPublic(playerPos);
        if (exStation != null) {
            String occupantId = npcManager.getReservations().getNpcOccupantForSceneNode(exStation.getNodeName());
            if (occupantId != null) {
                NpcAgent occ = npcManager.findAgentById(occupantId);
                if (occ != null) {
                    return "[Press E to Talk] " + occ.getDefinition().getDisplayName()
                            + " (Using " + exStation.getType().getDisplayName() + ")";
                }
            }
        }

        // 5. Nearest NPC vs Interactive Exercise Station distance check
        NpcAgent nearestNpc = npcManager.findNearestNpc(playerPos, npcConfig.playerInteractDistance);
        float npcDist = nearestNpc != null ? nearestNpc.getPosition().distance(playerPos) : Float.MAX_VALUE;
        float equipDist = exStation != null ? exStation.getPosition().distance(playerPos) : Float.MAX_VALUE;

        if (nearestNpc != null && (npcDist <= equipDist + 0.25f || npcDist <= 2.15f)) {
            String roleHint = nearestNpc.getDefinition().getNpcRole().getLabel();
            if ("sofia_barista".equals(nearestNpc.getDefinition().getId())) {
                return "Press [E] to Order Drink or Talk to Sofia (Cafe Barista)";
            }
            if (nearestNpc.getDefinition().getNpcRole() == com.irontitan.jme.npc.NpcRole.TRAINER) {
                return "Press [E] to Talk / Help Trainer (" + nearestNpc.getDefinition().getDisplayName() + ")";
            }
            return "Press [E] to Talk to " + nearestNpc.getDefinition().getDisplayName() + " (" + roleHint + ")";
        }

        String exHint = exerciseManager.getPromptHint(playerPos);
        if (exHint != null && !exHint.isEmpty()) {
            return exHint;
        }

        EquipmentStation regStation = equipmentRegistry.findNearest(playerPos);
        if (regStation != null) {
            return "Press [E] to Use " + regStation.getName();
        }
        return "";
    }

    private void handleUniversalInteract() {
        if (rejectionCinematic.isActive() || (taskManager != null && taskManager.isWipingBench())) {
            return;
        }
        if (dialogueUI.isOpen()) {
            setStatus("Press [1-6] to select a reply, or [Esc] to end conversation.");
            return;
        }
        if (cafeSystem != null && cafeSystem.isMenuOpen()) {
            setStatus("Press [1-6] to order a drink, or [Esc] to close Cafe Menu.");
            return;
        }
        if (challengeManager != null && challengeManager.isMenuOpen()) {
            setStatus("Press [1-4] to start a challenge, [Tab] to switch category, or [Esc] to close.");
            return;
        }
        if (exerciseManager.isActive()) {
            String msg = exerciseManager.handleInteract(playerController, playerModel);
            if (msg != null) {
                setStatus(msg);
            }
            return;
        }
        if (cafeSystem != null && cafeSystem.isSeated()) {
            String msg = cafeSystem.standUp();
            if (msg != null) {
                setStatus(msg);
            }
            return;
        }

        Vector3f playerPos = playerController.getPosition();

        // 1. Active Gym Task physical pickup / dropoff / cleaning interaction
        if (taskManager != null) {
            if (cafeSystem != null && cafeSystem.isHoldingDrink() && !taskManager.getPromptHint(playerPos).isEmpty()) {
                cafeSystem.clearDrinkProp();
            }
            String taskMsg = taskManager.tryHandleInteract(playerController, playerModel);
            if (taskMsg != null) {
                setStatus(taskMsg);
                return;
            }
        }

        // 2. Recovery Cafe: Unoccupied seat first if holding drink or right next to seat, else Cafe Order Counter!
        //    (If player is NOT holding a drink and standing closer to a gym member than to any free seat/counter, talk to that member.)
        NpcAgent closeMemberNearCafe = findCloseMemberOverridingCafe(playerPos);
        if (closeMemberNearCafe != null) {
            startDialogueWith(closeMemberNearCafe);
            return;
        }
        if (cafeSystem != null) {
            GymActivitySpot seat = cafeSystem.findNearestAvailableSeat(playerPos);
            if (seat != null && (cafeSystem.isHoldingDrink() || seat.getActivePos().distance(playerPos) < 1.35f)) {
                String msg = cafeSystem.sitAtSeat(seat, playerController, playerModel);
                if (msg != null) {
                    setStatus(msg);
                    return;
                }
            }
            if (cafeSystem.isNearCafeCounter(playerPos)) {
                cafeSystem.openMenu(playerController, playerStats);
                return;
            }
            if (seat != null) {
                String msg = cafeSystem.sitAtSeat(seat, playerController, playerModel);
                if (msg != null) {
                    setStatus(msg);
                    return;
                }
            }
        }

        // 3. Fitness Challenge Kiosk Board
        if (challengeManager != null && challengeManager.isNearKiosk(playerPos)) {
            challengeManager.openMenu(null);
            return;
        }

        // 4. Interactive Exercise Station occupancy check
        StationBinding exStation = exerciseManager.findNearestStationPublic(playerPos);
        if (exStation != null) {
            String occupantId = npcManager.getReservations().getNpcOccupantForSceneNode(exStation.getNodeName());
            if (occupantId != null) {
                NpcAgent occ = npcManager.findAgentById(occupantId);
                if (occ != null) {
                    startDialogueWith(occ);
                    return;
                }
            }
        }

        // 5. Nearest NPC Dialogue
        NpcAgent nearestNpc = npcManager.findNearestNpc(playerPos, npcConfig.playerInteractDistance);
        float npcDist = nearestNpc != null ? nearestNpc.getPosition().distance(playerPos) : Float.MAX_VALUE;
        float equipDist = exStation != null ? exStation.getPosition().distance(playerPos) : Float.MAX_VALUE;

        if (nearestNpc != null && (npcDist <= equipDist + 0.25f || npcDist <= 2.15f)) {
            startDialogueWith(nearestNpc);
            return;
        }

        // 6. Start Interactive Exercise (Bench, Squat, Deadlift, Curl, Heavy Bag, Cardio, Street Workout!)
        if (cafeSystem != null && cafeSystem.isHoldingDrink() && exerciseManager.findNearestStationPublic(playerPos) != null) {
            cafeSystem.clearDrinkProp();
        }
        String msg = exerciseManager.handleInteract(playerController, playerModel);
        if (msg != null) {
            setStatus(msg);
        } else {
            EquipmentStation station = equipmentRegistry.findNearest(playerPos);
            if (station != null) {
                playerController.facePoint(station.getPosition());
                playerModel.triggerAction(station.getExerciseAnim(), 2.6f);
                playStationAudio(station);
                setStatus("[E] " + station.getName() + " — " + station.getExerciseAnim().name().replace('_', ' '));
            } else {
                setStatus("[E] Move closer to a gym member, cafe, challenge kiosk, or equipment.");
            }
        }
    }

    private void playStationAudio(EquipmentStation station) {
        switch (station.getAudioKind()) {
            case IRON_PLATE -> SoundFX.playPlateClang();
            case DUMBBELL -> SoundFX.playDumbbellRack();
            case CABLE_MACHINE -> SoundFX.playCableMachineSlide();
            case BENCH -> SoundFX.playBenchAdjust();
            case COMBAT -> SoundFX.playPunch();
            case LOUNGE -> SoundFX.playDrink();
            case CARDIO -> SoundFX.playRepGood();
        }
    }

    private void buildGymBaseFloor(Node parent) {
        Node gymNode = new Node("GymBaseFloor");
        float floorThickness = 0.24f;
        Box floorBox = new Box(GYM_WIDTH / 2f + 0.4f, floorThickness / 2f, GYM_DEPTH / 2f + 0.4f);
        floorBox.scaleTextureCoordinates(new Vector2f(GYM_WIDTH * 0.34f, GYM_DEPTH * 0.34f));
        GymZoneBuilder.generateFastTangents(floorBox);
        Geometry floorGeo = new Geometry("GymFloor", floorBox);
        floorGeo.setLocalTranslation(0f, -floorThickness / 2f, 0f);
        Material floorMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        floorMat.setTexture("BaseColorMap", GymTextureGenerator.createRubberMatTexture());
        floorMat.setTexture("NormalMap", GymTextureGenerator.createFloorTileNormalMap());
        floorMat.setFloat("NormalType", 1.0f);
        floorMat.setFloat("NormalScale", 0.72f);
        floorMat.setTexture("MetallicRoughnessMap", GymTextureGenerator.createRubberFloorMRMap());
        floorMat.setBoolean("AoPackedInMRMap", true);
        floorMat.setFloat("AoStrength", 0.85f);
        floorMat.setColor("BaseColor", new ColorRGBA(0.84f, 0.86f, 0.90f, 1f));
        floorMat.setFloat("Metallic", 1.0f);
        floorMat.setFloat("Roughness", 1.0f);
        floorMat.setBoolean("UseSpecularAA", true);
        floorMat.setBoolean("HorizonFade", true);
        floorGeo.setMaterial(floorMat);
        floorGeo.setShadowMode(ShadowMode.Receive);
        gymNode.attachChild(floorGeo);
        parent.attachChild(gymNode);
    }

    // ------------------------------------------------------------------
    // Automated visual verification harness (--verify-<mode> launch argument)
    // ------------------------------------------------------------------
    private void addShot(String name, int waitFrames, Runnable setup) {
        shotQueue.add(new ShotStep(name == null ? null : "build/screenshots/" + name + ".png", waitFrames, setup));
    }

    private void runVerifyQueue() {
        verifyWarmupFrames++;
        if (verifyWarmupFrames < 8) {
            return;
        }
        if (activeShot == null) {
            activeShot = shotQueue.poll();
            if (activeShot == null) {
                stop();
                return;
            }
            if (activeShot.setup != null) {
                activeShot.setup.run();
            }
            activeShotWait = activeShot.waitFrames;
        } else if (--activeShotWait <= 0) {
            if (activeShot.file != null) {
                saveCurrentFrame(activeShot.file);
            }
            activeShot = null;
        }
    }

    /** Places the camera on an orbit around a character (az = 0 is the character's front). */
    private void orbit(Vector3f pos, float yaw, float azimuth, float dist, float camY, float lookY) {
        float a = yaw + azimuth;
        cam.setLocation(new Vector3f(pos.x + FastMath.sin(a) * dist, camY, pos.z + FastMath.cos(a) * dist));
        cam.lookAt(new Vector3f(pos.x, lookY, pos.z), Vector3f.UNIT_Y);
    }

    private NpcAgent npcById(String id) {
        for (NpcAgent agent : npcManager.getAgents()) {
            if (agent.getDefinition().getId().equals(id)) {
                return agent;
            }
        }
        return null;
    }

    private void planVerification(String mode) {
        if (!"phase4".equals(mode)) {
            for (NpcAgent agent : npcManager.getAgents()) {
                agent.setPausedForCinematic(true);
            }
        }
        final Vector3f pPos = playerController.getPosition();
        final float pYaw = playerController.getFacingYaw();

        switch (mode) {
            case "phase4" -> {
                // Let the living NPC system run autonomously for ~260 frames (~4.3s) so NPCs walk,
                // mount benches/machines/treadmills/stools, start conversations, and greet at reception!
                addShot(null, 240, () -> {
                    cam.setLocation(new Vector3f(0f, 3.6f, 8.8f));
                    cam.lookAt(new Vector3f(0f, 1.0f, -4.5f), Vector3f.UNIT_Y);
                });
                // 1. Wide Living Gym Overview (Free Weights + Machines + Walking Members)
                addShot("p4_01_living_overview", 16, () -> {
                    cam.setLocation(new Vector3f(-1.2f, 3.1f, 5.2f));
                    cam.lookAt(new Vector3f(0.0f, 1.0f, -5.8f), Vector3f.UNIT_Y);
                });
                // 2. Free Weights & Bench Press / Dumbbell NPCs Actively Exercising
                addShot("p4_02_freeweights_npcs", 20, () -> {
                    cam.setLocation(new Vector3f(-7.2f, 2.2f, -2.5f));
                    cam.lookAt(new Vector3f(-12.2f, 0.95f, -7.8f), Vector3f.UNIT_Y);
                });
                // 3. Strength Machines & Trainers Coaching (NE Zone)
                addShot("p4_03_machines_and_trainers", 20, () -> {
                    cam.setLocation(new Vector3f(2.2f, 2.25f, -4.4f));
                    cam.lookAt(new Vector3f(9.2f, 1.05f, -7.6f), Vector3f.UNIT_Y);
                });
                // 4. Cardio Zone (Spin Bike / Treadmill / Stretching)
                addShot("p4_04_cardio_npcs", 20, () -> {
                    cam.setLocation(new Vector3f(-6.2f, 2.25f, 7.6f));
                    cam.lookAt(new Vector3f(-12.8f, 0.95f, 2.8f), Vector3f.UNIT_Y);
                });
                // 5. Shake Bar Cafe Stools & Recovery Lounge (Seated Drinking/Phone NPCs)
                addShot("p4_05_cafe_and_lounge", 20, () -> {
                    cam.setLocation(new Vector3f(-0.2f, 1.85f, 6.4f));
                    cam.lookAt(new Vector3f(-3.2f, 0.95f, 3.2f), Vector3f.UNIT_Y);
                });
                // 6. Receptionist Chloe + Main Entrance Doors
                addShot("p4_06_reception_chloe", 20, () -> {
                    cam.setLocation(new Vector3f(-2.6f, 1.85f, -5.6f));
                    cam.lookAt(new Vector3f(-0.4f, 1.20f, -10.5f), Vector3f.UNIT_Y);
                });
                // 7. Personal Trainer Universal [E] Dialogue UI
                addShot("p4_07_trainer_dialogue", 18, () -> {
                    NpcAgent maya = npcById("coach_maya");
                    if (maya != null) {
                        playerController.getPosition().set(maya.getPosition().x, 0f, maya.getPosition().z + 1.6f);
                        startDialogueWith(maya);
                        orbit(maya.getPosition(), maya.getFacingYaw(), 0.25f, 2.9f, 1.45f, 1.15f);
                    }
                });
                // 8. Trainer Advice Response (Select Option 1 -> Updates NPC Memory!)
                addShot("p4_08_trainer_advice_response", 14, () -> {
                    handleMenuChoiceKey(true, 1);
                });
                // 9. Female Member Dialogue UI showing Optional Preserved Instagram Option!
                addShot("p4_09_female_dialogue_instagram_opt", 18, () -> {
                    dialogueUI.closeDialogue(npcManager);
                    NpcAgent elena = npcById("elena");
                    if (elena != null) {
                        playerController.getPosition().set(elena.getPosition().x + 1.45f, 0f, elena.getPosition().z - 0.8f);
                        startDialogueWith(elena);
                        // Position camera slightly above/behind player toward Elena inside the open lounge
                        cam.setLocation(new Vector3f(elena.getPosition().x + 2.55f, 1.55f, elena.getPosition().z - 2.0f));
                        cam.lookAt(new Vector3f(elena.getPosition().x, 1.15f, elena.getPosition().z), Vector3f.UNIT_Y);
                    }
                });
                // 10. Newcomer Walking Through Swinging Open Glass Entrance Doors + Receptionist Chloe!
                addShot(null, 55, () -> {
                    dialogueUI.closeDialogue(npcManager);
                    npcManager.triggerPooledVisitorArrival();
                    cam.setLocation(new Vector3f(-1.2f, 1.85f, -6.2f));
                    cam.lookAt(new Vector3f(-3.2f, 1.25f, -11.4f), Vector3f.UNIT_Y);
                });
                addShot("p4_10_entrance_doors_arrival", 12, () -> {
                    cam.setLocation(new Vector3f(-1.2f, 1.85f, -6.2f));
                    cam.lookAt(new Vector3f(-3.2f, 1.25f, -11.4f), Vector3f.UNIT_Y);
                });
                // 11. Nearby Funny Ambient Gym Conversation Subtitle + Developer [F6] Debug Overlay
                addShot("p4_11_debug_and_ambient_chat", 22, () -> {
                    NpcAgent chad = npcById("chad");
                    NpcAgent sara = npcById("sara");
                    npcManager.previewAmbientConversation(chad, sara);
                    npcDebugOverlay.setVisible(true, npcManager, playerController.getPosition());
                    cam.setLocation(new Vector3f(-11.5f, 3.4f, 8.2f));
                    cam.lookAt(new Vector3f(1.0f, 1.1f, -4.5f), Vector3f.UNIT_Y);
                });
            }
            case "phase2" -> {
                // 1. Main Entrance & Premium Reception Area (from player spawn looking North)
                addShot("p2_01_reception", 8, () -> {
                    cam.setLocation(new Vector3f(-0.4f, 1.85f, -3.2f));
                    cam.lookAt(new Vector3f(0.1f, 1.45f, -10.8f), Vector3f.UNIT_Y);
                });
                // 2. Free Weight Area & Competition Benches + Squat Rack + Deadlift Platform
                addShot("p2_02_free_weights", 8, () -> {
                    cam.setLocation(new Vector3f(-6.8f, 2.15f, -3.2f));
                    cam.lookAt(new Vector3f(-13.2f, 1.05f, -8.8f), Vector3f.UNIT_Y);
                });
                // 3. Dumbbell Rack & West Free-Weight Mirror Reflection Close-Up (with Player visible in mirror!)
                addShot("p2_03_mirror_freeweights", 8, () -> {
                    playerController.getPosition().set(-15.8f, 0f, -6.4f);
                    cam.setLocation(new Vector3f(-12.2f, 1.65f, -5.4f));
                    cam.lookAt(new Vector3f(-17.9f, 1.35f, -7.8f), Vector3f.UNIT_Y);
                });
                // 4. Heavy Lifting Area (Deadlift Platform + Squat Rack #1 + Plate Trees)
                addShot("p2_04_heavy_lifting", 8, () -> {
                    cam.setLocation(new Vector3f(-5.2f, 1.95f, -5.6f));
                    cam.lookAt(new Vector3f(-8.8f, 0.95f, -9.4f), Vector3f.UNIT_Y);
                });
                // 5. Strength Machine Section (Lat Pulldown, Cable Row, Chest Press, Pec Deck, Cable Crossover)
                addShot("p2_05_strength_machines", 8, () -> {
                    cam.setLocation(new Vector3f(4.6f, 2.25f, -5.8f));
                    cam.lookAt(new Vector3f(12.2f, 1.15f, -8.8f), Vector3f.UNIT_Y);
                });
                // 6. Cable Crossover + East Mirror Reflection + Front Machine Row (Smith, Leg Press, Leg Ext, Shoulder Press)
                addShot("p2_06_cables_and_smith", 8, () -> {
                    cam.setLocation(new Vector3f(14.8f, 2.25f, -0.6f));
                    cam.lookAt(new Vector3f(5.8f, 1.05f, -4.4f), Vector3f.UNIT_Y);
                });
                // 7. Cardio & Functional Zone (Treadmills, Spin Bikes, Rower, Elliptical, Yoga Mats)
                addShot("p2_07_cardio_zone", 8, () -> {
                    cam.setLocation(new Vector3f(-7.2f, 2.25f, 8.2f));
                    cam.lookAt(new Vector3f(-13.8f, 0.95f, 3.0f), Vector3f.UNIT_Y);
                });
                // 8. Recovery Lounge: Upgraded Shake Bar + Real-Time Physique Mirror Reflection
                addShot("p2_08_lounge_mirror", 8, () -> {
                    playerController.getPosition().set(1.1f, 0f, 4.7f);
                    cam.setLocation(new Vector3f(-0.4f, 1.65f, 6.2f));
                    cam.lookAt(new Vector3f(0.4f, 1.15f, 2.8f), Vector3f.UNIT_Y);
                });
                // 9. Dedicated Locker Room & Changing Area (Open Archway -> Central Bench -> Lockers + Vanity Mirror)
                addShot("p2_09_locker_room", 8, () -> {
                    playerController.getPosition().set(0.0f, 0f, -0.4f);
                    cam.setLocation(new Vector3f(-0.4f, 1.85f, 5.4f));
                    cam.lookAt(new Vector3f(0.3f, 1.15f, 10.8f), Vector3f.UNIT_Y);
                });
                // 10. Locker Room Interior South-West View (Vanity Mirror Reflection + West Lockers + Changing Cubicles + Towel Rack)
                addShot("p2_10_locker_vanity", 8, () -> {
                    cam.setLocation(new Vector3f(3.0f, 1.80f, 7.6f));
                    cam.lookAt(new Vector3f(-1.2f, 1.15f, 10.4f), Vector3f.UNIT_Y);
                });
                // 11. Combat Arena (Championship Boxing Ring + Heavy Bags)
                addShot("p2_11_combat_arena", 8, () -> {
                    cam.setLocation(new Vector3f(6.0f, 2.45f, 1.6f));
                    cam.lookAt(new Vector3f(11.4f, 1.05f, 5.2f), Vector3f.UNIT_Y);
                });
                // 12. Ceiling, HVAC Ducts, Linear LEDs, Ceiling Fans & Wide Arena Overview (Player TPP Perspective)
                addShot("p2_12_ceiling_overview", 8, () -> {
                    cam.setLocation(new Vector3f(-15.2f, 2.55f, 9.8f));
                    cam.lookAt(new Vector3f(3.0f, 2.45f, -6.5f), Vector3f.UNIT_Y);
                });
                // 13. Bench Press Exercise Compatibility Check
                float bx = GymZoneBuilder.toWorldX(130);
                float bz = GymZoneBuilder.toWorldZ(140);
                addShot(null, 2, () -> {
                    playerController.getPosition().set(bx - 0.85f, 0f, bz + 0.35f);
                    exerciseManager.handleInteract(playerController, playerModel);
                });
                addShot("p2_13_bench_exercise_check", 140, () -> {
                    cam.setLocation(new Vector3f(bx + 2.5f, 1.75f, bz + 2.2f));
                    cam.lookAt(new Vector3f(bx, 0.85f, bz), Vector3f.UNIT_Y);
                });
            }
            case "posters" -> {
                addShot("poster_north_close", 6, () -> {
                    cam.setLocation(new Vector3f(-6.2f, 1.8f, -6.2f));
                    cam.lookAt(new Vector3f(-6.2f, 1.85f, -GYM_DEPTH * 0.5f), Vector3f.UNIT_Y);
                });
                addShot("poster_north_far", 6, () -> {
                    cam.setLocation(new Vector3f(0f, 3.2f, 8.5f));
                    cam.lookAt(new Vector3f(0f, 1.8f, -GYM_DEPTH * 0.5f), Vector3f.UNIT_Y);
                });
            }
            case "characters" -> {
                NpcAgent elena = npcById("elena");
                for (String[] view : new String[][]{{"front", "0"}, {"back", "3.14159"}, {"side", "1.5708"}}) {
                    final float az = Float.parseFloat(view[1]);
                    addShot("male_" + view[0], 6, () -> orbit(pPos, pYaw, az, 3.3f, 1.25f, 0.95f));
                }
                if (elena != null) {
                    for (String[] view : new String[][]{{"front", "0"}, {"back", "3.14159"}, {"side", "1.5708"}}) {
                        final float az = Float.parseFloat(view[1]);
                        addShot("female_" + view[0], 6,
                                () -> orbit(elena.getPosition(), elena.getFacingYaw(), az, 3.2f, 1.2f, 0.92f));
                    }
                }
            }
            case "phase5" -> {
                // Full Phase 5 End-to-End Visual Verification Suite across ALL new & upgraded systems!
                // 1. Deadlift Final Setup Contact (Front + Side 0cm grip verification!)
                float dlx = -7.2f, dlz = -9.4f;
                addShot(null, 2, () -> {
                    playerController.getPosition().set(dlx, 0f, dlz + 1.45f);
                    exerciseManager.handleInteract(playerController, playerModel);
                });
                addShot("p5_01_deadlift_grip_front", 28, () -> {
                    cam.setLocation(new Vector3f(dlx, 0.80f, dlz + 2.45f));
                    cam.lookAt(new Vector3f(dlx, 0.58f, dlz + 0.05f), Vector3f.UNIT_Y);
                });
                addShot("p5_02_deadlift_grip_side", 2, () -> {
                    cam.setLocation(new Vector3f(dlx - 2.10f, 0.78f, dlz + 0.30f));
                    cam.lookAt(new Vector3f(dlx, 0.58f, dlz + 0.05f), Vector3f.UNIT_Y);
                });
                addShot(null, 4, () -> exerciseManager.forceResetIdle(playerController, playerModel));

                // 2. Enhanced Recovery Cafe Environment + Barista Sofia + Cafe Menu UI!
                addShot("p5_03_cafe_menu_ui", 12, () -> {
                    playerController.getPosition().set(-3.20f, 0f, 4.10f);
                    cafeSystem.openMenu(playerController, playerStats);
                    cam.setLocation(new Vector3f(-0.45f, 1.95f, 6.20f));
                    cam.lookAt(new Vector3f(-2.90f, 1.15f, 2.75f), Vector3f.UNIT_Y);
                });
                // 3. Order Protein Shake & Sit at Cafe Bistro Table Drinking (cup held right at mouth!)
                addShot(null, 4, () -> {
                    cafeSystem.handleMenuChoice(1, playerStats, playerModel);
                    GymActivitySpot chair = npcManager.getReservations().getSpot("CafeTable_3_ChairW");
                    playerController.getPosition().set(-4.35f, 0f, 4.95f);
                    cafeSystem.sitAtSeat(chair, playerController, playerModel);
                });
                addShot("p5_04_cafe_seated_drinking", 34, () -> {
                    cam.setLocation(new Vector3f(-2.25f, 1.38f, 6.45f));
                    cam.lookAt(new Vector3f(-3.85f, 0.96f, 5.42f), Vector3f.UNIT_Y);
                });
                addShot(null, 4, () -> cafeSystem.forceCleanup(playerController, playerModel));

                // 4. Outdoor Street Workout Park Overview (Daylight Courtyard, Pull-ups, Dips, Push-ups, Turf!)
                addShot("p5_05_street_workout_park", 32, () -> {
                    NpcAgent mia = npcById("mia");
                    if (mia != null) {
                        mia.getPosition().set(1.0f, 0.42f, -16.80f);
                        mia.setFacingYaw(0f);
                        mia.getInstance().getAnimController().setLocomotionState(AnimState.PULL_UP);
                    }
                    NpcAgent alex = npcById("alex");
                    if (alex != null) {
                        alex.getPosition().set(3.4f, 0.24f, -16.80f);
                        alex.setFacingYaw(0f);
                        alex.getInstance().getAnimController().setLocomotionState(AnimState.DIPS);
                    }
                    cam.setLocation(new Vector3f(-7.8f, 3.1f, -12.6f));
                    cam.lookAt(new Vector3f(-1.2f, 1.15f, -18.2f), Vector3f.UNIT_Y);
                });

                // 5. Player Performing Street Pull-Ups + Outdoor Pull-Up & Dip NPCs beside!
                addShot(null, 2, () -> {
                    playerController.getPosition().set(-1.2f, 0f, -15.70f);
                    exerciseManager.startStationDirectly("StreetPullUp_1", playerController, playerModel);
                });
                addShot("p5_06_street_pullups", 52, () -> {
                    cam.setLocation(new Vector3f(-3.4f, 1.65f, -14.1f));
                    cam.lookAt(new Vector3f(-0.2f, 1.50f, -16.8f), Vector3f.UNIT_Y);
                });
                addShot(null, 4, () -> exerciseManager.forceResetIdle(playerController, playerModel));

                // 6. Player Performing Outdoor Street Push-Ups on Parallettes!
                addShot(null, 2, () -> {
                    playerController.getPosition().set(-5.30f, 0f, -16.40f);
                    exerciseManager.startStationDirectly("StreetPushUpMat_1", playerController, playerModel);
                });
                addShot("p5_07_street_pushups", 60, () -> {
                    cam.setLocation(new Vector3f(-3.6f, 1.10f, -14.4f));
                    cam.lookAt(new Vector3f(-6.2f, 0.35f, -16.4f), Vector3f.UNIT_Y);
                });
                addShot(null, 4, () -> exerciseManager.forceResetIdle(playerController, playerModel));

                // 7. Fitness Challenge Menu UI + Live Head-to-Head NPC Bench Competition!
                addShot("p5_08_challenge_menu_ui", 10, () -> {
                    playerController.getPosition().set(-3.8f, 0f, -4.4f);
                    challengeManager.openMenu("big_marcus");
                    cam.setLocation(new Vector3f(-2.0f, 1.85f, -2.5f));
                    cam.lookAt(new Vector3f(-3.8f, 1.25f, -5.6f), Vector3f.UNIT_Y);
                });
                addShot(null, 4, () -> {
                    challengeManager.handleMenuSelection(1, playerController, playerModel); // Bench Press Showdown vs Big Marcus!
                });
                addShot("p5_09_challenge_vs_npc", 85, () -> {
                    float bx = GymZoneBuilder.toWorldX(190);
                    float bz = GymZoneBuilder.toWorldZ(140);
                    cam.setLocation(new Vector3f(bx, 2.05f, bz + 3.65f));
                    cam.lookAt(new Vector3f(bx, 0.88f, bz), Vector3f.UNIT_Y);
                });
                addShot(null, 4, () -> {
                    challengeManager.forfeitChallenge();
                    exerciseManager.forceResetIdle(playerController, playerModel);
                });

                // 8. Gym Task System: Organize Misplaced Floor Olympic Plates + Player Carrying 20 KG Plate + Task HUD!
                addShot("p5_10_gym_task_plates", 20, () -> {
                    taskManager.startTask(GymTaskType.ORGANIZE_WEIGHT_PLATES);
                    playerController.getPosition().set(-9.5f, 0f, -5.6f);
                    playerController.facePoint(new Vector3f(-11.6f, 0f, -9.7f));
                    taskManager.tryHandleInteract(playerController, playerModel); // Picks up 20 KG Plate!
                    cam.setLocation(new Vector3f(-7.6f, 1.65f, -3.5f));
                    cam.lookAt(new Vector3f(-10.2f, 0.85f, -6.8f), Vector3f.UNIT_Y);
                });
            }
            case "deadlift" -> {
                // Multi-angle verification of Deadlift biomechanics & Step 2 high-detail weight plates/barbells!
                // Side cameras placed on LEFT (-X) side for completely unobstructed biomechanics silhouette!
                float dx = -7.2f;
                float dz = -9.4f;
                Vector3f look = new Vector3f(dx, 0.78f, dz + 0.02f);
                // 0. Close-up of Olympic weight plates, knurled barbell & plate tree
                addShot("p5_00_plates_closeup", 10, () -> {
                    cam.setLocation(new Vector3f(-5.85f, 0.92f, -8.35f));
                    cam.lookAt(new Vector3f(-6.25f, 0.56f, -9.45f), Vector3f.UNIT_Y);
                });
                // Start deadlift interaction
                addShot(null, 2, () -> {
                    playerController.getPosition().set(dx, 0f, dz + 1.45f);
                    exerciseManager.handleInteract(playerController, playerModel);
                });
                // Stage 1: Bottom Setup Grip (unobstructed left-side & front & 3/4 views)
                addShot("p5_dl_01_setup_side", 28, () -> {
                    cam.setLocation(new Vector3f(dx - 2.15f, 0.86f, dz + 0.35f));
                    cam.lookAt(look, Vector3f.UNIT_Y);
                });
                addShot("p5_dl_02_setup_front", 2, () -> {
                    cam.setLocation(new Vector3f(dx, 0.88f, dz + 2.65f));
                    cam.lookAt(look, Vector3f.UNIT_Y);
                });
                addShot("p5_dl_03_setup_3quarter", 2, () -> {
                    cam.setLocation(new Vector3f(dx - 1.95f, 1.05f, dz + 2.05f));
                    cam.lookAt(look, Vector3f.UNIT_Y);
                });
                // Stage 2: Mid-Pull / Knee Pass
                addShot("p5_dl_04_midpull_side", 18, () -> {
                    cam.setLocation(new Vector3f(dx - 2.15f, 0.92f, dz + 0.35f));
                    cam.lookAt(look, Vector3f.UNIT_Y);
                });
                // Stage 3: Lockout
                addShot("p5_dl_05_lockout_side", 20, () -> {
                    cam.setLocation(new Vector3f(dx - 2.15f, 1.05f, dz + 0.35f));
                    cam.lookAt(new Vector3f(dx, 0.95f, dz + 0.02f), Vector3f.UNIT_Y);
                });
                addShot("p5_dl_06_lockout_front", 2, () -> {
                    cam.setLocation(new Vector3f(dx, 1.05f, dz + 2.65f));
                    cam.lookAt(new Vector3f(dx, 0.95f, dz + 0.02f), Vector3f.UNIT_Y);
                });
                // Stage 4: Controlled Lowering
                addShot("p5_dl_07_lowering_side", 22, () -> {
                    cam.setLocation(new Vector3f(dx - 2.15f, 0.92f, dz + 0.35f));
                    cam.lookAt(look, Vector3f.UNIT_Y);
                });
                // Stage 5: Release & Complete
                addShot(null, 2, () -> exerciseManager.handleInteract(playerController, playerModel));
                addShot("p5_dl_08_completed_exit", 50, () -> {
                    cam.setLocation(new Vector3f(dx + 2.35f, 1.35f, dz + 2.45f));
                    cam.lookAt(look, Vector3f.UNIT_Y);
                });
            }
            case "phase7" -> {
                // Comprehensive Phase 7 AAA Graphics Visual Inspection Suite covering ALL 16 QA targets!
                NpcAgent elena = npcById("elena");
                NpcAgent marcus = npcById("big_marcus");
                NpcAgent chad = npcById("chad");
                NpcAgent mia = npcById("mia");
                // 1. Player Close-Up (Face, Eyes, Hair, Tracksuit Collar & Zipper)
                addShot("p7_01_player_closeup", 10, () -> {
                    playerController.getPosition().set(-1.5f, 0f, -4.2f);
                    orbit(playerController.getPosition(), playerController.getFacingYaw(), 0.22f, 1.55f, 1.52f, 1.48f);
                });
                // 2. Female NPC Close-Up (Elena: Skin, Eyes, Eyebrows, Athletic Ponytail Hairline, T-Shirt Collar)
                if (elena != null) {
                    addShot("p7_02_female_closeup", 8, () -> {
                        orbit(elena.getPosition(), elena.getFacingYaw(), 0.18f, 1.05f, 1.58f, 1.55f);
                    });
                    // 3. Female Full Body Front & Back (Ponytail cascade, Shirt Hem over Leggings, Shadows)
                    addShot("p7_03_female_full_front", 6, () -> {
                        orbit(elena.getPosition(), elena.getFacingYaw(), 0f, 3.0f, 1.18f, 0.95f);
                    });
                    addShot("p7_04_female_full_back", 6, () -> {
                        orbit(elena.getPosition(), elena.getFacingYaw(), FastMath.PI, 2.8f, 1.20f, 0.98f);
                    });
                }
                // 4. Muscular Male NPC Close-Up (Big Marcus: Skin, Beard, Tank Top Neckline, Lifting Belt)
                if (marcus != null) {
                    addShot("p7_05_male_muscular_closeup", 8, () -> {
                        orbit(marcus.getPosition(), marcus.getFacingYaw(), 0.22f, 1.65f, 1.54f, 1.44f);
                    });
                }
                // 5. Chad T-Shirt & Blonde Hair Close-Up
                if (chad != null) {
                    addShot("p7_06_chad_closeup", 8, () -> {
                        orbit(chad.getPosition(), chad.getFacingYaw(), -0.25f, 1.75f, 1.50f, 1.38f);
                    });
                }
                // 6. Olympic Weight Plates, Knurled Barbell, Oak Platform & Chalk Stand Close-Up
                addShot("p7_07_plates_barbell_closeup", 8, () -> {
                    cam.setLocation(new Vector3f(-5.85f, 0.92f, -8.35f));
                    cam.lookAt(new Vector3f(-6.25f, 0.56f, -9.45f), Vector3f.UNIT_Y);
                });
                // 7. Free Weights Area, Dumbbell Rack, Benches & High-Res Mirror Reflection
                addShot("p7_08_freeweights_mirror", 10, () -> {
                    playerController.getPosition().set(-15.5f, 0f, -6.5f);
                    cam.setLocation(new Vector3f(-11.8f, 1.68f, -5.1f));
                    cam.lookAt(new Vector3f(-17.8f, 1.35f, -7.8f), Vector3f.UNIT_Y);
                });
                // 8. Strength Machines, Chrome Rods & Verified Zero Sky-Wall Clipping (NE Zone)
                addShot("p7_09_strength_machines", 8, () -> {
                    cam.setLocation(new Vector3f(4.2f, 2.15f, -4.6f));
                    cam.lookAt(new Vector3f(11.8f, 1.20f, -8.6f), Vector3f.UNIT_Y);
                });
                // 9. Wall Posters & Signage Sharpness Close-Up (Ronnie Coleman + Clock + Reception)
                addShot("p7_10_posters_signage", 8, () -> {
                    cam.setLocation(new Vector3f(-6.4f, 1.75f, -6.4f));
                    cam.lookAt(new Vector3f(-6.5f, 1.80f, -GYM_DEPTH * 0.5f), Vector3f.UNIT_Y);
                });
                // 10. Premium Reception, Polished Marble, Wood Slats & Plants
                addShot("p7_11_reception_marble", 8, () -> {
                    cam.setLocation(new Vector3f(-0.4f, 1.80f, -3.8f));
                    cam.lookAt(new Vector3f(0.1f, 1.45f, -10.8f), Vector3f.UNIT_Y);
                });
                // 11. Recovery Cafe, Oak Wood Floor, Espresso Chrome & Bistro Tables
                addShot("p7_12_recovery_cafe", 8, () -> {
                    cam.setLocation(new Vector3f(0.2f, 1.85f, 6.2f));
                    cam.lookAt(new Vector3f(-3.1f, 1.10f, 3.0f), Vector3f.UNIT_Y);
                });
                // 12. Outdoor Street Workout Courtyard (Dual HDR Sun Probe, Trees, Sky, Pull-Up Rig, Shadows)
                addShot("p7_13_outdoor_park", 10, () -> {
                    if (mia != null) {
                        mia.getPosition().set(1.0f, 0.42f, -16.80f);
                        mia.setFacingYaw(0f);
                        mia.getInstance().getAnimController().setLocomotionState(AnimState.PULL_UP);
                    }
                    cam.setLocation(new Vector3f(-7.8f, 3.0f, -12.6f));
                    cam.lookAt(new Vector3f(-1.2f, 1.25f, -18.2f), Vector3f.UNIT_Y);
                });
                // 13. Ultra Quality Preset Showcase (Wide Gym Overview + SSAO + PCF8 Shadows + Reflections)
                addShot("p7_14_ultra_gym_overview", 12, () -> {
                    visualPipeline.setQualityLevel(QualityLevel.ULTRA);
                    npcManager.setShadowDistance(QualityLevel.ULTRA.getNpcShadowDistance());
                    cam.setLocation(new Vector3f(-12.5f, 2.75f, 6.2f));
                    cam.lookAt(new Vector3f(1.5f, 1.25f, -5.8f), Vector3f.UNIT_Y);
                });
            }
            case "bench" -> {
                float bx = GymZoneBuilder.toWorldX(130);
                float bz = GymZoneBuilder.toWorldZ(140);
                Vector3f benchLook = new Vector3f(bx, 0.85f, bz);
                Vector3f benchCam = new Vector3f(bx + 2.6f, 1.85f, bz + 2.4f);
                addShot("bench_before", 6, () -> {
                    cam.setLocation(benchCam);
                    cam.lookAt(benchLook, Vector3f.UNIT_Y);
                });
                addShot(null, 2, () -> {
                    playerController.getPosition().set(bx - 0.85f, 0f, bz + 0.35f);
                    exerciseManager.handleInteract(playerController, playerModel);
                });
                addShot("bench_during", 160, () -> {
                    cam.setLocation(benchCam);
                    cam.lookAt(benchLook, Vector3f.UNIT_Y);
                });
                addShot(null, 2, () -> exerciseManager.handleInteract(playerController, playerModel));
                addShot("bench_after", 100, () -> {
                    cam.setLocation(benchCam);
                    cam.lookAt(benchLook, Vector3f.UNIT_Y);
                });
            }
            default -> System.out.println("WARN: unknown verify mode " + mode);
        }
    }

    private void saveCurrentFrame(String outPath) {
        try {
            int w = settings.getWidth();
            int h = settings.getHeight();
            ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
            renderer.readFrameBufferWithFormat(null, buf, Image.Format.RGBA8);
            buf.rewind();
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            for (int y = h - 1; y >= 0; y--) {
                for (int x = 0; x < w; x++) {
                    int r = buf.get() & 0xFF;
                    int g = buf.get() & 0xFF;
                    int b = buf.get() & 0xFF;
                    int a = buf.get() & 0xFF;
                    img.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
                }
            }
            File out = new File(outPath);
            if (out.getParentFile() != null) {
                out.getParentFile().mkdirs();
            }
            ImageIO.write(img, "png", out);
            System.out.println("INFO: Saved screenshot " + outPath);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void destroy() {
        if (ambientAudio != null) {
            ambientAudio.stop();
        }
        if (mirrorSystem != null) {
            mirrorSystem.cleanup();
        }
        if (characterAssetManager != null) {
            characterAssetManager.cleanup();
        }
        super.destroy();
    }
}
