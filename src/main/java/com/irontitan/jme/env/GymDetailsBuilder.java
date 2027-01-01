package com.irontitan.jme.env;

import com.irontitan.jme.IronTitan3DApp;
import com.jme3.material.Material;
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

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Populates the gym with grounded, purposeful small environmental details that bring
 * commercial realism without clutter:
 * - Translucent sports water bottles with caps near benches, racks, treadmills & reception
 * - Folded & naturally draped gym towels on benches & cardio equipment
 * - Fabric duffel gym bags with straps, side pockets & metal zippers
 * - Large readable wall-mounted analog clocks with live animated hands
 * - Wall-mounted commercial split AC units with louver vents & status LEDs
 * - Hygiene & sanitization wipe/spray stations, gym mat & foam roller rack,
 *   resistance bands, barbell collars, and stainless waste bins
 */
public final class GymDetailsBuilder {

    public static final class LiveClockRig {
        final Node hourHand;
        final Node minuteHand;
        final Node secondHand;

        LiveClockRig(Node hourHand, Node minuteHand, Node secondHand) {
            this.hourHand = hourHand;
            this.minuteHand = minuteHand;
            this.secondHand = secondHand;
        }
    }

    private final GymMaterialLibrary mats;
    private final List<LiveClockRig> clocks = new ArrayList<>();

    public GymDetailsBuilder(GymMaterialLibrary mats) {
        this.mats = mats;
    }

    public Node buildSmallDetails() {
        Node details = new Node("GymSmallDetails");

        // 1. Sports Water Bottles (grounded cleanly on floor/benches/consoles — zero floating!)
        addWaterBottle(details, "Bottle_Bench1", -14.75f, 0.01f, -8.35f, mats.bottleBlueTranslucent);
        addWaterBottle(details, "Bottle_AdjBench1", -14.05f, 0.01f, -4.45f, mats.bottleSmokeTranslucent);
        addWaterBottle(details, "Bottle_Squat1", -9.25f, 0.01f, -8.65f, mats.bottleBlueTranslucent);
        addWaterBottle(details, "Bottle_Squat2", 4.15f, 0.01f, -4.95f, mats.bottleSmokeTranslucent);
        addWaterBottle(details, "Bottle_Cable", 15.10f, 0.01f, -7.25f, mats.bottleBlueTranslucent);
        addWaterBottle(details, "Bottle_Treadmill1", -15.48f, 1.24f, 1.32f, mats.bottleBlueTranslucent);
        addWaterBottle(details, "Bottle_ShakeBar", -2.95f, 1.02f, 2.95f, mats.bottleSmokeTranslucent);
        addWaterBottle(details, "Bottle_LockerBench", -3.10f, 0.465f, 9.25f, mats.bottleBlueTranslucent);

        // 2. Folded & Draped Gym Towels on selected benches & machines
        addFoldedTowel(details, "Towel_Bench2", -13.0f, 0.502f, -8.38f, 0.12f, mats.towelCharcoal);
        addFoldedTowel(details, "Towel_AdjBench2", 14.4f, 0.465f, -4.60f, 0.0f, mats.towelWhite);
        addFoldedTowel(details, "Towel_ChestPress", 10.8f, 0.57f, -9.04f, 0.08f, mats.towelAmber);
        addFoldedTowel(details, "Towel_LockerBenchW", -3.10f, 0.465f, 8.15f, 0.25f, mats.towelWhite);
        addFoldedTowel(details, "Towel_LockerBenchE", 3.68f, 0.465f, 8.75f, -0.18f, mats.towelCharcoal);

        // 3. Realistic Fabric Gym Duffel Bags (with straps, side pockets & chrome zippers)
        addGymDuffelBag(details, "GymBag_FreeWeights", -16.95f, 0.01f, -7.20f, 0.35f, mats.bagFabricNavy);
        addGymDuffelBag(details, "GymBag_Deadlift", -5.90f, 0.01f, -10.60f, -0.40f, mats.bagFabricCharcoal);
        addGymDuffelBag(details, "GymBag_LockerWest", -3.20f, 0.01f, 7.35f, 0.20f, mats.bagFabricNavy);
        addGymDuffelBag(details, "GymBag_LockerEast", 3.75f, 0.01f, 9.65f, -0.55f, mats.bagFabricCharcoal);
        addGymDuffelBag(details, "GymBag_Combat", 6.20f, 0.01f, 1.35f, 0.78f, mats.bagFabricCharcoal);

        // 4. Readable Commercial Wall Clocks (with live updating hour/minute/second hands — clear of signs!)
        float halfW = IronTitan3DApp.GYM_WIDTH * 0.5f;
        float halfD = IronTitan3DApp.GYM_DEPTH * 0.5f;
        addLiveWallClock(details, "WallClock_North", -3.55f, 3.74f, -halfD + 0.08f, 0f, 0.42f);
        addLiveWallClock(details, "WallClock_South", 0.30f, 3.55f, halfD - 0.08f, FastMath.PI, 0.42f);
        addLiveWallClock(details, "WallClock_West", -halfW + 0.08f, 3.05f, 0.0f, FastMath.HALF_PI, 0.38f);

        // 5. Wall-Mounted Commercial Split Air Conditioning Units (cleanly positioned below windows / high walls)
        addWallAcUnit(details, "WallAC_NorthWest", -13.6f, 3.95f, -halfD + 0.16f, 0f);
        addWallAcUnit(details, "WallAC_NorthEast", 14.8f, 3.95f, -halfD + 0.16f, 0f);
        addWallAcUnit(details, "WallAC_SouthEast", 14.8f, 3.95f, halfD - 0.16f, FastMath.PI);
        addWallAcUnit(details, "WallAC_Locker", 0.30f, 3.85f, halfD - 0.16f, FastMath.PI);

        // 6. Hygiene & Equipment Cleaning Sanitizer Stations (wipes dispenser + spray bottle + integrated trash bin)
        addCleaningStation(details, "CleaningStation_Weights", -5.20f, -4.40f, FastMath.HALF_PI);
        addCleaningStation(details, "CleaningStation_Cardio", -6.00f, 5.80f, 0f);

        // 7. Functional Stretching Corner (Yoga Mats + Foam Rollers + Resistance Band Tree in SW Cardio corner)
        addFunctionalAccessoryRack(details, "FunctionalRack_SW", -16.80f, 9.40f, FastMath.HALF_PI);
        addUnrolledGymMat(details, "GymMat_1", -9.60f, 9.20f, 0.0f, mats.yogaMatTeal);
        addUnrolledGymMat(details, "GymMat_2", -7.80f, 9.20f, 0.0f, mats.yogaMatCharcoal);

        // 8. Spare Olympic Spring Collars on Deadlift Platform & Stainless Trash Bins
        addSpringCollarPair(details, "Collars_Deadlift", -6.10f, 0.068f, -8.65f);
        addStainlessWasteBin(details, "WasteBin_Reception", -2.30f, -10.85f);
        addStainlessWasteBin(details, "WasteBin_Machines", 16.90f, -4.20f);

        // 9. Phase 5 Interactive Fitness Challenge Kiosk Board in Central-North Corridor (-3.80, -5.60)
        addChallengeKiosk(details, "ChallengeKiosk_1", -3.80f, -5.60f);

        details.setShadowMode(ShadowMode.CastAndReceive);
        return details;
    }

