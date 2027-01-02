package com.irontitan.jme.exercise;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.env.GymMaterialLibrary;
import com.irontitan.model.CharacterStats;
import com.jme3.asset.AssetManager;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Coordinates Phase 1 gym exercise interactions (Bench Press, Barbell Back Squat, Dumbbell Bicep Curl):
 * equipment detection, state machine lifecycle, prop attachment, rep counting, and CharacterStats progression.
 */
public class ExerciseInteractionManager {

    public static final class StationBinding {
        private final String nodeName;
        private final ExerciseType type;
        private final Vector3f position;
        private final float interactRadius;

        public StationBinding(String nodeName, ExerciseType type, float x, float z, float interactRadius) {
            this.nodeName = nodeName;
            this.type = type;
            this.position = new Vector3f(x, 0f, z);
            this.interactRadius = interactRadius;
        }

        public String getNodeName() {
            return nodeName;
        }

        public ExerciseType getType() {
            return type;
        }

        public Vector3f getPosition() {
            return position;
        }

        public float getInteractRadius() {
            return interactRadius;
        }
    }

    public interface ExerciseEventListener {
        void onValidRepCompleted(ExerciseType type, String stationNodeName, int sessionReps);
        void onDurationTick(ExerciseType type, String stationNodeName, float totalActiveSeconds, float dt);
    }

    private final List<StationBinding> stations = List.of(
            // Indoor Free Weights & Combat
            new StationBinding("Bench_1", ExerciseType.BENCH_PRESS, GymZoneBuilder.toWorldX(130), GymZoneBuilder.toWorldZ(140), 2.5f),
            new StationBinding("Bench_2", ExerciseType.BENCH_PRESS, GymZoneBuilder.toWorldX(250), GymZoneBuilder.toWorldZ(140), 2.5f),
            new StationBinding("SquatRack_1", ExerciseType.BARBELL_SQUAT, GymZoneBuilder.toWorldX(390), GymZoneBuilder.toWorldZ(120), 2.6f),
            new StationBinding("SquatRack_2", ExerciseType.BARBELL_SQUAT, GymZoneBuilder.toWorldX(1060), GymZoneBuilder.toWorldZ(310), 2.6f),
            new StationBinding("DeadliftPlatform_1", ExerciseType.BARBELL_DEADLIFT, -7.2f, -9.4f, 2.6f),
            new StationBinding("DumbbellRack_1", ExerciseType.DUMBBELL_BICEP_CURL, GymZoneBuilder.toWorldX(350), GymZoneBuilder.toWorldZ(330), 2.5f),
            new StationBinding("DumbbellRack_2", ExerciseType.DUMBBELL_BICEP_CURL, GymZoneBuilder.toWorldX(1440), GymZoneBuilder.toWorldZ(325), 2.5f),
            new StationBinding("HeavyBag_1", ExerciseType.BOXING_BAG, GymZoneBuilder.toWorldX(1280), GymZoneBuilder.toWorldZ(610), 2.4f),
            new StationBinding("HeavyBag_2", ExerciseType.BOXING_BAG, GymZoneBuilder.toWorldX(1420), GymZoneBuilder.toWorldZ(610), 2.4f),
            // Indoor Strength & Cardio Challenge Stations
            new StationBinding("PecDeckMachine_1", ExerciseType.PEC_DECK, 13.4f, -9.5f, 2.5f),
            new StationBinding("ShoulderPressMachine_1", ExerciseType.SHOULDER_PRESS, 11.2f, -2.5f, 2.4f),
            new StationBinding("Treadmill_1", ExerciseType.TREADMILL_RUN, GymZoneBuilder.toWorldX(110), GymZoneBuilder.toWorldZ(680), 2.3f),
            new StationBinding("Treadmill_2", ExerciseType.TREADMILL_RUN, GymZoneBuilder.toWorldX(215), GymZoneBuilder.toWorldZ(680), 2.3f),
            new StationBinding("SpinBike_1", ExerciseType.SPIN_CYCLING, GymZoneBuilder.toWorldX(335), GymZoneBuilder.toWorldZ(690), 2.1f),
            new StationBinding("SpinBike_2", ExerciseType.SPIN_CYCLING, GymZoneBuilder.toWorldX(210), GymZoneBuilder.toWorldZ(890), 2.1f),
            // Phase 5 Outdoor Street Workout Courtyard Stations
            new StationBinding("StreetPullUp_1", ExerciseType.PULL_UPS, -1.2f, -16.8f, 2.1f),
            new StationBinding("StreetPullUp_2", ExerciseType.PULL_UPS, 1.0f, -16.8f, 2.1f),
            new StationBinding("StreetDipBars_1", ExerciseType.DIPS, 3.4f, -16.8f, 2.1f),
            new StationBinding("StreetDipBars_2", ExerciseType.DIPS, 3.4f, -20.2f, 2.1f),
            new StationBinding("StreetPushUpMat_1", ExerciseType.PUSH_UPS, -6.2f, -16.4f, 2.1f),
            new StationBinding("StreetPlankMat_1", ExerciseType.PLANKS, -6.2f, -19.8f, 2.1f),
            new StationBinding("StreetSquatPad_1", ExerciseType.BODYWEIGHT_SQUATS, -9.8f, -17.0f, 2.2f)
    );

