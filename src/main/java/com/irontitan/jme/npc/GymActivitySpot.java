package com.irontitan.jme.npc;

import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.npc.GymNavGrid.NavZone;
import com.jme3.math.Vector3f;

/**
 * Describes a single usable gym equipment station, cafe stool, resting bench, stretching mat,
 * or staff post with exact approach, waiting, active alignment, orientation, animation, and prop data.
 */
public final class GymActivitySpot {

    public enum SpotCategory {
        WEIGHTLIFTING,
        CARDIO,
        MACHINE,
        COMBAT,
        CAFE_SEAT,
        REST_BENCH,
        STRETCH_MAT,
        RECEPTION_DESK
    }

    public enum PropKind {
        NONE,
        BARBELL_HANDS,
        BARBELL_SHOULDERS,
        DUMBBELLS_BOTH,
        SHAKE_CUP,
        SMARTPHONE
    }

    private final String id;
    private final String displayName;
    private final String sceneNodeName; // Matches GymEquipmentBuilder node name (for player sync / hiding racked bars)
    private final SpotCategory category;
    private final NavZone zone;
    private final Vector3f approachPos;
    private final Vector3f activePos;
    private final Vector3f waitPos;
    private final float activeYaw;
    private final float activePitch; // 0 upright, -HALF_PI supine on bench press
    private final AnimState primaryAnim;
    private final AnimState secondaryAnim; // Optional variation (e.g., treadmill walk vs run, or bench phone vs idle)
    private final PropKind propKind;
    private final boolean supineBench;

    public GymActivitySpot(String id,
                           String displayName,
                           String sceneNodeName,
                           SpotCategory category,
                           NavZone zone,
                           Vector3f approachPos,
                           Vector3f activePos,
                           Vector3f waitPos,
                           float activeYaw,
                           float activePitch,
                           AnimState primaryAnim,
                           AnimState secondaryAnim,
                           PropKind propKind,
                           boolean supineBench) {
        this.id = id;
        this.displayName = displayName;
        this.sceneNodeName = sceneNodeName;
        this.category = category;
        this.zone = zone;
        this.approachPos = approachPos;
        this.activePos = activePos;
        this.waitPos = waitPos;
        this.activeYaw = activeYaw;
        this.activePitch = activePitch;
        this.primaryAnim = primaryAnim;
        this.secondaryAnim = secondaryAnim != null ? secondaryAnim : primaryAnim;
        this.propKind = propKind;
        this.supineBench = supineBench;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getSceneNodeName() {
        return sceneNodeName;
    }

    public SpotCategory getCategory() {
        return category;
    }

    public NavZone getZone() {
        return zone;
    }

    public Vector3f getApproachPos() {
        return approachPos;
    }

    public Vector3f getActivePos() {
        return activePos;
    }

    public Vector3f getWaitPos() {
        return waitPos;
    }

    public float getActiveYaw() {
        return activeYaw;
    }

    public float getActivePitch() {
        return activePitch;
    }

    public AnimState getPrimaryAnim() {
        return primaryAnim;
    }

    public AnimState getSecondaryAnim() {
        return secondaryAnim;
    }

    public PropKind getPropKind() {
        return propKind;
    }

    public boolean isSupineBench() {
        return supineBench;
    }

    public boolean isExerciseSpot() {
        return category == SpotCategory.WEIGHTLIFTING
                || category == SpotCategory.CARDIO
                || category == SpotCategory.MACHINE
                || category == SpotCategory.COMBAT;
    }

    public boolean isRestOrCafeSpot() {
        return category == SpotCategory.CAFE_SEAT
                || category == SpotCategory.REST_BENCH
                || category == SpotCategory.STRETCH_MAT;
    }
}
