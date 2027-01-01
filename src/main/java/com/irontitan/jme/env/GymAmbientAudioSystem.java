package com.irontitan.jme.env;

import com.irontitan.audio.SoundFX;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.Random;

/**
 * Continuous stereo procedural commercial gym ambient soundscape with real-time
 * spatial distance attenuation & stereo panning based on player location and camera yaw:
 * - Continuous subtle HVAC ventilation & AC low hum
 * - Indoor room ambience & subtle acoustic tone transitions (Main Floor, Reception, Locker Room)
 * - Distance-attenuated Cardio treadmill belt/motor hum (SW zone)
 * - Occasional very subtle distant gym plate/weight activity (NW/NE zones)
 *
 * Respects SoundFX.isMuted() smoothly with zero abrupt audio pops or loop restarts.
 */
public final class GymAmbientAudioSystem {

    private static final float SAMPLE_RATE = 22050f;
    private static final int CHUNK_FRAMES = 512;

    private volatile boolean running = false;
    private Thread audioThread;

    // Spatial acoustic state updated safely from the main render loop
    private volatile float playerX = 0f;
    private volatile float playerZ = -0.4f;
    private volatile float camYaw = FastMath.PI;
    private volatile int nearbyConversationCount = 0;

    // Smoothed volume multipliers (prevents clicks on mute or zone crossing)
    private float masterGain = 0f;
    private float cardioGain = 0f;
    private float cardioPan = 0f;
    private float weightsGain = 0f;
    private float weightsPan = 0f;
    private float lockerFactor = 0f;
    private float cafeGain = 0f;
    private float outdoorFactor = 0f;
    private float chatterGain = 0f;

    public void start() {
        if (running) {
            return;
        }
        running = true;
        audioThread = new Thread(this::audioLoop, "IronTitan-GymAmbience");
        audioThread.setDaemon(true);
        audioThread.start();
    }

    public void updateListener(Vector3f position, float cameraYaw) {
        this.playerX = position.x;
        this.playerZ = position.z;
        this.camYaw = cameraYaw;
    }

    public void setNearbyConversationCount(int count) {
        this.nearbyConversationCount = Math.max(0, Math.min(4, count));
    }

    public void stop() {
        running = false;
        if (audioThread != null) {
            audioThread.interrupt();
        }
    }

    private void audioLoop() {
        AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 2, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format, CHUNK_FRAMES * 4 * 4);
            line.start();

            byte[] pcm = new byte[CHUNK_FRAMES * 4];
            Random rng = new Random(2026);

            // Filter state for smooth warm pink/brown ventilation air noise
            double lp1 = 0.0, lp2 = 0.0, lp3 = 0.0;
            double phase60 = 0.0;
            double phase120 = 0.0;
            double phaseTread = 0.0;

            // Subtle occasional distant plate settle event
            double clinkTimer = 3.5;
            double clinkEnv = 0.0;
            double clinkFreq = 680.0;
            double clinkPhase = 0.0;
            float clinkPan = 0f;

