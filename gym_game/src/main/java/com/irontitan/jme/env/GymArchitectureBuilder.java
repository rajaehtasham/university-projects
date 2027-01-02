package com.irontitan.jme.env;

import com.irontitan.jme.GymPosterSystem;
import com.irontitan.jme.GymTextureGenerator;
import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.IronTitan3DApp;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Texture2D;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the complete architectural shell of the commercial gym:
 * - Multi-zone PBR flooring with metal transition trims (heavy rubber, polished stone reception,
 *   slate ceramic locker room, oak lounge, cardio & combat rubber).
 * - Full-height 4.80m varied interior walls (concrete, matte slate, vertical walnut acoustic slats,
 *   baseboard skirting, pilasters, glazed clerestory windows, double-glass main entrance doors,
 *   electrical fixtures, zone signage plaques, and preserved bodybuilding legend posters).
 * - Complete enclosed commercial ceiling with I-beams, acoustic panels, linear LEDs, spotlights,
 *   galvanized HVAC spiral ducts, air diffusers, and animated ceiling circulation fans.
 */
public final class GymArchitectureBuilder {

    public static final float WALL_HEIGHT = 4.80f;
    public static final float CEILING_Y = 4.80f;

    private final AssetManager am;
    private final GymMaterialLibrary mats;
    private final List<Node> ceilingFanRotors = new ArrayList<>();
    private Node entranceDoorLeftPivot;
    private Node entranceDoorRightPivot;
    private Node entranceDoorDynamicNode;

    public GymArchitectureBuilder(AssetManager am, GymMaterialLibrary mats) {
        this.am = am;
        this.mats = mats;
    }

    public List<Node> getCeilingFanRotors() {
        return ceilingFanRotors;
    }

    public Node getEntranceDoorDynamicNode() {
        return entranceDoorDynamicNode;
    }

    public void setEntranceDoorOpenAmount(float open01) {
        float t = FastMath.clamp(open01, 0f, 1f);
        float angle = t * 1.32f; // ~75 degrees inward swing
        if (entranceDoorLeftPivot != null) {
            entranceDoorLeftPivot.setLocalRotation(new Quaternion().fromAngleAxis(-angle, Vector3f.UNIT_Y));
        }
        if (entranceDoorRightPivot != null) {
            entranceDoorRightPivot.setLocalRotation(new Quaternion().fromAngleAxis(angle, Vector3f.UNIT_Y));
        }
    }

    public Node buildArchitecture() {
        Node arch = new Node("GymArchitecture");
        arch.attachChild(buildZoneFlooring());
        arch.attachChild(buildFullHeightWalls());
        arch.attachChild(buildSignageAndPosters());
        arch.attachChild(buildCompleteCeilingAndHvac());
        return arch;
    }

    /**
     * Multi-zone commercial flooring with crisp elevation matching (zero z-fighting)
     * and brushed brass/aluminum architectural floor transition strips.
     */
    private Node buildZoneFlooring() {
        Node floors = new Node("GymZoneFlooring");

        // 1. Free Weights Heavy-Duty Rubber Zone (NW)
        addFloorPad(floors, "Floor_FreeWeights", -17.95f, -11.55f, -4.65f, -0.80f, 0.008f, mats.rubberFloorHeavy, 0.34f);

        // 2. Premium Reception Polished Stone Area (North-Center: X in [-4.65, +3.65], Z in [-11.55, -7.35])
        addFloorPad(floors, "Floor_ReceptionStone", -4.65f, -11.55f, 3.65f, -7.35f, 0.012f, mats.receptionStoneFloor, 0.42f);
        addTransitionStrip(floors, "Trim_ReceptionSouth", -4.65f, -7.35f, 3.65f, -7.35f, mats.brushedBrassTrim);
        addTransitionStrip(floors, "Trim_ReceptionWest", -4.65f, -11.55f, -4.65f, -7.35f, mats.brushedBrassTrim);
        addTransitionStrip(floors, "Trim_ReceptionEast", 3.65f, -11.55f, 3.65f, -7.35f, mats.brushedBrassTrim);

        // 3. Strength Machines & Heavy Lifting Rubber Floor (NE)
        addFloorPad(floors, "Floor_StrengthMachines", 3.65f, -11.55f, 17.95f, -0.80f, 0.008f, mats.rubberFloorMain, 0.34f);
        addFloorPad(floors, "Floor_CenterNorthAisle", -4.65f, -7.35f, 3.65f, -0.80f, 0.008f, mats.rubberFloorMain, 0.34f);

        // 4. Cardio & General Fitness Area (SW)
        addFloorPad(floors, "Floor_Cardio", -17.95f, -0.20f, -5.20f, 11.55f, 0.008f, mats.cardioFloor, 0.38f);
        addTransitionStrip(floors, "Trim_CardioNorth", -17.95f, -0.20f, -5.20f, -0.20f, mats.anodizedTrim);

        // 5. Recovery Lounge Warm Oak Wood Floor (Center-South: X in [-5.20, +5.40], Z in [-0.20, +6.60])
        addFloorPad(floors, "Floor_RecoveryWood", -5.20f, -0.20f, 5.40f, 6.60f, 0.010f, mats.woodLoungeFloor, 0.40f);
        addTransitionStrip(floors, "Trim_LoungeWest", -5.20f, -0.20f, -5.20f, 6.60f, mats.brushedBrassTrim);
        addTransitionStrip(floors, "Trim_LoungeEast", 5.40f, -0.20f, 5.40f, 6.60f, mats.brushedBrassTrim);

        // 6. Dedicated Locker Room Moisture-Resistant Slate Ceramic Tile (South-Center: X in [-4.60, +5.20], Z in [+6.60, +11.55])
        addFloorPad(floors, "Floor_LockerTile", -4.60f, 6.60f, 5.20f, 11.55f, 0.012f, mats.lockerTileFloor, 0.48f);
        addTransitionStrip(floors, "Trim_LockerEntry", -4.60f, 6.60f, 5.20f, 6.60f, mats.brushedSteel);

        // 7. Boxing & Combat Zone High-Grip Rubber Mat (SE)
        addFloorPad(floors, "Floor_Combat", 5.40f, -0.20f, 17.95f, 11.55f, 0.008f, mats.combatRubberFloor, 0.34f);
        addTransitionStrip(floors, "Trim_CombatNorth", 5.40f, -0.20f, 17.95f, -0.20f, mats.anodizedTrim);

        // Subtle central cross-aisle runner connecting East-West circulation at Z in [-0.80, -0.20]
        addFloorPad(floors, "Floor_MainCorridor", -17.95f, -0.80f, 17.95f, -0.20f, 0.009f, mats.rubberFloorHeavy, 0.36f);

        floors.setShadowMode(ShadowMode.Receive);
        return floors;
    }

