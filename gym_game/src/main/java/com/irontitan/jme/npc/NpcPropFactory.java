package com.irontitan.jme.npc;

import com.irontitan.jme.env.GymMaterialLibrary;
import com.irontitan.jme.env.WeightPlateBuilder;
import com.irontitan.jme.env.WeightPlateBuilder.PlateSpec;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;

/**
 * Shared PBR material library & procedural prop builder for NPC hand-held items:
 * smartphones, protein shaker cups, coffee mugs, high-detail engraved dumbbells,
 * realistic Olympic barbells with embossed plates, and trainer clipboards.
 */
public final class NpcPropFactory {

    private final GymMaterialLibrary gymMats;
    private final Material chromeMat;
    private final Material phoneBodyMat;
    private final Material phoneScreenMat;
    private final Material shakerBodyMat;
    private final Material shakerLidMat;
    private final Material coffeeCupMat;
    private final Material clipboardMat;
    private final Material paperMat;

    public NpcPropFactory(AssetManager assetManager) {
        this(assetManager, new GymMaterialLibrary(assetManager));
    }

    public NpcPropFactory(AssetManager assetManager, GymMaterialLibrary gymMats) {
        this.gymMats = gymMats;
        this.chromeMat = gymMats.polishedChrome;
        this.phoneBodyMat = pbr(assetManager, new ColorRGBA(0.09f, 0.10f, 0.12f, 1f), 0.72f, 0.24f);
        this.phoneScreenMat = unshaded(assetManager, new ColorRGBA(0.45f, 0.72f, 0.95f, 1f));
        this.shakerBodyMat = pbr(assetManager, new ColorRGBA(0.20f, 0.48f, 0.76f, 1f), 0.05f, 0.32f);
        this.shakerLidMat = pbr(assetManager, new ColorRGBA(0.12f, 0.13f, 0.15f, 1f), 0.08f, 0.55f);
        this.coffeeCupMat = pbr(assetManager, new ColorRGBA(0.92f, 0.88f, 0.82f, 1f), 0.04f, 0.26f);
        this.clipboardMat = pbr(assetManager, new ColorRGBA(0.26f, 0.19f, 0.13f, 1f), 0.05f, 0.65f);
        this.paperMat = pbr(assetManager, new ColorRGBA(0.92f, 0.92f, 0.90f, 1f), 0.0f, 0.85f);
    }

    public Node createPhone(String id) {
        Node n = new Node("Phone_" + id);
        Geometry body = new Geometry("Body", new Box(0.036f, 0.072f, 0.006f));
        body.setMaterial(phoneBodyMat);
        n.attachChild(body);
        Geometry screen = new Geometry("Screen", new Box(0.031f, 0.064f, 0.002f));
        screen.setLocalTranslation(0f, 0f, 0.006f);
        screen.setMaterial(phoneScreenMat);
        screen.setShadowMode(ShadowMode.Off);
        n.attachChild(screen);
        n.setShadowMode(ShadowMode.Off);
        return n;
    }

    public Node createShakerCup(String id) {
        Node n = new Node("Shaker_" + id);
        Geometry cup = new Geometry("Cup", new Cylinder(8, 16, 0.038f, 0.18f, true));
        cup.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        cup.setMaterial(shakerBodyMat);
        n.attachChild(cup);
        Geometry lid = new Geometry("Lid", new Cylinder(8, 16, 0.041f, 0.035f, true));
        lid.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        lid.setLocalTranslation(0f, 0.105f, 0f);
        lid.setMaterial(shakerLidMat);
        n.attachChild(lid);
        n.setShadowMode(ShadowMode.Off);
        return n;
    }

    public Node createCoffeeCup(String id) {
        Node n = new Node("Coffee_" + id);
        Geometry cup = new Geometry("Mug", new Cylinder(8, 16, 0.036f, 0.11f, true));
        cup.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        cup.setMaterial(coffeeCupMat);
        n.attachChild(cup);
        Geometry lid = new Geometry("CoffeeLid", new Cylinder(8, 16, 0.039f, 0.018f, true));
        lid.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        lid.setLocalTranslation(0f, 0.062f, 0f);
        lid.setMaterial(shakerLidMat);
        n.attachChild(lid);
        n.setShadowMode(ShadowMode.Off);
        return n;
    }

    public Node createDumbbell(String id) {
        return WeightPlateBuilder.buildDetailedDumbbellX("NpcDB_" + id, 15, 0.060f, 0.048f, 0.14f, gymMats);
    }

    public Node createBarbell(String id) {
        return WeightPlateBuilder.buildOlympicBarbell(
                "NpcBar_" + id, 1.92f,
                new PlateSpec[]{PlateSpec.KG_25, PlateSpec.KG_20},
                gymMats
        );
    }

    public Node createDeadliftBarbell(String id) {
        return WeightPlateBuilder.buildOlympicBarbell(
                "NpcDeadliftBar_" + id, 2.15f,
                new PlateSpec[]{PlateSpec.KG_25, PlateSpec.KG_20, PlateSpec.KG_15},
                gymMats
        );
    }

    public Node createClipboard(String id) {
        // Proportioned leather-bound coach training diary / clipboard with cream log sheet & chrome clip
        Node n = new Node("Clipboard_" + id);
        Geometry board = new Geometry("Board", new Box(0.088f, 0.118f, 0.007f));
        board.setMaterial(clipboardMat);
        n.attachChild(board);
        Geometry paper = new Geometry("Sheet", new Box(0.076f, 0.102f, 0.003f));
        paper.setLocalTranslation(0f, -0.004f, 0.008f);
        paper.setMaterial(paperMat);
        n.attachChild(paper);
        Geometry clip = new Geometry("Clip", new Box(0.036f, 0.013f, 0.010f));
        clip.setLocalTranslation(0f, 0.104f, 0.010f);
        clip.setMaterial(chromeMat);
        n.attachChild(clip);
        n.setShadowMode(ShadowMode.Off);
        return n;
    }

    private void addCylX(Node parent, String name, float radius, float length, float x, Material mat) {
        Geometry geo = new Geometry(name, new Cylinder(8, 10, radius, length, true));
        geo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
        geo.setLocalTranslation(x, 0f, 0f);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private Material pbr(AssetManager am, ColorRGBA color, float metallic, float roughness) {
        Material m = new Material(am, "Common/MatDefs/Light/PBRLighting.j3md");
        m.setColor("BaseColor", color);
        m.setFloat("Metallic", metallic);
        m.setFloat("Roughness", roughness);
        return m;
    }

    private Material unshaded(AssetManager am, ColorRGBA color) {
        Material m = new Material(am, "Common/MatDefs/Misc/Unshaded.j3md");
        m.setColor("Color", color);
        return m;
    }
}
