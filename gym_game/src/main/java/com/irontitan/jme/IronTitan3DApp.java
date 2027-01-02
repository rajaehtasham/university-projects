package com.irontitan.jme;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymEquipmentRegistry.EquipmentStation;
import com.irontitan.jme.GymVisualPipeline.QualityLevel;
import com.irontitan.jme.boxing.BoxingMove;
import com.irontitan.jme.boxing.BoxingPoseEngine.HitReactionKind;
import com.irontitan.jme.boxing.BoxingSparringSystem;
import com.irontitan.jme.boxing.BoxingSparringSystem.SparringPhase;
import com.irontitan.jme.boxing.BoxingTrainingUI;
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
import com.irontitan.jme.exercise.HeavyBagController;
import com.irontitan.jme.exercise.PecDeckController;
import com.irontitan.jme.locker.BodybuildingPose;
import com.irontitan.jme.locker.LockerRoomPosingSystem;
import com.irontitan.jme.locker.LockerRoomPosingSystem.PosingPhase;
import com.irontitan.jme.npc.GymActivitySpot;
import com.irontitan.jme.npc.NpcConfig;
import com.irontitan.jme.npc.NpcDebugOverlay;
import com.irontitan.jme.npc.NpcDialogueUI;
import com.irontitan.jme.npc.NpcDialogueUI.Phase5DialogueCallbacks;
import com.irontitan.jme.tasks.GymTaskManager;
import com.irontitan.jme.tasks.GymTaskType;
import com.irontitan.jme.ui.ModernHudOverlay;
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

    private ModernHudOverlay modernHud;
    private boolean fpsVisible = true;
    private float fpsTimer = 0f;
    private int frameCount = 0;
    private int latestMeasuredFps = 60;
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
    private LockerRoomPosingSystem lockerPosingSystem;
    private BoxingTrainingUI boxingUI;
    private BoxingSparringSystem sparringSystem;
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
        // Phase 3 Locker Room Interaction, Realistic Shirt Removal & Bodybuilding Posing
        lockerPosingSystem = new LockerRoomPosingSystem(
                assetManager, guiNode, settings.getWidth(), settings.getHeight());
        // Phase 4 Advanced Heavy Bag Boxing & Championship Ring NPC Sparring
        boxingUI = new BoxingTrainingUI(assetManager, guiNode, settings.getWidth(), settings.getHeight());
        sparringSystem = new BoxingSparringSystem(assetManager, boxingUI);
        setupInput();
        setCursorCaptured(true);
        if (verifyMode != null) {
            planVerification(verifyMode);
        }
        // Reclaim temporary startup BufferedImage/baking buffers cleanly before Frame 1 OpenGL shader/texture upload
        System.gc();
    }

    @Override
    public void simpleUpdate(float tpf) {
        float dt = Math.min(tpf, 0.05f);

        boolean inCinematic = rejectionCinematic.isActive();
        boolean inDialogue = dialogueUI != null && dialogueUI.isOpen();
        boolean inCafeMenu = cafeSystem != null && cafeSystem.isMenuOpen();
        boolean inCafeSeat = cafeSystem != null && cafeSystem.isSeated();
        boolean inChallengeMenu = challengeManager != null && challengeManager.isMenuOpen();
        boolean inLockerMenu = lockerPosingSystem != null && lockerPosingSystem.isLockerMenuOpen();
        boolean inLockerPosing = lockerPosingSystem != null && lockerPosingSystem.isPosingActive();
        boolean inRingMenu = sparringSystem != null && sparringSystem.isRingMenuOpen();
        boolean inSparring = sparringSystem != null && sparringSystem.isSparringActive();
        boolean wipingBench = taskManager != null && taskManager.isWipingBench();
        boolean exercising = exerciseManager.isActive();
        boolean modalOpen = inDialogue || inCafeMenu || inChallengeMenu || inLockerMenu || inRingMenu;

        if (!inCinematic && !exercising && !modalOpen && !inCafeSeat && !wipingBench && !inLockerPosing && !inSparring) {
            playerController.update(
                    dt,
                    moveFwd, moveBack, moveLeft, moveRight,
                    sprintHeld,
                    cameraController.isFirstPerson(),
                    cameraController.getYaw(),
                    collisionWorld
            );
            updateFootstepAudio();
        } else {
            playerController.resetMotion();
        }

        // Feed live WASD boxing footwork to active Heavy Bag or Ring Sparring!
        float footFwd = (moveFwd ? 1f : 0f) - (moveBack ? 1f : 0f);
        float footStrafe = (moveRight ? 1f : 0f) - (moveLeft ? 1f : 0f);
        if (exerciseManager.isBoxingBagActive()) {
            HeavyBagController bag = exerciseManager.getActiveHeavyBagController();
            if (bag != null) {
                bag.setFootworkInput(footFwd, footStrafe);
            }
        }
        if (inSparring && sparringSystem != null) {
            sparringSystem.setPlayerFootwork(footFwd, footStrafe);
        }

        if (inCinematic) {
            rejectionCinematic.update(dt, playerController, playerModel, npcManager, cam,
                    cameraController.isFirstPerson(), collisionWorld, verifyMode == null);
        } else {
            String repMsg = exerciseManager.update(dt, playerController, playerModel);
            if (repMsg != null) {
                setStatus(repMsg);
            }
            if (boxingUI != null) {
                if (exerciseManager.isBoxingBagActive()) {
                    boxingUI.updateBagHud(exerciseManager.getActiveHeavyBagController());
                } else {
                    boxingUI.hideBagHud();
                }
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
            if (lockerPosingSystem != null) {
                String lockerMsg = lockerPosingSystem.update(
                        dt, playerController, playerModel, cam, collisionWorld,
                        moveLeft, moveRight, verifyMode == null);
                if (lockerMsg != null) {
                    setStatus(lockerMsg);
                }
                inLockerMenu = lockerPosingSystem.isLockerMenuOpen();
                inLockerPosing = lockerPosingSystem.isPosingActive();
            }
            if (sparringSystem != null) {
                String sparMsg = sparringSystem.update(
                        dt, playerController, playerModel, npcManager, playerStats,
                        cam, collisionWorld, verifyMode == null);
                if (sparMsg != null) {
                    setStatus(sparMsg);
                }
                inRingMenu = sparringSystem.isRingMenuOpen();
                inSparring = sparringSystem.isSparringActive();
            }
            modalOpen = inDialogue || inCafeMenu || inChallengeMenu || inLockerMenu || inRingMenu;
            if (verifyMode == null && !inLockerPosing && !inSparring) {
                cameraController.update(cam, playerController.getPosition(), collisionWorld, dt);
            }
        }

        if (modernHud != null) {
            String activePrompt;
            if (inCinematic || modalOpen) {
                activePrompt = "";
            } else if (inSparring) {
                activePrompt = sparringSystem.getPromptHint(playerController.getPosition());
            } else if (inLockerPosing) {
                activePrompt = lockerPosingSystem.getPromptHint(playerController.getPosition());
            } else if (exercising) {
                activePrompt = exerciseManager.getPromptHint(playerController.getPosition());
            } else if (inCafeSeat) {
                activePrompt = cafeSystem.getPromptHint(playerController.getPosition());
            } else {
                activePrompt = computeInteractionPrompt(playerController.getPosition());
            }
            modernHud.setPromptText(activePrompt);
            modernHud.update(dt);
        }

        boolean effectiveFirstPerson = cameraController.isFirstPerson() && !inLockerPosing && !inSparring;
        playerModel.updateVisual(playerController, effectiveFirstPerson,
                exercising || inCinematic || inCafeSeat || inLockerPosing || inSparring, dt);
        if (lockerPosingSystem != null) {
            lockerPosingSystem.syncClothToRenderedHands(playerModel);
        }
        npcManager.update(dt, collisionWorld, playerController.getPosition(),
                exercising, exerciseManager.getActiveStationName(), cam);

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

        if (warmupTimer > 0f) {
            warmupTimer -= dt;
        }

        frameCount++;
        fpsTimer += tpf;
        if (fpsTimer >= 0.25f) {
            int fps = Math.round(frameCount / fpsTimer);
            latestMeasuredFps = fps;
            if (!loggedInitialFps && warmupTimer <= 0f) {
                loggedInitialFps = true;
                System.out.println("INFO: Measured FPS: " + fps);
            }
            if (modernHud != null) {
                int energyPct = (int) Math.round(playerStats.getEnergy());
                int maxEnergy = (int) Math.round(playerStats.getMaxEnergy());
                String zoneTag = GymCollisionWorld.isOutdoors(playerController.getPosition().z) ? "Outdoor Park" : "Indoor Gym";
                modernHud.updateTopStats(fps, visualPipeline.getQualityLevel().getLabel(),
                        playerStats.getCash(), energyPct, maxEnergy, playerStats.getLevel(), zoneTag);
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
        modernHud = new ModernHudOverlay(assetManager, guiNode, settings.getWidth(), settings.getHeight());
        modernHud.updateTopStats(60, visualPipeline.getQualityLevel().getLabel(),
                playerStats.getCash(), (int) Math.round(playerStats.getEnergy()),
                (int) Math.round(playerStats.getMaxEnergy()), playerStats.getLevel(), "Indoor Gym");
        modernHud.showStatusToast("WASD Move  •  [E] Interact / Workout / Locker Mirror  •  [C] Challenges  •  [F4] Quality", 4.5f);
    }

    private void setStatus(String msg) {
        if (modernHud != null) {
            modernHud.showStatusToast(msg, 2.8f);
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
        inputManager.addMapping("Choice7", new KeyTrigger(KeyInput.KEY_7));
        inputManager.addMapping("Choice8", new KeyTrigger(KeyInput.KEY_8));
        inputManager.addMapping("Choice9", new KeyTrigger(KeyInput.KEY_9));
        inputManager.addMapping("Choice0", new KeyTrigger(KeyInput.KEY_0));
        inputManager.addMapping("DrinkSip", new KeyTrigger(KeyInput.KEY_R));
        inputManager.addMapping("PosePrev", new KeyTrigger(KeyInput.KEY_Q));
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
                    if (isPressed && sparringSystem != null && sparringSystem.getPhase() == SparringPhase.SPARRING) {
                        sparringSystem.triggerPlayerSlip();
                    } else if (isPressed && !isPlayerActivityLocked()) {
                        if (playerController.triggerDash(moveFwd, moveBack, moveLeft, moveRight, cameraController.getYaw())) {
                            SoundFX.playDash();
                        }
                    }
                }
                case "ToggleView" -> {
                    if (isPressed && lockerPosingSystem != null && lockerPosingSystem.getPhase() == PosingPhase.POSING) {
                        String msg = lockerPosingSystem.cycleMirrorCameraPreset();
                        if (msg != null) setStatus(msg);
                    } else if (isPressed && !isAnyModalOpen()
                            && !(lockerPosingSystem != null && lockerPosingSystem.isPosingActive())
                            && !(sparringSystem != null && sparringSystem.isSparringActive())) {
                        cameraController.toggleFirstPerson();
                        setStatus(cameraController.isFirstPerson() ? "First-Person View (V)" : "Third-Person View (V)");
                    }
                }
                case "ToggleCursor" -> {
                    if (isPressed) {
                        if (lockerPosingSystem != null && lockerPosingSystem.isChangingClothes()) {
                            // Never interrupt an in-progress shirt removal/restore transition
                        } else if (sparringSystem != null && sparringSystem.isRingMenuOpen()) {
                            sparringSystem.closeRingMenu();
                            setStatus("Left Boxing Ring menu.");
                        } else if (sparringSystem != null && sparringSystem.isSparringActive()) {
                            String msg = sparringSystem.requestEndSparring();
                            if (msg != null) setStatus(msg);
                        } else if (lockerPosingSystem != null && lockerPosingSystem.isLockerMenuOpen()) {
                            lockerPosingSystem.closeLockerMenu();
                            setStatus("Closed Locker Room Menu.");
                        } else if (lockerPosingSystem != null && lockerPosingSystem.getPhase() == PosingPhase.POSING) {
                            String msg = lockerPosingSystem.startPutShirtBackOn(playerController, playerModel);
                            if (msg != null) setStatus(msg);
                        } else if (dialogueUI.isOpen()) {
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
                        if (modernHud != null) {
                            modernHud.setTopHudVisible(fpsVisible);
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
                case "Choice7" -> handleMenuChoiceKey(isPressed, 7);
                case "Choice8" -> handleMenuChoiceKey(isPressed, 8);
                case "Choice9" -> handleMenuChoiceKey(isPressed, 9);
                case "Choice0" -> handleMenuChoiceKey(isPressed, 0);
                case "DrinkSip" -> {
                    if (isPressed && lockerPosingSystem != null && lockerPosingSystem.getPhase() == PosingPhase.POSING) {
                        String msg = lockerPosingSystem.cyclePose(true);
                        if (msg != null) setStatus(msg);
                    } else if (isPressed && sparringSystem != null && sparringSystem.getPhase() == SparringPhase.SPARRING) {
                        String msg = sparringSystem.resetRingPositions(playerController, playerModel);
                        if (msg != null) setStatus(msg);
                    } else if (isPressed && cafeSystem != null && !isPlayerActivityLocked()) {
                        String msg = cafeSystem.triggerSip(playerModel, playerStats);
                        if (msg != null) {
                            setStatus(msg);
                        } else {
                            setStatus("[R] Order a drink at the Recovery Cafe first!");
                        }
                    }
                }
                case "PosePrev" -> {
                    if (isPressed && lockerPosingSystem != null && lockerPosingSystem.getPhase() == PosingPhase.POSING) {
                        String msg = lockerPosingSystem.cyclePose(false);
                        if (msg != null) setStatus(msg);
                    }
                }
                case "OpenChallenges" -> {
                    if (isPressed && challengeManager != null && !isPlayerActivityLocked()) {
                        challengeManager.openMenu(null);
                    }
                }
                case "CycleCategory" -> {
                    if (isPressed && lockerPosingSystem != null && lockerPosingSystem.getPhase() == PosingPhase.POSING) {
                        String msg = lockerPosingSystem.togglePosePage();
                        if (msg != null) setStatus(msg);
                    } else if (isPressed && challengeManager != null && challengeManager.isMenuOpen()) {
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
                            && !(challengeManager != null && challengeManager.isMenuOpen())
                            && !(lockerPosingSystem != null && lockerPosingSystem.isAnyActive())
                            && !(sparringSystem != null && sparringSystem.isAnyActive())) {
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
                    if (isPressed) {
                        if (sparringSystem != null && sparringSystem.getPhase() == SparringPhase.SPARRING) {
                            sparringSystem.triggerPlayerPunch(BoxingMove.JAB);
                        } else if (exerciseManager.isBoxingBagActive()) {
                            HeavyBagController bag = exerciseManager.getActiveHeavyBagController();
                            if (bag != null) bag.triggerPunch(BoxingMove.JAB);
                        } else if (!isPlayerActivityLocked()) {
                            playerModel.triggerAction(AnimState.PUNCHING, 0.55f);
                            SoundFX.playPunch();
                            setStatus("[J] Light Punch!");
                        }
                    }
                }
                case "FightHeavy" -> {
                    if (isPressed) {
                        if (sparringSystem != null && sparringSystem.getPhase() == SparringPhase.SPARRING) {
                            sparringSystem.triggerPlayerPunch(BoxingMove.CROSS);
                        } else if (exerciseManager.isBoxingBagActive()) {
                            HeavyBagController bag = exerciseManager.getActiveHeavyBagController();
                            if (bag != null) bag.triggerPunch(BoxingMove.CROSS);
                        } else if (!isPlayerActivityLocked()) {
                            playerModel.triggerAction(AnimState.KICKING, 0.65f);
                            SoundFX.playHeavyHit();
                            setStatus("[K] Heavy Kick!");
                        }
                    }
                }
                case "FightBlock" -> {
                    if (sparringSystem != null && sparringSystem.getPhase() == SparringPhase.SPARRING) {
                        sparringSystem.setPlayerBlockHeld(isPressed);
                    } else if (exerciseManager.isBoxingBagActive()) {
                        HeavyBagController bag = exerciseManager.getActiveHeavyBagController();
                        if (bag != null) bag.setBlockHeld(isPressed);
                    } else if (isPressed && !isPlayerActivityLocked()) {
                        playerModel.triggerAction(AnimState.BLOCKING, 0.8f);
                        SoundFX.playBlock();
                        setStatus("[L] Guard Block!");
                    }
                }
                case "FightSpecial" -> {
                    if (isPressed) {
                        if (sparringSystem != null && sparringSystem.getPhase() == SparringPhase.SPARRING) {
                            sparringSystem.triggerPlayerPunch(BoxingMove.LEFT_HOOK);
                        } else if (exerciseManager.isBoxingBagActive()) {
                            HeavyBagController bag = exerciseManager.getActiveHeavyBagController();
                            if (bag != null) bag.triggerPunch(BoxingMove.LEFT_HOOK);
                        } else if (!isPlayerActivityLocked()) {
                            playerModel.triggerAction(AnimState.SHOULDER_PRESS, 1.0f);
                            SoundFX.playPlateClang();
                            setStatus("[U] Special Move!");
                        }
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
                "Choice7", "Choice8", "Choice9", "Choice0",
                "DrinkSip", "PosePrev", "OpenChallenges", "CycleCategory",
                "UseEquipment", "Flex", "Talk", "FightLight", "FightHeavy",
                "FightBlock", "FightSpecial", "ToggleSound", "ToggleGuide");

        inputManager.addListener((AnalogListener) (name, value, tpf) -> {
            if (!cursorCaptured || isAnyModalOpen()) {
                return;
            }
            if (lockerPosingSystem != null && lockerPosingSystem.isPosingActive()) {
                switch (name) {
                    case "LookLeft" -> lockerPosingSystem.onCameraOrbitMouse(-value, 0f);
                    case "LookRight" -> lockerPosingSystem.onCameraOrbitMouse(value, 0f);
                    case "LookUp" -> lockerPosingSystem.onCameraOrbitMouse(0f, -value);
                    case "LookDown" -> lockerPosingSystem.onCameraOrbitMouse(0f, value);
                    default -> {}
                }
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
                || (challengeManager != null && challengeManager.isMenuOpen())
                || (lockerPosingSystem != null && lockerPosingSystem.isLockerMenuOpen())
                || (sparringSystem != null && sparringSystem.isRingMenuOpen());
    }

    private boolean isPlayerActivityLocked() {
        return isAnyModalOpen()
                || exerciseManager.isActive()
                || rejectionCinematic.isActive()
                || (cafeSystem != null && cafeSystem.isSeated())
                || (taskManager != null && taskManager.isWipingBench())
                || (lockerPosingSystem != null && lockerPosingSystem.isAnyActive())
                || (sparringSystem != null && sparringSystem.isAnyActive());
    }

    private void handleMenuChoiceKey(boolean isPressed, int choiceNum) {
        if (!isPressed) {
            return;
        }
        if (sparringSystem != null && sparringSystem.isRingMenuOpen()) {
            if (cafeSystem != null && cafeSystem.isHoldingDrink()) {
                cafeSystem.clearDrinkProp();
            }
            String msg = sparringSystem.handleRingMenuChoice(choiceNum, playerController, playerModel, npcManager);
            if (msg != null) {
                setStatus(msg);
            }
            return;
        }
        if (sparringSystem != null && sparringSystem.getPhase() == SparringPhase.SPARRING) {
            BoxingMove m = switch (choiceNum) {
                case 1 -> BoxingMove.JAB;
                case 2 -> BoxingMove.CROSS;
                case 3 -> BoxingMove.LEFT_HOOK;
                case 4 -> BoxingMove.RIGHT_HOOK;
                case 5 -> BoxingMove.UPPERCUT;
                default -> null;
            };
            if (m != null) {
                sparringSystem.triggerPlayerPunch(m);
            }
            return;
        }
        if (exerciseManager.isBoxingBagActive()) {
            HeavyBagController bag = exerciseManager.getActiveHeavyBagController();
            BoxingMove m = switch (choiceNum) {
                case 1 -> BoxingMove.JAB;
                case 2 -> BoxingMove.CROSS;
                case 3 -> BoxingMove.LEFT_HOOK;
                case 4 -> BoxingMove.RIGHT_HOOK;
                case 5 -> BoxingMove.UPPERCUT;
                default -> null;
            };
            if (bag != null && m != null) {
                bag.triggerPunch(m);
            }
            return;
        }
        if (lockerPosingSystem != null && lockerPosingSystem.isAnyActive()) {
            if (lockerPosingSystem.isLockerMenuOpen() && choiceNum == 1 && cafeSystem != null && cafeSystem.isHoldingDrink()) {
                cafeSystem.clearDrinkProp();
            }
            String msg = lockerPosingSystem.handleChoiceKey(choiceNum, playerController, playerModel, playerStats);
            if (msg != null) {
                setStatus(msg);
            }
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

                @Override
                public void onStartSparring(NpcAgent boxerNpc) {
                    if (sparringSystem != null && boxerNpc != null) {
                        if (cafeSystem != null && cafeSystem.isHoldingDrink()) {
                            cafeSystem.clearDrinkProp();
                        }
                        String msg = sparringSystem.startSparring(boxerNpc, playerController, playerModel, npcManager);
                        if (msg != null) {
                            setStatus(msg);
                        }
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

        // 3b. Dedicated Locker Room Interaction Area (Bodybuilding Posing / Freshen Up / Outfit)
        //     Yields cleanly if standing right next to a locker-room NPC (< 1.80m) so NPC dialogue still works!
        if (lockerPosingSystem != null && LockerRoomPosingSystem.isInsideLockerRoom(playerPos)) {
            NpcAgent closeLockerNpc = npcManager.findNearestNpc(playerPos, 1.80f);
            if (closeLockerNpc == null) {
                return lockerPosingSystem.getPromptHint(playerPos);
            }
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

        // Championship Boxing Ring "Start Sparring" prompt when standing ringside!
        if (sparringSystem != null && BoxingSparringSystem.isNearBoxingRing(playerPos)) {
            return sparringSystem.getPromptHint(playerPos);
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
        if (lockerPosingSystem != null && lockerPosingSystem.isChangingClothes()) {
            return;
        }
        if (lockerPosingSystem != null && lockerPosingSystem.isLockerMenuOpen()) {
            setStatus("Press [1-3] to select a Locker Room option, or [Esc] to close.");
            return;
        }
        if (lockerPosingSystem != null && lockerPosingSystem.getPhase() == PosingPhase.POSING) {
            String msg = lockerPosingSystem.startPutShirtBackOn(playerController, playerModel);
            if (msg != null) {
                setStatus(msg);
            }
            return;
        }
        if (sparringSystem != null && sparringSystem.isRingMenuOpen()) {
            setStatus("Press [1-4] to choose a sparring opponent, or [Esc] to leave ringside.");
            return;
        }
        if (sparringSystem != null && sparringSystem.isSparringActive()) {
            String msg = sparringSystem.requestEndSparring();
            if (msg != null) {
                setStatus(msg);
            }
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

        // 3b. Dedicated Locker Room Interaction Area (Bodybuilding Posing / Freshen Up / Outfit)
        if (lockerPosingSystem != null && LockerRoomPosingSystem.isInsideLockerRoom(playerPos)) {
            NpcAgent closeLockerNpc = npcManager.findNearestNpc(playerPos, 1.80f);
            if (closeLockerNpc == null) {
                lockerPosingSystem.openLockerMenu(playerPos, playerStats, playerModel);
                return;
            }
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
        } else if (sparringSystem != null && BoxingSparringSystem.isNearBoxingRing(playerPos)) {
            if (cafeSystem != null && cafeSystem.isHoldingDrink()) {
                cafeSystem.clearDrinkProp();
            }
            if (!sparringSystem.openRingMenu(npcManager)) {
                setStatus("No sparring partners currently available.");
            }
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
            case "grips" -> {
                // Phase 2 Visual Verification Suite: Close-ups of ALL 4 Hand Grip & Interaction Fixes!
                // A. Bench Press Bar Grip: Lockout close-up, Mid/Chest Bottom close-up, & Side angle
                float bx = GymZoneBuilder.toWorldX(130);
                float bz = GymZoneBuilder.toWorldZ(140);
                addShot(null, 2, () -> {
                    playerController.getPosition().set(bx - 0.85f, 0f, bz + 0.35f);
                    exerciseManager.startStationDirectly("Bench_1", playerController, playerModel);
                });
                // Capture right after READY unrack -> lockout hands close-up
                addShot("p2_fix_01_bench_lockout_closeup", 118, () -> {
                    cam.setLocation(new Vector3f(bx + 1.05f, 1.48f, bz + 0.55f));
                    cam.lookAt(new Vector3f(bx, 0.96f, bz - 0.22f), Vector3f.UNIT_Y);
                });
                // Capture at bottom chest pause (~0.45 of 2.6s rep) -> hands & elbows close-up!
                addShot("p2_fix_02_bench_bottom_closeup", 72, () -> {
                    cam.setLocation(new Vector3f(bx - 1.05f, 1.38f, bz + 0.65f));
                    cam.lookAt(new Vector3f(bx, 0.78f, bz - 0.16f), Vector3f.UNIT_Y);
                });
                // Wide 3/4 bench press angle verifying symmetry & bar alignment
                addShot("p2_fix_03_bench_3quarter", 55, () -> {
                    cam.setLocation(new Vector3f(bx + 2.05f, 1.65f, bz + 1.85f));
                    cam.lookAt(new Vector3f(bx, 0.86f, bz - 0.18f), Vector3f.UNIT_Y);
                });
                addShot(null, 2, () -> exerciseManager.forceResetIdle(playerController, playerModel));

                // B. Coach Maya Diary Holding Close-Up (front 3/4 & hand close-up!)
                NpcAgent maya = npcById("coach_maya");
                if (maya != null) {
                    addShot("p2_fix_04_maya_diary_front", 18, () -> {
                        // Position player slightly ahead so Maya can naturally look at diary / glance
                        playerController.getPosition().set(maya.getPosition().x + 2.5f, 0f, maya.getPosition().z + 4.5f);
                        orbit(maya.getPosition(), maya.getFacingYaw(), 0.32f, 1.45f, 1.34f, 1.18f);
                    });
                    addShot("p2_fix_05_maya_diary_hand_closeup", 8, () -> {
                        orbit(maya.getPosition(), maya.getFacingYaw(), -0.35f, 0.92f, 1.24f, 1.14f);
                    });
                }

                // C. Shaker Bottle Holding & 4-Stage Drinking Sequence (Seated + Standing [R]!)
                addShot(null, 2, () -> {
                    cafeSystem.equipDrinkInHand(com.irontitan.jme.cafe.CafeDrinkType.PROTEIN_SHAKE, playerModel);
                    // Pick the first guaranteed unoccupied Cafe seat so seated drinking runs reliably
                    GymActivitySpot chair = null;
                    for (String sid : new String[]{"CafeTable_1_ChairW", "CafeTable_1_ChairE", "CafeTable_2_ChairW", "CafeTable_2_ChairE", "CafeTable_3_ChairW", "CafeTable_3_ChairE"}) {
                        GymActivitySpot cand = npcManager.getReservations().getSpot(sid);
                        if (cand != null && !npcManager.getReservations().isOccupiedByOther(sid, com.irontitan.jme.npc.EquipmentReservationManager.PLAYER_ID)) {
                            chair = cand;
                            break;
                        }
                    }
                    if (chair != null) {
                        playerController.getPosition().set(chair.getApproachPos().x, 0f, chair.getApproachPos().z);
                        cafeSystem.sitAtSeat(chair, playerController, playerModel);
                    }
                });
                // Stage 1 -> 2: Seated holding & starting raise (front 3/4 view of player face & right hand!)
                addShot("p2_fix_06_shaker_seated_hold", 12, () -> {
                    Vector3f p = playerModel.getNode().getLocalTranslation();
                    float yaw = playerModel.getNode().getLocalRotation().toAngles(null)[1];
                    orbit(p, yaw, -0.42f, 1.32f, 1.16f, 0.98f);
                });
                // Stage 3: Peak seated drinking sip at mouth (~1.1s into 2.6s sip -> spout cleanly at lips!)
                addShot("p2_fix_07_shaker_seated_drinking", 24, () -> {
                    Vector3f p = playerModel.getNode().getLocalTranslation();
                    float yaw = playerModel.getNode().getLocalRotation().toAngles(null)[1];
                    orbit(p, yaw, -0.52f, 1.15f, 1.24f, 1.12f);
                });
                // Standing shaker hold & [R] standing sip right at peak mouth alignment!
                addShot(null, 2, () -> {
                    cafeSystem.forceCleanup(playerController, playerModel);
                    playerController.getPosition().set(-1.5f, 0f, 3.2f);
                    playerController.facePoint(new Vector3f(-1.5f, 0f, 5.2f));
                    cafeSystem.equipDrinkInHand(com.irontitan.jme.cafe.CafeDrinkType.PROTEIN_SHAKE, playerModel);
                });
                addShot("p2_fix_08_shaker_standing_hold", 16, () -> {
                    Vector3f p = playerController.getPosition();
                    cam.setLocation(new Vector3f(p.x - 0.85f, 1.36f, p.z + 1.15f));
                    cam.lookAt(new Vector3f(p.x - 0.14f, 1.16f, p.z + 0.15f), Vector3f.UNIT_Y);
                });
                addShot(null, 2, () -> cafeSystem.triggerSip(playerModel, playerStats));
                addShot("p2_fix_09_shaker_standing_sip", 22, () -> {
                    Vector3f p = playerController.getPosition();
                    cam.setLocation(new Vector3f(p.x - 0.82f, 1.62f, p.z + 0.95f));
                    cam.lookAt(new Vector3f(p.x - 0.04f, 1.54f, p.z + 0.10f), Vector3f.UNIT_Y);
                });
                addShot(null, 2, () -> cafeSystem.forceCleanup(playerController, playerModel));

                // D. Pull-Up Bar Grip & Body Positioning (Dead Hang close-up, Top Chin-Over-Bar, & Clear Side-3/4!)
                addShot(null, 2, () -> {
                    playerController.getPosition().set(-1.2f, 0f, -15.70f);
                    exerciseManager.startStationDirectly("StreetPullUp_1", playerController, playerModel);
                });
                // Dead hang front-3/4 right after READY -> both arms extended overhead on grips & feet clear of pad
                addShot("p2_fix_10_pullup_hang_front", 28, () -> {
                    cam.setLocation(new Vector3f(-2.55f, 1.82f, -14.45f));
                    cam.lookAt(new Vector3f(-1.20f, 1.68f, -16.80f), Vector3f.UNIT_Y);
                });
                // Top of pull-up (chin clearing bar, both hands locked on rubber grips!)
                addShot("p2_fix_11_pullup_top_closeup", 26, () -> {
                    cam.setLocation(new Vector3f(-2.15f, 2.26f, -15.05f));
                    cam.lookAt(new Vector3f(-1.20f, 2.18f, -16.80f), Vector3f.UNIT_Y);
                });
                // Clear side-3/4 view confirming torso alignment directly beneath bar & zero bar-through-head clipping!
                addShot("p2_fix_12_pullup_side_angle", 8, () -> {
                    cam.setLocation(new Vector3f(-2.75f, 1.98f, -15.65f));
                    cam.lookAt(new Vector3f(-1.20f, 1.92f, -16.80f), Vector3f.UNIT_Y);
                });
            }
            case "boxing" -> {
                // Phase 4 Visual Verification Suite: Heavy Bag Stance, All 5 Strikes + Block + Bag Contact/Swing,
                // Boxing Ring "Start Sparring" Menu, Live NPC Sparring Exchanges + Hit Reactions, & Clean Exit!
                float bagX = GymZoneBuilder.toWorldX(1280); // 7.60m
                float bagZ = GymZoneBuilder.toWorldZ(610);  // 0.60m
                // Start HeavyBag_1 session cleanly
                addShot(null, 2, () -> {
                    playerController.getPosition().set(bagX, 0f, bagZ + 1.12f);
                    exerciseManager.startStationDirectly("HeavyBag_1", playerController, playerModel);
                });
                // Wait through APPROACHING -> POSITIONING -> READY -> EXERCISING
                addShot("p4_box_01_bag_stance", 58, () -> {
                    HeavyBagController hb = exerciseManager.getActiveHeavyBagController();
                    if (hb != null) hb.setVerifyStrikeSnapshot(null, false, playerModel);
                    cam.setLocation(new Vector3f(bagX - 1.68f, 1.38f, bagZ + 1.72f));
                    cam.lookAt(new Vector3f(bagX, 1.12f, bagZ + 0.44f), Vector3f.UNIT_Y);
                });
                addShot("p4_box_02_bag_jab_contact", 16, () -> {
                    HeavyBagController hb = exerciseManager.getActiveHeavyBagController();
                    if (hb != null) hb.setVerifyStrikeSnapshot(BoxingMove.JAB, false, playerModel);
                    cam.setLocation(new Vector3f(bagX - 1.62f, 1.42f, bagZ + 1.35f));
                    cam.lookAt(new Vector3f(bagX, 1.24f, bagZ + 0.36f), Vector3f.UNIT_Y);
                });
                addShot("p4_box_03_bag_cross_contact", 16, () -> {
                    HeavyBagController hb = exerciseManager.getActiveHeavyBagController();
                    if (hb != null) hb.setVerifyStrikeSnapshot(BoxingMove.CROSS, false, playerModel);
                    cam.setLocation(new Vector3f(bagX + 1.62f, 1.42f, bagZ + 1.35f));
                    cam.lookAt(new Vector3f(bagX, 1.24f, bagZ + 0.36f), Vector3f.UNIT_Y);
                });
                addShot("p4_box_04_bag_left_hook", 16, () -> {
                    HeavyBagController hb = exerciseManager.getActiveHeavyBagController();
                    if (hb != null) hb.setVerifyStrikeSnapshot(BoxingMove.LEFT_HOOK, false, playerModel);
                    cam.setLocation(new Vector3f(bagX - 1.55f, 1.42f, bagZ + 1.45f));
                    cam.lookAt(new Vector3f(bagX, 1.26f, bagZ + 0.36f), Vector3f.UNIT_Y);
                });
                addShot("p4_box_05_bag_right_hook", 16, () -> {
                    HeavyBagController hb = exerciseManager.getActiveHeavyBagController();
                    if (hb != null) hb.setVerifyStrikeSnapshot(BoxingMove.RIGHT_HOOK, false, playerModel);
                    cam.setLocation(new Vector3f(bagX + 1.55f, 1.42f, bagZ + 1.45f));
                    cam.lookAt(new Vector3f(bagX, 1.26f, bagZ + 0.36f), Vector3f.UNIT_Y);
                });
                addShot("p4_box_06_bag_uppercut", 16, () -> {
                    HeavyBagController hb = exerciseManager.getActiveHeavyBagController();
                    if (hb != null) hb.setVerifyStrikeSnapshot(BoxingMove.UPPERCUT, false, playerModel);
                    cam.setLocation(new Vector3f(bagX + 1.58f, 1.34f, bagZ + 1.42f));
                    cam.lookAt(new Vector3f(bagX, 1.15f, bagZ + 0.36f), Vector3f.UNIT_Y);
                });
                addShot("p4_box_07_bag_block_guard", 16, () -> {
                    HeavyBagController hb = exerciseManager.getActiveHeavyBagController();
                    if (hb != null) hb.setVerifyStrikeSnapshot(null, true, playerModel);
                    cam.setLocation(new Vector3f(bagX - 1.58f, 1.38f, bagZ + 1.65f));
                    cam.lookAt(new Vector3f(bagX, 1.18f, bagZ + 0.55f), Vector3f.UNIT_Y);
                });
                // Exit Heavy Bag cleanly & open Championship Boxing Ring Sparring Menu!
                addShot("p4_box_08_ring_sparring_menu", 12, () -> {
                    exerciseManager.forceResetIdle(playerController, playerModel);
                    playerController.getPosition().set(BoxingSparringSystem.RING_EXIT_POINT);
                    playerController.setFacingYaw(FastMath.HALF_PI);
                    sparringSystem.openRingMenu(npcManager);
                    cam.setLocation(new Vector3f(5.10f, 2.25f, 2.15f));
                    cam.lookAt(new Vector3f(BoxingSparringSystem.RING_CENTER_X, 1.15f, BoxingSparringSystem.RING_CENTER_Z), Vector3f.UNIT_Y);
                });
                // Enter Championship Ring vs Coach Kai (Orthodox Stances Facing Each Other!)
                addShot(null, 2, () -> {
                    sparringSystem.closeRingMenu();
                    NpcAgent kai = npcById("coach_kai");
                    sparringSystem.startSparring(kai, playerController, playerModel, npcManager);
                });
                addShot("p4_box_09_sparring_stance", 24, () -> {
                    sparringSystem.setVerifySparringExchange(
                            null, null, false, false,
                            HitReactionKind.NONE, HitReactionKind.NONE,
                            "ROUND 1 — Player (Red) vs Coach Kai (Blue) — Orthodox Stance!",
                            playerController, playerModel);
                    cam.setLocation(new Vector3f(BoxingSparringSystem.RING_CENTER_X - 0.15f, 1.85f, BoxingSparringSystem.RING_CENTER_Z - 3.65f));
                    cam.lookAt(new Vector3f(BoxingSparringSystem.RING_CENTER_X, 1.48f, BoxingSparringSystem.RING_CENTER_Z), Vector3f.UNIT_Y);
                });
                // Player lands Clean Cross -> Coach Kai head snaps back in directional hit reaction!
                addShot("p4_box_10_sparring_player_cross_hit", 18, () -> {
                    sparringSystem.setVerifySparringExchange(
                            BoxingMove.CROSS, null, false, false,
                            HitReactionKind.NONE, HitReactionKind.STRAIGHT_HEAD,
                            "CLEAN CROSS LANDED! Coach Kai recoils!",
                            playerController, playerModel);
                    cam.setLocation(new Vector3f(BoxingSparringSystem.RING_CENTER_X - 0.10f, 1.82f, BoxingSparringSystem.RING_CENTER_Z - 3.10f));
                    cam.lookAt(new Vector3f(BoxingSparringSystem.RING_CENTER_X, 1.54f, BoxingSparringSystem.RING_CENTER_Z), Vector3f.UNIT_Y);
                });
                // Coach Kai lands Left Hook -> Player snaps cleanly into hook hit reaction!
                addShot("p4_box_11_sparring_npc_hook_reaction", 18, () -> {
                    sparringSystem.setVerifySparringExchange(
                            null, BoxingMove.LEFT_HOOK, false, false,
                            HitReactionKind.HOOK_FROM_LEFT, HitReactionKind.NONE,
                            "Coach Kai landed LEFT HOOK! Player hit reaction!",
                            playerController, playerModel);
                    cam.setLocation(new Vector3f(BoxingSparringSystem.RING_CENTER_X + 0.10f, 1.82f, BoxingSparringSystem.RING_CENTER_Z - 3.10f));
                    cam.lookAt(new Vector3f(BoxingSparringSystem.RING_CENTER_X, 1.54f, BoxingSparringSystem.RING_CENTER_Z), Vector3f.UNIT_Y);
                });
                // End Sparring cleanly -> Player on West steps, gloves removed, Coach Kai back on floor!
                addShot("p4_box_12_sparring_exited_clean", 14, () -> {
                    sparringSystem.forceExitCleanly(playerController, playerModel, npcManager);
                    cam.setLocation(new Vector3f(3.80f, 1.75f, 3.60f));
                    cam.lookAt(new Vector3f(BoxingSparringSystem.RING_EXIT_POINT.x + 1.1f, 1.05f, BoxingSparringSystem.RING_EXIT_POINT.z), Vector3f.UNIT_Y);
                });
            }
            case "phase8" -> {
                // Phase 8 Comprehensive Visual QA & Real Hardware FPS Benchmark Suite:
                // 1. Player Character Close-Up (Face, Eyes Catchlight, Hair Strands, 1024px Fabric, Modern HUD)
                addShot("p8_01_player_closeup_face_hair_fabric", 24, () -> {
                    playerController.resetMotion();
                    playerController.getPosition().set(2.4f, 0f, -2.0f);
                    playerController.setFacingYaw(0f);
                    cam.setLocation(new Vector3f(2.74f, 1.48f, -0.58f));
                    cam.lookAt(new Vector3f(2.4f, 1.38f, -2.0f), Vector3f.UNIT_Y);
                });
                // 2. Real Live Ultra-Smooth Walking Stride across wide-open center aisle (+X via moveRight)
                addShot(null, 22, () -> {
                    playerController.resetMotion();
                    playerController.getPosition().set(-3.4f, 0f, -1.2f);
                    playerController.setFacingYaw(FastMath.HALF_PI);
                    moveFwd = false;
                    moveRight = true;
                    sprintHeld = false;
                });
                addShot("p8_02_locomotion_walk_stride", 2, () -> {
                    Vector3f p = playerController.getPosition();
                    cam.setLocation(new Vector3f(p.x + 1.05f, 1.12f, p.z + 2.35f));
                    cam.lookAt(new Vector3f(p.x, 0.90f, p.z), Vector3f.UNIT_Y);
                });
                // 3. Real Live Distinct Athletic Running Stride (forward lean, high knee drive, 90-deg bent-elbow pump!)
                addShot(null, 20, () -> {
                    moveFwd = false;
                    moveRight = true;
                    sprintHeld = true;
                });
                addShot("p8_03_locomotion_run_stride", 2, () -> {
                    Vector3f p = playerController.getPosition();
                    cam.setLocation(new Vector3f(p.x + 1.15f, 1.12f, p.z + 2.40f));
                    cam.lookAt(new Vector3f(p.x, 0.90f, p.z), Vector3f.UNIT_Y);
                });
                // 4. Equipment Detailing, Flooring, Spec Plaques, Mirrors & Modern [E] Prompt + Equipment-Zone FPS Log
                addShot(null, 36, () -> {
                    moveFwd = false;
                    moveRight = false;
                    sprintHeld = false;
                    playerController.resetMotion();
                    playerController.getPosition().set(13.4f, 0f, -8.10f);
                    playerController.setFacingYaw(FastMath.PI);
                    cam.setLocation(new Vector3f(10.6f, 1.62f, -5.6f));
                    cam.lookAt(new Vector3f(13.2f, 1.08f, -9.2f), Vector3f.UNIT_Y);
                });
                addShot("p8_04_gym_equipment_and_hud", 4, () -> {
                    System.out.println("INFO: Phase8 Benchmark [Equipment Zone] FPS=" + latestMeasuredFps
                            + " Quality=" + visualPipeline.getQualityLevel().getLabel());
                    cam.setLocation(new Vector3f(10.6f, 1.62f, -5.6f));
                    cam.lookAt(new Vector3f(13.2f, 1.08f, -9.2f), Vector3f.UNIT_Y);
                });
                // 5. Redesigned Modern Glassmorphic Locker Room Menu
                final Vector3f poseSpot = LockerRoomPosingSystem.POSING_SPOT;
                addShot("p8_05_locker_menu_modern_ui", 20, () -> {
                    playerController.getPosition().set(poseSpot.x, 0f, poseSpot.z);
                    playerController.setFacingYaw(0f);
                    lockerPosingSystem.openLockerMenu(playerController.getPosition(), playerStats, playerModel);
                    cam.setLocation(new Vector3f(2.55f, 1.32f, 8.35f));
                    cam.lookAt(new Vector3f(4.12f, 1.02f, 10.65f), Vector3f.UNIT_Y);
                });
                // 6..12. Mirror-Based Bodybuilding Posing (FULL-LENGTH LockerPosingMirror + 16-Pose Library!)
                // Positioned in South-East corridor looking past shirtless player directly into LockerPosingMirror!
                final Vector3f mirrorCamPos = new Vector3f(2.58f, 1.24f, 8.48f);
                final Vector3f mirrorCamLook = new Vector3f(4.18f, 1.00f, 10.88f);
                addShot("p8_06_mirror_pose_01_front_double_biceps", 36, () -> {
                    lockerPosingSystem.closeLockerMenu();
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.POSING, 0f,
                            BodybuildingPose.FRONT_DOUBLE_BICEPS, playerController, playerModel);
                    cam.setLocation(mirrorCamPos);
                    cam.lookAt(mirrorCamLook, Vector3f.UNIT_Y);
                });
                addShot("p8_07_mirror_pose_04_front_most_muscular", 28, () -> {
                    System.out.println("INFO: Phase8 Benchmark [Locker Mirror Posing] FPS=" + latestMeasuredFps);
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.POSING, 0f,
                            BodybuildingPose.FRONT_MOST_MUSCULAR, playerController, playerModel);
                    cam.setLocation(mirrorCamPos);
                    cam.lookAt(mirrorCamLook, Vector3f.UNIT_Y);
                });
                addShot("p8_08_mirror_pose_06_side_chest_left", 28, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.POSING, 0f,
                            BodybuildingPose.SIDE_CHEST_LEFT, playerController, playerModel);
                    cam.setLocation(mirrorCamPos);
                    cam.lookAt(mirrorCamLook, Vector3f.UNIT_Y);
                });
                addShot("p8_09_mirror_pose_09_side_triceps_right", 28, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.POSING, 0f,
                            BodybuildingPose.SIDE_TRICEPS_RIGHT, playerController, playerModel);
                    cam.setLocation(mirrorCamPos);
                    cam.lookAt(mirrorCamLook, Vector3f.UNIT_Y);
                });
                addShot("p8_10_mirror_pose_10_back_double_biceps", 28, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.POSING, 0f,
                            BodybuildingPose.BACK_DOUBLE_BICEPS, playerController, playerModel);
                    cam.setLocation(mirrorCamPos);
                    cam.lookAt(mirrorCamLook, Vector3f.UNIT_Y);
                });
                addShot("p8_11_mirror_pose_13_classic_vacuum", 28, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.POSING, 0f,
                            BodybuildingPose.CLASSIC_VACUUM, playerController, playerModel);
                    cam.setLocation(mirrorCamPos);
                    cam.lookAt(mirrorCamLook, Vector3f.UNIT_Y);
                });
                addShot("p8_12_mirror_pose_16_classic_bodybuilding", 28, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.POSING, 0f,
                            BodybuildingPose.CLASSIC_BODYBUILDING_POSE, playerController, playerModel);
                    cam.setLocation(mirrorCamPos);
                    cam.lookAt(mirrorCamLook, Vector3f.UNIT_Y);
                });
                // 13. Clean Shirt Restoration + Modern NPC Dialogue Box (Coach Maya)
                addShot("p8_13_modern_dialogue_ui", 20, () -> {
                    lockerPosingSystem.forceRestoreOutfitAndExit(playerController, playerModel);
                    NpcAgent maya = npcById("coach_maya");
                    if (maya != null) {
                        playerController.getPosition().set(maya.getPosition().x + 0.6f, 0f, maya.getPosition().z + 1.45f);
                        startDialogueWith(maya);
                        orbit(maya.getPosition(), maya.getFacingYaw(), 0.25f, 2.25f, 1.42f, 1.25f);
                    }
                });
                // 14. Outdoor Street Workout Park + Steady-State Outdoor FPS Telemetry Log
                addShot(null, 42, () -> {
                    dialogueUI.closeDialogue(npcManager);
                    playerController.getPosition().set(-3.5f, 0f, -15.4f);
                    playerController.setFacingYaw(FastMath.PI);
                    cam.setLocation(new Vector3f(-7.8f, 2.75f, -12.4f));
                    cam.lookAt(new Vector3f(-1.2f, 1.25f, -18.0f), Vector3f.UNIT_Y);
                });
                addShot("p8_14_outdoor_park_and_fps", 4, () -> {
                    System.out.println("INFO: Phase8 Benchmark [Outdoor Park] FPS=" + latestMeasuredFps);
                    cam.setLocation(new Vector3f(-7.8f, 2.75f, -12.4f));
                    cam.lookAt(new Vector3f(-1.2f, 1.25f, -18.0f), Vector3f.UNIT_Y);
                });
            }
            case "pecdeck" -> {
                // Phase 5 Visual Verification Suite: Realistic Pec Deck / Butterfly Machine Exercise
                // Covers seated alignment, backrest & flat feet, vertical handle grips, concentric/peak/eccentric fly,
                // articulated overhead cams + rising weight stack, and real graceful stand-up exit!
                final float px = 13.4f;
                final float pz = -9.5f;
                addShot(null, 2, () -> {
                    playerController.getPosition().set(px, 0f, pz + 1.38f);
                    playerController.setFacingYaw(FastMath.PI);
                    exerciseManager.startStationDirectly("PecDeckMachine_1", playerController, playerModel);
                });
                // 1. Open Starting Position — Front 3/4 (seated centered, arms open wide, fingers wrapped on vertical grips)
                addShot("p5_pd_01_open_start_front", 96, () -> {
                    PecDeckController pd = exerciseManager.getActivePecDeckController();
                    if (pd != null) pd.setVerifyContraction(0.0f);
                    cam.setLocation(new Vector3f(px - 1.10f, 1.38f, pz + 2.35f));
                    cam.lookAt(new Vector3f(px, 0.96f, pz + 0.34f), Vector3f.UNIT_Y);
                });
                // 2. Open Starting Position — Side Profile (back flush on BackPad, glutes flush on SeatPad, feet flat on floor)
                addShot("p5_pd_02_open_start_side", 16, () -> {
                    PecDeckController pd = exerciseManager.getActivePecDeckController();
                    if (pd != null) pd.setVerifyContraction(0.0f);
                    cam.setLocation(new Vector3f(px - 2.05f, 1.06f, pz + 0.65f));
                    cam.lookAt(new Vector3f(px, 0.86f, pz + 0.34f), Vector3f.UNIT_Y);
                });
                // 3. Mid-Concentric Closing Phase (symmetric inward chest fly arc, handles & cams rotating inward)
                addShot("p5_pd_03_mid_concentric", 18, () -> {
                    PecDeckController pd = exerciseManager.getActivePecDeckController();
                    if (pd != null) pd.setVerifyContraction(0.22f);
                    cam.setLocation(new Vector3f(px + 1.05f, 1.44f, pz + 2.28f));
                    cam.lookAt(new Vector3f(px, 1.02f, pz + 0.42f), Vector3f.UNIT_Y);
                });
                // 4. Peak Contraction — Front 3/4 (full symmetric squeeze at sternum, proud chest, elbows naturally bent)
                addShot("p5_pd_04_peak_contraction_front", 20, () -> {
                    PecDeckController pd = exerciseManager.getActivePecDeckController();
                    if (pd != null) pd.setVerifyContraction(0.48f);
                    cam.setLocation(new Vector3f(px - 0.95f, 1.38f, pz + 2.20f));
                    cam.lookAt(new Vector3f(px, 1.02f, pz + 0.48f), Vector3f.UNIT_Y);
                });
                // 5. Peak Contraction — Hands & Grips Close-Up (palms locked on vertical rubber handles, thumbs UP, zero clipping)
                addShot("p5_pd_05_peak_hands_closeup", 12, () -> {
                    PecDeckController pd = exerciseManager.getActivePecDeckController();
                    if (pd != null) pd.setVerifyContraction(0.48f);
                    cam.setLocation(new Vector3f(px + 0.62f, 1.24f, pz + 1.56f));
                    cam.lookAt(new Vector3f(px, 1.08f, pz + 0.66f), Vector3f.UNIT_Y);
                });
                // 6. Peak Contraction — Side-Rear 3/4 showing rotated overhead cams AND elevated rear WeightStackMoving!
                addShot("p5_pd_06_peak_side_weightstack", 12, () -> {
                    PecDeckController pd = exerciseManager.getActivePecDeckController();
                    if (pd != null) pd.setVerifyContraction(0.48f);
                    cam.setLocation(new Vector3f(px - 1.92f, 1.48f, pz + 0.28f));
                    cam.lookAt(new Vector3f(px, 1.18f, pz - 0.08f), Vector3f.UNIT_Y);
                });
                // 7. Controlled Eccentric Return (arms opening smoothly back along machine path)
                addShot("p5_pd_07_eccentric_return", 18, () -> {
                    PecDeckController pd = exerciseManager.getActivePecDeckController();
                    if (pd != null) pd.setVerifyContraction(0.76f);
                    cam.setLocation(new Vector3f(px - 1.05f, 1.42f, pz + 2.30f));
                    cam.lookAt(new Vector3f(px, 1.00f, pz + 0.40f), Vector3f.UNIT_Y);
                });
                // 8. Real Graceful Exit: handles return to open rest, weight stack drops, player stands cleanly clear!
                addShot(null, 2, () -> {
                    PecDeckController pd = exerciseManager.getActivePecDeckController();
                    if (pd != null) pd.setVerifyContraction(-1f);
                    exerciseManager.requestFinish();
                });
                addShot("p5_pd_08_exited_clean", 90, () -> {
                    cam.setLocation(new Vector3f(px - 1.45f, 1.45f, pz + 2.85f));
                    cam.lookAt(new Vector3f(px, 1.00f, pz + 0.55f), Vector3f.UNIT_Y);
                });
            }
            case "phase3" -> {
                // Phase 3 Visual Verification Suite: Locker Room Menu, Realistic Shirt Removal Stages,
                // ALL 8 Bodybuilding Poses, Side/Back Inspection, and Clean Outfit Restoration!
                final Vector3f spot = LockerRoomPosingSystem.POSING_SPOT;
                // 1. Inside Locker Room + [E] Locker Room Menu showing "Bodybuilding Posing"
                addShot("p3_01_locker_menu", 10, () -> {
                    playerController.getPosition().set(spot.x, 0f, spot.z);
                    playerController.setFacingYaw(FastMath.PI);
                    lockerPosingSystem.openLockerMenu(playerController.getPosition(), playerStats, playerModel);
                    cam.setLocation(new Vector3f(spot.x, 1.38f, spot.z - 2.65f));
                    cam.lookAt(new Vector3f(spot.x, 1.05f, spot.z), Vector3f.UNIT_Y);
                });
                // 2. Shirt Removal Stage 1-4: Hands gripping lower waist hem on intact GPU-skinned shirt
                addShot("p3_02_shirt_reach_hem", 14, () -> {
                    lockerPosingSystem.closeLockerMenu();
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.REMOVING_SHIRT, 0.15f, null, playerController, playerModel);
                    cam.setLocation(new Vector3f(spot.x + 0.55f, 1.24f, spot.z - 2.25f));
                    cam.lookAt(new Vector3f(spot.x, 1.05f, spot.z), Vector3f.UNIT_Y);
                });
                // 3. Shirt Removal Stage 6-8: Hands physically gripping hem & lifting shirt cleanly up over bare abs!
                addShot("p3_03_shirt_lift_chest", 16, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.REMOVING_SHIRT, 0.36f, null, playerController, playerModel);
                    cam.setLocation(new Vector3f(spot.x + 0.55f, 1.28f, spot.z - 2.25f));
                    cam.lookAt(new Vector3f(spot.x, 1.12f, spot.z), Vector3f.UNIT_Y);
                });
                // 4. Shirt Removal Stage 9-11: Shirt held in both hands passing cleanly over & in front of head!
                addShot("p3_04_shirt_over_head", 18, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.REMOVING_SHIRT, 0.66f, null, playerController, playerModel);
                    cam.setLocation(new Vector3f(spot.x + 0.85f, 1.44f, spot.z - 2.40f));
                    cam.lookAt(new Vector3f(spot.x, 1.38f, spot.z), Vector3f.UNIT_Y);
                });
                // 5. Shirt Removal Stage 12: Right hand lowering gathered shirt cleanly to side while left arm relaxes
                addShot("p3_05_shirt_set_aside", 18, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.REMOVING_SHIRT, 0.83f, null, playerController, playerModel);
                    cam.setLocation(new Vector3f(spot.x + 0.65f, 1.22f, spot.z - 2.40f));
                    cam.lookAt(new Vector3f(spot.x, 1.08f, spot.z), Vector3f.UNIT_Y);
                });

                // 6..13. ALL 8 Classic Bodybuilding Poses (held cleanly with right-docked Posing HUD!)
                String[] poseFiles = {
                        "p3_06_pose1_front_double_biceps",
                        "p3_07_pose2_front_lat_spread",
                        "p3_08_pose3_side_chest",
                        "p3_09_pose4_side_triceps",
                        "p3_10_pose5_back_double_biceps",
                        "p3_11_pose6_back_lat_spread",
                        "p3_12_pose7_most_muscular",
                        "p3_13_pose8_ab_and_thigh"
                };
                BodybuildingPose[] allPoses = BodybuildingPose.values();
                for (int i = 0; i < Math.min(allPoses.length, poseFiles.length); i++) {
                    final BodybuildingPose pose = allPoses[i];
                    addShot(poseFiles[i], 24, () -> {
                        lockerPosingSystem.setVerifySnapshot(PosingPhase.POSING, 0f, pose, playerController, playerModel);
                        cam.setLocation(new Vector3f(spot.x + 0.18f, 1.18f, spot.z - 2.58f));
                        cam.lookAt(new Vector3f(spot.x + 0.18f, 0.96f, spot.z), Vector3f.UNIT_Y);
                    });
                }

                // 14. Put Shirt Back On: Verified restored Tracksuit Jacket & normal standing posture (zero duplicates!)
                addShot("p3_14_shirt_restored_final", 14, () -> {
                    lockerPosingSystem.setVerifySnapshot(PosingPhase.INACTIVE, 0f, null, playerController, playerModel);
                    playerController.getPosition().set(spot.x, 0f, spot.z);
                    playerController.setFacingYaw(FastMath.PI);
                    cam.setLocation(new Vector3f(spot.x, 1.22f, spot.z - 2.55f));
                    cam.lookAt(new Vector3f(spot.x, 0.98f, spot.z), Vector3f.UNIT_Y);
                });
            }
            case "phase1" -> {
                // Phase 1 Verification Suite: Posters (close/medium/far/oblique), Modern Typography, & All 4 Mirrors
                // 1. Close-up Ronnie Coleman + Free Weights Zone Sign + Street Workout Arch Sign
                addShot("p1_01_poster_ronnie_close", 8, () -> {
                    cam.setLocation(new Vector3f(-6.75f, 1.90f, -7.2f));
                    cam.lookAt(new Vector3f(-6.75f, 2.05f, -GYM_DEPTH * 0.5f), Vector3f.UNIT_Y);
                });
                // 2. Oblique angle CBUM + Ronnie + Free Weights (verifies zero z-fighting & crisp 16x anisotropy!)
                addShot("p1_02_posters_oblique_north", 8, () -> {
                    cam.setLocation(new Vector3f(-11.2f, 1.85f, -5.8f));
                    cam.lookAt(new Vector3f(-14.5f, 2.05f, -GYM_DEPTH * 0.5f), Vector3f.UNIT_Y);
                });
                // 3. Far distance North Wall panorama (verifies linear-light mipmaps: zero fading/vanishing text!)
                addShot("p1_03_posters_far_panorama", 8, () -> {
                    cam.setLocation(new Vector3f(-2.5f, 2.25f, 4.8f));
                    cam.lookAt(new Vector3f(-2.5f, 2.35f, -GYM_DEPTH * 0.5f), Vector3f.UNIT_Y);
                });
                // 4. Reception Branding Sign + Welcome Members Info Stand (verifies aspect ratio & zero squashing!)
                addShot("p1_04_reception_branding_stand", 8, () -> {
                    cam.setLocation(new Vector3f(-0.35f, 1.75f, -4.4f));
                    cam.lookAt(new Vector3f(0.10f, 1.85f, -11.2f), Vector3f.UNIT_Y);
                });
                // 5. West Wall: Discipline Mural + Sam Sulek Poster (verifies zero pilaster clipping!)
                addShot("p1_05_west_mural_and_sulek", 8, () -> {
                    cam.setLocation(new Vector3f(-11.5f, 1.95f, 1.8f));
                    cam.lookAt(new Vector3f(-GYM_WIDTH * 0.5f, 1.95f, 1.6f), Vector3f.UNIT_Y);
                });
                // 6. South Wall: Cardio Zone Sign + Noel Deyzel Poster + Locker Room Portal Sign
                addShot("p1_06_south_cardio_noel_locker", 8, () -> {
                    cam.setLocation(new Vector3f(-8.2f, 2.05f, 3.2f));
                    cam.lookAt(new Vector3f(-9.8f, 2.15f, GYM_DEPTH * 0.5f), Vector3f.UNIT_Y);
                });
                // 7. Recovery Cafe Sign + Nutrition Menu Board + Locker Sign
                addShot("p1_07_cafe_sign_and_menu", 8, () -> {
                    cam.setLocation(new Vector3f(-1.2f, 1.85f, 6.0f));
                    cam.lookAt(new Vector3f(-3.1f, 1.65f, 2.6f), Vector3f.UNIT_Y);
                });
                // 8. Large Free Weight Wall Mirror — Close Front-Angled with Player & Equipment Reflected (High Quality)
                addShot("p1_08_mirror_freeweights_close", 10, () -> {
                    playerController.getPosition().set(-15.4f, 0f, -7.8f);
                    playerController.facePoint(new Vector3f(-17.9f, 0f, -7.8f));
                    cam.setLocation(new Vector3f(-12.6f, 1.62f, -5.8f));
                    cam.lookAt(new Vector3f(-17.9f, 1.48f, -7.85f), Vector3f.UNIT_Y);
                });
                // 9. East Strength Wall Mirror + Arnold & Kevin Levrone Posters
                addShot("p1_09_mirror_east_strength", 10, () -> {
                    playerController.getPosition().set(15.2f, 0f, -7.8f);
                    playerController.facePoint(new Vector3f(17.9f, 0f, -7.8f));
                    cam.setLocation(new Vector3f(12.0f, 1.65f, -5.2f));
                    cam.lookAt(new Vector3f(17.9f, 1.52f, -7.6f), Vector3f.UNIT_Y);
                });
                // 10. Freestanding Physique Posing Mirror (close reflection clarity check!)
                addShot("p1_10_mirror_physique_closeup", 10, () -> {
                    float mx = GymZoneBuilder.toWorldX(955);
                    float mz = GymZoneBuilder.toWorldZ(725);
                    playerController.getPosition().set(mx - 0.15f, 0f, mz + 1.85f);
                    playerController.facePoint(new Vector3f(mx, 0f, mz));
                    cam.setLocation(new Vector3f(mx + 1.15f, 1.55f, mz + 3.55f));
                    cam.lookAt(new Vector3f(mx, 1.18f, mz), Vector3f.UNIT_Y);
                });
                // 11. Locker Room Grooming Vanity Mirror (reflection + Cardio/Noel clarity through glass)
                addShot("p1_11_mirror_locker_vanity", 10, () -> {
                    playerController.getPosition().set(0.30f, 0f, 9.65f);
                    playerController.facePoint(new Vector3f(0.30f, 0f, GYM_DEPTH * 0.5f));
                    cam.setLocation(new Vector3f(-1.25f, 1.72f, 8.25f));
                    cam.lookAt(new Vector3f(0.40f, 1.72f, GYM_DEPTH * 0.5f), Vector3f.UNIT_Y);
                });
                // 12. Ultra Quality Large Free Weight Mirror + Posters Full-Res Check
                addShot("p1_12_ultra_mirror_freeweights", 12, () -> {
                    visualPipeline.setQualityLevel(QualityLevel.ULTRA);
                    npcManager.setShadowDistance(QualityLevel.ULTRA.getNpcShadowDistance());
                    playerController.getPosition().set(-15.4f, 0f, -7.8f);
                    playerController.facePoint(new Vector3f(-17.9f, 0f, -7.8f));
                    cam.setLocation(new Vector3f(-12.6f, 1.62f, -5.8f));
                    cam.lookAt(new Vector3f(-17.9f, 1.48f, -7.85f), Vector3f.UNIT_Y);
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
            BufferUtils.destroyDirectBuffer(buf);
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
        if (lockerPosingSystem != null) {
            lockerPosingSystem.cleanup();
        }
        if (boxingUI != null) {
            boxingUI.hideAll();
        }
        if (modernHud != null) {
            modernHud.cleanup();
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
