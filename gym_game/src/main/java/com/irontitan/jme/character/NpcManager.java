package com.irontitan.jme.character;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymCollisionWorld;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterModelFactory.CharacterInstance;
import com.irontitan.jme.env.GymMaterialLibrary;
import com.irontitan.jme.npc.EquipmentReservationManager;
import com.irontitan.jme.npc.GymActivitySpot;
import com.irontitan.jme.npc.GymNavGrid;
import com.irontitan.jme.npc.GymNavGrid.NavZone;
import com.irontitan.jme.npc.NpcConfig;
import com.irontitan.jme.npc.NpcDialogueLibrary;
import com.irontitan.jme.npc.NpcDialogueLibrary.AmbientExchange;
import com.irontitan.jme.npc.NpcExerciseRunner;
import com.irontitan.jme.npc.NpcMemory;
import com.irontitan.jme.npc.NpcMemory.InteractionType;
import com.irontitan.jme.npc.NpcPersonality;
import com.irontitan.jme.npc.NpcPropFactory;
import com.irontitan.jme.npc.NpcRole;
import com.irontitan.jme.npc.NpcState;
import com.jme3.asset.AssetManager;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.Camera.FrustumIntersect;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Phase 4 Master Living Open-World NPC System.
 * Orchestrates a pooled population of diverse gym members, trainers, receptionist, security,
 * and casual visitors with independent finite-state AI, A* navigation, equipment reservations,
 * realistic exercise/rest/cafe/phone animations, social conversations, trainer coaching,
 * player reactions, entrance/exit door lifecycle, and distance-based LOD optimization.
 */
public class NpcManager {

    public static final class NpcAgent {
        private final CharacterDefinition definition;
        private final CharacterInstance instance;
        private final NpcMemory memory = new NpcMemory();
        private final NpcExerciseRunner exerciseRunner;

        private final Vector3f position;
        private final Vector3f homePosition;
        private final Vector3f destination = new Vector3f();
        private final Vector3f lastProgressPos = new Vector3f();
        private final List<Vector3f> path = new ArrayList<>();
        private int pathIndex = 0;

        private float facingYaw;
        private float bodyPitch = 0f;
        private final float[] yawPitchScratch = new float[2];
        private final Quaternion rotScratch = new Quaternion();

        private NpcState state = NpcState.IDLE;
        private NpcState pendingAfterWalk = NpcState.IDLE;
        private float stateTimer = 1.5f;
        private float stuckTimer = 0f;
        private float walkPhase = 0f;
        private int lastStepHalfCycle = 0;

        private boolean activeInGym;
        private boolean pausedForCinematic = false;
        private boolean runningLocomotion = false;
        private int entranceSubStage = 0;
        private int leaveSubStage = 0;
        private int activitiesCompleted = 0;
        private int activitiesBeforeLeave = 4;

        private GymActivitySpot reservedSpot;
        private GymActivitySpot waitingSpot;
        private String lastSpotId;
        private NpcAgent socialPartner;
        private NpcAgent coachingTarget;
        private String pendingSocialSecondLine;
        private float pendingSocialSecondTimer = 0f;

        private float playerReactionCooldown = 0f;
        private float aiLodAccum = 0f;
        private float animAccum = 0f;
        private int frameToggle = 0;
        private boolean castingShadow = true;
        private String lodLabel = "FULL";
        private String statusDetail = "Idle";
        private AngryFaceDeformer angryFaceDeformer;

        public NpcAgent(CharacterDefinition definition,
                        CharacterInstance instance,
                        NpcExerciseRunner exerciseRunner) {
            this.definition = definition;
            this.instance = instance;
            this.exerciseRunner = exerciseRunner;
            this.position = new Vector3f(definition.getSpawnX(), 0f, definition.getSpawnZ());
            this.homePosition = this.position.clone();
            this.destination.set(this.position);
            this.lastProgressPos.set(this.position);
            this.facingYaw = definition.getFacingYaw();
            this.activeInGym = definition.isInitiallyActive();
        }

        public CharacterDefinition getDefinition() {
            return definition;
        }

        public CharacterInstance getInstance() {
            return instance;
        }

        public NpcMemory getMemory() {
            return memory;
        }

        public Vector3f getPosition() {
            return position;
        }

        public float getFacingYaw() {
            return facingYaw;
        }

        public void setFacingYaw(float yaw) {
            this.facingYaw = yaw;
        }

        public void setBodyPitch(float pitch) {
            this.bodyPitch = pitch;
        }

        public NpcExerciseRunner getExerciseRunner() {
            return exerciseRunner;
        }

        public NpcState getState() {
            return state;
        }

        public boolean isActiveInGym() {
            return activeInGym;
        }

        public GymActivitySpot getReservedSpot() {
            return reservedSpot;
        }

        public Vector3f getDestination() {
            return destination;
        }

        public String getLodLabel() {
            return lodLabel;
        }

        public String getStatusDetail() {
            return statusDetail;
        }

        public NpcAgent getSocialPartner() {
            return socialPartner;
        }

        public void setPausedForCinematic(boolean paused) {
            this.pausedForCinematic = paused;
            if (paused) {
                this.path.clear();
                this.bodyPitch = 0f;
                if (this.exerciseRunner != null && this.exerciseRunner.isRunning()) {
                    this.exerciseRunner.abortAndResetToFloor(this.instance, this.position);
                }
            } else if (this.state == NpcState.PLAYER_DIALOGUE) {
                this.state = NpcState.IDLE;
                this.stateTimer = 1.2f;
                this.statusDetail = "Resuming Routine";
                this.instance.getAnimController().setLocomotionState(AnimState.IDLE);
            }
        }
    }

    private final List<NpcAgent> agents = new ArrayList<>();
    private final Node npcRoot = new Node("NpcRoot");
    private final Random rng = new Random(42);

    private final NpcConfig config;
    private final GymNavGrid navGrid;
    private final EquipmentReservationManager reservations;
    private final NpcDialogueLibrary dialogueLibrary;

    private float gameTime = 0f;
    private float spawnTimer = 9.0f;
    private float doorOpenAmount = 0f;
    private float ambientSubtitleTimer = 0f;
    private float ambientSubtitleCooldown = 0f;
    private String ambientSubtitleSpeaker = "";
    private String ambientSubtitleText = "";
    private float npcFootstepAudioCooldown = 0f;
    private float npcEquipAudioCooldown = 0f;
    private int nearbyTalkingPairs = 0;
    private float shadowDistance = 22.0f;

    // Reusable scratch vectors (zero per-frame heap allocation)
    private final Vector3f steerScratch = new Vector3f();

    public NpcManager(CharacterModelFactory factory,
                      AssetManager assetManager,
                      Node worldRoot,
                      GymCollisionWorld collision,
                      NpcConfig config) {
        this(factory, assetManager, new GymMaterialLibrary(assetManager), worldRoot, collision, config);
    }

    public NpcManager(CharacterModelFactory factory,
                      AssetManager assetManager,
                      GymMaterialLibrary materials,
                      Node worldRoot,
                      GymCollisionWorld collision,
                      NpcConfig config) {
        this.config = config != null ? config : new NpcConfig();
        this.navGrid = new GymNavGrid(collision);
        this.reservations = new EquipmentReservationManager();
        this.dialogueLibrary = new NpcDialogueLibrary();
        NpcPropFactory propFactory = new NpcPropFactory(assetManager, materials);

        for (CharacterDefinition def : CharacterRoster.createNpcRoster()) {
            CharacterInstance inst = factory.createCharacter(def.getId(), def.getAppearance());
            NpcExerciseRunner runner = new NpcExerciseRunner(def.getId(), worldRoot, propFactory);
            NpcAgent agent = new NpcAgent(def, inst, runner);

            // Snap non-receptionist active spawns onto verified walkable floor cells
            if (def.isInitiallyActive() && def.getNpcRole() != NpcRole.RECEPTIONIST) {
                Vector3f safe = navGrid.findNearestWalkable(def.getSpawnX(), def.getSpawnZ());
                agent.position.set(safe);
                agent.homePosition.set(safe);
            }

            agent.activitiesBeforeLeave = randInt(this.config.minActivitiesBeforeLeave, this.config.maxActivitiesBeforeLeave);
            agent.stateTimer = 0.6f + rng.nextFloat() * 3.2f;
            inst.getRootNode().setLocalTranslation(agent.position);
            inst.getRootNode().setLocalRotation(new Quaternion().fromAngleAxis(agent.facingYaw, Vector3f.UNIT_Y));
            inst.getAnimController().setPhaseOffset(rng.nextFloat() * FastMath.TWO_PI);
            inst.getAnimController().setLocomotionState(def.getDefaultIdleAnim());

            if (agent.activeInGym) {
                npcRoot.attachChild(inst.getRootNode());
            }
            agents.add(agent);
        }

        seedInitialGymActivities();
    }

    /**
     * Gives initial NPCs immediate diverse starting intentions (exercising, cafe seating,
     * patrolling, coaching, socializing) so the gym feels immediately alive upon entry,
     * while keeping Bench_1 free for player and Elena standing upright for character verification.
     */
    private void seedInitialGymActivities() {
        for (NpcAgent agent : agents) {
            if (!agent.activeInGym) {
                continue;
            }
            String id = agent.definition.getId();
            if (agent.definition.getNpcRole() == NpcRole.RECEPTIONIST) {
                String staffSpotId = "sofia_barista".equals(id) ? "Cafe_Barista_Counter" : "Reception_Desk_Staff";
                GymActivitySpot desk = reservations.getSpot(staffSpotId);
                if (desk != null && reservations.tryReserve(desk.getId(), id)) {
                    agent.reservedSpot = desk;
                    agent.position.set(desk.getActivePos());
                    agent.facingYaw = desk.getActiveYaw();
                    agent.state = NpcState.IDLE;
                    agent.stateTimer = 4.0f;
                    agent.statusDetail = "sofia_barista".equals(id) ? "Serving Cafe Drinks" : "Front Desk";
                    applyTransform(agent);
                }
                continue;
            }
            if (agent.definition.getNpcRole() == NpcRole.TRAINER) {
                agent.exerciseRunner.attachClipboardProp(agent.instance);
                agent.state = NpcState.IDLE;
                agent.stateTimer = 1.0f + rng.nextFloat() * 2.0f;
                agent.statusDetail = "Ready to Coach";
                continue;
            }

            // Pre-assign a varied mix of immediate destinations (leaving Bench_1 & Elena clean on frame 0)
            switch (id) {
                case "big_marcus" -> startWalkingToSpot(agent, reservations.getSpot("Bench_2"), NpcState.EXERCISING);
                case "viktor" -> startWalkingToSpot(agent, reservations.getSpot("LatPulldown_1"), NpcState.EXERCISING);
                case "mia" -> startWalkingToSpot(agent, reservations.getSpot("StreetPullUp_2"), NpcState.EXERCISING);
                case "alex" -> startWalkingToSpot(agent, reservations.getSpot("StreetDipBars_1"), NpcState.EXERCISING);
                case "tiny_tim" -> startWalkingToSpot(agent, reservations.getSpot("ShakeBar_Stool_1"), NpcState.RESTING);
                case "sara" -> startWalkingToSpot(agent, reservations.getSpot("CafeTable_1_ChairW"), NpcState.RESTING);
                case "daniel" -> startWalkingToSpot(agent, reservations.getSpot("SpinBike_1"), NpcState.EXERCISING);
                case "chad" -> startWalkingToSpot(agent, reservations.getSpot("DumbbellRack_1"), NpcState.EXERCISING);
                default -> {
                    agent.state = NpcState.IDLE;
                    agent.stateTimer = 0.8f + rng.nextFloat() * 2.8f;
                }
            }
        }
    }