            while (running) {
                float targetMaster = SoundFX.isMuted() ? 0.0f : 1.0f;

                // Compute smooth spatial proximity & stereo pan to key acoustic zones
                float px = this.playerX;
                float pz = this.playerZ;
                float yaw = this.camYaw;
                float rightX = -FastMath.cos(yaw);
                float rightZ = FastMath.sin(yaw);

                // Cardio zone center (-13.5, +3.5)
                float cdx = -13.5f - px;
                float cdz = 3.5f - pz;
                float cDist = FastMath.sqrt(cdx * cdx + cdz * cdz);
                float targetCardio = FastMath.clamp(1.0f - (cDist / 16.0f), 0f, 1f);
                float targetCardioPan = (cDist > 0.2f) ? FastMath.clamp((cdx * rightX + cdz * rightZ) / cDist, -0.75f, 0.75f) : 0f;

                // Weights/Machines activity center (-10.0, -7.5)
                float wdx = -10.0f - px;
                float wdz = -7.5f - pz;
                float wDist = FastMath.sqrt(wdx * wdx + wdz * wdz);
                float targetWeights = FastMath.clamp(1.0f - (wDist / 22.0f), 0.15f, 1f);
                float targetWeightsPan = (wDist > 0.2f) ? FastMath.clamp((wdx * rightX + wdz * rightZ) / wDist, -0.75f, 0.75f) : 0f;

                // Locker room acoustic dampening (inside X in [-4.6, 5.2], Z > 6.6)
                boolean inLocker = (px >= -4.6f && px <= 5.2f && pz >= 6.6f);
                float targetLocker = inLocker ? 1.0f : 0.0f;

                // Recovery Cafe spatial warmth & cup/conversation ambience around (-3.0, +3.6)
                float cafDx = -2.2f - px;
                float cafDz = 3.6f - pz;
                float cafDist = FastMath.sqrt(cafDx * cafDx + cafDz * cafDz);
                float targetCafe = FastMath.clamp(1.0f - (cafDist / 8.5f), 0f, 1f) * (1.0f - targetLocker);

                // Outdoor Street Workout Park gentle open-air breeze when outside (Z < -11.6)
                float targetOutdoor = pz < -11.6f ? FastMath.clamp((-11.6f - pz) / 2.2f, 0f, 1f) : 0f;

                // Smooth envelope tracking per chunk
                masterGain += (targetMaster - masterGain) * 0.08f;
                cardioGain += (targetCardio - cardioGain) * 0.06f;
                cardioPan += (targetCardioPan - cardioPan) * 0.08f;
                weightsGain += (targetWeights - weightsGain) * 0.06f;
                weightsPan += (targetWeightsPan - weightsPan) * 0.08f;
                lockerFactor += (targetLocker - lockerFactor) * 0.06f;
                cafeGain += (targetCafe - cafeGain) * 0.06f;
                outdoorFactor += (targetOutdoor - outdoorFactor) * 0.06f;
                float targetChatter = Math.min(1.0f, nearbyConversationCount * 0.45f + cafeGain * 0.35f) * (1.0f - lockerFactor * 0.65f);
                chatterGain += (targetChatter - chatterGain) * 0.05f;

                // Schedule very subtle distant gym plate clink every 6..13 seconds
                clinkTimer -= (CHUNK_FRAMES / SAMPLE_RATE);
                if (clinkTimer <= 0.0) {
                    clinkTimer = 6.5 + rng.nextDouble() * 7.5;
                    clinkEnv = 0.018 * weightsGain * (1.0 - lockerFactor * 0.65);
                    clinkFreq = 520.0 + rng.nextDouble() * 320.0;
                    clinkPan = weightsPan;
                }

                for (int i = 0; i < CHUNK_FRAMES; i++) {
                    double white = rng.nextDouble() * 2.0 - 1.0;
                    // Multi-stage lowpass for soft commercial HVAC airflow
                    lp1 += 0.045 * (white - lp1);
                    lp2 += 0.018 * (lp1 - lp2);
                    lp3 += 0.008 * (lp2 - lp3);

                    phase60 += (2.0 * Math.PI * 58.0) / SAMPLE_RATE;
                    phase120 += (2.0 * Math.PI * 116.0) / SAMPLE_RATE;
                    phaseTread += (2.0 * Math.PI * 92.0) / SAMPLE_RATE;
                    if (phase60 > Math.PI * 200.0) {
                        phase60 -= Math.PI * 200.0;
                        phase120 -= Math.PI * 200.0;
                        phaseTread -= Math.PI * 200.0;
                    }

                    // 1. Subtle indoor AC / HVAC hum blended smoothly with soft outdoor park breeze
                    double indoorScale = 1.0 - outdoorFactor * 0.85;
                    double hvacHum = (Math.sin(phase60) * 0.009 + Math.sin(phase120) * 0.004) * indoorScale;
                    double airFlow = (lp2 * (0.042 - lockerFactor * 0.012) + lp3 * 0.032) * indoorScale;
                    double breezeMod = 0.6 + 0.4 * Math.sin(phase60 * 0.03);
                    double outdoorBreeze = (lp1 * 0.024 + lp2 * 0.038) * outdoorFactor * breezeMod;
                    double baseL = hvacHum + airFlow + outdoorBreeze;
                    double baseR = hvacHum + airFlow * 0.96 + outdoorBreeze * 0.94;

                    // 2. Spatialized Cardio treadmill belt/motor whisper
                    double treadSig = (Math.sin(phaseTread) * 0.008 + lp1 * 0.018) * cardioGain * indoorScale * (1.0 - lockerFactor * 0.7);
                    double cLeft = treadSig * (0.5 - cardioPan * 0.45);
                    double cRight = treadSig * (0.5 + cardioPan * 0.45);

                    // 3. Occasional distant muffled metallic weight settle (or porcelain cup clink in Cafe)
                    double clinkSig = 0.0;
                    if (clinkEnv > 0.0001) {
                        clinkPhase += (2.0 * Math.PI * clinkFreq) / SAMPLE_RATE;
                        clinkSig = (Math.sin(clinkPhase) * 0.65 + Math.sin(clinkPhase * 1.48) * 0.35) * clinkEnv * indoorScale;
                        clinkEnv *= 0.9993;
                    }
                    double wLeft = clinkSig * (0.5 - clinkPan * 0.45);
                    double wRight = clinkSig * (0.5 + clinkPan * 0.45);

                    // 4. Very subtle soft lounge/gym room conversation murmur when nearby NPCs talk
                    double chatterMod = 0.5 + 0.5 * Math.sin(phase60 * 0.09) * Math.cos(phase120 * 0.04);
                    double chatterSig = (lp1 - lp2) * 0.022 * chatterGain * chatterMod;

                    double outL = (baseL + cLeft + wLeft + chatterSig) * masterGain;
                    double outR = (baseR + cRight + wRight + chatterSig * 0.92) * masterGain;

                    short sL = (short) Math.max(-32000, Math.min(32000, outL * 32767.0));
                    short sR = (short) Math.max(-32000, Math.min(32000, outR * 32767.0));

                    int idx = i * 4;
                    pcm[idx] = (byte) (sL & 0xFF);
                    pcm[idx + 1] = (byte) ((sL >> 8) & 0xFF);
                    pcm[idx + 2] = (byte) (sR & 0xFF);
                    pcm[idx + 3] = (byte) ((sR >> 8) & 0xFF);
                }

                line.write(pcm, 0, pcm.length);
            }
            line.stop();
        } catch (Exception ignored) {
            // Gracefully degrade if headless or audio device is unavailable
        }
    }
}
