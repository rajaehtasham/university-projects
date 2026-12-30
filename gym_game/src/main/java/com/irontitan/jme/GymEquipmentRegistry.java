package com.irontitan.jme;

import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.jme3.math.Vector3f;

import java.util.List;

/**
 * Registry of interactive 3D gym equipment stations matching GymZoneBuilder coordinates.
 * Maps each station to its exact exercise animation and interaction radius.
 */
public final class GymEquipmentRegistry {

    public static final class EquipmentStation {
        private final String name;
        private final Vector3f position;
        private final AnimState exerciseAnim;
        private final float interactRadius;

        public EquipmentStation(String name, float x, float z, AnimState exerciseAnim, float interactRadius) {
            this.name = name;
            this.position = new Vector3f(x, 0f, z);
            this.exerciseAnim = exerciseAnim;
            this.interactRadius = interactRadius;
        }

        public String getName() {
            return name;
        }

        public Vector3f getPosition() {
            return position;
        }

        public AnimState getExerciseAnim() {
            return exerciseAnim;
        }

        public float getInteractRadius() {
            return interactRadius;
        }
    }

    private final List<EquipmentStation> stations = List.of(
            new EquipmentStation("Squat Rack #1", GymZoneBuilder.toWorldX(390), GymZoneBuilder.toWorldZ(120), AnimState.SQUAT, 2.3f),
            new EquipmentStation("Squat Rack #2", GymZoneBuilder.toWorldX(1060), GymZoneBuilder.toWorldZ(310), AnimState.SQUAT, 2.3f),
            new EquipmentStation("Bench Press #1", GymZoneBuilder.toWorldX(130), GymZoneBuilder.toWorldZ(140), AnimState.BENCH_PRESS, 2.2f),
            new EquipmentStation("Bench Press #2", GymZoneBuilder.toWorldX(250), GymZoneBuilder.toWorldZ(140), AnimState.BENCH_PRESS, 2.2f),
            new EquipmentStation("Dumbbell Rack #1", GymZoneBuilder.toWorldX(350), GymZoneBuilder.toWorldZ(330), AnimState.BICEP_CURL, 2.3f),
            new EquipmentStation("Dumbbell Rack #2", GymZoneBuilder.toWorldX(1440), GymZoneBuilder.toWorldZ(325), AnimState.SHOULDER_PRESS, 2.3f),
            new EquipmentStation("Treadmill #1", GymZoneBuilder.toWorldX(110), GymZoneBuilder.toWorldZ(680), AnimState.RUNNING, 2.2f),
            new EquipmentStation("Treadmill #2", GymZoneBuilder.toWorldX(215), GymZoneBuilder.toWorldZ(680), AnimState.RUNNING, 2.2f),
            new EquipmentStation("Spin Bike #1", GymZoneBuilder.toWorldX(335), GymZoneBuilder.toWorldZ(690), AnimState.WALKING, 2.0f),
            new EquipmentStation("Spin Bike #2", GymZoneBuilder.toWorldX(210), GymZoneBuilder.toWorldZ(890), AnimState.WALKING, 2.0f),
            new EquipmentStation("Rowing Machine", GymZoneBuilder.toWorldX(455), GymZoneBuilder.toWorldZ(680), AnimState.DEADLIFT, 2.3f),
            new EquipmentStation("Protein Shake Bar", GymZoneBuilder.toWorldX(740), GymZoneBuilder.toWorldZ(720), AnimState.IDLE_READY, 2.4f),
            new EquipmentStation("Physique Mirror", GymZoneBuilder.toWorldX(955), GymZoneBuilder.toWorldZ(725), AnimState.FLEXING, 2.3f),
            new EquipmentStation("Heavy Bag #1", GymZoneBuilder.toWorldX(1280), GymZoneBuilder.toWorldZ(610), AnimState.PUNCHING, 2.2f),
            new EquipmentStation("Heavy Bag #2", GymZoneBuilder.toWorldX(1420), GymZoneBuilder.toWorldZ(610), AnimState.PUNCHING, 2.2f),
            new EquipmentStation("Sparring Ring", GymZoneBuilder.toWorldX(1445), GymZoneBuilder.toWorldZ(860), AnimState.BLOCKING, 5.2f)
    );

    public EquipmentStation findNearest(Vector3f playerPos) {
        EquipmentStation best = null;
        float bestDistSq = Float.MAX_VALUE;
        for (EquipmentStation station : stations) {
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
