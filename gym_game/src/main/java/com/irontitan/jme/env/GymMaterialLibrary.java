package com.irontitan.jme.env;

import com.irontitan.jme.GymTextureGenerator;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.texture.Texture2D;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

/**
 * Phase 7 Physically Based Material Library for Iron Titan Gym.
 * Every surface uses physically distinct Albedo, OpenGL (+Y) Tangent-Space NormalMap,
 * packed AO(R)+Roughness(G)+Metallic(B) MetallicRoughnessMap, Specular Anti-Aliasing,
 * and Horizon Fade so chrome, brushed steel, powder-coated iron, vulcanized rubber,
 * stitched upholstery leather, hardwood, marble, concrete, fabric, and foliage each
 * respond with true real-world light interaction.
 */
public final class GymMaterialLibrary {

    private final AssetManager assetManager;
    private final Map<Integer, Material> dumbbellCapCache = new HashMap<>();

    // Architectural & Flooring
    public final Material rubberFloorMain;
    public final Material rubberFloorHeavy;
    public final Material cardioFloor;
    public final Material receptionStoneFloor;
    public final Material lockerTileFloor;
    public final Material woodLoungeFloor;
    public final Material combatRubberFloor;

    // Phase 5 Outdoor Street Workout & Cafe Materials
    public final Material outdoorParkRubber;
    public final Material outdoorTurf;
    public final Material outdoorConcrete;
    public final Material outdoorSkyBackdrop;
    public final Material outdoorGalvanizedSteel;
    public final Material outdoorParkWood;
    public final Material cafeTableWood;
    public final Material cafeEspressoChrome;

    public final Material concreteWall;
    public final Material matteDarkWall;
    public final Material matteSlateWall;
    public final Material woodSlatWall;
    public final Material ceilingPanel;
    public final Material ceilingAcoustic;
    public final Material hvacDuctMetal;
    public final Material brushedBrassTrim;
    public final Material anodizedTrim;
    public final Material frostedGlass;
    public final Material clearGlass;
    public final Material windowDaylight;

    // Equipment Metals & Finishes
    public final Material powderCoatedBlack;
    public final Material gunmetalSteel;
    public final Material brushedSteel;
    public final Material polishedChrome;
    public final Material knurledSteel;
    public final Material rubberGrip;
    public final Material rubberWeight;
    public final Material treadmillBelt;
    public final Material steelCable;
    public final Material weightStackFront;
    public final Material equipmentSpecPlaque;

    // Olympic Color-Coded Plates & Accents (1024px Embossed PBR + Normal + MR/AO Maps)
    public final Material plateRed25;
    public final Material plateBlue20;
    public final Material plateYellow15;
    public final Material plateGreen10;
    public final Material plateBlack5;
    public final Material accentCrimson;
    public final Material accentAmber;

    // Upholstery, Wood, Lockers & Details
    public final Material leatherBlack;
    public final Material leatherOxblood;
    public final Material walnutWood;
    public final Material oakPlatformWood;
    public final Material receptionCounterStone;
    public final Material lockerBodyMetal;
    public final Material lockerDoorSlate;
    public final Material ringCanvas;

    // Props & Accessories
    public final Material bottleBlueTranslucent;
    public final Material bottleSmokeTranslucent;
    public final Material towelWhite;
    public final Material towelCharcoal;
    public final Material towelAmber;
    public final Material bagFabricNavy;
    public final Material bagFabricCharcoal;
    public final Material yogaMatTeal;
    public final Material yogaMatCharcoal;
    public final Material plantFoliage;
    public final Material treeBark;
    public final Material ceramicWhite;

    // Emissive / Lighting Fixtures
    public final Material ledNeutralWhite;
    public final Material ledWarmAccent;
    public final Material ledCoolAccent;
    public final Material consoleScreen;
    public final Material receptionMonitor;
    public final Material shakeMenuBoard;
    public final Material challengeBoardScreen;
    public final Material clockFace;

