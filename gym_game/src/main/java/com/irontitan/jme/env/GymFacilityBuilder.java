package com.irontitan.jme.env;

import com.irontitan.jme.GymTextureGenerator;
import com.irontitan.jme.GymZoneBuilder;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Quad;
import com.jme3.scene.shape.Sphere;

import java.awt.Color;

/**
 * Builds the commercial gym's premium service & architectural zones:
 * 1. Premium Reception Area (North-Center: fluted walnut & stone counter, dual check-in monitors,
 *    keyboard/mouse, RFID scanner, desk lamp, brochure stand, chilled water dispenser, architectural planter).
 * 2. Upgraded Protein Shake & Nutrition Bar (preserving exact ShakeBar_1 position & identity).
 * 3. Dedicated Architectural Locker Room & Changing Area (frosted glass/steel partition enclosure,
 *    open central entry portal with illuminated signage, upgraded LockerBank_1 + West/East locker banks,
 *    walnut changing benches with shoe storage, privacy changing stalls with hooks, towel cubby shelf,
 *    grooming vanity counter, and stainless waste bins).
 */
public final class GymFacilityBuilder {

    private final AssetManager am;
    private final GymMaterialLibrary mats;

    public GymFacilityBuilder(AssetManager am, GymMaterialLibrary mats) {
        this.am = am;
        this.mats = mats;
    }

    public Node buildFacilities() {
        Node root = new Node("GymFacilitiesRoot");
        root.attachChild(buildPremiumReception());
        root.attachChild(buildUpgradedShakeBar("ShakeBar_1", GymZoneBuilder.toWorldX(740), GymZoneBuilder.toWorldZ(720)));
        root.attachChild(buildDedicatedLockerRoom());
        root.setShadowMode(ShadowMode.CastAndReceive);
        return root;
    }

