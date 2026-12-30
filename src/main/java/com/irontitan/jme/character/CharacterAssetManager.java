package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.HairStyle;
import com.irontitan.jme.character.CharacterAppearance.LowerGarment;
import com.irontitan.jme.character.CharacterAppearance.MuscleDefinition;
import com.irontitan.jme.character.CharacterAppearance.SkinTone;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.irontitan.jme.character.GarmentTextureGenerator.PbrTextureSet;
import com.irontitan.jme.character.GymClothingTextureBaker.BakedTextures;
import com.irontitan.jme.character.SneakerMeshBuilder.FootBounds;
import com.jme3.asset.AssetManager;
import com.jme3.asset.TextureKey;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Spatial;
import com.jme3.texture.Texture;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Shared modular asset cache for rigged base bodies, GPU-skinned 3D garment meshes,
 * sculpted 3D sneakers, hairstyles, and physically calibrated OpenGL-normal PBR materials.
 */
public class CharacterAssetManager {

    private final AssetManager assetManager;

    private final Map<BodyType, Spatial> baseBodyCache = new EnumMap<>(BodyType.class);
    private final Map<BodyType, Mesh> originalBodyMeshCache = new EnumMap<>(BodyType.class);
    private final Map<BodyType, Mesh> tuckedBodyMeshCache = new EnumMap<>(BodyType.class);
    private final Map<String, Mesh> upperGarmentMeshCache = new HashMap<>();
    private final Map<String, Mesh> lowerGarmentMeshCache = new HashMap<>();
    private final Map<String, FootBounds> footBoundsCache = new HashMap<>();
    private final Map<HairStyle, Spatial> hairCache = new EnumMap<>(HairStyle.class);

    private final Map<String, Texture> textureCache = new HashMap<>();
    private final Map<String, Material> bodyMaterialCache = new HashMap<>();
    private final Map<String, Material> garmentMaterialCache = new HashMap<>();
    private final Map<String, Material> sneakerMaterialCache = new HashMap<>();
    private final Map<String, Material> hairMaterialCache = new HashMap<>();
    private final Map<String, Material> accessoryMaterialCache = new HashMap<>();

    public CharacterAssetManager(AssetManager assetManager) {
        this.assetManager = assetManager;
    }

    public Spatial cloneBaseBody(BodyType bodyType) {
        Spatial template = getBaseBodyTemplate(bodyType);
        return template.clone(false);
    }

    private Spatial getBaseBodyTemplate(BodyType bodyType) {
        return baseBodyCache.computeIfAbsent(bodyType, type -> {
            String path = (type == BodyType.FEMALE)
                    ? "Models/Characters/Superhero_Female_FullBody.gltf"
                    : "Models/Characters/Superhero_Male_FullBody.gltf";
            return assetManager.loadModel(path);
        });
    }

    public Mesh getOriginalBodyMesh(BodyType bodyType) {
        return originalBodyMeshCache.computeIfAbsent(bodyType, type -> findMainBodyMesh(getBaseBodyTemplate(type)));
    }

    public Mesh getTuckedFootBodyMesh(BodyType bodyType) {
        return tuckedBodyMeshCache.computeIfAbsent(bodyType, type -> {
            Mesh orig = getOriginalBodyMesh(type);
            return orig != null ? SkinnedGarmentBuilder.createTuckedFootBodyMesh(orig) : null;
        });
    }

    public Mesh getUpperGarmentMesh(BodyType bodyType, UpperGarment style) {
        String key = bodyType.name() + "_" + style.name();
        Mesh template = upperGarmentMeshCache.computeIfAbsent(key, k -> {
            Mesh orig = getOriginalBodyMesh(bodyType);
            return orig != null ? SkinnedGarmentBuilder.buildUpperGarmentMesh(orig, bodyType, style) : null;
        });
        return template != null ? template.clone() : null;
    }

    public Mesh getLowerGarmentMesh(BodyType bodyType, LowerGarment style) {
        String key = bodyType.name() + "_" + style.name();
        Mesh template = lowerGarmentMeshCache.computeIfAbsent(key, k -> {
            Mesh orig = getOriginalBodyMesh(bodyType);
            return orig != null ? SkinnedGarmentBuilder.buildLowerGarmentMesh(orig, bodyType, style) : null;
        });
        return template != null ? template.clone() : null;
    }

    public FootBounds getFootBounds(BodyType bodyType, boolean isLeft) {
        String key = bodyType.name() + "_" + (isLeft ? "L" : "R");
        return footBoundsCache.computeIfAbsent(key, k ->
                SneakerMeshBuilder.measureFootBounds(getOriginalBodyMesh(bodyType), isLeft));
    }