    public Node getNpcRoot() {
        return npcRoot;
    }

    public List<NpcAgent> getAgents() {
        return agents;
    }

    public NpcConfig getConfig() {
        return config;
    }

    public EquipmentReservationManager getReservations() {
        return reservations;
    }

    public NpcDialogueLibrary getDialogueLibrary() {
        return dialogueLibrary;
    }

    public GymNavGrid getNavGrid() {
        return navGrid;
    }

    public float getEntranceDoorOpenAmount() {
        return doorOpenAmount;
    }

    public int getNearbyTalkingPairs() {
        return nearbyTalkingPairs;
    }

    public void setShadowDistance(float shadowDistance) {
        this.shadowDistance = Math.max(8f, shadowDistance);
    }

    public int getActiveNpcCount() {
        int count = 0;
        for (NpcAgent a : agents) {
            if (a.activeInGym) count++;
        }
        return count;
    }

    public boolean hasAmbientSubtitle() {
        return ambientSubtitleTimer > 0f && !ambientSubtitleText.isEmpty();
    }

    public String getAmbientSubtitleSpeaker() {
        return ambientSubtitleSpeaker;
    }

    public String getAmbientSubtitleText() {
        return ambientSubtitleText;
    }

    /** Backwards-compatible update overloads. */
    public void update(float tpf, GymCollisionWorld collision, Vector3f playerPos) {
        update(tpf, collision, playerPos, false, null, null);
    }

    public void update(float tpf,
                       GymCollisionWorld collision,
                       Vector3f playerPos,
                       boolean playerExercising,
                       String playerActiveStationName) {
        update(tpf, collision, playerPos, playerExercising, playerActiveStationName, null);
    }

    /**
     * Phase 8 Frustum-Aware & LOD-Tiered NPC update tick: syncs player reservations, runs autonomous AI,
     * and smoothly throttles off-screen/distant NPC skeletal updates while keeping nearby & reflected NPCs at full rate.
     */
    public void update(float tpf,
                       GymCollisionWorld collision,
                       Vector3f playerPos,
                       boolean playerExercising,
                       String playerActiveStationName,
                       Camera mainCam) {
        gameTime += tpf;
        reservations.syncPlayerStation(playerActiveStationName);

        if (ambientSubtitleTimer > 0f) {
            ambientSubtitleTimer = Math.max(0f, ambientSubtitleTimer - tpf);
        }
        if (ambientSubtitleCooldown > 0f) {
            ambientSubtitleCooldown = Math.max(0f, ambientSubtitleCooldown - tpf);
        }
        if (npcFootstepAudioCooldown > 0f) {
            npcFootstepAudioCooldown = Math.max(0f, npcFootstepAudioCooldown - tpf);
        }
        if (npcEquipAudioCooldown > 0f) {
            npcEquipAudioCooldown = Math.max(0f, npcEquipAudioCooldown - tpf);
        }

        // Controlled population entrance spawner (pool-based, never creates unbounded entities)
        updateEntranceSpawner(tpf);

        int pathfindsUsed = 0;
        boolean someoneAtEntranceDoor = playerPos.distanceSquared(GymNavGrid.ENTRANCE_DOOR_THRESHOLD) < 2.2f * 2.2f;
        int talkingNearCount = 0;

        for (NpcAgent agent : agents) {
            if (!agent.activeInGym) {
                continue;
            }
            if (agent.pausedForCinematic) {
                applyTransform(agent);
                agent.instance.getAnimController().update(tpf);
                continue;
            }

            float distToPlayer = agent.position.distance(playerPos);
            if (agent.position.distanceSquared(GymNavGrid.ENTRANCE_DOOR_THRESHOLD) < 2.25f * 2.25f) {
                someoneAtEntranceDoor = true;
            }
            if (agent.state == NpcState.TALKING && distToPlayer < 9.0f) {
                talkingNearCount++;
            }

            // Distance-based AI LOD optimization
            boolean runAiNow = true;
            float aiDt = tpf;
            if (distToPlayer <= config.fullAiDistance || agent.state == NpcState.PLAYER_DIALOGUE
                    || agent.state == NpcState.ENTERING_GYM || agent.state == NpcState.LEAVING_GYM) {
                agent.lodLabel = "FULL";
            } else if (distToPlayer <= config.midAiDistance) {
                agent.lodLabel = "MID";
                agent.aiLodAccum += tpf;
                if (agent.aiLodAccum >= config.midAiTickInterval) {
                    aiDt = agent.aiLodAccum;
                    agent.aiLodAccum = 0f;
                } else {
                    runAiNow = false;
                }
            } else {
                agent.lodLabel = "FAR";
                agent.aiLodAccum += tpf;
                if (agent.aiLodAccum >= config.farAiTickInterval) {
                    aiDt = agent.aiLodAccum;
                    agent.aiLodAccum = 0f;
                } else {
                    runAiNow = false;
                }
            }

            if (agent.playerReactionCooldown > 0f) {
                agent.playerReactionCooldown = Math.max(0f, agent.playerReactionCooldown - tpf);
            }

            // Smooth continuous movement & active exercises run every frame so there is never jitter/stutter
            if (agent.state == NpcState.WALKING || agent.state == NpcState.RUNNING) {
                stepPathMovement(agent, tpf, collision, playerPos, distToPlayer);
            } else if (agent.state == NpcState.EXERCISING || agent.state == NpcState.RESTING) {
                stepActiveRunner(agent, tpf, distToPlayer);
            } else if (agent.state == NpcState.ENTERING_GYM) {
                stepEnteringGym(agent, tpf, collision, playerPos);
            } else if (agent.state == NpcState.LEAVING_GYM) {
                stepLeavingGym(agent, tpf, collision, playerPos);
            }

            // State-machine decision logic runs at LOD frequency
            if (runAiNow) {
                pathfindsUsed = updateStateLogic(agent, aiDt, playerPos, distToPlayer, playerExercising, pathfindsUsed);
            }

            // Natural contextual head glance toward player for nearby NPCs
            updateHeadLookReaction(agent, playerPos, distToPlayer, playerExercising);

            // Distance-based shadow optimization: nearby NPCs cast & receive crisp shadows, distant NPCs skip shadow pass
            // Preserves hair, eyes, clothing, and facial geometry at ALL distances (zero pop-in or bald LOD!)
            boolean wantShadow = distToPlayer <= shadowDistance;
            if (wantShadow != agent.castingShadow) {
                agent.castingShadow = wantShadow;
                applyNpcShadowState(agent.instance.getRootNode(), wantShadow);
            }

            applyTransform(agent);

            // Frustum + distance skeletal animation throttling (zero quality loss for visible/nearby/mirror NPCs!)
            boolean offScreenFar = false;
            if (mainCam != null && distToPlayer > 7.5f && agent.instance.getRootNode().getWorldBound() != null) {
                offScreenFar = (mainCam.contains(agent.instance.getRootNode().getWorldBound()) == FrustumIntersect.Outside);
            }

            if (offScreenFar) {
                agent.animAccum += tpf;
                if (agent.animAccum >= 0.12f) {
                    agent.instance.getAnimController().update(agent.animAccum);
                    agent.animAccum = 0f;
                }
            } else if ("FAR".equals(agent.lodLabel)) {
                agent.animAccum += tpf;
                agent.frameToggle++;
                if ((agent.frameToggle % 3) == 0) {
                    agent.instance.getAnimController().update(agent.animAccum);
                    agent.animAccum = 0f;
                }
            } else {
                agent.instance.getAnimController().update(tpf + agent.animAccum);
                agent.animAccum = 0f;
            }
        }

        nearbyTalkingPairs = talkingNearCount / 2;

        // Smooth double-glass entrance door opening/closing animation
        float targetDoor = someoneAtEntranceDoor ? 1.0f : 0.0f;
        float doorSpeed = someoneAtEntranceDoor ? 4.2f : 2.2f;
        doorOpenAmount = FastMath.interpolateLinear(Math.min(1f, doorSpeed * tpf), doorOpenAmount, targetDoor);
    }

    private void updateEntranceSpawner(float tpf) {
        int active = getActiveNpcCount();
        if (active >= config.maxPopulation) {
            return;
        }
        spawnTimer -= tpf;
        if (spawnTimer > 0f && active >= config.minPopulation) {
            return;
        }

        // Check that entrance doorway isn't currently crowded by another entering/leaving NPC
        for (NpcAgent a : agents) {
            if (a.activeInGym && a.position.distanceSquared(GymNavGrid.ENTRANCE_WELCOME_MAT) < 2.2f * 2.2f) {
                return;
            }
        }

        // Pick an inactive pooled NPC to enter naturally through the main doors
        List<NpcAgent> inactive = new ArrayList<>();
        for (NpcAgent a : agents) {
            if (!a.activeInGym) {
                inactive.add(a);
            }
        }
        if (inactive.isEmpty()) {
            return;
        }

        NpcAgent newcomer = inactive.get(rng.nextInt(inactive.size()));
        activateNewcomerAtEntrance(newcomer);
        spawnTimer = randRange(config.spawnIntervalMin, config.spawnIntervalMax);
    }