    // =========================================================================
    // 1. PREMIUM RECEPTION AREA (North-Center: X in [-4.5, +3.5], Z in [-11.5, -7.4])
    // =========================================================================
    private Node buildPremiumReception() {
        Node reception = new Node("PremiumReceptionArea");

        // Modern L-shaped commercial reception desk facing South (+Z) into the gym
        Node desk = new Node("ReceptionDesk");
        desk.setLocalTranslation(0.60f, 0f, -9.45f);

        // Recessed kick-plate plinth + warm floating under-counter LED strip
        addBox(desk, "Plinth", 3.30f, 0.10f, 0.68f, 0f, 0.05f, -0.04f, mats.powderCoatedBlack);
        Geometry baseLed = new Geometry("DeskBaseLed", new Box(1.66f, 0.015f, 0.015f));
        baseLed.setLocalTranslation(0f, 0.09f, 0.32f);
        baseLed.setMaterial(mats.ledWarmAccent);
        baseLed.setShadowMode(ShadowMode.Off);
        desk.attachChild(baseLed);

        // Main counter body with fluted walnut wood front cladding + brushed brass trim accents
        addBox(desk, "CounterCore", 3.56f, 0.92f, 0.78f, 0f, 0.56f, 0f, mats.matteDarkWall);
        addBox(desk, "FrontWoodCladding", 3.44f, 0.86f, 0.04f, 0f, 0.56f, 0.40f, mats.woodSlatWall);
        addBox(desk, "BrassTrimTop", 3.58f, 0.025f, 0.05f, 0f, 1.01f, 0.41f, mats.brushedBrassTrim);
        addBox(desk, "BrassTrimBot", 3.58f, 0.025f, 0.05f, 0f, 0.14f, 0.41f, mats.brushedBrassTrim);

        // Side return wing on East side (L-return)
        addBox(desk, "ReturnWing", 0.76f, 0.92f, 1.24f, 1.40f, 0.56f, -0.84f, mats.matteDarkWall);
        addBox(desk, "ReturnTop", 0.82f, 0.06f, 1.28f, 1.40f, 1.05f, -0.84f, mats.receptionCounterStone);

        // Honed black architectural stone worktop + elevated membership check-in transaction ledge
        addBox(desk, "WorkTop", 3.68f, 0.06f, 0.88f, 0f, 1.05f, 0f, mats.receptionCounterStone);
        addBox(desk, "CheckinLedge", 2.20f, 0.14f, 0.34f, -0.15f, 1.15f, 0.28f, mats.receptionCounterStone);
        Geometry ledgeLed = new Geometry("LedgeLed", new Box(1.06f, 0.012f, 0.012f));
        ledgeLed.setLocalTranslation(-0.15f, 1.09f, 0.44f);
        ledgeLed.setMaterial(mats.ledWarmAccent);
        ledgeLed.setShadowMode(ShadowMode.Off);
        desk.attachChild(ledgeLed);

        // Dual widescreen check-in computer monitors + slim keyboards + mice
        for (float mx : new float[]{-0.68f, 0.42f}) {
            addBox(desk, "MonStandBase_" + mx, 0.18f, 0.016f, 0.14f, mx, 1.09f, -0.12f, mats.gunmetalSteel);
            addBox(desk, "MonStandNeck_" + mx, 0.04f, 0.18f, 0.03f, mx, 1.18f, -0.15f, mats.gunmetalSteel);
            addBox(desk, "MonFrame_" + mx, 0.54f, 0.34f, 0.03f, mx, 1.36f, -0.12f, mats.powderCoatedBlack);
            addBox(desk, "MonScreen_" + mx, 0.50f, 0.30f, 0.01f, mx, 1.36f, -0.136f, mats.receptionMonitor);
            // Keyboard & mouse on rear staff side
            addBox(desk, "Keyboard_" + mx, 0.34f, 0.014f, 0.12f, mx, 1.088f, -0.30f, mats.powderCoatedBlack);
            addBox(desk, "Mouse_" + mx, 0.055f, 0.020f, 0.09f, mx + 0.24f, 1.090f, -0.30f, mats.powderCoatedBlack);
        }

        // Member RFID scan pad + acrylic brochure stand + modern architectural desk lamp
        addBox(desk, "RfidScanner", 0.14f, 0.028f, 0.16f, -0.85f, 1.235f, 0.28f, mats.powderCoatedBlack);
        addBox(desk, "RfidLed", 0.08f, 0.008f, 0.015f, -0.85f, 1.252f, 0.34f, mats.ledCoolAccent);
        addBox(desk, "BrochureStand", 0.20f, 0.22f, 0.08f, 1.18f, 1.19f, 0.22f, mats.brushedBrassTrim);
        addBox(desk, "BrochurePaper", 0.16f, 0.20f, 0.02f, 1.18f, 1.20f, 0.24f, mats.towelWhite);

        // Warm reception desk lamp on west end
        addCylinderY(desk, "LampBase", 0.08f, 0.02f, -1.48f, 1.09f, 0.12f, mats.brushedBrassTrim);
        addCylinderY(desk, "LampStem", 0.012f, 0.36f, -1.48f, 1.27f, 0.12f, mats.brushedBrassTrim);
        addCylinderY(desk, "LampShade", 0.11f, 0.12f, -1.48f, 1.46f, 0.12f, mats.powderCoatedBlack);

        // Staff office chair tucked cleanly behind reception desk
        addBox(desk, "ChairBase", 0.44f, 0.05f, 0.44f, -0.15f, 0.06f, -0.82f, mats.powderCoatedBlack);
        addCylinderY(desk, "ChairGasLift", 0.028f, 0.40f, -0.15f, 0.26f, -0.82f, mats.polishedChrome);
        addBox(desk, "ChairSeat", 0.46f, 0.07f, 0.44f, -0.15f, 0.48f, -0.82f, mats.leatherBlack);
        addBox(desk, "ChairBack", 0.44f, 0.56f, 0.07f, -0.15f, 0.78f, -1.02f, mats.leatherBlack);

        reception.attachChild(desk);

        // Chilled commercial water dispenser station beside reception (East side: X = +3.10, Z = -10.85)
        reception.attachChild(buildWaterDispenser("ReceptionWaterDispenser", 3.05f, -10.85f));

        // Architectural potted plant in dark concrete planter flanking entrance & reception
        reception.attachChild(buildArchitecturalPlanter("ReceptionPlanter_W", -4.35f, -10.95f));
        reception.attachChild(buildArchitecturalPlanter("ReceptionPlanter_E", 3.15f, -8.25f));

        // Clean Reception Information / Membership Plaque on pillar side
        Node infoBoard = new Node("ReceptionInfoStand");
        infoBoard.setLocalTranslation(-1.95f, 0f, -8.35f);
        addBox(infoBoard, "StandBase", 0.42f, 0.04f, 0.34f, 0f, 0.02f, 0f, mats.powderCoatedBlack);
        addCylinderY(infoBoard, "StandPost", 0.022f, 1.12f, 0f, 0.58f, 0f, mats.brushedBrassTrim);
        addBox(infoBoard, "BoardBack", 0.56f, 0.38f, 0.024f, 0f, 1.18f, -0.014f, mats.powderCoatedBlack);
        Quad infoQuad = new Quad(0.52f, 0.34f);
        Geometry infoFace = new Geometry("InfoFace", infoQuad);
        infoFace.setLocalTranslation(-0.26f, 1.01f, 0.022f);
        infoFace.setMaterial(GymMaterialLibrary.signageFace(am,
                GymTextureGenerator.createZoneSignTexture("WELCOME MEMBERS", "CHECK-IN  •  TOWEL SERVICE  •  PRO SHOP",
                        new Color(214, 146, 62), 0.52f / 0.34f),
                new ColorRGBA(0.96f, 0.96f, 0.96f, 1f)));
        infoFace.setShadowMode(ShadowMode.Off);
        infoBoard.attachChild(infoFace);
        reception.attachChild(infoBoard);

        return reception;
    }

    private Node buildWaterDispenser(String name, float x, float z) {
        Node wd = new Node(name);
        wd.setLocalTranslation(x, 0f, z);
        addBox(wd, "Body", 0.36f, 1.02f, 0.36f, 0f, 0.51f, 0f, mats.powderCoatedBlack);
        addBox(wd, "FrontPanel", 0.32f, 0.96f, 0.02f, 0f, 0.51f, 0.18f, mats.brushedSteel);
        addBox(wd, "DispenseRecess", 0.24f, 0.24f, 0.08f, 0f, 0.72f, 0.16f, mats.powderCoatedBlack);
        addBox(wd, "TapHot", 0.025f, 0.04f, 0.04f, -0.05f, 0.80f, 0.19f, mats.accentCrimson);
        addBox(wd, "TapCold", 0.025f, 0.04f, 0.04f, 0.05f, 0.80f, 0.19f, mats.plateBlue20);
        // Translucent 5-gallon water jug on top
        Geometry jug = new Geometry("WaterJug", new Cylinder(10, 14, 0.145f, 0.44f, true));
        jug.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        jug.setLocalTranslation(0f, 1.24f, 0f);
        jug.setMaterial(mats.bottleBlueTranslucent);
        jug.setQueueBucket(Bucket.Transparent);
        wd.attachChild(jug);
        return wd;
    }