    public Spatial cloneHairModel(HairStyle style) {
        if (style == null || style == HairStyle.NONE || style.getAssetPath() == null) {
            return null;
        }
        Spatial template = hairCache.computeIfAbsent(style, s -> assetManager.loadModel(s.getAssetPath()));
        return template.clone(false);
    }

    public Material getBodyMaterial(BodyType bodyType,
                                    MuscleDefinition muscleDef,
                                    SkinTone skinTone,
                                    UpperGarment upperStyle,
                                    LowerGarment lowerStyle,
                                    ColorRGBA topColor,
                                    ColorRGBA bottomColor,
                                    ColorRGBA shoeColor) {
        String key = bodyType.name() + "_" + muscleDef.name() + "_" + skinTone.name();

        return bodyMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");

            Mesh origMesh = getOriginalBodyMesh(bodyType);
            BakedTextures baked = GymClothingTextureBaker.bakeCharacterSkinAndUnderlayer(
                    origMesh, bodyType, skinTone
            );

            String normalPath = (bodyType == BodyType.FEMALE)
                    ? "Models/Characters/T_Superhero_Female_Normal.png"
                    : "Models/Characters/T_Superhero_Male_Normal.png";

            mat.setTexture("BaseColorMap", baked.baseColorMap);
            mat.setTexture("NormalMap", loadGltfTexture(normalPath));
            mat.setFloat("NormalType", 1.0f); // OpenGL (+Y) normal map from Unity/Godot pack!
            mat.setFloat("NormalScale", muscleDef.getNormalIntensity());
            mat.setTexture("RoughnessMap", baked.roughnessMap);
            mat.setColor("BaseColor", ColorRGBA.White);
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 1.0f);
            mat.setBoolean("UseSpecularAA", true);
            return mat;
        });
    }

    public Material getUpperGarmentMaterial(UpperGarment style, ColorRGBA primary, ColorRGBA accent) {
        String key = "UP_" + style.name() + "_" + colorKey(primary) + "_" + colorKey(accent);
        return garmentMaterialCache.computeIfAbsent(key, k -> {
            PbrTextureSet tex = GarmentTextureGenerator.createUpperGarmentTextures(style, primary, accent);
            return buildGarmentMaterial(tex);
        });
    }

    public Material getLowerGarmentMaterial(LowerGarment style, ColorRGBA primary, ColorRGBA accent) {
        String key = "LOW_" + style.name() + "_" + colorKey(primary) + "_" + colorKey(accent);
        return garmentMaterialCache.computeIfAbsent(key, k -> {
            PbrTextureSet tex = GarmentTextureGenerator.createLowerGarmentTextures(style, primary, accent);
            return buildGarmentMaterial(tex);
        });
    }

    private Material buildGarmentMaterial(PbrTextureSet tex) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        mat.setTexture("BaseColorMap", tex.baseColorMap);
        mat.setTexture("NormalMap", tex.normalMap);
        mat.setFloat("NormalType", 1.0f);
        mat.setFloat("NormalScale", 1.0f);
        mat.setTexture("MetallicRoughnessMap", tex.metallicRoughnessMap);
        mat.setColor("BaseColor", ColorRGBA.White);
        mat.setFloat("Metallic", 1.0f);
        mat.setFloat("Roughness", 1.0f);
        mat.setBoolean("UseSpecularAA", true);
        mat.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
        return mat;
    }

    public Material getSneakerUpperMaterial(ColorRGBA primary, ColorRGBA accent) {
        String key = "SNK_UP_" + colorKey(primary) + "_" + colorKey(accent);
        return sneakerMaterialCache.computeIfAbsent(key, k -> {
            PbrTextureSet tex = GarmentTextureGenerator.createSneakerUpperTextures(primary, accent);
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setTexture("BaseColorMap", tex.baseColorMap);
            mat.setTexture("NormalMap", tex.normalMap);
            mat.setFloat("NormalType", 1.0f);
            mat.setFloat("NormalScale", 1.15f);
            mat.setTexture("MetallicRoughnessMap", tex.metallicRoughnessMap);
            mat.setColor("BaseColor", ColorRGBA.White);
            mat.setFloat("Metallic", 1.0f);
            mat.setFloat("Roughness", 1.0f);
            mat.setBoolean("UseSpecularAA", true);
            return mat;
        });
    }

    public Material getSneakerMidsoleMaterial() {
        return sneakerMaterialCache.computeIfAbsent("SNK_MIDSOLE", k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", new ColorRGBA(0.92f, 0.93f, 0.94f, 1f));
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.72f);
            return mat;
        });
    }

    public Material getSneakerOutsoleMaterial() {
        return sneakerMaterialCache.computeIfAbsent("SNK_OUTSOLE", k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", new ColorRGBA(0.11f, 0.12f, 0.14f, 1f));
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.88f);
            return mat;
        });
    }

    public Material getSneakerLaceMaterial(ColorRGBA accent) {
        String key = "SNK_LACE_" + colorKey(accent);
        return sneakerMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", accent);
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.82f);
            return mat;
        });
    }

    public Material getHairMaterial(HairStyle style, ColorRGBA hairColor) {
        boolean useHair2 = (style == HairStyle.LONG || style == HairStyle.BUNS
                || style == HairStyle.BUZZED_FEMALE || style == HairStyle.ATHLETIC_PONYTAIL);
        // Compensate for T_Hair_*_BaseColor mid-grey (~0.55) so sculpted strands read naturally
        ColorRGBA calibrated = new ColorRGBA(
                Math.min(1f, hairColor.r * 1.38f + 0.04f),
                Math.min(1f, hairColor.g * 1.38f + 0.03f),
                Math.min(1f, hairColor.b * 1.38f + 0.02f),
                1f
        );
        String key = (useHair2 ? "H2_" : "H1_") + colorKey(calibrated);
        return hairMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            String baseTex = useHair2 ? "Models/Hairstyles/T_Hair_2_BaseColor.png" : "Models/Hairstyles/T_Hair_1_BaseColor.png";
            String normTex = useHair2 ? "Models/Hairstyles/T_Hair_2_Normal.png" : "Models/Hairstyles/T_Hair_1_Normal.png";
            Texture baseMap = loadGltfTexture(baseTex);
            baseMap.setWrap(Texture.WrapMode.Repeat);
            Texture normMap = loadGltfTexture(normTex);
            normMap.setWrap(Texture.WrapMode.Repeat);
            mat.setTexture("BaseColorMap", baseMap);
            mat.setTexture("NormalMap", normMap);
            mat.setFloat("NormalType", 1.0f); // OpenGL (+Y) normal map!
            mat.setFloat("NormalScale", 1.15f);
            mat.setColor("BaseColor", calibrated);
            mat.setFloat("Metallic", 0.04f);
            mat.setFloat("Roughness", 0.46f);
            mat.setBoolean("UseSpecularAA", true);
            mat.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
            return mat;
        });
    }

    public Material getEyeMaterial() {
        return accessoryMaterialCache.computeIfAbsent("EYE_BROWN", k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setTexture("BaseColorMap", loadGltfTexture("Models/Characters/T_Eye_Brown.png"));
            mat.setTexture("NormalMap", loadGltfTexture("Models/Characters/T_Eye_Normal.png"));
            mat.setFloat("NormalType", 1.0f);
            mat.setColor("BaseColor", ColorRGBA.White);
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.14f);
            return mat;
        });
    }

    private Texture loadGltfTexture(String path) {
        return textureCache.computeIfAbsent(path, p -> assetManager.loadTexture(new TextureKey(p, false)));
    }

    public Material getAccessoryMaterial(String name, ColorRGBA color, float metallic, float roughness) {
        String key = name + "_" + colorKey(color);
        return accessoryMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", color);
            mat.setFloat("Metallic", metallic);
            mat.setFloat("Roughness", roughness);
            return mat;
        });
    }

    private String colorKey(ColorRGBA c) {
        return Math.round(c.r * 255) + "_" + Math.round(c.g * 255) + "_" + Math.round(c.b * 255);
    }

    private Mesh findMainBodyMesh(Spatial spatial) {
        final Mesh[] bestMesh = new Mesh[1];
        final int[] bestVerts = {0};
        spatial.depthFirstTraversal(s -> {
            if (s instanceof Geometry geo && geo.getMesh() != null) {
                int verts = geo.getMesh().getVertexCount();
                if (verts > bestVerts[0]) {
                    bestVerts[0] = verts;
                    bestMesh[0] = geo.getMesh();
                }
            }
        });
        return bestMesh[0];
    }

    public void cleanup() {
        baseBodyCache.clear();
        originalBodyMeshCache.clear();
        tuckedBodyMeshCache.clear();
        upperGarmentMeshCache.clear();
        lowerGarmentMeshCache.clear();
        footBoundsCache.clear();
        hairCache.clear();
        textureCache.clear();
        bodyMaterialCache.clear();
        garmentMaterialCache.clear();
        sneakerMaterialCache.clear();
        hairMaterialCache.clear();
        accessoryMaterialCache.clear();
    }
}
