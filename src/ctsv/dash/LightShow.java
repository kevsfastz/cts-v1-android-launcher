package ctsv.dash;

/**
 * The car's lights move to whatever is playing: finds the hits in the music, and says which lights are on as one message. The
 * messages have the shape of a Tech 2's output tests, recorded on a 2006 CTS-V. The low beams are left out: they are gas
 * discharge lamps and do not like being switched quickly. No Android in here, so the tests can play it.
 */
final class LightShow {
    private LightShow() {
    }

    static final int PARK = 1, FOG = 2, HIGH = 4, FRONT = 8, HAZARD = 16, REVERSE = 32;
    static final int ALL = PARK | FOG | HIGH | FRONT | HAZARD | REVERSE;

    // ---------- which part of the music works which lights ----------

    static final int BASS = 0, MIDDLE = 1, TREBLE = 2;

    /** One part of the sound: its lights on one hit, on the next one, and for how long (seconds, shorter when the hits come fast). */
    static final class Row {
        final int first, second;
        final double most;

        Row(int first, int second, double most) {
            this.first = first;
            this.second = second;
            this.most = most;
        }
    }

    /**
     * THE TABLE. Slow bulbs belong to the bass, where the big hits are and a light stays on longest; quick ones to the treble.
     * The high beams are in both halves of the bass, so they come with every big hit.
     *
     * Not the reverse lamps: the wire of the backup camera hangs on them. The radio brought the camera up, made the music quiet and took the
     * show for a car in reverse (12/26/2026, four times out of four).
     */
    static final Row[] TABLE = {
            new Row(HIGH | HAZARD, HIGH | FOG, 0.20),     // BASS
            new Row(FRONT, FRONT, 0.14),                  // MIDDLE: voices, guitars, the snare
            new Row(FRONT, FRONT, 0.12)};                 // TREBLE: cymbals
    /** on all the time while there is music: so the car is never dark between two hits */
    static final int GLOW = PARK;

    // ---------- messages ----------

    /** everything back to what the car itself wants */
    static final String DASH_END = "6C 40 F1 AE 01 00 00 00 00 00 00", REAR_END = "6C 42 F1 AE 01 00 00 00 00 00 00";

    /** The dash module's lights, all in one message, so they change in the same moment. */
    static String dash(int lights) {
        int a = (lights & HIGH) != 0 ? 0x02 : 0, b = (lights & PARK) != 0 ? 0x20 : 0;
        if ((lights & FOG) != 0) a |= 0x08;
        if ((lights & FRONT) != 0) a |= 0x10;
        if ((lights & HAZARD) != 0) b |= 0x80;
        return String.format(java.util.Locale.US, "6C 40 F1 AE 01 1A %02X A0 %02X 00 00", a, b);
    }

    /** The rear module's: only the reverse lamps. No show has them any more; one of an older version may still owe the end of it. */
    static String rear(int lights) {
        return "6C 42 F1 AE 01 00 00 10 " + ((lights & REVERSE) != 0 ? "10" : "00") + " 00 00";
    }

    private static final java.util.regex.Pattern OURS = java.util.regex.Pattern.compile(
            "6C 40 F1 AE 01 1A (00|02|08|0A|10|12|18|1A) A0 (00|20|80|A0) 00 00|6C 42 F1 AE 01 00 00 10 (00|10) 00 00|" + DASH_END + "|" + REAR_END);

    /** Nothing but these may go out for a show: no horn, no trunk, no low beams. */
    static boolean isShow(String f) {
        return f != null && OURS.matcher(f).matches();
    }

    static boolean isEnd(String f) {
        return DASH_END.equals(f) || REAR_END.equals(f);
    }

    // ---------- the beat ----------

    /**
     * Finds the hits in music from the loudness of three parts of the sound, best about 50 times a second. A hit is a jump that
     * is bigger than the jumps of the last few seconds usually are. Loudness is taken the way the ear does it, and against the
     * loudest moment of the last seconds, so a quiet song works like a loud one.
     */
    static final class Beat {
        /** a jump is measured against the quietest of this many seconds; how long usual jumps are remembered; how fast the loudest fades */
        private static final double LOOK = 0.062, USUAL = 2.5, LOUDEST = 12;
        /** two hits of one part are never closer than this: a light needs a tenth of a second on and one off */
        private static final double REST = 0.2;
        /** below this it is not music */
        private static final double SILENCE = 1e-3;

        private static final class Part {
            private final double[] at = new double[16], was = new double[16];
            private int n;
            private double peak = SILENCE, mean, square, last = -9, until = -9, now;
            private boolean second;

            boolean hear(double t, double dt, double v, double most) {
                peak = Math.max(v, Math.max(SILENCE, peak * Math.exp(-dt / LOUDEST)));
                double y = Math.log1p(3 * v / peak) / Math.log1p(3), low = y, prev = n > 0 ? was[(n - 1) & 15] : 0;
                for (int i = n - 1; i >= 0 && i > n - 16 && t - at[i & 15] < LOOK; i--) low = Math.min(low, was[i & 15]);
                double jump = y - low, spread = Math.sqrt(Math.max(0, square - mean * mean)), share = 1 - Math.exp(-dt / USUAL);
                boolean hit = v > SILENCE && jump > mean + 0.6 * spread + 0.03 && y > 0.3 && y >= prev && t - last > REST - 1e-6;
                mean += (jump - mean) * share;
                square += (jump * jump - square) * share;
                at[n & 15] = t;
                was[n++ & 15] = y;
                if (n > 1 << 20) n -= 1 << 19;
                if (hit) {
                    until = t + Math.max(0.1, Math.min(most, 0.45 * (t - last)));
                    last = t;
                    second = !second;
                }
                return hit;
            }
        }