    private void activateNewcomerAtEntrance(NpcAgent agent) {
        reservations.releaseAllFor(agent.definition.getId());
        agent.reservedSpot = null;
        agent.waitingSpot = null;
        agent.socialPartner = null;
        agent.coachingTarget = null;
        agent.exerciseRunner.detachAllProps();
        agent.instance.getAnimController().setManualPoseMode(false);

        agent.activeInGym = true;
        agent.position.set(GymNavGrid.ENTRANCE_OUTSIDE);
        agent.facingYaw = 0f; // Facing +Z into gym
        agent.bodyPitch = 0f;
        agent.state = NpcState.ENTERING_GYM;
        agent.entranceSubStage = 0;
        agent.activitiesCompleted = 0;
        agent.activitiesBeforeLeave = randInt(config.minActivitiesBeforeLeave, config.maxActivitiesBeforeLeave);
        agent.statusDetail = "Entering Gym";
        agent.path.clear();

        if (agent.instance.getRootNode().getParent() != npcRoot) {
            npcRoot.attachChild(agent.instance.getRootNode());
        }
        applyTransform(agent);
    }

    private void deactivateLeavingNpc(NpcAgent agent) {
        reservations.releaseAllFor(agent.definition.getId());
        agent.reservedSpot = null;
        agent.waitingSpot = null;
        clearSocialPartner(agent);
        agent.coachingTarget = null;
        agent.exerciseRunner.detachAllProps();
        agent.instance.getAnimController().setManualPoseMode(false);
        agent.instance.getAnimController().clearHeadLookTarget();
        agent.activeInGym = false;
        agent.state = NpcState.IDLE;
        agent.statusDetail = "Outside (Pooled)";
        agent.instance.getRootNode().removeFromParent();
    }

    // =========================================================================
    // ENTRANCE & EXIT DOOR LIFECYCLE
    // =========================================================================
    private void stepEnteringGym(NpcAgent agent, float tpf, GymCollisionWorld collision, Vector3f playerPos) {
        Vector3f target = switch (agent.entranceSubStage) {
            case 0 -> GymNavGrid.ENTRANCE_WELCOME_MAT;
            case 1 -> GymNavGrid.RECEPTION_CHECKIN;
            default -> GymNavGrid.RECEPTION_CHECKIN;
        };

        if (agent.entranceSubStage == 2) {
            // Brief check-in pause at reception desk
            agent.stateTimer -= tpf;
            faceTargetSmooth(agent, 0.45f, -9.8f, tpf);
            agent.instance.getAnimController().setLocomotionState(AnimState.WAVING);
            if (agent.stateTimer <= 0f) {
                agent.state = NpcState.IDLE;
                agent.stateTimer = 0.4f;
                agent.statusDetail = "Checked In";
            }
            return;
        }

        float dx = target.x - agent.position.x;
        float dz = target.z - agent.position.z;
        float dist = FastMath.sqrt(dx * dx + dz * dz);
        if (dist <= 0.30f) {
            if (agent.entranceSubStage == 0) {
                agent.entranceSubStage = 1;
                agent.statusDetail = "Checking In";
                notifyReceptionistOfArrival();
            } else {
                agent.entranceSubStage = 2;
                agent.stateTimer = 1.6f;
                agent.statusDetail = "Greeting Reception";
            }
            return;
        }

        float speed = config.baseWalkSpeed * agent.definition.getPersonality().getWalkSpeedMultiplier();
        float stepX = (dx / dist) * speed * tpf;
        float stepZ = (dz / dist) * speed * tpf;
        if (agent.entranceSubStage == 0) {
            // Stepping cleanly through the glass entrance portal threshold (beyond -HALF_DEPTH wall clamp)
            agent.position.x += stepX;
            agent.position.z += stepZ;
        } else {
            collision.resolveCircleMove(agent.position, stepX, stepZ, config.npcRadius);
        }
        float targetYaw = FastMath.atan2(dx, dz);
        agent.facingYaw = lerpAngle(agent.facingYaw, targetYaw, Math.min(1f, config.turnSpeed * tpf));
        agent.instance.getAnimController().setLocomotionState(AnimState.WALKING);
    }

    private void stepLeavingGym(NpcAgent agent, float tpf, GymCollisionWorld collision, Vector3f playerPos) {
        if (agent.leaveSubStage == 0) {
            // Pathfind to entrance mat first
            if (agent.path.isEmpty()) {
                List<Vector3f> p = navGrid.findPath(agent.position, GymNavGrid.ENTRANCE_WELCOME_MAT);
                if (p.isEmpty()) {
                    p.add(GymNavGrid.ENTRANCE_WELCOME_MAT.clone());
                }
                agent.path.addAll(p);
                agent.pathIndex = 0;
            }
            boolean arrived = advanceAlongPath(agent, tpf, collision, playerPos, false, 99f);
            if (arrived || agent.position.distanceSquared(GymNavGrid.ENTRANCE_WELCOME_MAT) < 0.45f * 0.45f) {
                agent.leaveSubStage = 1;
                agent.path.clear();
                agent.statusDetail = "Exiting Doors";
            }
            return;
        }

        // Walk cleanly straight out through swinging glass entrance doors
        Vector3f outside = GymNavGrid.ENTRANCE_OUTSIDE;
        float dx = outside.x - agent.position.x;
        float dz = outside.z - agent.position.z;
        float dist = FastMath.sqrt(dx * dx + dz * dz);
        if (dist <= 0.25f) {
            deactivateLeavingNpc(agent);
            return;
        }
        float speed = config.baseWalkSpeed;
        agent.position.x += (dx / dist) * speed * tpf;
        agent.position.z += (dz / dist) * speed * tpf;
        agent.facingYaw = lerpAngle(agent.facingYaw, FastMath.atan2(dx, dz), Math.min(1f, config.turnSpeed * tpf));
        agent.instance.getAnimController().setLocomotionState(AnimState.WALKING);
    }

    private void notifyReceptionistOfArrival() {
        for (NpcAgent a : agents) {
            if (a.activeInGym && a.definition.getNpcRole() == NpcRole.RECEPTIONIST
                    && !"sofia_barista".equals(a.definition.getId())
                    && a.state != NpcState.PLAYER_DIALOGUE && !a.pausedForCinematic) {
                a.instance.getAnimController().triggerTimedAction(AnimState.WAVING, 1.8f);
            }
        }
    }

    public void notifyBaristaOfOrder() {
        NpcAgent sofia = findAgentById("sofia_barista");
        if (sofia != null && sofia.activeInGym && sofia.state != NpcState.PLAYER_DIALOGUE && !sofia.pausedForCinematic) {
            sofia.instance.getAnimController().triggerTimedAction(AnimState.WAVING, 1.6f);
        }
    }

    // =========================================================================
    // MAIN STATE MACHINE LOGIC
    // =========================================================================
    private int updateStateLogic(NpcAgent agent,
                                 float dt,
                                 Vector3f playerPos,
                                 float distToPlayer,
                                 boolean playerExercising,
                                 int pathfindsUsed) {
        switch (agent.state) {
            case PLAYER_DIALOGUE -> {
                faceTargetSmooth(agent, playerPos.x, playerPos.z, dt);
                agent.instance.getAnimController().setLocomotionState(AnimState.TALKING);
                agent.statusDetail = "Talking to Player";
            }
            case IDLE -> {
                agent.stateTimer -= dt;
                if (agent.definition.getNpcRole() == NpcRole.RECEPTIONIST) {
                    updateReceptionistIdle(agent, dt, playerPos, distToPlayer);
                    break;
                }

                // Check contextual reaction to nearby exercising player
                if (playerExercising && distToPlayer < 5.0f && distToPlayer > 1.5f
                        && agent.playerReactionCooldown <= 0f && rng.nextFloat() < 0.08f) {
                    enterReactingToPlayer(agent, playerPos, "Observing Player", 3.2f, AnimState.IDLE);
                    break;
                }

                if (agent.stateTimer <= 0f && pathfindsUsed < config.maxPathfindsPerFrame) {
                    pathfindsUsed = chooseNextAutonomousActivity(agent, playerPos, pathfindsUsed);
                }
            }
            case USING_PHONE -> {
                agent.stateTimer -= dt;
                agent.instance.getAnimController().setLocomotionState(AnimState.USING_PHONE);
                if (agent.stateTimer <= 0f) {
                    agent.exerciseRunner.detachAllProps();
                    if (agent.definition.getNpcRole() == NpcRole.TRAINER) {
                        agent.exerciseRunner.attachClipboardProp(agent.instance);
                    }
                    agent.state = NpcState.IDLE;
                    agent.stateTimer = 0.6f + rng.nextFloat() * 1.4f;
                    agent.statusDetail = "Idle";
                }
            }
            case WAITING_FOR_EQUIPMENT -> {
                agent.stateTimer -= dt;
                if (agent.waitingSpot != null) {
                    faceTargetSmooth(agent, agent.waitingSpot.getActivePos().x, agent.waitingSpot.getActivePos().z, dt);
                    // If the desired equipment just opened up, claim it immediately!
                    if (!reservations.isOccupied(agent.waitingSpot.getId())
                            && reservations.tryReserve(agent.waitingSpot.getId(), agent.definition.getId())) {
                        agent.exerciseRunner.detachAllProps();
                        agent.reservedSpot = agent.waitingSpot;
                        agent.waitingSpot = null;
                        startWalkingToSpot(agent, agent.reservedSpot, NpcState.EXERCISING);
                        pathfindsUsed++;
                        break;
                    }
                }
                if (agent.stateTimer <= 0f) {
                    agent.exerciseRunner.detachAllProps();
                    agent.waitingSpot = null;
                    agent.state = NpcState.IDLE;
                    agent.stateTimer = 0.5f;
                    agent.statusDetail = "Finding Open Machine";
                }
            }
            case TALKING -> {
                agent.stateTimer -= dt;
                if (agent.socialPartner == null || !agent.socialPartner.activeInGym
                        || agent.socialPartner.state != NpcState.TALKING) {
                    clearSocialPartner(agent);
                    agent.state = NpcState.IDLE;
                    agent.stateTimer = 1.0f;
                    agent.statusDetail = "Idle";
                    break;
                }

                // Player walking right between two talking NPCs makes them pause briefly and glance!
                if (distToPlayer < 1.35f) {
                    faceTargetSmooth(agent, playerPos.x, playerPos.z, dt);
                    agent.instance.getAnimController().setLocomotionState(AnimState.IDLE);
                } else {
                    faceTargetSmooth(agent, agent.socialPartner.position.x, agent.socialPartner.position.z, dt);
                    AnimState talkAnim = (agent.definition.getPersonality() == NpcPersonality.FUNNY
                            || agent.definition.getPersonality() == NpcPersonality.SOCIAL)
                            ? AnimState.TALKING_EXCITED : AnimState.TALKING;
                    agent.instance.getAnimController().setLocomotionState(talkAnim);
                }

                // Emit second half of a 2-turn conversation naturally after 3.2s
                if (agent.pendingSocialSecondLine != null) {
                    agent.pendingSocialSecondTimer -= dt;
                    if (agent.pendingSocialSecondTimer <= 0f) {
                        if (distToPlayer < config.ambientSubtitleRange + 1.5f) {
                            postAmbientSubtitle(agent.socialPartner.definition.getDisplayName(),
                                    agent.pendingSocialSecondLine, true);
                        }
                        agent.pendingSocialSecondLine = null;
                    }
                }

                if (agent.stateTimer <= 0f) {
                    NpcAgent partner = agent.socialPartner;
                    clearSocialPartner(agent);
                    agent.activitiesCompleted++;
                    agent.state = NpcState.IDLE;
                    agent.stateTimer = 1.0f + rng.nextFloat() * 2.0f;
                    agent.statusDetail = "Finished Chat";
                    if (partner != null && partner.state == NpcState.TALKING) {
                        partner.activitiesCompleted++;
                        partner.state = NpcState.IDLE;
                        partner.stateTimer = 1.0f + rng.nextFloat() * 2.0f;
                        partner.statusDetail = "Finished Chat";
                    }
                }
            }
            case INTERACTING_WITH_TRAINER -> {
                agent.stateTimer -= dt;
                if (agent.coachingTarget != null && agent.coachingTarget.activeInGym) {
                    faceTargetSmooth(agent, agent.coachingTarget.position.x, agent.coachingTarget.position.z, dt);
                }
                agent.instance.getAnimController().setLocomotionState(AnimState.COACHING);
                if (agent.stateTimer <= 0f) {
                    agent.coachingTarget = null;
                    agent.state = NpcState.IDLE;
                    agent.stateTimer = 1.2f + rng.nextFloat() * 2.0f;
                    agent.statusDetail = "Patrolling Floor";
                }
            }
            case REACTING_TO_PLAYER -> {
                agent.stateTimer -= dt;
                faceTargetSmooth(agent, playerPos.x, playerPos.z, dt);
                if (agent.stateTimer <= 0f || distToPlayer > 7.5f) {
                    agent.state = NpcState.IDLE;
                    agent.stateTimer = 0.8f + rng.nextFloat() * 1.5f;
                    agent.statusDetail = "Idle";
                }
            }
            default -> {}
        }
        return pathfindsUsed;
    }

