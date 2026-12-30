package com.irontitan.jme;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;

/**
 * Low-poly muscular humanoid placeholder model (body, head, arms, legs).
 * Will be replaced by a Mixamo character in Step 4.
 */
public class PlayerModel {

    private final Node root = new Node("PlayerModel");
    private final Node leftArmPivot = new Node("LeftArmPivot");
    private final Node rightArmPivot = new Node("RightArmPivot");
    private final Node leftLegPivot = new Node("LeftLegPivot");
    private final Node rightLegPivot = new Node("RightLegPivot");
    private final Quaternion rotScratch = new Quaternion();

    public PlayerModel(AssetManager assetManager) {
        Material skinMat = createMat(assetManager, new ColorRGBA(0.84f, 0.64f, 0.50f, 1f));
        Material tankMat = createMat(assetManager, new ColorRGBA(0.86f, 0.24f, 0.16f, 1f));
        Material shortsMat = createMat(assetManager, new ColorRGBA(0.14f, 0.16f, 0.20f, 1f));
        Material shoeMat = createMat(assetManager, new ColorRGBA(0.90f, 0.90f, 0.92f, 1f));
        Material hairMat = createMat(assetManager, new ColorRGBA(0.12f, 0.10f, 0.10f, 1f));

        // Legs (y = 0.0 .. 0.78)
        buildLeg(leftLegPivot, -0.14f, shortsMat, skinMat, shoeMat);
        buildLeg(rightLegPivot, 0.14f, shortsMat, skinMat, shoeMat);
        root.attachChild(leftLegPivot);
        root.attachChild(rightLegPivot);

        // Pelvis / Waist + Broad Muscular Torso (V-taper)
        addBox(root, "Waist", 0.42f, 0.22f, 0.24f, 0f, 0.86f, 0f, shortsMat);
        addBox(root, "Chest", 0.58f, 0.44f, 0.30f, 0f, 1.18f, 0f, tankMat);
        addBox(root, "Shoulders", 0.68f, 0.16f, 0.30f, 0f, 1.36f, 0f, tankMat);

        // Neck & Head
        addBox(root, "Neck", 0.16f, 0.10f, 0.16f, 0f, 1.46f, 0f, skinMat);
        addBox(root, "Head", 0.26f, 0.28f, 0.26f, 0f, 1.63f, 0f, skinMat);
        addBox(root, "Hair", 0.27f, 0.09f, 0.27f, 0f, 1.76f, -0.01f, hairMat);

        // Muscular Arms (pivoting at shoulder y = 1.34)
        buildArm(leftArmPivot, -0.42f, skinMat);
        buildArm(rightArmPivot, 0.42f, skinMat);
        root.attachChild(leftArmPivot);
        root.attachChild(rightArmPivot);
    }

    private void buildLeg(Node pivot, float offsetX, Material shortsMat, Material skinMat, Material shoeMat) {
        pivot.setLocalTranslation(offsetX, 0.78f, 0f);
        addBox(pivot, "Thigh", 0.20f, 0.34f, 0.22f, 0f, -0.17f, 0f, shortsMat);
        addBox(pivot, "Calf", 0.16f, 0.34f, 0.18f, 0f, -0.50f, 0f, skinMat);
        addBox(pivot, "Shoe", 0.18f, 0.10f, 0.28f, 0f, -0.73f, 0.04f, shoeMat);
    }

    private void buildArm(Node pivot, float offsetX, Material skinMat) {
        pivot.setLocalTranslation(offsetX, 1.34f, 0f);
        addBox(pivot, "Bicep", 0.18f, 0.28f, 0.18f, 0f, -0.14f, 0f, skinMat);
        addBox(pivot, "Forearm", 0.15f, 0.26f, 0.15f, 0f, -0.41f, 0f, skinMat);
    }

    public void updateVisual(PlayerController player, boolean firstPerson) {
        root.setLocalTranslation(player.getPosition());
        rotScratch.fromAngleAxis(player.getFacingYaw(), Vector3f.UNIT_Y);
        root.setLocalRotation(rotScratch);

        root.setCullHint(firstPerson ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);

        float swing = player.isMoving() ? FastMath.sin(player.getWalkCycle()) * 0.55f : 0f;
        leftLegPivot.setLocalRotation(new Quaternion().fromAngleAxis(swing, Vector3f.UNIT_X));
        rightLegPivot.setLocalRotation(new Quaternion().fromAngleAxis(-swing, Vector3f.UNIT_X));
        leftArmPivot.setLocalRotation(new Quaternion().fromAngleAxis(-swing * 0.8f, Vector3f.UNIT_X));
        rightArmPivot.setLocalRotation(new Quaternion().fromAngleAxis(swing * 0.8f, Vector3f.UNIT_X));
    }

    public Node getNode() {
        return root;
    }

    private void addBox(Node parent, String name, float w, float h, float d,
                        float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Box(w * 0.5f, h * 0.5f, d * 0.5f));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private Material createMat(AssetManager assetManager, ColorRGBA color) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", color);
        mat.setColor("Ambient", color.mult(0.8f));
        mat.setColor("Specular", new ColorRGBA(0.08f, 0.08f, 0.08f, 1f));
        mat.setFloat("Shininess", 8f);
        return mat;
    }
}
