package com.irontitan.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Procedural arcade & gym sound effect synthesizer using Java Sound API.
 * Generates punch impacts, heavy bench press grunts, iron plate clangs, dashes, and level-up fanfares.
 */
public final class SoundFX {

    private static final float SAMPLE_RATE = 22050f;
    private static final ExecutorService AUDIO_POOL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "IronTitan-Audio");
        t.setDaemon(true);
        return t;
    });

    private static volatile boolean muted = false;

    private SoundFX() {}

    public static boolean isMuted() {
        return muted;
    }

    public static void toggleMute() {
        muted = !muted;
    }

    public static void playRepGood() {
        playTone(520, 680, 90, 0.16);
    }

    public static void playRepPerfect() {
        playTone(660, 990, 110, 0.20);
    }

    /**
     * Aggressive effort grunt + iron plate clang for heavy bench press, squats, and deadlifts.
     */
    public static void playBenchPressEffort(boolean perfect) {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            // Low aggressive effort rumble (sawtooth-like harmonic)
            playGruntSync(perfect ? 135 : 112, perfect ? 92 : 76, 150, 0.30);
            // Metallic iron weight plate clang on lockout
            playMetallicClangSync(perfect ? 1380 : 1120, 125, perfect ? 0.24 : 0.17);
        });
    }

    public static void playPlateClang() {
        if (muted) return;
        AUDIO_POOL.submit(() -> playMetallicClangSync(1240, 115, 0.18));
    }

    public static void playPunch() {
        playTone(170, 65, 85, 0.26);
    }

    public static void playHeavyHit() {
        playTone(140, 42, 140, 0.34);
    }

    /**
     * Crisp, funny cartoon-style slap impact sound (sharp crack + quick bass thump).
     */
    public static void playSlap() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            try {
                AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
                int durationMs = 115;
                int numSamples = (int) ((durationMs / 1000.0) * SAMPLE_RATE);
                byte[] buf = new byte[numSamples];
                java.util.Random rng = new java.util.Random(77);
                for (int i = 0; i < numSamples; i++) {
                    double t = (double) i / numSamples;
                    double crackEnv = Math.pow(1.0 - t, 4.5);
                    double thumpEnv = Math.sin(Math.min(1.0, t * 2.5) * Math.PI) * (1.0 - t);
                    double noise = (rng.nextDouble() * 2.0 - 1.0) * crackEnv * 0.85;
                    double thump = Math.sin(2.0 * Math.PI * (220.0 - 140.0 * t) * (i / SAMPLE_RATE)) * thumpEnv * 0.65;
                    double val = (noise + thump) * 0.36;
                    buf[i] = (byte) Math.max(-127, Math.min(127, val * 127.0));
                }
                writeBuffer(format, buf);
            } catch (Exception ignored) {
            }
        });
    }

    public static void playBlock() {
        playTone(320, 220, 65, 0.16);
    }

    public static void playDash() {
        playTone(460, 160, 95, 0.14);
    }

    public static void playFlex() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playSync(260, 390, 90, 0.16);
            playSync(390, 520, 120, 0.18);
        });
    }

    public static void playBell() {
        playTone(880, 860, 240, 0.20);
    }

    public static void playLevelUp() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playSync(523, 523, 90, 0.18);
            playSync(659, 659, 90, 0.18);
            playSync(784, 1046, 180, 0.22);
        });
    }

    public static void playDrink() {
        playTone(340, 620, 130, 0.15);
    }

    /** Subtle zone-aware sneaker footstep on gym rubber, wood, stone, or tile flooring. */
    public static void playFootstep(boolean hardFloor, boolean sprinting) {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            try {
                AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
                int durationMs = sprinting ? 48 : 56;
                int numSamples = (int) ((durationMs / 1000.0) * SAMPLE_RATE);
                byte[] buf = new byte[numSamples];
                java.util.Random rng = new java.util.Random(System.nanoTime());
                double baseFreq = hardFloor ? 195.0 : 108.0;
                double vol = sprinting ? 0.11 : 0.075;
                for (int i = 0; i < numSamples; i++) {
                    double t = (double) i / numSamples;
                    double env = Math.pow(1.0 - t, 3.2);
                    double thud = Math.sin(2.0 * Math.PI * (baseFreq - 45.0 * t) * (i / SAMPLE_RATE)) * 0.65;
                    double scuff = (rng.nextDouble() * 2.0 - 1.0) * (hardFloor ? 0.45 : 0.28);
                    double val = (thud + scuff) * env * vol;
                    buf[i] = (byte) Math.max(-127, Math.min(127, val * 127.0));
                }
                writeBuffer(format, buf);
            } catch (Exception ignored) {
            }
        });
    }

    /** Subtle solid rubber-on-steel thud when picking up or racking dumbbells. */
    public static void playDumbbellRack() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playSync(145, 72, 75, 0.18);
            playMetallicClangSync(840, 85, 0.12);
        });
    }

    /** Subtle metallic cable pulley slide & weight stack pin click for strength machines. */
    public static void playCableMachineSlide() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playMetallicClangSync(1520, 60, 0.11);
            playSync(290, 410, 110, 0.08);
        });
    }

    /** Crisp mechanical pin lock sound for bench or machine adjustments. */
    public static void playBenchAdjust() {
        if (muted) return;
        AUDIO_POOL.submit(() -> playMetallicClangSync(1680, 65, 0.14));
    }

    /** Realistic heavy rubber bumper plate touchdown thud + Olympic sleeve rattle for deadlifts. */
    public static void playDeadliftTouchDown() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playSync(98, 42, 120, 0.28);
            playMetallicClangSync(920, 95, 0.15);
        });
    }

    /** Subtle ceramic/glass cup clink + counter bell for Cafe drink ordering. */
    public static void playCafeOrder() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playSync(940, 1280, 70, 0.14);
            playMetallicClangSync(1860, 75, 0.11);
        });
    }

    /** Energetic start whistle/bell for Fitness Challenges. */
    public static void playChallengeStart() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playSync(620, 620, 95, 0.18);
            playSync(880, 980, 160, 0.22);
        });
    }

    /** Triumphant victory chord when winning or completing a Fitness Challenge. */
    public static void playChallengeWin() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playSync(523, 523, 85, 0.18);
            playSync(659, 659, 85, 0.18);
            playSync(784, 784, 95, 0.20);
            playSync(1046, 1080, 240, 0.24);
        });
    }

    /** Clean positive notification chime when finishing a Gym Task or pickup/dropoff step. */
    public static void playTaskComplete() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            playSync(587, 740, 90, 0.16);
            playSync(880, 1174, 150, 0.19);
        });
    }

    /** Subtle controlled calisthenics exhale/bar grip cue for street workouts. */
    public static void playCalisthenicsEffort() {
        if (muted) return;
        AUDIO_POOL.submit(() -> playGruntSync(148, 105, 110, 0.16));
    }

    /** Deep leather punching-bag impact thud synchronized with actual fist-to-bag contact. */
    public static void playBagHit(boolean heavy) {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            try {
                AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
                int durationMs = heavy ? 145 : 95;
                int numSamples = (int) ((durationMs / 1000.0) * SAMPLE_RATE);
                byte[] buf = new byte[numSamples];
                java.util.Random rng = new java.util.Random(System.nanoTime());
                double startF = heavy ? 128.0 : 165.0;
                double endF = heavy ? 38.0 : 58.0;
                double vol = heavy ? 0.36 : 0.25;
                for (int i = 0; i < numSamples; i++) {
                    double t = (double) i / numSamples;
                    double leatherCrack = Math.pow(1.0 - t, 5.2) * (rng.nextDouble() * 2.0 - 1.0) * 0.72;
                    double freq = startF + (endF - startF) * t;
                    double sandThump = Math.sin(2.0 * Math.PI * freq * (i / SAMPLE_RATE)) * Math.pow(1.0 - t, 1.8) * 0.85;
                    double val = (leatherCrack + sandThump) * vol;
                    buf[i] = (byte) Math.max(-127, Math.min(127, val * 127.0));
                }
                writeBuffer(format, buf);
            } catch (Exception ignored) {
            }
        });
    }

    /** Subtle metallic swivel & hanging chain clink when a heavy bag swings strongly. */
    public static void playBagChain() {
        if (muted) return;
        AUDIO_POOL.submit(() -> playMetallicClangSync(1960, 72, 0.085));
    }

    /** Fast air-snap whoosh for boxing jabs, hooks, uppercuts, and evasive head slips. */
    public static void playGloveWhoosh() {
        if (muted) return;
        AUDIO_POOL.submit(() -> {
            try {
                AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
                int durationMs = 75;
                int numSamples = (int) ((durationMs / 1000.0) * SAMPLE_RATE);
                byte[] buf = new byte[numSamples];
                java.util.Random rng = new java.util.Random(System.nanoTime());
                for (int i = 0; i < numSamples; i++) {
                    double t = (double) i / numSamples;
                    double env = Math.sin(t * Math.PI) * (1.0 - 0.35 * t);
                    double val = (rng.nextDouble() * 2.0 - 1.0) * env * 0.14;
                    buf[i] = (byte) Math.max(-127, Math.min(127, val * 127.0));
                }
                writeBuffer(format, buf);
            } catch (Exception ignored) {
            }
        });
    }

    /** Metallic brass boxing ring bell (1 ring for round start, 2-3 rings for round end). */
    public static void playRingBell(int strikes) {
        if (muted) return;
        int count = Math.max(1, Math.min(3, strikes));
        AUDIO_POOL.submit(() -> {
            for (int c = 0; c < count; c++) {
                playMetallicClangSync(1040, 220, 0.24);
                try {
                    Thread.sleep(70);
                } catch (InterruptedException ignored) {
                    break;
                }
            }
        });
    }

    private static void playTone(double startFreq, double endFreq, int durationMs, double volume) {
        if (muted) return;
        AUDIO_POOL.submit(() -> playSync(startFreq, endFreq, durationMs, volume));
    }

    private static void playSync(double startFreq, double endFreq, int durationMs, double volume) {
        try {
            AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
            int numSamples = (int) ((durationMs / 1000.0) * SAMPLE_RATE);
            byte[] buf = new byte[numSamples];
            double phase = 0.0;
            for (int i = 0; i < numSamples; i++) {
                double t = (double) i / numSamples;
                double freq = startFreq + (endFreq - startFreq) * t;
                double env = 1.0 - t;
                phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
                buf[i] = (byte) (Math.sin(phase) * 127.0 * volume * env);
            }
            writeBuffer(format, buf);
        } catch (Exception ignored) {
        }
    }

    private static void playGruntSync(double startFreq, double endFreq, int durationMs, double volume) {
        try {
            AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
            int numSamples = (int) ((durationMs / 1000.0) * SAMPLE_RATE);
            byte[] buf = new byte[numSamples];
            double phase = 0.0;
            for (int i = 0; i < numSamples; i++) {
                double t = (double) i / numSamples;
                double freq = startFreq + (endFreq - startFreq) * t;
                double env = Math.sin(t * Math.PI);
                phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
                // Gritty harmonics for aggressive vocal strain feel
                double wave = Math.sin(phase) * 0.65 + Math.sin(phase * 2.02) * 0.25 + Math.sin(phase * 3.05) * 0.15;
                buf[i] = (byte) Math.max(-127, Math.min(127, wave * 127.0 * volume * env));
            }
            writeBuffer(format, buf);
        } catch (Exception ignored) {
        }
    }

    private static void playMetallicClangSync(double baseFreq, int durationMs, double volume) {
        try {
            AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
            int numSamples = (int) ((durationMs / 1000.0) * SAMPLE_RATE);
            byte[] buf = new byte[numSamples];
            for (int i = 0; i < numSamples; i++) {
                double t = (double) i / numSamples;
                double env = Math.pow(1.0 - t, 2.2);
                double sec = i / SAMPLE_RATE;
                double ring = Math.sin(2 * Math.PI * baseFreq * sec) * 0.55
                        + Math.sin(2 * Math.PI * (baseFreq * 1.47) * sec) * 0.30
                        + Math.sin(2 * Math.PI * (baseFreq * 2.13) * sec) * 0.20;
                buf[i] = (byte) Math.max(-127, Math.min(127, ring * 127.0 * volume * env));
            }
            writeBuffer(format, buf);
        } catch (Exception ignored) {
        }
    }

    private static void writeBuffer(AudioFormat format, byte[] buf) throws Exception {
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format);
            line.start();
            line.write(buf, 0, buf.length);
            line.drain();
        }
    }
}