    private void updateReceptionistIdle(NpcAgent agent, float dt, Vector3f playerPos, float distToPlayer) {
        agent.stateTimer -= dt;
        // Receptionist stays behind front desk, subtly checking computer/phone and greeting nearby player
        if (distToPlayer < 4.5f) {
            faceTargetSmooth(agent, playerPos.x, playerPos.z, dt);
            if (agent.playerReactionCooldown <= 0f) {
                agent.instance.getAnimController().triggerTimedAction(AnimState.WAVING, 1.5f);
                agent.playerReactionCooldown = 18.0f;
                agent.statusDetail = "Greeting Player";
            }
        } else {
            agent.facingYaw = lerpAngle(agent.facingYaw, 0f, Math.min(1f, 4f * dt));
            if (agent.stateTimer <= 0f) {
                boolean checkPhone = rng.nextFloat() < 0.30f;
                if (checkPhone) {
                    agent.exerciseRunner.attachPhoneProp(agent.instance);
                    agent.instance.getAnimController().setLocomotionState(AnimState.USING_PHONE);
                    agent.statusDetail = "Checking Desk Messages";
                    agent.stateTimer = 4.0f + rng.nextFloat() * 4.0f;
                } else {
                    agent.exerciseRunner.detachAllProps();
                    agent.instance.getAnimController().setLocomotionState(AnimState.IDLE);
                    agent.statusDetail = "Welcoming Members";
                    agent.stateTimer = 6.0f + rng.nextFloat() * 6.0f;
                }
            }
        }
    }

    private int chooseNextAutonomousActivity(NpcAgent agent, Vector3f playerPos, int pathfindsUsed) {
        NpcRole role = agent.definition.getNpcRole();
        NpcPersonality p = agent.definition.getPersonality();

        // 1. Check if non-staff member finished their gym session and should leave naturally!
        if (!agent.definition.isPermanentStaff()
                && agent.activitiesCompleted >= agent.activitiesBeforeLeave
                && getActiveNpcCount() > config.minPopulation) {
            // Optional quick phone check before heading out
            if (rng.nextFloat() < 0.35f) {
                agent.activitiesBeforeLeave++; // Do phone check once, then exit
                startPhoneCheck(agent);
                return pathfindsUsed;
            }
            reservations.releaseAllFor(agent.definition.getId());
            agent.reservedSpot = null;
            agent.state = NpcState.LEAVING_GYM;
            agent.leaveSubStage = 0;
            agent.path.clear();
            agent.statusDetail = "Leaving Gym";
            return pathfindsUsed + 1;
        }

        // 2. Specialized Personal Trainer AI (observe, approach & coach members, demonstrate exercises, greet player!)
        if (role == NpcRole.TRAINER) {
            return chooseTrainerAction(agent, playerPos, pathfindsUsed);
        }

        // 3. Specialized Security AI (patrol entrance, reception, lounge, combat perimeter)
        if (role == NpcRole.SECURITY) {
            NavZone[] patrol = {NavZone.ENTRANCE, NavZone.RECEPTION, NavZone.RESTING_LOUNGE, NavZone.COMBAT_ZONE};
            Vector3f pt = navGrid.pickRandomPointInZone(patrol[rng.nextInt(patrol.length)], rng);
            if (assignPathTo(agent, pt, NpcState.IDLE, false, "Patrolling " + navGrid.classifyZone(pt.x, pt.z))) {
                return pathfindsUsed + 1;
            }
            agent.stateTimer = 4.0f;
            return pathfindsUsed;
        }

        // 4. Personality-driven decision roll for Regular Members & Casual Visitors
        float exW = p.getExerciseWeight();
        float socW = p.getSocialWeight() * (config.conversationFrequency / 0.36f);
        float restW = p.getRestCafeWeight();
        float phoneW = p.getPhoneWeight();
        if (role == NpcRole.CASUAL_VISITOR) {
            exW *= 0.60f;
            restW *= 1.55f;
            socW *= 1.35f;
            phoneW *= 1.35f;
        }
        float total = exW + socW + restW + phoneW;
        float roll = rng.nextFloat() * total;

        // A. Exercise (or occasionally wait for an occupied popular machine!)
        if (roll < exW) {
            if (rng.nextFloat() < 0.14f) {
                GymActivitySpot busy = reservations.pickOccupiedExerciseSpot(agent.definition.getId(), rng);
                if (busy != null && busy.getWaitPos() != null) {
                    agent.waitingSpot = busy;
                    if (assignPathTo(agent, busy.getWaitPos(), NpcState.WAITING_FOR_EQUIPMENT, false,
                            "Waiting for " + busy.getDisplayName())) {
                        return pathfindsUsed + 1;
                    }
                    agent.waitingSpot = null;
                }
            }
            GymActivitySpot spot = reservations.pickAvailableExerciseSpot(
                    agent.definition.getId(), p.getPreferredZones(), agent.lastSpotId, rng);
            if (spot != null && startWalkingToSpot(agent, spot, NpcState.EXERCISING)) {
                return pathfindsUsed + 1;
            }
        }

        // B. Social Conversation with another available gym member!
        if (roll < exW + socW) {
            NpcAgent partner = findSocialPartnerFor(agent);
            if (partner != null && startSocialPairing(agent, partner)) {
                return pathfindsUsed + 1;
            }
        }

        // C. Rest on Bench or Visit Cafe / Shake Bar Stool!
        if (roll < exW + socW + restW) {
            boolean preferCafe = (p == NpcPersonality.SOCIAL || p == NpcPersonality.FRIENDLY
                    || role == NpcRole.CASUAL_VISITOR || rng.nextFloat() < 0.50f);
            GymActivitySpot restSpot = reservations.pickAvailableRestSpot(agent.definition.getId(), preferCafe, rng);
            if (restSpot != null && startWalkingToSpot(agent, restSpot, NpcState.RESTING)) {
                return pathfindsUsed + 1;
            }
        }

        // D. Check Phone in place
        if (rng.nextFloat() < 0.50f) {
            startPhoneCheck(agent);
            return pathfindsUsed;
        }

        // E. Natural Gym Roaming to a personality-preferred navigation zone
        List<NavZone> prefZones = p.getPreferredZones();
        NavZone zone = prefZones.get(rng.nextInt(prefZones.size()));
        Vector3f dest = navGrid.pickRandomPointInZone(zone, rng);
        boolean rareJog = (p == NpcPersonality.CONFIDENT && agent.position.distance(dest) > 12.0f && rng.nextFloat() < 0.08f);
        if (assignPathTo(agent, dest, NpcState.IDLE, rareJog, "Walking to " + zone.name())) {
            return pathfindsUsed + 1;
        }
        agent.stateTimer = 2.5f * p.getIdleDurationMultiplier();
        return pathfindsUsed;
    }

    private int chooseTrainerAction(NpcAgent trainer, Vector3f playerPos, int pathfindsUsed) {
        float roll = rng.nextFloat();

        // 1. Approach & coach an exercising member!
        if (roll < 0.45f) {
            List<NpcAgent> exercising = new ArrayList<>();
            for (NpcAgent other : agents) {
                if (other != trainer && other.activeInGym && other.state == NpcState.EXERCISING
                        && other.reservedSpot != null) {
                    exercising.add(other);
                }
            }
            if (!exercising.isEmpty()) {
                NpcAgent trainee = exercising.get(rng.nextInt(exercising.size()));
                Vector3f coachSpot = trainee.reservedSpot.getWaitPos() != null
                        ? trainee.reservedSpot.getWaitPos()
                        : navGrid.findNearestWalkable(trainee.position.x + 1.3f, trainee.position.z + 1.3f);
                trainer.coachingTarget = trainee;
                if (assignPathTo(trainer, coachSpot, NpcState.INTERACTING_WITH_TRAINER, false,
                        "Coaching " + trainee.definition.getDisplayName())) {
                    return pathfindsUsed + 1;
                }
                trainer.coachingTarget = null;
            }
        }

        // 2. Demonstrate an exercise briefly on an open station!
        if (roll < 0.68f) {
            GymActivitySpot demoSpot = reservations.pickAvailableExerciseSpot(
                    trainer.definition.getId(), trainer.definition.getPersonality().getPreferredZones(), trainer.lastSpotId, rng);
            if (demoSpot != null) {
                trainer.exerciseRunner.detachAllProps();
                if (startWalkingToSpot(trainer, demoSpot, NpcState.EXERCISING)) {
                    trainer.statusDetail = "Demonstrating " + demoSpot.getDisplayName();
                    return pathfindsUsed + 1;
                }
            }
        }

        // 3. Gently approach near player if player is idle nearby to offer coaching
        if (roll < 0.80f && trainer.position.distance(playerPos) < 9.0f && trainer.playerReactionCooldown <= 0f) {
            Vector3f nearPlayer = navGrid.findNearestWalkable(playerPos.x + 1.7f, playerPos.z + 1.5f);
            if (nearPlayer.distance(playerPos) >= 1.3f && nearPlayer.distance(playerPos) <= 3.0f) {
                trainer.playerReactionCooldown = 25.0f;
                if (assignPathTo(trainer, nearPlayer, NpcState.REACTING_TO_PLAYER, false, "Checking on Player")) {
                    return pathfindsUsed + 1;
                }
            }
        }

        // 4. Patrol between major training zones
        NavZone[] zones = {NavZone.FREE_WEIGHTS, NavZone.STRENGTH_MACHINES, NavZone.DUMBBELL_AREA,
                NavZone.CARDIO_SECTION, NavZone.COMBAT_ZONE, NavZone.RESTING_LOUNGE};
        NavZone z = zones[rng.nextInt(zones.length)];
        Vector3f pt = navGrid.pickRandomPointInZone(z, rng);
        if (assignPathTo(trainer, pt, NpcState.IDLE, false, "Observing " + z.name())) {
            return pathfindsUsed + 1;
        }
        trainer.stateTimer = 3.0f;
        return pathfindsUsed;
    }

