package com.irontitan.jme;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;

import java.awt.Color;

/**
 * Step 2 + 3B: Builds the 3D gym zones, low-poly equipment with PBR materials,
 * procedural floor textures, and painted walls with motivational quotes & logo.
 */
public class GymZoneBuilder {

    private final Material darkSteelMat;
    private final Material lightSteelMat;
    private final Material chromeMat;
    private final Material rubberMat;
    private final Material redAccentMat;
    private final Material blueMat;
    private final Material ringCanvasMat;
    private final Material woodMat;
    private final Material glassMat;
    private final Material lockerMat;
    private final Material leatherMat;

    public GymZoneBuilder(AssetManager assetManager) {
        this.darkSteelMat = createPbrMat(assetManager, new ColorRGBA(0.20f, 0.22f, 0.26f, 1f), 0.85f, 0.30f);
        this.lightSteelMat = createPbrMat(assetManager, new ColorRGBA(0.48f, 0.51f, 0.56f, 1f), 0.86f, 0.24f);
        this.chromeMat = createPbrMat(assetManager, new ColorRGBA(0.88f, 0.90f, 0.94f, 1f), 0.94f, 0.14f);
        this.rubberMat = createPbrMat(assetManager, new ColorRGBA(0.11f, 0.12f, 0.14f, 1f), 0.02f, 0.84f);
        this.redAccentMat = createPbrMat(assetManager, new ColorRGBA(0.82f, 0.22f, 0.18f, 1f), 0.15f, 0.40f);
        this.blueMat = createPbrMat(assetManager, new ColorRGBA(0.20f, 0.36f, 0.66f, 1f), 0.05f, 0.52f);
        this.ringCanvasMat = createTexturedPbrMat(assetManager, GymTextureGenerator.createRingMatTexture(), null,
                new ColorRGBA(0.92f, 0.95f, 1.0f, 1f), 0.02f, 0.72f);
        this.woodMat = createPbrMat(assetManager, new ColorRGBA(0.52f, 0.35f, 0.22f, 1f), 0.02f, 0.54f);
        this.glassMat = createPbrMat(assetManager, new ColorRGBA(0.74f, 0.86f, 0.94f, 1f), 0.96f, 0.04f);
        this.lockerMat = createPbrMat(assetManager, new ColorRGBA(0.28f, 0.36f, 0.46f, 1f), 0.45f, 0.38f);
        this.leatherMat = createPbrMat(assetManager, new ColorRGBA(0.58f, 0.16f, 0.16f, 1f), 0.04f, 0.36f);
    }

    /** Convert 2D pixel X (0..1800) to 3D world X (-18..+18). */
    public static float toWorldX(float x2d) {
        return x2d / 50.0f - 18.0f;
    }

    /** Convert 2D pixel Y (0..1160) to 3D world Z (-11.6..+11.6). */
    public static float toWorldZ(float y2d) {
        return y2d / 50.0f - 11.6f;
    }

