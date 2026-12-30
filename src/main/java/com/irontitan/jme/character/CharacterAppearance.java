package com.irontitan.jme.character;

import com.jme3.math.ColorRGBA;

/**
 * Reusable appearance configuration for any 3D human character.
 * Combines base body type, skin tone texture, hairstyle, clothing/outfit tint,
 * uniform scale, and optional gym accessories without distorting the skeleton.
 */
public class CharacterAppearance {

    public enum BodyType {
        MALE,
        FEMALE
    }

    public enum SkinTone {
        LIGHT,
        TAN,
        MEDIUM,
        DARK
    }

    public enum HairStyle {
        NONE(null),
        BUZZED("Models/Hairstyles/Hair_Buzzed.gltf"),
        BUZZED_FEMALE("Models/Hairstyles/Hair_BuzzedFemale.gltf"),
        SIMPLE_PARTED("Models/Hairstyles/Hair_SimpleParted.gltf"),
        LONG("Models/Hairstyles/Hair_Long.gltf"),
        BUNS("Models/Hairstyles/Hair_Buns.gltf"),
        BEARD("Models/Hairstyles/Hair_Beard.gltf");

        private final String assetPath;

        HairStyle(String assetPath) {
            this.assetPath = assetPath;
        }

        public String getAssetPath() {
            return assetPath;
        }
    }

    public enum OutfitStyle {
        TANK_SHORTS,
        TANK_JOGGERS,
        TSHIRT_SHORTS,
        COMPRESSION_JOGGERS,
        TSHIRT_JOGGERS,
        TANK_LEGGINGS,
        COMPRESSION_LEGGINGS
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
    private final SkinTone skinTone;
    private final HairStyle hairStyle;
    private final boolean hasBeard;
    private final ColorRGBA hairColor;
    private final OutfitStyle outfitStyle;
    private final ColorRGBA topColor;
    private final ColorRGBA bottomColor;
    private final ColorRGBA shoeColor;
    private final float heightScale;
    private final Accessory accessory;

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
        this.bodyType = bodyType;
        this.skinTone = skinTone;
        this.hairStyle = hairStyle;
        this.hasBeard = hasBeard;
        this.hairColor = hairColor.clone();
        this.outfitStyle = outfitStyle;
        this.topColor = topColor.clone();
        this.bottomColor = bottomColor.clone();
        this.shoeColor = shoeColor.clone();
        this.heightScale = heightScale;
        this.accessory = accessory;
    }

    public BodyType getBodyType() {
        return bodyType;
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

    public OutfitStyle getOutfitStyle() {
        return outfitStyle;
    }

    public ColorRGBA getTopColor() {
        return topColor;
    }

    public ColorRGBA getBottomColor() {
        return bottomColor;
    }

    public ColorRGBA getShoeColor() {
        return shoeColor;
    }

    public float getHeightScale() {
        return heightScale;
    }

    public Accessory getAccessory() {
        return accessory;
    }
}