    private void addFloorPad(Node parent, String name, float minX, float minZ, float maxX, float maxZ,
                             float topY, Material mat, float uvScale) {
        float w = maxX - minX;
        float d = maxZ - minZ;
        float thickness = 0.016f;
        Box box = new Box(w * 0.5f, thickness * 0.5f, d * 0.5f);
        box.scaleTextureCoordinates(new Vector2f(w * uvScale, d * uvScale));
        Geometry geo = new Geometry(name, box);
        geo.setLocalTranslation((minX + maxX) * 0.5f, topY - thickness * 0.5f, (minZ + maxZ) * 0.5f);
        geo.setMaterial(mat);
        geo.setShadowMode(ShadowMode.Receive);
        parent.attachChild(geo);
    }

    private void addTransitionStrip(Node parent, String name, float x1, float z1, float x2, float z2, Material mat) {
        float dx = x2 - x1;
        float dz = z2 - z1;
        float len = FastMath.sqrt(dx * dx + dz * dz);
        boolean alongX = Math.abs(dx) >= Math.abs(dz);
        float w = alongX ? len : 0.06f;
        float d = alongX ? 0.06f : len;
        Geometry geo = new Geometry(name, new Box(w * 0.5f, 0.008f, d * 0.5f));
        geo.setLocalTranslation((x1 + x2) * 0.5f, 0.010f, (z1 + z2) * 0.5f);
        geo.setMaterial(mat);
        geo.setShadowMode(ShadowMode.Receive);
        parent.attachChild(geo);
    }