    private void startPhoneCheck(NpcAgent agent) {
        agent.state = NpcState.USING_PHONE;
        agent.stateTimer = randRange(config.phoneDurationMin, config.phoneDurationMax);
        agent.exerciseRunner.attachPhoneProp(agent.instance);
        agent.instance.getAnimController().setLocomotionState(AnimState.USING_PHONE);
        agent.statusDetail = "Checking Phone";
    }

    private void enterReactingToPlayer(NpcAgent agent, Vector3f playerPos, String detail, float duration, AnimState anim) {
        agent.state = NpcState.REACTING_TO_PLAYER;
        agent.stateTimer = duration;
        agent.playerReactionCooldown = 14.0f;
        agent.statusDetail = detail;
        agent.instance.getAnimController().setLocomotionState(anim);
    }

    // =========================================================================
    // EQUIPMENT / RESTING SPOT EXECUTION
    // =========================================================================
    private boolean startWalkingToSpot(NpcAgent agent, GymActivitySpot spot, NpcState targetState) {
        if (spot == null) {
            return false;
        }
        if (!reservations.tryReserve(spot.getId(), agent.definition.getId())) {
            return false;
        }
        agent.reservedSpot = spot;
        if (!assignPathTo(agent, spot.getApproachPos(), targetState, false, "Heading to " + spot.getDisplayName())) {
            reservations.release(spot.getId(), agent.definition.getId());
            agent.reservedSpot = null;
            return false;
        }
        return true;
    }

    private void beginReservedSpotActivity(NpcAgent agent) {
        GymActivitySpot spot = agent.reservedSpot;
        if (spot == null) {
            agent.state = NpcState.IDLE;
            agent.stateTimer = 1.5f;
            return;
        }

        boolean isExercise = spot.isExerciseSpot();
        AnimState anim = rng.nextBoolean() ? spot.getPrimaryAnim() : spot.getSecondaryAnim();
        int sets = isExercise
                ? (agent.definition.getNpcRole() == NpcRole.TRAINER ? 1 : randInt(config.exerciseSetsMin, config.exerciseSetsMax))
                : 1;
        float setDur = isExercise
                ? randRange(config.exerciseSetDurationMin, config.exerciseSetDurationMax)
                : randRange(config.restDurationMin, config.restDurationMax);
        float restDur = randRange(config.betweenSetRestMin, config.betweenSetRestMax);

        agent.state = isExercise ? NpcState.EXERCISING : NpcState.RESTING;
        agent.statusDetail = (isExercise ? "Using " : "Resting at ") + spot.getDisplayName();
        agent.exerciseRunner.startActivity(spot, agent.position, agent.facingYaw, anim, sets, setDur, restDur);
    }

    private void stepActiveRunner(NpcAgent agent, float tpf, float distToPlayer) {
        agent.yawPitchScratch[0] = agent.facingYaw;
        agent.yawPitchScratch[1] = agent.bodyPitch;
        agent.exerciseRunner.update(tpf, agent.instance, agent.position, agent.yawPitchScratch);
        agent.facingYaw = agent.yawPitchScratch[0];
        agent.bodyPitch = agent.yawPitchScratch[1];

        if (agent.exerciseRunner.consumeSetCompletedFlag() && distToPlayer < 8.5f && npcEquipAudioCooldown <= 0f) {
            if (agent.reservedSpot != null) {
                switch (agent.reservedSpot.getCategory()) {
                    case WEIGHTLIFTING -> SoundFX.playDumbbellRack();
                    case MACHINE -> SoundFX.playCableMachineSlide();
                    case COMBAT -> SoundFX.playPunch();
                    default -> {}
                }
                npcEquipAudioCooldown = 3.2f;
            }
        }

        if (agent.exerciseRunner.isFinished()) {
            if (agent.reservedSpot != null) {
                agent.lastSpotId = agent.reservedSpot.getId();
                reservations.release(agent.reservedSpot.getId(), agent.definition.getId());
                agent.reservedSpot = null;
            }
            agent.bodyPitch = 0f;
            agent.activitiesCompleted++;
            if (agent.definition.getNpcRole() == NpcRole.TRAINER) {
                agent.exerciseRunner.attachClipboardProp(agent.instance);
            }
            agent.state = NpcState.IDLE;
            agent.stateTimer = randRange(1.2f, 3.2f) * agent.definition.getPersonality().getIdleDurationMultiplier();
            agent.statusDetail = "Finished Set";
        }
    }

    // =========================================================================
    // NPC-TO-NPC SOCIAL CONVERSATION SYSTEM
    // =========================================================================
    private NpcAgent findSocialPartnerFor(NpcAgent initiator) {
        NpcAgent best = null;
        float bestDistSq = 11.0f * 11.0f;
        for (NpcAgent other : agents) {
            if (other == initiator || !other.activeInGym || other.pausedForCinematic) {
                continue;
            }
            if (other.definition.getNpcRole() == NpcRole.RECEPTIONIST || other.definition.getNpcRole() == NpcRole.SECURITY) {
                continue;
            }
            if (other.state != NpcState.IDLE && other.state != NpcState.USING_PHONE) {
                continue;
            }
            if (other.socialPartner != null || other.reservedSpot != null) {
                continue;
            }
            // Serious/Shy NPCs rarely accept casual chats
            if (other.definition.getPersonality() == NpcPersonality.SERIOUS && rng.nextFloat() < 0.70f) {
                continue;
            }
            if (other.definition.getPersonality() == NpcPersonality.SHY && rng.nextFloat() < 0.65f) {
                continue;
            }
            float d2 = initiator.position.distanceSquared(other.position);
            if (d2 < bestDistSq && d2 > 0.6f * 0.6f) {
                bestDistSq = d2;
                best = other;
            }
        }
        return best;
    }

    private boolean startSocialPairing(NpcAgent a, NpcAgent b) {
        // Compute a comfortable conversational spot ~1.45m away from partner B
        Vector3f dir = a.position.subtract(b.position);
        dir.y = 0f;
        if (dir.lengthSquared() < 1e-4f) {
            dir.set(1f, 0f, 0f);
        } else {
            dir.normalizeLocal();
        }
        Vector3f meetPos = navGrid.findNearestWalkable(
                b.position.x + dir.x * config.socialPairDistance,
                b.position.z + dir.z * config.socialPairDistance
        );
        if (meetPos.distance(b.position) < 0.9f || meetPos.distance(b.position) > 2.6f) {
            return false;
        }
        if (!assignPathTo(a, meetPos, NpcState.TALKING, false, "Going to chat with " + b.definition.getDisplayName())) {
            return false;
        }
        b.exerciseRunner.detachAllProps();
        b.socialPartner = a;
        a.socialPartner = b;
        b.state = NpcState.TALKING;
        float dur = randRange(config.conversationDurationMin, config.conversationDurationMax)
                * a.definition.getPersonality().getConversationDurationMultiplier();
        b.stateTimer = dur + 5.0f; // Waits briefly while A walks over
        b.statusDetail = "Chatting with " + a.definition.getDisplayName();
        return true;
    }

    private void beginFaceToFaceConversation(NpcAgent a, Vector3f playerPos) {
        NpcAgent b = a.socialPartner;
        if (b == null || !b.activeInGym || b.state != NpcState.TALKING) {
            clearSocialPartner(a);
            a.state = NpcState.IDLE;
            a.stateTimer = 1.0f;
            return;
        }
        float dur = randRange(config.conversationDurationMin, config.conversationDurationMax)
                * ((a.definition.getPersonality().getConversationDurationMultiplier()
                + b.definition.getPersonality().getConversationDurationMultiplier()) * 0.5f);
        a.state = NpcState.TALKING;
        a.stateTimer = dur;
        b.stateTimer = dur;
        a.statusDetail = "Talking to " + b.definition.getDisplayName();
        b.statusDetail = "Talking to " + a.definition.getDisplayName();

        // Pick a funny or realistic gym exchange if near player
        if (a.position.distance(playerPos) < config.ambientSubtitleRange) {
            AmbientExchange ex = dialogueLibrary.pickAmbientExchange(
                    a.definition.getPersonality(), b.definition.getPersonality());
            postAmbientSubtitle(a.definition.getDisplayName(), ex.lineA(), false);
            a.pendingSocialSecondLine = ex.lineB();
            a.pendingSocialSecondTimer = 3.2f;
        }
    }

    private void clearSocialPartner(NpcAgent agent) {
        if (agent.socialPartner != null) {
            if (agent.socialPartner.socialPartner == agent) {
                agent.socialPartner.socialPartner = null;
            }
            agent.socialPartner = null;
        }
        agent.pendingSocialSecondLine = null;
    }

    private void postAmbientSubtitle(String speaker, String text, boolean allowOverride) {
        if (!allowOverride && ambientSubtitleCooldown > 0f) {
            return;
        }
        ambientSubtitleSpeaker = speaker;
        ambientSubtitleText = text;
        ambientSubtitleTimer = 3.8f;
        if (!allowOverride) {
            ambientSubtitleCooldown = config.ambientSubtitleCooldown;
        }
    }