    private Node buildArchitecturalPlanter(String name, float x, float z) {
        Node plant = new Node(name);
        plant.setLocalTranslation(x, 0f, z);
        addCylinderY(plant, "Pot", 0.24f, 0.54f, 0f, 0.27f, 0f, mats.concreteWall);
        addCylinderY(plant, "PotRim", 0.255f, 0.04f, 0f, 0.54f, 0f, mats.brushedBrassTrim);
        addCylinderY(plant, "Soil", 0.22f, 0.04f, 0f, 0.52f, 0f, mats.rubberGrip);

        // Multi-tiered lush sculpted tropical indoor plant with curved organic leaf blades
        for (int tier = 0; tier < 2; tier++) {
            int count = (tier == 0) ? 7 : 6;
            float tilt = (tier == 0) ? 0.52f : 0.24f;
            float stemH = (tier == 0) ? 0.44f : 0.62f;
            float phase = (tier == 0) ? 0f : 0.45f;
            for (int i = 0; i < count; i++) {
                float ang = phase + i * (FastMath.TWO_PI / count);
                Node frond = new Node("Frond_" + tier + "_" + i);
                frond.setLocalTranslation(0f, 0.53f, 0f);
                frond.setLocalRotation(new Quaternion().fromAngles(tilt, ang, 0f));
                addBox(frond, "Stem_" + tier + "_" + i, 0.016f, stemH, 0.016f, 0f, stemH * 0.5f, 0f, mats.treeBark);
                Geometry leaf = new Geometry("Leaf_" + tier + "_" + i, new Sphere(10, 12, 0.12f));
                leaf.setLocalScale(0.72f, 1.95f, 0.14f);
                leaf.setLocalTranslation(0f, stemH + 0.08f, 0.05f);
                leaf.setLocalRotation(new Quaternion().fromAngleAxis(0.28f, Vector3f.UNIT_X));
                leaf.setMaterial(mats.plantFoliage);
                frond.attachChild(leaf);
                plant.attachChild(frond);
            }
        }
        return plant;
    }