    public GymMaterialLibrary(AssetManager am) {
        this.assetManager = am;

        // Shared procedural PBR maps (generated once, reused across all zones & machines)
        Texture2D rubberMainTex = GymTextureGenerator.createRubberMatTexture();
        Texture2D rubberHeavyTex = GymTextureGenerator.createInterlockingTileTexture();
        Texture2D floorNorm = GymTextureGenerator.createFloorTileNormalMap();
        Texture2D floorMR = GymTextureGenerator.createRubberFloorMRMap();

        Texture2D cardioTex = GymTextureGenerator.createCardioTileTexture();
        Texture2D stoneTex = GymTextureGenerator.createReceptionStoneTexture();
        Texture2D stoneNorm = GymTextureGenerator.createReceptionStoneNormalMap();
        Texture2D stoneMR = GymTextureGenerator.createReceptionStoneMRMap();

        Texture2D lockerTileTex = GymTextureGenerator.createLockerTileTexture();
        Texture2D lockerNorm = GymTextureGenerator.createLockerTileNormalMap();
        Texture2D lockerMR = GymTextureGenerator.createLockerTileMRMap();

        Texture2D woodFloorTex = GymTextureGenerator.createWoodFloorTexture();
        Texture2D woodNorm = GymTextureGenerator.createWoodFloorNormalMap();
        Texture2D woodMR = GymTextureGenerator.createWoodFloorMRMap();

        Texture2D concreteTex = GymTextureGenerator.createConcreteWallTexture();
        Texture2D concreteNorm = GymTextureGenerator.createConcreteNormalMap();
        Texture2D concreteMR = GymTextureGenerator.createConcreteMRMap();

        Texture2D plasterTex = GymTextureGenerator.createWallPlasterTexture();
        Texture2D plasterNorm = GymTextureGenerator.createWallPlasterNormalMap();

        Texture2D woodSlatTex = GymTextureGenerator.createWoodSlatWallTexture();
        Texture2D woodSlatNorm = GymTextureGenerator.createWoodSlatNormalMap();
        Texture2D woodSlatMR = GymTextureGenerator.createWoodSlatMRMap();

        Texture2D powderNorm = GymTextureGenerator.createPowderCoatNormalMap();
        Texture2D powderBlackAlbedo = GymTextureGenerator.createPowderCoatAlbedo(new Color(72, 78, 88));
        Texture2D powderBlackMR = GymTextureGenerator.createPowderCoatMRMap(0.42f, 0.38f);
        Texture2D anodizedAlbedo = GymTextureGenerator.createPowderCoatAlbedo(new Color(80, 86, 98));
        Texture2D anodizedMR = GymTextureGenerator.createBrushedMetalMRMap(0.54f, 0.32f);

        Texture2D brushedNorm = GymTextureGenerator.createBrushedMetalNormalMap();
        Texture2D gunmetalAlbedo = GymTextureGenerator.createBrushedMetalAlbedo(new Color(66, 72, 82));
        Texture2D gunmetalMR = GymTextureGenerator.createBrushedMetalMRMap(0.84f, 0.28f);
        Texture2D brushedSteelAlbedo = GymTextureGenerator.createBrushedMetalAlbedo(new Color(152, 158, 168));
        Texture2D brushedSteelMR = GymTextureGenerator.createBrushedMetalMRMap(0.90f, 0.22f);
        Texture2D brassAlbedo = GymTextureGenerator.createBrushedMetalAlbedo(new Color(206, 160, 88));
        Texture2D brassMR = GymTextureGenerator.createBrushedMetalMRMap(0.92f, 0.22f);
        Texture2D chromeMR = GymTextureGenerator.createBrushedMetalMRMap(0.97f, 0.09f);

        Texture2D rubberGripAlbedo = GymTextureGenerator.createRubberGripAlbedo(new Color(26, 28, 32));
        Texture2D rubberGripNorm = GymTextureGenerator.createRubberGripNormalMap();
        Texture2D rubberGripMR = GymTextureGenerator.createRubberGripMRMap(0.84f);
        Texture2D rubberWeightAlbedo = GymTextureGenerator.createRubberGripAlbedo(new Color(34, 36, 41));
        Texture2D rubberWeightMR = GymTextureGenerator.createRubberGripMRMap(0.68f);

        Texture2D leatherNorm = GymTextureGenerator.createLeatherNormalMap();
        Texture2D leatherMR = GymTextureGenerator.createStitchedLeatherMRMap();
        Texture2D stitchedBlackLeather = GymTextureGenerator.createStitchedLeatherAlbedo(
                new Color(52, 54, 62), new Color(196, 62, 50, 225));
        Texture2D stitchedOxbloodLeather = GymTextureGenerator.createStitchedLeatherAlbedo(
                new Color(114, 30, 30), new Color(226, 190, 136, 205));

        Texture2D knurlAlbedo = GymTextureGenerator.createKnurledMetalAlbedo();
        Texture2D knurlNorm = GymTextureGenerator.createKnurledMetalNormalMap();
        Texture2D knurlMR = GymTextureGenerator.createKnurledMetalMRMap();

        Texture2D fabricNorm = GymTextureGenerator.createFabricMicrofiberNormalMap();

        // ---------------------------------------------------------------------
        // FLOORS (with real Normal + packed AO/Roughness/Metallic!)
        // ---------------------------------------------------------------------
        this.rubberFloorMain = pbrFull(am, rubberMainTex, floorNorm, floorMR,
                new ColorRGBA(0.95f, 0.96f, 0.98f, 1f), 0.88f, 0.92f);
        this.rubberFloorHeavy = pbrFull(am, rubberHeavyTex, floorNorm, floorMR,
                new ColorRGBA(0.92f, 0.93f, 0.95f, 1f), 0.92f, 0.92f);
        this.cardioFloor = pbrFull(am, cardioTex, floorNorm, floorMR,
                new ColorRGBA(0.92f, 0.96f, 1.0f, 1f), 0.65f, 0.75f);
        this.receptionStoneFloor = pbrFull(am, stoneTex, stoneNorm, stoneMR,
                new ColorRGBA(0.96f, 0.95f, 0.93f, 1f), 0.60f, 0.70f);
        this.lockerTileFloor = pbrFull(am, lockerTileTex, lockerNorm, lockerMR,
                new ColorRGBA(0.92f, 0.95f, 0.98f, 1f), 0.65f, 0.75f);
        this.woodLoungeFloor = pbrFull(am, woodFloorTex, woodNorm, woodMR,
                new ColorRGBA(0.96f, 0.90f, 0.82f, 1f), 0.65f, 0.80f);
        this.combatRubberFloor = pbrFull(am, rubberMainTex, floorNorm, floorMR,
                new ColorRGBA(0.92f, 0.72f, 0.70f, 1f), 0.72f, 0.80f);

        // ---------------------------------------------------------------------
        // OUTDOOR STREET WORKOUT PARK & CAFE MATERIALS
        // ---------------------------------------------------------------------
        this.outdoorParkRubber = pbrFull(am, GymTextureGenerator.createOutdoorParkRubberTexture(), floorNorm, floorMR,
                new ColorRGBA(0.96f, 0.96f, 0.98f, 1f), 0.72f, 0.85f);
        this.outdoorTurf = pbrTex(am, GymTextureGenerator.createOutdoorTurfTexture(),
                GymTextureGenerator.createOutdoorTurfNormalMap(),
                new ColorRGBA(0.96f, 0.98f, 0.96f, 1f), 0.01f, 0.92f);
        this.outdoorConcrete = pbrFull(am, GymTextureGenerator.createOutdoorConcreteTexture(), concreteNorm, concreteMR,
                new ColorRGBA(0.94f, 0.94f, 0.93f, 1f), 0.65f, 0.80f);
        this.outdoorSkyBackdrop = unshadedTex(am, GymTextureGenerator.createOutdoorSkyBackdropTexture(),
                new ColorRGBA(0.98f, 0.99f, 1.0f, 1f));
        this.outdoorGalvanizedSteel = pbrFull(am, brushedSteelAlbedo, brushedNorm, brushedSteelMR,
                new ColorRGBA(0.76f, 0.80f, 0.86f, 1f), 0.45f, 0.55f);
        this.outdoorParkWood = pbrFull(am, woodFloorTex, woodNorm, woodMR,
                new ColorRGBA(0.84f, 0.64f, 0.42f, 1f), 0.70f, 0.75f);
        this.cafeTableWood = pbrFull(am, woodFloorTex, woodNorm, woodMR,
                new ColorRGBA(0.78f, 0.58f, 0.40f, 1f), 0.55f, 0.70f);
        this.cafeEspressoChrome = pbrFull(am, brushedSteelAlbedo, brushedNorm, chromeMR,
                new ColorRGBA(0.96f, 0.97f, 0.99f, 1f), 0.20f, 0.30f);

        // ---------------------------------------------------------------------
        // WALLS, CEILING & GLAZING
        // ---------------------------------------------------------------------
        this.concreteWall = pbrFull(am, concreteTex, concreteNorm, concreteMR,
                new ColorRGBA(0.88f, 0.90f, 0.93f, 1f), 0.75f, 0.85f);
        this.matteDarkWall = pbrTex(am, plasterTex, plasterNorm,
                new ColorRGBA(0.21f, 0.24f, 0.29f, 1f), 0.03f, 0.84f);
        this.matteSlateWall = pbrTex(am, plasterTex, plasterNorm,
                new ColorRGBA(0.24f, 0.27f, 0.32f, 1f), 0.03f, 0.80f);
        this.woodSlatWall = pbrFull(am, woodSlatTex, woodSlatNorm, woodSlatMR,
                new ColorRGBA(0.95f, 0.90f, 0.84f, 1f), 1.0f, 0.95f);
        this.ceilingPanel = pbrTex(am, plasterTex, plasterNorm,
                new ColorRGBA(0.14f, 0.16f, 0.19f, 1f), 0.10f, 0.80f);
        this.ceilingAcoustic = pbr(am, new ColorRGBA(0.10f, 0.11f, 0.14f, 1f), 0.04f, 0.92f);
        this.hvacDuctMetal = pbrFull(am, brushedSteelAlbedo, brushedNorm, brushedSteelMR,
                new ColorRGBA(0.80f, 0.83f, 0.88f, 1f), 0.55f, 0.55f);
        this.brushedBrassTrim = pbrFull(am, brassAlbedo, brushedNorm, brassMR,
                ColorRGBA.White, 0.45f, 0.55f);
        this.anodizedTrim = pbrFull(am, anodizedAlbedo, brushedNorm, anodizedMR,
                new ColorRGBA(0.92f, 0.94f, 0.98f, 1f), 0.45f, 0.55f);

        this.frostedGlass = pbrTransparent(am, new ColorRGBA(0.74f, 0.82f, 0.88f, 0.40f), 0.08f, 0.24f);
        this.clearGlass = pbrTransparent(am, new ColorRGBA(0.82f, 0.90f, 0.96f, 0.18f), 0.06f, 0.05f);
        this.windowDaylight = unshadedTex(am, GymTextureGenerator.createWindowDaylightTexture(),
                new ColorRGBA(0.96f, 0.98f, 1.0f, 1f));

        // ---------------------------------------------------------------------
        // COMMERCIAL EQUIPMENT METALS, POWDER-COAT & VULCANIZED RUBBER
        // ---------------------------------------------------------------------
        this.powderCoatedBlack = pbrFull(am, powderBlackAlbedo, powderNorm, powderBlackMR,
                ColorRGBA.White, 0.85f, 0.74f);
        this.gunmetalSteel = pbrFull(am, gunmetalAlbedo, brushedNorm, gunmetalMR,
                ColorRGBA.White, 0.68f, 0.72f);
        this.brushedSteel = pbrFull(am, brushedSteelAlbedo, brushedNorm, brushedSteelMR,
                ColorRGBA.White, 0.56f, 0.66f);
        this.polishedChrome = pbrFull(am, brushedSteelAlbedo, brushedNorm, chromeMR,
                new ColorRGBA(0.97f, 0.98f, 1.0f, 1f), 0.14f, 0.22f);
        this.knurledSteel = pbrFull(am, knurlAlbedo, knurlNorm, knurlMR,
                new ColorRGBA(0.94f, 0.95f, 0.98f, 1f), 1.22f, 0.94f);
        this.rubberGrip = pbrFull(am, rubberGripAlbedo, rubberGripNorm, rubberGripMR,
                ColorRGBA.White, 0.86f, 0.80f);
        this.rubberWeight = pbrFull(am, rubberWeightAlbedo, rubberGripNorm, rubberWeightMR,
                ColorRGBA.White, 0.78f, 0.75f);
        this.treadmillBelt = pbrFull(am, GymTextureGenerator.createTreadmillBeltAlbedo(), rubberGripNorm, rubberGripMR,
                ColorRGBA.White, 0.68f, 0.78f);
        this.steelCable = pbrFull(am, gunmetalAlbedo, brushedNorm, gunmetalMR,
                new ColorRGBA(0.78f, 0.81f, 0.86f, 1f), 0.45f, 0.55f);
        this.weightStackFront = pbrTex(am, GymTextureGenerator.createWeightStackTexture(), null,
                new ColorRGBA(0.95f, 0.95f, 0.95f, 1f), 0.68f, 0.36f);
        this.equipmentSpecPlaque = pbrTex(am, GymTextureGenerator.createEquipmentSpecPlaqueTexture(), null,
                new ColorRGBA(0.96f, 0.96f, 0.97f, 1f), 0.42f, 0.34f);

        // ---------------------------------------------------------------------
        // 1024px EMBOSSED IWF/IPF OLYMPIC WEIGHT PLATES (Steel Hub + Vulcanized Rubber)
        // ---------------------------------------------------------------------
        this.plateRed25 = pbrFull(am,
                GymTextureGenerator.createWeightPlateAlbedo(25, new Color(172, 34, 30), new Color(246, 246, 244)),
                GymTextureGenerator.createWeightPlateNormalMap(25),
                GymTextureGenerator.createWeightPlateMRMap(25),
                ColorRGBA.White, 1.0f, 0.85f);
        this.plateBlue20 = pbrFull(am,
                GymTextureGenerator.createWeightPlateAlbedo(20, new Color(30, 78, 162), new Color(246, 248, 250)),
                GymTextureGenerator.createWeightPlateNormalMap(20),
                GymTextureGenerator.createWeightPlateMRMap(20),
                ColorRGBA.White, 1.0f, 0.85f);
        this.plateYellow15 = pbrFull(am,
                GymTextureGenerator.createWeightPlateAlbedo(15, new Color(204, 152, 24), new Color(24, 26, 30)),
                GymTextureGenerator.createWeightPlateNormalMap(15),
                GymTextureGenerator.createWeightPlateMRMap(15),
                ColorRGBA.White, 1.0f, 0.85f);
        this.plateGreen10 = pbrFull(am,
                GymTextureGenerator.createWeightPlateAlbedo(10, new Color(34, 124, 60), new Color(246, 248, 246)),
                GymTextureGenerator.createWeightPlateNormalMap(10),
                GymTextureGenerator.createWeightPlateMRMap(10),
                ColorRGBA.White, 1.0f, 0.85f);
        this.plateBlack5 = pbrFull(am,
                GymTextureGenerator.createWeightPlateAlbedo(5, new Color(44, 47, 54), new Color(238, 240, 244)),
                GymTextureGenerator.createWeightPlateNormalMap(5),
                GymTextureGenerator.createWeightPlateMRMap(5),
                ColorRGBA.White, 1.0f, 0.85f);

        this.accentCrimson = pbrFull(am,
                GymTextureGenerator.createPowderCoatAlbedo(new Color(186, 46, 38)),
                powderNorm,
                GymTextureGenerator.createPowderCoatMRMap(0.32f, 0.34f),
                ColorRGBA.White, 0.45f, 0.55f);
        this.accentAmber = pbrFull(am,
                GymTextureGenerator.createPowderCoatAlbedo(new Color(214, 114, 34)),
                powderNorm,
                GymTextureGenerator.createPowderCoatMRMap(0.34f, 0.32f),
                ColorRGBA.White, 0.45f, 0.55f);

        // ---------------------------------------------------------------------
        // STITCHED UPHOLSTERY, HARDWOOD, STONE COUNTERS & LOCKERS
        // ---------------------------------------------------------------------
        this.leatherBlack = pbrFull(am, stitchedBlackLeather, leatherNorm, leatherMR,
                new ColorRGBA(0.95f, 0.95f, 0.98f, 1f), 0.92f, 0.75f);
        this.leatherOxblood = pbrFull(am, stitchedOxbloodLeather, leatherNorm, leatherMR,
                new ColorRGBA(0.96f, 0.94f, 0.94f, 1f), 0.92f, 0.75f);
        this.walnutWood = pbrFull(am, woodFloorTex, woodNorm, woodMR,
                new ColorRGBA(0.68f, 0.52f, 0.38f, 1f), 0.65f, 0.75f);
        this.oakPlatformWood = pbrFull(am, woodFloorTex, woodNorm, woodMR,
                new ColorRGBA(0.95f, 0.84f, 0.66f, 1f), 0.70f, 0.75f);
        this.receptionCounterStone = pbrFull(am, stoneTex, stoneNorm, stoneMR,
                new ColorRGBA(0.70f, 0.72f, 0.76f, 1f), 0.50f, 0.65f);
        this.lockerBodyMetal = pbrFull(am,
                GymTextureGenerator.createPowderCoatAlbedo(new Color(50, 60, 74)),
                powderNorm,
                GymTextureGenerator.createPowderCoatMRMap(0.58f, 0.38f),
                ColorRGBA.White, 0.45f, 0.55f);
        this.lockerDoorSlate = pbrFull(am,
                GymTextureGenerator.createBrushedMetalAlbedo(new Color(70, 82, 98)),
                brushedNorm,
                GymTextureGenerator.createBrushedMetalMRMap(0.46f, 0.34f),
                ColorRGBA.White, 0.40f, 0.55f);
        this.ringCanvas = pbrTex(am, GymTextureGenerator.createRingMatTexture(), fabricNorm,
                new ColorRGBA(0.94f, 0.96f, 1.0f, 1f), 0.02f, 0.76f);

        // ---------------------------------------------------------------------
        // PROPS, MICROFIBER FABRICS, FOLIAGE & CERAMICS
        // ---------------------------------------------------------------------
        this.bottleBlueTranslucent = pbrTransparent(am, new ColorRGBA(0.22f, 0.58f, 0.86f, 0.70f), 0.04f, 0.12f);
        this.bottleSmokeTranslucent = pbrTransparent(am, new ColorRGBA(0.22f, 0.25f, 0.28f, 0.72f), 0.04f, 0.14f);
        this.towelWhite = pbrTex(am, GymTextureGenerator.createFabricMicrofiberAlbedo(new Color(224, 226, 222)),
                fabricNorm, ColorRGBA.White, 0.0f, 0.92f);
        this.towelCharcoal = pbrTex(am, GymTextureGenerator.createFabricMicrofiberAlbedo(new Color(56, 60, 68)),
                fabricNorm, ColorRGBA.White, 0.0f, 0.92f);
        this.towelAmber = pbrTex(am, GymTextureGenerator.createFabricMicrofiberAlbedo(new Color(184, 96, 42)),
                fabricNorm, ColorRGBA.White, 0.0f, 0.90f);
        this.bagFabricNavy = pbrTex(am, GymTextureGenerator.createFabricMicrofiberAlbedo(new Color(36, 52, 78)),
                fabricNorm, ColorRGBA.White, 0.02f, 0.86f);
        this.bagFabricCharcoal = pbrTex(am, GymTextureGenerator.createFabricMicrofiberAlbedo(new Color(46, 49, 54)),
                fabricNorm, ColorRGBA.White, 0.02f, 0.86f);
        this.yogaMatTeal = pbrTex(am, GymTextureGenerator.createRubberGripAlbedo(new Color(38, 108, 118)),
                rubberGripNorm, ColorRGBA.White, 0.01f, 0.80f);
        this.yogaMatCharcoal = pbrTex(am, GymTextureGenerator.createRubberGripAlbedo(new Color(42, 46, 54)),
                rubberGripNorm, ColorRGBA.White, 0.01f, 0.82f);
        this.plantFoliage = pbrTex(am, GymTextureGenerator.createFoliageAlbedo(),
                GymTextureGenerator.createFoliageNormalMap(),
                new ColorRGBA(0.95f, 0.98f, 0.94f, 1f), 0.01f, 0.62f);
        this.treeBark = pbrTex(am, GymTextureGenerator.createBarkAlbedo(),
                woodNorm, ColorRGBA.White, 0.0f, 0.88f);
        this.ceramicWhite = pbr(am, new ColorRGBA(0.92f, 0.93f, 0.94f, 1f), 0.04f, 0.16f);

        // ---------------------------------------------------------------------
        // EMISSIVE FIXTURES & CRISP ILLUMINATED DISPLAYS
        // ---------------------------------------------------------------------
        this.ledNeutralWhite = emissiveLed(am, new ColorRGBA(1.00f, 0.99f, 0.97f, 1f), 2.2f);
        this.ledWarmAccent = emissiveLed(am, new ColorRGBA(1.00f, 0.82f, 0.54f, 1f), 2.4f);
        this.ledCoolAccent = emissiveLed(am, new ColorRGBA(0.82f, 0.92f, 1.00f, 1f), 2.0f);
        this.consoleScreen = unshadedTex(am, GymTextureGenerator.createCardioConsoleTexture(),
                new ColorRGBA(0.94f, 0.96f, 1.0f, 1f));
        this.receptionMonitor = unshadedTex(am, GymTextureGenerator.createReceptionMonitorTexture(),
                new ColorRGBA(0.96f, 0.97f, 0.99f, 1f));
        this.shakeMenuBoard = signageFace(am, GymTextureGenerator.createShakeMenuTexture(),
                new ColorRGBA(0.95f, 0.95f, 0.95f, 1f));
        this.challengeBoardScreen = signageFace(am, GymTextureGenerator.createChallengeBoardTexture(),
                new ColorRGBA(0.96f, 0.97f, 1.0f, 1f));
        this.clockFace = unshadedTex(am, GymTextureGenerator.createWallClockFaceTexture(),
                new ColorRGBA(0.96f, 0.96f, 0.96f, 1f));
        this.clockFace.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        this.clockFace.setFloat("AlphaDiscardThreshold", 0.45f);
    }

