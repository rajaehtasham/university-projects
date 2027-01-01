package com.irontitan.jme.cafe;

import com.irontitan.jme.env.GymMaterialLibrary;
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
import com.jme3.scene.shape.Cylinder;

import java.util.EnumMap;
import java.util.Map;

/**
 * Builds realistic 3D hand-held drink props for each CafeDrinkType
 * (protein shaker cups, banana smoothie with straw, ceramic coffee cup, translucent water bottle,
 * and metallic energy drink can) sized accurately to fit cleanly in a human character's palm.
 */
public final class CafePropFactory {

    private final AssetManager assetManager;
    private final Map<CafeDrinkType, Node> cachedProps = new EnumMap<>(CafeDrinkType.class);

    public CafePropFactory(AssetManager assetManager) {
        this.assetManager = assetManager;
    }

    public Node getOrCreateProp(CafeDrinkType type) {
        return cachedProps.computeIfAbsent(type, this::buildDrinkNode);
    }

    private Node buildDrinkNode(CafeDrinkType type) {
        Node n = new Node("CafeDrink_" + type.name());
        Material mainMat = type.getVesselShape() == CafeDrinkType.VesselShape.WATER_BOTTLE
                ? GymMaterialLibrary.pbrTransparent(assetManager, type.getPrimaryColor(), 0.04f, 0.14f)
                : GymMaterialLibrary.pbr(assetManager, type.getPrimaryColor(),
                type.getVesselShape() == CafeDrinkType.VesselShape.ENERGY_CAN ? 0.85f : 0.08f,
                type.getVesselShape() == CafeDrinkType.VesselShape.ENERGY_CAN ? 0.22f : 0.34f);
        Material accentMat = GymMaterialLibrary.pbr(assetManager, type.getAccentColor(), 0.22f, 0.40f);
        Material lidBlack = GymMaterialLibrary.pbr(assetManager, new ColorRGBA(0.11f, 0.12f, 0.14f, 1f), 0.10f, 0.50f);
        Material chrome = GymMaterialLibrary.pbr(assetManager, new ColorRGBA(0.88f, 0.90f, 0.93f, 1f), 0.94f, 0.14f);

        switch (type.getVesselShape()) {
            case SHAKER -> {
                addCylY(n, "ShakerCup", 0.038f, 0.175f, 0f, 0.02f, 0f, mainMat, false);
                addCylY(n, "ShakerBand", 0.0395f, 0.032f, 0f, 0.03f, 0f, accentMat, false);
                addCylY(n, "ShakerLid", 0.042f, 0.032f, 0f, 0.118f, 0f, lidBlack, false);
                addCylY(n, "ShakerSpout", 0.012f, 0.026f, 0f, 0.142f, 0.016f, accentMat, false);
            }
            case SMOOTHIE_CUP -> {
                addCylY(n, "CupBody", 0.037f, 0.165f, 0f, 0.02f, 0f, mainMat, false);
                addCylY(n, "CupDomeLid", 0.039f, 0.022f, 0f, 0.108f, 0f, chrome, false);
                addCylY(n, "Straw", 0.0045f, 0.085f, 0f, 0.145f, 0f, accentMat, false);
            }
            case COFFEE_CUP -> {
                addCylY(n, "CoffeeCup", 0.036f, 0.125f, 0f, 0.015f, 0f, mainMat, false);
                addCylY(n, "CoffeeSleeve", 0.038f, 0.048f, 0f, 0.015f, 0f, accentMat, false);
                addCylY(n, "CoffeeLid", 0.039f, 0.020f, 0f, 0.084f, 0f, lidBlack, false);
            }
            case WATER_BOTTLE -> {
                addCylY(n, "WaterBody", 0.035f, 0.190f, 0f, 0.02f, 0f, mainMat, true);
                addCylY(n, "WaterLabel", 0.036f, 0.055f, 0f, 0.025f, 0f, accentMat, false);
                addCylY(n, "WaterCap", 0.019f, 0.026f, 0f, 0.125f, 0f, lidBlack, false);
            }
            case ENERGY_CAN -> {
                addCylY(n, "CanBody", 0.030f, 0.148f, 0f, 0.015f, 0f, mainMat, false);
                addCylY(n, "CanStripe", 0.0308f, 0.034f, 0f, 0.032f, 0f, accentMat, false);
                addCylY(n, "CanTopRim", 0.028f, 0.010f, 0f, 0.092f, 0f, chrome, false);
            }
        }
        n.setShadowMode(ShadowMode.Off);
        return n;
    }

    private void addCylY(Node parent, String name, float radius, float height,
                         float x, float y, float z, Material mat, boolean transparent) {
        Geometry geo = new Geometry(name, new Cylinder(8, 16, radius, height, true));
        geo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        if (transparent) {
            geo.setQueueBucket(Bucket.Transparent);
        }
        parent.attachChild(geo);
    }
}
