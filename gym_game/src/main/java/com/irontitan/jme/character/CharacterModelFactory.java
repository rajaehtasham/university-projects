package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.Accessory;
import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.HairStyle;
import com.irontitan.jme.character.SneakerMeshBuilder.FootBounds;
import com.jme3.anim.Joint;
import com.jme3.anim.SkinningControl;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.SceneGraphVisitor;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;

/**
 * Modular factory that builds independent, GPU-skinned 3D human characters with
 * tailored precision-clipped 3D clothing meshes, sculpted 3D sneakers, natural combed
 * hair & eyebrows, lifelike multi-iris eyes, detailed lifting belts, and full PBR shading.
 */
public class CharacterModelFactory {

    public static final class CharacterInstance {
        private final Node rootNode;
        private final CharacterAnimationController animController;
        private final SkinningControl skinningControl;
        private final CharacterAppearance appearance;
        private final CharacterAssetManager assets;
        private final Geometry mainBodyGeo;
        private final Node garmentHost;
        private Geometry upperGarmentGeo;
        private final Material clothedBodyMat;
        private Material shirtlessBodyMat;

        public CharacterInstance(Node rootNode,
                                 CharacterAnimationController animController,
                                 SkinningControl skinningControl,
                                 CharacterAppearance appearance,
                                 CharacterAssetManager assets,
                                 Geometry mainBodyGeo,
                                 Node garmentHost,
                                 Geometry upperGarmentGeo,
                                 Material clothedBodyMat) {
            this.rootNode = rootNode;
            this.animController = animController;
            this.skinningControl = skinningControl;
            this.appearance = appearance;
            this.assets = assets;
            this.mainBodyGeo = mainBodyGeo;
            this.garmentHost = garmentHost;
            this.upperGarmentGeo = upperGarmentGeo;
            this.clothedBodyMat = clothedBodyMat;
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

        public CharacterAppearance getAppearance() {
            return appearance;
        }

        public Geometry getMainBodyGeo() {
            return mainBodyGeo;
        }

        public Node getGarmentHost() {
            return garmentHost;
        }

        public Geometry getUpperGarmentGeo() {
            return upperGarmentGeo;
        }

        public Material getClothedBodyMat() {
            return clothedBodyMat;
        }

        public Material getOrCreateShirtlessBodyMat() {
            if (shirtlessBodyMat == null && assets != null && appearance != null) {
                shirtlessBodyMat = assets.getShirtlessBodyMaterial(
                        appearance.getBodyType(),
                        appearance.getMuscleDefinition(),
                        appearance.getSkinTone()
                );
            }
            return shirtlessBodyMat;
        }

        /**
         * Safely swaps the upper garment mesh & material on the existing SkinningControl
         * without duplicating meshes or replacing the character model.
         */
        public boolean replaceUpperGarment(CharacterAppearance.UpperGarment newStyle) {
            if (assets == null || appearance == null || garmentHost == null || skinningControl == null || newStyle == null) {
                return false;
            }
            Mesh newMesh = assets.getUpperGarmentMesh(appearance.getBodyType(), newStyle);
            if (newMesh == null) {
                return false;
            }
            if (upperGarmentGeo != null) {
                upperGarmentGeo.removeFromParent();
            }
            Geometry geo = new Geometry("UpperGarment_" + newStyle.name(), newMesh);
            geo.setMaterial(assets.getUpperGarmentMaterial(
                    newStyle, appearance.getTopColor(), appearance.getTopAccentColor()));
            geo.setShadowMode(ShadowMode.Cast);
            garmentHost.attachChild(geo);
            this.upperGarmentGeo = geo;

            // Re-bind SkinningControl cleanly so GPU skinning includes the new upper garment mesh
            Spatial skinHost = skinningControl.getSpatial();
            if (skinHost != null) {
                skinHost.removeControl(skinningControl);
                skinHost.addControl(skinningControl);
            }
            return true;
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
        Material eyebrowMat = assets.getEyebrowMaterial(appearance.getHairColor());
        Material eyeMat = assets.getEyeMaterial(name);

        // Replace main body geometry with foot-tucked mesh so bare toes never clip through 3D sneakers
        Geometry mainBodyGeo = findMainBodyGeometry(bodySpatial);
        if (mainBodyGeo != null) {
            Mesh tucked = assets.getTuckedFootBodyMesh(appearance.getBodyType());
            if (tucked != null) {
                mainBodyGeo.setMesh(tucked.clone());
            }
        }

        applyCharacterMaterials(bodySpatial, bodyMat, eyebrowMat, eyeMat);

        SkinningControl skinning = findSkinningControl(bodySpatial);
        Node garmentHost = null;
        Geometry upperGeo = null;
        if (skinning != null) {
            // Attach precision-clipped GPU-skinned 3D upper & lower garments to the exact same Armature parent node
            garmentHost = (mainBodyGeo != null && mainBodyGeo.getParent() != null)
                    ? mainBodyGeo.getParent()
                    : (skinning.getSpatial() instanceof Node n ? n : null);

            if (garmentHost != null) {
                boolean isHeroPlayer = "Player".equalsIgnoreCase(name);
                upperGeo = attachSkinnedGarments(garmentHost, appearance, isHeroPlayer);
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

        root.attachChild(bodySpatial);

        CharacterAnimationController animController = new CharacterAnimationController(skinning);
        return new CharacterInstance(root, animController, skinning, appearance, assets,
                mainBodyGeo, garmentHost, upperGeo, bodyMat);
    }

    private Geometry attachSkinnedGarments(Node host, CharacterAppearance appearance, boolean heroHighRes) {
        Geometry upperGeo = null;
        Mesh upperMesh = assets.getUpperGarmentMesh(appearance.getBodyType(), appearance.getUpperGarment());
        if (upperMesh != null) {
            upperGeo = new Geometry("UpperGarment_" + appearance.getUpperGarment().name(), upperMesh);
            upperGeo.setMaterial(assets.getUpperGarmentMaterial(
                    appearance.getUpperGarment(), appearance.getTopColor(), appearance.getTopAccentColor(), heroHighRes));
            upperGeo.setShadowMode(ShadowMode.Cast);
            host.attachChild(upperGeo);
        }

        Mesh lowerMesh = assets.getLowerGarmentMesh(appearance.getBodyType(), appearance.getLowerGarment());
        if (lowerMesh != null) {
            Geometry lowerGeo = new Geometry("LowerGarment_" + appearance.getLowerGarment().name(), lowerMesh);
            lowerGeo.setMaterial(assets.getLowerGarmentMaterial(
                    appearance.getLowerGarment(), appearance.getBottomColor(), appearance.getBottomAccentColor(), heroHighRes));
            lowerGeo.setShadowMode(ShadowMode.Cast);
            host.attachChild(lowerGeo);
        }
        return upperGeo;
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

    private void applyCharacterMaterials(Spatial spatial, Material bodyMat, Material eyebrowMat, Material eyeMat) {
        spatial.depthFirstTraversal(new SceneGraphVisitor() {
            @Override
            public void visit(Spatial s) {
                if (s instanceof Geometry geo) {
                    String matName = (geo.getMaterial() != null && geo.getMaterial().getName() != null)
                            ? geo.getMaterial().getName()
                            : "";
                    String geoName = geo.getName() != null ? geo.getName() : "";
                    if (matName.contains("Hair") || geoName.contains("Eyebrows") || geoName.equals("Face")) {
                        geo.setMaterial(eyebrowMat);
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
            Material tieMat = assets.getAccessoryMaterial("hairtie", appearance.getTopAccentColor(), 0.02f, 0.78f);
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
                hair.setShadowMode(ShadowMode.Cast);
                headAttach.attachChild(hair);
            }
        }

        if (appearance.hasBeard() && style != HairStyle.BEARD) {
            Spatial beard = assets.cloneHairModel(HairStyle.BEARD);
            if (beard != null) {
                Material beardMat = assets.getHairMaterial(HairStyle.BEARD, appearance.getHairColor());
                applyMaterialAll(beard, beardMat);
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
                    Node beltGroup = new Node("LiftingBeltGroup");
                    Material leatherMat = assets.getAccessoryMaterial("belt_leather",
                            new ColorRGBA(0.14f, 0.09f, 0.07f, 1f), 0.04f, 0.48f);
                    Material trimMat = assets.getAccessoryMaterial("belt_trim",
                            new ColorRGBA(0.08f, 0.06f, 0.06f, 1f), 0.02f, 0.65f);
                    Material buckleMat = assets.getAccessoryMaterial("belt_buckle",
                            new ColorRGBA(0.84f, 0.86f, 0.90f, 1f), 0.92f, 0.20f);

                    // Sculpted leather powerlifting belt band + top/bottom stitched edging (pelvis local Z is vertical in UE5 rig!)
                    Geometry belt = new Geometry("LiftingBelt", new Cylinder(10, 24, 0.166f, 0.102f, true));
                    belt.setLocalTranslation(0f, 0.02f, 0f);
                    belt.setMaterial(leatherMat);
                    belt.setShadowMode(ShadowMode.Cast);
                    beltGroup.attachChild(belt);

                    Geometry rimTop = new Geometry("BeltRimTop", new Cylinder(6, 24, 0.169f, 0.012f, true));
                    rimTop.setLocalTranslation(0f, 0.02f, 0.048f);
                    rimTop.setMaterial(trimMat);
                    beltGroup.attachChild(rimTop);

                    Geometry rimBot = new Geometry("BeltRimBot", new Cylinder(6, 24, 0.169f, 0.012f, true));
                    rimBot.setLocalTranslation(0f, 0.02f, -0.048f);
                    rimBot.setMaterial(trimMat);
                    beltGroup.attachChild(rimBot);

                    // Brushed steel powerlifting buckle bar centered cleanly on front waist
                    Geometry buckleFrame = new Geometry("BeltBuckle", new Box(0.042f, 0.014f, 0.044f));
                    buckleFrame.setLocalTranslation(0f, -0.162f, 0f);
                    buckleFrame.setMaterial(buckleMat);
                    beltGroup.attachChild(buckleFrame);

                    pelvis.attachChild(beltGroup);
                }
            }
            case BOXING_GLOVES -> {
                Material gloveMat = assets.getAccessoryMaterial("glove", new ColorRGBA(0.72f, 0.11f, 0.11f, 1f), 0.04f, 0.36f);
                Material cuffMat = assets.getAccessoryMaterial("glove_cuff", new ColorRGBA(0.12f, 0.12f, 0.14f, 1f), 0.02f, 0.72f);
                attachSculptedBoxingGlove(skinning, "hand_l", "GloveL", gloveMat, cuffMat);
                attachSculptedBoxingGlove(skinning, "hand_r", "GloveR", gloveMat, cuffMat);
            }
            default -> {
                // Keep hands and faces free of primitive placeholder meshes
            }
        }
    }

    private void attachSculptedBoxingGlove(SkinningControl skinning, String jointName, String name,
                                           Material gloveMat, Material cuffMat) {
        Node attach = skinning.getAttachmentsNode(jointName);
        if (attach == null) {
            return;
        }
        Node glove = new Node(name);
        Geometry mitt = new Geometry(name + "_Mitt", new Sphere(14, 16, 0.068f));
        mitt.setLocalScale(0.86f, 1.25f, 0.92f);
        mitt.setLocalTranslation(0f, 0.045f, 0f);
        mitt.setMaterial(gloveMat);
        mitt.setShadowMode(ShadowMode.Cast);
        glove.attachChild(mitt);

        Geometry cuff = new Geometry(name + "_Cuff", new Cylinder(8, 16, 0.048f, 0.065f, true));
        cuff.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        cuff.setLocalTranslation(0f, -0.025f, 0f);
        cuff.setMaterial(cuffMat);
        glove.attachChild(cuff);
        attach.attachChild(glove);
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
