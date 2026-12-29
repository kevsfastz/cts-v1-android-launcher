package ctsv.dash;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Coolant, brake fluid and washer fluid. The factory radio showed their messages from what the car's computers know, but nobody has
 * seen the car send one by itself. So they are asked the way a Tech 2 does it, a few times in a drive, and a low one is a warning like
 * the others.
 *
 * Fluid moves in a curve: only the same answer three times in a row, five seconds apart, counts. It is said once. On the next drives a
 * warning that is still there only stands in the list, or not even there when the driver has dismissed it, until the fluid was all
 * right in between or a week is over. Main thread only.
 */
final class Fluids {
    private Fluids() {
    }

    /**
     * NOT PROVEN, and therefore not asked: on 12/25/2026 the brake computer of the one car this was tried on said "Low" (packet 21, fifth byte
     * A0), and in the same answer that the red brake lamp is off. The dash showed no warning, and nobody has looked at the reservoir
     * yet. When it is full, this bit means something else, and everybody would get a warning about his brakes that is not true.
     */
    static final boolean BRAKE_PROVEN = false;

    enum Fluid {
        /** climate module 99, packet 13, first byte: bit 5 set = low. Said "OK" on the car, which nobody has compared with the tank. */
        COOLANT("99 2A0113", 0, 0x20, true, Warn.COOLANT),
        BRAKE("28 2A0121", 4, 0x20, BRAKE_PROVEN, Warn.BRAKE_FLUID),
        /** dash module 40, packet 11, first byte: bit 3 set = low. Said "Full" on the car, which nobody has compared either. */
        WASHER("40 2A0111", 0, 0x08, true, Warn.WASHER);

        final String ask, text, detail = "Check the level";
        final int at, mask;
        /** asked and shown at all */
        final boolean on;

        /** The climate module of 2007 has something else there, the Tech 2 does not show the coolant level for that year. */
        boolean here() {
            return on && !(this == COOLANT && ThisCar.year() == 2007);
        }

        Fluid(String ask, int at, int mask, boolean on, String text) {
            this.ask = ask;
            this.at = at;
            this.mask = mask;
            this.on = on;
            this.text = text;
        }
    }

    /** Who asks the car. The tests put somebody else here. */
    interface Asker {
        void once(String ask, Asks.Heard h);
    }

    static final Asker ASKS = new Asker() {
        @Override
        public void once(String ask, Asks.Heard h) {
            Asks.once(ask, h);
        }
    };
    static Asker asks = ASKS;

    /** the setting: which ones were said, when, and whether the driver has dismissed them */
    static final String KEY = "fluidsSaid";
    static final int NOT_KNOWN = -1, FINE = 0, LOW = 1;

    private static final long FIRST_MS = 45000L, THEN_MS = 10 * 60000L, LATER_MS = 30 * 60000L, AGAIN_MS = 5000L;
    private static final int SURE = 3, MOST_LOOKS = 6, WEEK = 7;
    private static final Handler h = new Handler(Looper.getMainLooper());

    /** One fluid in this drive. */
    private static final class State {
        final Fluid fluid;
        int is = NOT_KNOWN, maybe = NOT_KNOWN, times;

        State(Fluid f) {
            fluid = f;
        }
    }

    private static final List<State> states = new ArrayList<State>();
    private static SharedPreferences sp;
    private static boolean runs;
    private static int looks;
    /** counts up when the engine stops or the car is gone: an answer from before does not count any more */
    private static int drive;

    static {
        for (Fluid f : Fluid.values()) if (f.on) states.add(new State(f));
    }

    static void load(SharedPreferences settings) {
        sp = settings;
    }

    /** What is known in this drive. */
    static int is(Fluid f) {
        for (State s : states) if (s.fluid == f) return s.is;
        return NOT_KNOWN;
    }

    /** The engine begins to run or stops. */
    static void engine(boolean on) {
        if (on == runs) return;
        runs = on;
        stop();
        if (on) h.postDelayed(look, FIRST_MS);
    }

    /** The car sleeps, or is not heard any more: what it said is not so for ever. */
    static void lost() {
        runs = false;
        stop();
        for (State s : states) {
            if (s.is == LOW) Warn.drop(s.fluid.text);
            s.is = NOT_KNOWN;
        }
    }