    // =========================================================================
    // 2. UPGRADED PROTEIN SHAKE & RECOVERY BAR (Preserves exact "ShakeBar_1")
    // =========================================================================
    private Node buildUpgradedShakeBar(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Fluted walnut & dark matte commercial bar counter + honed stone countertop
        addBox(node, "CounterBody", 2.65f, 0.94f, 0.78f, 0f, 0.47f, 0f, mats.matteDarkWall);
        addBox(node, "CounterWoodFront", 2.55f, 0.84f, 0.04f, 0f, 0.47f, 0.40f, mats.woodSlatWall);
        addBox(node, "CounterTop", 2.78f, 0.075f, 0.94f, 0f, 0.98f, 0f, mats.receptionCounterStone);
        Geometry underLed = new Geometry("BarLed", new Box(1.26f, 0.012f, 0.012f));
        underLed.setLocalTranslation(0f, 0.92f, 0.43f);
        underLed.setMaterial(mats.ledWarmAccent);
        underLed.setShadowMode(ShadowMode.Off);
        node.attachChild(underLed);

        // Commercial blenders, whey isolate protein tubs, shaker bottles
        for (float bx : new float[]{-0.82f, -0.44f}) {
            addBox(node, "BlenderBase_" + bx, 0.18f, 0.16f, 0.18f, bx, 1.10f, -0.05f, mats.gunmetalSteel);
            Geometry jar = new Geometry("BlenderJar_" + bx, new Cylinder(8, 12, 0.075f, 0.28f, true));
            jar.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
            jar.setLocalTranslation(bx, 1.32f, -0.05f);
            jar.setMaterial(mats.bottleSmokeTranslucent);
            jar.setQueueBucket(Bucket.Transparent);
            node.attachChild(jar);
            addCylinderY(node, "BlenderLid_" + bx, 0.078f, 0.025f, bx, 1.47f, -0.05f, mats.powderCoatedBlack);
        }

        // Stacked commercial protein supplement tubs
        addCylinderY(node, "WheyTubRed", 0.11f, 0.30f, 0.42f, 1.17f, -0.10f, mats.accentCrimson);
        addCylinderY(node, "WheyLidRed", 0.105f, 0.04f, 0.42f, 1.33f, -0.10f, mats.powderCoatedBlack);
        addCylinderY(node, "WheyTubBlack", 0.11f, 0.28f, 0.72f, 1.16f, -0.10f, mats.powderCoatedBlack);
        addCylinderY(node, "WheyLidAmber", 0.105f, 0.04f, 0.72f, 1.31f, -0.10f, mats.accentAmber);
        addCylinderY(node, "WheyTubBlue", 0.10f, 0.26f, 1.00f, 1.15f, -0.10f, mats.plateBlue20);

        // Chilled glass-door beverage display fridge on West end of Shake Bar
        Node fridge = new Node("BeverageFridge");
        fridge.setLocalTranslation(-1.78f, 0f, -0.05f);
        addBox(fridge, "FridgeCabinet", 0.68f, 1.72f, 0.64f, 0f, 0.86f, 0f, mats.powderCoatedBlack);
        addBox(fridge, "FridgeInterior", 0.56f, 1.48f, 0.50f, 0f, 0.90f, 0.04f, mats.ceramicWhite);
        // 3 stocked shelves with protein/electrolyte drinks
        for (int s = 0; s < 3; s++) {
            float sy = 0.46f + s * 0.42f;
            addBox(fridge, "FridgeShelf_" + s, 0.54f, 0.02f, 0.46f, 0f, sy, 0.04f, mats.brushedSteel);
            for (int b = -1; b <= 1; b++) {
                Material bm = (b == 0) ? mats.accentAmber : (s == 1 ? mats.accentCrimson : mats.plateBlue20);
                addCylinderY(fridge, "Drink_" + s + "_" + b, 0.036f, 0.19f, b * 0.14f, sy + 0.105f, 0.12f, bm);
            }
        }
        Geometry fridgeGlass = new Geometry("FridgeDoorGlass", new Box(0.28f, 0.74f, 0.015f));
        fridgeGlass.setLocalTranslation(0f, 0.90f, 0.32f);
        fridgeGlass.setMaterial(mats.clearGlass);
        fridgeGlass.setQueueBucket(Bucket.Transparent);
        fridge.attachChild(fridgeGlass);
        addBox(fridge, "FridgeHandle", 0.025f, 0.45f, 0.04f, 0.27f, 0.95f, 0.35f, mats.polishedChrome);
        node.attachChild(fridge);

        // Countertop framed Nutrition Menu Board (25mm separation from backing -> zero z-fighting!)
        addBox(node, "MenuBack", 0.96f, 0.50f, 0.024f, 0.02f, 1.38f, -0.355f, mats.powderCoatedBlack);
        Quad mq = new Quad(0.90f, 0.44f);
        Geometry mf = new Geometry("MenuFace", mq);
        mf.setLocalTranslation(-0.43f, 1.16f, -0.318f);
        mf.setMaterial(mats.shakeMenuBoard);
        mf.setShadowMode(ShadowMode.Off);
        node.attachChild(mf);

        // 3 Modern commercial chrome & stitched leather bar stools in front (+Z)
        for (float sx : new float[]{-0.85f, 0f, 0.85f}) {
            addCylinderY(node, "StoolBase_" + sx, 0.19f, 0.03f, sx, 0.015f, 0.76f, mats.polishedChrome);
            addCylinderY(node, "StoolPost_" + sx, 0.026f, 0.64f, sx, 0.34f, 0.76f, mats.polishedChrome);
            addCylinderY(node, "StoolFootRing_" + sx, 0.15f, 0.02f, sx, 0.24f, 0.76f, mats.brushedSteel);
            addCylinderY(node, "StoolSeat_" + sx, 0.18f, 0.08f, sx, 0.68f, 0.76f, mats.leatherOxblood);
            addBox(node, "StoolBack_" + sx, 0.30f, 0.18f, 0.05f, sx, 0.82f, 0.91f, mats.leatherBlack);
        }

        // Phase 5 Cafe Enhancements: Commercial Dual-Group Espresso Machine + Pastry/Protein Display + Hanging Pendant Lamps!
        Node espresso = new Node("CafeEspressoMachine");
        espresso.setLocalTranslation(-1.12f, 1.02f, -0.08f);
        addBox(espresso, "EspBody", 0.42f, 0.34f, 0.32f, 0f, 0.17f, 0f, mats.cafeEspressoChrome);
        addBox(espresso, "EspTrim", 0.44f, 0.05f, 0.34f, 0f, 0.34f, 0f, mats.brushedBrassTrim);
        addBox(espresso, "EspDripTray", 0.40f, 0.04f, 0.14f, 0f, 0.02f, 0.18f, mats.powderCoatedBlack);
        addCylinderY(espresso, "GroupHeadL", 0.038f, 0.05f, -0.10f, 0.22f, 0.16f, mats.polishedChrome);
        addCylinderY(espresso, "GroupHeadR", 0.038f, 0.05f, 0.10f, 0.22f, 0.16f, mats.polishedChrome);
        // Stacked ceramic coffee cups on cup-warmer tray
        addCylinderY(espresso, "Cup1", 0.034f, 0.08f, -0.10f, 0.40f, -0.04f, mats.ceramicWhite);
        addCylinderY(espresso, "Cup2", 0.034f, 0.08f, 0.02f, 0.40f, -0.04f, mats.ceramicWhite);
        addCylinderY(espresso, "Cup3", 0.034f, 0.08f, 0.12f, 0.40f, -0.04f, mats.ceramicWhite);
        node.attachChild(espresso);

        // Chilled glass protein snack & cold-brew counter display case
        Node pastryCase = new Node("CafeSnackDisplay");
        pastryCase.setLocalTranslation(1.14f, 1.02f, 0.08f);
        addBox(pastryCase, "CaseBase", 0.44f, 0.06f, 0.34f, 0f, 0.03f, 0f, mats.powderCoatedBlack);
        addBox(pastryCase, "CaseShelf", 0.40f, 0.02f, 0.28f, 0f, 0.18f, 0f, mats.brushedSteel);
        // Protein muffins / energy bars inside display
        addBox(pastryCase, "Bar1", 0.10f, 0.04f, 0.06f, -0.11f, 0.08f, 0.02f, mats.walnutWood);
        addBox(pastryCase, "Bar2", 0.10f, 0.04f, 0.06f, 0.02f, 0.08f, 0.02f, mats.accentAmber);
        addBox(pastryCase, "Bar3", 0.10f, 0.04f, 0.06f, 0.12f, 0.08f, 0.02f, mats.walnutWood);
        addCylinderY(pastryCase, "ColdBrew1", 0.030f, 0.12f, -0.09f, 0.25f, 0f, mats.bottleSmokeTranslucent);
        addCylinderY(pastryCase, "ColdBrew2", 0.030f, 0.12f, 0.09f, 0.25f, 0f, mats.accentAmber);
        Geometry caseGlass = new Geometry("CaseGlass", new Box(0.22f, 0.17f, 0.16f));
        caseGlass.setLocalTranslation(0f, 0.22f, 0f);
        caseGlass.setMaterial(mats.clearGlass);
        caseGlass.setQueueBucket(Bucket.Transparent);
        pastryCase.attachChild(caseGlass);
        node.attachChild(pastryCase);

        // 3 Warm Hanging Brass & Matte-Black Cafe Pendant Lamps suspended from ceiling (y = 4.80 -> 2.75)
        for (float px : new float[]{-0.95f, 0.0f, 0.95f}) {
            addCylinderY(node, "PendantCord_" + px, 0.008f, 1.95f, px, 3.82f, 0.12f, mats.powderCoatedBlack);
            addCylinderY(node, "PendantShade_" + px, 0.13f, 0.16f, px, 2.84f, 0.12f, mats.powderCoatedBlack);
            addCylinderY(node, "PendantTrim_" + px, 0.135f, 0.025f, px, 2.76f, 0.12f, mats.brushedBrassTrim);
            Geometry bulb = new Geometry("PendantBulb_" + px, new Sphere(8, 10, 0.055f));
            bulb.setLocalTranslation(px, 2.74f, 0.12f);
            bulb.setMaterial(mats.ledWarmAccent);
            bulb.setShadowMode(ShadowMode.Off);
            node.attachChild(bulb);
        }

        // Illuminated "RECOVERY CAFE" overhead sign plaque above bar counter (aspect-matched, 26mm clear of backing!)
        addBox(node, "CafeSignBar", 1.85f, 0.34f, 0.030f, 0f, 2.52f, -0.375f, mats.powderCoatedBlack);
        Quad csq = new Quad(1.76f, 0.28f);
        Geometry csf = new Geometry("CafeSignFace", csq);
        csf.setLocalTranslation(-0.88f, 2.38f, -0.334f);
        csf.setMaterial(GymMaterialLibrary.signageFace(am,
                GymTextureGenerator.createZoneSignTexture("RECOVERY CAFE", "SHAKES  •  ESPRESSO  •  HYDRATION",
                        new Color(224, 162, 68), 1.76f / 0.28f),
                new ColorRGBA(0.96f, 0.95f, 0.93f, 1f)));
        csf.setShadowMode(ShadowMode.Off);
        node.attachChild(csf);

        // 3 Cozy Commercial Cafe Bistro Tables & 6 Cushioned Chairs in the oak Recovery Lounge
        Node seating = new Node("CafeBistroSeating");
        // Convert world coordinates relative to ShakeBar_1 origin (x, 0, z)
        seating.attachChild(buildCafeBistroSet("CafeTable_1", 3.60f - x, 1.35f - z));
        seating.attachChild(buildCafeBistroSet("CafeTable_2", 3.60f - x, 4.75f - z));
        seating.attachChild(buildCafeBistroSet("CafeTable_3", -3.35f - x, 5.45f - z));
        node.attachChild(seating);

        return node;
    }