        private final Part[] parts = {new Part(), new Part(), new Part()};
        private final double[] changed = {-9, -9, -9, -9, -9, -9};
        private double before = -9, heardAt = -9;
        private int on;
        /** how many big hits there were: for the picture on the screen */
        int hits;

        /** low, middle, high: 0 and up, any scale; t in seconds. Returns the lights for now. */
        int hear(double t, double low, double middle, double high) {
            double dt = Math.max(0.001, Math.min(0.2, t - before)), all[] = {low, middle, high};
            before = t;
            int want = 0;
            for (int i = 0; i < 3; i++) {
                if (parts[i].hear(t, dt, all[i], TABLE[i].most) && i == BASS) hits++;
                if (all[i] > SILENCE) heardAt = t;
                if (t < parts[i].until) want |= parts[i].second ? TABLE[i].first : TABLE[i].second;
            }
            want = t - heardAt > 1.5 ? 0 : want | GLOW;
            // no light changes twice within a tenth of a second: quicker than that is only a flicker
            for (int i = 0; i < 6; i++) {
                int l = 1 << i;
                if (((want ^ on) & l) == 0 || t - changed[i] < 0.1 - 1e-6) continue;
                on ^= l;
                changed[i] = t;
            }
            return on;
        }
    }

    // ---------- how loud the three parts are ----------

    /** Takes a piece of sound apart. Samples as Android's Visualizer hands them out: 8 bits, 128 is the middle. */
    static final class Ear {
        private final int size;
        private final double[] window, re, im, cos, sin;
        private final int[] from = new int[3], to = new int[3];
        final double[] parts = new double[3];
        /** the largest sample of the last piece, 0 to 128: how well the sound can be heard at all */
        int peak;

        Ear(int size, double rate) {
            this.size = size;
            window = new double[size];
            re = new double[size];
            im = new double[size];
            cos = new double[size / 2];
            sin = new double[size / 2];
            for (int i = 0; i < size; i++) window[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (size - 1));
            for (int i = 0; i < size / 2; i++) {
                cos[i] = Math.cos(2 * Math.PI * i / size);
                sin[i] = -Math.sin(2 * Math.PI * i / size);
            }
            double[] edge = {30, 150, 200, 2000, 3000, 10000};
            for (int i = 0; i < 3; i++) {
                from[i] = Math.max(1, (int) Math.round(edge[2 * i] * size / rate));
                to[i] = Math.min(size / 2 - 1, Math.max(from[i], (int) Math.floor(edge[2 * i + 1] * size / rate)));
            }
        }

        double[] hear(byte[] wave) {
            peak = 0;
            for (int i = 0; i < size; i++) {
                int v = (wave[i] & 0xFF) - 128;
                peak = Math.max(peak, Math.abs(v));
                re[i] = v / 128.0 * window[i];
                im[i] = 0;
            }
            for (int i = 1, j = 0; i < size; i++) {
                int bit = size >> 1;
                for (; (j & bit) != 0; bit >>= 1) j ^= bit;
                j ^= bit;
                if (i < j) {
                    double x = re[i];
                    re[i] = re[j];
                    re[j] = x;
                }
            }
            for (int len = 2; len <= size; len <<= 1) {
                int half = len / 2, step = size / len;
                for (int i = 0; i < size; i += len) {
                    for (int k = 0; k < half; k++) {
                        double c = cos[k * step], s = sin[k * step];
                        int p = i + k, q = p + half;
                        double x = re[q] * c - im[q] * s, y = re[q] * s + im[q] * c;
                        re[q] = re[p] - x;
                        im[q] = im[p] - y;
                        re[p] += x;
                        im[p] += y;
                    }
                }
            }
            for (int i = 0; i < 3; i++) {
                double e = 0;
                for (int k = from[i]; k <= to[i]; k++) e += re[k] * re[k] + im[k] * im[k];
                parts[i] = Math.sqrt(e) * 2 / size;
            }
            // the last bit of 8 is noise, not music
            if (peak < 2) parts[0] = parts[1] = parts[2] = 0;
            return parts;
        }
    }

    // ---------- when the next message is due ----------

    /**
     * Turns wishes into messages: only what changed, never closer together than the car takes them, and what is on is said
     * again now and then, because a module may forget a test that nobody keeps up.
     */
    static final class Pace {
        static final long GAP_MS = 85, AGAIN_MS = 1500;
        private String dash, rear;
        /** the rear module has had something of ours, and nobody knows what of it got there */
        private boolean rearLost;
        private long dashAt = -AGAIN_MS, rearAt = -AGAIN_MS, any = -GAP_MS;

        /** The message for this moment, or null. It counts as out only when went() says so. */
        String next(long now, int lights) {
            if (now - any < GAP_MS) return null;
            String d = dash(lights), r = rear(lights);
            boolean back = (lights & REVERSE) != 0, due = rear == null ? back || rearLost : !r.equals(rear);
            // a light that has to go out comes before everything new: the dash module's could keep it waiting for a whole song
            if (due && !back) return r;
            // otherwise the dash module has the big lights: it goes first
            if (!d.equals(dash)) return d;
            if (due) return r;
            if (now - dashAt >= AGAIN_MS) return d;
            return back && now - rearAt >= AGAIN_MS ? r : null;
        }

        void went(long now, String f) {
            any = now;
            if (f.startsWith("6C 40")) {
                dash = f;
                dashAt = now;
            } else {
                rear = f;
                rearAt = now;
                rearLost = false;
            }
        }

        /** Nobody knows what the car has: everything is said once more, also that a light is off. */
        void lost() {
            rearLost |= rear != null;
            dash = rear = null;
        }

        /** A new show: the car has nothing of ours. */
        void fresh() {
            rearLost = false;
            dash = rear = null;
        }
    }
}
