package com.irontitan.jme.character;

import com.irontitan.jme.GymTextureGenerator;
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
import com.jme3.math.FastMath;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Spatial;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import com.jme3.util.MipMapGenerator;

import java.awt.Color;
import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Phase 7 Shared Modular Character Asset & PBR Material Cache:
 * - 1024px SSS-calibrated skin with micro-pore OpenGL normals & packed anatomical AO/Roughness
 * - Tailored clipped GPU-skinned 3D garments with 512px woven sportswear PBR + seam AO
 * - Dedicated silky combed hair-strand PBR for athletic ponytails + strand-enhanced glTF hair
 * - Natural matte eyebrow/eyelash PBR material (zero glossy plastic brows!)
 * - High-resolution 512px lifelike multi-iris human eye PBR materials with wet corneal catchlight.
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
    private final Map<String, Material> eyebrowMaterialCache = new HashMap<>();
    private final Map<String, Material> eyeMaterialCache = new HashMap<>();
    private final Map<String, Material> accessoryMaterialCache = new HashMap<>();
    private Texture2D sharedGltfHairMRMap;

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

            mat.setTexture("BaseColorMap", baked.baseColorMap);
            mat.setTexture("NormalMap", baked.normalMap);
            mat.setFloat("NormalType", 1.0f); // OpenGL (+Y) normal map!
            mat.setFloat("NormalScale", muscleDef.getNormalIntensity());
            mat.setTexture("MetallicRoughnessMap", baked.metallicRoughnessMap);
            mat.setBoolean("AoPackedInMRMap", true);
            mat.setFloat("AoStrength", 0.65f);
            mat.setColor("BaseColor", ColorRGBA.White);
            mat.setFloat("Metallic", 1.0f);
            mat.setFloat("Roughness", 1.0f);
            mat.setBoolean("UseSpecularAA", true);
            mat.setBoolean("HorizonFade", true);
            return mat;
        });
    }

    /**
     * Cached shirtless anatomical skin PBR material matching the character's exact skin tone,
     * facial shading, micro-pore normals, and muscle definition without upper-torso dark lining.
     */
    public Material getShirtlessBodyMaterial(BodyType bodyType,
                                             MuscleDefinition muscleDef,
                                             SkinTone skinTone) {
        String key = "SHIRTLESS_" + bodyType.name() + "_" + muscleDef.name() + "_" + skinTone.name();
        return bodyMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");

            Mesh origMesh = getOriginalBodyMesh(bodyType);
            BakedTextures baked = GymClothingTextureBaker.bakeCharacterSkinAndUnderlayer(
                    origMesh, bodyType, skinTone, true
            );

            mat.setTexture("BaseColorMap", baked.baseColorMap);
            mat.setTexture("NormalMap", baked.normalMap);
            mat.setFloat("NormalType", 1.0f);
            mat.setFloat("NormalScale", Math.max(1.06f, muscleDef.getNormalIntensity() * 1.12f));
            mat.setTexture("MetallicRoughnessMap", baked.metallicRoughnessMap);
            mat.setBoolean("AoPackedInMRMap", true);
            mat.setFloat("AoStrength", 0.72f);
            mat.setColor("BaseColor", ColorRGBA.White);
            mat.setFloat("Metallic", 1.0f);
            mat.setFloat("Roughness", 1.0f);
            mat.setBoolean("UseSpecularAA", true);
            mat.setBoolean("HorizonFade", true);
            return mat;
        });
    }

    public Material getUpperGarmentMaterial(UpperGarment style, ColorRGBA primary, ColorRGBA accent) {
        return getUpperGarmentMaterial(style, primary, accent, false);
    }

    public Material getUpperGarmentMaterial(UpperGarment style, ColorRGBA primary, ColorRGBA accent, boolean heroHighRes) {
        String key = "UP_" + (heroHighRes ? "HD_" : "") + style.name() + "_" + colorKey(primary) + "_" + colorKey(accent);
        return garmentMaterialCache.computeIfAbsent(key, k -> {
            PbrTextureSet tex = GarmentTextureGenerator.createUpperGarmentTextures(style, primary, accent, heroHighRes);
            return buildGarmentMaterial(tex);
        });
    }

    public Material getLowerGarmentMaterial(LowerGarment style, ColorRGBA primary, ColorRGBA accent) {
        return getLowerGarmentMaterial(style, primary, accent, false);
    }

    public Material getLowerGarmentMaterial(LowerGarment style, ColorRGBA primary, ColorRGBA accent, boolean heroHighRes) {
        String key = "LOW_" + (heroHighRes ? "HD_" : "") + style.name() + "_" + colorKey(primary) + "_" + colorKey(accent);
        return garmentMaterialCache.computeIfAbsent(key, k -> {
            PbrTextureSet tex = GarmentTextureGenerator.createLowerGarmentTextures(style, primary, accent, heroHighRes);
            return buildGarmentMaterial(tex);
        });
    }

    private Material buildGarmentMaterial(PbrTextureSet tex) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        mat.setTexture("BaseColorMap", tex.baseColorMap);
        mat.setTexture("NormalMap", tex.normalMap);
        mat.setFloat("NormalType", 1.0f);
        mat.setFloat("NormalScale", 1.05f);
        mat.setTexture("MetallicRoughnessMap", tex.metallicRoughnessMap);
        mat.setBoolean("AoPackedInMRMap", true);
        mat.setFloat("AoStrength", 0.72f);
        mat.setColor("BaseColor", ColorRGBA.White);
        mat.setFloat("Metallic", 1.0f);
        mat.setFloat("Roughness", 1.0f);
        mat.setBoolean("UseSpecularAA", true);
        mat.setBoolean("HorizonFade", true);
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
            mat.setFloat("NormalScale", 1.20f);
            mat.setTexture("MetallicRoughnessMap", tex.metallicRoughnessMap);
            mat.setBoolean("AoPackedInMRMap", true);
            mat.setFloat("AoStrength", 0.68f);
            mat.setColor("BaseColor", ColorRGBA.White);
            mat.setFloat("Metallic", 1.0f);
            mat.setFloat("Roughness", 1.0f);
            mat.setBoolean("UseSpecularAA", true);
            mat.setBoolean("HorizonFade", true);
            return mat;
        });
    }

    public Material getSneakerMidsoleMaterial() {
        return sneakerMaterialCache.computeIfAbsent("SNK_MIDSOLE", k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", new ColorRGBA(0.92f, 0.93f, 0.95f, 1f));
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.76f);
            mat.setBoolean("UseSpecularAA", true);
            return mat;
        });
    }

    public Material getSneakerOutsoleMaterial() {
        return sneakerMaterialCache.computeIfAbsent("SNK_OUTSOLE", k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", new ColorRGBA(0.11f, 0.12f, 0.14f, 1f));
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.88f);
            mat.setBoolean("UseSpecularAA", true);
            return mat;
        });
    }

    public Material getSneakerLaceMaterial(ColorRGBA accent) {
        String key = "SNK_LACE_" + colorKey(accent);
        return sneakerMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", accent);
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.84f);
            mat.setBoolean("UseSpecularAA", true);
            return mat;
        });
    }

    public Material getHairMaterial(HairStyle style, ColorRGBA hairColor) {
        // Athletic ponytail uses shared neutral strand-aligned procedural combed hair PBR textures + true linear BaseColor tint!
        if (style == HairStyle.ATHLETIC_PONYTAIL) {
            // Convert sRGB roster hair color -> linear space (PBRLighting BaseColor is linear!) so brunette/chestnut/blonde stay rich & true
            ColorRGBA tint = new ColorRGBA(
                    FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.r, 0f, 1f), 2.2f) * 1.32f + 0.006f, 0.010f, 1.0f),
                    FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.g, 0f, 1f), 2.2f) * 1.32f + 0.005f, 0.008f, 0.98f),
                    FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.b, 0f, 1f), 2.2f) * 1.32f + 0.004f, 0.006f, 0.96f),
                    1f
            );
            String key = "PONY_" + colorKey(tint);
            return hairMaterialCache.computeIfAbsent(key, k -> {
                PbrTextureSet strandTex = HairMeshBuilder.getSharedNeutralHairStrandTextures();
                Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
                mat.setTexture("BaseColorMap", strandTex.baseColorMap);
                mat.setTexture("NormalMap", strandTex.normalMap);
                mat.setFloat("NormalType", 1.0f);
                mat.setFloat("NormalScale", 1.15f);
                mat.setTexture("MetallicRoughnessMap", strandTex.metallicRoughnessMap);
                mat.setBoolean("AoPackedInMRMap", true);
                mat.setFloat("AoStrength", 0.65f);
                mat.setColor("BaseColor", tint);
                mat.setFloat("Metallic", 1.0f);
                mat.setFloat("Roughness", 1.0f);
                mat.setBoolean("UseSpecularAA", true);
                mat.setBoolean("HorizonFade", true);
                mat.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
                return mat;
            });
        }

        // Enhanced glTF sculpted hairstyles & beards: physically gamma-calibrated linear tint + 512px strand MR/AO!
        boolean useHair2 = (style == HairStyle.LONG || style == HairStyle.BUNS || style == HairStyle.BUZZED_FEMALE);
        boolean isBuzzedOrBeard = (style == HairStyle.BUZZED || style == HairStyle.BUZZED_FEMALE || style == HairStyle.BEARD);
        ColorRGBA calibrated = new ColorRGBA(
                FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.r, 0f, 1f), 1.65f) * 1.38f + 0.018f, 0.018f, 1.0f),
                FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.g, 0f, 1f), 1.65f) * 1.34f + 0.014f, 0.014f, 0.98f),
                FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.b, 0f, 1f), 1.65f) * 1.30f + 0.010f, 0.010f, 0.96f),
                1f
        );
        String key = (useHair2 ? "H2_" : "H1_") + (isBuzzedOrBeard ? "BZ_" : "LN_") + colorKey(calibrated);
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
            mat.setFloat("NormalType", 1.0f);
            mat.setFloat("NormalScale", isBuzzedOrBeard ? 1.45f : 1.35f);
            mat.setTexture("MetallicRoughnessMap", getOrCreateGltfHairMRMap());
            mat.setBoolean("AoPackedInMRMap", true);
            mat.setFloat("AoStrength", 0.72f);
            mat.setColor("BaseColor", calibrated);
            mat.setFloat("Metallic", 1.0f);
            mat.setFloat("Roughness", isBuzzedOrBeard ? 1.05f : 0.95f);
            mat.setBoolean("UseSpecularAA", true);
            mat.setBoolean("HorizonFade", true);
            mat.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
            return mat;
        });
    }

    /**
     * Dedicated soft matte hair-fiber eyebrow & eyelash material (linear-calibrated rich tone, zero shiny plastic brows).
     */
    public Material getEyebrowMaterial(ColorRGBA hairColor) {
        ColorRGBA browColor = new ColorRGBA(
                FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.r, 0f, 1f), 2.2f) * 0.95f + 0.006f, 0.008f, 0.55f),
                FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.g, 0f, 1f), 2.2f) * 0.92f + 0.005f, 0.006f, 0.48f),
                FastMath.clamp(FastMath.pow(FastMath.clamp(hairColor.b, 0f, 1f), 2.2f) * 0.90f + 0.004f, 0.005f, 0.40f),
                1f
        );
        String key = "BROW_" + colorKey(browColor);
        return eyebrowMaterialCache.computeIfAbsent(key, k -> {
            PbrTextureSet strandTex = HairMeshBuilder.getSharedNeutralHairStrandTextures();
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setTexture("BaseColorMap", strandTex.baseColorMap);
            mat.setTexture("NormalMap", strandTex.normalMap);
            mat.setFloat("NormalType", 1.0f);
            mat.setFloat("NormalScale", 0.85f);
            mat.setColor("BaseColor", browColor);
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.78f);
            mat.setBoolean("UseSpecularAA", true);
            mat.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
            return mat;
        });
    }

    /** Default brown eye material (backwards-compatible overload). */
    public Material getEyeMaterial() {
        return getEyeMaterial("default");
    }

    /**
     * High-resolution 512x512 lifelike human eye PBR material with detailed radial iris fibers,
     * dark limbal ring, natural ivory sclera shading, and glossy wet corneal reflection.
     */
    public Material getEyeMaterial(String characterName) {
        int paletteIdx = Math.abs((characterName != null ? characterName : "default").hashCode()) % 5;
        String key = "EYE_P7_" + paletteIdx;
        return eyeMaterialCache.computeIfAbsent(key, k -> {
            Color irisOuter;
            Color irisInner;
            switch (paletteIdx) {
                case 0 -> { irisOuter = new Color(72, 42, 22); irisInner = new Color(138, 86, 42); }   // Rich Warm Brown
                case 1 -> { irisOuter = new Color(64, 74, 42); irisInner = new Color(142, 114, 52); }  // Natural Hazel
                case 2 -> { irisOuter = new Color(54, 30, 18); irisInner = new Color(102, 60, 30); }   // Deep Espresso
                case 3 -> { irisOuter = new Color(46, 78, 102); irisInner = new Color(104, 146, 168); }// Steel Blue-Grey
                default -> { irisOuter = new Color(52, 86, 62); irisInner = new Color(122, 142, 74); } // Deep Green-Hazel
            }
            Texture2D eyeTex = createHighResEyeTexture(irisOuter, irisInner);
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setTexture("BaseColorMap", eyeTex);
            mat.setTexture("NormalMap", loadGltfTexture("Models/Characters/T_Eye_Normal.png"));
            mat.setFloat("NormalType", 1.0f);
            mat.setFloat("NormalScale", 0.55f);
            mat.setColor("BaseColor", ColorRGBA.White);
            mat.setFloat("Metallic", 0.0f);
            mat.setFloat("Roughness", 0.055f); // Glossy hydrated cornea catching realistic light glints!
            mat.setBoolean("UseSpecularAA", true);
            return mat;
        });
    }

    /**
     * Synthesizes a 512x512 realistic human eye texture matching the Quaternius T_Eye_Brown UV layout
     * (iris centered cleanly at (0.5, 0.5) with radius ~0.27 in UV space).
     */
    private Texture2D createHighResEyeTexture(Color outerIris, Color innerIris) {
        int size = 512;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        float half = size * 0.5f;
        Random rng = new Random(outerIris.getRGB() ^ 0x4E11);
        float[] fiberLUT = new float[360];
        for (int i = 0; i < 360; i++) {
            fiberLUT[i] = FastMath.sin(i * 0.45f) * 0.35f + FastMath.cos(i * 1.15f) * 0.35f + (rng.nextFloat() - 0.5f) * 0.5f;
        }

        for (int y = 0; y < size; y++) {
            float dy = (y + 0.5f - half) / half;
            for (int x = 0; x < size; x++) {
                float dx = (x + 0.5f - half) / half;
                float dist = FastMath.sqrt(dx * dx + dy * dy);
                float angle = FastMath.atan2(dy, dx);
                int angIdx = Math.floorMod(Math.round((angle + FastMath.PI) * (180f / FastMath.PI)), 360);
                float fiber = fiberLUT[angIdx];

                float r, g, b;
                // Matching Quaternius eye UV mapping: iris radius ~0.46 of half-tex, pupil ~0.16
                if (dist < 0.165f) {
                    // Deep dark pupil with subtle corneal depth gradient
                    float edge = FastMath.clamp((dist - 0.135f) / 0.03f, 0f, 1f);
                    r = 10f + edge * 18f;
                    g = 10f + edge * 14f;
                    b = 12f + edge * 12f;
                } else if (dist < 0.455f) {
                    // Detailed radial iris stroma + bright inner collarette + dark outer limbal ring
                    float t = (dist - 0.165f) / (0.455f - 0.165f);
                    float collarette = (float) Math.exp(-Math.pow((t - 0.24f) / 0.18f, 2.0));
                    float limbal = FastMath.clamp((t - 0.78f) / 0.22f, 0f, 1f);

                    float radialWave = 0.84f + 0.24f * fiber * FastMath.sin(t * FastMath.PI)
                            + 0.08f * FastMath.sin(t * 26f + fiber * 3f);
                    // Subtle upper-eyelid ambient shadow darkening top of iris naturally
                    float upperLidShadow = 1.0f - 0.24f * FastMath.clamp((-dy - 0.06f) / 0.42f, 0f, 1f);

                    r = FastMath.interpolateLinear(collarette * 0.85f, outerIris.getRed(), innerIris.getRed()) * radialWave;
                    g = FastMath.interpolateLinear(collarette * 0.85f, outerIris.getGreen(), innerIris.getGreen()) * radialWave;
                    b = FastMath.interpolateLinear(collarette * 0.85f, outerIris.getBlue(), innerIris.getBlue()) * radialWave;

                    // Dark limbal ring framing the iris edge crisply
                    r = FastMath.interpolateLinear(limbal * 0.72f, r, 22f) * upperLidShadow;
                    g = FastMath.interpolateLinear(limbal * 0.72f, g, 20f) * upperLidShadow;
                    b = FastMath.interpolateLinear(limbal * 0.72f, b, 22f) * upperLidShadow;
                } else {
                    // Natural warm ivory sclera with delicate soft corner & eyelid shading (never stark paper white)
                    float sclT = FastMath.clamp((dist - 0.455f) / 0.55f, 0f, 1f);
                    float limbalFeather = FastMath.clamp((dist - 0.455f) / 0.035f, 0f, 1f);
                    float cornerWarm = sclT * sclT;
                    r = FastMath.interpolateLinear(cornerWarm, 228f, 194f);
                    g = FastMath.interpolateLinear(cornerWarm, 224f, 174f);
                    b = FastMath.interpolateLinear(cornerWarm, 218f, 168f);
                    // Soft transition from dark limbal ring into sclera
                    r = FastMath.interpolateLinear(limbalFeather, 138f, r);
                    g = FastMath.interpolateLinear(limbalFeather, 134f, g);
                    b = FastMath.interpolateLinear(limbalFeather, 134f, b);
                }

                // Subtle dual corneal specular catchlight (brings close-up eyes vividly to life!)
                float c1dx = dx - 0.13f, c1dy = dy + 0.15f;
                float catch1 = (float) Math.exp(-(c1dx * c1dx + c1dy * c1dy) / 0.0028f);
                float c2dx = dx + 0.16f, c2dy = dy - 0.14f;
                float catch2 = (float) Math.exp(-(c2dx * c2dx + c2dy * c2dy) / 0.0014f) * 0.42f;
                float catchTot = FastMath.clamp(catch1 * 0.85f + catch2, 0f, 0.90f);
                r = FastMath.interpolateLinear(catchTot, r, 252f);
                g = FastMath.interpolateLinear(catchTot, g, 253f);
                b = FastMath.interpolateLinear(catchTot, b, 255f);

                buf.put((byte) clampByte(r));
                buf.put((byte) clampByte(g));
                buf.put((byte) clampByte(b));
                buf.put((byte) 255);
            }
        }
        buf.flip();
        Image img = new Image(Image.Format.RGBA8, size, size, buf, null, ColorSpace.sRGB);
        MipMapGenerator.generateMipMaps(img);
        Texture2D tex = new Texture2D(img);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(GymTextureGenerator.getDefaultAnisotropy());
        return tex;
    }

    private Texture2D getOrCreateGltfHairMRMap() {
        if (sharedGltfHairMRMap != null) {
            return sharedGltfHairMRMap;
        }
        int size = 512;
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 4);
        Random rng = new Random(6061);
        for (int y = 0; y < size; y++) {
            float v = y / (float) (size - 1);
            // Natural silk anisotropic highlight band across mid-length hair + deeper roots
            float sheenBand = (float) Math.exp(-Math.pow((v - 0.44f) / 0.22f, 2.0));
            float rootDepth = 0.68f + 0.32f * FastMath.clamp(v / 0.24f, 0f, 1f);
            for (int x = 0; x < size; x++) {
                float u = x / (float) size;
                float clump = FastMath.sin(u * FastMath.TWO_PI * 24f + FastMath.sin(v * 9.0f) * 1.4f) * 0.5f + 0.5f;
                float fineFiber = FastMath.sin(u * FastMath.TWO_PI * 118f + v * 6.0f) * 0.5f + 0.5f;
                float strand = clump * 0.62f + fineFiber * 0.38f;
                float ao = FastMath.clamp(rootDepth * (0.64f + 0.36f * strand), 0.42f, 1.0f);
                float rough = FastMath.clamp(0.56f - sheenBand * 0.14f + (1f - strand) * 0.16f
                        + (rng.nextFloat() - 0.5f) * 0.04f, 0.34f, 0.78f);
                buf.put((byte) clampByte(ao * 255f));
                buf.put((byte) clampByte(rough * 255f));
                buf.put((byte) 10);
                buf.put((byte) 255);
            }
        }
        buf.flip();
        Image img = new Image(Image.Format.RGBA8, size, size, buf, null, ColorSpace.Linear);
        MipMapGenerator.generateMipMaps(img);
        sharedGltfHairMRMap = new Texture2D(img);
        sharedGltfHairMRMap.setWrap(Texture.WrapMode.Repeat);
        sharedGltfHairMRMap.setMagFilter(Texture.MagFilter.Bilinear);
        sharedGltfHairMRMap.setMinFilter(Texture.MinFilter.Trilinear);
        sharedGltfHairMRMap.setAnisotropicFilter(GymTextureGenerator.getDefaultAnisotropy());
        return sharedGltfHairMRMap;
    }

    private Texture loadGltfTexture(String path) {
        return textureCache.computeIfAbsent(path, p -> {
            Texture tex = assetManager.loadTexture(new TextureKey(p, false));
            tex.setMagFilter(Texture.MagFilter.Bilinear);
            tex.setMinFilter(Texture.MinFilter.Trilinear);
            tex.setAnisotropicFilter(GymTextureGenerator.getDefaultAnisotropy());
            return tex;
        });
    }

    public Material getAccessoryMaterial(String name, ColorRGBA color, float metallic, float roughness) {
        String key = name + "_" + colorKey(color);
        return accessoryMaterialCache.computeIfAbsent(key, k -> {
            Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            mat.setColor("BaseColor", color);
            mat.setFloat("Metallic", metallic);
            mat.setFloat("Roughness", roughness);
            mat.setBoolean("UseSpecularAA", true);
            return mat;
        });
    }

    private String colorKey(ColorRGBA c) {
        return Math.round(c.r * 255) + "_" + Math.round(c.g * 255) + "_" + Math.round(c.b * 255);
    }

    private static int clampByte(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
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
        eyebrowMaterialCache.clear();
        eyeMaterialCache.clear();
        accessoryMaterialCache.clear();
        sharedGltfHairMRMap = null;
    }
}
