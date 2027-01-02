package com.irontitan.jme.env;

import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.env.WeightPlateBuilder.PlateSpec;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;
import com.jme3.scene.shape.Torus;

/**
 * Builds detailed, mechanically believable commercial bodybuilding equipment across all gym zones:
 * - Free Weights: Competition benches, adjustable incline benches, 4-post power racks,
 *   3-tier commercial dumbbell racks with graduated dumbbells, Olympic deadlift platform,
 *   color-coded bumper weight plate trees, and kettlebell rack.
 * - Strength Machines: Dual cable crossover / functional trainer, lat pulldown, seated cable row,
 *   chest press, pec deck, 45-degree plate-loaded leg press, leg extension/curl, Smith machine,
 *   and overhead shoulder press.
 * - Cardio: Commercial treadmills, spin cycles, rowing ergometer, and elliptical cross-trainer.
 * - Combat: Commercial heavy bags (preserving BagPivot) and championship boxing ring.
 *
 * Preserves ALL existing station node names and internal exercise controller hooks
 * ("BarbellGroup", "Barbell", "PlateL", "PlateR", "DBHigh_-1", "DBHigh_1", "BagPivot").
 */
public final class GymEquipmentBuilder {

    private final GymMaterialLibrary mats;

    public GymEquipmentBuilder(GymMaterialLibrary mats) {
        this.mats = mats;
    }

    public Node buildAllEquipment() {
        Node root = new Node("GymEquipmentRoot");

        // ============================================================
        // ZONE A & C — FREE WEIGHTS & HEAVY LIFTING (NW + NE RACKS)
        // ============================================================
        root.attachChild(buildCompetitionBenchStation("Bench_1", GymZoneBuilder.toWorldX(130), GymZoneBuilder.toWorldZ(140)));
        root.attachChild(buildCompetitionBenchStation("Bench_2", GymZoneBuilder.toWorldX(250), GymZoneBuilder.toWorldZ(140)));
        root.attachChild(buildPowerSquatRack("SquatRack_1", GymZoneBuilder.toWorldX(390), GymZoneBuilder.toWorldZ(120)));
        root.attachChild(buildCommercialDumbbellRack("DumbbellRack_1", GymZoneBuilder.toWorldX(350), GymZoneBuilder.toWorldZ(330)));

        // Additional free-weight equipment in NW & NE
        root.attachChild(buildDeadliftPlatform("DeadliftPlatform_1", -7.2f, -9.4f));
        root.attachChild(buildAdjustableBench("AdjustableBench_1", -14.6f, -4.8f, FastMath.HALF_PI, true));
        root.attachChild(buildAdjustableBench("AdjustableBench_2", 14.4f, -4.6f, -FastMath.HALF_PI, false));

        root.attachChild(buildPowerSquatRack("SquatRack_2", GymZoneBuilder.toWorldX(1060), GymZoneBuilder.toWorldZ(310)));
        root.attachChild(buildCommercialDumbbellRack("DumbbellRack_2", GymZoneBuilder.toWorldX(1440), GymZoneBuilder.toWorldZ(325)));

        // Olympic Bumper Weight Plate Trees logically positioned next to racks & platforms
        root.attachChild(buildWeightPlateTree("PlateTree_1", -11.6f, -9.7f));
        root.attachChild(buildWeightPlateTree("PlateTree_2", -5.5f, -9.7f));
        root.attachChild(buildWeightPlateTree("PlateTree_3", 1.55f, -5.8f));
        root.attachChild(buildWeightPlateTree("PlateTree_4", 15.6f, -2.6f));
        root.attachChild(buildKettlebellRack("KettlebellRack_1", -16.8f, -2.2f, FastMath.HALF_PI));

        // ============================================================
        // ZONE B — COMMERCIAL STRENGTH TRAINING MACHINES (NE)
        // ============================================================
        // Back Row along North-East wall (facing South +Z)
        root.attachChild(buildLatPulldownMachine("LatPulldown_1", 5.4f, -9.5f, 0f));
        root.attachChild(buildSeatedCableRowMachine("SeatedCableRow_1", 8.0f, -9.5f, 0f));
        root.attachChild(buildChestPressMachine("ChestPressMachine_1", 10.8f, -9.5f, 0f));
        root.attachChild(buildPecDeckMachine("PecDeckMachine_1", 13.4f, -9.5f, 0f));
        root.attachChild(buildCableCrossoverMachine("CableCrossover_1", 16.3f, -7.8f, -FastMath.HALF_PI));

        // Front Row along Machine Aisle (facing North -Z for clean central walkway)
        root.attachChild(buildLegPressMachine("LegPressMachine_1", 0.6f, -2.5f, FastMath.PI));
        root.attachChild(buildLegExtensionMachine("LegExtensionMachine_1", 3.8f, -2.5f, FastMath.PI));
        root.attachChild(buildSmithMachine("SmithMachine_1", 7.4f, -2.5f, FastMath.PI));
        root.attachChild(buildShoulderPressMachine("ShoulderPressMachine_1", 11.2f, -2.5f, FastMath.PI));

        // ============================================================
        // ZONE D — CARDIO & GENERAL FITNESS (SW)
        // ============================================================
        root.attachChild(buildCommercialTreadmill("Treadmill_1", GymZoneBuilder.toWorldX(110), GymZoneBuilder.toWorldZ(680)));
        root.attachChild(buildCommercialTreadmill("Treadmill_2", GymZoneBuilder.toWorldX(215), GymZoneBuilder.toWorldZ(680)));
        root.attachChild(buildCommercialSpinBike("SpinBike_1", GymZoneBuilder.toWorldX(335), GymZoneBuilder.toWorldZ(690)));
        root.attachChild(buildCommercialRowingMachine("RowingMachine_1", GymZoneBuilder.toWorldX(455), GymZoneBuilder.toWorldZ(680)));
        root.attachChild(buildCommercialSpinBike("SpinBike_2", GymZoneBuilder.toWorldX(210), GymZoneBuilder.toWorldZ(890)));
        root.attachChild(buildEllipticalTrainer("EllipticalTrainer_1", -15.8f, 6.2f));

        // ============================================================
        // ZONE E — BOXING & COMBAT ARENA (SE)
        // ============================================================
        root.attachChild(buildCommercialPunchingBag("HeavyBag_1", GymZoneBuilder.toWorldX(1280), GymZoneBuilder.toWorldZ(610)));
        root.attachChild(buildCommercialPunchingBag("HeavyBag_2", GymZoneBuilder.toWorldX(1420), GymZoneBuilder.toWorldZ(610)));
        root.attachChild(buildChampionshipSparringRing("SparringRing", 1240, 690, 410, 340));

        root.setShadowMode(ShadowMode.CastAndReceive);
        return root;
    }

    // =========================================================================
    // 1. COMMERCIAL COMPETITION BENCH PRESS (Preserves "BarbellGroup" & pad y)
    // =========================================================================
    private Node buildCompetitionBenchStation(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Heavy welded box-steel frame with rubberized foot caps & rear spotter deck
        addBox(node, "BaseSpine", 0.10f, 0.08f, 1.38f, 0f, 0.06f, 0.02f, mats.powderCoatedBlack);
        addBox(node, "FootFront", 0.62f, 0.06f, 0.14f, 0f, 0.03f, 0.62f, mats.powderCoatedBlack);
        addBox(node, "FootFrontCapL", 0.10f, 0.04f, 0.16f, -0.32f, 0.02f, 0.62f, mats.rubberGrip);
        addBox(node, "FootFrontCapR", 0.10f, 0.04f, 0.16f, 0.32f, 0.02f, 0.62f, mats.rubberGrip);
        addBox(node, "FootRear", 1.18f, 0.07f, 0.14f, 0f, 0.035f, -0.52f, mats.powderCoatedBlack);
        addBox(node, "SpotterDeck", 0.72f, 0.05f, 0.32f, 0f, 0.055f, -0.76f, mats.gunmetalSteel);

        // Support columns + gussets
        addBox(node, "LegFront", 0.08f, 0.34f, 0.08f, 0f, 0.23f, 0.48f, mats.gunmetalSteel);
        addBox(node, "LegRear", 0.08f, 0.34f, 0.08f, 0f, 0.23f, -0.38f, mats.gunmetalSteel);

        // Contoured stitched leather bench pad (top at y = 0.50f to align BenchPressController)
        addBox(node, "PadBasePlate", 0.34f, 0.025f, 1.24f, 0f, 0.39f, 0.02f, mats.powderCoatedBlack);
        addBox(node, "BenchPad", 0.35f, 0.095f, 1.24f, 0f, 0.452f, 0.02f, mats.leatherBlack);
        // Contoured side bolsters & stitched head/lumbar cushions for plush commercial upholstery profile
        addCylinderZ(node, "BenchBolsterL", 0.044f, 1.22f, -0.168f, 0.455f, 0.02f, mats.leatherBlack);
        addCylinderZ(node, "BenchBolsterR", 0.044f, 1.22f, 0.168f, 0.455f, 0.02f, mats.leatherBlack);
        addBox(node, "BenchTrimStripe", 0.38f, 0.016f, 1.22f, 0f, 0.415f, 0.02f, mats.accentCrimson);
        // Visible frame gussets & stainless mounting bolts
        addBox(node, "GussetFront", 0.12f, 0.08f, 0.14f, 0f, 0.36f, 0.48f, mats.gunmetalSteel);
        addBox(node, "GussetRear", 0.12f, 0.08f, 0.14f, 0f, 0.36f, -0.38f, mats.gunmetalSteel);

        // Commercial dual-tier uprights + J-hooks + safety spotter rails + rear plate storage horns
        for (float side : new float[]{-1f, 1f}) {
            float sx = side * 0.52f;
            addBox(node, "Upright_" + side, 0.08f, 1.12f, 0.09f, sx, 0.58f, -0.46f, mats.powderCoatedBlack);
            addBox(node, "UprightAccent_" + side, 0.02f, 0.90f, 0.095f, sx + side * 0.042f, 0.58f, -0.46f, mats.accentCrimson);
            // Multi-height chrome J-cup hooks + locking adjustment pins
            addBox(node, "JCupTop_" + side, 0.07f, 0.06f, 0.14f, sx, 0.98f, -0.42f, mats.polishedChrome);
            addBox(node, "JCupLow_" + side, 0.07f, 0.05f, 0.12f, sx, 0.84f, -0.42f, mats.polishedChrome);
            addCylinderX(node, "SafetyPin_" + side, 0.012f, 0.11f, sx, 0.62f, -0.46f, mats.accentCrimson);
            // Safety catch arm extending forward
            addBox(node, "SafetyArm_" + side, 0.05f, 0.05f, 0.44f, sx, 0.62f, -0.22f, mats.gunmetalSteel);
            // Side spare plate horn with embossed 10 KG plate
            addCylinderX(node, "Horn_" + side, 0.022f, 0.24f, sx + side * 0.15f, 0.38f, -0.46f, mats.polishedChrome);
            addDetailedWeightPlateX(node, "SparePlate_" + side, PlateSpec.KG_10, sx + side * 0.13f, 0.38f, -0.46f);
        }

        // Exact "BarbellGroup" node used by BenchPressController
        Node barbellGroup = buildOlympicBarbellNode("BarbellGroup", 1.92f, true, false);
        barbellGroup.setLocalTranslation(0f, 1.02f, -0.45f);
        node.attachChild(barbellGroup);

        return node;
    }