    /**
     * Full-height 4.80m commercial gym perimeter walls with varied finishes, pilasters,
     * high glazed clerestory windows, double-glass main entrance, branding, and legend posters.
     */
    private Node buildFullHeightWalls() {
        Node walls = new Node("GymInteriorWalls");
        float halfW = IronTitan3DApp.GYM_WIDTH * 0.5f;   // 18.0
        float halfD = IronTitan3DApp.GYM_DEPTH * 0.5f;   // 11.6
        float wallThick = 0.36f;

        // 4 full-height perimeter shells (0 -> 4.80m) with architectural material variation per elevation
        // North wall split cleanly around the double-glass entrance doorway (X in [-4.75, -2.35], Y in [0, 2.45])
        // so players & NPCs can see and walk straight outside to the Outdoor Street Workout Courtyard!
        float northLeftMin = -halfW - wallThick;
        float northLeftMax = -4.75f;
        float northRightMin = -2.35f;
        float northRightMax = halfW + wallThick;
        addPerimeterWall(walls, "NorthWall_Left", northLeftMax - northLeftMin, wallThick,
                (northLeftMin + northLeftMax) * 0.5f, -halfD - wallThick * 0.5f, mats.concreteWall, mats.matteSlateWall, true);
        addPerimeterWall(walls, "NorthWall_Right", northRightMax - northRightMin, wallThick,
                (northRightMin + northRightMax) * 0.5f, -halfD - wallThick * 0.5f, mats.concreteWall, mats.matteSlateWall, true);
        // Header bulkhead above entrance transom (Y = 3.10 .. 4.80)
        addTexturedBox(walls, "NorthWall_DoorHeader", 2.42f, WALL_HEIGHT - 3.10f, wallThick,
                -3.55f, 3.10f + (WALL_HEIGHT - 3.10f) * 0.5f, -halfD - wallThick * 0.5f, mats.matteSlateWall, 1.2f, 1.0f);
        // South wall: matte dark wall base + concrete upper
        addPerimeterWall(walls, "SouthWall", IronTitan3DApp.GYM_WIDTH + wallThick * 2f, wallThick,
                0f, halfD + wallThick * 0.5f, mats.matteDarkWall, mats.concreteWall, true);
        // West wall: architectural concrete + upper clerestory glazed windows
        addPerimeterWall(walls, "WestWall", wallThick, IronTitan3DApp.GYM_DEPTH,
                -halfW - wallThick * 0.5f, 0f, mats.concreteWall, mats.matteDarkWall, false);
        // East wall: matte slate + upper clerestory glazed windows
        addPerimeterWall(walls, "EastWall", wallThick, IronTitan3DApp.GYM_DEPTH,
                halfW + wallThick * 0.5f, 0f, mats.matteDarkWall, mats.concreteWall, false);

        // Acoustic vertical walnut wood slat accent panels behind Reception (kept right of glass entrance X >= -2.35!)
        addWallFeaturePanel(walls, "ReceptionWoodSlatWall", 5.95f, 4.45f, 0.05f,
                0.625f, 2.35f, -halfD + 0.025f, 0f, mats.woodSlatWall, 2.4f, 1.5f);
        addWallFeaturePanel(walls, "RecoveryWoodAccent_S", 4.0f, 4.45f, 0.04f,
                -7.2f, 2.35f, halfD - 0.025f, FastMath.PI, mats.woodSlatWall, 1.6f, 1.5f);

        // Main Double-Glass Commercial Entrance Door Assembly on North Wall (West side of reception feature)
        buildMainEntranceDoors(walls, -3.55f, -halfD + 0.04f);

        // Structural Concrete/Steel Pilasters (columns) spaced clear of mirrors, posters, and locker back wall
        float[] northPilasters = {-17.8f, -12.0f, -5.2f, 4.2f, 11.8f, 17.8f};
        for (float px : northPilasters) {
            addPilaster(walls, "Pilaster_N_" + px, px, -halfD + 0.14f, 0.36f, 0.28f, true);
        }
        float[] southPilasters = {-17.8f, -13.2f, -5.0f, 5.4f, 12.0f, 17.8f};
        for (float px : southPilasters) {
            addPilaster(walls, "Pilaster_S_" + px, px, halfD - 0.14f, 0.36f, 0.28f, false);
        }
        float[] westEastPilasters = {-4.6f, 0.8f, 5.8f};
        for (float pz : westEastPilasters) {
            addPilaster(walls, "Pilaster_W_" + pz, -halfW + 0.14f, pz, 0.28f, 0.36f, false);
            addPilaster(walls, "Pilaster_E_" + pz, halfW - 0.14f, pz, 0.28f, 0.36f, false);
        }

        // High Architectural Clerestory Glazed Windows along West & East upper walls (y = 3.25 .. 4.45)
        for (float wz : new float[]{-8.6f, -3.0f, 3.0f, 8.6f}) {
            buildClerestoryWindow(walls, "Window_W_" + wz, -halfW + 0.04f, 3.85f, wz, 4.6f, 1.05f, FastMath.HALF_PI);
            buildClerestoryWindow(walls, "Window_E_" + wz, halfW - 0.04f, 3.85f, wz, 4.6f, 1.05f, -FastMath.HALF_PI);
        }

        // Architectural wall electrical outlets, switch plates & safety extinguisher cabinets
        addElectricalFixtures(walls, halfW, halfD);

        walls.setShadowMode(ShadowMode.Receive);
        return walls;
    }

