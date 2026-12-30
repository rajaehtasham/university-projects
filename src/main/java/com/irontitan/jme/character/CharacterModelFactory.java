package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.Accessory;
import com.irontitan.jme.character.CharacterAppearance.HairStyle;
import com.jme3.anim.Joint;
import com.jme3.anim.SkinningControl;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Transform;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.SceneGraphVisitor;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Sphere;

/**
 * Factory that builds independent, rigged 3D human character instances from shared assets.
 */
public class CharacterModelFactory {

    public static final class CharacterInstance {
        private final Node rootNode;
        private final CharacterAnimationController animController;
        private final SkinningControl skinningControl;

        public CharacterInstance(Node rootNode,
                                 CharacterAnimationController animController,
                                 SkinningControl skinningControl) {
            this.rootNode = rootNode;
            this.animController = animController;
            this.skinningControl = skinningControl;
        }

        public Node getRootNode() {
            return rootNode;
        }

        public CharacterAnimationController getAnimController() {
            return animController;
        }

        public SkinningControl getSkinningControl() {
            return skinningControl;
        }
    }

    private final CharacterAssetManager assets;

    public CharacterModelFactory(CharacterAssetManager assets) {
        this.assets = assets;
    }

    public CharacterInstance createCharacter(String name, CharacterAppearance appearance) {
        Node root = new Node("Char_" + name);

        Spatial bodySpatial = assets.cloneBaseBody(appearance.getBodyType());
        bodySpatial.setLocalScale(appearance.getHeightScale());

        Mesh bodyMesh = findMainBodyMesh(bodySpatial);
        Material bodyMat = assets.getBodyMaterial(
                bodyMesh,
                appearance.getBodyType(),
                appearance.getSkinTone(),
                appearance.getOutfitStyle(),
                appearance.getTopColor(),
                appearance.getBottomColor(),
                appearance.getShoeColor()
        );
        Material hairMat = assets.getHairMaterial(appearance.getHairStyle(), appearance.getHairColor());
        Material eyeMat = assets.getEyeMaterial();

        applyCharacterMaterials(bodySpatial, bodyMat, hairMat, eyeMat);

        SkinningControl skinning = findSkinningControl(bodySpatial);
        if (skinning != null) {
            // Ensure rest pose transforms are initialized before querying Head rest transform
            skinning.getArmature().update();
            attachHairToHead(skinning, appearance, hairMat);
            attachAccessories(skinning, appearance);
        }

        bodySpatial.setShadowMode(ShadowMode.Cast);
        root.attachChild(bodySpatial);

        CharacterAnimationController animController = new CharacterAnimationController(skinning);
        return new CharacterInstance(root, animController, skinning);
    }

    private void applyCharacterMaterials(Spatial spatial, Material bodyMat, Material hairMat, Material eyeMat) {
        spatial.depthFirstTraversal(new SceneGraphVisitor() {
            @Override
            public void visit(Spatial s) {
                if (s instanceof Geometry geo) {
                    String matName = (geo.getMaterial() != null && geo.getMaterial().getName() != null)
                            ? geo.getMaterial().getName()
                            : "";
                    String geoName = geo.getName() != null ? geo.getName() : "";
                    if (matName.contains("Hair") || geoName.contains("Eyebrows")) {
                        geo.setMaterial(hairMat);
                        geo.setShadowMode(ShadowMode.Off);
                    } else if (matName.contains("Eye") || geoName.equals("Eyes") || geoName.equals("Face.001")) {
                        geo.setMaterial(eyeMat);
                        geo.setShadowMode(ShadowMode.Off);
                    } else {
                        geo.setMaterial(bodyMat);
                        geo.setShadowMode(ShadowMode.Cast);
                    }
                }
            }
        });
    }

    private void attachHairToHead(SkinningControl skinning, CharacterAppearance appearance, Material hairMat) {
        Joint headJoint = skinning.getArmature().getJoint("Head");
        if (headJoint == null) {
            return;
        }
        Node headAttach = skinning.getAttachmentsNode("Head");
        Transform invHeadRest = headJoint.getModelTransform().invert();

        if (appearance.getHairStyle() != null && appearance.getHairStyle() != HairStyle.NONE) {
            Spatial hair = assets.cloneHairModel(appearance.getHairStyle());
            if (hair != null) {
                applyMaterialAll(hair, hairMat);
                hair.setLocalTransform(invHeadRest);
                hair.setShadowMode(ShadowMode.Off);
                headAttach.attachChild(hair);
            }
        }

        if (appearance.hasBeard() && appearance.getHairStyle() != HairStyle.BEARD) {
            Spatial beard = assets.cloneHairModel(HairStyle.BEARD);
            if (beard != null) {
                applyMaterialAll(beard, hairMat);
                beard.setLocalTransform(invHeadRest);
                beard.setShadowMode(ShadowMode.Off);
                headAttach.attachChild(beard);
            }
        }
    }

