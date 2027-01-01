package com.irontitan.jme.tasks;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.NpcManager;
import com.irontitan.jme.character.NpcManager.NpcAgent;
import com.irontitan.jme.env.GymMaterialLibrary;
import com.irontitan.jme.env.WeightPlateBuilder;
import com.irontitan.jme.env.WeightPlateBuilder.PlateSpec;
import com.irontitan.jme.exercise.ExerciseInteractionManager;
import com.irontitan.jme.exercise.ExerciseInteractionManager.ExerciseEventListener;
import com.irontitan.jme.exercise.ExerciseType;
import com.irontitan.model.CharacterStats;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Torus;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive Optional Gym Task & Trainer Assistance Manager (Part E):
 * - Spawns real pickable 3D weight plates, dumbbells, and sanitizer/towel props on the gym floor
 * - Visibly attaches carried objects to player's hand_r while transporting them to racks or trainers
 * - Highlights active pickup & dropoff targets with subtle animated gold ground rings
 * - Tracks real physical completion conditions (carrying plates to PlateTree, returning dumbbells
 *   to DumbbellRack, delivering dumbbell to Coach Kai, wiping Bench_2, demonstrating valid deadlifts)
 */
public final class GymTaskManager implements ExerciseEventListener {

    private static final class WorldPickup {
        final String label;
        final Vector3f position;
        final Node worldNode;
        final Node carryProp;
        boolean collected = false;

        WorldPickup(String label, Vector3f position, Node worldNode, Node carryProp) {
            this.label = label;
            this.position = position;
            this.worldNode = worldNode;
            this.carryProp = carryProp;
        }
    }

    private static final Vector3f PLATE_TREE_TARGET = new Vector3f(-5.50f, 0f, -9.10f);
    private static final Vector3f DUMBBELL_RACK_1_TARGET = new Vector3f(GymZoneBuilder.toWorldX(350), 0f, GymZoneBuilder.toWorldZ(330) + 0.75f);
    private static final Vector3f CLEANING_STATION_POS = new Vector3f(-5.20f, 0f, -4.40f);
    private static final Vector3f BENCH_2_CLEAN_POS = new Vector3f(GymZoneBuilder.toWorldX(250), 0f, GymZoneBuilder.toWorldZ(140) + 0.55f);

    private final GymMaterialLibrary mats;
    private final Node worldRoot;
    private final Node taskPropsRoot = new Node("GymTaskPropsRoot");
    private final Material highlightRingMat;
    private final GymTaskUI ui;
    private final NpcManager npcManager;
    private final CharacterStats playerStats;

    private final List<WorldPickup> pickups = new ArrayList<>();
    private Node dropoffBeacon;

    private GymTaskType activeTask = null;
    private int progressCount = 0;
    private int completedTasksCount = 0;
    private int nextRotationIndex = 0;

    private boolean carryingItem = false;
    private String carriedItemLabel = "";
    private Node carriedPropNode = null;
    private float wipingTimer = 0f;
    private float pulsePhase = 0f;

    public GymTaskManager(AssetManager assetManager,
                          GymMaterialLibrary mats,
                          Node worldRoot,
                          Node guiNode,
                          ExerciseInteractionManager exerciseManager,
                          NpcManager npcManager,
                          CharacterStats playerStats,
                          int screenW, int screenH) {
        this.mats = mats;
        this.worldRoot = worldRoot;
        this.npcManager = npcManager;
        this.playerStats = playerStats;
        this.ui = new GymTaskUI(assetManager, guiNode, screenW, screenH);
        this.highlightRingMat = GymMaterialLibrary.unshadedColor(assetManager, new ColorRGBA(0.96f, 0.78f, 0.24f, 1f));

        worldRoot.attachChild(taskPropsRoot);
        exerciseManager.addEventListener(this);
    }

    public boolean hasActiveTask() {
        return activeTask != null;
    }

    public GymTaskType getActiveTask() {
        return activeTask;
    }

    public boolean isCarryingItem() {
        return carryingItem;
    }

    public boolean isWipingBench() {
        return wipingTimer > 0f;
    }

    public int getProgressCount() {
        return progressCount;
    }

    public int getCompletedTasksCount() {
        return completedTasksCount;
    }