    public Material getPlateMaterial(int kg) {
        return switch (kg) {
            case 25 -> plateRed25;
            case 20 -> plateBlue20;
            case 15 -> plateYellow15;
            case 10 -> plateGreen10;
            default -> plateBlack5;
        };
    }

    public Material getDumbbellCapMaterial(int kg) {
        return dumbbellCapCache.computeIfAbsent(kg, k ->
                pbrTex(assetManager, GymTextureGenerator.createDumbbellCapTexture(k), null,
                        ColorRGBA.White, 0.48f, 0.28f));
    }

    public static Material pbr(AssetManager am, ColorRGBA color, float metallic, float roughness) {
        Material m = new Material(am, "Common/MatDefs/Light/PBRLighting.j3md");
        m.setColor("BaseColor", color);
        m.setFloat("Metallic", metallic);
        m.setFloat("Roughness", roughness);
        m.setBoolean("UseSpecularAA", true);
        m.setBoolean("HorizonFade", true);
        return m;
    }

    public static Material pbrNorm(AssetManager am, Texture2D normalMap, ColorRGBA color, float metallic, float roughness) {
        Material m = pbr(am, color, metallic, roughness);
        if (normalMap != null) {
            m.setTexture("NormalMap", normalMap);
            m.setFloat("NormalType", 1.0f);
        }
        return m;
    }

