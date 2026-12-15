package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.npjt25.godzillaminusone.Config;
import net.minecraft.util.Mth;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The owner's recordings for Godzilla Minus Zero's underwater intimidation display and what his glow does with them,
 * on both sides (the server times the display by them; the client lights him by them).
 *
 * <p>Each recording's level, its loudest sample in each 10 ms of it (dBFS), was measured on the original stereo
 * recording by tools/make_intimidation.py (assets/godzillaminusone/audio_envelopes): nothing in the game listens to the
 * sound as it plays, so neither the volume it's heard at (the game's, the distance, a muted speaker) nor anything else
 * that makes a noise has any say in how brightly he glows. The display's timeline is the recording, then (if
 * {@link Config#INTIMIDATION_ENDING}) the closing one straight after it.
 *
 * <p>His glow: above the threshold level (-12 dBFS) his plates and eyes light, the louder the brighter, full at
 * -2 dBFS ({@link #brightness}); smoothed ({@link Envelope}): quick to brighten (his plates 40 ms, his eyes 30), held a
 * moment at a peak (60 ms, 80), fading as it quietens (300 ms, 450; the water round him 60 ms and 400). Worked out in
 * advance over the whole timeline, 10 ms at a time, so a slow frame rate can't skip a peak; read between its steps.
 */
public final class IntimidationAudio {
    /** A recording: its level every 10 ms, how long it is, and (the main one) where the parts it's cut into begin. */
    public static final class Recording {
        public final float[] levelsDb;
        public final double seconds;
        public final double[] partStarts;
        public final float peakDb;
        public final double peakSeconds;

        Recording(float[] levelsDb, double seconds, double[] partStarts, float peakDb, double peakSeconds) {
            this.levelsDb = levelsDb;
            this.seconds = seconds;
            this.partStarts = partStarts;
            this.peakDb = peakDb;
            this.peakSeconds = peakSeconds;
        }

        /** Its level {@code t} seconds in (dBFS; between windows, between their levels; -140 outside it). */
        public float levelAt(double t) {
            if (t < 0.0 || t >= this.seconds) {
                return SILENCE;
            }
            double x = t / WINDOW - 0.5;
            int i = Mth.floor(x);
            float f = (float) (x - i);
            float a = this.levelsDb[Mth.clamp(i, 0, this.levelsDb.length - 1)];
            float b = this.levelsDb[Mth.clamp(i + 1, 0, this.levelsDb.length - 1)];
            return a + (b - a) * f;
        }

        /** The loudest it is in the window {@code t} seconds in (dBFS). */
        public float windowAt(double t) {
            if (t < 0.0 || t >= this.seconds) {
                return SILENCE;
            }
            return this.levelsDb[Math.min(this.levelsDb.length - 1, (int) (t / WINDOW))];
        }
    }

    /** Seconds per measured window. */
    public static final double WINDOW = 0.01;
    public static final float SILENCE = -140.0F;
    /** The water round him: quick to light, slower to darken (ms). */
    public static final int AMBIENT_ATTACK = 60;
    public static final int AMBIENT_RELEASE = 400;

    private static Recording main;
    private static Recording end;

    private IntimidationAudio() {
    }

    /** The recording (35.73 s). */
    public static synchronized Recording main() {
        if (main == null) {
            main = load("godzilla_minus_zero_intimidation");
        }
        return main;
    }

    /** The closing recording (7.6 s), straight after it. */
    public static synchronized Recording end() {
        if (end == null) {
            end = load("godzilla_minus_zero_intimidation_end");
        }
        return end;
    }

    private static Recording load(String name) {
        String path = "/assets/godzillaminusone/audio_envelopes/" + name + ".json";
        try (InputStream in = IntimidationAudio.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing " + path);
            }
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray levels = json.getAsJsonArray("levelsDb");
            float[] db = new float[levels.size()];
            for (int i = 0; i < db.length; i++) {
                db[i] = levels.get(i).getAsFloat();
            }
            double[] parts = new double[0];
            if (json.has("partStartsSeconds")) {
                JsonArray p = json.getAsJsonArray("partStartsSeconds");
                parts = new double[p.size()];
                for (int i = 0; i < parts.length; i++) {
                    parts[i] = p.get(i).getAsDouble();
                }
            }
            return new Recording(db, json.get("durationSeconds").getAsDouble(), parts, json.get("peakDb").getAsFloat(),
                    json.get("peakSeconds").getAsDouble());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("couldn't read " + path, e);
        }
    }

    /** How long the display's sound lasts (seconds): the recording, and the closing one if it follows. */
    public static double seconds(boolean ending) {
        return main().seconds + (ending ? end().seconds : 0.0);
    }

    /** ...in ticks (20 a second, rounded up: 715 for the recording alone). */
    public static int ticks(boolean ending) {
        return Mth.ceil(main().seconds * 20.0 - 1.0E-6) + (ending ? Mth.ceil(end().seconds * 20.0 - 1.0E-6) : 0);
    }

    /** The level {@code t} seconds into the display (dBFS): the recording's, then the closing one's. */
    public static float levelAt(double t, boolean ending) {
        Recording m = main();
        if (t < m.seconds) {
            return m.levelAt(t);
        }
        return ending ? end().levelAt(t - m.seconds) : SILENCE;
    }

    /** How brightly a level lights him: nothing below {@code threshold}, then in proportion, all of it from {@code full} up. */
    public static float brightness(float db, float threshold, float full) {
        if (full <= threshold) {
            return db >= threshold ? 1.0F : 0.0F;
        }
        return Mth.clamp((db - threshold) / (full - threshold), 0.0F, 1.0F);
    }

    /** ...with the config's levels (-12 and -2 dBFS by default). */
    public static float brightness(float db) {
        return brightness(db, Config.INTIMIDATION_THRESHOLD_DB.get().floatValue(), Config.INTIMIDATION_FULL_DB.get().floatValue());
    }

    /**
     * A glow over the display's timeline, 10 ms a step: the brightness the level asks for, followed quickly as it rises
     * (reaching 95% of a step up in {@code attack} ms), held at a peak for {@code hold} ms, then let go as it falls
     * (95% of the way down in {@code release} ms). It runs on past the end of the sound until it's dark.
     */
    public static final class Envelope {
        private final float[] values;

        Envelope(float[] values) {
            this.values = values;
        }

        /** Its brightness {@code t} seconds into the display (0 to 1), between its steps too. */
        public float at(double t) {
            if (t < 0.0) {
                return 0.0F;
            }
            double x = t / WINDOW;
            int i = (int) x;
            if (i >= this.values.length - 1) {
                return 0.0F;
            }
            float f = (float) (x - i);
            return this.values[i] + (this.values[i + 1] - this.values[i]) * f;
        }

        /** How many 10 ms steps it runs to. */
        public int length() {
            return this.values.length;
        }

        /** The time (seconds) it's brightest between {@code from} and {@code to}. */
        public double brightestBetween(double from, double to) {
            int a = Math.max(0, (int) (from / WINDOW));
            int b = Math.min(this.values.length - 1, (int) (to / WINDOW));
            int best = a;
            for (int i = a; i <= b; i++) {
                if (this.values[i] > this.values[best]) {
                    best = i;
                }
            }
            return best * WINDOW;
        }
    }

    private static final Map<String, Envelope> CACHE = new HashMap<>();

    /** The glow of the display's timeline with these settings (worked out once, then kept). */
    public static synchronized Envelope envelope(boolean ending, float threshold, float full, int attackMs, int holdMs, int releaseMs) {
        String key = ending + "/" + threshold + "/" + full + "/" + attackMs + "/" + holdMs + "/" + releaseMs;
        Envelope cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        double seconds = seconds(ending);
        int steps = (int) Math.ceil(seconds / WINDOW) + (int) Math.ceil((holdMs + releaseMs * 2 + 500) / 10.0);
        float[] out = new float[steps + 1];
        double dt = WINDOW * 1000.0;
        // (a step up: 95% of the way in attackMs; down likewise in releaseMs: time constants a third of each)
        double up = 1.0 - Math.exp(-dt / Math.max(1.0, attackMs / 3.0));
        double down = 1.0 - Math.exp(-dt / Math.max(1.0, releaseMs / 3.0));
        double level = 0.0;
        double held = 0.0;
        for (int i = 0; i <= steps; i++) {
            double t = (i + 0.5) * WINDOW;
            Recording m = main();
            float db = t < m.seconds ? m.windowAt(t) : ending ? end().windowAt(t - m.seconds) : SILENCE;
            double target = brightness(db, threshold, full);
            if (target >= level) {
                level += (target - level) * up;
                held = holdMs;
            } else if (held > 0.0) {
                held -= dt;
            } else {
                level += (target - level) * down;
            }
            out[i] = level < 1.0E-3 ? 0.0F : (float) level;
        }
        Envelope envelope = new Envelope(out);
        CACHE.put(key, envelope);
        return envelope;
    }

    /** His plates' glow with the config's settings. */
    public static Envelope dorsal(boolean ending) {
        return envelope(ending, Config.INTIMIDATION_THRESHOLD_DB.get().floatValue(), Config.INTIMIDATION_FULL_DB.get().floatValue(),
                Config.INTIMIDATION_DORSAL_ATTACK.get(), Config.INTIMIDATION_DORSAL_HOLD.get(), Config.INTIMIDATION_DORSAL_RELEASE.get());
    }

    /** His eyes' (lighting with his plates, a little slower to go dark). */
    public static Envelope eyes(boolean ending) {
        return envelope(ending, Config.INTIMIDATION_THRESHOLD_DB.get().floatValue(), Config.INTIMIDATION_FULL_DB.get().floatValue(),
                Config.INTIMIDATION_EYE_ATTACK.get(), Config.INTIMIDATION_EYE_HOLD.get(), Config.INTIMIDATION_EYE_RELEASE.get());
    }

    /** The water's round him. */
    public static Envelope ambient(boolean ending) {
        return envelope(ending, Config.INTIMIDATION_THRESHOLD_DB.get().floatValue(), Config.INTIMIDATION_FULL_DB.get().floatValue(),
                AMBIENT_ATTACK, 0, AMBIENT_RELEASE);
    }

    /**
     * The colour of his glow at a brightness (0 to 1), from the deep blue of energy lying dormant through electric blue to
     * a bright cyan, white-blue at its fullest: {r, g, b}, 0 to 1.
     */
    public static float[] colour(float brightness) {
        float b = Mth.clamp(brightness, 0.0F, 1.0F) * (PALETTE.length - 1);
        int i = Math.min(PALETTE.length - 2, (int) b);
        float f = b - i;
        float[] out = new float[3];
        for (int c = 0; c < 3; c++) {
            out[c] = (PALETTE[i][c] + (PALETTE[i + 1][c] - PALETTE[i][c]) * f) / 255.0F;
        }
        return out;
    }

    /** #001B35, #003D80, #005DCC, #006BFF, #00CCFF, #A8F4FF. */
    private static final int[][] PALETTE = {
            {0x00, 0x1B, 0x35}, {0x00, 0x3D, 0x80}, {0x00, 0x5D, 0xCC}, {0x00, 0x6B, 0xFF}, {0x00, 0xCC, 0xFF}, {0xA8, 0xF4, 0xFF},
    };
}
