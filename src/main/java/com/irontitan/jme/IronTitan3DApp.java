package com.irontitan.jme;

import com.jme3.app.SimpleApplication;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.system.AppSettings;

/**
 * Step 3: jMonkeyEngine 3D gym with playable character, PUBG/Free Fire TPP/FPP camera,
 * collision, and 2D-mapped controls.
 */
public class IronTitan3DApp extends SimpleApplication {

    // 1800 x 1160 2D world mapped at 50 px = 1 meter -> 36.0m x 23.2m
    public static final float GYM_WIDTH = 36.0f;
    public static final float GYM_DEPTH = 23.2f;

    private BitmapText fpsText;
    private BitmapText statusText;
    private boolean fpsVisible = true;
    private float fpsTimer = 0f;
    private int frameCount = 0;
    private float statusClearTimer = 0f;

    private GymCollisionWorld collisionWorld;
    private PlayerController playerController;
    private PlayerModel playerModel;
    private ThirdPersonCameraController cameraController;

    private boolean moveFwd, moveBack, moveLeft, moveRight, sprintHeld;
    private boolean cursorCaptured = true;

    public static void main(String[] args) {
        IronTitan3DApp app = new IronTitan3DApp();
        AppSettings settings = new AppSettings(true);
        settings.setTitle("Iron Titan Gym 3D");
        settings.setResolution(1280, 720);
        // Cap at 60 FPS with VSync/MSAA off to stay cool and smooth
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
        viewPort.setBackgroundColor(new ColorRGBA(0.08f, 0.09f, 0.12f, 1.0f));

        setupLighting();
        buildEmptyGymFloor();
        rootNode.attachChild(new GymZoneBuilder(assetManager).buildAllZones(assetManager));

        collisionWorld = new GymCollisionWorld();
        playerController = new PlayerController();
        playerModel = new PlayerModel(assetManager);
        rootNode.attachChild(playerModel.getNode());
        cameraController = new ThirdPersonCameraController();

        setupHud();
        setupInput();
        setCursorCaptured(true);
    }

