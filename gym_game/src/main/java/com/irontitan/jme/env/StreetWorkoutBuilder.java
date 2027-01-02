package com.irontitan.jme.env;

import com.irontitan.jme.GymTextureGenerator;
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
import com.jme3.scene.shape.Sphere;

import java.awt.Color;

/**
 * Builds the dedicated Outdoor Street Workout Courtyard directly outside the North glass
 * entrance doors (X in [-13.5, +6.5], Z in [-24.5, -11.6]):
 * - Poured EPDM safety rubber calisthenics pad, concrete curbing, and green athletic turf strip
 * - Steel & cedar-wood courtyard perimeter fence, urban tree planters, street lamps, sky cyclorama
 * - Multi-bay Pull-Up Bar Rig (StreetPullUp_1, StreetPullUp_2)
 * - Commercial Parallel Dip Bars (StreetDipBars_1, StreetDipBars_2)
 * - Push-Up Mat + Steel Parallettes (StreetPushUpMat_1) & Plank Mat (StreetPlankMat_1)
 * - Functional Bodyweight Squat Turf Pad + Plyo Box (StreetSquatPad_1)
 * - Outdoor Cedar & Steel Park Benches (OutdoorBench_1, OutdoorBench_2)
 */
public final class StreetWorkoutBuilder {

    public static final float PARK_MIN_X = -13.5f;
    public static final float PARK_MAX_X = 6.5f;
    public static final float PARK_MIN_Z = -24.5f;
    public static final float PARK_MAX_Z = -11.6f;

    public static final float PULLUP_BAR_HEIGHT = 2.26f;
    public static final float DIP_BAR_HEIGHT = 1.24f;
    public static final float DIP_BAR_HALF_GAP = 0.28f;

    private final AssetManager am;
    private final GymMaterialLibrary mats;

    public StreetWorkoutBuilder(AssetManager am, GymMaterialLibrary mats) {
        this.am = am;
        this.mats = mats;
    }

    public Node buildStreetWorkoutPark() {
        Node park = new Node("OutdoorStreetWorkoutPark");

        // 1. Outdoor Courtyard Flooring & Safety Surfaces
        buildCourtyardGround(park);

        // 2. Perimeter Fence, Entry Arch, Street Lamps, Planters & Daylight Sky Horizon
        buildPerimeterAndAtmosphere(park);

        // 3. Dedicated Outdoor Street Workout Equipment
        park.attachChild(buildPullUpRig("StreetPullUp_1", -1.2f, -16.8f));
        park.attachChild(buildPullUpRig("StreetPullUp_2", 1.0f, -16.8f));
        park.attachChild(buildParallelDipBars("StreetDipBars_1", 3.4f, -16.8f));
        park.attachChild(buildParallelDipBars("StreetDipBars_2", 3.4f, -20.2f));
        park.attachChild(buildPushUpStation("StreetPushUpMat_1", -6.2f, -16.4f));
        park.attachChild(buildPlankStation("StreetPlankMat_1", -6.2f, -19.8f));
        park.attachChild(buildBodyweightSquatPad("StreetSquatPad_1", -9.8f, -17.0f));
        park.attachChild(buildOutdoorParkBench("OutdoorBench_1", -10.2f, -21.8f, 0f));
        park.attachChild(buildOutdoorParkBench("OutdoorBench_2", -0.2f, -21.8f, 0f));

        park.setShadowMode(ShadowMode.CastAndReceive);
        return park;
    }