    /**
     * Dedicated unbatched node for all gym signage plaques, motivational murals, and
     * bodybuilding legend posters so GeometryBatchFactory never overrides ShadowMode.Off
     * or introduces float-baking precision drift on planar text faces.
     */
    private Node buildSignageAndPosters() {
        Node signage = new Node("GymSignageAndPosters");
        float halfW = IronTitan3DApp.GYM_WIDTH * 0.5f;
        float halfD = IronTitan3DApp.GYM_DEPTH * 0.5f;

        // Main Reception Wall Branding Sign ("IRON TITAN FITNESS") cleanly proud of wood slat wall
        addFramedSign(signage, "ReceptionBrandingSign",
                GymTextureGenerator.createLogoMuralTexture(),
                5.4f, 1.35f, 0.55f, 3.05f, -halfD + 0.088f, 0f, mats.brushedBrassTrim);

        // Aspect-matched architectural zone wayfinding plaques high on walls (clear of pilasters & wood accents!)
        addFramedSign(signage, "Sign_FreeWeights",
                GymTextureGenerator.createZoneSignTexture("FREE WEIGHTS", "DUMBBELLS  •  BENCHES  •  RACKS",
                        new Color(218, 132, 52), 3.6f / 0.72f),
                3.6f, 0.72f, -8.6f, 3.85f, -halfD + 0.068f, 0f, mats.anodizedTrim);
        addFramedSign(signage, "Sign_StrengthMachines",
                GymTextureGenerator.createZoneSignTexture("STRENGTH MACHINES", "SELECTORIZED  •  CABLES  •  PLATE-LOADED",
                        new Color(84, 152, 212), 3.8f / 0.72f),
                3.8f, 0.72f, 8.0f, 3.85f, -halfD + 0.068f, 0f, mats.anodizedTrim);
        // Shifted cleanly west of RecoveryWoodAccent_S (X >= -9.2) and clear of Pilaster_S_-13.2
        addFramedSign(signage, "Sign_Cardio",
                GymTextureGenerator.createZoneSignTexture("CARDIO & ENDURANCE", "TREADMILLS  •  CYCLES  •  ROWERS",
                        new Color(68, 174, 186), 3.45f / 0.72f),
                3.45f, 0.72f, -11.15f, 3.85f, halfD - 0.068f, FastMath.PI, mats.anodizedTrim);
        addFramedSign(signage, "Sign_Combat",
                GymTextureGenerator.createZoneSignTexture("COMBAT ARENA", "HEAVY BAGS  •  SPARRING RING",
                        new Color(204, 68, 56), 3.6f / 0.72f),
                3.6f, 0.72f, 8.7f, 3.85f, halfD - 0.068f, FastMath.PI, mats.anodizedTrim);

        // High-contrast 4:1 motivational typography murals on East/West bays (centered cleanly between Z=0.8 & Z=5.8 pilasters!)
        addFramedSign(signage, "Quote_Discipline",
                GymTextureGenerator.createQuoteMuralTexture("DISCIPLINE BEATS MOTIVATION", new Color(36, 26, 20), new Color(214, 132, 54)),
                4.20f, 1.05f, -halfW + 0.068f, 2.15f, 3.30f, FastMath.HALF_PI, mats.anodizedTrim);
        addFramedSign(signage, "Quote_BeStronger",
                GymTextureGenerator.createQuoteMuralTexture("BE STRONGER THAN YOUR EXCUSES", new Color(46, 20, 22), new Color(206, 68, 58)),
                4.20f, 1.05f, halfW - 0.068f, 2.15f, 3.30f, -FastMath.HALF_PI, mats.anodizedTrim);

        // Preserve all 8 Bodybuilding Legend Framed Posters cleanly across the gym walls!
        signage.attachChild(GymPosterSystem.buildAllLegendPosters(am, mats.anodizedTrim));

        signage.setShadowMode(ShadowMode.Receive);
        return signage;
    }

    private void addPerimeterWall(Node parent, String name, float w, float d, float x, float z,
                                  Material lowerMat, Material upperMat, boolean alongX) {
        float length = alongX ? w : d;
        float skirtH = 0.14f;
        float lowerH = 1.24f;
        float railH = 0.06f;
        float upperH = WALL_HEIGHT - (skirtH + lowerH + railH);

        // Dark rubberized architectural baseboard skirting
        addTexturedBox(parent, name + "_Skirt", w + 0.03f, skirtH, d + 0.03f,
                x, skirtH * 0.5f, z, mats.anodizedTrim, 1f, 1f);
        // Lower wainscoting wall
        addTexturedBox(parent, name + "_Lower", w, lowerH, d,
                x, skirtH + lowerH * 0.5f, z, lowerMat, length * 0.22f, lowerH * 0.28f);
        // Brushed metal architectural dado trim rail
        addTexturedBox(parent, name + "_Rail", w + 0.04f, railH, d + 0.04f,
                x, skirtH + lowerH + railH * 0.5f, z, mats.brushedBrassTrim, 1f, 1f);
        // Upper architectural wall reaching seamlessly to ceiling (4.80m)
        addTexturedBox(parent, name + "_Upper", w, upperH, d,
                x, skirtH + lowerH + railH + upperH * 0.5f, z, upperMat, length * 0.22f, upperH * 0.28f);
        // Ceiling cornice cove trim
        addTexturedBox(parent, name + "_Cornice", w + 0.06f, 0.12f, d + 0.06f,
                x, WALL_HEIGHT - 0.06f, z, mats.anodizedTrim, 1f, 1f);
    }

