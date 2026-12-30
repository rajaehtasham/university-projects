package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.HairStyle;
import com.irontitan.jme.character.CharacterAppearance.SkinTone;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Spatial;
import com.jme3.texture.Texture;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Shared asset cache for base character glTFs, hairstyles, PBR textures, and materials.
 * Prevents duplicate model/texture loading across the player and all NPCs.
 */
public class CharacterAssetManager {

    private final AssetManager assetManager;

    private final Map<BodyType, Spatial> baseBodyCache = new EnumMap<>(BodyType.class);
    private final Map<HairStyle, Spatial> hairCache = new EnumMap<>(HairStyle.class);
    private final Map<String, Texture> textureCache = new HashMap<>();
    private final Map<String, Material> bodyMaterialCache = new HashMap<>();
    private final Map<String, Material> hairMaterialCache = new HashMap<>();
    private final Map<String, Material> accessoryMaterialCache = new HashMap<>();

    public CharacterAssetManager(AssetManager assetManager) {
        this.assetManager = assetManager;
    }

    public Spatial cloneBaseBody(BodyType bodyType) {
        Spatial template = baseBodyCache.computeIfAbsent(bodyType, type -> {
            String path = (type == BodyType.FEMALE)
                    ? "Models/Characters/Superhero_Female_FullBody.gltf"
                    : "Models/Characters/Superhero_Male_FullBody.gltf";
            return assetManager.loadModel(path);
        });
        return template.clone(false);
    }

    public Spatial cloneHairModel(HairStyle style) {
        if (style == null || style == HairStyle.NONE || style.getAssetPath() == null) {
            return null;
        }
        Spatial template = hairCache.computeIfAbsent(style, s -> assetManager.loadModel(s.getAssetPath()));
        return template.clone(false);
    }

    public Material getBodyMaterial(BodyType bodyType, SkinTone skinTone, ColorRGBA outfitTint) {
        String key = bodyType.name() + "_" + skinTone.name() + "_"
                + Math.round(outfitTint.r * 255) + "_"
                + Math.round(outfitTint.g * 255) + "_"
                + Math.round(outfitTint.b * 255);

        return bodyMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");

            String basePath;
            String normalPath;
            String roughPath;
            if (bodyType == BodyType.FEMALE) {
                basePath = (skinTone == SkinTone.DARK || skinTone == SkinTone.MEDIUM)
                        ? "Models/Characters/T_Superhero_Female_Dark_BaseColor.png"
                        : "Models/Characters/T_Superhero_Female_Light_BaseColor.png";
                normalPath = "Models/Characters/T_Superhero_Female_Normal.png";
                roughPath = "Models/Characters/T_Superhero_Female_Roughness.png";
            } else {
                basePath = (skinTone == SkinTone.DARK)
                        ? "Models/Characters/T_Superhero_Male_Dark.png"
                        : "Models/Characters/T_Superhero_Male_Ligh.png";
                normalPath = "Models/Characters/T_Superhero_Male_Normal.png";
                roughPath = "Models/Characters/T_Superhero_Male_Roughness.png";
            }

            ColorRGBA toneTint = switch (skinTone) {
                case LIGHT -> new ColorRGBA(1.00f, 0.98f, 0.96f, 1f);
                case TAN -> new ColorRGBA(0.92f, 0.80f, 0.70f, 1f);
                case MEDIUM -> new ColorRGBA(0.84f, 0.72f, 0.64f, 1f);
                case DARK -> new ColorRGBA(0.94f, 0.90f, 0.88f, 1f);
            };
            ColorRGBA combined = new ColorRGBA(
                    toneTint.r * outfitTint.r,
                    toneTint.g * outfitTint.g,
                    toneTint.b * outfitTint.b,
                    1f
            );

            mat.setTexture("BaseColorMap", loadTexture(basePath));
            mat.setTexture("NormalMap", loadTexture(normalPath));
            mat.setTexture("RoughnessMap", loadTexture(roughPath));
            mat.setColor("BaseColor", combined);
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.68f);
            return mat;
        });
    }

    public Material getHairMaterial(HairStyle style, ColorRGBA hairColor) {
        boolean useHair2 = (style == HairStyle.LONG || style == HairStyle.BUNS || style == HairStyle.BUZZED_FEMALE);
        String key = (useHair2 ? "H2_" : "H1_")
                + Math.round(hairColor.r * 255) + "_"
                + Math.round(hairColor.g * 255) + "_"
                + Math.round(hairColor.b * 255);
        return hairMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            String baseTex = useHair2 ? "Models/Hairstyles/T_Hair_2_BaseColor.png" : "Models/Hairstyles/T_Hair_1_BaseColor.png";
            String normTex = useHair2 ? "Models/Hairstyles/T_Hair_2_Normal.png" : "Models/Hairstyles/T_Hair_1_Normal.png";
            mat.setTexture("BaseColorMap", loadTexture(baseTex));
            mat.setTexture("NormalMap", loadTexture(normTex));
            mat.setColor("BaseColor", hairColor);
            mat.setFloat("Metallic", 0.04f);
            mat.setFloat("Roughness", 0.52f);
            return mat;
        });
    }

    public Material getEyeMaterial() {
        return accessoryMaterialCache.computeIfAbsent("EYE_BROWN", k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setTexture("BaseColorMap", loadTexture("Models/Characters/T_Eye_Brown.png"));
            mat.setTexture("NormalMap", loadTexture("Models/Characters/T_Eye_Normal.png"));
            mat.setColor("BaseColor", ColorRGBA.White);
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.15f);
            return mat;
        });
    }

    public Material getAccessoryMaterial(String name, ColorRGBA color, float metallic, float roughness) {
        String key = name + "_" + Math.round(color.r * 255) + "_" + Math.round(color.g * 255);
        return accessoryMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", color);
            mat.setFloat("Metallic", metallic);
            mat.setFloat("Roughness", roughness);
            return mat;
        });
    }

    private Texture loadTexture(String path) {
        return textureCache.computeIfAbsent(path, assetManager::loadTexture);
    }

    public void cleanup() {
        baseBodyCache.clear();
        hairCache.clear();
        textureCache.clear();
        bodyMaterialCache.clear();
        hairMaterialCache.clear();
        accessoryMaterialCache.clear();
    }
}
