package com.irontitan.jme.cafe;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.irontitan.jme.npc.EquipmentReservationManager;
import com.irontitan.jme.npc.GymActivitySpot;
import com.irontitan.jme.npc.GymActivitySpot.SpotCategory;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.MuscleGroup;
import com.jme3.asset.AssetManager;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Interactive Recovery Cafe Gameplay System:
 * - Approach Shake Bar counter & Barista Sofia -> [E] opens CafeMenuUI
 * - Order any of 6 drinks with CharacterStats cash -> attaches 3D drink prop to right hand
 * - Approach any unoccupied Cafe Chair or Bar Stool -> [E] sits cleanly and reserves the seat
 *   in EquipmentReservationManager so NPCs never sit on occupied chairs
 * - Realistic 4-stage seated drinking cycle (pick up -> bring to mouth -> sip -> set down)
 *   with drink attached cleanly to hand_r (zero floating cups/bottles), plus [R] standing sip!
 */
public final class CafeSystem {

    public enum SeatPhase {
        NONE,
        SEATING,
        SEATED_IDLE,
        DRINKING_SIP,
        STANDING_UP
    }

    public static final Vector3f CAFE_COUNTER_POS = new Vector3f(
            GymZoneBuilder.toWorldX(740), 0f, GymZoneBuilder.toWorldZ(720) + 0.55f);
    public static final float COUNTER_INTERACT_RADIUS = 2.65f;
    public static final float SEAT_INTERACT_RADIUS = 1.65f;

    private final CafePropFactory propFactory;
    private final CafeMenuUI menuUI;
    private final EquipmentReservationManager reservations;

    private CafeDrinkType heldDrink = null;
    private int sipsRemaining = 0;
    private Node activeDrinkNode = null;
    private float standingSipTimer = 0f;

    private SeatPhase seatPhase = SeatPhase.NONE;
    private GymActivitySpot activeSeat = null;
    private final Vector3f seatStartPos = new Vector3f();
    private final Vector3f seatPosScratch = new Vector3f();
    private float seatStartYaw = 0f;
    private float seatTimer = 0f;
    private boolean sipEffectApplied = false;

    public CafeSystem(AssetManager assetManager, Node guiNode,
                      EquipmentReservationManager reservations, int screenW, int screenH) {
        this.propFactory = new CafePropFactory(assetManager);
        this.menuUI = new CafeMenuUI(assetManager, guiNode, screenW, screenH);
        this.reservations = reservations;
    }

    public boolean isMenuOpen() {
        return menuUI.isOpen();
    }

    public boolean isSeated() {
        return seatPhase != SeatPhase.NONE;
    }

    public boolean isBusy() {
        return isMenuOpen() || isSeated();
    }

    public boolean isHoldingDrink() {
        return heldDrink != null && sipsRemaining > 0;
    }

    public CafeDrinkType getHeldDrink() {
        return heldDrink;
    }

    public int getSipsRemaining() {
        return sipsRemaining;
    }

    public boolean isNearCafeCounter(Vector3f playerPos) {
        float dx = playerPos.x - CAFE_COUNTER_POS.x;
        float dz = playerPos.z - CAFE_COUNTER_POS.z;
        return dx * dx + dz * dz <= COUNTER_INTERACT_RADIUS * COUNTER_INTERACT_RADIUS;
    }