    /**
     * Starts an optional task suited to the trainer the player is talking to (or rotates cleanly).
     */
    public String startTaskFromTrainer(String trainerId) {
        if (activeTask != null) {
            return "You already have an active task: " + activeTask.getTitle() + "!";
        }
        GymTaskType chosen;
        if ("trainer_devon".equals(trainerId)) {
            chosen = (nextRotationIndex % 2 == 0)
                    ? GymTaskType.ORGANIZE_WEIGHT_PLATES
                    : GymTaskType.DEMONSTRATE_DEADLIFT_FORM;
        } else if ("coach_kai".equals(trainerId)) {
            chosen = GymTaskType.BRING_DUMBBELL_TO_TRAINER;
        } else if ("coach_maya".equals(trainerId)) {
            chosen = (nextRotationIndex % 2 == 0)
                    ? GymTaskType.RETURN_STRAY_DUMBBELLS
                    : GymTaskType.CLEAN_WORKOUT_BENCH;
        } else {
            GymTaskType[] all = GymTaskType.values();
            chosen = all[nextRotationIndex % all.length];
        }
        nextRotationIndex++;
        return startTask(chosen);
    }

    public String startTask(GymTaskType type) {
        if (type == null || activeTask != null) {
            return null;
        }
        clearProps();
        this.activeTask = type;
        this.progressCount = 0;
        this.carryingItem = false;
        this.carriedItemLabel = "";
        this.wipingTimer = 0f;

        switch (type) {
            case ORGANIZE_WEIGHT_PLATES -> {
                spawnFloorPlate("20 KG Plate", PlateSpec.KG_20, new Vector3f(-9.5f, 0f, -6.2f));
                spawnFloorPlate("15 KG Plate", PlateSpec.KG_15, new Vector3f(-11.8f, 0f, -7.2f));
                spawnFloorPlate("10 KG Plate", PlateSpec.KG_10, new Vector3f(-7.6f, 0f, -6.5f));
                createDropoffBeacon(PLATE_TREE_TARGET);
            }
            case RETURN_STRAY_DUMBBELLS -> {
                spawnFloorDumbbell("15 KG Dumbbell", 15, new Vector3f(-13.2f, 0f, -4.2f));
                spawnFloorDumbbell("15 KG Dumbbell", 15, new Vector3f(-12.2f, 0f, -5.8f));
                createDropoffBeacon(DUMBBELL_RACK_1_TARGET);
            }
            case BRING_DUMBBELL_TO_TRAINER -> {
                // Player picks a real dumbbell from DumbbellRack_1 and delivers it to Coach Kai!
                createDropoffBeacon(DUMBBELL_RACK_1_TARGET);
            }
            case CLEAN_WORKOUT_BENCH -> {
                createDropoffBeacon(CLEANING_STATION_POS);
            }
            case DEMONSTRATE_DEADLIFT_FORM -> {
                createDropoffBeacon(new Vector3f(-7.2f, 0.065f, -9.4f));
            }
        }

        SoundFX.playRepGood();
        refreshHud();
        return "TASK STARTED: " + type.getTitle() + " — " + type.getSummary();
    }

    public String getPromptHint(Vector3f playerPos) {
        if (activeTask == null) {
            return "";
        }
        if (wipingTimer > 0f) {
            return "Cleaning Bench Press #2...";
        }
        switch (activeTask) {
            case ORGANIZE_WEIGHT_PLATES -> {
                if (!carryingItem) {
                    WorldPickup p = findNearestPickup(playerPos, 2.0f);
                    if (p != null) {
                        return "Press [E] to Pick Up " + p.label;
                    }
                } else if (distXZ(playerPos, PLATE_TREE_TARGET) <= 2.35f) {
                    return "Press [E] to Rack " + carriedItemLabel + " (" + (progressCount + 1) + "/3)";
                }
            }
            case RETURN_STRAY_DUMBBELLS -> {
                if (!carryingItem) {
                    WorldPickup p = findNearestPickup(playerPos, 2.0f);
                    if (p != null) {
                        return "Press [E] to Pick Up " + p.label;
                    }
                } else if (distXZ(playerPos, DUMBBELL_RACK_1_TARGET) <= 2.45f) {
                    return "Press [E] to Return Dumbbell to Rack (" + (progressCount + 1) + "/2)";
                }
            }
            case BRING_DUMBBELL_TO_TRAINER -> {
                if (!carryingItem) {
                    if (distXZ(playerPos, DUMBBELL_RACK_1_TARGET) <= 2.55f) {
                        return "Press [E] to Grab 15 KG Dumbbell for Coach Kai";
                    }
                } else {
                    NpcAgent kai = npcManager.findAgentById("coach_kai");
                    if (kai != null && distXZ(playerPos, kai.getPosition()) <= 2.65f) {
                        return "Press [E] to Hand 15 KG Dumbbell to Coach Kai";
                    }
                }
            }
            case CLEAN_WORKOUT_BENCH -> {
                if (!carryingItem) {
                    if (distXZ(playerPos, CLEANING_STATION_POS) <= 2.25f) {
                        return "Press [E] to Grab Sanitizer & Towel";
                    }
                } else if (distXZ(playerPos, BENCH_2_CLEAN_POS) <= 2.30f) {
                    return "Press [E] to Clean & Prepare Bench Press #2";
                }
            }
            case DEMONSTRATE_DEADLIFT_FORM -> {
                // Uses normal DeadliftPlatform_1 [E] interaction!
            }
        }
        return "";
    }

