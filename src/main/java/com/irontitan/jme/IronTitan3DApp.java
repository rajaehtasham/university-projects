package com.irontitan.jme;

import com.jme3.app.SimpleApplication;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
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
 * Step 2: jMonkeyEngine 3D gym environment with 2D-matched zones and low-poly equipment.
 */
public class IronTitan3DApp extends SimpleApplication {

    // 1800 x 1160 2D world mapped at 50 px = 1 meter -> 36.0m x 23.2m
    public static final float GYM_WIDTH = 36.0f;
    public static final float GYM_DEPTH = 23.2f;

    private BitmapText fpsText;
    private boolean fpsVisible = true;
    private float fpsTimer = 0f;
    private int frameCount = 0;

    public static void main(String[] args) {
        IronTitan3DApp app = new IronTitan3DApp();
        AppSettings settings = new AppSettings(true);
        settings.setTitle("Iron Titan Gym 3D");
        settings.setResolution(1280, 720);
        // Disable VSync + frame cap + 4x MSAA to prevent 20 FPS throttling on integrated GPUs
        settings.setFrameRate(-1);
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
        viewPort.setBackgroundColor(new ColorRGBA(0.08f, 0.09f, 0.12f, 1.0f));

        setupLighting();
        buildEmptyGymFloor();
        rootNode.attachChild(new GymZoneBuilder(assetManager).buildAllZones(assetManager));
        setupCamera();
        setupFpsCounter();
    }

    @Override
    public void simpleUpdate(float tpf) {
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

    private void setupFpsCounter() {
        guiFont = assetManager.loadFont("Interface/Fonts/Default.fnt");
        fpsText = new BitmapText(guiFont);
        fpsText.setSize(guiFont.getCharSet().getRenderedSize());
        fpsText.setColor(ColorRGBA.Green);
        fpsText.setText("FPS: --");
        fpsText.setLocalTranslation(12f, settings.getHeight() - 12f, 0f);
        guiNode.attachChild(fpsText);

        inputManager.addMapping("ToggleFps", new KeyTrigger(KeyInput.KEY_F3));
        inputManager.addListener((ActionListener) (name, isPressed, tpf) -> {
            if ("ToggleFps".equals(name) && isPressed) {
                fpsVisible = !fpsVisible;
                if (fpsVisible) {
                    guiNode.attachChild(fpsText);
                } else {
                    fpsText.removeFromParent();
                }
            }
        }, "ToggleFps");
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

    private void setupCamera() {
        cam.setLocation(new Vector3f(0f, 18f, 22f));
        cam.lookAt(new Vector3f(0f, 0f, 0f), Vector3f.UNIT_Y);
        flyCam.setMoveSpeed(18f);
        flyCam.setDragToRotate(true);
    }
}
