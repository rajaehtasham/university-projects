package com.irontitan.jme.character;

import com.irontitan.jme.npc.NpcPersonality;
import com.irontitan.jme.npc.NpcRole;

/**
 * Defines a named character identity, spawn position, display role, AI role, personality profile,
 * visual appearance, and default idle posture.
 */
public class CharacterDefinition {

    private final String id;
    private final String displayName;
    private final String role;
    private final NpcRole npcRole;
    private final NpcPersonality personality;
    private final CharacterAppearance appearance;
    private final float spawnX;
    private final float spawnZ;
    private final float facingYaw;
    private final String dialogueLine;
    private final CharacterAnimationController.AnimState defaultIdleAnim;
    private final boolean initiallyActive;
    private final boolean permanentStaff;

    public CharacterDefinition(String id,
                               String displayName,
                               String role,
                               CharacterAppearance appearance,
                               float spawnX,
                               float spawnZ,
                               float facingYaw,
                               String dialogueLine,
                               CharacterAnimationController.AnimState defaultIdleAnim) {
        this(id, displayName, role, NpcRole.REGULAR_MEMBER, NpcPersonality.FRIENDLY,
                appearance, spawnX, spawnZ, facingYaw, dialogueLine, defaultIdleAnim, true, false);
    }

    public CharacterDefinition(String id,
                               String displayName,
                               String role,
                               NpcRole npcRole,
                               NpcPersonality personality,
                               CharacterAppearance appearance,
                               float spawnX,
                               float spawnZ,
                               float facingYaw,
                               String dialogueLine,
                               CharacterAnimationController.AnimState defaultIdleAnim,
                               boolean initiallyActive,
                               boolean permanentStaff) {
        this.id = id;
        this.displayName = displayName;
        this.role = role;
        this.npcRole = npcRole;
        this.personality = personality;
        this.appearance = appearance;
        this.spawnX = spawnX;
        this.spawnZ = spawnZ;
        this.facingYaw = facingYaw;
        this.dialogueLine = dialogueLine;
        this.defaultIdleAnim = defaultIdleAnim;
        this.initiallyActive = initiallyActive;
        this.permanentStaff = permanentStaff;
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

    public NpcRole getNpcRole() {
        return npcRole;
    }

    public NpcPersonality getPersonality() {
        return personality;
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

    public boolean isInitiallyActive() {
        return initiallyActive;
    }

    public boolean isPermanentStaff() {
        return permanentStaff;
    }
}
