package com.irontitan.jme;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymEquipmentRegistry.EquipmentStation;
import com.irontitan.jme.GymVisualPipeline.QualityLevel;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAssetManager;
import com.irontitan.jme.character.CharacterModelFactory;
import com.irontitan.jme.character.NpcManager;
import com.irontitan.jme.character.NpcManager.NpcAgent;
import com.irontitan.jme.exercise.ExerciseInteractionManager;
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
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.system.AppSettings;
import com.jme3.texture.Image;
import com.jme3.util.BufferUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;

/**
 * Step 3B: jMonkeyEngine 3D gym with PBR materials, zone lighting, shadows,
 * post-processing color grading, painted walls with quotes, and Step 3 player/camera.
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

    private GymCollisionWorld collisionWorld;
    private GymEquipmentRegistry equipmentRegistry;
    private CharacterStats playerStats;
    private ExerciseInteractionManager exerciseManager;
    private FemaleNpcRejectionCinematic rejectionCinematic;
    private PlayerController playerController;
    private CharacterAssetManager characterAssetManager;
    private PlayerModel playerModel;
    private NpcManager npcManager;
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
        // Native 1080p with FXAA anti-aliasing (keeps 60 FPS on integrated GPUs with FilterPostProcessor)
        settings.setResolution(1920, 1080);
        settings.setFrameRate(60);
        settings.setVSync(false);
        settings.setSamples(0);
        app.setSettings(settings);
        app.setShowSettings(false);
        app.start();
    }

    @Override
    public void simpleInitApp() {
        setDisplayStatView(false);
        setDisplayFps(false);
        flyCam.setEnabled(false);
        cam.setFrustumPerspective(45f, (float) cam.getWidth() / cam.getHeight(), 0.12f, 160f);
        viewPort.setBackgroundColor(new ColorRGBA(0.11f, 0.13f, 0.17f, 1.0f));
        rootNode.setShadowMode(ShadowMode.CastAndReceive);

        buildGymBaseFloor();
        rootNode.attachChild(new GymZoneBuilder(assetManager).buildAllZones(assetManager));

        collisionWorld = new GymCollisionWorld();
        equipmentRegistry = new GymEquipmentRegistry();
        playerStats = new CharacterStats(10.0);
        playerController = new PlayerController();
        characterAssetManager = new CharacterAssetManager(assetManager);
        CharacterModelFactory characterFactory = new CharacterModelFactory(characterAssetManager);
        playerModel = new PlayerModel(characterFactory);
        rootNode.attachChild(playerModel.getNode());
        exerciseManager = new ExerciseInteractionManager(assetManager, rootNode, playerStats);
        npcManager = new NpcManager(characterFactory);
        rootNode.attachChild(npcManager.getNpcRoot());
        cameraController = new ThirdPersonCameraController();
        visualPipeline = new GymVisualPipeline(assetManager, viewPort, rootNode, settings.getSamples());

        setupHud();
        rejectionCinematic = new FemaleNpcRejectionCinematic(
                assetManager, guiNode, settings.getWidth(), settings.getHeight());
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
        boolean exercising = exerciseManager.isActive();
        if (!inCinematic && !exercising) {
            playerController.update(
                    dt,
                    moveFwd, moveBack, moveLeft, moveRight,
                    sprintHeld,
                    cameraController.isFirstPerson(),
                    cameraController.getYaw(),
                    collisionWorld
            );
        }

        if (inCinematic) {
            rejectionCinematic.update(dt, playerController, playerModel, npcManager, cam, cameraController.isFirstPerson());
        } else {
            String repMsg = exerciseManager.update(dt, playerController, playerModel);
            if (repMsg != null) {
                setStatus(repMsg);
            }
            if (verifyMode == null) {
                cameraController.update(cam, playerController.getPosition(), collisionWorld, dt);
            }
        }

        if (promptText != null) {
            if (inCinematic) {
                promptText.setText("");
            } else if (!exercising && npcManager.findNearestFemaleNpc(playerController.getPosition(), 2.6f) != null) {
                promptText.setText("Press E to Talk");
            } else {
                promptText.setText(exerciseManager.getPromptHint(playerController.getPosition()));
            }
        }

        playerModel.updateVisual(playerController, cameraController.isFirstPerson(), exercising || inCinematic, dt);
        npcManager.update(dt, collisionWorld, playerController.getPosition());

        if (verifyMode != null) {
            runVerifyQueue();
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
                fpsText.setText("FPS: " + fps + " | Quality [F4]: " + visualPipeline.getQualityLevel().getLabel());
            }
            if (warmupTimer <= 0f && visualPipeline.getQualityLevel() == QualityLevel.HIGH && fps < 45) {
                lowFpsDuration += fpsTimer;
                if (lowFpsDuration >= 2.5f) {
                    visualPipeline.setQualityLevel(QualityLevel.MEDIUM);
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

    private void setupHud() {
        guiFont = assetManager.loadFont("Interface/Fonts/Default.fnt");
        fpsText = new BitmapText(guiFont);
        fpsText.setSize(guiFont.getCharSet().getRenderedSize());
        fpsText.setColor(ColorRGBA.Green);
        fpsText.setText("FPS: --");
        fpsText.setLocalTranslation(12f, settings.getHeight() - 12f, 0f);
        guiNode.attachChild(fpsText);

        statusText = new BitmapText(guiFont);
        statusText.setSize(guiFont.getCharSet().getRenderedSize());
        statusText.setColor(ColorRGBA.Yellow);
        statusText.setText("TPP Mode | WASD Move | Shift/Space Sprint/Dash | V Switch View | E Exercise | Esc Cursor");
        statusText.setLocalTranslation(12f, 28f, 0f);
        guiNode.attachChild(statusText);
        statusClearTimer = 5.0f;

        promptText = new BitmapText(guiFont);
        promptText.setSize(guiFont.getCharSet().getRenderedSize());
        promptText.setColor(ColorRGBA.Cyan);
        promptText.setText("");
        promptText.setLocalTranslation(12f, 54f, 0f);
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

        // Movement & sprint/dash
        inputManager.addMapping("MoveFwd", new KeyTrigger(KeyInput.KEY_W), new KeyTrigger(KeyInput.KEY_UP));
        inputManager.addMapping("MoveBack", new KeyTrigger(KeyInput.KEY_S), new KeyTrigger(KeyInput.KEY_DOWN));
        inputManager.addMapping("MoveLeft", new KeyTrigger(KeyInput.KEY_A), new KeyTrigger(KeyInput.KEY_LEFT));
        inputManager.addMapping("MoveRight", new KeyTrigger(KeyInput.KEY_D), new KeyTrigger(KeyInput.KEY_RIGHT));
        inputManager.addMapping("Sprint", new KeyTrigger(KeyInput.KEY_LSHIFT), new KeyTrigger(KeyInput.KEY_RSHIFT));
        inputManager.addMapping("Dash", new KeyTrigger(KeyInput.KEY_SPACE));

        // Camera & system
        inputManager.addMapping("ToggleView", new KeyTrigger(KeyInput.KEY_V));
        inputManager.addMapping("ToggleCursor", new KeyTrigger(KeyInput.KEY_ESCAPE));
        inputManager.addMapping("ToggleFps", new KeyTrigger(KeyInput.KEY_F3));
        inputManager.addMapping("ToggleQuality", new KeyTrigger(KeyInput.KEY_F4));

        // Mouse look
        inputManager.addMapping("LookLeft", new MouseAxisTrigger(MouseInput.AXIS_X, true));
        inputManager.addMapping("LookRight", new MouseAxisTrigger(MouseInput.AXIS_X, false));
        inputManager.addMapping("LookUp", new MouseAxisTrigger(MouseInput.AXIS_Y, false));
        inputManager.addMapping("LookDown", new MouseAxisTrigger(MouseInput.AXIS_Y, true));

        // 2D-mapped action stubs (preserved for Step 4+)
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
                    if (isPressed && !exerciseManager.isActive() && !rejectionCinematic.isActive()) {
                        playerController.triggerDash(moveFwd, moveBack, moveLeft, moveRight, cameraController.getYaw());
                    }
                }
                case "ToggleView" -> {
                    if (isPressed) {
                        cameraController.toggleFirstPerson();
                        setStatus(cameraController.isFirstPerson() ? "First-Person View (V)" : "Third-Person View (V)");
                    }
                }
                case "ToggleCursor" -> {
                    if (isPressed) {
                        setCursorCaptured(!cursorCaptured);
                        setStatus(cursorCaptured ? "Cursor Captured" : "Cursor Released (Press Esc to resume)");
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
                        setStatus("Graphics Quality [F4]: " + next.getLabel());
                    }
                }
                case "UseEquipment" -> {
                    if (isPressed) {
                        if (rejectionCinematic.isActive()) {
                            return;
                        }
                        if (!exerciseManager.isActive()) {
                            NpcAgent femaleNpc = npcManager.findNearestFemaleNpc(playerController.getPosition(), 2.6f);
                            if (femaleNpc != null) {
                                rejectionCinematic.start(femaleNpc, playerController, playerModel, npcManager);
                                return;
                            }
                        }
                        String msg = exerciseManager.handleInteract(playerController, playerModel);
                        if (msg != null) {
                            setStatus(msg);
                        } else {
                            EquipmentStation station = equipmentRegistry.findNearest(playerController.getPosition());
                            if (station != null) {
                                playerController.facePoint(station.getPosition());
                                playerModel.triggerAction(station.getExerciseAnim(), 2.6f);
                                setStatus("[E] " + station.getName() + " — " + station.getExerciseAnim().name().replace('_', ' '));
                            } else {
                                setStatus("[E] Move closer to gym equipment or a member.");
                            }
                        }
                    }
                }
                case "Flex" -> {
                    if (isPressed && !exerciseManager.isActive() && !rejectionCinematic.isActive()) {
                        playerModel.triggerAction(AnimState.FLEXING, 1.5f);
                        setStatus("[B] Flexing!");
                    }
                }
                case "Talk" -> {
                    if (isPressed && !exerciseManager.isActive() && !rejectionCinematic.isActive()) {
                        NpcAgent npc = npcManager.findNearestNpc(playerController.getPosition(), 3.2f);
                        if (npc != null) {
                            setStatus(npc.getDefinition().getDisplayName() + ": \"" + npc.getDefinition().getDialogueLine() + "\"");
                        } else {
                            setStatus("[T] Move closer to a gym member to talk.");
                        }
                    }
                }
                case "FightLight" -> {
                    if (isPressed && !exerciseManager.isActive() && !rejectionCinematic.isActive()) {
                        playerModel.triggerAction(AnimState.PUNCHING, 0.55f);
                        setStatus("[J] Light Punch!");
                    }
                }
                case "FightHeavy" -> {
                    if (isPressed && !exerciseManager.isActive() && !rejectionCinematic.isActive()) {
                        playerModel.triggerAction(AnimState.KICKING, 0.65f);
                        setStatus("[K] Heavy Kick!");
                    }
                }
                case "FightBlock" -> {
                    if (isPressed && !exerciseManager.isActive() && !rejectionCinematic.isActive()) {
                        playerModel.triggerAction(AnimState.BLOCKING, 0.8f);
                        setStatus("[L] Guard Block!");
                    }
                }
                case "FightSpecial" -> {
                    if (isPressed && !exerciseManager.isActive() && !rejectionCinematic.isActive()) {
                        playerModel.triggerAction(AnimState.SHOULDER_PRESS, 1.0f);
                        setStatus("[U] Special Move!");
                    }
                }
                case "ToggleSound" -> {
                    if (isPressed) {
                        SoundFX.toggleMute();
                        setStatus("[M] Sound: " + (SoundFX.isMuted() ? "Muted" : "On"));
                    }
                }
                case "ToggleGuide" -> { if (isPressed) setStatus("WASD Move | Shift/Space Sprint/Dash | V View | E Exercise | B Flex | T Talk | J/K/L Fight | F3/F4"); }
                default -> {}
            }
        }, "MoveFwd", "MoveBack", "MoveLeft", "MoveRight", "Sprint", "Dash",
                "ToggleView", "ToggleCursor", "ToggleFps", "ToggleQuality",
                "UseEquipment", "Flex", "Talk", "FightLight", "FightHeavy",
                "FightBlock", "FightSpecial", "ToggleSound", "ToggleGuide");

        inputManager.addListener((AnalogListener) (name, value, tpf) -> {
            if (!cursorCaptured) {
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

    private void buildGymBaseFloor() {
        Node gymNode = new Node("GymBaseFloor");

        float floorThickness = 0.2f;
        Box floorBox = new Box(GYM_WIDTH / 2f, floorThickness / 2f, GYM_DEPTH / 2f);
        floorBox.scaleTextureCoordinates(new Vector2f(GYM_WIDTH * 0.45f, GYM_DEPTH * 0.45f));
        Geometry floorGeo = new Geometry("GymFloor", floorBox);
        floorGeo.setLocalTranslation(0f, -floorThickness / 2f, 0f);
        Material floorMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        floorMat.setTexture("BaseColorMap", GymTextureGenerator.createRubberMatTexture());
        floorMat.setTexture("NormalMap", GymTextureGenerator.createFloorTileNormalMap());
        floorMat.setColor("BaseColor", new ColorRGBA(0.88f, 0.90f, 0.94f, 1f));
        floorMat.setFloat("Metallic", 0.02f);
        floorMat.setFloat("Roughness", 0.84f);
        floorGeo.setMaterial(floorMat);
        floorGeo.setShadowMode(ShadowMode.Receive);
        gymNode.attachChild(floorGeo);

        // Center walkway accent strip
        Box walkwayBox = new Box(1.2f, 0.01f, GYM_DEPTH / 2f - 0.8f);
        walkwayBox.scaleTextureCoordinates(new Vector2f(1.2f, GYM_DEPTH * 0.45f));
        Geometry walkwayGeo = new Geometry("CenterWalkway", walkwayBox);
        walkwayGeo.setLocalTranslation(0f, 0.01f, 0f);
        Material walkwayMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        walkwayMat.setTexture("BaseColorMap", GymTextureGenerator.createInterlockingTileTexture());
        walkwayMat.setColor("BaseColor", new ColorRGBA(0.70f, 0.74f, 0.80f, 1f));
        walkwayMat.setFloat("Metallic", 0.04f);
        walkwayMat.setFloat("Roughness", 0.72f);
        walkwayGeo.setMaterial(walkwayMat);
        walkwayGeo.setShadowMode(ShadowMode.Receive);
        gymNode.attachChild(walkwayGeo);

        rootNode.attachChild(gymNode);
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
        for (NpcAgent agent : npcManager.getAgents()) {
            agent.setPausedForCinematic(true);
        }
        final Vector3f pPos = playerController.getPosition();
        final float pYaw = playerController.getFacingYaw();

        switch (mode) {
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
                addShot("male_sprint", 10, () -> {
                    playerModel.triggerAction(AnimState.SPRINTING, 6f);
                    orbit(pPos, pYaw, 1.5708f, 3.6f, 1.2f, 0.95f);
                });
                addShot("male_flex", 14, () -> {
                    playerModel.triggerAction(AnimState.FLEXING, 6f);
                    orbit(pPos, pYaw, 0.5f, 3.3f, 1.25f, 0.95f);
                });
                if (elena != null) {
                    for (String[] view : new String[][]{{"front", "0"}, {"back", "3.14159"}, {"side", "1.5708"}}) {
                        final float az = Float.parseFloat(view[1]);
                        addShot("female_" + view[0], 6,
                                () -> orbit(elena.getPosition(), elena.getFacingYaw(), az, 3.2f, 1.2f, 0.92f));
                    }
                }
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
            case "overhaul" -> {
                NpcAgent elena = npcById("elena");
                NpcAgent mia = npcById("mia");
                // Male full-body 360 views (idle)
                addShot("overhaul_male_front", 8, () -> orbit(pPos, pYaw, 0f, 3.1f, 1.15f, 0.92f));
                addShot("overhaul_male_back", 6, () -> orbit(pPos, pYaw, FastMath.PI, 3.1f, 1.15f, 0.92f));
                addShot("overhaul_male_side", 6, () -> orbit(pPos, pYaw, FastMath.HALF_PI, 3.1f, 1.15f, 0.92f));
                // Male face, hair & tracksuit collar close-up
                addShot("overhaul_male_face_hair", 6, () -> {
                    cam.setFrustumPerspective(45f, (float) cam.getWidth() / cam.getHeight(), 0.12f, 160f);
                    orbit(pPos, pYaw, 0.25f, 1.35f, 1.66f, 1.56f);
                });
                // Male 3D sneakers & trouser cuffs close-up
                addShot("overhaul_male_shoes", 6, () -> orbit(pPos, pYaw, 0.65f, 1.15f, 0.30f, 0.11f));
                // Male walking & sprinting animations
                addShot("overhaul_male_walk", 16, () -> {
                    playerModel.triggerAction(AnimState.WALKING, 6f);
                    orbit(pPos, pYaw, 1.15f, 3.3f, 1.12f, 0.90f);
                });
                addShot("overhaul_male_sprint", 16, () -> {
                    playerModel.triggerAction(AnimState.SPRINTING, 6f);
                    orbit(pPos, pYaw, 1.50f, 3.5f, 1.12f, 0.90f);
                });

                if (elena != null) {
                    Vector3f ePos = elena.getPosition();
                    float eYaw = elena.getFacingYaw();
                    addShot("overhaul_female_front", 6, () -> orbit(ePos, eYaw, 0f, 3.0f, 1.12f, 0.90f));
                    addShot("overhaul_female_back", 6, () -> orbit(ePos, eYaw, FastMath.PI, 3.0f, 1.12f, 0.90f));
                    addShot("overhaul_female_side", 6, () -> orbit(ePos, eYaw, FastMath.HALF_PI, 3.0f, 1.12f, 0.90f));
                    // Female face, hairline & ponytail close-up
                    addShot("overhaul_female_face_hair", 6, () -> orbit(ePos, eYaw, 0.28f, 1.25f, 1.60f, 1.54f));
                    // Female top/back scalp coverage check (high camera angle)
                    addShot("overhaul_female_scalp_top", 6, () -> orbit(ePos, eYaw, 2.55f, 1.25f, 2.05f, 1.62f));
                    // Female sneakers & legging cuffs close-up
                    addShot("overhaul_female_shoes", 6, () -> orbit(ePos, eYaw, 0.65f, 1.10f, 0.28f, 0.11f));
                }
                if (mia != null) {
                    Vector3f mPos = mia.getPosition();
                    float mYaw = mia.getFacingYaw();
                    addShot("overhaul_mia_front", 6, () -> orbit(mPos, mYaw, 0.22f, 2.8f, 1.15f, 0.92f));
                }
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
        if (characterAssetManager != null) {
            characterAssetManager.cleanup();
        }
        super.destroy();
    }
}