    private void addWallFeaturePanel(Node parent, String name, float w, float h, float d,
                                     float x, float y, float z, float rotY,
                                     Material mat, float uvX, float uvY) {
        Node holder = new Node(name);
        holder.setLocalTranslation(x, y, z);
        holder.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));
        Box box = new Box(w * 0.5f, h * 0.5f, d * 0.5f);
        box.scaleTextureCoordinates(new Vector2f(uvX, uvY));
        Geometry geo = new Geometry(name + "_Geo", box);
        geo.setMaterial(mat);
        geo.setShadowMode(ShadowMode.Receive);
        holder.attachChild(geo);
        // Subtle metal frame edges
        addBox(holder, name + "_EdgeL", 0.05f, h, d + 0.02f, -w * 0.5f, 0f, 0f, mats.anodizedTrim);
        addBox(holder, name + "_EdgeR", 0.05f, h, d + 0.02f, w * 0.5f, 0f, 0f, mats.anodizedTrim);
        parent.attachChild(holder);
    }

    private void buildMainEntranceDoors(Node parent, float x, float z) {
        Node door = new Node("MainEntranceDoors");
        door.setLocalTranslation(x, 0f, z);

        // Aluminum architectural double-door frame + transom window
        float totalW = 2.40f;
        float doorH = 2.45f;
        float transomH = 0.65f;
        addBox(door, "FrameL", 0.09f, doorH + transomH, 0.14f, -totalW * 0.5f, (doorH + transomH) * 0.5f, 0f, mats.anodizedTrim);
        addBox(door, "FrameR", 0.09f, doorH + transomH, 0.14f, totalW * 0.5f, (doorH + transomH) * 0.5f, 0f, mats.anodizedTrim);
        addBox(door, "HeaderBar", totalW + 0.18f, 0.10f, 0.16f, 0f, doorH, 0f, mats.anodizedTrim);
        addBox(door, "TopBar", totalW + 0.18f, 0.10f, 0.16f, 0f, doorH + transomH, 0f, mats.anodizedTrim);

        // Clear glazed transom glass above swinging double-glass entrance doors (leaves lower doorway 100% open!)
        Geometry transomGlass = new Geometry("DoorTransomGlass", new Box((totalW - 0.14f) * 0.5f, (transomH - 0.10f) * 0.5f, 0.014f));
        transomGlass.setLocalTranslation(0f, doorH + transomH * 0.5f, 0f);
        transomGlass.setMaterial(mats.clearGlass);
        transomGlass.setQueueBucket(Bucket.Transparent);
        transomGlass.setShadowMode(ShadowMode.Off);
        door.attachChild(transomGlass);

        // Dynamic swinging double-glass door leaves (kept unbatched for smooth NPC entrance/exit animation!)
        Node dynamicLeaves = new Node("DynamicEntranceDoorLeaves");
        dynamicLeaves.setLocalTranslation(x, 0f, z);
        float leafW = (totalW - 0.16f) * 0.5f;

        entranceDoorLeftPivot = new Node("EntranceDoorLeftPivot");
        entranceDoorLeftPivot.setLocalTranslation(-totalW * 0.5f + 0.05f, 0f, 0.02f);
        buildEntranceDoorLeaf(entranceDoorLeftPivot, "Left", leafW, doorH - 0.08f, true);
        dynamicLeaves.attachChild(entranceDoorLeftPivot);

        entranceDoorRightPivot = new Node("EntranceDoorRightPivot");
        entranceDoorRightPivot.setLocalTranslation(totalW * 0.5f - 0.05f, 0f, 0.02f);
        buildEntranceDoorLeaf(entranceDoorRightPivot, "Right", leafW, doorH - 0.08f, false);
        dynamicLeaves.attachChild(entranceDoorRightPivot);

        this.entranceDoorDynamicNode = dynamicLeaves;

        // Heavy-duty black entrance welcome floor mat right inside doors
        addBox(door, "EntranceMat", 2.25f, 0.016f, 1.05f, 0f, 0.018f, 0.62f, mats.rubberGrip);
        parent.attachChild(door);
    }

    private void buildEntranceDoorLeaf(Node pivot, String side, float leafW, float leafH, boolean isLeft) {
        float dir = isLeft ? 1f : -1f;
        float midX = dir * (leafW * 0.5f);
        // Slim anodized aluminum perimeter stile + rail around transparent glass pane
        addBox(pivot, "DoorRailTop_" + side, leafW, 0.06f, 0.04f, midX, leafH - 0.03f, 0f, mats.anodizedTrim);
        addBox(pivot, "DoorRailBot_" + side, leafW, 0.12f, 0.04f, midX, 0.06f, 0f, mats.anodizedTrim);
        addBox(pivot, "DoorStileIn_" + side, 0.05f, leafH, 0.04f, dir * (leafW - 0.025f), leafH * 0.5f, 0f, mats.anodizedTrim);
        Geometry pane = new Geometry("DoorGlass_" + side, new Box(leafW * 0.46f, (leafH - 0.18f) * 0.5f, 0.012f));
        pane.setLocalTranslation(midX, 0.12f + (leafH - 0.18f) * 0.5f, 0f);
        pane.setMaterial(mats.clearGlass);
        pane.setQueueBucket(Bucket.Transparent);
        pane.setShadowMode(ShadowMode.Off);
        pivot.attachChild(pane);

        // Brushed chrome commercial push/pull handle near inner meeting edge
        float hx = dir * (leafW - 0.16f);
        addBox(pivot, "Handle_" + side, 0.03f, 0.62f, 0.04f, hx, 1.18f, 0.06f, mats.polishedChrome);
        addBox(pivot, "HandlePostT_" + side, 0.025f, 0.025f, 0.06f, hx, 1.44f, 0.03f, mats.polishedChrome);
        addBox(pivot, "HandlePostB_" + side, 0.025f, 0.025f, 0.06f, hx, 0.92f, 0.03f, mats.polishedChrome);
    }

    private void addPilaster(Node parent, String name, float x, float z, float w, float d, boolean withAccentStrip) {
        Node p = new Node(name);
        p.setLocalTranslation(x, 0f, z);
        addBox(p, name + "_Col", w, WALL_HEIGHT, d, 0f, WALL_HEIGHT * 0.5f, 0f, mats.powderCoatedBlack);
        addBox(p, name + "_Base", w + 0.06f, 0.18f, d + 0.06f, 0f, 0.09f, 0f, mats.anodizedTrim);
        addBox(p, name + "_Cap", w + 0.06f, 0.14f, d + 0.06f, 0f, WALL_HEIGHT - 0.07f, 0f, mats.anodizedTrim);
        if (withAccentStrip) {
            Geometry led = new Geometry(name + "_Led", new Box(0.018f, 1.35f, 0.012f));
            led.setLocalTranslation(0f, 2.75f, d * 0.5f + 0.008f);
            led.setMaterial(mats.ledWarmAccent);
            led.setShadowMode(ShadowMode.Off);
            p.attachChild(led);
        }
        parent.attachChild(p);
    }

    private void buildClerestoryWindow(Node parent, String name, float x, float y, float z,
                                       float width, float height, float rotY) {
        Node win = new Node(name);
        win.setLocalTranslation(x, y, z);
        win.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Daylight glass panel
        Quad pane = new Quad(width, height);
        Geometry paneGeo = new Geometry(name + "_Daylight", pane);
        paneGeo.setLocalTranslation(-width * 0.5f, -height * 0.5f, 0.01f);
        paneGeo.setMaterial(mats.windowDaylight);
        paneGeo.setShadowMode(ShadowMode.Off);
        win.attachChild(paneGeo);

        // Industrial black anodized mullions & deep window sill
        addBox(win, name + "_Sill", width + 0.14f, 0.07f, 0.16f, 0f, -height * 0.5f - 0.03f, 0.05f, mats.anodizedTrim);
        addBox(win, name + "_Top", width + 0.14f, 0.07f, 0.10f, 0f, height * 0.5f + 0.03f, 0.02f, mats.anodizedTrim);
        for (int i = 0; i <= 3; i++) {
            float mx = -width * 0.5f + (width * i) / 3f;
            addBox(win, name + "_Mullion_" + i, 0.06f, height + 0.06f, 0.08f, mx, 0f, 0.03f, mats.anodizedTrim);
        }
        parent.attachChild(win);
    }

    private void addFramedSign(Node parent, String name, Texture2D tex,
                               float w, float h, float x, float y, float z, float rotY, Material frameMat) {
        Node holder = new Node(name);
        holder.setLocalTranslation(x, y, z);
        holder.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Recessed architectural frame: backing sits 28mm behind sign face + clean 4-bar bezel (zero z-fighting!)
        float fw = w + 0.10f;
        float fh = h + 0.10f;
        float bezel = 0.048f;
        addBox(holder, name + "_Back", fw, fh, 0.016f, 0f, 0f, -0.016f, frameMat);
        addBox(holder, name + "_Top", fw, bezel, 0.040f, 0f, fh * 0.5f - bezel * 0.5f, 0.004f, frameMat);
        addBox(holder, name + "_Bot", fw, bezel, 0.040f, 0f, -fh * 0.5f + bezel * 0.5f, 0.004f, frameMat);
        addBox(holder, name + "_L", bezel, fh, 0.040f, -fw * 0.5f + bezel * 0.5f, 0f, 0.004f, frameMat);
        addBox(holder, name + "_R", bezel, fh, 0.040f, fw * 0.5f - bezel * 0.5f, 0f, 0.004f, frameMat);

        Quad quad = new Quad(w, h);
        Geometry geo = new Geometry(name + "_Face", quad);
        geo.setLocalTranslation(-w * 0.5f, -h * 0.5f, 0.020f);
        geo.setMaterial(GymMaterialLibrary.signageFace(am, tex, new ColorRGBA(0.96f, 0.96f, 0.96f, 1f)));
        geo.setShadowMode(ShadowMode.Off);
        holder.attachChild(geo);

        parent.attachChild(holder);
    }

    private void addElectricalFixtures(Node parent, float halfW, float halfD) {
        // Subtle commercial wall electrical outlets & light switch plates + safety fire extinguisher
        float[][] outlets = {
                {-15.0f, -halfD + 0.02f, 0f},
                {-8.2f, -halfD + 0.02f, 0f},
                {8.8f, -halfD + 0.02f, 0f},
                {-halfW + 0.02f, 0.8f, FastMath.HALF_PI},
                {halfW - 0.02f, 0.8f, -FastMath.HALF_PI}
        };
        for (int i = 0; i < outlets.length; i++) {
            Node box = new Node("WallOutlet_" + i);
            box.setLocalTranslation(outlets[i][0], 0.45f, outlets[i][1]);
            box.setLocalRotation(new Quaternion().fromAngleAxis(outlets[i][2], Vector3f.UNIT_Y));
            addBox(box, "Plate", 0.11f, 0.14f, 0.018f, 0f, 0f, 0f, mats.brushedSteel);
            addBox(box, "Socket1", 0.035f, 0.035f, 0.022f, 0f, 0.03f, 0.004f, mats.powderCoatedBlack);
            addBox(box, "Socket2", 0.035f, 0.035f, 0.022f, 0f, -0.03f, 0.004f, mats.powderCoatedBlack);
            parent.attachChild(box);
        }

        // Wall-mounted red fire extinguisher near Main Entrance / Pilaster
        Node ext = new Node("FireExtinguisher");
        ext.setLocalTranslation(-5.2f, 1.05f, -halfD + 0.36f);
        Geometry cyl = new Geometry("ExtBody", new Cylinder(10, 12, 0.085f, 0.48f, true));
        cyl.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        cyl.setMaterial(mats.accentCrimson);
        ext.attachChild(cyl);
        addBox(ext, "ExtValve", 0.06f, 0.08f, 0.06f, 0f, 0.27f, 0f, mats.powderCoatedBlack);
        addBox(ext, "ExtBracket", 0.18f, 0.56f, 0.04f, 0f, 0f, -0.09f, mats.anodizedTrim);
        parent.attachChild(ext);
    }

    /**
     * Complete enclosed commercial ceiling (y = 4.80m) with acoustic panels, I-beams,
     * linear recessed LED strips, spotlights, spiral HVAC ducts, diffusers, and animated ceiling fans.
     */
    private Node buildCompleteCeilingAndHvac() {
        Node ceiling = new Node("GymCeilingAndHVAC");
        float w = IronTitan3DApp.GYM_WIDTH + 0.6f;
        float d = IronTitan3DApp.GYM_DEPTH + 0.6f;

        // 1. Solid enclosed ceiling slab (closes the gym overhead completely!)
        addBox(ceiling, "CeilingDeck", w, 0.14f, d, 0f, CEILING_Y + 0.07f, 0f, mats.ceilingAcoustic);

        // 2. Suspended modern acoustic ceiling panel bays
        for (float bx = -14.0f; bx <= 14.0f; bx += 7.0f) {
            for (float bz = -7.5f; bz <= 7.5f; bz += 7.5f) {
                addBox(ceiling, "AcousticPanel_" + bx + "_" + bz, 5.6f, 0.06f, 5.8f,
                        bx, CEILING_Y - 0.05f, bz, mats.ceilingPanel);
            }
        }

        // 3. Structural steel main I-beams (North-South) & cross purlins (East-West)
        float[] beamXs = {-14.5f, -7.25f, 0.0f, 7.25f, 14.5f};
        for (float bx : beamXs) {
            // I-beam web + lower flange
            addBox(ceiling, "IBeamWeb_" + bx, 0.12f, 0.30f, d, bx, CEILING_Y - 0.18f, 0f, mats.powderCoatedBlack);
            addBox(ceiling, "IBeamFlange_" + bx, 0.28f, 0.045f, d, bx, CEILING_Y - 0.34f, 0f, mats.gunmetalSteel);
        }
        for (float bz : new float[]{-8.0f, 0.0f, 8.0f}) {
            addBox(ceiling, "CrossPurlin_" + bz, w, 0.16f, 0.16f, 0f, CEILING_Y - 0.14f, bz, mats.powderCoatedBlack);
        }

        // 4. Suspended Commercial Linear LED Light Fixtures (sleek black housings + neutral-warm diffusers)
        float[] lightXs = {-12.5f, -4.5f, 4.5f, 12.5f};
        float[] lightZs = {-7.6f, -2.6f, 2.8f, 7.8f};
        for (float lx : lightXs) {
            for (float lz : lightZs) {
                // Keep Reception/Locker warm, main floor crisp neutral white
                boolean warmZone = (lx == -4.5f && lz == -7.6f) || (lz == 7.8f && Math.abs(lx) < 6f);
                Material stripMat = warmZone ? mats.ledWarmAccent : mats.ledNeutralWhite;
                addBox(ceiling, "LedHousing_" + lx + "_" + lz, 0.20f, 0.07f, 3.2f,
                        lx, CEILING_Y - 0.42f, lz, mats.powderCoatedBlack);
                Geometry strip = new Geometry("LedDiffuser_" + lx + "_" + lz, new Box(0.065f, 0.015f, 1.54f));
                strip.setLocalTranslation(lx, CEILING_Y - 0.46f, lz);
                strip.setMaterial(stripMat);
                ceiling.attachChild(strip);
                // Suspension rods
                addBox(ceiling, "LedRod1_" + lx + "_" + lz, 0.016f, 0.40f, 0.016f, lx, CEILING_Y - 0.20f, lz - 1.2f, mats.brushedSteel);
                addBox(ceiling, "LedRod2_" + lx + "_" + lz, 0.016f, 0.40f, 0.016f, lx, CEILING_Y - 0.20f, lz + 1.2f, mats.brushedSteel);
            }
        }

        // Recessed architectural spotlights above Reception desk & Boxing Ring
        float[][] spots = {
                {-2.6f, -9.2f}, {-0.5f, -9.2f}, {1.6f, -9.2f}, // Reception
                {8.8f, 3.6f}, {13.0f, 3.6f}, {8.8f, 7.6f}, {13.0f, 7.6f} // Boxing ring corners
        };
        for (int i = 0; i < spots.length; i++) {
            float sx = spots[i][0];
            float sz = spots[i][1];
            Geometry can = new Geometry("SpotCan_" + i, new Cylinder(8, 12, 0.11f, 0.18f, true));
            can.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
            can.setLocalTranslation(sx, CEILING_Y - 0.18f, sz);
            can.setMaterial(mats.powderCoatedBlack);
            ceiling.attachChild(can);
            Geometry bulb = new Geometry("SpotBulb_" + i, new Cylinder(6, 10, 0.085f, 0.02f, true));
            bulb.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
            bulb.setLocalTranslation(sx, CEILING_Y - 0.275f, sz);
            bulb.setMaterial(mats.ledWarmAccent);
            ceiling.attachChild(bulb);
        }

        // 5. Exposed Galvanized Spiral HVAC Ventilation Ducts + Air Diffuser Outlets
        for (float dx : new float[]{-10.8f, 10.8f}) {
            Geometry duct = new Geometry("HvacDuct_" + dx, new Cylinder(8, 14, 0.24f, IronTitan3DApp.GYM_DEPTH - 1.2f, true));
            duct.setLocalTranslation(dx, CEILING_Y - 0.42f, 0f);
            duct.setMaterial(mats.hvacDuctMetal);
            ceiling.attachChild(duct);

            // Hanger straps & supply diffuser vents along duct
            for (float dz = -8.5f; dz <= 8.5f; dz += 4.25f) {
                addBox(ceiling, "DuctStrap_" + dx + "_" + dz, 0.54f, 0.04f, 0.05f,
                        dx, CEILING_Y - 0.14f, dz, mats.anodizedTrim);
                addBox(ceiling, "AirDiffuser_" + dx + "_" + dz, 0.36f, 0.08f, 0.36f,
                        dx, CEILING_Y - 0.68f, dz, mats.brushedSteel);
            }
        }

        // 6. Three Commercial Large-Diameter Industrial Ceiling Fans (gently animated in simpleUpdate)
        float[][] fanPos = {{-10.8f, -4.6f}, {0.0f, -0.5f}, {10.8f, -4.6f}};
        for (int i = 0; i < fanPos.length; i++) {
            ceiling.attachChild(buildCeilingFan("CeilingFan_" + i, fanPos[i][0], CEILING_Y - 0.62f, fanPos[i][1]));
        }

        // Keep ceiling non-shadow-casting so overhead directional key light illuminates the gym cleanly!
        ceiling.setShadowMode(ShadowMode.Off);
        return ceiling;
    }

    private Node buildCeilingFan(String name, float x, float y, float z) {
        Node fan = new Node(name);
        fan.setLocalTranslation(x, y, z);

        // Downrod & ceiling canopy
        Geometry rod = new Geometry(name + "_Rod", new Cylinder(6, 8, 0.03f, 0.62f, true));
        rod.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        rod.setLocalTranslation(0f, 0.31f, 0f);
        rod.setMaterial(mats.powderCoatedBlack);
        fan.attachChild(rod);

        Node rotor = new Node(name + "_Rotor");
        Geometry hub = new Geometry(name + "_Hub", new Cylinder(8, 12, 0.18f, 0.14f, true));
        hub.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        hub.setMaterial(mats.gunmetalSteel);
        rotor.attachChild(hub);

        // 5 sleek commercial aluminum blades
        for (int i = 0; i < 5; i++) {
            float angle = i * (FastMath.TWO_PI / 5f);
            Node bladePivot = new Node(name + "_BladePivot_" + i);
            bladePivot.setLocalRotation(new Quaternion().fromAngleAxis(angle, Vector3f.UNIT_Y));
            Geometry blade = new Geometry(name + "_Blade_" + i, new Box(0.58f, 0.012f, 0.09f));
            blade.setLocalTranslation(0.72f, 0f, 0f);
            blade.setLocalRotation(new Quaternion().fromAngleAxis(0.14f, Vector3f.UNIT_X));
            blade.setMaterial(mats.powderCoatedBlack);
            bladePivot.attachChild(blade);
            rotor.attachChild(bladePivot);
        }

        fan.attachChild(rotor);
        ceilingFanRotors.add(rotor);
        return fan;
    }

    private void addBox(Node parent, String name, float w, float h, float d,
                        float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Box(w * 0.5f, h * 0.5f, d * 0.5f));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private void addTexturedBox(Node parent, String name, float w, float h, float d,
                                float x, float y, float z, Material mat, float uvX, float uvY) {
        Box box = new Box(w * 0.5f, h * 0.5f, d * 0.5f);
        box.scaleTextureCoordinates(new Vector2f(Math.max(1f, uvX), Math.max(1f, uvY)));
        Geometry geo = new Geometry(name, box);
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }
}