    public static Material pbrTex(AssetManager am, Texture2D tex, Texture2D normalMap,
                                  ColorRGBA color, float metallic, float roughness) {
        Material m = pbr(am, color, metallic, roughness);
        if (tex != null) {
            m.setTexture("BaseColorMap", tex);
        }
        if (normalMap != null) {
            m.setTexture("NormalMap", normalMap);
            m.setFloat("NormalType", 1.0f);
        }
        return m;
    }

    /** Full 3-map PBR material with OpenGL (+Y) NormalMap and packed AO(R)+Roughness(G)+Metallic(B). */
    public static Material pbrFull(AssetManager am, Texture2D baseMap, Texture2D normalMap, Texture2D mrMap,
                                   ColorRGBA tint, float normalScale, float aoStrength) {
        Material m = new Material(am, "Common/MatDefs/Light/PBRLighting.j3md");
        m.setColor("BaseColor", tint);
        m.setFloat("Metallic", 1.0f);
        m.setFloat("Roughness", 1.0f);
        if (baseMap != null) {
            m.setTexture("BaseColorMap", baseMap);
        }
        if (normalMap != null) {
            m.setTexture("NormalMap", normalMap);
            m.setFloat("NormalType", 1.0f);
            m.setFloat("NormalScale", normalScale);
        }
        if (mrMap != null) {
            m.setTexture("MetallicRoughnessMap", mrMap);
            m.setBoolean("AoPackedInMRMap", true);
            m.setFloat("AoStrength", aoStrength);
        }
        m.setBoolean("UseSpecularAA", true);
        m.setBoolean("HorizonFade", true);
        return m;
    }