    // =========================================================================
    // A* PATH FOLLOWING, SEPARATION STEERING & ANTI-STUCK RECOVERY
    // =========================================================================
    private boolean assignPathTo(NpcAgent agent, Vector3f target, NpcState onArrive, boolean run, String detail) {
        List<Vector3f> computed = navGrid.findPath(agent.position, target);
        if (computed.isEmpty()) {
            return false;
        }
        agent.path.clear();
        agent.path.addAll(computed);
        agent.pathIndex = 0;
        agent.destination.set(target);
        agent.pendingAfterWalk = onArrive;
        agent.runningLocomotion = run;
        agent.state = run ? NpcState.RUNNING : NpcState.WALKING;
        agent.stuckTimer = 0f;
        agent.lastProgressPos.set(agent.position);
        agent.statusDetail = detail;
        return true;
    }

    private void stepPathMovement(NpcAgent agent,
                                  float tpf,
                                  GymCollisionWorld collision,
                                  Vector3f playerPos,
                                  float distToPlayer) {
        boolean arrived = advanceAlongPath(agent, tpf, collision, playerPos, agent.runningLocomotion, distToPlayer);
        if (arrived) {
            onPathArrived(agent, playerPos);
        }
    }

    private boolean advanceAlongPath(NpcAgent agent,
                                     float tpf,
                                     GymCollisionWorld collision,
                                     Vector3f playerPos,
                                     boolean running,
                                     float distToPlayer) {
        if (agent.path.isEmpty() || agent.pathIndex >= agent.path.size()) {
            return true;
        }

        Vector3f wp = agent.path.get(agent.pathIndex);
        float dx = wp.x - agent.position.x;
        float dz = wp.z - agent.position.z;
        float distSq = dx * dx + dz * dz;
        float thresh = (agent.pathIndex == agent.path.size() - 1) ? config.arrivalThreshold : 0.42f;
        if (distSq <= thresh * thresh) {
            agent.pathIndex++;
            if (agent.pathIndex >= agent.path.size()) {
                return true;
            }
            wp = agent.path.get(agent.pathIndex);
            dx = wp.x - agent.position.x;
            dz = wp.z - agent.position.z;
            distSq = dx * dx + dz * dz;
        }

        float dist = FastMath.sqrt(Math.max(1e-6f, distSq));
        float dirX = dx / dist;
        float dirZ = dz / dist;

        // Soft separation from other active NPCs & the player so characters never overlap or clip
        steerScratch.set(dirX, 0f, dirZ);
        float sepR = config.separationDistance;
        float sepRSq = sepR * sepR;
        for (NpcAgent other : agents) {
            if (other == agent || !other.activeInGym) {
                continue;
            }
            float ox = agent.position.x - other.position.x;
            float oz = agent.position.z - other.position.z;
            float od2 = ox * ox + oz * oz;
            if (od2 > 1e-4f && od2 < sepRSq) {
                float od = FastMath.sqrt(od2);
                float push = ((sepR - od) / sepR) * 1.15f;
                steerScratch.x += (ox / od) * push;
                steerScratch.z += (oz / od) * push;
            }
        }
        // Keep polite personal space around player
        float px = agent.position.x - playerPos.x;
        float pz = agent.position.z - playerPos.z;
        float pd2 = px * px + pz * pz;
        if (pd2 > 1e-4f && pd2 < 1.15f * 1.15f) {
            float pd = FastMath.sqrt(pd2);
            float push = ((1.15f - pd) / 1.15f) * 1.45f;
            steerScratch.x += (px / pd) * push;
            steerScratch.z += (pz / pd) * push;
        }

        float sLenSq = steerScratch.lengthSquared();
        if (sLenSq > 1e-4f) {
            steerScratch.divideLocal(FastMath.sqrt(sLenSq));
        } else {
            steerScratch.set(dirX, 0f, dirZ);
        }

        float baseSpeed = running ? config.baseRunSpeed : config.baseWalkSpeed;
        float speed = baseSpeed * agent.definition.getPersonality().getWalkSpeedMultiplier();

        float prevX = agent.position.x;
        float prevZ = agent.position.z;
        collision.resolveCircleMove(agent.position, steerScratch.x * speed * tpf, steerScratch.z * speed * tpf, config.npcRadius);

        float movedX = agent.position.x - prevX;
        float movedZ = agent.position.z - prevZ;
        float moved = FastMath.sqrt(movedX * movedX + movedZ * movedZ);

        // Rotate smoothly along actual velocity direction (eliminates unnatural moonwalking)
        if (moved > 0.002f) {
            float targetYaw = FastMath.atan2(movedX, movedZ);
            agent.facingYaw = lerpAngle(agent.facingYaw, targetYaw, Math.min(1f, config.turnSpeed * tpf));
            agent.instance.getAnimController().setLocomotionState(running ? AnimState.RUNNING : AnimState.WALKING);

            // Subtle nearby NPC footsteps synced to stride phase
            agent.walkPhase += tpf * (running ? 11.2f : 7.2f);
            int halfStep = (int) (agent.walkPhase / FastMath.PI);
            if (halfStep != agent.lastStepHalfCycle) {
                agent.lastStepHalfCycle = halfStep;
                if (distToPlayer < 4.8f && npcFootstepAudioCooldown <= 0f) {
                    SoundFX.playFootstep(false, false);
                    npcFootstepAudioCooldown = 0.42f;
                }
            }
        } else {
            agent.instance.getAnimController().setLocomotionState(AnimState.IDLE);
        }

        // Stuck / blocked-destination recovery: pick an alternate activity cleanly if blocked > 2.2s
        agent.stuckTimer += tpf;
        if (agent.stuckTimer >= 2.2f) {
            float progress = agent.position.distance(agent.lastProgressPos);
            agent.lastProgressPos.set(agent.position);
            agent.stuckTimer = 0f;
            if (progress < 0.25f) {
                abortPendingNavigation(agent);
                return false;
            }
        }
        return false;
    }

    private void onPathArrived(NpcAgent agent, Vector3f playerPos) {
        agent.path.clear();
        agent.runningLocomotion = false;
        NpcState next = agent.pendingAfterWalk;
        agent.pendingAfterWalk = NpcState.IDLE;

        switch (next) {
            case EXERCISING, RESTING -> beginReservedSpotActivity(agent);
            case TALKING -> beginFaceToFaceConversation(agent, playerPos);
            case WAITING_FOR_EQUIPMENT -> {
                agent.state = NpcState.WAITING_FOR_EQUIPMENT;
                agent.stateTimer = randRange(config.waitEquipmentMin, config.waitEquipmentMax);
                if (rng.nextFloat() < 0.65f) {
                    agent.exerciseRunner.attachPhoneProp(agent.instance);
                    agent.instance.getAnimController().setLocomotionState(AnimState.USING_PHONE);
                } else {
                    agent.instance.getAnimController().setLocomotionState(AnimState.IDLE_ARMS_CROSSED);
                }
                agent.statusDetail = "Waiting for " + (agent.waitingSpot != null ? agent.waitingSpot.getDisplayName() : "Equipment");
            }
            case INTERACTING_WITH_TRAINER -> {
                agent.state = NpcState.INTERACTING_WITH_TRAINER;
                agent.stateTimer = randRange(config.trainerCoachDurationMin, config.trainerCoachDurationMax);
                agent.statusDetail = "Coaching " + (agent.coachingTarget != null ? agent.coachingTarget.definition.getDisplayName() : "Member");
                if (agent.position.distance(playerPos) < config.ambientSubtitleRange) {
                    postAmbientSubtitle(agent.definition.getDisplayName(), dialogueLibrary.pickTrainerCoachingLine(), false);
                }
            }
            case REACTING_TO_PLAYER -> {
                enterReactingToPlayer(agent, playerPos, "Offering Trainer Help", 4.5f, AnimState.WAVING);
                if (agent.position.distance(playerPos) < config.ambientSubtitleRange) {
                    postAmbientSubtitle(agent.definition.getDisplayName(),
                            "Hey! Need some help with your workout? Press [E] anytime!", false);
                }
            }
            default -> {
                agent.state = NpcState.IDLE;
                agent.stateTimer = randRange(1.8f, 4.5f) * agent.definition.getPersonality().getIdleDurationMultiplier();
                agent.instance.getAnimController().setLocomotionState(agent.definition.getDefaultIdleAnim());
                agent.statusDetail = "Idle";
            }
        }
    }

    private void abortPendingNavigation(NpcAgent agent) {
        agent.path.clear();
        if (agent.reservedSpot != null) {
            reservations.release(agent.reservedSpot.getId(), agent.definition.getId());
            agent.reservedSpot = null;
        }
        agent.waitingSpot = null;
        clearSocialPartner(agent);
        agent.coachingTarget = null;
        agent.state = NpcState.IDLE;
        agent.stateTimer = 0.8f;
        agent.instance.getAnimController().setLocomotionState(AnimState.IDLE);
        agent.statusDetail = "Rerouting";
    }

    private void updateHeadLookReaction(NpcAgent agent, Vector3f playerPos, float distToPlayer, boolean playerExercising) {
        CharacterAnimationController anim = agent.instance.getAnimController();
        if ("FAR".equals(agent.lodLabel) || agent.state == NpcState.EXERCISING || agent.state == NpcState.PLAYER_DIALOGUE) {
            anim.clearHeadLookTarget();
            return;
        }

        // Trainers carrying their training diary (e.g. Coach Maya) naturally read the diary,
        // briefly glance up at the nearby player, and return attention to the diary!
        boolean holdingDiary = agent.definition.getNpcRole() == NpcRole.TRAINER
                && agent.exerciseRunner.isHoldingClipboard()
                && agent.state != NpcState.WALKING;
        if (holdingDiary) {
            float phaseOffset = Math.abs(agent.definition.getId().hashCode() % 13) * 0.5f;
            float glanceCycle = (gameTime + phaseOffset) % 7.2f;
            boolean playerInRange = distToPlayer < Math.max(config.playerNoticeDistance, 7.0f);
            boolean glanceAtPlayer = playerInRange && (glanceCycle < 2.6f || distToPlayer < 2.4f);
            if (glanceAtPlayer) {
                float dx = playerPos.x - agent.position.x;
                float dz = playerPos.z - agent.position.z;
                float desiredYaw = FastMath.atan2(dx, dz);
                float relYaw = normalizeAngle(desiredYaw - agent.facingYaw);
                if (Math.abs(relYaw) < 1.35f) {
                    anim.setHeadLookTarget(relYaw * 0.72f, -0.02f);
                    return;
                }
            }
            // Return gaze smoothly down-left toward the diary cradled in hand_l
            anim.setHeadLookTarget(0.18f, 0.26f);
            return;
        }

        if (distToPlayer < config.playerNoticeDistance) {
            // Personality influences whether NPC glances at passing player or keeps eyes ahead
            boolean shouldLook = (agent.definition.getPersonality().getGreetPlayerChance() >= 0.45f)
                    || playerExercising || distToPlayer < 2.6f;
            if (shouldLook) {
                float dx = playerPos.x - agent.position.x;
                float dz = playerPos.z - agent.position.z;
                float desiredYaw = FastMath.atan2(dx, dz);
                float relYaw = normalizeAngle(desiredYaw - agent.facingYaw);
                if (Math.abs(relYaw) < 1.35f) {
                    anim.setHeadLookTarget(relYaw * 0.72f, 0f);
                    return;
                }
            }
        }
        anim.clearHeadLookTarget();
    }

