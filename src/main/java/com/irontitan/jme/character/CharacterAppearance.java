package com.irontitan.jme.character;

import com.jme3.math.ColorRGBA;

/**
 * Modular appearance configuration for any 3D human character.
 * Supports independently replaceable components: body type, muscle definition,
 * skin tone, hairstyle & color, upper garment, lower garment, shoes, scale, and accessories.
 */
public class CharacterAppearance {

    public enum BodyType {
        MALE,
        FEMALE
    }

    public enum MuscleDefinition {
        LEAN(0.65f),
        ATHLETIC(0.88f),
        MUSCULAR(1.05f),
        HEAVYWEIGHT(1.18f);

        private final float normalIntensity;

        MuscleDefinition(float normalIntensity) {
            this.normalIntensity = normalIntensity;
        }

        public float getNormalIntensity() {
            return normalIntensity;
        }
    }

    public enum SkinTone {
        FAIR,
        LIGHT,
        TAN,
        MEDIUM,
        OLIVE,
        DARK
    }

    public enum HairStyle {
        NONE(null),
        BUZZED("Models/Hairstyles/Hair_Buzzed.gltf"),
        BUZZED_FEMALE("Models/Hairstyles/Hair_BuzzedFemale.gltf"),
        SIMPLE_PARTED("Models/Hairstyles/Hair_SimpleParted.gltf"),
        LONG("Models/Hairstyles/Hair_Long.gltf"),
        BUNS("Models/Hairstyles/Hair_Buns.gltf"),
        ATHLETIC_PONYTAIL(null),
        BEARD("Models/Hairstyles/Hair_Beard.gltf");

        private final String assetPath;

        HairStyle(String assetPath) {
            this.assetPath = assetPath;
        }

        public String getAssetPath() {
            return assetPath;
        }
    }

    public enum UpperGarment {
        TRACKSUIT_JACKET,
        FITTED_TSHIRT,
        COMPRESSION_TOP,
        ATHLETIC_TANK
    }

    public enum LowerGarment {
        TRACKSUIT_TROUSERS,
        ATHLETIC_JOGGERS,
        ATHLETIC_LEGGINGS,
        TRAINING_SHORTS
    }

    public enum ShoeStyle {
        MODERN_RUNNER,
        CROSS_TRAINER,
        HIGH_TOP_LIFTING
    }

    /**
     * Legacy combined outfit enum retained for backwards compatibility with callers.
     */
    public enum OutfitStyle {
        TANK_SHORTS(UpperGarment.ATHLETIC_TANK, LowerGarment.TRAINING_SHORTS),
        TANK_JOGGERS(UpperGarment.ATHLETIC_TANK, LowerGarment.ATHLETIC_JOGGERS),
        TSHIRT_SHORTS(UpperGarment.FITTED_TSHIRT, LowerGarment.TRAINING_SHORTS),
        COMPRESSION_JOGGERS(UpperGarment.COMPRESSION_TOP, LowerGarment.ATHLETIC_JOGGERS),
        TSHIRT_JOGGERS(UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_JOGGERS),
        TRACKSUIT_FULL(UpperGarment.TRACKSUIT_JACKET, LowerGarment.TRACKSUIT_TROUSERS),
        TANK_LEGGINGS(UpperGarment.ATHLETIC_TANK, LowerGarment.ATHLETIC_LEGGINGS),
        TSHIRT_LEGGINGS(UpperGarment.FITTED_TSHIRT, LowerGarment.ATHLETIC_LEGGINGS),
        COMPRESSION_LEGGINGS(UpperGarment.COMPRESSION_TOP, LowerGarment.ATHLETIC_LEGGINGS);

        private final UpperGarment upper;
        private final LowerGarment lower;

        OutfitStyle(UpperGarment upper, LowerGarment lower) {
            this.upper = upper;
            this.lower = lower;
        }

        public UpperGarment getUpper() {
            return upper;
        }