    public Node buildAllZones(AssetManager assetManager) {
        Node zonesRoot = new Node("GymZones");

        Texture2D rubberFloorTex = GymTextureGenerator.createRubberMatTexture();
        Texture2D interlockingTileTex = GymTextureGenerator.createInterlockingTileTexture();
        Texture2D floorTileNormal = GymTextureGenerator.createFloorTileNormalMap();
        Texture2D cardioTileTex = GymTextureGenerator.createCardioTileTexture();
        Texture2D woodFloorTex = GymTextureGenerator.createWoodFloorTexture();

        // Zone floor pads matching 2D GymWorld.renderFloorAndZones() with procedural PBR textures + normals
        addZonePad(zonesRoot, assetManager, "Zone_FreeWeights", 45, 45, 575, 485,
                interlockingTileTex, floorTileNormal, new ColorRGBA(0.92f, 0.90f, 0.88f, 1f), 0.02f, 0.82f);
        addZonePad(zonesRoot, assetManager, "Zone_Machines", 650, 45, 1105, 485,
                interlockingTileTex, floorTileNormal, new ColorRGBA(0.84f, 0.88f, 0.94f, 1f), 0.04f, 0.76f);
        addZonePad(zonesRoot, assetManager, "Zone_Cardio", 45, 570, 575, 545,
                cardioTileTex, floorTileNormal, new ColorRGBA(0.90f, 0.96f, 1.0f, 1f), 0.04f, 0.56f);
        addZonePad(zonesRoot, assetManager, "Zone_Recovery", 650, 570, 520, 545,
                woodFloorTex, null, new ColorRGBA(1.00f, 0.94f, 0.86f, 1f), 0.02f, 0.54f);
        addZonePad(zonesRoot, assetManager, "Zone_Combat", 1200, 570, 555, 545,
                rubberFloorTex, floorTileNormal, new ColorRGBA(0.96f, 0.68f, 0.66f, 1f), 0.02f, 0.78f);

        // Painted two-tone walls + Iron Titan logo + 6 motivational quote murals + posters/mirrors + ceiling trusses
        zonesRoot.attachChild(buildPaintedWallsAndQuotes(assetManager));
        zonesRoot.attachChild(buildModernCeilingStructure(assetManager));

        // 1. Weights Area (Top-Left + secondary racks in Top-Right)
        zonesRoot.attachChild(buildSquatRack("SquatRack_1", toWorldX(390), toWorldZ(120)));
        zonesRoot.attachChild(buildDumbbellRack("DumbbellRack_1", toWorldX(350), toWorldZ(330)));
        zonesRoot.attachChild(buildBenchStation("Bench_1", toWorldX(130), toWorldZ(140)));
        zonesRoot.attachChild(buildBenchStation("Bench_2", toWorldX(250), toWorldZ(140)));
        zonesRoot.attachChild(buildSquatRack("SquatRack_2", toWorldX(1060), toWorldZ(310)));
        zonesRoot.attachChild(buildDumbbellRack("DumbbellRack_2", toWorldX(1440), toWorldZ(325)));

        // 2. Cardio Zone (Bottom-Left)
        zonesRoot.attachChild(buildTreadmill("Treadmill_1", toWorldX(110), toWorldZ(680)));
        zonesRoot.attachChild(buildTreadmill("Treadmill_2", toWorldX(215), toWorldZ(680)));
        zonesRoot.attachChild(buildSpinBike("SpinBike_1", toWorldX(335), toWorldZ(690)));
        zonesRoot.attachChild(buildRowingMachine("RowingMachine_1", toWorldX(455), toWorldZ(680)));
        zonesRoot.attachChild(buildSpinBike("SpinBike_2", toWorldX(210), toWorldZ(890)));

        // 3. Recovery & Locker Lounge (Bottom-Center)
        zonesRoot.attachChild(buildShakeBar("ShakeBar_1", toWorldX(740), toWorldZ(720)));
        zonesRoot.attachChild(buildMirror("PhysiqueMirror_1", toWorldX(955), toWorldZ(725)));
        zonesRoot.attachChild(buildLockerBank("LockerBank_1", toWorldX(910), toWorldZ(1030)));

        // 4. Boxing & Combat Zone (Bottom-Right)
        zonesRoot.attachChild(buildPunchingBag("HeavyBag_1", toWorldX(1280), toWorldZ(610)));
        zonesRoot.attachChild(buildPunchingBag("HeavyBag_2", toWorldX(1420), toWorldZ(610)));
        zonesRoot.attachChild(buildSparringRing("SparringRing", 1240, 690, 410, 340));

        return zonesRoot;
    }