    /**
     * Handles physical [E] pickup / dropoff / wiping actions for the active Gym Task.
     * Returns non-null status message if consumed, or null if not near a task interaction point.
     */
    public String tryHandleInteract(PlayerController player, PlayerModel model) {
        if (activeTask == null || wipingTimer > 0f) {
            return null;
        }
        Vector3f pPos = player.getPosition();

        switch (activeTask) {
            case ORGANIZE_WEIGHT_PLATES -> {
                if (!carryingItem) {
                    WorldPickup p = findNearestPickup(pPos, 2.0f);
                    if (p != null) {
                        p.collected = true;
                        p.worldNode.removeFromParent();
                        attachCarryProp(model, p.carryProp, p.label);
                        SoundFX.playPlateClang();
                        refreshHud();
                        return "Picked up " + p.label + "! Carry it to the Weight Plate Tree.";
                    }
                } else if (distXZ(pPos, PLATE_TREE_TARGET) <= 2.35f) {
                    detachCarryProp();
                    SoundFX.playPlateClang();
                    progressCount++;
                    if (progressCount >= activeTask.getRequiredSteps()) {
                        return completeActiveTask();
                    }
                    refreshHud();
                    return "Racked weight plate (" + progressCount + "/" + activeTask.getRequiredSteps() + ")!";
                }
            }
            case RETURN_STRAY_DUMBBELLS -> {
                if (!carryingItem) {
                    WorldPickup p = findNearestPickup(pPos, 2.0f);
                    if (p != null) {
                        p.collected = true;
                        p.worldNode.removeFromParent();
                        attachCarryProp(model, p.carryProp, p.label);
                        SoundFX.playDumbbellRack();
                        refreshHud();
                        return "Picked up " + p.label + "! Carry it back to Dumbbell Rack #1.";
                    }
                } else if (distXZ(pPos, DUMBBELL_RACK_1_TARGET) <= 2.45f) {
                    detachCarryProp();
                    SoundFX.playDumbbellRack();
                    progressCount++;
                    if (progressCount >= activeTask.getRequiredSteps()) {
                        return completeActiveTask();
                    }
                    refreshHud();
                    return "Returned dumbbell (" + progressCount + "/" + activeTask.getRequiredSteps() + ")!";
                }
            }
            case BRING_DUMBBELL_TO_TRAINER -> {
                if (!carryingItem) {
                    if (distXZ(pPos, DUMBBELL_RACK_1_TARGET) <= 2.55f) {
                        Node db = WeightPlateBuilder.buildDetailedDumbbellX("TaskCarryDB", 15, 0.060f, 0.048f, 0.14f, mats);
                        attachCarryProp(model, db, "15 KG Dumbbell");
                        SoundFX.playDumbbellRack();
                        refreshHud();
                        return "Grabbed 15 KG Dumbbell! Carry it to Coach Kai.";
                    }
                } else {
                    NpcAgent kai = npcManager.findAgentById("coach_kai");
                    if (kai != null && distXZ(pPos, kai.getPosition()) <= 2.65f) {
                        detachCarryProp();
                        SoundFX.playDumbbellRack();
                        kai.getInstance().getAnimController().triggerTimedAction(AnimState.WAVING, 1.8f);
                        progressCount = 1;
                        return completeActiveTask();
                    }
                }
            }
            case CLEAN_WORKOUT_BENCH -> {
                if (!carryingItem) {
                    if (distXZ(pPos, CLEANING_STATION_POS) <= 2.25f) {
                        Node towel = buildTowelCarryProp();
                        attachCarryProp(model, towel, "Sanitizer Towel");
                        SoundFX.playRepGood();
                        moveDropoffBeacon(BENCH_2_CLEAN_POS);
                        refreshHud();
                        return "Grabbed Sanitizer & Towel! Head to Bench Press #2 to wipe the pad.";
                    }
                } else if (distXZ(pPos, BENCH_2_CLEAN_POS) <= 2.30f) {
                    player.facePoint(new Vector3f(GymZoneBuilder.toWorldX(250), 0f, GymZoneBuilder.toWorldZ(140)));
                    model.triggerAction(AnimState.WIPING_BENCH, 1.65f);
                    wipingTimer = 1.65f;
                    SoundFX.playBenchAdjust();
                    refreshHud();
                    return "Wiping and sanitizing Bench Press #2...";
                }
            }
            default -> {}
        }
        return null;
    }