    private Node buildCafeBistroSet(String name, float localX, float localZ) {
        Node set = new Node(name);
        set.setLocalTranslation(localX, 0f, localZ);

        // Round walnut bistro table on weighted black steel & brass pedestal
        addCylinderY(set, "TableBase", 0.24f, 0.035f, 0f, 0.018f, 0f, mats.powderCoatedBlack);
        addCylinderY(set, "TableCol", 0.032f, 0.72f, 0f, 0.375f, 0f, mats.brushedBrassTrim);
        addCylinderY(set, "TableTop", 0.42f, 0.042f, 0f, 0.75f, 0f, mats.cafeTableWood);
        addCylinderY(set, "TableRim", 0.426f, 0.016f, 0f, 0.735f, 0f, mats.anodizedTrim);
        // Subtle tabletop centerpiece napkin/menu holder
        addBox(set, "MenuTent", 0.09f, 0.12f, 0.03f, 0f, 0.83f, 0f, mats.brushedBrassTrim);

        // 2 Cushioned Cafe Chairs flanking West (-0.72) and East (+0.72), facing inward toward table
        for (float side : new float[]{-1f, 1f}) {
            Node chair = new Node(name + "_Chair_" + (side < 0 ? "W" : "E"));
            chair.setLocalTranslation(side * 0.72f, 0f, 0f);
            // Legs
            for (float lx : new float[]{-0.18f, 0.18f}) {
                for (float lz : new float[]{-0.18f, 0.18f}) {
                    addBox(chair, "Leg_" + lx + "_" + lz, 0.034f, 0.46f, 0.034f, lx, 0.23f, lz, mats.powderCoatedBlack);
                }
            }
            // Padded seat & curved backrest on outer side of chair
            addBox(chair, "SeatFrame", 0.42f, 0.03f, 0.42f, 0f, 0.45f, 0f, mats.powderCoatedBlack);
            addBox(chair, "SeatPad", 0.40f, 0.065f, 0.40f, 0f, 0.495f, 0f, mats.leatherBlack);
            addBox(chair, "BackPostL", 0.032f, 0.42f, 0.032f, side * 0.19f, 0.68f, -0.17f, mats.powderCoatedBlack);
            addBox(chair, "BackPostR", 0.032f, 0.42f, 0.032f, side * 0.19f, 0.68f, 0.17f, mats.powderCoatedBlack);
            addBox(chair, "BackPad", 0.055f, 0.24f, 0.38f, side * 0.19f, 0.78f, 0f, mats.leatherOxblood);
            set.attachChild(chair);
        }

        return set;
    }