    @Override
    public void simpleUpdate(float tpf) {
        float dt = Math.min(tpf, 0.05f);

        playerController.update(
                dt,
                moveFwd, moveBack, moveLeft, moveRight,
                sprintHeld,
                cameraController.isFirstPerson(),
                cameraController.getYaw(),
                collisionWorld
        );
        playerModel.updateVisual(playerController, cameraController.isFirstPerson());
        cameraController.update(cam, playerController.getPosition(), collisionWorld, dt);

        if (statusClearTimer > 0f) {
            statusClearTimer -= dt;
            if (statusClearTimer <= 0f && statusText != null) {
                statusText.setText("");
            }
        }

        if (!fpsVisible || fpsText == null) {
            return;
        }
        frameCount++;
        fpsTimer += tpf;
        if (fpsTimer >= 0.25f) {
            int fps = Math.round(frameCount / fpsTimer);
            fpsText.setText("FPS: " + fps);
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
        statusText.setText("TPP Mode | WASD Move | Shift/Space Sprint/Dash | V Switch View | Esc Cursor");
        statusText.setLocalTranslation(12f, 28f, 0f);
        guiNode.attachChild(statusText);
        statusClearTimer = 5.0f;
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
                    if (isPressed) {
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
                case "UseEquipment" -> { if (isPressed) setStatus("[E] Equipment interaction (coming in Step 4+)"); }
                case "Flex" -> { if (isPressed) setStatus("[B] Flex (coming in Step 4+)"); }
                case "Talk" -> { if (isPressed) setStatus("[T] Talk (coming in Step 4+)"); }
                case "FightLight" -> { if (isPressed) setStatus("[J] Light Punch (coming in Step 4+)"); }
                case "FightHeavy" -> { if (isPressed) setStatus("[K] Heavy Strike (coming in Step 4+)"); }
                case "FightBlock" -> { if (isPressed) setStatus("[L] Block (coming in Step 4+)"); }
                case "FightSpecial" -> { if (isPressed) setStatus("[U] Special Move (coming in Step 4+)"); }
                case "ToggleSound" -> { if (isPressed) setStatus("[M] Sound toggle (coming in Step 4+)"); }
                case "ToggleGuide" -> { if (isPressed) setStatus("[H] Guide (coming in Step 4+)"); }
                default -> {}
            }
        }, "MoveFwd", "MoveBack", "MoveLeft", "MoveRight", "Sprint", "Dash",
                "ToggleView", "ToggleCursor", "ToggleFps",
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

    private void setupLighting() {
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(new ColorRGBA(0.45f, 0.47f, 0.52f, 1.0f));
        rootNode.addLight(ambient);

        DirectionalLight sun = new DirectionalLight();
        sun.setDirection(new Vector3f(-0.45f, -0.85f, -0.35f).normalizeLocal());
        sun.setColor(new ColorRGBA(0.95f, 0.93f, 0.88f, 1.0f));
        rootNode.addLight(sun);
    }

    private void buildEmptyGymFloor() {
        Node gymNode = new Node("GymEnvironment");

        // Main rubberized gym floor slab
        float floorThickness = 0.2f;
        Box floorBox = new Box(GYM_WIDTH / 2f, floorThickness / 2f, GYM_DEPTH / 2f);
        Geometry floorGeo = new Geometry("GymFloor", floorBox);
        floorGeo.setLocalTranslation(0f, -floorThickness / 2f, 0f);
        floorGeo.setMaterial(createLitColorMaterial(
                new ColorRGBA(0.16f, 0.17f, 0.20f, 1.0f),
                new ColorRGBA(0.05f, 0.05f, 0.06f, 1.0f),
                8f));
        gymNode.attachChild(floorGeo);

        // Subtle center walkway accent strip
        Box walkwayBox = new Box(1.2f, 0.01f, GYM_DEPTH / 2f - 0.8f);
        Geometry walkwayGeo = new Geometry("CenterWalkway", walkwayBox);
        walkwayGeo.setLocalTranslation(0f, 0.01f, 0f);
        walkwayGeo.setMaterial(createLitColorMaterial(
                new ColorRGBA(0.22f, 0.24f, 0.28f, 1.0f),
                new ColorRGBA(0.04f, 0.04f, 0.05f, 1.0f),
                4f));
        gymNode.attachChild(walkwayGeo);

        // Low-poly perimeter walls (open-top arena style for clear camera view)
        float wallHeight = 2.6f;
        float wallThick = 0.4f;
        Material wallMat = createLitColorMaterial(
                new ColorRGBA(0.24f, 0.26f, 0.30f, 1.0f),
                new ColorRGBA(0.02f, 0.02f, 0.02f, 1.0f),
                4f);
        Material trimMat = createLitColorMaterial(
                new ColorRGBA(0.85f, 0.35f, 0.12f, 1.0f),
                new ColorRGBA(0.1f, 0.05f, 0.02f, 1.0f),
                16f);

        // North & South walls
        addWall(gymNode, "NorthWall", GYM_WIDTH + wallThick * 2, wallHeight, wallThick,
                0f, wallHeight / 2f, -GYM_DEPTH / 2f - wallThick / 2f, wallMat, trimMat);
        addWall(gymNode, "SouthWall", GYM_WIDTH + wallThick * 2, wallHeight, wallThick,
                0f, wallHeight / 2f, GYM_DEPTH / 2f + wallThick / 2f, wallMat, trimMat);

        // West & East walls
        addWall(gymNode, "WestWall", wallThick, wallHeight, GYM_DEPTH,
                -GYM_WIDTH / 2f - wallThick / 2f, wallHeight / 2f, 0f, wallMat, trimMat);
        addWall(gymNode, "EastWall", wallThick, wallHeight, GYM_DEPTH,
                GYM_WIDTH / 2f + wallThick / 2f, wallHeight / 2f, 0f, wallMat, trimMat);

        rootNode.attachChild(gymNode);
    }

    private void addWall(Node parent, String name, float width, float height, float depth,
                         float x, float y, float z, Material wallMat, Material trimMat) {
        Box wallBox = new Box(width / 2f, height / 2f, depth / 2f);
        Geometry wallGeo = new Geometry(name, wallBox);
        wallGeo.setLocalTranslation(x, y, z);
        wallGeo.setMaterial(wallMat);
        parent.attachChild(wallGeo);

        // Top accent stripe for low-poly stylized look
        Box trimBox = new Box(width / 2f + 0.02f, 0.12f, depth / 2f + 0.02f);
        Geometry trimGeo = new Geometry(name + "_Trim", trimBox);
        trimGeo.setLocalTranslation(x, height + 0.06f, z);
        trimGeo.setMaterial(trimMat);
        parent.attachChild(trimGeo);
    }

    private Material createLitColorMaterial(ColorRGBA diffuse, ColorRGBA specular, float shininess) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", diffuse);
        mat.setColor("Ambient", diffuse.mult(0.8f));
        mat.setColor("Specular", specular);
        mat.setFloat("Shininess", shininess);
        return mat;
    }
}