    public String update(float dt) {
        ui.update(dt);
        if (activeTask == null) {
            return null;
        }

        // Gentle pulsing scale on ground objective rings
        pulsePhase += dt * 3.8f;
        float scale = 1.0f + FastMath.sin(pulsePhase) * 0.08f;
        if (dropoffBeacon != null) {
            dropoffBeacon.setLocalScale(scale, 1f, scale);
            // Track Coach Kai's live position while carrying dumbbell to him!
            if (activeTask == GymTaskType.BRING_DUMBBELL_TO_TRAINER && carryingItem) {
                NpcAgent kai = npcManager.findAgentById("coach_kai");
                if (kai != null) {
                    dropoffBeacon.setLocalTranslation(kai.getPosition().x, 0.035f, kai.getPosition().z);
                }
            }
        }

        // Handle timed bench wiping completion
        if (wipingTimer > 0f) {
            wipingTimer -= dt;
            if (wipingTimer <= 0f) {
                detachCarryProp();
                progressCount = 1;
                return completeActiveTask();
            }
        }
        return null;
    }

    @Override
    public void onValidRepCompleted(ExerciseType type, String stationNodeName, int sessionReps) {
        if (activeTask == GymTaskType.DEMONSTRATE_DEADLIFT_FORM && type == ExerciseType.BARBELL_DEADLIFT) {
            progressCount++;
            if (progressCount >= activeTask.getRequiredSteps()) {
                completeActiveTask();
            } else {
                refreshHud();
            }
        }
    }

    @Override
    public void onDurationTick(ExerciseType type, String stationNodeName, float totalActiveSeconds, float dt) {
        // Not used for rep-based demonstrations
    }

    private String completeActiveTask() {
        GymTaskType finished = activeTask;
        detachCarryProp();
        clearProps();
        activeTask = null;
        completedTasksCount++;

        playerStats.addCash(finished.getRewardCash());
        playerStats.addXp(finished.getRewardXp());
        playerStats.addRespect(finished.getRewardRespect());

        SoundFX.playTaskComplete();
        ui.hideActiveTask();
        ui.showCompletedToast(finished);
        return "TASK COMPLETE: " + finished.getTitle() + " (+" + finished.getRewardCash()
                + " Cash, +" + finished.getRewardXp() + " XP)!";
    }

    private void refreshHud() {
        if (activeTask == null) {
            ui.hideActiveTask();
            return;
        }
        String stepText = switch (activeTask) {
            case ORGANIZE_WEIGHT_PLATES -> carryingItem
                    ? "Carry " + carriedItemLabel + " to the Weight Plate Tree (gold ring)"
                    : "Pick up a misplaced Olympic weight plate on the gym floor [E]";
            case RETURN_STRAY_DUMBBELLS -> carryingItem
                    ? "Carry 15 KG Dumbbell to Dumbbell Rack #1 (gold ring) [E]"
                    : "Pick up a stray dumbbell near the benches [E]";
            case BRING_DUMBBELL_TO_TRAINER -> carryingItem
                    ? "Carry 15 KG Dumbbell over to Coach Kai [E]"
                    : "Grab a 15 KG Dumbbell from Dumbbell Rack #1 [E]";
            case CLEAN_WORKOUT_BENCH -> wipingTimer > 0f
                    ? "Wiping down Bench Press #2..."
                    : (carryingItem ? "Walk to Bench Press #2 and press [E] to clean"
                    : "Grab Sanitizer & Towel at the Weight Cleaning Station [E]");
            case DEMONSTRATE_DEADLIFT_FORM -> "Perform 3 clean Deadlifts on the Olympic Platform [E]";
        };
        ui.showActiveTask(activeTask, stepText, progressCount, activeTask.getRequiredSteps());
    }