    private void addChallengeKiosk(Node parent, String name, float x, float z) {
        Node k = new Node(name);
        k.setLocalTranslation(x, 0f, z);
        addBox(k, "KioskBase", 0.78f, 0.06f, 0.50f, 0f, 0.03f, 0f, mats.powderCoatedBlack);
        addBox(k, "KioskPedestal", 0.24f, 1.15f, 0.16f, 0f, 0.62f, 0f, mats.gunmetalSteel);
        addBox(k, "KioskFrame", 0.96f, 0.68f, 0.07f, 0f, 1.48f, 0f, mats.powderCoatedBlack);
        addBox(k, "KioskTrim", 1.00f, 0.04f, 0.09f, 0f, 1.84f, 0f, mats.accentAmber);
        addBox(k, "KioskScreen", 0.88f, 0.58f, 0.015f, 0f, 1.48f, 0.04f, mats.challengeBoardScreen);
        addBox(k, "KioskGlow", 0.88f, 0.02f, 0.02f, 0f, 1.16f, 0.04f, mats.ledWarmAccent);
        parent.attachChild(k);
    }

    /** Updates wall clock hands smoothly to actual local wall-clock time. */
    public void updateClocks() {
        LocalTime now = LocalTime.now();
        float sec = now.getSecond() + now.getNano() * 1e-9f;
        float min = now.getMinute() + sec / 60f;
        float hr = (now.getHour() % 12) + min / 60f;

        float secAngle = -sec * (FastMath.TWO_PI / 60f);
        float minAngle = -min * (FastMath.TWO_PI / 60f);
        float hrAngle = -hr * (FastMath.TWO_PI / 12f);

        for (LiveClockRig c : clocks) {
            c.secondHand.setLocalRotation(new Quaternion().fromAngleAxis(secAngle, Vector3f.UNIT_Z));
            c.minuteHand.setLocalRotation(new Quaternion().fromAngleAxis(minAngle, Vector3f.UNIT_Z));
            c.hourHand.setLocalRotation(new Quaternion().fromAngleAxis(hrAngle, Vector3f.UNIT_Z));
        }
    }