    private void attachAccessories(SkinningControl skinning, CharacterAppearance appearance) {
        Accessory acc = appearance.getAccessory();
        if (acc == null || acc == Accessory.NONE) {
            return;
        }

        switch (acc) {
            case LIFTING_BELT -> {
                Node pelvis = skinning.getAttachmentsNode("pelvis");
                if (pelvis != null) {
                    Material beltMat = assets.getAccessoryMaterial("belt", new ColorRGBA(0.14f, 0.10f, 0.08f, 1f), 0.1f, 0.45f);
                    Geometry belt = new Geometry("LiftingBelt", new Box(0.17f, 0.07f, 0.13f));
                    belt.setMaterial(beltMat);
                    belt.setShadowMode(ShadowMode.Off);
                    pelvis.attachChild(belt);
                }
            }
            case BOXING_GLOVES -> {
                Material gloveMat = assets.getAccessoryMaterial("glove", new ColorRGBA(0.75f, 0.12f, 0.12f, 1f), 0.05f, 0.35f);
                attachToJoint(skinning, "hand_l", "GloveL", new Sphere(8, 8, 0.085f), gloveMat);
                attachToJoint(skinning, "hand_r", "GloveR", new Sphere(8, 8, 0.085f), gloveMat);
            }
            case WRIST_WRAPS -> {
                Material wrapMat = assets.getAccessoryMaterial("wrap", new ColorRGBA(0.88f, 0.25f, 0.15f, 1f), 0.0f, 0.70f);
                attachToJoint(skinning, "hand_l", "WrapL", new Box(0.05f, 0.045f, 0.05f), wrapMat);
                attachToJoint(skinning, "hand_r", "WrapR", new Box(0.05f, 0.045f, 0.05f), wrapMat);
            }
            case HEADBAND -> {
                Node head = skinning.getAttachmentsNode("Head");
                if (head != null) {
                    Material bandMat = assets.getAccessoryMaterial("headband", new ColorRGBA(0.16f, 0.72f, 0.68f, 1f), 0.0f, 0.75f);
                    Geometry band = new Geometry("Headband", new Box(0.095f, 0.025f, 0.105f));
                    band.setLocalTranslation(0f, 0.10f, 0.01f);
                    band.setMaterial(bandMat);
                    band.setShadowMode(ShadowMode.Off);
                    head.attachChild(band);
                }
            }
            case GYM_CAP -> {
                Node head = skinning.getAttachmentsNode("Head");
                if (head != null) {
                    Material capMat = assets.getAccessoryMaterial("cap", new ColorRGBA(0.14f, 0.18f, 0.26f, 1f), 0.0f, 0.65f);
                    Geometry crown = new Geometry("CapCrown", new Box(0.095f, 0.045f, 0.105f));
                    crown.setLocalTranslation(0f, 0.135f, 0.0f);
                    crown.setMaterial(capMat);
                    crown.setShadowMode(ShadowMode.Off);
                    Geometry visor = new Geometry("CapVisor", new Box(0.09f, 0.012f, 0.075f));
                    visor.setLocalTranslation(0f, 0.105f, 0.11f);
                    visor.setMaterial(capMat);
                    visor.setShadowMode(ShadowMode.Off);
                    head.attachChild(crown);
                    head.attachChild(visor);
                }
            }
            default -> {}
        }
    }

    private void attachToJoint(SkinningControl skinning, String jointName, String geoName,
                               com.jme3.scene.Mesh mesh, Material mat) {
        Node attach = skinning.getAttachmentsNode(jointName);
        if (attach != null) {
            Geometry geo = new Geometry(geoName, mesh);
            geo.setMaterial(mat);
            geo.setShadowMode(ShadowMode.Off);
            attach.attachChild(geo);
        }
    }

    private void applyMaterialAll(Spatial spatial, Material mat) {
        spatial.depthFirstTraversal(s -> {
            if (s instanceof Geometry geo) {
                geo.setMaterial(mat);
            }
        });
    }

    private Mesh findMainBodyMesh(Spatial spatial) {
        final Mesh[] result = new Mesh[1];
        spatial.depthFirstTraversal(s -> {
            if (s instanceof Geometry geo && result[0] == null) {
                String geoName = geo.getName() != null ? geo.getName() : "";
                if (!geoName.contains("Eye") && !geoName.equals("Face") && !geoName.equals("Face.001")) {
                    result[0] = geo.getMesh();
                }
            }
        });
        return result[0];
    }

    private SkinningControl findSkinningControl(Spatial spatial) {
        SkinningControl found = spatial.getControl(SkinningControl.class);
        if (found != null) {
            return found;
        }
        if (spatial instanceof Node node) {
            for (Spatial child : node.getChildren()) {
                found = findSkinningControl(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
