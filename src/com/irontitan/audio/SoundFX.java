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