    private void addZonePad(Node parent, AssetManager assetManager, String name,
                            float x2d, float y2d, float w2d, float h2d,
                            Texture2D tex, Texture2D normalMap, ColorRGBA tint, float metallic, float roughness) {
        float w = w2d / 50.0f;
        float d = h2d / 50.0f;
        float cx = toWorldX(x2d + w2d * 0.5f);
        float cz = toWorldZ(y2d + h2d * 0.5f);

        Box pad = new Box(w * 0.5f, 0.015f, d * 0.5f);
        pad.scaleTextureCoordinates(new Vector2f(w * 0.45f, d * 0.45f));
        Geometry geo = new Geometry(name, pad);
        geo.setLocalTranslation(cx, 0.015f, cz);
        geo.setMaterial(createTexturedPbrMat(assetManager, tex, normalMap, tint, metallic, roughness));
        geo.setShadowMode(ShadowMode.Receive);
        parent.attachChild(geo);
    }

    private Node buildPaintedWallsAndQuotes(AssetManager assetManager) {
        Node wallsNode = new Node("PaintedWalls");
        float halfW = IronTitan3DApp.GYM_WIDTH * 0.5f;
        float halfD = IronTitan3DApp.GYM_DEPTH * 0.5f;
        float wallThick = 0.4f;
        float lowerH = 1.35f;
        float stripeH = 0.12f;
        float upperH = 1.65f;

        Texture2D plasterTex = GymTextureGenerator.createWallPlasterTexture();
        Material lowerMat = createTexturedPbrMat(assetManager, plasterTex, null,
                new ColorRGBA(0.18f, 0.20f, 0.24f, 1f), 0.04f, 0.85f);
        Material upperMat = createTexturedPbrMat(assetManager, plasterTex, null,
                new ColorRGBA(0.30f, 0.36f, 0.46f, 1f), 0.04f, 0.76f);
        Material stripeMat = createPbrMat(assetManager, new ColorRGBA(0.90f, 0.38f, 0.16f, 1f), 0.20f, 0.38f);
        Material topTrimMat = createPbrMat(assetManager, new ColorRGBA(0.18f, 0.20f, 0.24f, 1f), 0.45f, 0.32f);

        // North & South two-tone painted walls
        addTwoToneWall(wallsNode, "NorthWall", IronTitan3DApp.GYM_WIDTH + wallThick * 2, wallThick,
                0f, -halfD - wallThick * 0.5f, lowerH, stripeH, upperH, lowerMat, stripeMat, upperMat, topTrimMat);
        addTwoToneWall(wallsNode, "SouthWall", IronTitan3DApp.GYM_WIDTH + wallThick * 2, wallThick,
                0f, halfD + wallThick * 0.5f, lowerH, stripeH, upperH, lowerMat, stripeMat, upperMat, topTrimMat);

        // West & East two-tone painted walls
        addTwoToneWall(wallsNode, "WestWall", wallThick, IronTitan3DApp.GYM_DEPTH,
                -halfW - wallThick * 0.5f, 0f, lowerH, stripeH, upperH, lowerMat, stripeMat, upperMat, topTrimMat);
        addTwoToneWall(wallsNode, "EastWall", wallThick, IronTitan3DApp.GYM_DEPTH,
                halfW + wallThick * 0.5f, 0f, lowerH, stripeH, upperH, lowerMat, stripeMat, upperMat, topTrimMat);

        // Main North wall: Big "IRON TITAN GYM" logo + large high-contrast quote murals
        addWallQuad(wallsNode, assetManager, "LogoMural",
                GymTextureGenerator.createLogoMuralTexture(),
                7.6f, 1.85f, 0.6f, 2.10f, -halfD + 0.03f, 0f);

        addWallQuad(wallsNode, assetManager, "Quote_TrainInsane",
                GymTextureGenerator.createQuoteMuralTexture("TRAIN INSANE OR REMAIN THE SAME", new Color(24, 34, 52), new Color(75, 145, 225)),
                6.8f, 1.95f, 13.0f, 2.05f, -halfD + 0.03f, 0f);

        // West wall quote murals (spaced cleanly between Sam Sulek and David Laid posters)
        addWallQuad(wallsNode, assetManager, "Quote_Discipline",
                GymTextureGenerator.createQuoteMuralTexture("DISCIPLINE BEATS MOTIVATION", new Color(40, 28, 20), new Color(225, 125, 45)),
                6.6f, 1.95f, -halfW + 0.03f, 2.05f, -8.2f, FastMath.HALF_PI);

        addWallQuad(wallsNode, assetManager, "Quote_SweatNow",
                GymTextureGenerator.createQuoteMuralTexture("SWEAT NOW, SHINE LATER", new Color(18, 44, 56), new Color(55, 175, 205)),
                6.6f, 1.95f, -halfW + 0.03f, 2.05f, 2.6f, FastMath.HALF_PI);

        // East wall quote murals (spaced cleanly between Kevin Levrone and Conor McGregor posters)
        addWallQuad(wallsNode, assetManager, "Quote_TodaysPain",
                GymTextureGenerator.createQuoteMuralTexture("TODAY'S PAIN IS TOMORROW'S POWER", new Color(28, 32, 46), new Color(115, 135, 215)),
                6.8f, 1.95f, halfW - 0.03f, 2.05f, -8.2f, -FastMath.HALF_PI);

        addWallQuad(wallsNode, assetManager, "Quote_BeStronger",
                GymTextureGenerator.createQuoteMuralTexture("BE STRONGER THAN YOUR EXCUSES", new Color(54, 18, 22), new Color(220, 62, 62)),
                6.8f, 1.95f, halfW - 0.03f, 2.05f, 2.6f, -FastMath.HALF_PI);

        // All 8 bodybuilding legend framed posters distributed across North, West, East, and South walls
        wallsNode.attachChild(GymPosterSystem.buildAllLegendPosters(assetManager, darkSteelMat));

        // South wall: Wall mirrors + No Pain No Gain large quote
        addWallQuad(wallsNode, assetManager, "Quote_NoPainNoGain",
                GymTextureGenerator.createQuoteMuralTexture("NO PAIN, NO GAIN", new Color(34, 24, 28), new Color(225, 85, 45)),
                6.4f, 1.95f, 11.8f, 2.05f, halfD - 0.03f, FastMath.PI);

        addBox(wallsNode, "SouthMirrorFrame_1", 3.56f, 2.04f, 0.04f, -4.2f, 1.65f, halfD - 0.02f, darkSteelMat);
        addBox(wallsNode, "SouthMirror_1", 3.4f, 1.9f, 0.05f, -4.2f, 1.65f, halfD - 0.04f, glassMat);
        addBox(wallsNode, "SouthMirrorFrame_2", 3.56f, 2.04f, 0.04f, 4.2f, 1.65f, halfD - 0.02f, darkSteelMat);
        addBox(wallsNode, "SouthMirror_2", 3.4f, 1.9f, 0.05f, 4.2f, 1.65f, halfD - 0.04f, glassMat);

        wallsNode.setShadowMode(ShadowMode.Receive);
        return wallsNode;
    }