    private void spawnFloorPlate(String label, PlateSpec spec, Vector3f pos) {
        Node wrapper = new Node("FloorPickup_" + label);
        wrapper.setLocalTranslation(pos.x, 0.01f, pos.z);
        wrapper.attachChild(WeightPlateBuilder.buildFlatOlympicPlateY("FlatPlate_" + spec.kg, spec, mats));
        wrapper.attachChild(createHighlightRing(spec.radius + 0.14f));
        taskPropsRoot.attachChild(wrapper);

        Node carry = WeightPlateBuilder.buildOlympicPlateX("CarryPlate_" + spec.kg, spec, mats);
        pickups.add(new WorldPickup(label, pos.clone(), wrapper, carry));
    }

    private void spawnFloorDumbbell(String label, int kg, Vector3f pos) {
        Node wrapper = new Node("FloorPickup_" + label);
        wrapper.setLocalTranslation(pos.x, 0.068f, pos.z);
        wrapper.attachChild(WeightPlateBuilder.buildDetailedDumbbellX("FloorDB_" + kg, kg, 0.062f, 0.048f, 0.14f, mats));
        Node ring = createHighlightRing(0.24f);
        ring.setLocalTranslation(0f, -0.045f, 0f);
        wrapper.attachChild(ring);
        taskPropsRoot.attachChild(wrapper);

        Node carry = WeightPlateBuilder.buildDetailedDumbbellX("CarryDB_" + kg, kg, 0.060f, 0.048f, 0.14f, mats);
        pickups.add(new WorldPickup(label, pos.clone(), wrapper, carry));
    }

    private Node buildTowelCarryProp() {
        Node n = new Node("CarrySanitizerTowel");
        Geometry cloth = new Geometry("Cloth", new Box(0.08f, 0.025f, 0.09f));
        cloth.setMaterial(mats.towelWhite);
        n.attachChild(cloth);
        n.setShadowMode(ShadowMode.Off);
        return n;
    }

    private void createDropoffBeacon(Vector3f pos) {
        dropoffBeacon = createHighlightRing(0.55f);
        dropoffBeacon.setLocalTranslation(pos.x, 0.035f, pos.z);
        taskPropsRoot.attachChild(dropoffBeacon);
    }

    private void moveDropoffBeacon(Vector3f pos) {
        if (dropoffBeacon != null) {
            dropoffBeacon.setLocalTranslation(pos.x, 0.035f, pos.z);
        }
    }

    private Node createHighlightRing(float radius) {
        Node n = new Node("TaskRing");
        Geometry torus = new Geometry("RingGeo", new Torus(24, 8, 0.020f, radius));
        torus.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        torus.setMaterial(highlightRingMat);
        torus.setShadowMode(ShadowMode.Off);
        n.attachChild(torus);
        return n;
    }

    private void attachCarryProp(PlayerModel model, Node prop, String label) {
        detachCarryProp();
        Node handR = model.getAttachmentsNode("hand_r");
        if (handR != null) {
            prop.setLocalTranslation(0.02f, 0.07f, 0.03f);
            prop.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
            handR.attachChild(prop);
        }
        carryingItem = true;
        carriedItemLabel = label;
        carriedPropNode = prop;
    }

    private void detachCarryProp() {
        if (carriedPropNode != null) {
            carriedPropNode.removeFromParent();
            carriedPropNode = null;
        }
        carryingItem = false;
        carriedItemLabel = "";
    }

    private void clearProps() {
        pickups.clear();
        dropoffBeacon = null;
        taskPropsRoot.detachAllChildren();
    }

    private WorldPickup findNearestPickup(Vector3f pPos, float radius) {
        WorldPickup best = null;
        float bestD2 = radius * radius;
        for (WorldPickup p : pickups) {
            if (p.collected) continue;
            float dx = p.position.x - pPos.x;
            float dz = p.position.z - pPos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 <= bestD2) {
                bestD2 = d2;
                best = p;
            }
        }
        return best;
    }

    private float distXZ(Vector3f a, Vector3f b) {
        float dx = a.x - b.x;
        float dz = a.z - b.z;
        return FastMath.sqrt(dx * dx + dz * dz);
    }
}