    private final Map<ExerciseType, ExerciseController> controllers = new EnumMap<>(ExerciseType.class);
    private final java.util.List<ExerciseEventListener> listeners = new java.util.ArrayList<>();
    private final ExerciseProps props;
    private final Node worldRoot;
    private final CharacterStats playerStats;

    private ExerciseState state = ExerciseState.IDLE;
    private ExerciseController activeController;
    private Node activeStationNode;
    private String activeStationBindingName;
    private float stateTimer = 0f;
    private float repProgress = 0f;
    private float activeExerciseSeconds = 0f;
    private int currentReps = 0;
    private boolean repCountedThisCycle = false;

    public ExerciseInteractionManager(AssetManager assetManager, Node worldRoot, CharacterStats playerStats) {
        this(assetManager, new GymMaterialLibrary(assetManager), worldRoot, playerStats);
    }

    public ExerciseInteractionManager(AssetManager assetManager, GymMaterialLibrary materials,
                                      Node worldRoot, CharacterStats playerStats) {
        this.worldRoot = worldRoot;
        this.playerStats = playerStats;
        this.props = new ExerciseProps(materials);

        controllers.put(ExerciseType.BENCH_PRESS, new BenchPressController());
        controllers.put(ExerciseType.BARBELL_SQUAT, new SquatController());
        controllers.put(ExerciseType.BARBELL_DEADLIFT, new DeadliftController());
        controllers.put(ExerciseType.DUMBBELL_BICEP_CURL, new BicepCurlController());
        controllers.put(ExerciseType.BOXING_BAG, new HeavyBagController(assetManager));
        controllers.put(ExerciseType.PEC_DECK, new PecDeckController());
        controllers.put(ExerciseType.SHOULDER_PRESS, new CardioAndMachineController(ExerciseType.SHOULDER_PRESS));
        controllers.put(ExerciseType.TREADMILL_RUN, new CardioAndMachineController(ExerciseType.TREADMILL_RUN));
        controllers.put(ExerciseType.SPIN_CYCLING, new CardioAndMachineController(ExerciseType.SPIN_CYCLING));
        controllers.put(ExerciseType.PULL_UPS, new PullUpController());
        controllers.put(ExerciseType.DIPS, new DipController());
        controllers.put(ExerciseType.PUSH_UPS, new PushUpController());
        controllers.put(ExerciseType.PLANKS, new PlankController());
        controllers.put(ExerciseType.BODYWEIGHT_SQUATS, new BodyweightSquatController());
    }