        public LowerGarment getLower() {
            return lower;
        }
    }

    public enum Accessory {
        NONE,
        LIFTING_BELT,
        BOXING_GLOVES,
        WRIST_WRAPS,
        HEADBAND,
        GYM_CAP
    }

    private final BodyType bodyType;
    private final MuscleDefinition muscleDefinition;
    private final SkinTone skinTone;
    private final HairStyle hairStyle;
    private final boolean hasBeard;
    private final ColorRGBA hairColor;
    private final UpperGarment upperGarment;
    private final LowerGarment lowerGarment;
    private final ShoeStyle shoeStyle;
    private final OutfitStyle outfitStyle;
    private final ColorRGBA topColor;
    private final ColorRGBA topAccentColor;
    private final ColorRGBA bottomColor;
    private final ColorRGBA bottomAccentColor;
    private final ColorRGBA shoeColor;
    private final ColorRGBA shoeAccentColor;
    private final float heightScale;
    private final Accessory accessory;

    /** Legacy constructor mapping OutfitStyle to modular garment slots. */
    public CharacterAppearance(BodyType bodyType,
                               SkinTone skinTone,
                               HairStyle hairStyle,
                               boolean hasBeard,
                               ColorRGBA hairColor,
                               OutfitStyle outfitStyle,
                               ColorRGBA topColor,
                               ColorRGBA bottomColor,
                               ColorRGBA shoeColor,
                               float heightScale,
                               Accessory accessory) {
        this(bodyType, MuscleDefinition.ATHLETIC, skinTone, hairStyle, hasBeard, hairColor,
                outfitStyle.getUpper(), outfitStyle.getLower(), ShoeStyle.MODERN_RUNNER,
                outfitStyle, topColor, deriveAccent(topColor),
                bottomColor, deriveAccent(bottomColor),
                shoeColor, new ColorRGBA(0.92f, 0.93f, 0.95f, 1f),
                heightScale, accessory);
    }

    /** Full modular constructor for independent customization of every component slot. */
    public CharacterAppearance(BodyType bodyType,
                               MuscleDefinition muscleDefinition,
                               SkinTone skinTone,
                               HairStyle hairStyle,
                               boolean hasBeard,
                               ColorRGBA hairColor,
                               UpperGarment upperGarment,
                               LowerGarment lowerGarment,
                               ShoeStyle shoeStyle,
                               ColorRGBA topColor,
                               ColorRGBA topAccentColor,
                               ColorRGBA bottomColor,
                               ColorRGBA bottomAccentColor,
                               ColorRGBA shoeColor,
                               ColorRGBA shoeAccentColor,
                               float heightScale,
                               Accessory accessory) {
        this(bodyType, muscleDefinition, skinTone, hairStyle, hasBeard, hairColor,
                upperGarment, lowerGarment, shoeStyle, resolveOutfitStyle(upperGarment, lowerGarment),
                topColor, topAccentColor, bottomColor, bottomAccentColor, shoeColor, shoeAccentColor,
                heightScale, accessory);
    }

    private CharacterAppearance(BodyType bodyType,
                                MuscleDefinition muscleDefinition,
                                SkinTone skinTone,
                                HairStyle hairStyle,
                                boolean hasBeard,
                                ColorRGBA hairColor,
                                UpperGarment upperGarment,
                                LowerGarment lowerGarment,
                                ShoeStyle shoeStyle,
                                OutfitStyle outfitStyle,
                                ColorRGBA topColor,
                                ColorRGBA topAccentColor,
                                ColorRGBA bottomColor,
                                ColorRGBA bottomAccentColor,
                                ColorRGBA shoeColor,
                                ColorRGBA shoeAccentColor,
                                float heightScale,
                                Accessory accessory) {
        this.bodyType = bodyType;
        this.muscleDefinition = muscleDefinition != null ? muscleDefinition : MuscleDefinition.ATHLETIC;
        this.skinTone = skinTone;
        this.hairStyle = hairStyle;
        this.hasBeard = hasBeard;
        this.hairColor = hairColor.clone();
        this.upperGarment = upperGarment;
        this.lowerGarment = lowerGarment;
        this.shoeStyle = shoeStyle != null ? shoeStyle : ShoeStyle.MODERN_RUNNER;
        this.outfitStyle = outfitStyle;
        this.topColor = topColor.clone();
        this.topAccentColor = topAccentColor.clone();
        this.bottomColor = bottomColor.clone();
        this.bottomAccentColor = bottomAccentColor.clone();
        this.shoeColor = shoeColor.clone();
        this.shoeAccentColor = shoeAccentColor.clone();
        this.heightScale = heightScale;
        this.accessory = accessory;
    }