    // =========================================================================
    // 2. STANDALONE ADJUSTABLE INCLINE / FLAT WORKOUT BENCH
    // =========================================================================
    private Node buildAdjustableBench(String name, float x, float z, float rotY, boolean inclined) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Heavy main rail & T-feet with rubber caps & rear transport wheels
        addBox(node, "BaseSpine", 0.09f, 0.08f, 1.24f, 0f, 0.10f, 0f, mats.powderCoatedBlack);
        addBox(node, "FrontFoot", 0.48f, 0.07f, 0.10f, 0f, 0.035f, 0.56f, mats.powderCoatedBlack);
        addBox(node, "RearFoot", 0.56f, 0.07f, 0.10f, 0f, 0.035f, -0.56f, mats.powderCoatedBlack);
        addCylinderX(node, "WheelL", 0.05f, 0.03f, -0.30f, 0.05f, -0.56f, mats.rubberGrip);
        addCylinderX(node, "WheelR", 0.05f, 0.03f, 0.30f, 0.05f, -0.56f, mats.rubberGrip);
        // Front chrome pull handle
        addCylinderX(node, "PullHandle", 0.014f, 0.18f, 0f, 0.10f, 0.65f, mats.polishedChrome);

        // Front seat pedestal & seat cushion
        addBox(node, "SeatPost", 0.07f, 0.28f, 0.07f, 0f, 0.25f, 0.34f, mats.gunmetalSteel);
        Node seatNode = new Node("SeatCushion");
        seatNode.setLocalTranslation(0f, 0.42f, 0.36f);
        if (inclined) {
            seatNode.setLocalRotation(new Quaternion().fromAngleAxis(-0.18f, Vector3f.UNIT_X));
        }
        addBox(seatNode, "SeatBase", 0.30f, 0.025f, 0.34f, 0f, -0.02f, 0f, mats.powderCoatedBlack);
        addBox(seatNode, "SeatPad", 0.32f, 0.075f, 0.36f, 0f, 0.03f, 0f, mats.leatherBlack);
        node.attachChild(seatNode);

        // Adjustment chrome ladder track with visible numbered locking teeth & spring pop-pin knob
        addBox(node, "LadderTrack", 0.065f, 0.045f, 0.64f, 0f, 0.17f, -0.18f, mats.polishedChrome);
        for (int notch = 0; notch < 6; notch++) {
            float nz = -0.44f + notch * 0.10f;
            addBox(node, "LadderNotch_" + notch, 0.078f, 0.025f, 0.022f, 0f, 0.205f, nz, mats.gunmetalSteel);
        }
        addCylinderX(node, "PopPinStem", 0.012f, 0.09f, 0.05f, 0.22f, -0.22f, mats.polishedChrome);
        addCylinderX(node, "PopPinKnob", 0.024f, 0.028f, 0.095f, 0.22f, -0.22f, mats.accentCrimson);
        // Hinge axle bolts between seat and backrest
        addCylinderX(node, "BackHingeAxle", 0.018f, 0.26f, 0f, 0.40f, 0.14f, mats.polishedChrome);

        // Articulated backrest pad
        Node backPivot = new Node("BackrestPivot");
        backPivot.setLocalTranslation(0f, 0.42f, 0.14f);
        backPivot.setLocalRotation(new Quaternion().fromAngleAxis(inclined ? 0.62f : 0f, Vector3f.UNIT_X));
        addBox(backPivot, "BackPlate", 0.28f, 0.025f, 0.78f, 0f, -0.02f, -0.40f, mats.powderCoatedBlack);
        addBox(backPivot, "BackPad", 0.30f, 0.08f, 0.80f, 0f, 0.032f, -0.40f, mats.leatherBlack);
        addBox(backPivot, "BackTrim", 0.31f, 0.016f, 0.78f, 0f, 0.01f, -0.40f, mats.accentAmber);
        node.attachChild(backPivot);

        // Telescoping support strut under backrest
        if (inclined) {
            Geometry strut = new Geometry("InclineStrut", new Box(0.025f, 0.24f, 0.025f));
            strut.setLocalTranslation(0f, 0.38f, -0.24f);
            strut.setLocalRotation(new Quaternion().fromAngleAxis(-0.35f, Vector3f.UNIT_X));
            strut.setMaterial(mats.polishedChrome);
            node.attachChild(strut);
        } else {
            addBox(node, "FlatSupport", 0.07f, 0.26f, 0.07f, 0f, 0.25f, -0.44f, mats.gunmetalSteel);
        }