    // =========================================================================
    // PLAYER INTERACTION API (UNIVERSAL [E] DIALOGUE & PRESERVED CINEMATICS)
    // =========================================================================
    public void beginPlayerDialogue(NpcAgent agent, Vector3f playerPos) {
        if (agent == null || !agent.activeInGym) {
            return;
        }
        agent.path.clear();
        clearSocialPartner(agent);
        agent.coachingTarget = null;
        agent.waitingSpot = null;
        if (agent.exerciseRunner.isRunning()) {
            agent.exerciseRunner.abortAndResetToFloor(agent.instance, agent.position);
        } else {
            agent.exerciseRunner.detachAllProps();
        }
        agent.bodyPitch = 0f;
        agent.state = NpcState.PLAYER_DIALOGUE;
        agent.statusDetail = "Talking to Player";
        agent.memory.recordConversationStart(gameTime);

        float dx = playerPos.x - agent.position.x;
        float dz = playerPos.z - agent.position.z;
        if (dx * dx + dz * dz > 1e-4f) {
            agent.facingYaw = FastMath.atan2(dx, dz);
        }
        agent.instance.getAnimController().setManualPoseMode(false);
        agent.instance.getAnimController().clearHeadLookTarget();
        agent.instance.getAnimController().setLocomotionState(AnimState.TALKING);
        applyTransform(agent);
    }

    public void endPlayerDialogue(NpcAgent agent, boolean yieldReservedEquipment) {
        if (agent == null) {
            return;
        }
        if (yieldReservedEquipment && agent.reservedSpot != null) {
            reservations.release(agent.reservedSpot.getId(), agent.definition.getId());
            agent.reservedSpot = null;
        }
        if (agent.definition.getNpcRole() == NpcRole.RECEPTIONIST) {
            agent.state = NpcState.IDLE;
            agent.stateTimer = 4.0f;
            agent.statusDetail = "Welcoming Members";
            agent.instance.getAnimController().setLocomotionState(AnimState.IDLE);
            return;
        }
        if (agent.definition.getNpcRole() == NpcRole.TRAINER) {
            agent.exerciseRunner.attachClipboardProp(agent.instance);
        }
        // If they still held a station and didn't yield it, gently walk away or release cleanly
        if (agent.reservedSpot != null) {
            reservations.release(agent.reservedSpot.getId(), agent.definition.getId());
            agent.reservedSpot = null;
        }
        agent.state = NpcState.IDLE;
        agent.stateTimer = 1.4f + rng.nextFloat() * 1.8f;
        agent.statusDetail = "Resuming Routine";
        agent.instance.getAnimController().setLocomotionState(AnimState.IDLE);
    }

    public void recordInstagramRejection(NpcAgent femaleNpc) {
        if (femaleNpc != null) {
            femaleNpc.memory.recordInteraction(InteractionType.INSTAGRAM_REJECTION, "instagram", gameTime);
        }
    }

    public NpcAgent findAgentById(String id) {
        if (id == null) {
            return null;
        }
        for (NpcAgent agent : agents) {
            if (agent.definition.getId().equals(id)) {
                return agent;
            }
        }
        return null;
    }