    private void buildCourtyardGround(Node parent) {
        Node ground = new Node("OutdoorGround");
        float w = PARK_MAX_X - PARK_MIN_X + 1.2f;
        float d = PARK_MAX_Z - PARK_MIN_Z + 1.2f;
        float cx = (PARK_MIN_X + PARK_MAX_X) * 0.5f;
        float cz = (PARK_MIN_Z + PARK_MAX_Z) * 0.5f;

        // Solid concrete courtyard deck slab
        Box concreteSlab = new Box(w * 0.5f, 0.12f, d * 0.5f);
        concreteSlab.scaleTextureCoordinates(new Vector2f(w * 0.35f, d * 0.35f));
        Geometry slabGeo = new Geometry("OutdoorConcreteDeck", concreteSlab);
        slabGeo.setLocalTranslation(cx, -0.12f, cz);
        slabGeo.setMaterial(mats.outdoorConcrete);
        slabGeo.setShadowMode(ShadowMode.Receive);
        ground.attachChild(slabGeo);

        // Poured EPDM Safety Rubber Street-Workout Pad (X in [-12.2, +5.4], Z in [-23.2, -13.2])
        float padW = 17.6f;
        float padD = 10.0f;
        Box rubberPad = new Box(padW * 0.5f, 0.014f, padD * 0.5f);
        rubberPad.scaleTextureCoordinates(new Vector2f(padW * 0.34f, padD * 0.34f));
        Geometry padGeo = new Geometry("OutdoorSafetyRubberPad", rubberPad);
        padGeo.setLocalTranslation(-3.4f, 0.007f, -18.2f);
        padGeo.setMaterial(mats.outdoorParkRubber);
        padGeo.setShadowMode(ShadowMode.Receive);
        ground.attachChild(padGeo);

        // Raised concrete safety curbing border around EPDM pad
        addBox(ground, "CurbN", padW + 0.24f, 0.032f, 0.12f, -3.4f, 0.016f, -23.26f, mats.outdoorConcrete);
        addBox(ground, "CurbS_L", 7.4f, 0.032f, 0.12f, -8.5f, 0.016f, -13.14f, mats.outdoorConcrete);
        addBox(ground, "CurbS_R", 7.6f, 0.032f, 0.12f, 1.6f, 0.016f, -13.14f, mats.outdoorConcrete);
        addBox(ground, "CurbW", 0.12f, 0.032f, padD + 0.24f, -12.26f, 0.016f, -18.2f, mats.outdoorConcrete);
        addBox(ground, "CurbE", 0.12f, 0.032f, padD + 0.24f, 5.46f, 0.016f, -18.2f, mats.outdoorConcrete);

        // Functional Green Calisthenics Athletic Turf Strip on West side
        Box turfBox = new Box(2.2f, 0.012f, 3.0f);
        turfBox.scaleTextureCoordinates(new Vector2f(2.0f, 3.0f));
        Geometry turfGeo = new Geometry("OutdoorAthleticTurf", turfBox);
        turfGeo.setLocalTranslation(-9.8f, 0.016f, -17.0f);
        turfGeo.setMaterial(mats.outdoorTurf);
        turfGeo.setShadowMode(ShadowMode.Receive);
        ground.attachChild(turfGeo);

        ground.setShadowMode(ShadowMode.Receive);
        parent.attachChild(ground);
    }

