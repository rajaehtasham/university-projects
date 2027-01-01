package com.irontitan.jme;

import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.jme3.math.Vector3f;

import java.util.List;

/**
 * Registry of interactive 3D gym equipment stations matching Phase 2 equipment coordinates.
 * Maps each station to its exercise animation, audio cue type, and interaction radius.
 */
public final class GymEquipmentRegistry {

    public enum StationAudioKind {
        IRON_PLATE,
        DUMBBELL,
        CABLE_MACHINE,
        BENCH,
        CARDIO,
        COMBAT,
        LOUNGE
    }

    public static final class EquipmentStation {
        private final String name;
        private final Vector3f position;
        private final AnimState exerciseAnim;
        private final float interactRadius;
        private final StationAudioKind audioKind;

        public EquipmentStation(String name, float x, float z, AnimState exerciseAnim,
                                float interactRadius, StationAudioKind audioKind) {
            this.name = name;
            this.position = new Vector3f(x, 0f, z);
            this.exerciseAnim = exerciseAnim;
            this.interactRadius = interactRadius;
            this.audioKind = audioKind;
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

        public StationAudioKind getAudioKind() {
            return audioKind;
        }
    }

    private final List<EquipmentStation> stations = List.of(
            // Preserved Phase 1 & core stations
            new EquipmentStation("Squat Rack #1", GymZoneBuilder.toWorldX(390), GymZoneBuilder.toWorldZ(120), AnimState.SQUAT, 2.3f, StationAudioKind.IRON_PLATE),
            new EquipmentStation("Squat Rack #2", GymZoneBuilder.toWorldX(1060), GymZoneBuilder.toWorldZ(310), AnimState.SQUAT, 2.3f, StationAudioKind.IRON_PLATE),
            new EquipmentStation("Bench Press #1", GymZoneBuilder.toWorldX(130), GymZoneBuilder.toWorldZ(140), AnimState.BENCH_PRESS, 2.2f, StationAudioKind.BENCH),
            new EquipmentStation("Bench Press #2", GymZoneBuilder.toWorldX(250), GymZoneBuilder.toWorldZ(140), AnimState.BENCH_PRESS, 2.2f, StationAudioKind.BENCH),
            new EquipmentStation("Dumbbell Rack #1", GymZoneBuilder.toWorldX(350), GymZoneBuilder.toWorldZ(330), AnimState.BICEP_CURL, 2.3f, StationAudioKind.DUMBBELL),
            new EquipmentStation("Dumbbell Rack #2", GymZoneBuilder.toWorldX(1440), GymZoneBuilder.toWorldZ(325), AnimState.SHOULDER_PRESS, 2.3f, StationAudioKind.DUMBBELL),
            new EquipmentStation("Treadmill #1", GymZoneBuilder.toWorldX(110), GymZoneBuilder.toWorldZ(680), AnimState.RUNNING, 2.2f, StationAudioKind.CARDIO),
            new EquipmentStation("Treadmill #2", GymZoneBuilder.toWorldX(215), GymZoneBuilder.toWorldZ(680), AnimState.RUNNING, 2.2f, StationAudioKind.CARDIO),
            new EquipmentStation("Spin Bike #1", GymZoneBuilder.toWorldX(335), GymZoneBuilder.toWorldZ(690), AnimState.WALKING, 2.0f, StationAudioKind.CARDIO),
            new EquipmentStation("Spin Bike #2", GymZoneBuilder.toWorldX(210), GymZoneBuilder.toWorldZ(890), AnimState.WALKING, 2.0f, StationAudioKind.CARDIO),
            new EquipmentStation("Rowing Machine", GymZoneBuilder.toWorldX(455), GymZoneBuilder.toWorldZ(680), AnimState.DEADLIFT, 2.3f, StationAudioKind.CARDIO),
            new EquipmentStation("Protein Shake Bar", GymZoneBuilder.toWorldX(740), GymZoneBuilder.toWorldZ(720), AnimState.IDLE_READY, 2.4f, StationAudioKind.LOUNGE),
            new EquipmentStation("Physique Mirror", GymZoneBuilder.toWorldX(955), GymZoneBuilder.toWorldZ(725), AnimState.FLEXING, 2.3f, StationAudioKind.LOUNGE),
            new EquipmentStation("Heavy Bag #1", GymZoneBuilder.toWorldX(1280), GymZoneBuilder.toWorldZ(610), AnimState.PUNCHING, 2.2f, StationAudioKind.COMBAT),
            new EquipmentStation("Heavy Bag #2", GymZoneBuilder.toWorldX(1420), GymZoneBuilder.toWorldZ(610), AnimState.PUNCHING, 2.2f, StationAudioKind.COMBAT),
            new EquipmentStation("Sparring Ring", GymZoneBuilder.toWorldX(1445), GymZoneBuilder.toWorldZ(860), AnimState.BLOCKING, 5.2f, StationAudioKind.COMBAT),

            // Phase 2 Commercial Strength, Lifting, Cardio & Facility Stations
            new EquipmentStation("Olympic Deadlift Platform", -7.2f, -9.4f, AnimState.DEADLIFT, 2.4f, StationAudioKind.IRON_PLATE),
            new EquipmentStation("Adjustable Incline Bench", -14.6f, -4.8f, AnimState.BICEP_CURL, 2.0f, StationAudioKind.BENCH),
            new EquipmentStation("Lat Pulldown Machine", 5.4f, -9.5f, AnimState.SHOULDER_PRESS, 2.2f, StationAudioKind.CABLE_MACHINE),
            new EquipmentStation("Seated Cable Row", 8.0f, -9.5f, AnimState.DEADLIFT, 2.2f, StationAudioKind.CABLE_MACHINE),
            new EquipmentStation("Chest Press Machine", 10.8f, -9.5f, AnimState.BENCH_PRESS, 2.2f, StationAudioKind.CABLE_MACHINE),
            new EquipmentStation("Pec Deck Fly Machine", 13.4f, -9.5f, AnimState.FLEXING, 2.2f, StationAudioKind.CABLE_MACHINE),
            new EquipmentStation("Dual Cable Crossover", 16.3f, -7.8f, AnimState.BICEP_CURL, 2.5f, StationAudioKind.CABLE_MACHINE),
            new EquipmentStation("45-Deg Leg Press Machine", 0.6f, -2.5f, AnimState.SQUAT, 2.4f, StationAudioKind.IRON_PLATE),
            new EquipmentStation("Leg Extension / Curl", 3.8f, -2.5f, AnimState.SQUAT, 2.2f, StationAudioKind.CABLE_MACHINE),
            new EquipmentStation("Smith Machine", 7.4f, -2.5f, AnimState.SQUAT, 2.4f, StationAudioKind.IRON_PLATE),
            new EquipmentStation("Shoulder Press Machine", 11.2f, -2.5f, AnimState.SHOULDER_PRESS, 2.2f, StationAudioKind.CABLE_MACHINE),
            new EquipmentStation("Elliptical Trainer", -15.8f, 6.2f, AnimState.RUNNING, 2.1f, StationAudioKind.CARDIO),
            new EquipmentStation("Reception Check-In Desk", 0.60f, -9.45f, AnimState.IDLE_READY, 2.6f, StationAudioKind.LOUNGE)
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