    private Node buildModernCeilingStructure(AssetManager assetManager) {
        Node ceiling = new Node("CeilingTrusses");
        float trussY = 4.65f;
        Material ledMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        ledMat.setColor("Color", new ColorRGBA(0.95f, 0.96f, 1.0f, 1f));

        // Architectural steel roof beams + LED light panels overhead (well above camera height)
        for (float bx : new float[]{-12.0f, -4.0f, 4.0f, 12.0f}) {
            addBox(ceiling, "TrussBeam_" + bx, 0.22f, 0.24f, IronTitan3DApp.GYM_DEPTH,
                    bx, trussY, 0f, darkSteelMat);
            for (float lz : new float[]{-6.0f, 6.0f}) {
                addBox(ceiling, "LedPanel_" + bx + "_" + lz, 0.55f, 0.06f, 2.4f,
                        bx, trussY - 0.14f, lz, ledMat);
            }
        }
        ceiling.setShadowMode(ShadowMode.Off);
        return ceiling;
    }

    private void addTwoToneWall(Node parent, String name, float width, float depth, float x, float z,
                                float lowerH, float stripeH, float upperH,
                                Material lowerMat, Material stripeMat, Material upperMat, Material topTrimMat) {
        addBox(parent, name + "_Lower", width, lowerH, depth, x, lowerH * 0.5f, z, lowerMat);
        addBox(parent, name + "_Stripe", width + 0.02f, stripeH, depth + 0.02f, x, lowerH + stripeH * 0.5f, z, stripeMat);
        addBox(parent, name + "_Upper", width, upperH, depth, x, lowerH + stripeH + upperH * 0.5f, z, upperMat);
        addBox(parent, name + "_TopTrim", width + 0.04f, 0.10f, depth + 0.04f, x, lowerH + stripeH + upperH + 0.05f, z, topTrimMat);
    }