    private static void stop() {
        h.removeCallbacks(look);
        drive++;
        looks = 0;
        for (State s : states) {
            s.maybe = NOT_KNOWN;
            s.times = 0;
        }
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            looks++;
            for (State s : states) ask(s);
            if (looks < MOST_LOOKS) h.postDelayed(this, looks == 1 ? THEN_MS : LATER_MS);
        }
    };

    private static void ask(final State s) {
        if (!s.fluid.here()) return;
        final int mine = drive;
        asks.once(s.fluid.ask, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] data, long at) {
                if (mine == drive) said(s, data);
            }

            @Override
            public void no(String ask, String why) {
                // it stays as it is; the next look comes anyway
                if (mine != drive) return;
                s.maybe = NOT_KNOWN;
                s.times = 0;
            }
        });
    }

    private static void said(final State s, int[] data) {
        // a shorter answer is none
        if (data == null || data.length <= s.fluid.at) return;
        int now = (data[s.fluid.at] & s.fluid.mask) != 0 ? LOW : FINE;
        if (now == s.is) {
            s.maybe = NOT_KNOWN;
            s.times = 0;
            return;
        }
        if (now != s.maybe) {
            s.maybe = now;
            s.times = 0;
        }
        if (++s.times < SURE) {
            final int mine = drive;
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (mine == drive) ask(s);
                }
            }, AGAIN_MS);
            return;
        }
        s.times = 0;
        s.maybe = NOT_KNOWN;
        boolean was = s.is == LOW;
        s.is = now;
        Journal.note("car: " + s.fluid.name().toLowerCase(java.util.Locale.US) + " fluid " + (now == LOW ? "low" : "all right"));
        if (now == LOW) low(s.fluid);
        else {
            if (was) Warn.set(s.fluid.text, false, "");
            remember(s.fluid, false, false);
        }
    }

    private static void low(Fluid f) {
        JSONObject o = remembered(f);
        int today = Today.number(Today.day()), day = o == null ? -1 : (int) Math.max(-1, o.optLong("day", -1));
        // without a date on either side nobody knows whether a week is over: then it was only just said
        boolean lately = o != null && (today < 0 || day < 0 || Math.abs(today - day) < WEEK);
        if (!lately) {
            Warn.set(f.text, true, f.detail);
            remember(f, true, false);
            return;
        }
        if (!o.optBoolean("away")) Warn.list(f.text, f.detail);
        // said while the radio did not know the date: the week begins now
        if (day < 0 && today >= 0) remember(f, true, o.optBoolean("away"));
    }

    /** Is this warning one of these? */
    static boolean one(String text) {
        for (Fluid f : Fluid.values()) if (f.text.equals(text)) return true;
        return false;
    }

    /** The driver has dismissed it. False when it is none of these. */
    static boolean dismiss(String text) {
        for (Fluid f : Fluid.values()) if (f.text.equals(text)) {
            Warn.drop(text);
            remember(f, true, true);
            return true;
        }
        return false;
    }

    private static List<Object> all() {
        Object v = sp == null ? null : sp.getAll().get(KEY);
        return Lines.read(v instanceof String ? (String) v : "");
    }

    private static JSONObject remembered(Fluid f) {
        for (Object o : all()) if (o instanceof JSONObject && f.name().equals(Lines.text((JSONObject) o, "fluid", 20))) return (JSONObject) o;
        return null;
    }

    /** said: it is low, and the driver was told today; otherwise it is forgotten. */
    private static void remember(Fluid f, boolean said, boolean away) {
        if (sp == null) return;
        List<Object> l = all();
        boolean had = false;
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i) instanceof JSONObject && f.name().equals(Lines.text((JSONObject) l.get(i), "fluid", 20))) {
            l.remove(i);
            had = true;
        }
        if (!said && !had) return;
        if (said) {
            JSONObject o = new JSONObject();
            Lines.put(o, "fluid", f.name());
            if (Today.known()) Lines.put(o, "day", Today.number(Today.day()));
            Lines.put(o, "away", away ? Boolean.TRUE : null);
            l.add(o);
        }
        sp.edit().putString(KEY, Lines.write(l)).apply();
    }
}
