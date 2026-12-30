package com.irontitan.jme.character;

/**
 * Defines a named character identity, spawn position, role, and visual appearance.
 */
public class CharacterDefinition {

    private final String id;
    private final String displayName;
    private final String role;
    private final CharacterAppearance appearance;
    private final float spawnX;
    private final float spawnZ;
    private final float facingYaw;
    private final String dialogueLine;
    private final CharacterAnimationController.AnimState defaultIdleAnim;

    public CharacterDefinition(String id,
                               String displayName,
                               String role,
                               CharacterAppearance appearance,
                               float spawnX,
                               float spawnZ,
                               float facingYaw,
                               String dialogueLine,
                               CharacterAnimationController.AnimState defaultIdleAnim) {
        this.id = id;
        this.displayName = displayName;
        this.role = role;
        this.appearance = appearance;
        this.spawnX = spawnX;
        this.spawnZ = spawnZ;
        this.facingYaw = facingYaw;
        this.dialogueLine = dialogueLine;
        this.defaultIdleAnim = defaultIdleAnim;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getRole() {
        return role;
    }

    public CharacterAppearance getAppearance() {
        return appearance;
    }

    public float getSpawnX() {
        return spawnX;
    }

    public float getSpawnZ() {
        return spawnZ;
    }

    public float getFacingYaw() {
        return facingYaw;
    }

    public String getDialogueLine() {
        return dialogueLine;
    }

    public CharacterAnimationController.AnimState getDefaultIdleAnim() {
        return defaultIdleAnim;
    }
}