    public void addEventListener(ExerciseEventListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public float getActiveExerciseSeconds() {
        return activeExerciseSeconds;
    }

    public float getRepProgress() {
        return repProgress;
    }

    public boolean isActive() {
        return state != ExerciseState.IDLE;
    }

    public ExerciseState getState() {
        return state;
    }

    public int getCurrentReps() {
        return currentReps;
    }

    public ExerciseType getActiveType() {
        return activeController != null ? activeController.getType() : null;
    }

    public boolean isBoxingBagActive() {
        return state != ExerciseState.IDLE && activeController instanceof HeavyBagController;
    }

    public HeavyBagController getActiveHeavyBagController() {
        return (activeController instanceof HeavyBagController hb && state != ExerciseState.IDLE) ? hb : null;
    }

    public PecDeckController getActivePecDeckController() {
        return (activeController instanceof PecDeckController pd && state != ExerciseState.IDLE) ? pd : null;
    }

    public String getActiveStationName() {
        return activeStationBindingName != null ? activeStationBindingName
                : (activeStationNode != null ? activeStationNode.getName() : null);
    }

    public StationBinding findNearestStationPublic(Vector3f playerPos) {
        return findNearestStation(playerPos);
    }

    public StationBinding findStationByNodeName(String nodeName) {
        if (nodeName == null) return null;
        for (StationBinding s : stations) {
            if (nodeName.equals(s.getNodeName())) return s;
        }
        return null;
    }

    public String getPromptHint(Vector3f playerPos) {
        if (isActive()) {
            ExerciseType t = activeController.getType();
            if (t.isDurationBased()) {
                return t.getDisplayName() + " | Time: " + String.format("%.1fs", activeExerciseSeconds) + " | Press [E] to finish";
            }
            return t.getDisplayName() + " | Valid Reps: " + currentReps + " | Press [E] to finish";
        }
        StationBinding nearest = findNearestStation(playerPos);
        if (nearest != null) {
            return "Press [E] to Start " + nearest.getType().getDisplayName();
        }
        return "";
    }

    /**
     * Starts a specific exercise station directly by node name (used by Fitness Challenges & verification).
     */
    public String startStationDirectly(String stationNodeName, PlayerController player, PlayerModel model) {
        if (state != ExerciseState.IDLE) {
            return null;
        }
        StationBinding binding = findStationByNodeName(stationNodeName);
        if (binding == null) {
            return null;
        }
        return beginStation(binding, player, model);
    }

    public String requestFinish() {
        if (state == ExerciseState.EXERCISING || state == ExerciseState.READY
                || state == ExerciseState.APPROACHING || state == ExerciseState.POSITIONING) {
            state = ExerciseState.COMPLETING;
            stateTimer = 0f;
            return "Finishing " + activeController.getType().getDisplayName() + "...";
        }
        return null;
    }

    /**
     * Immediately cleans up any active exercise and returns cleanly to IDLE (used by verification & hard resets).
     */
    public void forceResetIdle(PlayerController player, PlayerModel model) {
        if (activeController != null) {
            activeController.cleanup(activeStationNode, props, model);
            if (player != null) {
                player.getPosition().set(activeController.getExitPoint());
                model.setRootTransform(player.getPosition(), player.getFacingYaw(), 0f);
            }
        }
        activeController = null;
        activeStationNode = null;
        activeStationBindingName = null;
        state = ExerciseState.IDLE;
        stateTimer = 0f;
        currentReps = 0;
        repProgress = 0f;
        activeExerciseSeconds = 0f;
        repCountedThisCycle = false;
    }

    /**
     * Handles [E] press: starts nearest interactive exercise if IDLE, or finishes & exits safely if active.
     * Prevents starting another exercise while one is active.
     */
    public String handleInteract(PlayerController player, PlayerModel model) {
        if (state == ExerciseState.EXERCISING || state == ExerciseState.READY
                || state == ExerciseState.APPROACHING || state == ExerciseState.POSITIONING) {
            state = ExerciseState.COMPLETING;
            stateTimer = 0f;
            return "Finishing " + activeController.getType().getDisplayName() + " (" + currentReps + " reps)...";
        }
        if (state != ExerciseState.IDLE) {
            return "Finishing " + activeController.getType().getDisplayName() + "...";
        }

        StationBinding nearest = findNearestStation(player.getPosition());
        if (nearest == null) {
            return null;
        }
        return beginStation(nearest, player, model);
    }

    private String beginStation(StationBinding nearest, PlayerController player, PlayerModel model) {
        if (playerStats.getEnergy() < nearest.getType().getEnergyCostPerRep()) {
            return "Low Energy! Visit the Recovery Cafe or rest a moment.";
        }

        activeController = controllers.get(nearest.getType());
        Spatial found = worldRoot.getChild(nearest.getNodeName());
        activeStationNode = (found instanceof Node n) ? n : null;
        activeStationBindingName = nearest.getNodeName();

        currentReps = 0;
        repProgress = 0f;
        activeExerciseSeconds = 0f;
        repCountedThisCycle = false;
        state = ExerciseState.APPROACHING;
        stateTimer = 0f;

        activeController.begin(activeStationNode, nearest.getPosition(), player, model, props, worldRoot);
        switch (nearest.getType()) {
            case BENCH_PRESS, PEC_DECK -> SoundFX.playBenchAdjust();
            case BARBELL_SQUAT, BARBELL_DEADLIFT -> SoundFX.playPlateClang();
            case DUMBBELL_BICEP_CURL, SHOULDER_PRESS -> SoundFX.playDumbbellRack();
            case BOXING_BAG -> SoundFX.playPunch();
            case PULL_UPS, DIPS, PUSH_UPS, PLANKS, BODYWEIGHT_SQUATS -> SoundFX.playCalisthenicsEffort();
            case TREADMILL_RUN, SPIN_CYCLING -> SoundFX.playRepGood();
        }
        return "Starting " + nearest.getType().getDisplayName() + "...";
    }

    /**
     * Updates the active exercise state machine, skeletal pose, prop attachment, and rep counting.
     * Returns a HUD message when a rep completes, or null otherwise.
     */
    public String update(float tpf, PlayerController player, PlayerModel model) {
        playerStats.updateTimers(tpf);
        if (state == ExerciseState.IDLE) {
            playerStats.restoreEnergy(playerStats.getEnergyRegenPerSecond() * tpf);
            return null;
        }
        if (activeController == null) {
            state = ExerciseState.IDLE;
            return null;
        }

        String notification = null;
        stateTimer += tpf;

        switch (state) {
            case APPROACHING -> {
                Vector3f target = activeController.getApproachPoint();
                Vector3f pos = player.getPosition();
                float dx = target.x - pos.x;
                float dz = target.z - pos.z;
                float distSq = dx * dx + dz * dz;
                if (distSq <= 0.04f || stateTimer >= 1.5f) {
                    pos.set(target);
                    state = ExerciseState.POSITIONING;
                    stateTimer = 0f;
                } else {
                    float dist = FastMath.sqrt(distSq);
                    float step = Math.min(dist, PlayerController.WALK_SPEED * tpf);
                    pos.x += (dx / dist) * step;
                    pos.z += (dz / dist) * step;
                    player.facePoint(target);
                }
                activeController.updatePose(state, 0f, 0f, tpf, player, model, props);
            }
            case POSITIONING -> {
                ExerciseType t = activeController.getType();
                float duration = (t == ExerciseType.BENCH_PRESS) ? 0.90f
                        : (t == ExerciseType.PEC_DECK ? 0.85f : 0.65f);
                float p = Math.min(1f, stateTimer / duration);
                activeController.updatePose(state, p, 0f, tpf, player, model, props);
                if (p >= 1f) {
                    state = ExerciseState.READY;
                    stateTimer = 0f;
                }
            }
            case READY -> {
                ExerciseType t = activeController.getType();
                float duration = (t == ExerciseType.BENCH_PRESS) ? 0.85f
                        : (t == ExerciseType.PEC_DECK ? 0.45f : 0.35f);
                float p = Math.min(1f, stateTimer / duration);
                activeController.updatePose(state, p, 0f, tpf, player, model, props);
                if (p >= 1f) {
                    state = ExerciseState.EXERCISING;
                    stateTimer = 0f;
                    repProgress = 0f;
                    repCountedThisCycle = false;
                }
            }
            case EXERCISING -> {
                float repDuration = activeController.getType().getRepDurationSeconds();
                activeExerciseSeconds += tpf;
                for (ExerciseEventListener l : listeners) {
                    l.onDurationTick(activeController.getType(), activeStationBindingName, activeExerciseSeconds, tpf);
                }
                repProgress += tpf / repDuration;
                if (repProgress >= 0.94f && !repCountedThisCycle) {
                    repCountedThisCycle = true;
                    notification = completeOneRep();
                    if (playerStats.getEnergy() < activeController.getType().getEnergyCostPerRep()) {
                        state = ExerciseState.COMPLETING;
                        stateTimer = 0f;
                        notification += " (Low Energy - Stopping)";
                    }
                }
                if (repProgress >= 1.0f) {
                    repProgress -= 1.0f;
                    repCountedThisCycle = false;
                }
                activeController.updatePose(state, 0f, repProgress, tpf, player, model, props);
            }
            case COMPLETING -> {
                float duration = activeController.getType() == ExerciseType.PEC_DECK ? 0.55f : 0.35f;
                float p = Math.min(1f, stateTimer / duration);
                activeController.updatePose(state, p, 0f, tpf, player, model, props);
                if (p >= 1f) {
                    state = ExerciseState.EXITING;
                    stateTimer = 0f;
                }
            }
            case EXITING -> {
                float duration = 0.55f;
                float p = Math.min(1f, stateTimer / duration);
                activeController.updatePose(state, p, 0f, tpf, player, model, props);
                if (p >= 1f) {
                    Vector3f exitPt = activeController.getExitPoint();
                    player.getPosition().set(exitPt);
                    activeController.cleanup(activeStationNode, props, model);
                    if (currentReps > 0) {
                        playerStats.incrementWorkoutsCompleted();
                    }
                    activeController = null;
                    activeStationNode = null;
                    activeStationBindingName = null;
                    state = ExerciseState.IDLE;
                    stateTimer = 0f;
                }
            }
            default -> {}
        }

        return notification;
    }

    private String completeOneRep() {
        ExerciseType type = activeController.getType();
        if (!playerStats.spendEnergy(type.getEnergyCostPerRep())) {
            return type.getDisplayName() + " | Reps: " + currentReps;
        }
        currentReps++;
        playerStats.addMuscleGain(type.getPrimaryMuscle(), type.getPrimaryGain());
        playerStats.addMuscleGain(type.getSecondaryMuscle(), type.getSecondaryGain());
        playerStats.addPump(7.5);
        boolean leveledUp = playerStats.addXp(type.getXpPerRep());

        switch (type) {
            case BENCH_PRESS, BARBELL_SQUAT, BARBELL_DEADLIFT -> SoundFX.playBenchPressEffort(currentReps % 3 == 0);
            case DUMBBELL_BICEP_CURL, SHOULDER_PRESS -> SoundFX.playDumbbellRack();
            case PEC_DECK -> SoundFX.playCableMachineSlide();
            case BOXING_BAG -> SoundFX.playRepGood();
            case PULL_UPS, DIPS, PUSH_UPS, BODYWEIGHT_SQUATS -> SoundFX.playCalisthenicsEffort();
            case TREADMILL_RUN, SPIN_CYCLING, PLANKS -> SoundFX.playRepGood();
        }
        if (leveledUp) {
            SoundFX.playLevelUp();
        }
        for (ExerciseEventListener l : listeners) {
            l.onValidRepCompleted(type, activeStationBindingName, currentReps);
        }

        String msg = type.getDisplayName()
                + " | Rep #" + currentReps
                + " | " + type.getPrimaryMuscle().name() + " +" + String.format("%.2f", type.getPrimaryGain())
                + " | Lv " + playerStats.getLevel()
                + " | Energy " + (int) Math.round(playerStats.getEnergy());
        if (leveledUp) {
            msg += " | LEVEL UP!";
        }
        return msg;
    }

    private StationBinding findNearestStation(Vector3f playerPos) {
        StationBinding best = null;
        float bestDistSq = Float.MAX_VALUE;
        for (StationBinding station : stations) {
            float dx = station.position.x - playerPos.x;
            float dz = station.position.z - playerPos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 <= station.interactRadius * station.interactRadius && d2 < bestDistSq) {
                bestDistSq = d2;
                best = station;
            }
        }
        return best;
    }
}
