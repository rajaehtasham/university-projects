package com.irontitan.jme.character;

import com.irontitan.jme.GymCollisionWorld;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterModelFactory.CharacterInstance;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Manages the 12 3D NPCs in the gym: spawning, grounded positioning, gentle zone patrol,
 * collision avoidance, animation updates, and nearest-NPC interaction lookup.
 */
public class NpcManager {

    public static final class NpcAgent {
        private final CharacterDefinition definition;
        private final CharacterInstance instance;
        private final Vector3f position;
        private final Vector3f homePosition;
        private float facingYaw;
        private float stateTimer;
        private boolean walking;
        private boolean pausedForCinematic;
        private final Vector3f walkTarget = new Vector3f();
        private final Quaternion rotScratch = new Quaternion();

        public NpcAgent(CharacterDefinition definition, CharacterInstance instance) {
            this.definition = definition;
            this.instance = instance;
            this.position = new Vector3f(definition.getSpawnX(), 0f, definition.getSpawnZ());
            this.homePosition = this.position.clone();
            this.facingYaw = definition.getFacingYaw();
            this.stateTimer = 1.5f;
        }

        public CharacterDefinition getDefinition() {
            return definition;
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

        public CharacterInstance getInstance() {
            return instance;
        }

        public void setPausedForCinematic(boolean paused) {
            this.pausedForCinematic = paused;
            if (paused) {
                this.walking = false;
            }
        }
    }

    private final List<NpcAgent> agents = new ArrayList<>();
    private final Node npcRoot = new Node("NpcRoot");
    private final Random rng = new Random(42);

    public NpcManager(CharacterModelFactory factory) {
        for (CharacterDefinition def : CharacterRoster.createNpcRoster()) {
            CharacterInstance inst = factory.createCharacter(def.getId(), def.getAppearance());
            NpcAgent agent = new NpcAgent(def, inst);
            agent.stateTimer = 0.8f + rng.nextFloat() * 4.5f;
            inst.getRootNode().setLocalTranslation(agent.position);
            inst.getRootNode().setLocalRotation(new Quaternion().fromAngleAxis(agent.facingYaw, Vector3f.UNIT_Y));
            inst.getAnimController().setPhaseOffset(rng.nextFloat() * FastMath.TWO_PI);
            inst.getAnimController().setLocomotionState(def.getDefaultIdleAnim());
            npcRoot.attachChild(inst.getRootNode());
            agents.add(agent);
        }
    }

    public Node getNpcRoot() {
        return npcRoot;
    }

    public List<NpcAgent> getAgents() {
        return agents;
    }

    public void update(float tpf, GymCollisionWorld collision, Vector3f playerPos) {
        for (NpcAgent agent : agents) {
            if (agent.pausedForCinematic) {
                agent.instance.getRootNode().setLocalTranslation(agent.position);
                agent.rotScratch.fromAngleAxis(agent.facingYaw, Vector3f.UNIT_Y);
                agent.instance.getRootNode().setLocalRotation(agent.rotScratch);
                agent.instance.getAnimController().update(tpf);
                continue;
            }

            agent.stateTimer -= tpf;

            if (agent.stateTimer <= 0f) {
                if (agent.walking) {
                    agent.walking = false;
                    agent.stateTimer = 3.0f + rng.nextFloat() * 4.0f;
                    agent.instance.getAnimController().setLocomotionState(agent.definition.getDefaultIdleAnim());
                } else {
                    // Pick a gentle nearby point within 2.2m of home position
                    float angle = rng.nextFloat() * FastMath.TWO_PI;
                    float dist = 0.8f + rng.nextFloat() * 1.4f;
                    agent.walkTarget.set(
                            agent.homePosition.x + FastMath.cos(angle) * dist,
                            0f,
                            agent.homePosition.z + FastMath.sin(angle) * dist
                    );
                    agent.walking = true;
                    agent.stateTimer = 2.0f + rng.nextFloat() * 2.0f;
                }
            }

            if (agent.walking) {
                float dx = agent.walkTarget.x - agent.position.x;
                float dz = agent.walkTarget.z - agent.position.z;
                float distSq = dx * dx + dz * dz;
                if (distSq < 0.09f) {
                    agent.walking = false;
                    agent.instance.getAnimController().setLocomotionState(agent.definition.getDefaultIdleAnim());
                } else {
                    float dist = FastMath.sqrt(distSq);
                    float speed = 1.45f;
                    float stepX = (dx / dist) * speed * tpf;
                    float stepZ = (dz / dist) * speed * tpf;

                    // Keep clear of player
                    float pdx = agent.position.x + stepX - playerPos.x;
                    float pdz = agent.position.z + stepZ - playerPos.z;
                    if (pdx * pdx + pdz * pdz > 0.85f * 0.85f) {
                        collision.resolveCircleMove(agent.position, stepX, stepZ, PlayerController.PLAYER_RADIUS);
                        float targetYaw = FastMath.atan2(dx, dz);
                        agent.facingYaw = lerpAngle(agent.facingYaw, targetYaw, Math.min(1f, 8f * tpf));
                        agent.instance.getAnimController().setLocomotionState(AnimState.WALKING);
                    } else {
                        agent.walking = false;
                        agent.instance.getAnimController().setLocomotionState(AnimState.IDLE);
                    }
                }
            }

            agent.instance.getRootNode().setLocalTranslation(agent.position);
            agent.rotScratch.fromAngleAxis(agent.facingYaw, Vector3f.UNIT_Y);
            agent.instance.getRootNode().setLocalRotation(agent.rotScratch);
            agent.instance.getAnimController().update(tpf);
        }
    }

    public NpcAgent findNearestNpc(Vector3f playerPos, float maxDistance) {
        NpcAgent nearest = null;
        float bestDistSq = maxDistance * maxDistance;
        for (NpcAgent agent : agents) {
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
        if (agent == null) {
            return;
        }
        agent.instance.getRootNode().depthFirstTraversal(s -> {
            if (s instanceof Geometry geo && "Eyebrows".equals(geo.getName())) {
                geo.setLocalTranslation(0f, angry ? -0.012f : 0f, angry ? 0.004f : 0f);
            }
        });
    }

    private float lerpAngle(float current, float target, float t) {
        float diff = target - current;
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return current + diff * t;
    }
}