    /**
     * Finds the nearest UNOCCUPIED Cafe chair or bar stool within interaction radius.
     */
    public GymActivitySpot findNearestAvailableSeat(Vector3f playerPos) {
        GymActivitySpot best = null;
        float bestD2 = SEAT_INTERACT_RADIUS * SEAT_INTERACT_RADIUS;
        for (GymActivitySpot spot : reservations.getAllSpots()) {
            if (spot.getCategory() != SpotCategory.CAFE_SEAT) {
                continue;
            }
            if (reservations.isOccupiedByOther(spot.getId(), EquipmentReservationManager.PLAYER_ID)) {
                continue;
            }
            float dx = spot.getActivePos().x - playerPos.x;
            float dz = spot.getActivePos().z - playerPos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 <= bestD2) {
                bestD2 = d2;
                best = spot;
            }
        }
        return best;
    }

    public String getPromptHint(Vector3f playerPos) {
        if (seatPhase == SeatPhase.SEATED_IDLE || seatPhase == SeatPhase.DRINKING_SIP) {
            if (isHoldingDrink()) {
                return "Seated at Cafe | Drinking " + heldDrink.getDisplayName()
                        + " (" + sipsRemaining + " sips left) | [R] Take Sip | [E] Stand Up";
            }
            return "Seated at " + (activeSeat != null ? activeSeat.getDisplayName() : "Cafe") + " | Press [E] to Stand Up";
        }
        if (menuUI.isOpen()) {
            return "Cafe Menu | Press [1-6] to Order | [ESC] Close";
        }
        // Check unoccupied cafe seat first when holding a drink or standing right next to a chair!
        GymActivitySpot seat = findNearestAvailableSeat(playerPos);
        if (seat != null && (isHoldingDrink() || seat.getActivePos().distance(playerPos) < 1.35f)) {
            if (isHoldingDrink()) {
                return "Press [E] to Sit & Drink " + heldDrink.getDisplayName() + " (" + seat.getDisplayName() + ")";
            }
            return "Press [E] to Sit at " + seat.getDisplayName();
        }
        if (isNearCafeCounter(playerPos)) {
            return "Press [E] to Order Drink (Iron Titan Cafe)";
        }
        if (seat != null) {
            return "Press [E] to Sit at " + seat.getDisplayName();
        }
        return "";
    }

    public boolean openMenu(PlayerController player, CharacterStats stats) {
        if (isBusy()) {
            return false;
        }
        player.facePoint(CAFE_COUNTER_POS);
        String note = isHoldingDrink()
                ? "Still enjoying your " + heldDrink.getDisplayName() + "? Order another anytime!"
                : "Welcome to Iron Titan Recovery Cafe! Choose a drink [1-6].";
        menuUI.open(stats, note);
        return true;
    }

    public void closeMenu() {
        menuUI.close();
    }

    /**
     * Handles [1-6] drink purchase in CafeMenuUI using existing CharacterStats cash.
     * Prevents duplicate purchases on a single interaction and attaches the 3D drink to hand_r.
     */
    public String handleMenuChoice(int choiceOneBased, CharacterStats stats, PlayerModel model) {
        if (!menuUI.isOpen()) {
            return null;
        }
        CafeDrinkType[] drinks = CafeDrinkType.values();
        int idx = choiceOneBased - 1;
        if (idx < 0 || idx >= drinks.length) {
            return null;
        }
        CafeDrinkType drink = drinks[idx];
        if (!stats.spendCash(drink.getPrice())) {
            String msg = "Not enough cash for " + drink.getDisplayName()
                    + " ($" + drink.getPrice() + ", you have $" + stats.getCash() + "). Complete challenges or gym tasks!";
            menuUI.setFeedbackAndRefresh(stats, msg);
            return msg;
        }

        equipDrinkInHand(drink, model);
        SoundFX.playCafeOrder();
        menuUI.close();
        return "Ordered " + drink.getDisplayName() + " (-$" + drink.getPrice()
                + ")! Sit at a Cafe Chair/Stool [E] or press [R] to drink.";
    }

    public void equipDrinkInHand(CafeDrinkType drink, PlayerModel model) {
        clearDrinkProp();
        this.heldDrink = drink;
        this.sipsRemaining = 3;
        this.activeDrinkNode = propFactory.getOrCreateProp(drink);
        attachDrinkToRightHand(model);
    }

    private void attachDrinkToRightHand(PlayerModel model) {
        if (activeDrinkNode == null || model == null) {
            return;
        }
        Node handR = model.getAttachmentsNode("hand_r");
        if (handR != null) {
            // Seat vessel snugly inside right palm grip, angled slightly toward lips during sips
            activeDrinkNode.setLocalTranslation(-0.005f, 0.072f, 0.032f);
            activeDrinkNode.setLocalRotation(new Quaternion().fromAngles(-0.22f, 0f, 0f));
            handR.attachChild(activeDrinkNode);
        }
    }

    public void clearDrinkProp() {
        if (activeDrinkNode != null) {
            activeDrinkNode.removeFromParent();
            activeDrinkNode = null;
        }
        heldDrink = null;
        sipsRemaining = 0;
    }

    /**
     * Seats the player smoothly on the given unoccupied Cafe chair or bar stool.
     */
    public String sitAtSeat(GymActivitySpot seat, PlayerController player, PlayerModel model) {
        if (seat == null || isBusy()) {
            return null;
        }
        if (!reservations.tryReserve(seat.getId(), EquipmentReservationManager.PLAYER_ID)) {
            return "That seat is currently occupied.";
        }
        this.activeSeat = seat;
        this.seatStartPos.set(player.getPosition());
        this.seatStartYaw = player.getFacingYaw();
        this.seatPhase = SeatPhase.SEATING;
        this.seatTimer = 0f;
        this.sipEffectApplied = false;
        if (isHoldingDrink()) {
            attachDrinkToRightHand(model);
        }
        return "Sitting at " + seat.getDisplayName() + (isHoldingDrink() ? " to enjoy " + heldDrink.getDisplayName() : "") + "...";
    }

    public String standUp() {
        if (seatPhase == SeatPhase.SEATED_IDLE || seatPhase == SeatPhase.DRINKING_SIP) {
            seatPhase = SeatPhase.STANDING_UP;
            seatTimer = 0f;
            return "Standing up from Cafe seat...";
        }
        return null;
    }

    /**
     * Triggers a sip while seated OR while standing in free-roam ([R] key).
     */
    public String triggerSip(PlayerModel model, CharacterStats stats) {
        if (!isHoldingDrink()) {
            return null;
        }
        if (seatPhase == SeatPhase.SEATED_IDLE) {
            seatPhase = SeatPhase.DRINKING_SIP;
            seatTimer = 0f;
            sipEffectApplied = false;
            attachDrinkToRightHand(model);
            return "Taking a sip of " + heldDrink.getDisplayName() + "...";
        }
        if (seatPhase == SeatPhase.NONE && standingSipTimer <= 0f) {
            standingSipTimer = 2.0f;
            attachDrinkToRightHand(model);
            model.triggerAction(AnimState.DRINKING, 2.0f);
            SoundFX.playDrink();
            return applyOneSipEffects(stats);
        }
        return null;
    }

    /**
     * Per-frame update for Cafe seating transitions, realistic 4-stage seated drinking animation
     * (pick up -> bring to mouth -> drink -> set down), and standing drink cleanup.
     */
    public String update(float dt, PlayerController player, PlayerModel model, CharacterStats stats) {
        String notification = null;

        if (standingSipTimer > 0f) {
            standingSipTimer -= dt;
            if (standingSipTimer <= 0f && sipsRemaining <= 0) {
                clearDrinkProp();
            }
        }

        if (seatPhase == SeatPhase.NONE || activeSeat == null) {
            return null;
        }

        CharacterAnimationController anim = model.getAnimController();
        anim.clearManualTargets();
        seatTimer += dt;

        switch (seatPhase) {
            case SEATING -> {
                float t = smoothStep(seatTimer / 0.55f);
                anim.setManualPoseMode(true);
                seatPosScratch.interpolateLocal(seatStartPos, activeSeat.getActivePos(), t);
                float yaw = lerpAngle(seatStartYaw, activeSeat.getActiveYaw(), t);
                model.setRootTransform(seatPosScratch, yaw, 0f);
                applySeatedDrinkPose(anim, t, 0f, isHoldingDrink() ? 1f : 0f);
                if (t >= 1f) {
                    seatTimer = 0f;
                    // Automatically begin drinking first sip if holding a freshly ordered drink!
                    if (isHoldingDrink()) {
                        seatPhase = SeatPhase.DRINKING_SIP;
                        sipEffectApplied = false;
                    } else {
                        seatPhase = SeatPhase.SEATED_IDLE;
                    }
                }
            }
            case SEATED_IDLE -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(activeSeat.getActivePos(), activeSeat.getActiveYaw(), 0f);
                applySeatedDrinkPose(anim, 1f, 0f, isHoldingDrink() ? 1f : 0f);
            }
            case DRINKING_SIP -> {
                // Realistic 4-stage drinking curve over 2.4 seconds:
                // 0.00..0.30: Pick up drink smoothly toward mouth
                // 0.30..0.65: Tilt head & drink at mouth (applies sip vitals + SoundFX.playDrink!)
                // 0.65..1.00: Lower drink gently back to resting table/counter height
                float dur = 2.4f;
                float p = FastMath.clamp(seatTimer / dur, 0f, 1f);
                float lift;
                if (p < 0.30f) {
                    lift = smoothStep(p / 0.30f);
                } else if (p < 0.65f) {
                    lift = 1.0f;
                    if (!sipEffectApplied) {
                        sipEffectApplied = true;
                        SoundFX.playDrink();
                        notification = applyOneSipEffects(stats);
                    }
                } else {
                    lift = 1.0f - smoothStep((p - 0.65f) / 0.35f);
                }

                anim.setManualPoseMode(true);
                model.setRootTransform(activeSeat.getActivePos(), activeSeat.getActiveYaw(), 0f);
                applySeatedDrinkPose(anim, 1f, lift, isHoldingDrink() || lift > 0.05f ? 1f : 0f);

                if (p >= 1f) {
                    seatTimer = 0f;
                    if (sipsRemaining <= 0) {
                        clearDrinkProp();
                        seatPhase = SeatPhase.SEATED_IDLE;
                    } else {
                        seatPhase = SeatPhase.SEATED_IDLE;
                    }
                }
            }
            case STANDING_UP -> {
                float t = smoothStep(seatTimer / 0.50f);
                anim.setManualPoseMode(true);
                Vector3f exitPos = activeSeat.getApproachPos();
                seatPosScratch.interpolateLocal(activeSeat.getActivePos(), exitPos, t);
                model.setRootTransform(seatPosScratch, activeSeat.getActiveYaw(), 0f);
                applySeatedDrinkPose(anim, 1f - t, 0f, isHoldingDrink() ? 1f : 0f);
                if (t >= 1f) {
                    player.getPosition().set(exitPos.x, 0f, exitPos.z);
                    reservations.release(activeSeat.getId(), EquipmentReservationManager.PLAYER_ID);
                    activeSeat = null;
                    seatPhase = SeatPhase.NONE;
                    anim.setManualPoseMode(false);
                    model.setRootTransform(player.getPosition(), player.getFacingYaw(), 0f);
                }
            }
            default -> {}
        }

        return notification;
    }

    private String applyOneSipEffects(CharacterStats stats) {
        if (heldDrink == null || sipsRemaining <= 0) {
            return null;
        }
        CafeDrinkType drink = heldDrink;
        sipsRemaining--;
        double frac = 1.0 / 3.0;
        stats.restoreEnergy(drink.getEnergyRestore() * frac);
        stats.heal(drink.getHpRestore() * frac);
        if (drink.getPreWorkoutSeconds() > 0 && sipsRemaining == 2) {
            stats.setPreWorkoutTimer(Math.max(stats.getPreWorkoutTimer(), drink.getPreWorkoutSeconds()));
        }
        if (drink.getRecoveryBonus() > 0) {
            stats.addMuscleGain(MuscleGroup.CORE, drink.getRecoveryBonus() * frac);
            stats.addPump(4.0);
        }

        if (sipsRemaining <= 0) {
            String doneName = drink.getDisplayName();
            if (seatPhase == SeatPhase.NONE) {
                // Keep cup until standing anim ends
            }
            return "Finished " + doneName + "! Energy " + (int) Math.round(stats.getEnergy())
                    + (drink.getPreWorkoutSeconds() > 0 ? " | Boost Active!" : "");
        }
        return "Sipping " + drink.getDisplayName() + " (" + sipsRemaining + " sips left) | Energy "
                + (int) Math.round(stats.getEnergy());
    }

    private void applySeatedDrinkPose(CharacterAnimationController anim,
                                      float sitBlend, float sipLift, float holdingBlend) {
        // Seated lower body (thighs horizontal, calves vertical, feet planted!)
        anim.setPelvisDrop(0.44f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -1.48f * sitBlend, 0f, 0.08f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 1.48f * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, 0.04f * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -1.48f * sitBlend, 0f, -0.08f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 1.48f * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.04f * sitBlend, 0f, 0f);

        // Relaxed torso with slight natural head tilt back while sipping
        anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.05f * sitBlend - 0.05f * sipLift, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.03f * sipLift, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.24f * sipLift, 0f, 0f);

        // Left arm rests comfortably on thigh/table edge
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.32f * sitBlend, -0.08f, -CharacterAnimationController.ARM_DOWN_Z + 0.14f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.22f + 0.92f * sitBlend);
        anim.setFingerCurl(true, 0.18f);

        // Right arm holds drink steadily above table and brings cup cleanly in front of mouth during sip!
        float armSwing = -0.32f * sitBlend - sipLift * 0.62f;
        float armTwist = 0.28f * sipLift;
        float armAbduct = 0.14f - 0.18f * sipLift;
        float elbowFlex = 0.20f + 0.84f * sitBlend + sipLift * 0.56f;
        anim.setBoneArmPosePronated(BoneSlot.UPPERARM_R, armSwing, armTwist, CharacterAnimationController.ARM_DOWN_Z - armAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbowFlex);
        anim.setBoneCharEuler(BoneSlot.HAND_R, -0.20f * sipLift, 0.12f * sipLift, 0.14f * sipLift);
        anim.setFingerCurl(false, 0.88f * holdingBlend);
    }

    public void forceCleanup(PlayerController player, PlayerModel model) {
        menuUI.close();
        clearDrinkProp();
        if (activeSeat != null) {
            reservations.release(activeSeat.getId(), EquipmentReservationManager.PLAYER_ID);
            if (player != null) {
                player.getPosition().set(activeSeat.getApproachPos().x, 0f, activeSeat.getApproachPos().z);
            }
            activeSeat = null;
        }
        seatPhase = SeatPhase.NONE;
        if (model != null) {
            model.getAnimController().setManualPoseMode(false);
        }
    }

    private static float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float lerpAngle(float current, float target, float t) {
        float diff = target - current;
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return current + diff * t;
    }
}