    public static Material pbrTransparent(AssetManager am, ColorRGBA color, float metallic, float roughness) {
        Material m = pbr(am, color, metallic, roughness);
        m.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        m.getAdditionalRenderState().setDepthWrite(false);
        return m;
    }

    /** Emissive HDR-capable architectural LED material for realistic soft bloom halation. */
    public static Material emissiveLed(AssetManager am, ColorRGBA color, float intensity) {
        Material m = new Material(am, "Common/MatDefs/Misc/Unshaded.j3md");
        m.setColor("Color", new ColorRGBA(color.r * intensity, color.g * intensity, color.b * intensity, 1f));
        m.setColor("GlowColor", color);
        return m;
    }

    public static Material unshadedColor(AssetManager am, ColorRGBA color) {
        Material m = new Material(am, "Common/MatDefs/Misc/Unshaded.j3md");
        m.setColor("Color", color);
        return m;
    }

    public static Material unshadedTex(AssetManager am, Texture2D tex, ColorRGBA color) {
        Material m = new Material(am, "Common/MatDefs/Misc/Unshaded.j3md");
        m.setTexture("ColorMap", tex);
        m.setColor("Color", color);
        return m;
    }

    /**
     * Opaque, depth-tested signage & typography face material with polygon depth offset
     * to guarantee zero z-fighting against backing frames across all distances, angles, and mirrors
     * while preserving proper depth occlusion behind characters, pillars, and equipment.
     */
    public static Material signageFace(AssetManager am, Texture2D tex, ColorRGBA color) {
        Material m = new Material(am, "Common/MatDefs/Misc/Unshaded.j3md");
        m.setTexture("ColorMap", tex);
        m.setColor("Color", color);
        m.getAdditionalRenderState().setDepthTest(true);
        m.getAdditionalRenderState().setDepthWrite(true);
        m.getAdditionalRenderState().setBlendMode(BlendMode.Off);
        m.getAdditionalRenderState().setPolyOffset(-1.0f, -1.0f);
        return m;
    }
}
