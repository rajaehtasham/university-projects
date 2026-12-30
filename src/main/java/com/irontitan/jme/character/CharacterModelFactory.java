package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.Accessory;
import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.HairStyle;
import com.irontitan.jme.character.SneakerMeshBuilder.FootBounds;
import com.jme3.anim.Joint;
import com.jme3.anim.SkinningControl;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.SceneGraphVisitor;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;

/**
 * Modular factory that builds independent, GPU-skinned 3D human characters with
 * layered 3D clothing meshes (tracksuits, athletic tops, leggings/trousers),
 * sculpted 3D sneakers, detailed hairstyles, and physically calibrated PBR materials.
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

        Material bodyMat = assets.getBodyMaterial(
                appearance.getBodyType(),
                appearance.getMuscleDefinition(),
                appearance.getSkinTone(),
                appearance.getUpperGarment(),
                appearance.getLowerGarment(),
                appearance.getTopColor(),
                appearance.getBottomColor(),
                appearance.getShoeColor()
        );
        Material hairMat = assets.getHairMaterial(appearance.getHairStyle(), appearance.getHairColor());
        Material eyeMat = assets.getEyeMaterial();

        // Replace main body geometry with foot-tucked mesh so bare toes never clip through 3D sneakers
        Geometry mainBodyGeo = findMainBodyGeometry(bodySpatial);
        if (mainBodyGeo != null) {
            Mesh tucked = assets.getTuckedFootBodyMesh(appearance.getBodyType());
            if (tucked != null) {
                mainBodyGeo.setMesh(tucked.clone());
            }
        }

        applyCharacterMaterials(bodySpatial, bodyMat, hairMat, eyeMat);

        SkinningControl skinning = findSkinningControl(bodySpatial);
        if (skinning != null) {
            // Attach real GPU-skinned 3D upper & lower garments to the exact same Armature parent node
            Node garmentHost = (mainBodyGeo != null && mainBodyGeo.getParent() != null)
                    ? mainBodyGeo.getParent()
                    : (skinning.getSpatial() instanceof Node n ? n : null);

            if (garmentHost != null) {
                attachSkinnedGarments(garmentHost, appearance);
                // Re-bind SkinningControl so it registers the newly attached garment Geometry targets for GPU skinning
                Spatial skinHost = skinning.getSpatial();
                skinHost.removeControl(skinning);
                skinHost.addControl(skinning);
            }

            skinning.getArmature().update();
            attachHairToHead(skinning, appearance, hairMat);
            attachSneakersToFeet(skinning, appearance);
            attachAccessories(skinning, appearance);
        }

        bodySpatial.setShadowMode(ShadowMode.Cast);
        root.attachChild(bodySpatial);

        CharacterAnimationController animController = new CharacterAnimationController(skinning);
        return new CharacterInstance(root, animController, skinning);
    }

    private void attachSkinnedGarments(Node host, CharacterAppearance appearance) {
        Mesh upperMesh = assets.getUpperGarmentMesh(appearance.getBodyType(), appearance.getUpperGarment());
        if (upperMesh != null) {
            Geometry upperGeo = new Geometry("UpperGarment_" + appearance.getUpperGarment().name(), upperMesh);
            upperGeo.setMaterial(assets.getUpperGarmentMaterial(
                    appearance.getUpperGarment(), appearance.getTopColor(), appearance.getTopAccentColor()));
            upperGeo.setShadowMode(ShadowMode.Cast);
            host.attachChild(upperGeo);
        }

        Mesh lowerMesh = assets.getLowerGarmentMesh(appearance.getBodyType(), appearance.getLowerGarment());
        if (lowerMesh != null) {
            Geometry lowerGeo = new Geometry("LowerGarment_" + appearance.getLowerGarment().name(), lowerMesh);
            lowerGeo.setMaterial(assets.getLowerGarmentMaterial(
                    appearance.getLowerGarment(), appearance.getBottomColor(), appearance.getBottomAccentColor()));
            lowerGeo.setShadowMode(ShadowMode.Cast);
            host.attachChild(lowerGeo);
        }
    }

    private void attachSneakersToFeet(SkinningControl skinning, CharacterAppearance appearance) {
        Material upperMat = assets.getSneakerUpperMaterial(appearance.getShoeColor(), appearance.getShoeAccentColor());
        Material midsoleMat = assets.getSneakerMidsoleMaterial();
        Material outsoleMat = assets.getSneakerOutsoleMaterial();
        Material laceMat = assets.getSneakerLaceMaterial(appearance.getShoeAccentColor());

        attachSingleSneaker(skinning, appearance, "foot_l", true, upperMat, midsoleMat, outsoleMat, laceMat);
        attachSingleSneaker(skinning, appearance, "foot_r", false, upperMat, midsoleMat, outsoleMat, laceMat);
    }

    private void attachSingleSneaker(SkinningControl skinning,
                                     CharacterAppearance appearance,
                                     String jointName,
                                     boolean isLeft,
                                     Material upperMat,
                                     Material midsoleMat,
                                     Material outsoleMat,
                                     Material laceMat) {
        Joint footJoint = skinning.getArmature().getJoint(jointName);
        if (footJoint == null) {
            return;
        }
        Node footAttach = skinning.getAttachmentsNode(jointName);
        if (footAttach == null) {
            return;
        }
        Transform invFootRest = footJoint.getModelTransform().invert();
        FootBounds bounds = assets.getFootBounds(appearance.getBodyType(), isLeft);

        Node sneaker = SneakerMeshBuilder.buildSneaker(
                isLeft ? "Sneaker_L" : "Sneaker_R",
                bounds, isLeft, appearance.getShoeStyle(),
                upperMat, midsoleMat, outsoleMat, laceMat
        );
        sneaker.setLocalTransform(invFootRest);
        footAttach.attachChild(sneaker);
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
                    if (matName.contains("Hair") || geoName.contains("Eyebrows") || geoName.equals("Face")) {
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
        Vector3f femaleOffset = (appearance.getBodyType() == BodyType.FEMALE)
                ? new Vector3f(0f, -0.04f, 0f)
                : Vector3f.ZERO;

        HairStyle style = appearance.getHairStyle();
        if (style == HairStyle.ATHLETIC_PONYTAIL) {
            Material tieMat = assets.getAccessoryMaterial("hairtie", appearance.getTopAccentColor(), 0.0f, 0.72f);
            Mesh headSource = assets.getOriginalBodyMesh(appearance.getBodyType());
            Node ponytail = HairMeshBuilder.buildAthleticPonytail(headSource, hairMat, tieMat);
            ponytail.setLocalTransform(invHeadRest);
            headAttach.attachChild(ponytail);
        } else if (style != null && style != HairStyle.NONE) {
            Spatial hair = assets.cloneHairModel(style);
            if (hair != null) {
                applyMaterialAll(hair, hairMat);
                hair.setLocalTransform(invHeadRest);
                float hairOffsetY = computeHairOffsetY(appearance.getBodyType(), style);
                if (hairOffsetY != 0f) {
                    hair.move(0f, hairOffsetY, 0f);
                }
                hair.setShadowMode(ShadowMode.Off);
                headAttach.attachChild(hair);
            }
        }

        if (appearance.hasBeard() && style != HairStyle.BEARD) {
            Spatial beard = assets.cloneHairModel(HairStyle.BEARD);
            if (beard != null) {
                applyMaterialAll(beard, hairMat);
                beard.setLocalTransform(invHeadRest);
                beard.move(femaleOffset);
                beard.setShadowMode(ShadowMode.Off);
                headAttach.attachChild(beard);
            }
        }
    }

    private static float computeHairOffsetY(BodyType bodyType, HairStyle hairStyle) {
        boolean femaleAuthored = (hairStyle == HairStyle.BUNS
                || hairStyle == HairStyle.BUZZED_FEMALE
                || hairStyle == HairStyle.LONG
                || hairStyle == HairStyle.ATHLETIC_PONYTAIL);
        if (bodyType == BodyType.FEMALE && !femaleAuthored) {
            return -0.04f;
        }
        if (bodyType == BodyType.MALE && femaleAuthored) {
            return 0.045f;
        }
        return 0f;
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
                    Geometry belt = new Geometry("LiftingBelt", new Cylinder(12, 12, 0.165f, 0.105f, true));
                    belt.setLocalTranslation(0f, 0.02f, 0f);
                    belt.setMaterial(beltMat);
                    belt.setShadowMode(ShadowMode.Off);
                    pelvis.attachChild(belt);
                }
            }
            case BOXING_GLOVES -> {
                Material gloveMat = assets.getAccessoryMaterial("glove", new ColorRGBA(0.75f, 0.12f, 0.12f, 1f), 0.05f, 0.35f);
                attachToJoint(skinning, "hand_l", "GloveL", new Sphere(10, 10, 0.075f), gloveMat);
                attachToJoint(skinning, "hand_r", "GloveR", new Sphere(10, 10, 0.075f), gloveMat);
            }
            default -> {
                // Keep hands and faces free of primitive placeholder meshes
            }
        }
    }

    private void attachToJoint(SkinningControl skinning, String jointName, String geoName,
                               Mesh mesh, Material mat) {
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

    private Geometry findMainBodyGeometry(Spatial spatial) {
        final Geometry[] best = new Geometry[1];
        final int[] bestVerts = {0};
        spatial.depthFirstTraversal(s -> {
            if (s instanceof Geometry geo && geo.getMesh() != null) {
                int verts = geo.getMesh().getVertexCount();
                if (verts > bestVerts[0]) {
                    bestVerts[0] = verts;
                    best[0] = geo;
                }
            }
        });
        return best[0];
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