    private void addWallQuad(Node parent, AssetManager assetManager, String name, Texture2D tex,
                             float w, float h, float x, float y, float z, float rotY) {
        Quad quad = new Quad(w, h);
        Geometry geo = new Geometry(name, quad);
        // Center quad around local origin before rotating
        Node holder = new Node(name + "_Holder");
        geo.setLocalTranslation(-w * 0.5f, -h * 0.5f, 0f);
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setTexture("ColorMap", tex);
        mat.setColor("Color", new ColorRGBA(0.94f, 0.94f, 0.94f, 1f));
        geo.setMaterial(mat);
        holder.attachChild(geo);
        holder.setLocalTranslation(x, y, z);
        holder.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));
        parent.attachChild(holder);
    }

    private Node buildSquatRack(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Base rails & 4 uprights
        addBox(node, "BaseL", 0.08f, 0.08f, 1.4f, -0.65f, 0.04f, 0f, darkSteelMat);
        addBox(node, "BaseR", 0.08f, 0.08f, 1.4f, 0.65f, 0.04f, 0f, darkSteelMat);
        addBox(node, "BaseBack", 1.38f, 0.08f, 0.08f, 0f, 0.04f, -0.65f, darkSteelMat);

        float postH = 2.2f;
        addBox(node, "PostFL", 0.08f, postH, 0.08f, -0.65f, postH / 2f, 0.55f, darkSteelMat);
        addBox(node, "PostFR", 0.08f, postH, 0.08f, 0.65f, postH / 2f, 0.55f, darkSteelMat);
        addBox(node, "PostBL", 0.08f, postH, 0.08f, -0.65f, postH / 2f, -0.55f, darkSteelMat);
        addBox(node, "PostBR", 0.08f, postH, 0.08f, 0.65f, postH / 2f, -0.55f, darkSteelMat);

        // Top pull-up & crossbars
        addBox(node, "TopF", 1.38f, 0.07f, 0.07f, 0f, postH, 0.55f, redAccentMat);
        addBox(node, "TopL", 0.07f, 0.07f, 1.18f, -0.65f, postH, 0f, darkSteelMat);
        addBox(node, "TopR", 0.07f, 0.07f, 1.18f, 0.65f, postH, 0f, darkSteelMat);

        // Barbell & weight plates
        addCylinderX(node, "Barbell", 0.025f, 2.0f, 0f, 1.35f, 0.55f, chromeMat);
        addCylinderX(node, "PlateL", 0.22f, 0.08f, -0.85f, 1.35f, 0.55f, rubberMat);
        addCylinderX(node, "PlateR", 0.22f, 0.08f, 0.85f, 1.35f, 0.55f, rubberMat);

        return node;
    }

    private Node buildBenchStation(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        addBox(node, "BenchPad", 0.36f, 0.10f, 1.20f, 0f, 0.45f, 0f, leatherMat);
        addBox(node, "LegF", 0.08f, 0.42f, 0.08f, 0f, 0.21f, 0.45f, darkSteelMat);
        addBox(node, "LegB", 0.08f, 0.42f, 0.08f, 0f, 0.21f, -0.45f, darkSteelMat);
        addBox(node, "RackL", 0.07f, 1.05f, 0.07f, -0.48f, 0.525f, -0.45f, darkSteelMat);
        addBox(node, "RackR", 0.07f, 1.05f, 0.07f, 0.48f, 0.525f, -0.45f, darkSteelMat);

        Node barbellGroup = new Node("BarbellGroup");
        addCylinderX(barbellGroup, "Bar", 0.022f, 1.75f, 0f, 1.02f, -0.45f, chromeMat);
        addCylinderX(barbellGroup, "PlateL_Outer", 0.19f, 0.055f, -0.70f, 1.02f, -0.45f, rubberMat);
        addCylinderX(barbellGroup, "PlateL_Inner", 0.15f, 0.045f, -0.63f, 1.02f, -0.45f, redAccentMat);
        addCylinderX(barbellGroup, "PlateR_Outer", 0.19f, 0.055f, 0.70f, 1.02f, -0.45f, rubberMat);
        addCylinderX(barbellGroup, "PlateR_Inner", 0.15f, 0.045f, 0.63f, 1.02f, -0.45f, redAccentMat);
        node.attachChild(barbellGroup);

        return node;
    }

    private Node buildDumbbellRack(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Two-tier steel rack
        addBox(node, "StandL", 0.10f, 0.85f, 0.55f, -0.95f, 0.425f, 0f, darkSteelMat);
        addBox(node, "StandR", 0.10f, 0.85f, 0.55f, 0.95f, 0.425f, 0f, darkSteelMat);
        addBox(node, "ShelfLow", 1.95f, 0.06f, 0.36f, 0f, 0.42f, 0.08f, lightSteelMat);
        addBox(node, "ShelfHigh", 1.95f, 0.06f, 0.36f, 0f, 0.80f, -0.06f, lightSteelMat);

        // Dumbbells on both tiers
        for (int i = -2; i <= 2; i++) {
            float dx = i * 0.36f;
            addBox(node, "DBLow_" + i, 0.22f, 0.12f, 0.12f, dx, 0.50f, 0.08f, rubberMat);
            addBox(node, "DBHigh_" + i, 0.18f, 0.10f, 0.10f, dx, 0.87f, -0.06f, chromeMat);
        }
        return node;
    }

    private Node buildTreadmill(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Running deck
        addBox(node, "Deck", 0.78f, 0.14f, 1.75f, 0f, 0.07f, 0f, darkSteelMat);
        addBox(node, "Belt", 0.62f, 0.02f, 1.55f, 0f, 0.15f, 0.05f, rubberMat);
        // Uprights & console
        addBox(node, "PostL", 0.07f, 1.15f, 0.08f, -0.35f, 0.62f, -0.75f, lightSteelMat);
        addBox(node, "PostR", 0.07f, 1.15f, 0.08f, 0.35f, 0.62f, -0.75f, lightSteelMat);
        addBox(node, "Console", 0.76f, 0.22f, 0.32f, 0f, 1.22f, -0.72f, darkSteelMat);
        addBox(node, "Screen", 0.42f, 0.14f, 0.04f, 0f, 1.26f, -0.56f, blueMat);

        return node;
    }

    private Node buildSpinBike(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Base stabilizers
        addBox(node, "Base", 0.55f, 0.06f, 1.05f, 0f, 0.03f, 0f, darkSteelMat);
        // Flywheel
        addCylinderX(node, "Flywheel", 0.26f, 0.08f, 0f, 0.32f, -0.32f, redAccentMat);
        // Frame, seat & handlebars
        addBox(node, "Frame", 0.10f, 0.42f, 0.65f, 0f, 0.32f, 0f, lightSteelMat);
        addBox(node, "SeatPost", 0.06f, 0.45f, 0.06f, 0f, 0.65f, 0.28f, chromeMat);
        addBox(node, "Seat", 0.18f, 0.07f, 0.26f, 0f, 0.90f, 0.28f, rubberMat);
        addBox(node, "HandlePost", 0.06f, 0.50f, 0.06f, 0f, 0.68f, -0.26f, chromeMat);
        addBox(node, "Handlebar", 0.48f, 0.05f, 0.14f, 0f, 0.94f, -0.26f, rubberMat);

        return node;
    }

    private Node buildRowingMachine(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Long monorail
        addBox(node, "Rail", 0.14f, 0.10f, 2.0f, 0f, 0.24f, 0.15f, lightSteelMat);
        addBox(node, "FootRear", 0.45f, 0.20f, 0.12f, 0f, 0.10f, 1.05f, darkSteelMat);
        // Fan flywheel housing
        addCylinderX(node, "FanHousing", 0.28f, 0.22f, 0f, 0.36f, -0.75f, darkSteelMat);
        // Sliding seat
        addBox(node, "Seat", 0.30f, 0.07f, 0.26f, 0f, 0.32f, 0.35f, rubberMat);

        return node;
    }

    private Node buildShakeBar(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // L-shaped counter & wood top
        addBox(node, "CounterBody", 2.4f, 0.95f, 0.75f, 0f, 0.475f, 0f, darkSteelMat);
        addBox(node, "CounterTop", 2.52f, 0.08f, 0.88f, 0f, 0.98f, 0f, woodMat);
        // Blender & protein tubs on counter
        addBox(node, "Blender", 0.22f, 0.40f, 0.22f, -0.55f, 1.22f, 0f, chromeMat);
        addBox(node, "Tub1", 0.24f, 0.32f, 0.24f, 0.45f, 1.18f, 0f, redAccentMat);
        addBox(node, "Tub2", 0.24f, 0.32f, 0.24f, 0.78f, 1.18f, 0f, blueMat);

        // Two bar stools in front
        for (float sx : new float[]{-0.65f, 0.65f}) {
            addBox(node, "StoolLeg_" + sx, 0.08f, 0.62f, 0.08f, sx, 0.31f, 0.72f, chromeMat);
            addBox(node, "StoolSeat_" + sx, 0.32f, 0.07f, 0.32f, sx, 0.65f, 0.72f, leatherMat);
        }
        return node;
    }

    private Node buildMirror(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        addBox(node, "Frame", 2.2f, 2.1f, 0.14f, 0f, 1.05f, 0f, darkSteelMat);
        addBox(node, "MirrorSurface", 2.0f, 1.9f, 0.04f, 0f, 1.05f, 0.07f, glassMat);
        return node;
    }

    private Node buildLockerBank(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Row of 5 lockers + wooden bench in front
        for (int i = -2; i <= 2; i++) {
            float lx = i * 0.54f;
            addBox(node, "Locker_" + i, 0.50f, 1.85f, 0.50f, lx, 0.925f, 0f, lockerMat);
            addBox(node, "Handle_" + i, 0.04f, 0.18f, 0.04f, lx + 0.18f, 1.05f, -0.26f, chromeMat);
        }
        addBox(node, "LockerBench", 2.2f, 0.08f, 0.38f, 0f, 0.42f, -0.75f, woodMat);
        addBox(node, "BenchLegL", 0.08f, 0.40f, 0.32f, -0.9f, 0.20f, -0.75f, darkSteelMat);
        addBox(node, "BenchLegR", 0.08f, 0.40f, 0.32f, 0.9f, 0.20f, -0.75f, darkSteelMat);
        return node;
    }

    private Node buildPunchingBag(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Stand frame + hanging heavy bag inside top-chain pivot node for swing physics
        addBox(node, "Base", 0.90f, 0.06f, 0.90f, 0f, 0.03f, -0.25f, darkSteelMat);
        addBox(node, "Upright", 0.09f, 2.25f, 0.09f, 0f, 1.125f, -0.55f, darkSteelMat);
        addBox(node, "Arm", 0.09f, 0.09f, 0.65f, 0f, 2.22f, -0.25f, darkSteelMat);

        Node bagPivot = new Node("BagPivot");
        bagPivot.setLocalTranslation(0f, 2.18f, 0.05f);

        Cylinder bag = new Cylinder(10, 10, 0.22f, 1.15f, true);
        Geometry bagGeo = new Geometry(name + "_Bag", bag);
        bagGeo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        bagGeo.setLocalTranslation(0f, -0.73f, 0f);
        bagGeo.setMaterial(leatherMat);
        bagPivot.attachChild(bagGeo);
        node.attachChild(bagPivot);

        return node;
    }

    private Node buildSparringRing(String name, float x2d, float y2d, float w2d, float h2d) {
        Node node = new Node(name);
        float w = w2d / 50.0f;
        float d = h2d / 50.0f;
        float cx = toWorldX(x2d + w2d * 0.5f);
        float cz = toWorldZ(y2d + h2d * 0.5f);
        node.setLocalTranslation(cx, 0f, cz);

        // Elevated canvas mat
        float matH = 0.35f;
        addBox(node, "RingBase", w, matH, d, 0f, matH / 2f, 0f, darkSteelMat);
        addBox(node, "RingCanvas", w - 0.12f, 0.04f, d - 0.12f, 0f, matH + 0.02f, 0f, ringCanvasMat);

        float halfW = w * 0.5f - 0.18f;
        float halfD = d * 0.5f - 0.18f;
        float postH = 1.45f;

        // 4 corner posts
        addBox(node, "PostNW", 0.12f, postH, 0.12f, -halfW, matH + postH / 2f, -halfD, redAccentMat);
        addBox(node, "PostNE", 0.12f, postH, 0.12f, halfW, matH + postH / 2f, -halfD, blueMat);
        addBox(node, "PostSW", 0.12f, postH, 0.12f, -halfW, matH + postH / 2f, halfD, blueMat);
        addBox(node, "PostSE", 0.12f, postH, 0.12f, halfW, matH + postH / 2f, halfD, redAccentMat);

        // 3 ropes per side
        float[] ropeHeights = {matH + 0.45f, matH + 0.85f, matH + 1.25f};
        for (int i = 0; i < ropeHeights.length; i++) {
            float ry = ropeHeights[i];
            Material ropeMat = (i == 1) ? lightSteelMat : redAccentMat;
            addBox(node, "RopeN_" + i, halfW * 2f, 0.035f, 0.035f, 0f, ry, -halfD, ropeMat);
            addBox(node, "RopeS_" + i, halfW * 2f, 0.035f, 0.035f, 0f, ry, halfD, ropeMat);
            addBox(node, "RopeW_" + i, 0.035f, 0.035f, halfD * 2f, -halfW, ry, 0f, ropeMat);
            addBox(node, "RopeE_" + i, 0.035f, 0.035f, halfD * 2f, halfW, ry, 0f, ropeMat);
        }

        return node;
    }

    private void addBox(Node parent, String name, float w, float h, float d,
                        float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Box(w * 0.5f, h * 0.5f, d * 0.5f));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private void addCylinderX(Node parent, String name, float radius, float length,
                              float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Cylinder(8, 8, radius, length, true));
        geo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private Material createPbrMat(AssetManager assetManager, ColorRGBA baseColor, float metallic, float roughness) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        mat.setColor("BaseColor", baseColor);
        mat.setFloat("Metallic", metallic);
        mat.setFloat("Roughness", roughness);
        return mat;
    }

    private Material createTexturedPbrMat(AssetManager assetManager, Texture2D tex, Texture2D normalMap,
                                          ColorRGBA baseColor, float metallic, float roughness) {
        Material mat = createPbrMat(assetManager, baseColor, metallic, roughness);
        mat.setTexture("BaseColorMap", tex);
        if (normalMap != null) {
            mat.setTexture("NormalMap", normalMap);
        }
        return mat;
    }
}