        return node;
    }

    // =========================================================================
    // 3. COMMERCIAL 4-POST POWER SQUAT RACK (Preserves "Barbell","PlateL","PlateR")
    // =========================================================================
    private Node buildPowerSquatRack(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        float postH = 2.32f;
        // Heavy laser-cut steel base frame + rubber floor pads
        addBox(node, "BaseL", 0.10f, 0.09f, 1.56f, -0.68f, 0.045f, 0f, mats.powderCoatedBlack);
        addBox(node, "BaseR", 0.10f, 0.09f, 1.56f, 0.68f, 0.045f, 0f, mats.powderCoatedBlack);
        addBox(node, "BaseBack", 1.46f, 0.09f, 0.10f, 0f, 0.045f, -0.68f, mats.powderCoatedBlack);
        addBox(node, "RearLowerBrace", 1.40f, 0.14f, 0.06f, 0f, 0.36f, -0.62f, mats.gunmetalSteel);

        // 4 Heavy 3x3 steel uprights with chrome numbered hole strips & corner gussets
        float[][] posts = {{-0.68f, 0.55f}, {0.68f, 0.55f}, {-0.68f, -0.58f}, {0.68f, -0.58f}};
        for (int i = 0; i < posts.length; i++) {
            float px = posts[i][0];
            float pz = posts[i][1];
            addBox(node, "Post_" + i, 0.09f, postH, 0.09f, px, postH * 0.5f, pz, mats.powderCoatedBlack);
            addBox(node, "HoleStrip_" + i, 0.018f, postH - 0.32f, 0.094f, px, postH * 0.5f, pz, mats.brushedSteel);
        }

        // Heavy safety spotter pin-pipe bars between front & rear uprights
        addBox(node, "SafetyBarL", 0.06f, 0.06f, 1.18f, -0.68f, 0.84f, -0.02f, mats.gunmetalSteel);
        addBox(node, "SafetyBarR", 0.06f, 0.06f, 1.18f, 0.68f, 0.84f, -0.02f, mats.gunmetalSteel);
        // Commercial J-hooks holding barbell at y = 1.35f
        addBox(node, "JHookL", 0.10f, 0.11f, 0.14f, -0.68f, 1.32f, 0.58f, mats.accentCrimson);
        addBox(node, "JHookR", 0.10f, 0.11f, 0.14f, 0.68f, 1.32f, 0.58f, mats.accentCrimson);

        // Top multi-grip pull-up crossbeam + crimson branding plate + side beams
        addBox(node, "TopBack", 1.46f, 0.12f, 0.08f, 0f, postH - 0.04f, -0.58f, mats.powderCoatedBlack);
        addBox(node, "TopBrandPlate", 1.10f, 0.16f, 0.025f, 0f, postH - 0.04f, -0.53f, mats.accentCrimson);
        addBox(node, "TopSideL", 0.08f, 0.09f, 1.24f, -0.68f, postH - 0.03f, -0.01f, mats.powderCoatedBlack);
        addBox(node, "TopSideR", 0.08f, 0.09f, 1.24f, 0.68f, postH - 0.03f, -0.01f, mats.powderCoatedBlack);
        addCylinderX(node, "PullupBarMain", 0.022f, 1.38f, 0f, postH - 0.02f, 0.55f, mats.polishedChrome);
        addBox(node, "NeutralGripL", 0.028f, 0.028f, 0.22f, -0.24f, postH - 0.02f, 0.64f, mats.rubberGrip);
        addBox(node, "NeutralGripR", 0.028f, 0.028f, 0.22f, 0.24f, postH - 0.02f, 0.64f, mats.rubberGrip);

        // Integrated side plate storage horns with color-coded embossed bumper plates
        for (float side : new float[]{-1f, 1f}) {
            float hx = side * 0.85f;
            addCylinderX(node, "PlateHornLow_" + side, 0.022f, 0.28f, hx, 0.45f, -0.58f, mats.polishedChrome);
            addDetailedWeightPlateX(node, "Stored25_" + side, PlateSpec.KG_25, hx - side * 0.03f, 0.45f, -0.58f);
            addCylinderX(node, "PlateHornMid_" + side, 0.022f, 0.28f, hx, 1.05f, -0.58f, mats.polishedChrome);
            addDetailedWeightPlateX(node, "Stored20_" + side, PlateSpec.KG_20, hx - side * 0.03f, 1.05f, -0.58f);
        }

        // Exact child names "Barbell", "PlateL", "PlateR" for SquatController visibility toggle!
        Node barNode = new Node("Barbell");
        addCylinderX(barNode, "Shaft", 0.015f, 1.38f, 0f, 1.35f, 0.55f, mats.polishedChrome);
        addCylinderX(barNode, "KnurlC", 0.0158f, 0.16f, 0f, 1.35f, 0.55f, mats.knurledSteel);
        addCylinderX(barNode, "KnurlL", 0.0158f, 0.34f, -0.40f, 1.35f, 0.55f, mats.knurledSteel);
        addCylinderX(barNode, "KnurlR", 0.0158f, 0.34f, 0.40f, 1.35f, 0.55f, mats.knurledSteel);
        addCylinderX(barNode, "SleeveL", 0.025f, 0.36f, -0.89f, 1.35f, 0.55f, mats.brushedSteel);
        addCylinderX(barNode, "SleeveR", 0.025f, 0.36f, 0.89f, 1.35f, 0.55f, mats.brushedSteel);
        addCylinderX(barNode, "CollarInL", 0.038f, 0.030f, -0.705f, 1.35f, 0.55f, mats.gunmetalSteel);
        addCylinderX(barNode, "CollarInR", 0.038f, 0.030f, 0.705f, 1.35f, 0.55f, mats.gunmetalSteel);
        node.attachChild(barNode);

        Node plateL = new Node("PlateL");
        addDetailedWeightPlateX(plateL, "P25L", PlateSpec.KG_25, -0.748f, 1.35f, 0.55f);
        addDetailedWeightPlateX(plateL, "P20L", PlateSpec.KG_20, -0.796f, 1.35f, 0.55f);
        Node lockL = WeightPlateBuilder.buildLockingCollar("LockCollarL", mats);
        lockL.setLocalTranslation(-0.844f, 1.35f, 0.55f);
        plateL.attachChild(lockL);
        node.attachChild(plateL);

        Node plateR = new Node("PlateR");
        addDetailedWeightPlateX(plateR, "P25R", PlateSpec.KG_25, 0.748f, 1.35f, 0.55f);
        addDetailedWeightPlateX(plateR, "P20R", PlateSpec.KG_20, 0.796f, 1.35f, 0.55f);
        Node lockR = WeightPlateBuilder.buildLockingCollar("LockCollarR", mats);
        lockR.setLocalTranslation(0.844f, 1.35f, 0.55f);
        plateR.attachChild(lockR);
        node.attachChild(plateR);

        return node;
    }

    // =========================================================================
    // 4. COMMERCIAL 3-TIER DUMBBELL RACK (Preserves "DBHigh_-1" and "DBHigh_1")
    // =========================================================================
    private Node buildCommercialDumbbellRack(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        float rackW = 2.24f;
        // Heavy angled commercial steel A-frame end stands + center support
        for (float sx : new float[]{-rackW * 0.5f, 0f, rackW * 0.5f}) {
            addBox(node, "Foot_" + sx, 0.10f, 0.06f, 0.72f, sx, 0.03f, 0f, mats.powderCoatedBlack);
            addBox(node, "PostBack_" + sx, 0.08f, 0.94f, 0.08f, sx, 0.49f, -0.24f, mats.powderCoatedBlack);
            addBox(node, "PostFront_" + sx, 0.08f, 0.50f, 0.08f, sx, 0.27f, 0.24f, mats.powderCoatedBlack);
            Geometry diag = new Geometry("Diag_" + sx, new Box(0.035f, 0.34f, 0.035f));
            diag.setLocalTranslation(sx, 0.68f, 0f);
            diag.setLocalRotation(new Quaternion().fromAngleAxis(-0.62f, Vector3f.UNIT_X));
            diag.setMaterial(mats.gunmetalSteel);
            node.attachChild(diag);
        }

        // 3 Angled Heavy Steel Shelves with front rubber lip stops
        float[] shelfY = {0.26f, 0.58f, 0.88f};
        float[] shelfZ = {0.20f, 0.02f, -0.16f};
        for (int t = 0; t < 3; t++) {
            addBox(node, "Shelf_" + t, rackW + 0.04f, 0.045f, 0.26f, 0f, shelfY[t], shelfZ[t], mats.gunmetalSteel);
            addBox(node, "ShelfLip_" + t, rackW + 0.04f, 0.032f, 0.025f, 0f, shelfY[t] + 0.025f, shelfZ[t] + 0.125f, mats.accentCrimson);
        }

        // Individual graduated commercial dumbbells (5 pairs per tier = 15 detailed dumbbells)
        // Top tier keeps exact names "DBHigh_-2" .. "DBHigh_2" so BicepCurlController hides DBHigh_-1 & DBHigh_1!
        int[] topKgs = {10, 12, 15, 18, 20};
        int[] midKgs = {22, 25, 28, 30, 32};
        int[] botKgs = {35, 38, 40, 45, 50};
        for (int i = -2; i <= 2; i++) {
            int idx = i + 2;
            float dx = i * 0.40f;
            float sizeFactor = (i + 3) / 5.0f; // Progressive weight sizes left -> right

            // Bottom tier: heaviest pro rubber dumbbells (35-50kg)
            node.attachChild(buildIndividualDumbbell("DBBot_" + i, botKgs[idx],
                    dx, shelfY[0] + 0.095f, shelfZ[0], 0.080f + sizeFactor * 0.016f, 0.068f, 0.15f));
            // Middle tier: medium-heavy rubber dumbbells (22-32kg)
            node.attachChild(buildIndividualDumbbell("DBLow_" + i, midKgs[idx],
                    dx, shelfY[1] + 0.082f, shelfZ[1], 0.066f + sizeFactor * 0.014f, 0.056f, 0.145f));
            // Top tier: light-medium dumbbells (10-20kg)
            node.attachChild(buildIndividualDumbbell("DBHigh_" + i, topKgs[idx],
                    dx, shelfY[2] + 0.070f, shelfZ[2], 0.054f + sizeFactor * 0.012f, 0.046f, 0.14f));
        }

        return node;
    }

    private Node buildIndividualDumbbell(String name, int weightKg, float x, float y, float z,
                                         float headRadius, float headThick, float handleLen) {
        Node db = WeightPlateBuilder.buildDetailedDumbbellX(name, weightKg, headRadius, headThick, handleLen, mats);
        db.setLocalTranslation(x, y, z);
        // Oriented front-to-back on the rack shelf (handles parallel to Z so engraved KG end-caps face player!)
        db.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
        return db;
    }

    // =========================================================================
    // 5. OLYMPIC DEADLIFT PLATFORM + LOADED BARBELL + CHALK BOWL STAND
    // =========================================================================
    private Node buildDeadliftPlatform(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Steel border frame + solid oak lifting center + thick black rubber drop zones on sides
        addBox(node, "PlatformBorder", 2.66f, 0.055f, 2.06f, 0f, 0.0275f, 0f, mats.powderCoatedBlack);
        addBox(node, "OakCenter", 1.16f, 0.062f, 1.96f, 0f, 0.031f, 0f, mats.oakPlatformWood);
        addBox(node, "DropPadL", 0.70f, 0.062f, 1.96f, -0.94f, 0.031f, 0f, mats.rubberGrip);
        addBox(node, "DropPadR", 0.70f, 0.062f, 1.96f, 0.94f, 0.031f, 0f, mats.rubberGrip);
        // Crisp center alignment stripe on oak deck
        addBox(node, "PlatformStripeL", 0.025f, 0.004f, 1.88f, -0.56f, 0.063f, 0f, mats.accentAmber);
        addBox(node, "PlatformStripeR", 0.025f, 0.004f, 1.88f, 0.56f, 0.063f, 0f, mats.accentAmber);

        // Loaded Olympic Deadlift Barbell resting cleanly on the drop mats (radius 0.225m -> y = 0.062 + 0.225 = 0.287m)
        // Positioned at local Z = +0.12m (world Z = -9.28m) so lifter stands at -9.54m facing +Z toward open gym!
        Node deadliftBar = buildOlympicBarbellNode("DeadliftBar", 2.15f, true, true);
        deadliftBar.setLocalTranslation(0f, 0.287f, 0.12f);
        node.attachChild(deadliftBar);

        // Freestanding commercial chalk bowl stand beside platform
        Node chalk = new Node("ChalkStand");
        chalk.setLocalTranslation(1.18f, 0f, -0.78f);
        addBox(chalk, "ChalkBase", 0.42f, 0.04f, 0.42f, 0f, 0.02f, 0f, mats.powderCoatedBlack);
        addCylinderY(chalk, "ChalkPost", 0.026f, 0.86f, 0f, 0.45f, 0f, mats.gunmetalSteel);
        addCylinderY(chalk, "ChalkBowlOuter", 0.19f, 0.12f, 0f, 0.92f, 0f, mats.brushedSteel);
        addCylinderY(chalk, "ChalkPowder", 0.16f, 0.04f, 0f, 0.96f, 0f, mats.ceramicWhite);
        node.attachChild(chalk);

        return node;
    }

    // =========================================================================
    // 6. OLYMPIC WEIGHT PLATE TREE & BARBELL HOLDER
    // =========================================================================
    private Node buildWeightPlateTree(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Heavy welded cross base + central vertical steel column
        addBox(node, "BaseX", 0.72f, 0.06f, 0.10f, 0f, 0.03f, 0f, mats.powderCoatedBlack);
        addBox(node, "BaseZ", 0.10f, 0.06f, 0.68f, 0f, 0.03f, 0f, mats.powderCoatedBlack);
        addBox(node, "CenterColumn", 0.10f, 1.18f, 0.10f, 0f, 0.62f, 0f, mats.powderCoatedBlack);

        // 3 tiers of chrome weight pegs holding graduated non-intersecting Olympic plates (25, 20, 15, 10, 5 KG)
        for (float side : new float[]{-1f, 1f}) {
            // Bottom peg: 25kg red + 20kg blue
            addCylinderX(node, "PegBot_" + side, 0.022f, 0.30f, side * 0.20f, 0.30f, 0f, mats.polishedChrome);
            addDetailedWeightPlateX(node, "P25_" + side, PlateSpec.KG_25, side * 0.095f, 0.30f, 0f);
            addDetailedWeightPlateX(node, "P20_" + side, PlateSpec.KG_20, side * 0.146f, 0.30f, 0f);
            // Mid peg: 15kg yellow + 10kg green
            addCylinderX(node, "PegMid_" + side, 0.022f, 0.27f, side * 0.18f, 0.74f, 0f, mats.polishedChrome);
            addDetailedWeightPlateX(node, "P15_" + side, PlateSpec.KG_15, side * 0.092f, 0.74f, 0f);
            addDetailedWeightPlateX(node, "P10_" + side, PlateSpec.KG_10, side * 0.132f, 0.74f, 0f);
            // Top peg: 5kg charcoal iron plates
            addCylinderX(node, "PegTop_" + side, 0.022f, 0.22f, side * 0.16f, 1.08f, 0f, mats.polishedChrome);
            addDetailedWeightPlateX(node, "P5A_" + side, PlateSpec.KG_5, side * 0.088f, 1.08f, 0f);
            addDetailedWeightPlateX(node, "P5B_" + side, PlateSpec.KG_5, side * 0.120f, 1.08f, 0f);
        }

        // Rear vertical Olympic barbell storage sleeve with spare EZ-curl/Olympic bar
        addCylinderY(node, "BarSleeve", 0.036f, 0.24f, 0f, 0.16f, -0.24f, mats.gunmetalSteel);
        addCylinderY(node, "SpareBar", 0.016f, 1.65f, 0f, 0.90f, -0.24f, mats.polishedChrome);

        return node;
    }

    // =========================================================================
    // 7. COMMERCIAL KETTLEBELL RACK
    // =========================================================================
    private Node buildKettlebellRack(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        addBox(node, "StandL", 0.08f, 0.78f, 0.50f, -0.68f, 0.39f, 0f, mats.powderCoatedBlack);
        addBox(node, "StandR", 0.08f, 0.78f, 0.50f, 0.68f, 0.39f, 0f, mats.powderCoatedBlack);
        addBox(node, "Shelf1", 1.42f, 0.04f, 0.34f, 0f, 0.32f, 0.06f, mats.gunmetalSteel);
        addBox(node, "Shelf2", 1.42f, 0.04f, 0.34f, 0f, 0.72f, -0.04f, mats.gunmetalSteel);

        Material[] kbAccents = {mats.plateGreen10, mats.plateYellow15, mats.plateBlue20, mats.plateRed25};
        for (int i = 0; i < 4; i++) {
            float kx = -0.45f + i * 0.30f;
            addKettlebell(node, "KB_Top_" + i, kx, 0.74f, -0.04f, 0.065f + i * 0.008f, kbAccents[i]);
            addKettlebell(node, "KB_Bot_" + i, kx, 0.34f, 0.06f, 0.082f + i * 0.009f, kbAccents[3 - i]);
        }
        return node;
    }

    private void addKettlebell(Node parent, String name, float x, float shelfTopY, float z, float radius, Material bandMat) {
        Node kb = new Node(name);
        kb.setLocalTranslation(x, shelfTopY + radius * 0.85f, z);
        Geometry body = new Geometry(name + "_Body", new Sphere(8, 10, radius));
        body.setMaterial(mats.powderCoatedBlack);
        kb.attachChild(body);
        Geometry handle = new Geometry(name + "_Handle", new Torus(10, 6, radius * 0.18f, radius * 0.72f));
        handle.setLocalTranslation(0f, radius * 0.92f, 0f);
        handle.setMaterial(bandMat);
        kb.attachChild(handle);
        parent.attachChild(kb);
    }

    // =========================================================================
    // 8. DUAL CABLE CROSSOVER / FUNCTIONAL TRAINER (Full Pulleys + Connected Cables!)
    // =========================================================================
    private Node buildCableCrossoverMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        float halfSpan = 1.48f;
        float towerH = 2.38f;

        // Twin weight stack towers with shrouds, numbered iron plates, chrome guide rods & adjustable carriages
        for (float side : new float[]{-1f, 1f}) {
            float tx = side * halfSpan;
            Node tower = new Node("Tower_" + side);
            tower.setLocalTranslation(tx, 0f, 0f);
            addWeightStackTower(tower, 0f, 0f, towerH);

            // Front adjustable chrome trolley column & red pop-pin carriage
            addBox(tower, "TrolleyCol", 0.07f, towerH - 0.10f, 0.07f, -side * 0.28f, towerH * 0.5f, 0.24f, mats.polishedChrome);
            addBox(tower, "Carriage", 0.11f, 0.16f, 0.14f, -side * 0.28f, 1.56f, 0.24f, mats.accentCrimson);

            // Top pulley wheel + carriage pulley wheel + continuous connected steel cables!
            addPulleyWheelX(tower, "TopPulley1", 0.065f, 0f, towerH - 0.14f, 0f);
            addPulleyWheelX(tower, "TopPulley2", 0.065f, -side * 0.28f, towerH - 0.14f, 0.24f);
            addPulleyWheelX(tower, "MidPulley", 0.055f, -side * 0.28f, 1.56f, 0.30f);

            // Cable segments: Stack -> TopPulley1 -> TopPulley2 -> Carriage -> Hanging D-Ring Handle
            addCableSegment(tower, "CableStack", new Vector3f(0f, 1.52f, 0f), new Vector3f(0f, towerH - 0.14f, 0f));
            addCableSegment(tower, "CableTop", new Vector3f(0f, towerH - 0.14f, 0f), new Vector3f(-side * 0.28f, towerH - 0.14f, 0.24f));
            addCableSegment(tower, "CableDrop", new Vector3f(-side * 0.28f, towerH - 0.14f, 0.24f), new Vector3f(-side * 0.28f, 1.56f, 0.30f));
            addCableSegment(tower, "CableHandleLead", new Vector3f(-side * 0.28f, 1.56f, 0.30f), new Vector3f(-side * 0.36f, 1.24f, 0.34f));

            // Chrome stirrup D-ring handle at end of cable
            addBox(tower, "HandleGrip", 0.024f, 0.13f, 0.024f, -side * 0.36f, 1.16f, 0.34f, mats.rubberGrip);
            addBox(tower, "HandleLoop", 0.014f, 0.09f, 0.09f, -side * 0.36f, 1.21f, 0.34f, mats.polishedChrome);

            node.attachChild(tower);
        }

        // Overhead structural steel arch bridge + dual pull-up bar handles
        addBox(node, "ArchBeam", halfSpan * 2f + 0.20f, 0.11f, 0.12f, 0f, towerH - 0.05f, 0f, mats.powderCoatedBlack);
        addBox(node, "ArchAccent", 1.20f, 0.15f, 0.03f, 0f, towerH - 0.05f, 0.07f, mats.accentCrimson);
        addCylinderX(node, "PullupCross", 0.020f, 1.10f, 0f, towerH - 0.16f, 0.16f, mats.polishedChrome);
        addBox(node, "PullupBracketL", 0.04f, 0.12f, 0.20f, -0.52f, towerH - 0.11f, 0.08f, mats.gunmetalSteel);
        addBox(node, "PullupBracketR", 0.04f, 0.12f, 0.20f, 0.52f, towerH - 0.11f, 0.08f, mats.gunmetalSteel);

        return node;
    }

    // =========================================================================
    // 9. LAT PULLDOWN MACHINE (Weight Stack + Overhead Pulley + Lat Bar + Knee Pads)
    // =========================================================================
    private Node buildLatPulldownMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        addWeightStackTower(node, 0f, -0.45f, 2.24f);

        // Main floor frame spine extending forward to seat
        addBox(node, "BaseSpine", 0.12f, 0.08f, 1.56f, 0f, 0.04f, 0.12f, mats.powderCoatedBlack);
        addBox(node, "FrontFoot", 0.74f, 0.07f, 0.10f, 0f, 0.035f, 0.86f, mats.powderCoatedBlack);

        // Seat post + upholstered seat pad
        addBox(node, "SeatPost", 0.08f, 0.44f, 0.08f, 0f, 0.26f, 0.56f, mats.gunmetalSteel);
        addBox(node, "SeatPad", 0.36f, 0.09f, 0.42f, 0f, 0.50f, 0.56f, mats.leatherBlack);

        // Adjustable thigh hold-down roller assembly
        addBox(node, "KneePost", 0.06f, 0.78f, 0.06f, 0f, 0.42f, 0.18f, mats.polishedChrome);
        addCylinderX(node, "KneeRollerL", 0.065f, 0.22f, -0.15f, 0.74f, 0.22f, mats.leatherBlack);
        addCylinderX(node, "KneeRollerR", 0.065f, 0.22f, 0.15f, 0.74f, 0.22f, mats.leatherBlack);

        // Overhead cantilevered pulley boom + 2 pulley wheels + connected steel cable + wide chrome lat bar
        addBox(node, "TopBoom", 0.10f, 0.10f, 1.16f, 0f, 2.20f, 0.08f, mats.powderCoatedBlack);
        addPulleyWheelX(node, "PulleyBack", 0.065f, 0f, 2.12f, -0.45f);
        addPulleyWheelX(node, "PulleyFront", 0.065f, 0f, 2.12f, 0.56f);

        addCableSegment(node, "CableUp", new Vector3f(0f, 1.50f, -0.45f), new Vector3f(0f, 2.12f, -0.45f));
        addCableSegment(node, "CableTop", new Vector3f(0f, 2.12f, -0.45f), new Vector3f(0f, 2.12f, 0.56f));
        addCableSegment(node, "CableDown", new Vector3f(0f, 2.12f, 0.56f), new Vector3f(0f, 1.72f, 0.56f));

        // Wide bent commercial lat pulldown bar
        addCylinderX(node, "LatBarCenter", 0.018f, 0.78f, 0f, 1.72f, 0.56f, mats.polishedChrome);
        Geometry gripL = new Geometry("LatGripL", new Cylinder(6, 10, 0.022f, 0.24f, true));
        gripL.setLocalTranslation(-0.48f, 1.66f, 0.56f);
        gripL.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0.42f));
        gripL.setMaterial(mats.rubberGrip);
        node.attachChild(gripL);
        Geometry gripR = new Geometry("LatGripR", new Cylinder(6, 10, 0.022f, 0.24f, true));
        gripR.setLocalTranslation(0.48f, 1.66f, 0.56f);
        gripR.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, -0.42f));
        gripR.setMaterial(mats.rubberGrip);
        node.attachChild(gripR);

        return node;
    }

    // =========================================================================
    // 10. SEATED CABLE ROW MACHINE
    // =========================================================================
    private Node buildSeatedCableRowMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        addWeightStackTower(node, 0f, -0.62f, 2.10f);

        // Long horizontal steel base & bench frame
        addBox(node, "LongSpine", 0.12f, 0.08f, 1.92f, 0f, 0.04f, 0.22f, mats.powderCoatedBlack);
        addBox(node, "FootRear", 0.68f, 0.07f, 0.10f, 0f, 0.035f, 1.12f, mats.powderCoatedBlack);
        addBox(node, "BenchLegF", 0.08f, 0.38f, 0.08f, 0f, 0.23f, 0.26f, mats.gunmetalSteel);
        addBox(node, "BenchLegB", 0.08f, 0.38f, 0.08f, 0f, 0.23f, 0.96f, mats.gunmetalSteel);
        addBox(node, "RowSeatPad", 0.34f, 0.09f, 0.92f, 0f, 0.45f, 0.64f, mats.leatherBlack);

        // Twin angled metal footplates
        for (float side : new float[]{-1f, 1f}) {
            Geometry footPlate = new Geometry("FootPlate_" + side, new Box(0.11f, 0.16f, 0.025f));
            footPlate.setLocalTranslation(side * 0.22f, 0.40f, -0.18f);
            footPlate.setLocalRotation(new Quaternion().fromAngleAxis(-0.28f, Vector3f.UNIT_X));
            footPlate.setMaterial(mats.brushedSteel);
            node.attachChild(footPlate);
        }

        // Low pulley + connected cable + chrome V-grip row handle
        addPulleyWheelX(node, "TopPulley", 0.06f, 0f, 1.96f, -0.62f);
        addPulleyWheelX(node, "LowPulley", 0.065f, 0f, 0.48f, -0.30f);
        addCableSegment(node, "RowCableVert", new Vector3f(0f, 1.48f, -0.62f), new Vector3f(0f, 0.48f, -0.30f));
        addCableSegment(node, "RowCableHoriz", new Vector3f(0f, 0.48f, -0.30f), new Vector3f(0f, 0.50f, 0.12f));
        // Close-grip V-handle
        addBox(node, "VGripL", 0.026f, 0.15f, 0.026f, -0.07f, 0.50f, 0.18f, mats.polishedChrome);
        addBox(node, "VGripR", 0.026f, 0.15f, 0.026f, 0.07f, 0.50f, 0.18f, mats.polishedChrome);
        addBox(node, "VGripBridge", 0.16f, 0.025f, 0.06f, 0f, 0.50f, 0.14f, mats.polishedChrome);

        return node;
    }

    // =========================================================================
    // 11. SELECTORIZED CHEST PRESS MACHINE
    // =========================================================================
    private Node buildChestPressMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        addWeightStackTower(node, 0f, -0.52f, 1.88f);

        // Heavy welded commercial frame + base stabilizers
        addBox(node, "FrameBase", 0.88f, 0.08f, 1.38f, 0f, 0.04f, 0.10f, mats.powderCoatedBlack);
        addBox(node, "SeatPost", 0.09f, 0.46f, 0.09f, 0f, 0.27f, 0.46f, mats.gunmetalSteel);
        addBox(node, "SeatPad", 0.40f, 0.09f, 0.38f, 0f, 0.52f, 0.46f, mats.leatherBlack);

        // Contoured backrest + headrest pad
        addBox(node, "BackPost", 0.08f, 0.96f, 0.08f, 0f, 0.72f, 0.16f, mats.gunmetalSteel);
        addBox(node, "BackPad", 0.38f, 0.74f, 0.09f, 0f, 0.98f, 0.22f, mats.leatherBlack);
        addBox(node, "HeadPad", 0.26f, 0.18f, 0.09f, 0f, 1.44f, 0.22f, mats.leatherOxblood);

        // Overhead pivot beam + articulated dual pressing arms with rubber handles
        addBox(node, "TopBeam", 0.10f, 0.10f, 0.96f, 0f, 1.78f, -0.05f, mats.powderCoatedBlack);
        addCylinderX(node, "PivotAxle", 0.045f, 0.76f, 0f, 1.66f, 0.34f, mats.accentCrimson);
        for (float side : new float[]{-1f, 1f}) {
            float ax = side * 0.38f;
            addBox(node, "PressArmVert_" + side, 0.055f, 0.76f, 0.055f, ax, 1.28f, 0.34f, mats.gunmetalSteel);
            addBox(node, "PressArmFwd_" + side, 0.055f, 0.055f, 0.34f, ax, 0.94f, 0.50f, mats.gunmetalSteel);
            addCylinderX(node, "PressGrip_" + side, 0.022f, 0.20f, ax - side * 0.08f, 0.94f, 0.64f, mats.rubberGrip);
        }
        addCableSegment(node, "PressCable", new Vector3f(0f, 1.45f, -0.52f), new Vector3f(0f, 1.72f, 0.34f));

        return node;
    }

    // =========================================================================
    // 12. PEC DECK / BUTTERFLY CHEST FLY MACHINE (Dynamic Pivoting Arms & Weight Stack)
    // =========================================================================
    private Node buildPecDeckMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Rear selectorized weight tower with dynamic sliding "WeightStackMoving" plate carriage
        Node tower = new Node("PecWeightTower");
        tower.setLocalTranslation(0f, 0f, -0.46f);
        addBox(tower, "StackBase", 0.56f, 0.08f, 0.42f, 0f, 0.04f, 0f, mats.powderCoatedBlack);
        addBox(tower, "StackTop", 0.56f, 0.08f, 0.42f, 0f, 2.00f, 0f, mats.powderCoatedBlack);
        addBox(tower, "ShroudL", 0.05f, 2.04f, 0.40f, -0.26f, 1.02f, 0f, mats.powderCoatedBlack);
        addBox(tower, "ShroudR", 0.05f, 2.04f, 0.40f, 0.26f, 1.02f, 0f, mats.powderCoatedBlack);
        addBox(tower, "ShroudBack", 0.52f, 1.88f, 0.03f, 0f, 1.02f, -0.19f, mats.gunmetalSteel);
        addCylinderY(tower, "GuideRodL", 0.014f, 1.88f, -0.14f, 1.02f, 0f, mats.polishedChrome);
        addCylinderY(tower, "GuideRodR", 0.014f, 1.88f, 0.14f, 1.02f, 0f, mats.polishedChrome);
        // Static bottom plates + sliding upper selected stack ("WeightStackMoving")
        addBox(tower, "WeightStackBase", 0.42f, 0.52f, 0.24f, 0f, 0.34f, 0f, mats.powderCoatedBlack);
        Node movingStack = new Node("WeightStackMoving");
        movingStack.setLocalTranslation(0f, 0f, 0f);
        addBox(movingStack, "MovingPlates", 0.42f, 0.68f, 0.24f, 0f, 0.96f, 0f, mats.powderCoatedBlack);
        addBox(movingStack, "MovingLabels", 0.41f, 0.66f, 0.01f, 0f, 0.96f, 0.125f, mats.weightStackFront);
        addCylinderY(movingStack, "SelectorRod", 0.015f, 0.34f, 0f, 1.46f, 0f, mats.polishedChrome);
        addBox(movingStack, "SelectorPin", 0.036f, 0.036f, 0.085f, 0f, 0.80f, 0.15f, mats.accentCrimson);
        tower.attachChild(movingStack);
        node.attachChild(tower);

        // Main floor frame (compact front edge at z=+0.50 so seated feet plant 100% flat on gym floor with zero ankle overlap!),
        // ergonomic seated pad (top y = 0.48m), and vertical backrest (front z = 0.195m)
        addBox(node, "BaseH", 0.92f, 0.08f, 1.06f, 0f, 0.04f, -0.03f, mats.powderCoatedBlack);
        addBox(node, "BackPost", 0.08f, 1.88f, 0.08f, 0f, 0.96f, 0.06f, mats.powderCoatedBlack);
        addBox(node, "SeatCol", 0.09f, 0.40f, 0.09f, 0f, 0.24f, 0.38f, mats.polishedChrome);
        addBox(node, "SeatPopPin", 0.036f, 0.036f, 0.055f, 0f, 0.24f, 0.445f, mats.accentCrimson);
        addBox(node, "SeatPad", 0.38f, 0.08f, 0.38f, 0f, 0.44f, 0.38f, mats.leatherBlack);
        addBox(node, "BackPad", 0.34f, 0.86f, 0.09f, 0f, 0.90f, 0.15f, mats.leatherBlack);
        // Commercial spec & adjustment placard on tower top shroud
        addBox(tower, "SpecPlaque", 0.38f, 0.18f, 0.012f, 0f, 1.78f, 0.205f, mats.equipmentSpecPlaque);
        addCylinderZ(tower, "ShroudBoltL", 0.012f, 0.014f, -0.22f, 1.94f, 0.206f, mats.polishedChrome);
        addCylinderZ(tower, "ShroudBoltR", 0.012f, 0.014f, 0.22f, 1.94f, 0.206f, mats.polishedChrome);

        // Overhead cantilevered cam bridge placing dual pivots directly above seated shoulders (±0.26m, 1.88m, 0.34m)
        addBox(node, "OverheadSpine", 0.12f, 0.09f, 0.86f, 0f, 1.96f, -0.04f, mats.powderCoatedBlack);
        addBox(node, "OverheadT", 0.66f, 0.09f, 0.14f, 0f, 1.96f, 0.34f, mats.powderCoatedBlack);
        addCableSegment(node, "PecCable", new Vector3f(0f, 1.62f, -0.46f), new Vector3f(0f, 1.95f, 0.34f));

        // Articulated Left (+1) and Right (-1) Fly Arm Pivot Assemblies (rotated cleanly by PecDeckController!)
        // Commercial lateral drop-column design: vertical column sits 7cm OUTSIDE the grip with medial C-brackets,
        // giving 100% unrestricted forearm/wrist clearance from open stretch through full peak contraction!
        for (float side : new float[]{-1f, 1f}) {
            String suffix = (side > 0f) ? "L" : "R";
            Node armPivot = new Node("FlyArmPivot_" + suffix);
            armPivot.setLocalTranslation(side * 0.26f, 1.88f, 0.34f);

            // Overhead crimson cam disc & vertical pivot shaft
            addCylinderY(armPivot, "TopCam_" + suffix, 0.115f, 0.05f, 0f, 0f, 0f, mats.accentCrimson);
            addCylinderY(armPivot, "CamCap_" + suffix, 0.042f, 0.08f, 0f, 0.02f, 0f, mats.polishedChrome);

            // Horizontal sweep boom extending from pivot (0, -0.05, 0) to outer vertical drop column (side*0.44, -0.05, +0.12)
            float colX = side * 0.44f;
            float gripX = side * 0.37f;
            float gz = 0.12f;
            float armLen = FastMath.sqrt(colX * colX + gz * gz);
            float armAngle = FastMath.atan2(gz, colX);
            Node topBoom = new Node("FlyArmTop_" + suffix);
            topBoom.setLocalTranslation(colX * 0.5f, -0.05f, gz * 0.5f);
            topBoom.setLocalRotation(new Quaternion().fromAngleAxis(-armAngle, Vector3f.UNIT_Y));
            addBox(topBoom, "BoomBar_" + suffix, armLen + 0.04f, 0.052f, 0.052f, 0f, 0f, 0f, mats.gunmetalSteel);
            armPivot.attachChild(topBoom);

            // Outer vertical steel drop column (7cm lateral of handle -> zero forearm clipping at any fly angle!)
            addBox(armPivot, "FlyArmDrop_" + suffix, 0.048f, 0.92f, 0.048f, colX, -0.49f, gz, mats.gunmetalSteel);
            // Medial C-brackets supporting the vertical rubber grip handle cleanly inside the drop column
            float midX = (colX + gripX) * 0.5f;
            addBox(armPivot, "GripBracketTop_" + suffix, 0.095f, 0.032f, 0.038f, midX, -0.655f, gz, mats.powderCoatedBlack);
            addBox(armPivot, "GripBracketBot_" + suffix, 0.095f, 0.032f, 0.038f, midX, -0.935f, gz, mats.powderCoatedBlack);
            // Vertical knurled rubber fly grip handle (local (side*0.37, -0.795, 0.12) -> world Y = 1.085m!)
            addCylinderY(armPivot, "FlyGrip_" + suffix, 0.022f, 0.28f, gripX, -0.795f, gz, mats.rubberGrip);
            // Chrome end collars on handle
            addCylinderY(armPivot, "GripCapTop_" + suffix, 0.026f, 0.018f, gripX, -0.655f, gz, mats.polishedChrome);
            addCylinderY(armPivot, "GripCapBot_" + suffix, 0.026f, 0.018f, gripX, -0.935f, gz, mats.polishedChrome);
            // Sleek oxblood bumper cushion mounted on the OUTER face of the vertical drop column
            addBox(armPivot, "ForearmPad_" + suffix, 0.045f, 0.30f, 0.068f, colX + side * 0.042f, -0.795f, gz, mats.leatherOxblood);

            node.attachChild(armPivot);
        }

        return node;
    }

    // =========================================================================
    // 13. 45-DEGREE PLATE-LOADED LEG PRESS MACHINE
    // =========================================================================
    private Node buildLegPressMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Heavy rectangular commercial floor frame
        addBox(node, "BaseL", 0.10f, 0.10f, 2.24f, -0.46f, 0.05f, 0f, mats.powderCoatedBlack);
        addBox(node, "BaseR", 0.10f, 0.10f, 2.24f, 0.46f, 0.05f, 0f, mats.powderCoatedBlack);
        addBox(node, "BaseF", 1.02f, 0.10f, 0.10f, 0f, 0.05f, 1.08f, mats.powderCoatedBlack);
        addBox(node, "BaseB", 1.02f, 0.10f, 0.10f, 0f, 0.05f, -1.08f, mats.powderCoatedBlack);

        // Rear upright stanchions supporting 45-degree linear guide rails
        addBox(node, "RearPostL", 0.10f, 1.48f, 0.10f, -0.46f, 0.74f, -0.96f, mats.powderCoatedBlack);
        addBox(node, "RearPostR", 0.10f, 1.48f, 0.10f, 0.46f, 0.74f, -0.96f, mats.powderCoatedBlack);
        addBox(node, "RearCross", 1.02f, 0.10f, 0.10f, 0f, 1.44f, -0.96f, mats.gunmetalSteel);

        // Inclined 45° twin polished chrome sled rails
        Node railGroup = new Node("InclinedRails");
        railGroup.setLocalTranslation(0f, 0.76f, -0.08f);
        railGroup.setLocalRotation(new Quaternion().fromAngleAxis(0.68f, Vector3f.UNIT_X));
        Geometry railL = new Geometry("RailL", new Cylinder(6, 10, 0.026f, 1.98f, true));
        railL.setLocalTranslation(-0.34f, 0f, 0f);
        railL.setMaterial(mats.polishedChrome);
        railGroup.attachChild(railL);
        Geometry railR = new Geometry("RailR", new Cylinder(6, 10, 0.026f, 1.98f, true));
        railR.setLocalTranslation(0.34f, 0f, 0f);
        railR.setMaterial(mats.polishedChrome);
        railGroup.attachChild(railR);

        // Heavy footplate sled + loaded side Olympic weight horns
        Node sled = new Node("LegPressSled");
        sled.setLocalTranslation(0f, 0.12f, -0.28f);
        addBox(sled, "SledCarriage", 0.76f, 0.14f, 0.36f, 0f, 0f, 0f, mats.gunmetalSteel);
        addBox(sled, "FootPlate", 0.84f, 0.54f, 0.05f, 0f, 0.24f, 0.18f, mats.powderCoatedBlack);
        addBox(sled, "FootTread", 0.76f, 0.46f, 0.02f, 0f, 0.24f, 0.21f, mats.brushedSteel);
        for (float side : new float[]{-1f, 1f}) {
            addCylinderX(sled, "WeightHorn_" + side, 0.024f, 0.36f, side * 0.56f, 0.04f, -0.04f, mats.polishedChrome);
            addDetailedWeightPlateX(sled, "LP25_" + side, PlateSpec.KG_25, side * 0.45f, 0.04f, -0.04f);
            addDetailedWeightPlateX(sled, "LP20_" + side, PlateSpec.KG_20, side * 0.502f, 0.04f, -0.04f);
        }
        railGroup.attachChild(sled);
        node.attachChild(railGroup);

        // Reclined ergonomic seat & padded backrest at front (+Z) + red safety lock levers
        addBox(node, "SeatCushion", 0.46f, 0.09f, 0.38f, 0f, 0.36f, 0.52f, mats.leatherBlack);
        Node backNode = new Node("LegPressBack");
        backNode.setLocalTranslation(0f, 0.62f, 0.82f);
        backNode.setLocalRotation(new Quaternion().fromAngleAxis(-0.52f, Vector3f.UNIT_X));
        addBox(backNode, "BackPad", 0.46f, 0.78f, 0.09f, 0f, 0f, 0f, mats.leatherBlack);
        addBox(backNode, "Headrest", 0.30f, 0.18f, 0.09f, 0f, 0.44f, 0f, mats.leatherOxblood);
        node.attachChild(backNode);

        // Side safety stop handles
        addCylinderY(node, "SafetyHandleL", 0.020f, 0.34f, -0.34f, 0.52f, 0.54f, mats.accentCrimson);
        addCylinderY(node, "SafetyHandleR", 0.020f, 0.34f, 0.34f, 0.52f, 0.54f, mats.accentCrimson);

        return node;
    }

    // =========================================================================
    // 14. LEG EXTENSION / LEG CURL MACHINE
    // =========================================================================
    private Node buildLegExtensionMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Side-mounted weight stack tower
        addWeightStackTower(node, -0.62f, -0.10f, 1.72f);

        // Main frame & seat assembly
        addBox(node, "BaseMain", 1.18f, 0.08f, 1.18f, -0.14f, 0.04f, 0f, mats.powderCoatedBlack);
        addBox(node, "SeatSupport", 0.10f, 0.48f, 0.54f, 0.16f, 0.28f, 0.08f, mats.gunmetalSteel);
        addBox(node, "SeatPad", 0.44f, 0.10f, 0.48f, 0.16f, 0.56f, 0.12f, mats.leatherBlack);

        Node back = new Node("LegExtBack");
        back.setLocalTranslation(0.16f, 0.90f, -0.22f);
        back.setLocalRotation(new Quaternion().fromAngleAxis(-0.22f, Vector3f.UNIT_X));
        addBox(back, "BackPad", 0.42f, 0.68f, 0.09f, 0f, 0f, 0f, mats.leatherBlack);
        node.attachChild(back);

        // Side stabilization grip handles
        addCylinderY(node, "SideGripL", 0.018f, 0.24f, -0.10f, 0.62f, 0.16f, mats.rubberGrip);
        addCylinderY(node, "SideGripR", 0.018f, 0.24f, 0.42f, 0.62f, 0.16f, mats.rubberGrip);

        // Rotary range-of-motion cam dial + lever arm + cylindrical shin roller pad
        addCylinderX(node, "CamDial", 0.11f, 0.06f, -0.12f, 0.54f, 0.36f, mats.accentCrimson);
        addBox(node, "LeverArm", 0.05f, 0.46f, 0.05f, -0.12f, 0.34f, 0.44f, mats.polishedChrome);
        addCylinderX(node, "ShinRoller", 0.075f, 0.46f, 0.16f, 0.20f, 0.46f, mats.leatherOxblood);
        addCableSegment(node, "LegExtCable", new Vector3f(-0.62f, 1.48f, -0.10f), new Vector3f(-0.12f, 0.54f, 0.36f));

        return node;
    }

    // =========================================================================
    // 15. COMMERCIAL SMITH MACHINE
    // =========================================================================
    private Node buildSmithMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        float h = 2.28f;
        // Heavy commercial steel base
        addBox(node, "BaseL", 0.11f, 0.09f, 1.38f, -0.74f, 0.045f, 0f, mats.powderCoatedBlack);
        addBox(node, "BaseR", 0.11f, 0.09f, 1.38f, 0.74f, 0.045f, 0f, mats.powderCoatedBlack);
        addBox(node, "BaseRear", 1.58f, 0.09f, 0.10f, 0f, 0.045f, -0.62f, mats.powderCoatedBlack);

        // Twin slightly tilted guide columns + polished chrome linear guide rods + safety notch racks
        for (float side : new float[]{-1f, 1f}) {
            float sx = side * 0.74f;
            addBox(node, "RearCol_" + side, 0.09f, h, 0.09f, sx, h * 0.5f, -0.52f, mats.powderCoatedBlack);
            addBox(node, "FrontCol_" + side, 0.09f, h, 0.09f, sx, h * 0.5f, 0.18f, mats.gunmetalSteel);
            addCylinderY(node, "GuideRod_" + side, 0.020f, h - 0.16f, sx - side * 0.08f, h * 0.5f, 0.28f, mats.polishedChrome);
            addBox(node, "BearingBlock_" + side, 0.09f, 0.16f, 0.11f, sx - side * 0.08f, 1.24f, 0.28f, mats.accentCrimson);
            addBox(node, "SafetyStop_" + side, 0.08f, 0.08f, 0.14f, sx - side * 0.08f, 0.72f, 0.28f, mats.accentAmber);
            // Side storage horns with spare plates
            addCylinderX(node, "Horn_" + side, 0.022f, 0.24f, sx + side * 0.14f, 0.52f, -0.52f, mats.polishedChrome);
            addDetailedWeightPlateX(node, "SmithStore_" + side, PlateSpec.KG_20, sx + side * 0.13f, 0.52f, -0.52f);
        }

        // Top arch frame
        addBox(node, "TopCrossF", 1.60f, 0.10f, 0.10f, 0f, h - 0.04f, 0.18f, mats.powderCoatedBlack);
        addBox(node, "TopCrossB", 1.60f, 0.10f, 0.10f, 0f, h - 0.04f, -0.52f, mats.powderCoatedBlack);
        addBox(node, "TopSideL", 0.09f, 0.10f, 0.78f, -0.74f, h - 0.04f, -0.17f, mats.powderCoatedBlack);
        addBox(node, "TopSideR", 0.09f, 0.10f, 0.78f, 0.74f, h - 0.04f, -0.17f, mats.powderCoatedBlack);

        // Guided Olympic Smith Barbell with bumper plates
        Node guidedBar = buildOlympicBarbellNode("SmithGuidedBar", 2.10f, true, false);
        guidedBar.setLocalTranslation(0f, 1.24f, 0.28f);
        node.attachChild(guidedBar);

        return node;
    }

    // =========================================================================
    // 16. SELECTORIZED OVERHEAD SHOULDER PRESS MACHINE
    // =========================================================================
    private Node buildShoulderPressMachine(String name, float x, float z, float rotY) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);
        node.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        addWeightStackTower(node, 0f, -0.50f, 1.94f);

        addBox(node, "BaseFrame", 0.90f, 0.08f, 1.32f, 0f, 0.04f, 0.08f, mats.powderCoatedBlack);
        addBox(node, "SeatPost", 0.09f, 0.46f, 0.09f, 0f, 0.27f, 0.42f, mats.gunmetalSteel);
        addBox(node, "SeatPad", 0.38f, 0.09f, 0.36f, 0f, 0.52f, 0.42f, mats.leatherBlack);
        addBox(node, "BackPad", 0.36f, 0.78f, 0.09f, 0f, 0.98f, 0.18f, mats.leatherBlack);

        // Rear pivot & overhead articulated shoulder press arms
        addBox(node, "OverheadSupport", 0.10f, 0.10f, 0.76f, 0f, 1.84f, -0.14f, mats.powderCoatedBlack);
        addCylinderX(node, "ShoulderPivot", 0.045f, 0.72f, 0f, 1.54f, 0.04f, mats.accentAmber);
        for (float side : new float[]{-1f, 1f}) {
            float sx = side * 0.38f;
            addBox(node, "ArmLink_" + side, 0.055f, 0.055f, 0.52f, sx, 1.54f, 0.30f, mats.gunmetalSteel);
            addBox(node, "ArmDrop_" + side, 0.055f, 0.22f, 0.055f, sx, 1.44f, 0.52f, mats.gunmetalSteel);
            addCylinderX(node, "Grip_" + side, 0.022f, 0.22f, sx + side * 0.06f, 1.34f, 0.52f, mats.rubberGrip);
        }
        addCableSegment(node, "ShoulderCable", new Vector3f(0f, 1.48f, -0.50f), new Vector3f(0f, 1.54f, 0.04f));

        return node;
    }

    // =========================================================================
    // 17. COMMERCIAL CARDIO EQUIPMENT (Treadmill, Spin Bike, Rower, Elliptical)
    // =========================================================================
    private Node buildCommercialTreadmill(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Heavy steel base deck + textured ribbed running belt + aluminum side step rails + front motor hood
        addBox(node, "DeckFrame", 0.86f, 0.14f, 1.94f, 0f, 0.09f, 0.02f, mats.powderCoatedBlack);
        addBox(node, "RunningBelt", 0.60f, 0.022f, 1.56f, 0f, 0.17f, 0.14f, mats.treadmillBelt);
        addBox(node, "SideRailL", 0.09f, 0.03f, 1.56f, -0.36f, 0.17f, 0.14f, mats.brushedSteel);
        addBox(node, "SideRailR", 0.09f, 0.03f, 1.56f, 0.36f, 0.17f, 0.14f, mats.brushedSteel);
        addBox(node, "MotorHood", 0.84f, 0.22f, 0.42f, 0f, 0.22f, -0.76f, mats.gunmetalSteel);
        addBox(node, "HoodStripe", 0.85f, 0.03f, 0.06f, 0f, 0.30f, -0.57f, mats.accentAmber);

        // Angled commercial side uprights + wraparound ergonomic handrails
        for (float side : new float[]{-1f, 1f}) {
            float ux = side * 0.38f;
            addBox(node, "Upright_" + side, 0.07f, 1.18f, 0.10f, ux, 0.72f, -0.76f, mats.gunmetalSteel);
            addBox(node, "Handrail_" + side, 0.045f, 0.045f, 0.68f, ux, 1.02f, -0.44f, mats.rubberGrip);
        }

        // Angled digital console + crisp telemetry screen + dual bottle trays
        Node console = new Node("Console");
        console.setLocalTranslation(0f, 1.32f, -0.72f);
        console.setLocalRotation(new Quaternion().fromAngleAxis(-0.32f, Vector3f.UNIT_X));
        addBox(console, "ConsoleBody", 0.84f, 0.34f, 0.12f, 0f, 0f, 0f, mats.powderCoatedBlack);
        addBox(console, "Display", 0.50f, 0.24f, 0.02f, 0f, 0.02f, 0.062f, mats.consoleScreen);
        addBox(console, "StopKey", 0.06f, 0.05f, 0.03f, 0f, -0.13f, 0.06f, mats.accentCrimson);
        node.attachChild(console);

        return node;
    }

    private Node buildCommercialSpinBike(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Heavy stabilized feet with leveling pads
        addBox(node, "BaseFront", 0.56f, 0.06f, 0.09f, 0f, 0.03f, -0.46f, mats.powderCoatedBlack);
        addBox(node, "BaseRear", 0.56f, 0.06f, 0.09f, 0f, 0.03f, 0.46f, mats.powderCoatedBlack);
        addBox(node, "BaseSpine", 0.09f, 0.07f, 0.96f, 0f, 0.05f, 0f, mats.powderCoatedBlack);

        // Precision cast-iron weighted flywheel + crimson accent ring + brake caliper
        addCylinderX(node, "Flywheel", 0.24f, 0.065f, 0f, 0.34f, -0.34f, mats.gunmetalSteel);
        addCylinderX(node, "FlywheelHub", 0.10f, 0.075f, 0f, 0.34f, -0.34f, mats.accentCrimson);
        addBox(node, "ResistanceKnob", 0.045f, 0.06f, 0.045f, 0f, 0.62f, -0.20f, mats.accentCrimson);

        // Triangular frame + pedals + chrome adjustable seat & handlebar posts
        addBox(node, "MainTube", 0.08f, 0.38f, 0.66f, 0f, 0.34f, 0.02f, mats.gunmetalSteel);
        addBox(node, "PedalL", 0.10f, 0.03f, 0.12f, -0.15f, 0.22f, 0.04f, mats.rubberGrip);
        addBox(node, "PedalR", 0.10f, 0.03f, 0.12f, 0.15f, 0.36f, 0.04f, mats.rubberGrip);
        addBox(node, "SeatPost", 0.045f, 0.48f, 0.045f, 0f, 0.68f, 0.30f, mats.polishedChrome);
        addBox(node, "Saddle", 0.16f, 0.065f, 0.27f, 0f, 0.94f, 0.28f, mats.leatherBlack);
        addBox(node, "HandlePost", 0.045f, 0.54f, 0.045f, 0f, 0.72f, -0.28f, mats.polishedChrome);
        addCylinderX(node, "HandleBar", 0.018f, 0.48f, 0f, 0.98f, -0.28f, mats.rubberGrip);
        addBox(node, "AeroBarL", 0.03f, 0.03f, 0.20f, -0.16f, 0.99f, -0.34f, mats.rubberGrip);
        addBox(node, "AeroBarR", 0.03f, 0.03f, 0.20f, 0.16f, 0.99f, -0.34f, mats.rubberGrip);
        addBox(node, "BikeComputer", 0.14f, 0.10f, 0.03f, 0f, 1.04f, -0.34f, mats.consoleScreen);

        return node;
    }

    private Node buildCommercialRowingMachine(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Long extruded aluminum monorail + front & rear legs
        addBox(node, "Monorail", 0.10f, 0.08f, 2.08f, 0f, 0.30f, 0.14f, mats.brushedSteel);
        addBox(node, "RailTop", 0.08f, 0.015f, 2.04f, 0f, 0.348f, 0.14f, mats.polishedChrome);
        addBox(node, "RearStand", 0.52f, 0.28f, 0.08f, 0f, 0.14f, 1.12f, mats.powderCoatedBlack);
        addBox(node, "FrontStand", 0.56f, 0.28f, 0.08f, 0f, 0.14f, -0.66f, mats.powderCoatedBlack);

        // Perforated flywheel fan housing + monitor arm
        addCylinderX(node, "FanHousing", 0.27f, 0.18f, 0f, 0.44f, -0.82f, mats.powderCoatedBlack);
        addCylinderX(node, "FanCenter", 0.14f, 0.195f, 0f, 0.44f, -0.82f, mats.gunmetalSteel);
        addBox(node, "MonitorArm", 0.04f, 0.44f, 0.04f, 0f, 0.72f, -0.62f, mats.powderCoatedBlack);
        addBox(node, "PM5Monitor", 0.18f, 0.14f, 0.03f, 0f, 0.94f, -0.58f, mats.consoleScreen);

        // Foot stretchers, ergonomic sliding seat, and chain + handlebar
        addBox(node, "FootplateL", 0.10f, 0.20f, 0.03f, -0.14f, 0.36f, -0.44f, mats.rubberGrip);
        addBox(node, "FootplateR", 0.10f, 0.20f, 0.03f, 0.14f, 0.36f, -0.44f, mats.rubberGrip);
        addBox(node, "SlidingSeat", 0.32f, 0.065f, 0.26f, 0f, 0.39f, 0.36f, mats.leatherBlack);
        addCableSegment(node, "RowChain", new Vector3f(0f, 0.48f, -0.76f), new Vector3f(0f, 0.52f, -0.28f));
        addCylinderX(node, "RowHandle", 0.018f, 0.40f, 0f, 0.52f, -0.28f, mats.rubberGrip);

        return node;
    }

    private Node buildEllipticalTrainer(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Heavy floor rails & rear shrouded flywheel housing
        addBox(node, "BaseSpine", 0.68f, 0.09f, 1.78f, 0f, 0.045f, 0f, mats.powderCoatedBlack);
        addBox(node, "FlywheelShroud", 0.48f, 0.46f, 0.56f, 0f, 0.32f, -0.58f, mats.gunmetalSteel);
        addCylinderX(node, "WheelAccent", 0.20f, 0.50f, 0f, 0.32f, -0.58f, mats.accentAmber);

        // Twin stride pedal rails & footpads (offset stride pose)
        addBox(node, "StrideBarL", 0.05f, 0.05f, 1.18f, -0.24f, 0.26f, 0.08f, mats.brushedSteel);
        addBox(node, "StrideBarR", 0.05f, 0.05f, 1.18f, 0.24f, 0.34f, 0.02f, mats.brushedSteel);
        addBox(node, "PedalL", 0.16f, 0.04f, 0.36f, -0.24f, 0.30f, 0.36f, mats.rubberGrip);
        addBox(node, "PedalR", 0.16f, 0.04f, 0.36f, 0.24f, 0.38f, 0.22f, mats.rubberGrip);

        // Front console mast + dual articulated moving arms + digital screen
        addBox(node, "ConsoleMast", 0.12f, 1.26f, 0.12f, 0f, 0.68f, -0.66f, mats.powderCoatedBlack);
        addBox(node, "ConsoleHead", 0.56f, 0.28f, 0.10f, 0f, 1.32f, -0.62f, mats.powderCoatedBlack);
        addBox(node, "ConsoleDisplay", 0.36f, 0.18f, 0.02f, 0f, 1.34f, -0.56f, mats.consoleScreen);
        for (float side : new float[]{-1f, 1f}) {
            addCylinderY(node, "MoveArm_" + side, 0.020f, 1.18f, side * 0.32f, 0.92f, -0.44f, mats.polishedChrome);
            addCylinderY(node, "ArmGrip_" + side, 0.025f, 0.36f, side * 0.32f, 1.36f, -0.44f, mats.rubberGrip);
        }

        return node;
    }

    // =========================================================================
    // 18. BOXING HEAVY BAG (Preserves exact "BagPivot" at (0, 2.18, 0.05)!)
    // =========================================================================
    private Node buildCommercialPunchingBag(String name, float x, float z) {
        Node node = new Node(name);
        node.setLocalTranslation(x, 0f, z);

        // Heavy triangular base with plate stabilizer pins & angled gusseted steel mast
        addBox(node, "BaseSpine", 0.12f, 0.07f, 1.05f, 0f, 0.035f, -0.22f, mats.powderCoatedBlack);
        addBox(node, "BaseCross", 1.04f, 0.07f, 0.12f, 0f, 0.035f, -0.58f, mats.powderCoatedBlack);
        // Weight stabilizer plates on rear base legs
        addCylinderY(node, "StabPlateL", 0.16f, 0.04f, -0.42f, 0.09f, -0.58f, mats.rubberWeight);
        addCylinderY(node, "StabPlateR", 0.16f, 0.04f, 0.42f, 0.09f, -0.58f, mats.rubberWeight);

        addBox(node, "Upright", 0.10f, 2.28f, 0.10f, 0f, 1.14f, -0.56f, mats.powderCoatedBlack);
        addBox(node, "TopArm", 0.10f, 0.10f, 0.72f, 0f, 2.24f, -0.24f, mats.powderCoatedBlack);
        Geometry gusset = new Geometry("Gusset", new Box(0.04f, 0.34f, 0.04f));
        gusset.setLocalTranslation(0f, 2.02f, -0.34f);
        gusset.setLocalRotation(new Quaternion().fromAngleAxis(0.78f, Vector3f.UNIT_X));
        gusset.setMaterial(mats.gunmetalSteel);
        node.attachChild(gusset);

        // Exact "BagPivot" position required by HeavyBagController!
        Node bagPivot = new Node("BagPivot");
        bagPivot.setLocalTranslation(0f, 2.18f, 0.05f);

        // Steel swivel & 4 hanging chains
        addCylinderY(bagPivot, "Swivel", 0.028f, 0.08f, 0f, -0.04f, 0f, mats.polishedChrome);
        for (float[] offset : new float[][]{{-0.14f, 0f}, {0.14f, 0f}, {0f, -0.14f}, {0f, 0.14f}}) {
            addCableSegment(bagPivot, "Chain_" + offset[0] + "_" + offset[1],
                    new Vector3f(0f, -0.06f, 0f), new Vector3f(offset[0], -0.28f, offset[1]));
        }

        // Heavy stitched leather bag body + red target band + top/bottom caps
        addCylinderY(bagPivot, name + "_Bag", 0.21f, 1.14f, 0f, -0.82f, 0f, mats.leatherBlack);
        addCylinderY(bagPivot, name + "_TargetBand", 0.216f, 0.22f, 0f, -0.78f, 0f, mats.leatherOxblood);
        addCylinderY(bagPivot, name + "_TopRim", 0.205f, 0.05f, 0f, -0.26f, 0f, mats.gunmetalSteel);
        node.attachChild(bagPivot);

        return node;
    }

    // =========================================================================
    // 19. CHAMPIONSHIP BOXING RING
    // =========================================================================
    private Node buildChampionshipSparringRing(String name, float x2d, float y2d, float w2d, float h2d) {
        Node node = new Node(name);
        float w = w2d / 50.0f;
        float d = h2d / 50.0f;
        float cx = GymZoneBuilder.toWorldX(x2d + w2d * 0.5f);
        float cz = GymZoneBuilder.toWorldZ(y2d + h2d * 0.5f);
        node.setLocalTranslation(cx, 0f, cz);

        float matH = 0.36f;
        // Elevated platform with black vinyl skirt apron + branded canvas mat
        addBox(node, "RingApron", w, matH, d, 0f, matH * 0.5f, 0f, mats.powderCoatedBlack);
        addBox(node, "RingTrim", w + 0.04f, 0.04f, d + 0.04f, 0f, matH - 0.02f, 0f, mats.accentCrimson);
        addBox(node, "RingCanvas", w - 0.14f, 0.045f, d - 0.14f, 0f, matH + 0.022f, 0f, mats.ringCanvas);

        // Corner steel entry steps on West side (facing lounge/combat walkway)
        addBox(node, "Step1", 0.30f, 0.12f, 0.90f, -w * 0.5f - 0.28f, 0.06f, 0f, mats.gunmetalSteel);
        addBox(node, "Step2", 0.30f, 0.24f, 0.90f, -w * 0.5f - 0.10f, 0.12f, 0f, mats.gunmetalSteel);

        float halfW = w * 0.5f - 0.22f;
        float halfD = d * 0.5f - 0.22f;
        float postH = 1.48f;

        // 4 Heavy corner steel posts + padded corner cushions (2 red, 2 white/blue)
        float[][] corners = {{-halfW, -halfD}, {halfW, -halfD}, {-halfW, halfD}, {halfW, halfD}};
        Material[] postMats = {mats.accentCrimson, mats.plateBlue20, mats.towelWhite, mats.accentCrimson};
        for (int i = 0; i < 4; i++) {
            addCylinderY(node, "CornerPost_" + i, 0.065f, postH, corners[i][0], matH + postH * 0.5f, corners[i][1], mats.gunmetalSteel);
            addCylinderY(node, "CornerPad_" + i, 0.105f, 1.12f,
                    corners[i][0] * 0.95f, matH + 0.80f, corners[i][1] * 0.95f, postMats[i]);
        }

        // 4 taut championship ropes per side (cylindrical, not flat boxes!) + vertical rope spacers
        float[] ropeHeights = {matH + 0.36f, matH + 0.68f, matH + 1.00f, matH + 1.32f};
        Material[] ropeMats = {mats.accentCrimson, mats.towelWhite, mats.towelWhite, mats.accentCrimson};
        for (int i = 0; i < ropeHeights.length; i++) {
            float ry = ropeHeights[i];
            Material rm = ropeMats[i];
            addCylinderX(node, "RopeN_" + i, 0.018f, halfW * 2f, 0f, ry, -halfD, rm);
            addCylinderX(node, "RopeS_" + i, 0.018f, halfW * 2f, 0f, ry, halfD, rm);
            Geometry rw = new Geometry("RopeW_" + i, new Cylinder(6, 8, 0.018f, halfD * 2f, true));
            rw.setLocalTranslation(-halfW, ry, 0f);
            rw.setMaterial(rm);
            node.attachChild(rw);
            Geometry re = new Geometry("RopeE_" + i, new Cylinder(6, 8, 0.018f, halfD * 2f, true));
            re.setLocalTranslation(halfW, ry, 0f);
            re.setMaterial(rm);
            node.attachChild(re);
        }

        // Rope separator straps at midpoints
        for (float sx : new float[]{-1.2f, 1.2f}) {
            addBox(node, "SpacerN_" + sx, 0.04f, 1.00f, 0.025f, sx, matH + 0.84f, -halfD, mats.towelWhite);
            addBox(node, "SpacerS_" + sx, 0.04f, 1.00f, 0.025f, sx, matH + 0.84f, halfD, mats.towelWhite);
        }

        return node;
    }

    // =========================================================================
    // SHARED MECHANICAL SUB-ASSEMBLIES (Weight Stacks, Barbells, Plates, Cables)
    // =========================================================================
    private void addWeightStackTower(Node parent, float x, float z, float height) {
        Node tower = new Node("WeightStackTower");
        tower.setLocalTranslation(x, 0f, z);

        // Protective side steel shrouds + top cap + base
        addBox(tower, "StackBase", 0.56f, 0.08f, 0.42f, 0f, 0.04f, 0f, mats.powderCoatedBlack);
        addBox(tower, "StackTop", 0.56f, 0.08f, 0.42f, 0f, height - 0.04f, 0f, mats.powderCoatedBlack);
        addBox(tower, "ShroudL", 0.05f, height, 0.40f, -0.26f, height * 0.5f, 0f, mats.powderCoatedBlack);
        addBox(tower, "ShroudR", 0.05f, height, 0.40f, 0.26f, height * 0.5f, 0f, mats.powderCoatedBlack);
        addBox(tower, "ShroudBack", 0.52f, height - 0.16f, 0.03f, 0f, height * 0.5f, -0.19f, mats.gunmetalSteel);

        // Twin polished chrome vertical guide rods
        addCylinderY(tower, "GuideRodL", 0.014f, height - 0.16f, -0.14f, height * 0.5f, 0f, mats.polishedChrome);
        addCylinderY(tower, "GuideRodR", 0.014f, height - 0.16f, 0.14f, height * 0.5f, 0f, mats.polishedChrome);

        // Selectorized iron weight stack block with numbered plate index front + red selector pin
        addBox(tower, "WeightStackBody", 0.42f, 1.24f, 0.24f, 0f, 0.72f, 0f, mats.powderCoatedBlack);
        addBox(tower, "WeightStackLabels", 0.41f, 1.22f, 0.01f, 0f, 0.72f, 0.125f, mats.weightStackFront);
        addCylinderY(tower, "SelectorRod", 0.015f, 0.36f, 0f, 1.50f, 0f, mats.polishedChrome);
        addBox(tower, "SelectorPin", 0.035f, 0.035f, 0.08f, 0f, 0.86f, 0.15f, mats.accentCrimson);
        // Commercial machine spec/instruction placard & machined shroud bolts
        addBox(tower, "SpecPlaque", 0.38f, 0.18f, 0.012f, 0f, height - 0.22f, 0.205f, mats.equipmentSpecPlaque);
        addCylinderZ(tower, "ShroudBoltL", 0.011f, 0.014f, -0.22f, height - 0.08f, 0.206f, mats.polishedChrome);
        addCylinderZ(tower, "ShroudBoltR", 0.011f, 0.014f, 0.22f, height - 0.08f, 0.206f, mats.polishedChrome);

        parent.attachChild(tower);
    }

    private Node buildOlympicBarbellNode(String name, float length, boolean loaded, boolean heavy) {
        PlateSpec[] specs = !loaded ? new PlateSpec[0]
                : (heavy ? new PlateSpec[]{PlateSpec.KG_25, PlateSpec.KG_20, PlateSpec.KG_15}
                : new PlateSpec[]{PlateSpec.KG_25, PlateSpec.KG_20});
        return WeightPlateBuilder.buildOlympicBarbell(name, length, specs, mats);
    }

    private void addDetailedWeightPlateX(Node parent, String name, PlateSpec spec,
                                         float x, float y, float z) {
        Node plate = WeightPlateBuilder.buildOlympicPlateX(name, spec, mats);
        plate.setLocalTranslation(x, y, z);
        parent.attachChild(plate);
    }

    private void addCylinderZ(Node parent, String name, float radius, float length,
                              float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Cylinder(8, 20, radius, length, true));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private void addPulleyWheelX(Node parent, String name, float radius, float x, float y, float z) {
        addCylinderX(parent, name, radius, 0.028f, x, y, z, mats.gunmetalSteel);
        addCylinderX(parent, name + "_Axle", radius * 0.28f, 0.045f, x, y, z, mats.polishedChrome);
    }

    /** Creates a taut steel cable cylinder connected cleanly from point A to point B. */
    private void addCableSegment(Node parent, String name, Vector3f a, Vector3f b) {
        Vector3f diff = b.subtract(a);
        float len = diff.length();
        if (len < 0.005f) {
            return;
        }
        Geometry cable = new Geometry(name, new Cylinder(4, 6, 0.0055f, len, true));
        Vector3f mid = a.add(b).multLocal(0.5f);
        cable.setLocalTranslation(mid);
        Quaternion q = new Quaternion();
        q.lookAt(diff.normalizeLocal(), Vector3f.UNIT_Y);
        cable.setLocalRotation(q);
        cable.setMaterial(mats.steelCable);
        parent.attachChild(cable);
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
        Geometry geo = new Geometry(name, new Cylinder(8, 20, radius, length, true));
        geo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private void addCylinderY(Node parent, String name, float radius, float length,
                              float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Cylinder(8, 20, radius, length, true));
        geo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }
}