    public NpcAgent findNearestNpc(Vector3f playerPos, float maxDistance) {
        NpcAgent nearest = null;
        float bestDistSq = maxDistance * maxDistance;
        for (NpcAgent agent : agents) {
            if (!agent.activeInGym || agent.state == NpcState.ENTERING_GYM || agent.state == NpcState.LEAVING_GYM) {
                continue;
            }
            float dx = agent.position.x - playerPos.x;
            float dz = agent.position.z - playerPos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 <= bestDistSq) {
                bestDistSq = d2;
                nearest = agent;
            }
        }
        return nearest;
    }

    public NpcAgent findNearestFemaleNpc(Vector3f playerPos, float maxDistance) {
        NpcAgent nearest = null;
        float bestDistSq = maxDistance * maxDistance;
        for (NpcAgent agent : agents) {
            if (!agent.activeInGym) {
                continue;
            }
            if (agent.definition.getAppearance().getBodyType() != BodyType.FEMALE) {
                continue;
            }
            float dx = agent.position.x - playerPos.x;
            float dz = agent.position.z - playerPos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 <= bestDistSq) {
                bestDistSq = d2;
                nearest = agent;
            }
        }
        return nearest;
    }

    public void setNpcAngryEyebrows(NpcAgent agent, boolean angry) {
        setNpcAngryExpression(agent, angry ? 1.0f : 0.0f);
    }

    /**
     * Smoothly deforms the target female NPC's eyebrows (V-shaped angry furrow), brow ridge,
     * upper eyelids (narrowed glare), and mouth corners (annoyed frown) on independent vertex buffers.
     * Passing 0f restores exact original neutral vertices byte-for-byte.
     */
    public void setNpcAngryExpression(NpcAgent agent, float intensity) {
        if (agent == null) {
            return;
        }
        float clamped = FastMath.clamp(intensity, 0f, 1f);
        if (agent.angryFaceDeformer == null) {
            if (clamped <= 0f) {
                return;
            }
            agent.angryFaceDeformer = AngryFaceDeformer.create(agent.instance.getRootNode());
        }
        if (agent.angryFaceDeformer != null) {
            agent.angryFaceDeformer.apply(clamped);
        }
    }

    /**
     * Cleanly completes a rejection cinematic for an NPC: resets facial expression, releases any
     * held equipment/seat reservation, clears manual pose mode, and resumes normal autonomous AI.
     */
    public void finishCinematicForNpc(NpcAgent agent) {
        if (agent == null) {
            return;
        }
        setNpcAngryExpression(agent, 0f);
        if (agent.reservedSpot != null) {
            reservations.release(agent.reservedSpot.getId(), agent.definition.getId());
            agent.reservedSpot = null;
        }
        agent.position.y = 0f;
        agent.bodyPitch = 0f;
        agent.instance.getAnimController().setManualPoseMode(false);
        agent.instance.getAnimController().setLocomotionState(AnimState.IDLE);
        agent.setPausedForCinematic(false);
        agent.state = NpcState.IDLE;
        agent.stateTimer = 1.2f + rng.nextFloat() * 1.4f;
        agent.statusDetail = "Resuming Routine";
        applyTransform(agent);
    }

    /**
     * Per-NPC reversible facial expression vertex deformer targeting Eyebrows_0 and facial vertices
     * of the character body mesh without mutating shared buffers on any other NPC.
     */
    private static final class AngryFaceDeformer {
        private final Mesh eyebrowMesh;
        private final float[] eyebrowRestPos;
        private final float[] eyebrowAngryDelta;

        private final Mesh bodyMesh;
        private final int[] bodyVertIndices;
        private final float[] bodyRestPos;
        private final float[] bodyAngryDelta;

        private float lastIntensity = -1f;

        private AngryFaceDeformer(Mesh eyebrowMesh, float[] eyebrowRestPos, float[] eyebrowAngryDelta,
                                  Mesh bodyMesh, int[] bodyVertIndices, float[] bodyRestPos, float[] bodyAngryDelta) {
            this.eyebrowMesh = eyebrowMesh;
            this.eyebrowRestPos = eyebrowRestPos;
            this.eyebrowAngryDelta = eyebrowAngryDelta;
            this.bodyMesh = bodyMesh;
            this.bodyVertIndices = bodyVertIndices;
            this.bodyRestPos = bodyRestPos;
            this.bodyAngryDelta = bodyAngryDelta;
        }

        static AngryFaceDeformer create(Node rootNode) {
            final Geometry[] browGeo = new Geometry[1];
            final Geometry[] bodyGeo = new Geometry[1];
            final int[] maxVerts = {0};

            rootNode.depthFirstTraversal(s -> {
                if (s instanceof Geometry g && g.getMesh() != null) {
                    String name = g.getName() != null ? g.getName() : "";
                    if (name.startsWith("Eyebrows")) {
                        browGeo[0] = g;
                    } else if (g.getMesh().getVertexCount() > maxVerts[0]) {
                        maxVerts[0] = g.getMesh().getVertexCount();
                        bodyGeo[0] = g;
                    }
                }
            });

            Mesh eMesh = null;
            float[] eRest = null;
            float[] eDelta = null;
            if (browGeo[0] != null) {
                eMesh = browGeo[0].getMesh();
                ensureIndependentPositionBuffers(eMesh);
                FloatBuffer pb = (FloatBuffer) eMesh.getBuffer(VertexBuffer.Type.Position).getDataReadOnly();
                int count = eMesh.getVertexCount();
                eRest = new float[count * 3];
                eDelta = new float[count * 3];
                for (int i = 0; i < count; i++) {
                    float x = pb.get(i * 3);
                    float y = pb.get(i * 3 + 1);
                    float z = pb.get(i * 3 + 2);
                    eRest[i * 3] = x;
                    eRest[i * 3 + 1] = y;
                    eRest[i * 3 + 2] = z;

                    // Eyebrows_0 contains both eyelashes (y < 1.666) and eyebrows (y >= 1.666) with a clean gap at 1.666
                    float ax = Math.abs(x);
                    if (y >= 1.666f) {
                        // Pure eyebrow vertices: furrow inner corner sharply DOWN & IN, lift outer tail UP
                        float u = FastMath.clamp((ax - 0.0113f) / 0.0517f, 0f, 1f);
                        float sign = x >= 0f ? 1f : -1f;
                        eDelta[i * 3] = -sign * (1f - u) * 0.0036f;
                        eDelta[i * 3 + 1] = FastMath.interpolateLinear(u, -0.0125f, 0.0048f);
                        eDelta[i * 3 + 2] = (1f - u) * 0.0042f;
                    } else if (y > 1.656f) {
                        // Upper eyelashes only: subtle glare squint synchronized with upper eyelid skin
                        float w = FastMath.clamp((y - 1.656f) / 0.006f, 0f, 1f);
                        eDelta[i * 3] = 0f;
                        eDelta[i * 3 + 1] = -0.0022f * w;
                        eDelta[i * 3 + 2] = 0.0008f * w;
                    } else {
                        eDelta[i * 3] = 0f;
                        eDelta[i * 3 + 1] = 0f;
                        eDelta[i * 3 + 2] = 0f;
                    }
                }
            }

            Mesh bMesh = null;
            int[] bIdx = new int[0];
            float[] bRest = new float[0];
            float[] bDelta = new float[0];
            if (bodyGeo[0] != null) {
                bMesh = bodyGeo[0].getMesh();
                ensureIndependentPositionBuffers(bMesh);
                FloatBuffer pb = (FloatBuffer) bMesh.getBuffer(VertexBuffer.Type.Position).getDataReadOnly();
                int count = bMesh.getVertexCount();
                List<Integer> idxList = new ArrayList<>(220);
                List<Float> restList = new ArrayList<>(660);
                List<Float> deltaList = new ArrayList<>(660);

                for (int i = 0; i < count; i++) {
                    float x = pb.get(i * 3);
                    float y = pb.get(i * 3 + 1);
                    float z = pb.get(i * 3 + 2);
                    if (z <= 0.052f) {
                        continue;
                    }
                    float ax = Math.abs(x);
                    float sign = x >= 0f ? 1f : -1f;
                    float dx = 0f, dy = 0f, dz = 0f;

                    // 1. Furrowed brow ridge skin moving organically with inner brows
                    if (y >= 1.667f && y <= 1.702f && ax <= 0.062f) {
                        float wy = 1f - Math.abs(y - 1.682f) / 0.020f;
                        float u = FastMath.clamp((ax - 0.010f) / 0.052f, 0f, 1f);
                        float w = FastMath.clamp(wy, 0f, 1f);
                        dx += -sign * (1f - u) * 0.0020f * w;
                        dy += FastMath.interpolateLinear(u, -0.0075f, 0.0022f) * w;
                        dz += (1f - u) * 0.0026f * w;
                    }

                    // 2. Narrowed upper eyelid glare synchronized with upper eyelashes
                    if (z > 0.060f && y >= 1.655f && y <= 1.666f && ax >= 0.016f && ax <= 0.052f) {
                        float wx = 1f - Math.abs(ax - 0.034f) / 0.019f;
                        float wy = 1f - Math.abs(y - 1.661f) / 0.006f;
                        float w = FastMath.clamp(wx, 0f, 1f) * FastMath.clamp(wy, 0f, 1f);
                        dy += -0.0024f * w;
                        dz += 0.0008f * w;
                    }

                    // 3. Annoyed scowl / frown mouth corners
                    if (z > 0.066f && y >= 1.564f && y <= 1.594f && ax <= 0.036f) {
                        float wy = 1f - Math.abs(y - 1.579f) / 0.016f;
                        float w = FastMath.clamp(wy, 0f, 1f);
                        if (ax >= 0.012f) {
                            float cornerW = FastMath.clamp((ax - 0.012f) / 0.016f, 0f, 1f) * (1f - FastMath.clamp((ax - 0.028f) / 0.010f, 0f, 1f));
                            dy += -0.0052f * w * cornerW;
                            dz += -0.0020f * w * cornerW;
                        } else {
                            float centerW = 1f - (ax / 0.012f);
                            dy += 0.0018f * w * centerW;
                            dz += 0.0010f * w * centerW;
                        }
                    }

                    if (Math.abs(dx) > 1e-5f || Math.abs(dy) > 1e-5f || Math.abs(dz) > 1e-5f) {
                        idxList.add(i);
                        restList.add(x); restList.add(y); restList.add(z);
                        deltaList.add(dx); deltaList.add(dy); deltaList.add(dz);
                    }
                }

                int n = idxList.size();
                bIdx = new int[n];
                bRest = new float[n * 3];
                bDelta = new float[n * 3];
                for (int k = 0; k < n; k++) {
                    bIdx[k] = idxList.get(k);
                    bRest[k * 3] = restList.get(k * 3);
                    bRest[k * 3 + 1] = restList.get(k * 3 + 1);
                    bRest[k * 3 + 2] = restList.get(k * 3 + 2);
                    bDelta[k * 3] = deltaList.get(k * 3);
                    bDelta[k * 3 + 1] = deltaList.get(k * 3 + 1);
                    bDelta[k * 3 + 2] = deltaList.get(k * 3 + 2);
                }
            }

            if (eMesh == null && bMesh == null) {
                return null;
            }
            return new AngryFaceDeformer(eMesh, eRest, eDelta, bMesh, bIdx, bRest, bDelta);
        }

        private static void ensureIndependentPositionBuffers(Mesh mesh) {
            cloneFloatBuffer(mesh, VertexBuffer.Type.Position);
            cloneFloatBuffer(mesh, VertexBuffer.Type.BindPosePosition);
        }

        private static void cloneFloatBuffer(Mesh mesh, VertexBuffer.Type type) {
            VertexBuffer vb = mesh.getBuffer(type);
            if (vb == null || !(vb.getData() instanceof FloatBuffer src)) {
                return;
            }
            FloatBuffer copy = BufferUtils.createFloatBuffer(src.limit());
            for (int i = 0; i < src.limit(); i++) {
                copy.put(i, src.get(i));
            }
            copy.rewind();
            VertexBuffer newVb = new VertexBuffer(type);
            newVb.setupData(vb.getUsage(), vb.getNumComponents(), vb.getFormat(), copy);
            mesh.clearBuffer(type);
            mesh.setBuffer(newVb);
        }

        void apply(float intensity) {
            if (Math.abs(intensity - lastIntensity) < 0.002f && !(intensity == 0f && lastIntensity != 0f)) {
                return;
            }
            lastIntensity = intensity;

            if (eyebrowMesh != null && eyebrowRestPos != null) {
                applyFullMesh(eyebrowMesh, VertexBuffer.Type.Position, eyebrowRestPos, eyebrowAngryDelta, intensity);
                applyFullMesh(eyebrowMesh, VertexBuffer.Type.BindPosePosition, eyebrowRestPos, eyebrowAngryDelta, intensity);
            }
            if (bodyMesh != null && bodyVertIndices.length > 0) {
                applyIndexedMesh(bodyMesh, VertexBuffer.Type.Position, bodyVertIndices, bodyRestPos, bodyAngryDelta, intensity);
                applyIndexedMesh(bodyMesh, VertexBuffer.Type.BindPosePosition, bodyVertIndices, bodyRestPos, bodyAngryDelta, intensity);
            }
        }

        private static void applyFullMesh(Mesh mesh, VertexBuffer.Type type, float[] rest, float[] delta, float t) {
            VertexBuffer vb = mesh.getBuffer(type);
            if (vb == null || !(vb.getData() instanceof FloatBuffer fb)) {
                return;
            }
            for (int i = 0; i < rest.length; i++) {
                fb.put(i, rest[i] + delta[i] * t);
            }
            vb.setUpdateNeeded();
        }

        private static void applyIndexedMesh(Mesh mesh, VertexBuffer.Type type, int[] indices,
                                             float[] rest, float[] delta, float t) {
            VertexBuffer vb = mesh.getBuffer(type);
            if (vb == null || !(vb.getData() instanceof FloatBuffer fb)) {
                return;
            }
            for (int k = 0; k < indices.length; k++) {
                int base = indices[k] * 3;
                fb.put(base, rest[k * 3] + delta[k * 3] * t);
                fb.put(base + 1, rest[k * 3 + 1] + delta[k * 3 + 1] * t);
                fb.put(base + 2, rest[k * 3 + 2] + delta[k * 3 + 2] * t);
            }
            vb.setUpdateNeeded();
        }
    }

    public float getGameTime() {
        return gameTime;
    }

    /**
     * Triggers an inactive pooled visitor to enter through the main glass entrance doors immediately.
     */
    public NpcAgent triggerPooledVisitorArrival() {
        for (NpcAgent a : agents) {
            if (!a.activeInGym) {
                activateNewcomerAtEntrance(a);
                return a;
            }
        }
        return null;
    }

    /**
     * Posts a nearby funny gym conversation subtitle for visual verification / testing.
     */
    public void previewAmbientConversation(NpcAgent a, NpcAgent b) {
        if (a == null || b == null) {
            return;
        }
        AmbientExchange ex = dialogueLibrary.pickAmbientExchange(
                a.definition.getPersonality(), b.definition.getPersonality());
        postAmbientSubtitle(a.definition.getDisplayName(), ex.lineA(), true);
    }

    private void applyNpcShadowState(Node root, boolean enableShadows) {
        root.depthFirstTraversal(s -> {
            if (s instanceof Geometry g) {
                String n = g.getName() != null ? g.getName() : "";
                if (n.contains("Eyebrows") || n.equals("Face") || n.equals("Eyes") || n.equals("Face.001")) {
                    g.setShadowMode(ShadowMode.Off);
                } else if (!enableShadows) {
                    g.setShadowMode(ShadowMode.Off);
                } else {
                    // Cast-only on skinned characters eliminates self-shadow acne on skin/clothing while keeping crisp floor shadows
                    g.setShadowMode(ShadowMode.Cast);
                }
            }
        });
    }

    private void applyTransform(NpcAgent agent) {
        Node root = agent.instance.getRootNode();
        root.setLocalTranslation(agent.position);
        agent.rotScratch.fromAngles(agent.bodyPitch, agent.facingYaw, 0f);
        root.setLocalRotation(agent.rotScratch);
    }

    private void faceTargetSmooth(NpcAgent agent, float tx, float tz, float tpf) {
        float dx = tx - agent.position.x;
        float dz = tz - agent.position.z;
        if (dx * dx + dz * dz > 1e-4f) {
            float targetYaw = FastMath.atan2(dx, dz);
            agent.facingYaw = lerpAngle(agent.facingYaw, targetYaw, Math.min(1f, config.turnSpeed * tpf));
        }
    }

    private float randRange(float min, float max) {
        return min + rng.nextFloat() * Math.max(0f, max - min);
    }

    private int randInt(int min, int max) {
        return min + rng.nextInt(Math.max(1, max - min + 1));
    }

    private float normalizeAngle(float a) {
        while (a > FastMath.PI) a -= FastMath.TWO_PI;
        while (a < -FastMath.PI) a += FastMath.TWO_PI;
        return a;
    }

    private float lerpAngle(float current, float target, float t) {
        float diff = normalizeAngle(target - current);
        return current + diff * t;
    }
}