    private void buildPerimeterAndAtmosphere(Node parent) {
        Node env = new Node("OutdoorPerimeter");
        float cx = (PARK_MIN_X + PARK_MAX_X) * 0.5f;
        float cz = (PARK_MIN_Z + PARK_MAX_Z) * 0.5f;
        float w = PARK_MAX_X - PARK_MIN_X;
        float d = PARK_MAX_Z - PARK_MIN_Z;

        // Modern dark-steel & warm-wood slat park perimeter fencing (North, West, East sides)
        buildParkFenceSegment(env, "FenceNorth", PARK_MIN_X, PARK_MIN_Z, PARK_MAX_X, PARK_MIN_Z);
        buildParkFenceSegment(env, "FenceWest", PARK_MIN_X, PARK_MIN_Z, PARK_MIN_X, PARK_MAX_Z);
        buildParkFenceSegment(env, "FenceEast", PARK_MAX_X, PARK_MIN_Z, PARK_MAX_X, PARK_MAX_Z);

        // Gym building exterior facade cladding on North wall (facing outdoor courtyard)
        addBox(env, "GymExtRoofTrim", 36.8f, 0.28f, 0.30f, 0f, 4.94f, -11.95f, mats.anodizedTrim);

        // Welcoming Street Workout Steel Entry Archway right outside main glass entrance doors!
        Node arch = new Node("StreetParkArch");
        arch.setLocalTranslation(-3.55f, 0f, -13.15f);
        addBox(arch, "ArchPostL", 0.14f, 3.05f, 0.14f, -1.65f, 1.525f, 0f, mats.powderCoatedBlack);
        addBox(arch, "ArchPostR", 0.14f, 3.05f, 0.14f, 1.65f, 1.525f, 0f, mats.powderCoatedBlack);
        addBox(arch, "ArchHeader", 3.55f, 0.48f, 0.16f, 0f, 2.98f, 0f, mats.powderCoatedBlack);
        addBox(arch, "ArchAccent", 3.45f, 0.04f, 0.18f, 0f, 2.72f, 0f, mats.accentAmber);
        // Signage readable from inside reception doors AND from courtyard (aspect-matched, 26mm clear of ArchAccent -> zero z-fighting!)
        Material parkSignMat = GymMaterialLibrary.signageFace(am,
                GymTextureGenerator.createZoneSignTexture("STREET WORKOUT PARK", "PULL-UPS  •  DIPS  •  CALISTHENICS",
                        new Color(230, 148, 48), 3.10f / 0.38f),
                new ColorRGBA(0.96f, 0.96f, 0.96f, 1f));
        Quad qFront = new Quad(3.10f, 0.38f);
        Geometry gFront = new Geometry("ArchSign_S", qFront);
        gFront.setLocalTranslation(-1.55f, 2.79f, 0.116f);
        gFront.setMaterial(parkSignMat);
        gFront.setShadowMode(ShadowMode.Off);
        arch.attachChild(gFront);

        Quad qBack = new Quad(3.10f, 0.38f);
        Geometry gBack = new Geometry("ArchSign_N", qBack);
        gBack.setLocalTranslation(1.55f, 2.79f, -0.116f);
        gBack.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.PI, Vector3f.UNIT_Y));
        gBack.setMaterial(parkSignMat);
        gBack.setShadowMode(ShadowMode.Off);
        arch.attachChild(gBack);
        env.attachChild(arch);

        // 4 Sleek Outdoor Street Floodlight Poles
        float[][] lampPos = {{-12.6f, -13.6f}, {5.6f, -13.6f}, {-12.6f, -23.4f}, {5.6f, -23.4f}};
        for (int i = 0; i < lampPos.length; i++) {
            Node pole = new Node("StreetLamp_" + i);
            pole.setLocalTranslation(lampPos[i][0], 0f, lampPos[i][1]);
            addCylinderY(pole, "PoleShaft", 0.055f, 4.4f, 0f, 2.2f, 0f, mats.powderCoatedBlack);
            addBox(pole, "PoleBase", 0.28f, 0.14f, 0.28f, 0f, 0.07f, 0f, mats.gunmetalSteel);
            addBox(pole, "LampHead", 0.44f, 0.09f, 0.24f, 0f, 4.42f, 0f, mats.powderCoatedBlack);
            Geometry glow = new Geometry("LampGlow", new Box(0.18f, 0.02f, 0.09f));
            glow.setLocalTranslation(0f, 4.37f, 0f);
            glow.setMaterial(mats.ledWarmAccent);
            glow.setShadowMode(ShadowMode.Off);
            pole.attachChild(glow);
            env.attachChild(pole);
        }

        // 4 Urban Courtyard Tree Planters along fence corners
        float[][] trees = {{-12.2f, -23.5f}, {-4.8f, -23.6f}, {2.4f, -23.6f}, {5.4f, -14.4f}};
        for (int i = 0; i < trees.length; i++) {
            env.attachChild(buildOutdoorTreePlanter("ParkTree_" + i, trees[i][0], trees[i][1]));
        }

        // Bright Sunlit Daylight Sky Backdrop strictly outside North exterior gym wall (Z <= -11.98)!
        // Fixes the outdoor sky wall from ever poking inside the indoor Strength Machines zone.
        Node sky = new Node("OutdoorSkyCyclorama");
        sky.setShadowMode(ShadowMode.Off);
        float skyH = 15.5f;
        float pad = 7.0f;
        float skyNorthZ = PARK_MIN_Z - pad;
        float skySouthZ = -11.98f; // Flush outside the North gym exterior wall!
        float skyDepth = skySouthZ - skyNorthZ;
        float skyCenterZ = (skyNorthZ + skySouthZ) * 0.5f;
        float skyWidth = w + pad * 2f;

        addSkyWall(sky, "SkyNorth", skyWidth, skyH, cx, skyH * 0.5f - 0.5f, skyNorthZ, 0f);
        addSkyWall(sky, "SkyWest", skyDepth, skyH, PARK_MIN_X - pad, skyH * 0.5f - 0.5f, skyCenterZ, FastMath.HALF_PI);
        addSkyWall(sky, "SkyEast", skyDepth, skyH, PARK_MAX_X + pad, skyH * 0.5f - 0.5f, skyCenterZ, -FastMath.HALF_PI);
        // Overhead bright daylight blue sky canopy matching top zenith of sky walls (linear RGB of sRGB 74,138,214)
        Quad skyTop = new Quad(skyWidth, skyDepth);
        Geometry topGeo = new Geometry("SkyCanopy", skyTop);
        topGeo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        topGeo.setLocalTranslation(cx - skyWidth * 0.5f, skyH - 0.6f, skyNorthZ);
        topGeo.setMaterial(GymMaterialLibrary.unshadedColor(am, new ColorRGBA(0.068f, 0.258f, 0.680f, 1f)));
        sky.attachChild(topGeo);
        env.attachChild(sky);

        parent.attachChild(env);
    }

    private void addSkyWall(Node parent, String name, float width, float height,
                            float x, float y, float z, float rotY) {
        Node holder = new Node(name);
        holder.setLocalTranslation(x, y, z);
        holder.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));
        Quad q = new Quad(width, height);
        Geometry g = new Geometry(name + "_Quad", q);
        g.setLocalTranslation(-width * 0.5f, -height * 0.5f, 0f);
        g.setMaterial(mats.outdoorSkyBackdrop);
        g.setShadowMode(ShadowMode.Off);
        holder.attachChild(g);
        parent.attachChild(holder);
    }

    private void buildParkFenceSegment(Node parent, String name, float x1, float z1, float x2, float z2) {
        float dx = x2 - x1;
        float dz = z2 - z1;
        float len = FastMath.sqrt(dx * dx + dz * dz);
        float cx = (x1 + x2) * 0.5f;
        float cz = (z1 + z2) * 0.5f;
        float angle = FastMath.atan2(dx, dz) - FastMath.HALF_PI;

        Node fence = new Node(name);
        fence.setLocalTranslation(cx, 0f, cz);
        fence.setLocalRotation(new Quaternion().fromAngleAxis(-angle, Vector3f.UNIT_Y));

        // Low concrete base curb + matte steel posts + horizontal warm wood & steel slats
        addBox(fence, "Curb", len, 0.36f, 0.22f, 0f, 0.18f, 0f, mats.outdoorConcrete);
        addBox(fence, "TopRail", len, 0.08f, 0.10f, 0f, 2.08f, 0f, mats.powderCoatedBlack);
        addBox(fence, "MidRail", len, 0.06f, 0.08f, 0f, 1.18f, 0f, mats.powderCoatedBlack);
        int posts = Math.max(3, Math.round(len / 2.2f));
        for (int i = 0; i <= posts; i++) {
            float px = -len * 0.5f + (len * i) / posts;
            addBox(fence, "Post_" + i, 0.09f, 2.10f, 0.09f, px, 1.05f, 0f, mats.powderCoatedBlack);
        }
        // Horizontal architectural cedar slats across upper fence
        for (int s = 0; s < 5; s++) {
            float sy = 0.56f + s * 0.32f;
            addBox(fence, "Slat_" + s, len - 0.10f, 0.16f, 0.04f, 0f, sy, 0f, mats.outdoorParkWood);
        }
        parent.attachChild(fence);
    }

    private Node buildOutdoorTreePlanter(String name, float x, float z) {
        Node tree = new Node(name);
        tree.setLocalTranslation(x, 0f, z);
        addBox(tree, "PlanterBox", 0.92f, 0.54f, 0.92f, 0f, 0.27f, 0f, mats.concreteWall);
        addBox(tree, "PlanterRim", 0.98f, 0.06f, 0.98f, 0f, 0.56f, 0f, mats.anodizedTrim);
        addBox(tree, "PlanterSoil", 0.84f, 0.04f, 0.84f, 0f, 0.54f, 0f, mats.rubberGrip);

        // Textured natural bark trunk + angled primary branches
        addCylinderY(tree, "Trunk", 0.088f, 1.48f, 0f, 1.24f, 0f, mats.treeBark);
        float[][] branches = {{0.22f, 1.72f, 0.14f, 0.48f, 0.45f}, {-0.20f, 1.76f, -0.12f, -0.45f, -0.42f}, {0.06f, 1.82f, -0.20f, -0.52f, 0.18f}};
        for (int b = 0; b < branches.length; b++) {
            Geometry br = new Geometry("Branch_" + b, new Cylinder(6, 10, 0.036f, 0.62f, true));
            br.setLocalTranslation(branches[b][0], branches[b][1], branches[b][2]);
            br.setLocalRotation(new Quaternion().fromAngles(FastMath.HALF_PI + branches[b][3], branches[b][4], 0f));
            br.setMaterial(mats.treeBark);
            tree.attachChild(br);
        }

        // Layered multi-cluster sculpted foliage canopy with organic leaf texture & normal map
        float[][] clusters = {
                { 0.00f, 2.38f,  0.00f, 0.56f, 1.05f, 0.88f, 1.02f},
                { 0.36f, 2.12f,  0.24f, 0.44f, 1.08f, 0.84f, 0.96f},
                {-0.38f, 2.16f, -0.18f, 0.46f, 1.02f, 0.86f, 1.06f},
                { 0.18f, 2.02f, -0.34f, 0.42f, 0.98f, 0.82f, 1.04f},
                {-0.22f, 2.04f,  0.34f, 0.40f, 1.06f, 0.82f, 0.96f},
                { 0.04f, 2.66f, -0.06f, 0.38f, 1.10f, 0.80f, 1.04f},
                {-0.16f, 2.32f,  0.18f, 0.36f, 0.95f, 0.86f, 1.00f}
        };
        for (int i = 0; i < clusters.length; i++) {
            float[] c = clusters[i];
            Sphere sp = new Sphere(14, 18, c[3]);
            sp.scaleTextureCoordinates(new Vector2f(2.5f, 2.5f));
            Geometry leaf = new Geometry("Crown_" + i, sp);
            leaf.setLocalTranslation(c[0], c[1], c[2]);
            leaf.setLocalScale(c[4], c[5], c[6]);
            leaf.setMaterial(mats.plantFoliage);
            tree.attachChild(leaf);
        }
        return tree;
    }

    // =========================================================================
    // 1. OUTDOOR MULTI-GRIP STREET PULL-UP RIG
    // =========================================================================
    private Node buildPullUpRig(String name, float x, float z) {
        Node rig = new Node(name);
        rig.setLocalTranslation(x, 0f, z);

        float postH = 2.42f;
        float halfSpan = 0.72f;
        for (float side : new float[]{-1f, 1f}) {
            float px = side * halfSpan;
            // Heavy bolted steel base plate + 4 anchor bolts
            addBox(rig, "Flange_" + side, 0.24f, 0.03f, 0.24f, px, 0.025f, 0f, mats.gunmetalSteel);
            addBox(rig, "Post_" + side, 0.095f, postH, 0.095f, px, postH * 0.5f, 0f, mats.powderCoatedBlack);
            addBox(rig, "PostStripe_" + side, 0.025f, 1.20f, 0.10f, px + side * 0.048f, 1.20f, 0f, mats.accentAmber);
            // Side stabilizer strut brace
            Geometry brace = new Geometry("Brace_" + side, new Box(0.035f, 0.36f, 0.035f));
            brace.setLocalTranslation(px - side * 0.14f, postH - 0.34f, 0f);
            brace.setLocalRotation(new Quaternion().fromAngleAxis(side * 0.78f, Vector3f.UNIT_Z));
            brace.setMaterial(mats.gunmetalSteel);
            rig.attachChild(brace);
        }

        // Main galvanized knurled pull-up crossbar at exact PULLUP_BAR_HEIGHT (2.26m)
        addCylinderX(rig, "MainPullUpBar", 0.020f, halfSpan * 2f, 0f, PULLUP_BAR_HEIGHT, 0f, mats.knurledSteel);
        // Rubberized grip collars on left & right hand zones
        addCylinderX(rig, "GripL", 0.023f, 0.26f, -0.34f, PULLUP_BAR_HEIGHT, 0f, mats.rubberGrip);
        addCylinderX(rig, "GripR", 0.023f, 0.26f, 0.34f, PULLUP_BAR_HEIGHT, 0f, mats.rubberGrip);
        // Top structural stabilizer header bar
        addBox(rig, "TopHeader", halfSpan * 2f + 0.12f, 0.07f, 0.07f, 0f, postH - 0.02f, 0f, mats.accentCrimson);

        return rig;
    }

    // =========================================================================
    // 2. OUTDOOR PARALLEL DIP BARS
    // =========================================================================
    private Node buildParallelDipBars(String name, float x, float z) {
        Node dip = new Node(name);
        dip.setLocalTranslation(x, 0f, z);

        float barLen = 1.65f;
        float halfLen = barLen * 0.5f;
        float h = DIP_BAR_HEIGHT;

        for (float side : new float[]{-1f, 1f}) {
            float bx = side * DIP_BAR_HALF_GAP;
            // Heavy bolted floor plate + front/rear vertical stanchions
            addBox(dip, "FootF_" + side, 0.20f, 0.03f, 0.24f, bx, 0.025f, halfLen - 0.10f, mats.gunmetalSteel);
            addBox(dip, "FootB_" + side, 0.20f, 0.03f, 0.24f, bx, 0.025f, -halfLen + 0.10f, mats.gunmetalSteel);
            addCylinderY(dip, "PostF_" + side, 0.028f, h, bx, h * 0.5f, halfLen - 0.10f, mats.powderCoatedBlack);
            addCylinderY(dip, "PostB_" + side, 0.028f, h, bx, h * 0.5f, -halfLen + 0.10f, mats.powderCoatedBlack);
            // Horizontal parallel dip rail along Z with knurled/rubberized center grip sleeve
            addCylinderZ(dip, "DipRail_" + side, 0.024f, barLen, bx, h, 0f, mats.outdoorGalvanizedSteel);
            addCylinderZ(dip, "DipGrip_" + side, 0.027f, 0.68f, bx, h, 0f, mats.rubberGrip);
            // Curved elbow end-caps
            addCylinderY(dip, "CapF_" + side, 0.028f, 0.05f, bx, h, halfLen - 0.10f, mats.accentAmber);
            addCylinderY(dip, "CapB_" + side, 0.028f, 0.05f, bx, h, -halfLen + 0.10f, mats.accentAmber);
        }

        // Low floor cross-ties keeping parallel bars rock-rigid
        addBox(dip, "FloorTieF", DIP_BAR_HALF_GAP * 2f + 0.08f, 0.04f, 0.06f, 0f, 0.035f, halfLen - 0.10f, mats.powderCoatedBlack);
        addBox(dip, "FloorTieB", DIP_BAR_HALF_GAP * 2f + 0.08f, 0.04f, 0.06f, 0f, 0.035f, -halfLen + 0.10f, mats.powderCoatedBlack);

        return dip;
    }

    // =========================================================================
    // 3. PUSH-UP STATION (OUTDOOR EXERCISE MAT + STEEL PARALLETTES)
    // =========================================================================
    private Node buildPushUpStation(String name, float x, float z) {
        Node st = new Node(name);
        st.setLocalTranslation(x, 0f, z);

        // Thick non-slip outdoor calisthenics mat
        addBox(st, "PushUpMat", 0.96f, 0.026f, 2.05f, 0f, 0.022f, 0f, mats.yogaMatCharcoal);
        addBox(st, "MatStripe", 0.98f, 0.012f, 0.08f, 0f, 0.030f, 0.88f, mats.accentAmber);

        // Twin low tubular steel push-up parallettes placed shoulder-width apart near front of mat
        for (float side : new float[]{-1f, 1f}) {
            float px = side * 0.28f;
            float pz = 0.50f;
            addBox(st, "ParFootF_" + side, 0.18f, 0.025f, 0.035f, px, 0.042f, pz + 0.16f, mats.powderCoatedBlack);
            addBox(st, "ParFootB_" + side, 0.18f, 0.025f, 0.035f, px, 0.042f, pz - 0.16f, mats.powderCoatedBlack);
            addCylinderY(st, "ParPostF_" + side, 0.016f, 0.11f, px, 0.095f, pz + 0.14f, mats.powderCoatedBlack);
            addCylinderY(st, "ParPostB_" + side, 0.016f, 0.11f, px, 0.095f, pz - 0.14f, mats.powderCoatedBlack);
            addCylinderZ(st, "ParHandle_" + side, 0.020f, 0.32f, px, 0.148f, pz, mats.rubberGrip);
        }
        return st;
    }

    // =========================================================================
    // 4. FOREARM PLANK & CORE MAT STATION
    // =========================================================================
    private Node buildPlankStation(String name, float x, float z) {
        Node st = new Node(name);
        st.setLocalTranslation(x, 0f, z);

        addBox(st, "PlankMat", 0.96f, 0.028f, 2.05f, 0f, 0.023f, 0f, mats.yogaMatTeal);
        addBox(st, "ElbowPad", 0.72f, 0.018f, 0.36f, 0f, 0.042f, 0.52f, mats.rubberGrip);
        addBox(st, "MatBorder", 0.98f, 0.012f, 0.08f, 0f, 0.032f, 0.88f, mats.accentCrimson);
        return st;
    }

    // =========================================================================
    // 5. BODYWEIGHT SQUAT FUNCTIONAL TURF PAD + PLYO BOX
    // =========================================================================
    private Node buildBodyweightSquatPad(String name, float x, float z) {
        Node pad = new Node(name);
        pad.setLocalTranslation(x, 0f, z);

        // Crisp foot-stance target strips on athletic turf
        addBox(pad, "StanceLineL", 0.14f, 0.008f, 0.34f, -0.22f, 0.030f, 0f, mats.towelWhite);
        addBox(pad, "StanceLineR", 0.14f, 0.008f, 0.34f, 0.22f, 0.030f, 0f, mats.towelWhite);

        // Wooden calisthenics plyo box resting neatly at rear of turf zone
        Node plyo = new Node("OutdoorPlyoBox");
        plyo.setLocalTranslation(0f, 0f, -1.55f);
        addBox(plyo, "PlyoBody", 0.62f, 0.52f, 0.56f, 0f, 0.28f, 0f, mats.oakPlatformWood);
        addBox(plyo, "PlyoTopMat", 0.58f, 0.02f, 0.52f, 0f, 0.545f, 0f, mats.rubberGrip);
        pad.attachChild(plyo);

        return pad;
    }

    // =========================================================================
    // 6. OUTDOOR SLATTED CEDAR & STEEL PARK BENCH
    // =========================================================================
    private Node buildOutdoorParkBench(String name, float x, float z, float rotY) {
        Node bench = new Node(name);
        bench.setLocalTranslation(x, 0f, z);
        bench.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // 3 slatted cedar seat planks + 2 backrest planks on welded dark-steel brackets
        for (float sz : new float[]{-0.14f, 0f, 0.14f}) {
            addBox(bench, "SeatPlank_" + sz, 1.85f, 0.042f, 0.11f, 0f, 0.46f, sz, mats.outdoorParkWood);
        }
        addBox(bench, "BackPlank1", 1.85f, 0.12f, 0.04f, 0f, 0.72f, -0.24f, mats.outdoorParkWood);
        addBox(bench, "BackPlank2", 1.85f, 0.12f, 0.04f, 0f, 0.88f, -0.28f, mats.outdoorParkWood);

        for (float lx : new float[]{-0.72f, 0.72f}) {
            addBox(bench, "LegF_" + lx, 0.06f, 0.46f, 0.06f, lx, 0.23f, 0.18f, mats.powderCoatedBlack);
            addBox(bench, "LegB_" + lx, 0.06f, 0.94f, 0.06f, lx, 0.47f, -0.24f, mats.powderCoatedBlack);
            addBox(bench, "SeatSupport_" + lx, 0.06f, 0.05f, 0.46f, lx, 0.42f, -0.02f, mats.powderCoatedBlack);
        }
        return bench;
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

    private void addCylinderZ(Node parent, String name, float radius, float length,
                              float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Cylinder(8, 20, radius, length, true));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }
}