    // =========================================================================
    // 3. DEDICATED ARCHITECTURAL LOCKER ROOM & CHANGING AREA
    //    (X in [-4.60, +5.20], Z in [+6.60, +11.55], wide open entry X in [-1.8, +1.8])
    // =========================================================================
    private Node buildDedicatedLockerRoom() {
        Node room = new Node("DedicatedLockerRoom");

        // --- Architectural Partition Enclosure (Matte Slate Lower + Frosted Glass Upper + Steel Mullions) ---
        // North Front Partition Wall at Z = +6.60 (Left wing X in [-4.60, -1.80], Right wing X in [+1.80, +5.20])
        buildPartitionWall(room, "LockerWall_NorthLeft", -4.60f, 6.60f, -1.80f, 6.60f, 3.10f);
        buildPartitionWall(room, "LockerWall_NorthRight", 1.80f, 6.60f, 5.20f, 6.60f, 3.10f);
        // West Partition Wall at X = -4.60 (Z in [+6.60, +11.55])
        buildPartitionWall(room, "LockerWall_West", -4.60f, 6.60f, -4.60f, 11.55f, 3.10f);
        // East Partition Wall at X = +5.20 (Z in [+6.60, +11.55])
        buildPartitionWall(room, "LockerWall_East", 5.20f, 6.60f, 5.20f, 11.55f, 3.10f);

        // Open Architectural Entry Portal Frame (X in [-1.80, +1.80], Z = +6.60) + Overhead Signage
        addBox(room, "PortalPostL", 0.12f, 3.10f, 0.16f, -1.80f, 1.55f, 6.60f, mats.anodizedTrim);
        addBox(room, "PortalPostR", 0.12f, 3.10f, 0.16f, 1.80f, 1.55f, 6.60f, mats.anodizedTrim);
        addBox(room, "PortalHeader", 3.76f, 0.48f, 0.18f, 0f, 2.86f, 6.60f, mats.powderCoatedBlack);
        addBox(room, "PortalBrassLine", 3.64f, 0.03f, 0.20f, 0f, 2.63f, 6.60f, mats.brushedBrassTrim);

        // Illuminated "LOCKER ROOM & CHANGING" sign cleanly 25mm ahead of PortalBrassLine (aspect-matched, zero z-fighting!)
        Quad signFront = new Quad(2.65f, 0.36f);
        Geometry signGeo = new Geometry("LockerSign_Ext", signFront);
        signGeo.setLocalTranslation(1.325f, 2.68f, 6.475f);
        signGeo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.PI, Vector3f.UNIT_Y));
        signGeo.setMaterial(GymMaterialLibrary.signageFace(am,
                GymTextureGenerator.createZoneSignTexture("LOCKER ROOM", "CHANGING  •  SHOWERS  •  GROOMING",
                        new Color(86, 168, 214), 2.65f / 0.36f),
                new ColorRGBA(0.96f, 0.96f, 0.96f, 1f)));
        signGeo.setShadowMode(ShadowMode.Off);
        room.attachChild(signGeo);

        // --- Central Low Walnut Changing Bench Island (keeps open sightline from entry straight to Grooming Vanity!) ---
        room.attachChild(buildChangingBenchWithShoes("LockerBench_Center", 0.25f, 9.05f, 0f));

        // --- West Wall Full 6-Unit Commercial Locker Bank (X = -4.22, facing East +X) ---
        room.attachChild(buildDetailedLockerBank("LockerBank_1", -4.22f, 8.45f, -FastMath.HALF_PI, 6, false));
        room.attachChild(buildChangingBenchWithShoes("ChangingBench_West", -2.95f, 8.45f, FastMath.HALF_PI));

        // --- East Wall Full 6-Unit Commercial Locker Bank (X = +4.82, facing West -X) ---
        room.attachChild(buildDetailedLockerBank("LockerBank_East", 4.82f, 8.55f, FastMath.HALF_PI, 6, false));
        room.attachChild(buildChangingBenchWithShoes("ChangingBench_East", 3.55f, 8.55f, -FastMath.HALF_PI));

        // --- Two Private Changing Area Stalls / Cubicles (South-West corner X in [-4.4, -2.0], Z in [+10.0, +11.4]) ---
        buildChangingCubicles(room, -4.40f, 10.15f);

        // --- Grooming Vanity Counter + Towel Storage Shelf + Waste Bins (South Wall Z = +11.15) ---
        buildGroomingVanityAndTowels(room, 0.30f, 11.15f);

        // --- Wall Coat Hooks on East-South Partition ---
        buildCoatHookStrip(room, 4.98f, 1.55f, 10.60f, -FastMath.HALF_PI);

        return room;
    }

    private void buildPartitionWall(Node parent, String name, float x1, float z1, float x2, float z2, float height) {
        float dx = x2 - x1;
        float dz = z2 - z1;
        float len = FastMath.sqrt(dx * dx + dz * dz);
        float cx = (x1 + x2) * 0.5f;
        float cz = (z1 + z2) * 0.5f;
        float angle = FastMath.atan2(dx, dz) - FastMath.HALF_PI;

        Node wall = new Node(name);
        wall.setLocalTranslation(cx, 0f, cz);
        wall.setLocalRotation(new Quaternion().fromAngleAxis(-angle, Vector3f.UNIT_Y));

        // Solid matte slate lower privacy bulkhead (0 -> 1.48m)
        addBox(wall, name + "_Base", len, 1.48f, 0.14f, 0f, 0.74f, 0f, mats.matteSlateWall);
        addBox(wall, name + "_Skirt", len + 0.02f, 0.12f, 0.16f, 0f, 0.06f, 0f, mats.anodizedTrim);
        addBox(wall, name + "_MidRail", len + 0.02f, 0.06f, 0.16f, 0f, 1.50f, 0f, mats.anodizedTrim);
        addBox(wall, name + "_TopRail", len + 0.02f, 0.08f, 0.16f, 0f, height - 0.04f, 0f, mats.anodizedTrim);

        // Vertical steel mullions & frosted glass upper panels (1.50 -> 3.06m)
        int bays = Math.max(2, Math.round(len / 1.25f));
        for (int i = 0; i <= bays; i++) {
            float mx = -len * 0.5f + (len * i) / bays;
            addBox(wall, name + "_Mullion_" + i, 0.06f, height - 1.50f, 0.12f, mx, 1.50f + (height - 1.50f) * 0.5f, 0f, mats.anodizedTrim);
        }
        Geometry glass = new Geometry(name + "_FrostedGlass", new Box(len * 0.49f, (height - 1.58f) * 0.5f, 0.018f));
        glass.setLocalTranslation(0f, 1.54f + (height - 1.58f) * 0.5f, 0f);
        glass.setMaterial(mats.frostedGlass);
        glass.setQueueBucket(Bucket.Transparent);
        glass.setShadowMode(ShadowMode.Off);
        wall.attachChild(glass);

        parent.attachChild(wall);
    }

    private Node buildDetailedLockerBank(String name, float x, float z, float rotY, int count, boolean withFrontBench) {
        Node bank = new Node(name);
        bank.setLocalTranslation(x, 0f, z);
        bank.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        float lockerW = 0.52f;
        float totalW = count * lockerW;
        float startX = -totalW * 0.5f + lockerW * 0.5f;

        // Hygienic recessed steel plinth base & top cap
        addBox(bank, "LockerPlinth", totalW + 0.04f, 0.10f, 0.50f, 0f, 0.05f, 0f, mats.powderCoatedBlack);
        addBox(bank, "LockerTopCap", totalW + 0.06f, 0.06f, 0.54f, 0f, 1.98f, 0f, mats.anodizedTrim);

        for (int i = 0; i < count; i++) {
            float lx = startX + i * lockerW;
            // Locker steel cabinet body
            addBox(bank, "LockerBody_" + i, lockerW - 0.02f, 1.85f, 0.50f, lx, 1.025f, 0f, mats.lockerBodyMetal);
            // Recessed matte laminate front door (facing -Z in local coords to match original LockerBank_1!)
            addBox(bank, "LockerDoor_" + i, lockerW - 0.06f, 1.78f, 0.025f, lx, 1.025f, -0.255f, mats.lockerDoorSlate);
            // Brushed chrome vertical handle & keypad/lock dial
            addBox(bank, "Handle_" + i, 0.024f, 0.18f, 0.032f, lx + 0.17f, 1.08f, -0.278f, mats.polishedChrome);
            addBox(bank, "LockPlate_" + i, 0.05f, 0.09f, 0.015f, lx + 0.17f, 1.24f, -0.270f, mats.brushedSteel);
            // Brass number badge near top
            addBox(bank, "NumPlate_" + i, 0.08f, 0.04f, 0.012f, lx, 1.78f, -0.270f, mats.brushedBrassTrim);
            // Top & bottom ventilation louver slots (3 crisp horizontal louvers each)
            for (int v = 0; v < 3; v++) {
                addBox(bank, "VentTop_" + i + "_" + v, 0.28f, 0.014f, 0.012f, lx, 1.66f - v * 0.032f, -0.268f, mats.powderCoatedBlack);
                addBox(bank, "VentBot_" + i + "_" + v, 0.28f, 0.014f, 0.012f, lx, 0.34f - v * 0.032f, -0.268f, mats.powderCoatedBlack);
            }
        }

        if (withFrontBench) {
            Node bench = buildChangingBenchWithShoes("LockerBench", 0f, -0.68f, 0f);
            bank.attachChild(bench);
        }

        return bank;
    }

    private Node buildChangingBenchWithShoes(String name, float x, float z, float rotY) {
        Node bench = new Node(name);
        bench.setLocalTranslation(x, 0f, z);
        bench.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // 3 solid walnut slats with subtle ventilation gaps
        for (float sz : new float[]{-0.13f, 0f, 0.13f}) {
            addBox(bench, "Slat_" + sz, 2.04f, 0.045f, 0.11f, 0f, 0.44f, sz, mats.walnutWood);
        }
        // Heavy welded black steel U-legs & lower shoe storage shelf
        for (float lx : new float[]{-0.82f, 0.82f}) {
            addBox(bench, "LegF_" + lx, 0.055f, 0.42f, 0.055f, lx, 0.21f, 0.15f, mats.powderCoatedBlack);
            addBox(bench, "LegB_" + lx, 0.055f, 0.42f, 0.055f, lx, 0.21f, -0.15f, mats.powderCoatedBlack);
            addBox(bench, "LegTie_" + lx, 0.055f, 0.045f, 0.36f, lx, 0.04f, 0f, mats.powderCoatedBlack);
        }
        addBox(bench, "ShoeRackBar1", 1.62f, 0.025f, 0.035f, 0f, 0.12f, -0.08f, mats.brushedSteel);
        addBox(bench, "ShoeRackBar2", 1.62f, 0.025f, 0.035f, 0f, 0.12f, 0.08f, mats.brushedSteel);

        // Pair of neat gym sneakers resting on the lower shoe rack!
        for (float sx : new float[]{-0.46f, -0.32f}) {
            addBox(bench, "ShoeSole_" + sx, 0.10f, 0.025f, 0.25f, sx, 0.145f, 0f, mats.towelWhite);
            addBox(bench, "ShoeUpper_" + sx, 0.095f, 0.07f, 0.21f, sx, 0.19f, -0.01f, mats.bagFabricNavy);
        }
        return bench;
    }

    private void buildChangingCubicles(Node parent, float startX, float startZ) {
        Node stalls = new Node("ChangingCubicles");
        stalls.setLocalTranslation(startX, 0f, startZ);

        // 2 side-by-side private changing stalls with raised partition panels, coat hooks & corner seat
        for (int i = 0; i < 3; i++) {
            float px = i * 1.15f;
            addBox(stalls, "StallDiv_" + i, 0.06f, 1.85f, 1.25f, px, 1.15f, 0.62f, mats.lockerDoorSlate);
            addBox(stalls, "StallFoot_" + i, 0.04f, 0.24f, 0.04f, px, 0.12f, 0.10f, mats.polishedChrome);
        }
        // Stall doors slightly ajar (inviting & non-blocking)
        for (int i = 0; i < 2; i++) {
            float dx = i * 1.15f + 0.06f;
            Node doorPivot = new Node("StallDoor_" + i);
            doorPivot.setLocalTranslation(dx, 1.15f, 0f);
            doorPivot.setLocalRotation(new Quaternion().fromAngleAxis(i == 0 ? 0.55f : 0.22f, Vector3f.UNIT_Y));
            addBox(doorPivot, "DoorLeaf", 0.92f, 1.78f, 0.04f, 0.48f, 0f, 0f, mats.walnutWood);
            addBox(doorPivot, "DoorHandle", 0.025f, 0.14f, 0.05f, 0.86f, 0f, -0.03f, mats.polishedChrome);
            stalls.attachChild(doorPivot);
            // Small folding seat & coat hook inside each stall
            addBox(stalls, "StallSeat_" + i, 0.46f, 0.045f, 0.32f, i * 1.15f + 0.58f, 0.44f, 1.06f, mats.walnutWood);
            addBox(stalls, "StallHook_" + i, 0.03f, 0.08f, 0.06f, i * 1.15f + 0.06f, 1.56f, 0.65f, mats.polishedChrome);
        }
        parent.attachChild(stalls);
    }

    private void buildGroomingVanityAndTowels(Node parent, float x, float z) {
        Node vanity = new Node("LockerGroomingVanity");
        vanity.setLocalTranslation(x, 0f, z);

        // Floating modern stone & walnut grooming vanity counter against South wall
        addBox(vanity, "VanityCabinet", 3.10f, 0.34f, 0.54f, 0f, 0.66f, 0f, mats.walnutWood);
        addBox(vanity, "VanityStoneTop", 3.18f, 0.055f, 0.58f, 0f, 0.86f, 0f, mats.receptionCounterStone);
        // Twin ceramic vessel basins & brushed chrome faucets
        for (float sx : new float[]{-0.82f, 0.82f}) {
            addCylinderY(vanity, "Basin_" + sx, 0.21f, 0.12f, sx, 0.94f, -0.02f, mats.ceramicWhite);
            addCylinderY(vanity, "BasinDrain_" + sx, 0.04f, 0.02f, sx, 0.995f, -0.02f, mats.polishedChrome);
            addCylinderY(vanity, "FaucetPost_" + sx, 0.018f, 0.22f, sx, 0.99f, 0.19f, mats.polishedChrome);
            addBox(vanity, "FaucetSpout_" + sx, 0.028f, 0.025f, 0.14f, sx, 1.09f, 0.13f, mats.polishedChrome);
            // Soap dispenser bottle next to basin
            addCylinderY(vanity, "SoapBottle_" + sx, 0.036f, 0.14f, sx + 0.28f, 0.955f, 0.06f, mats.bottleSmokeTranslucent);
            addCylinderY(vanity, "SoapPump_" + sx, 0.012f, 0.04f, sx + 0.28f, 1.04f, 0.06f, mats.polishedChrome);
        }
        // Center tissue box dispenser
        addBox(vanity, "TissueBox", 0.22f, 0.09f, 0.12f, 0f, 0.93f, 0.04f, mats.anodizedTrim);
        addBox(vanity, "TissuePull", 0.08f, 0.05f, 0.015f, 0f, 0.99f, 0.04f, mats.towelWhite);

        // Fresh Towel Storage Cubby Shelf to the East of the vanity (+2.35m)
        Node towelUnit = new Node("TowelStorageRack");
        towelUnit.setLocalTranslation(2.45f, 0f, -0.04f);
        addBox(towelUnit, "RackL", 0.04f, 1.78f, 0.44f, -0.42f, 0.89f, 0f, mats.powderCoatedBlack);
        addBox(towelUnit, "RackR", 0.04f, 1.78f, 0.44f, 0.42f, 0.89f, 0f, mats.powderCoatedBlack);
        for (int sh = 0; sh < 4; sh++) {
            float sy = 0.22f + sh * 0.46f;
            addBox(towelUnit, "Shelf_" + sh, 0.82f, 0.035f, 0.42f, 0f, sy, 0f, mats.walnutWood);
            if (sh >= 1) {
                // Neat stacks of rolled & folded gym towels
                for (int t = -1; t <= 1; t++) {
                    Material tm = (sh == 2) ? mats.towelCharcoal : mats.towelWhite;
                    addBox(towelUnit, "FoldedTowel_" + sh + "_" + t, 0.22f, 0.09f, 0.30f, t * 0.25f, sy + 0.065f, 0f, tm);
                    addBox(towelUnit, "FoldedTowelTop_" + sh + "_" + t, 0.21f, 0.08f, 0.29f, t * 0.25f, sy + 0.15f, 0f, tm);
                }
            }
        }
        vanity.attachChild(towelUnit);

        // Stainless steel waste & used-towel hamper bin beside vanity (-1.92m)
        addCylinderY(vanity, "WasteBin", 0.18f, 0.64f, -1.92f, 0.32f, -0.04f, mats.brushedSteel);
        addCylinderY(vanity, "WasteBinRim", 0.188f, 0.04f, -1.92f, 0.64f, -0.04f, mats.powderCoatedBlack);

        parent.attachChild(vanity);
    }

    private void buildCoatHookStrip(Node parent, float x, float y, float z, float rotY) {
        Node strip = new Node("LockerCoatHooks");
        strip.setLocalTranslation(x, y, z);
        strip.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));
        addBox(strip, "HookRail", 1.10f, 0.10f, 0.03f, 0f, 0f, 0f, mats.walnutWood);
        for (int i = -2; i <= 2; i++) {
            addBox(strip, "Hook_" + i, 0.024f, 0.065f, 0.06f, i * 0.22f, -0.01f, 0.04f, mats.polishedChrome);
        }
        parent.attachChild(strip);
    }

    private void addBox(Node parent, String name, float w, float h, float d,
                        float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Box(w * 0.5f, h * 0.5f, d * 0.5f));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private void addCylinderY(Node parent, String name, float radius, float length,
                              float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Cylinder(8, 22, radius, length, true));
        geo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }
}