    private static ColorRGBA deriveAccent(ColorRGBA base) {
        float luma = 0.2126f * base.r + 0.7152f * base.g + 0.0722f * base.b;
        if (luma < 0.28f) {
            return new ColorRGBA(
                    Math.min(1f, base.r + 0.34f),
                    Math.min(1f, base.g + 0.38f),
                    Math.min(1f, base.b + 0.44f),
                    1f
            );
        }
        return new ColorRGBA(base.r * 0.55f, base.g * 0.55f, base.b * 0.55f, 1f);
    }

    private static OutfitStyle resolveOutfitStyle(UpperGarment upper, LowerGarment lower) {
        if (upper == UpperGarment.TRACKSUIT_JACKET && lower == LowerGarment.TRACKSUIT_TROUSERS) {
            return OutfitStyle.TRACKSUIT_FULL;
        }
        if (lower == LowerGarment.ATHLETIC_LEGGINGS) {
            return switch (upper) {
                case ATHLETIC_TANK -> OutfitStyle.TANK_LEGGINGS;
                case FITTED_TSHIRT -> OutfitStyle.TSHIRT_LEGGINGS;
                default -> OutfitStyle.COMPRESSION_LEGGINGS;
            };
        }
        if (lower == LowerGarment.TRAINING_SHORTS) {
            return (upper == UpperGarment.ATHLETIC_TANK) ? OutfitStyle.TANK_SHORTS : OutfitStyle.TSHIRT_SHORTS;
        }
        return switch (upper) {
            case ATHLETIC_TANK -> OutfitStyle.TANK_JOGGERS;
            case COMPRESSION_TOP -> OutfitStyle.COMPRESSION_JOGGERS;
            default -> OutfitStyle.TSHIRT_JOGGERS;
        };
    }

    public BodyType getBodyType() {
        return bodyType;
    }

    public MuscleDefinition getMuscleDefinition() {
        return muscleDefinition;
    }

    public SkinTone getSkinTone() {
        return skinTone;
    }

    public HairStyle getHairStyle() {
        return hairStyle;
    }

    public boolean hasBeard() {
        return hasBeard;
    }

    public ColorRGBA getHairColor() {
        return hairColor;
    }

    public UpperGarment getUpperGarment() {
        return upperGarment;
    }

    public LowerGarment getLowerGarment() {
        return lowerGarment;
    }

    public ShoeStyle getShoeStyle() {
        return shoeStyle;
    }

    public OutfitStyle getOutfitStyle() {
        return outfitStyle;
    }

    public ColorRGBA getTopColor() {
        return topColor;
    }

    public ColorRGBA getTopAccentColor() {
        return topAccentColor;
    }

    public ColorRGBA getBottomColor() {
        return bottomColor;
    }

    public ColorRGBA getBottomAccentColor() {
        return bottomAccentColor;
    }

    public ColorRGBA getShoeColor() {
        return shoeColor;
    }

    public ColorRGBA getShoeAccentColor() {
        return shoeAccentColor;
    }

    public float getHeightScale() {
        return heightScale;
    }

    public Accessory getAccessory() {
        return accessory;
    }
}