    private void addWaterBottle(Node parent, String name, float x, float baseY, float z, Material bodyMat) {
        Node b = new Node(name);
        b.setLocalTranslation(x, baseY, z);

        // Translucent sports bottle cylinder + narrow grip waist + screw cap + drinking spout
        Geometry body = new Geometry(name + "_Body", new Cylinder(8, 12, 0.040f, 0.21f, true));
        body.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        body.setLocalTranslation(0f, 0.105f, 0f);
        body.setMaterial(bodyMat);
        body.setQueueBucket(Bucket.Transparent);
        b.attachChild(body);

        // Subtle rubber grip band + black screw cap
        addCylinderY(b, name + "_Grip", 0.041f, 0.055f, 0f, 0.11f, 0f, mats.rubberGrip);
        addCylinderY(b, name + "_Cap", 0.032f, 0.036f, 0f, 0.228f, 0f, mats.powderCoatedBlack);
        addCylinderY(b, name + "_Spout", 0.014f, 0.025f, 0f, 0.256f, 0f, mats.accentAmber);
        parent.attachChild(b);
    }

    private void addFoldedTowel(Node parent, String name, float x, float baseY, float z, float rotY, Material clothMat) {
        Node t = new Node(name);
        t.setLocalTranslation(x, baseY, z);
        t.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));
        // Double-folded layered microfiber cloth look with rounded fold edge
        addBox(t, name + "_Layer1", 0.30f, 0.018f, 0.22f, 0f, 0.009f, 0f, clothMat);
        addBox(t, name + "_Layer2", 0.28f, 0.018f, 0.20f, 0.006f, 0.026f, 0.005f, clothMat);
        addCylinderX(t, name + "_FoldEdge", 0.017f, 0.29f, 0f, 0.018f, -0.10f, clothMat);
        parent.attachChild(t);
    }

    private void addGymDuffelBag(Node parent, String name, float x, float baseY, float z, float rotY, Material fabricMat) {
        Node bag = new Node(name);
        bag.setLocalTranslation(x, baseY, z);
        bag.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Rounded fabric main duffel body + reinforced black bottom + twin end pockets
        addBox(bag, "BasePad", 0.56f, 0.04f, 0.28f, 0f, 0.02f, 0f, mats.rubberGrip);
        addCylinderX(bag, "MainBody", 0.145f, 0.48f, 0f, 0.155f, 0f, fabricMat);
        addCylinderX(bag, "EndPocketL", 0.135f, 0.06f, -0.27f, 0.15f, 0f, mats.powderCoatedBlack);
        addCylinderX(bag, "EndPocketR", 0.135f, 0.06f, 0.27f, 0.15f, 0f, mats.powderCoatedBlack);
        // Top metallic zipper strip
        addBox(bag, "Zipper", 0.44f, 0.012f, 0.016f, 0f, 0.302f, 0f, mats.polishedChrome);
        // Carry straps & padded grip handle
        addBox(bag, "StrapF", 0.22f, 0.016f, 0.024f, 0f, 0.33f, 0.07f, mats.powderCoatedBlack);
        addBox(bag, "StrapB", 0.22f, 0.016f, 0.024f, 0f, 0.33f, -0.07f, mats.powderCoatedBlack);
        addBox(bag, "StrapSideFL", 0.024f, 0.14f, 0.020f, -0.10f, 0.26f, 0.10f, mats.powderCoatedBlack);
        addBox(bag, "StrapSideFR", 0.024f, 0.14f, 0.020f, 0.10f, 0.26f, 0.10f, mats.powderCoatedBlack);
        parent.attachChild(bag);
    }

    private void addLiveWallClock(Node parent, String name, float x, float y, float z, float rotY, float radius) {
        Node clock = new Node(name);
        clock.setLocalTranslation(x, y, z);
        clock.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Sleek brushed dark aluminum bezel housing
        Geometry bezel = new Geometry(name + "_Bezel", new Cylinder(8, 24, radius + 0.04f, 0.06f, true));
        bezel.setMaterial(mats.anodizedTrim);
        clock.attachChild(bezel);

        // High-res dial face quad
        float dialSize = radius * 2.0f;
        Quad dialQuad = new Quad(dialSize, dialSize);
        Geometry dialGeo = new Geometry(name + "_Dial", dialQuad);
        dialGeo.setLocalTranslation(-radius, -radius, 0.033f);
        dialGeo.setMaterial(mats.clockFace);
        dialGeo.setShadowMode(ShadowMode.Off);
        clock.attachChild(dialGeo);

        // Animated hour, minute, and crimson second hands pivoting around (0, 0, 0.042)
        Node hourPivot = new Node(name + "_Hour");
        hourPivot.setLocalTranslation(0f, 0f, 0.039f);
        addBox(hourPivot, "HBar", 0.024f, radius * 0.52f, 0.008f, 0f, radius * 0.22f, 0f, mats.powderCoatedBlack);
        clock.attachChild(hourPivot);

        Node minPivot = new Node(name + "_Min");
        minPivot.setLocalTranslation(0f, 0f, 0.044f);
        addBox(minPivot, "MBar", 0.018f, radius * 0.74f, 0.008f, 0f, radius * 0.32f, 0f, mats.powderCoatedBlack);
        clock.attachChild(minPivot);

        Node secPivot = new Node(name + "_Sec");
        secPivot.setLocalTranslation(0f, 0f, 0.049f);
        addBox(secPivot, "SBar", 0.009f, radius * 0.80f, 0.006f, 0f, radius * 0.30f, 0f, mats.accentCrimson);
        clock.attachChild(secPivot);

        // Center brass cap pin
        Geometry pin = new Geometry(name + "_Pin", new Cylinder(6, 10, 0.022f, 0.02f, true));
        pin.setLocalTranslation(0f, 0f, 0.046f);
        pin.setMaterial(mats.brushedBrassTrim);
        clock.attachChild(pin);

        clocks.add(new LiveClockRig(hourPivot, minPivot, secPivot));
        parent.attachChild(clock);
    }

    private void addWallAcUnit(Node parent, String name, float x, float y, float z, float rotY) {
        Node ac = new Node(name);
        ac.setLocalTranslation(x, y, z);
        ac.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Sleek commercial matte charcoal-silver indoor split AC unit
        addBox(ac, "Chassis", 1.24f, 0.34f, 0.26f, 0f, 0f, 0f, mats.gunmetalSteel);
        addBox(ac, "FrontFace", 1.20f, 0.24f, 0.02f, 0f, 0.03f, 0.132f, mats.brushedSteel);
        // Dark louver exhaust vent slot along lower front edge
        addBox(ac, "VentSlot", 1.12f, 0.065f, 0.04f, 0f, -0.11f, 0.125f, mats.powderCoatedBlack);
        addBox(ac, "DeflectorBlade", 1.10f, 0.014f, 0.055f, 0f, -0.12f, 0.145f, mats.anodizedTrim);
        // Subtle green/cool status indicator LED
        Geometry led = new Geometry(name + "_Led", new Box(0.025f, 0.008f, 0.008f));
        led.setLocalTranslation(0.48f, -0.02f, 0.144f);
        led.setMaterial(mats.ledCoolAccent);
        led.setShadowMode(ShadowMode.Off);
        ac.attachChild(led);

        parent.attachChild(ac);
    }

    private void addCleaningStation(Node parent, String name, float x, float z, float rotY) {
        Node st = new Node(name);
        st.setLocalTranslation(x, 0f, z);
        st.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Stainless commercial gym wipe dispenser tower + trash chute + disinfectant spray bottle
        addCylinderY(st, "TowerBase", 0.22f, 0.04f, 0f, 0.02f, 0f, mats.powderCoatedBlack);
        addCylinderY(st, "TowerBody", 0.17f, 0.96f, 0f, 0.52f, 0f, mats.brushedSteel);
        addCylinderY(st, "TowerCap", 0.175f, 0.05f, 0f, 1.02f, 0f, mats.powderCoatedBlack);
        // Wipe nozzle + pulled white wipe tissue
        addCylinderY(st, "WipeNozzle", 0.04f, 0.03f, 0f, 1.06f, 0f, mats.anodizedTrim);
        addBox(st, "WipePull", 0.05f, 0.06f, 0.01f, 0f, 1.09f, 0f, mats.towelWhite);
        // Side tray holding sanitizer spray bottle
        addBox(st, "SideTray", 0.14f, 0.02f, 0.14f, 0.22f, 0.72f, 0f, mats.powderCoatedBlack);
        addCylinderY(st, "SprayBottle", 0.042f, 0.16f, 0.22f, 0.81f, 0f, mats.bottleBlueTranslucent);
        addBox(st, "SprayHead", 0.03f, 0.045f, 0.07f, 0.22f, 0.91f, 0.01f, mats.ceramicWhite);

        parent.attachChild(st);
    }

    private void addFunctionalAccessoryRack(Node parent, String name, float x, float z, float rotY) {
        Node rack = new Node(name);
        rack.setLocalTranslation(x, 0f, z);
        rack.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));

        // Vertical steel storage frame for rolled yoga mats, foam rollers, and resistance bands
        addBox(rack, "Base", 1.18f, 0.06f, 0.54f, 0f, 0.03f, 0f, mats.powderCoatedBlack);
        addBox(rack, "PostL", 0.06f, 1.48f, 0.06f, -0.54f, 0.76f, -0.20f, mats.powderCoatedBlack);
        addBox(rack, "PostR", 0.06f, 1.48f, 0.06f, 0.54f, 0.76f, -0.20f, mats.powderCoatedBlack);
        addBox(rack, "TopBar", 1.14f, 0.05f, 0.05f, 0f, 1.46f, -0.20f, mats.gunmetalSteel);
        addBox(rack, "BinRim", 1.14f, 0.04f, 0.48f, 0f, 0.48f, 0.02f, mats.gunmetalSteel);

        // 3 rolled yoga mats standing vertically in bin
        Material[] matCols = {mats.yogaMatTeal, mats.yogaMatCharcoal, mats.yogaMatTeal};
        for (int i = 0; i < 3; i++) {
            addCylinderY(rack, "RolledMat_" + i, 0.075f, 0.68f, -0.34f + i * 0.19f, 0.39f, 0.05f, matCols[i]);
        }
        // 2 ribbed foam rollers
        addCylinderY(rack, "FoamRoller_1", 0.07f, 0.46f, 0.28f, 0.28f, 0.06f, mats.accentAmber);
        addCylinderY(rack, "FoamRoller_2", 0.07f, 0.46f, 0.44f, 0.28f, 0.06f, mats.powderCoatedBlack);

        // Hanging elastic resistance bands from top pegs
        Material[] bandCols = {mats.plateRed25, mats.plateYellow15, mats.plateGreen10};
        for (int i = 0; i < 3; i++) {
            float bx = -0.28f + i * 0.28f;
            addBox(rack, "BandPeg_" + i, 0.025f, 0.025f, 0.14f, bx, 1.46f, -0.12f, mats.polishedChrome);
            addBox(rack, "ResBand_" + i, 0.032f, 0.68f, 0.012f, bx, 1.12f, -0.07f, bandCols[i]);
        }

        parent.attachChild(rack);
    }

    private void addUnrolledGymMat(Node parent, String name, float x, float z, float rotY, Material mat) {
        Node m = new Node(name);
        m.setLocalTranslation(x, 0.018f, z);
        m.setLocalRotation(new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y));
        addBox(m, name + "_Flat", 0.72f, 0.016f, 1.84f, 0f, 0f, 0f, mat);
        // Foam roller resting neatly at the end of the first mat
        addCylinderX(m, name + "_Roller", 0.068f, 0.44f, 0f, 0.076f, -0.78f, mats.powderCoatedBlack);
        parent.attachChild(m);
    }

    private void addSpringCollarPair(Node parent, String name, float x, float baseY, float z) {
        Node c = new Node(name);
        c.setLocalTranslation(x, baseY, z);
        addCylinderY(c, "Collar1", 0.036f, 0.05f, -0.06f, 0.025f, 0f, mats.polishedChrome);
        addCylinderY(c, "Collar2", 0.036f, 0.05f, 0.06f, 0.025f, 0.03f, mats.polishedChrome);
        parent.attachChild(c);
    }

    private void addStainlessWasteBin(Node parent, String name, float x, float z) {
        Node bin = new Node(name);
        bin.setLocalTranslation(x, 0f, z);
        addCylinderY(bin, "BinCan", 0.17f, 0.62f, 0f, 0.31f, 0f, mats.brushedSteel);
        addCylinderY(bin, "BinRim", 0.178f, 0.045f, 0f, 0.62f, 0f, mats.powderCoatedBlack);
        parent.attachChild(bin);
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
