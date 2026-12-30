package com.irontitan.jme.exercise;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Cylinder;

/**
 * Reusable low-poly PBR props (Olympic barbell with plates + pair of dumbbells)
 * attached to character hands or rear shoulders during active exercises.
 */
public class ExerciseProps {

    private final Material chromeMat;
    private final Material rubberMat;
    private final Material redPlateMat;

    private final Node activeBarbell;
    private final Node leftDumbbell;
    private final Node rightDumbbell;

    public ExerciseProps(AssetManager assetManager) {
        this.chromeMat = createPbrMat(assetManager, new ColorRGBA(0.84f, 0.86f, 0.90f, 1f), 0.90f, 0.16f);
        this.rubberMat = createPbrMat(assetManager, new ColorRGBA(0.08f, 0.09f, 0.10f, 1f), 0.02f, 0.82f);
        this.redPlateMat = createPbrMat(assetManager, new ColorRGBA(0.76f, 0.16f, 0.16f, 1f), 0.10f, 0.45f);

        this.activeBarbell = buildBarbell("ActiveBarbell");
        this.leftDumbbell = buildDumbbell("LeftDumbbell");
        this.rightDumbbell = buildDumbbell("RightDumbbell");
    }

    public Node getActiveBarbell() {
        return activeBarbell;
    }

    public Node getLeftDumbbell() {
        return leftDumbbell;
    }

    public Node getRightDumbbell() {
        return rightDumbbell;
    }

    public void detachAll() {
        activeBarbell.removeFromParent();
        leftDumbbell.removeFromParent();
        rightDumbbell.removeFromParent();
    }

    private Node buildBarbell(String name) {
        Node node = new Node(name);
        addCylinderX(node, "BarShaft", 0.022f, 1.75f, 0f, chromeMat);
        addCylinderX(node, "PlateL_Outer", 0.19f, 0.055f, -0.70f, rubberMat);
        addCylinderX(node, "PlateL_Inner", 0.15f, 0.045f, -0.63f, redPlateMat);
        addCylinderX(node, "PlateR_Outer", 0.19f, 0.055f, 0.70f, rubberMat);
        addCylinderX(node, "PlateR_Inner", 0.15f, 0.045f, 0.63f, redPlateMat);
        node.setShadowMode(ShadowMode.Cast);
        return node;
    }

    private Node buildDumbbell(String name) {
        Node node = new Node(name);
        addCylinderX(node, "Handle", 0.018f, 0.24f, 0f, chromeMat);
        addCylinderX(node, "HeadL", 0.072f, 0.055f, -0.10f, rubberMat);
        addCylinderX(node, "HeadR", 0.072f, 0.055f, 0.10f, rubberMat);
        node.setShadowMode(ShadowMode.Cast);
        return node;
    }

    private void addCylinderX(Node parent, String name, float radius, float length, float x, Material mat) {
        Geometry geo = new Geometry(name, new Cylinder(10, 10, radius, length, true));
        geo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
        geo.setLocalTranslation(x, 0f, 0f);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }

    private Material createPbrMat(AssetManager assetManager, ColorRGBA color, float metallic, float roughness) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        mat.setColor("BaseColor", color);
        mat.setFloat("Metallic", metallic);
        mat.setFloat("Roughness", roughness);
        return mat;
    }
}
