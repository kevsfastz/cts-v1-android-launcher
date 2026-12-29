package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The car on the phone: tells the phone app what the radio knows, and does what the phone asks for.
 *
 * The phone never sends a message for the car. It sends one of the names in NAMES, and whether that may be done now is decided
 * here: with the rules of the radio's own buttons (CarDo, Sender, ShowPage), and a stricter one for what opens the car, because
 * whoever holds the phone may not be in it. Every request gets an answer: it went out, the car answered, no answer, or why not.
 *
 * Every request belongs to the connection it came over. When that one is gone nothing of it begins any more, what it moved
 * stops, and its answers go to nobody else. Main thread only, except linked(), gone() and came(), which the link's own thread
 * calls; what goes out is made into text and sent by a thread of its own. docs/DEVELOPERS.md, "The phone app", has the messages.
 */
final class PhoneCar {
    private PhoneCar() {
    }

    /** The launcher's screen, for what needs one. */
    interface Host {
        /** the start-up show is over */
        boolean ready();

        /** what the radio's screen is needed for more than for the phone, in words, or null */
        String urgent();

        /** why nothing may come to the front of the radio's screen for the phone now, in words, or null. app: it is another app, not a page of the launcher */
        String front(boolean app);

        /** opens the place in the radio's map app; why not, in words, or null */
        String map(String name, String address, String link);

        /** why there can be no light show now, in words, or null */
        String showNot();

        /** may take a moment: the launcher comes to the front first, and right before it begins it asks whether it is still wanted */
        void showStart(Done d);

        void showEnd(String why);

        /** for how many ms it runs, or -1 */
        long showing();

        /** why the last one ended by itself, or "" */
        String showOver();
    }

    interface Done {
        /** false: it was stopped meanwhile, or the phone is gone. Nothing begins then, and nobody waits for an answer */
        boolean wanted();

        /** null, or why not */
        void on(String no);
    }

    interface Line {
        /** false when this connection is not there any more */
        boolean send(JSONObject j, int number);
    }

    static Host host;
    static Line line = new Line() {
        @Override
        public boolean send(JSONObject j, int number) {
            return PhoneLink.send(j, number);
        }
    };

    // ---------- what the phone may ask for ----------

    static final String LOCK = "lock", UNLOCK = "unlock", TRUNK = "trunk", DOWN = "down", UP = "up", HOLD = "hold", STILL = "still",
            SHOW = "show", END = "end", CODES = "codes", MAP = "map";
    static final List<String> NAMES = Arrays.asList(LOCK, UNLOCK, TRUNK, DOWN, UP, HOLD, STILL, SHOW, END, CODES, MAP);

    /** the answers: it went out, it is done or the car answered, no answer, why not */
    static final String SENT = "sent", YES = "yes", SILENT = "silent", NO = "no";

    /** the car has to stand for so long before the phone may open anything; the engine may run, as on the radio's own page */
    static final long STANDS_MS = 10000L;
    /** while the windows move the phone says HOLD again and again; they stop when nothing was heard from it for so long */
    static final long BEAT_MS = 1000L;
    /** a request that was on its way for longer is not done any more: nobody waits for it now */
    static final long LATE_MS = 2000L;
    /** so long the other way with the windows waits for the first to be let go */
    private static final long TURN_MS = 2000L;
    /** a show that was started from the phone goes on for so long without it */
    static final long SHOW_ALONE_MS = 10000L;
    /** and one that waits for the launcher's screen is not wanted any more after this */
    private static final long SHOW_WAITS_MS = 7000L;
    private static final long LOOK_MS = 500L, WATCH_MS = 50L, SAY_MS = 2000L, CODES_MS = 10000L;

    static final String WAIT = "Only after standing still for 10 seconds", DEMO = "Demo data is on: nothing goes to the car.",
            LATE = "It took too long to get to the radio", NOBODY = "No computer in the car answered. Turn the key on and try again",
            BUSY = "The radio is busy with something else", NO_SCREEN = "The launcher is not open on the radio",
            JOB = "The radio is in the middle of a job. Try again when it's done.", BEHIND = "Another app is open on the radio. Press Home there first.";

    private static final Handler h = new Handler(Looper.getMainLooper());
    /** The connection to a phone app that knows these messages, 0 = none. Any thread. */
    private static volatile int live;
    /** what the link's thread and the main thread share is only touched while holding this */
    private static final Object SHARED = new Object();
    /** the requests of this connection with their answers: one that comes twice is answered twice and done once */
    private static final LinkedHashMap<Integer, JSONObject> seen = few();
    /** those whose windows were stopped already: two quick taps can be over before the main thread has seen the first */
    private static final LinkedHashMap<Integer, JSONObject> stopped = few();
    /** the windows that move for the phone: what is held in the car, for which request, of which connection */
    private static Held.Op windows;
    private static int windowsFor = -1, windowsOf;
    /** the request that was heard last to go on */
    private static int beatOf = -1;
    private static long beatAt;

    // the main thread's own
    private static long codesSaid;
    private static final ArrayList<Integer> codesFor = new ArrayList<Integer>();
    /** what the phone has going on: the request, of which connection, what it is, and what CarDo does for it */
    private static int doing = -1, doingOf, what = -1;
    private static Held.Op mine;
    private static boolean out;
    private static boolean showOurs;
    private static Wait waiting;
    /** the address that was opened last, by its number */
    private static long placeOpen;

    private static LinkedHashMap<Integer, JSONObject> few() {
        return new LinkedHashMap<Integer, JSONObject>() {
            @Override
            protected boolean removeEldestEntry(java.util.Map.Entry<Integer, JSONObject> e) {
                return size() > 64;
            }
        };
    }

    // ---------- the link ----------

    static int live() {
        return live;
    }

    /** The link's own thread: a phone app that knows about the car has connected. */
    static void linked(final int number) {
        synchronized (SHARED) {
            live = number;
            seen.clear();
            stopped.clear();
            beatOf = -1;
            // it was asked for on the connection of before
            Sender.letGo(windows, "the phone is gone");
        }
        h.post(new Runnable() {
            @Override
            public void run() {
                over(number);
                codesSaid = 0;
                codesFor.clear();
                h.removeCallbacks(alone);
                look.run();
            }
        });
    }

    /** The link's own thread: this connection is gone, and maybe there is a new one already. What it moved stops right here. */
    static void gone(final int number) {
        synchronized (SHARED) {
            if (live == number) live = 0;
            if (windowsOf == number) Sender.letGo(windows, "the phone is gone");
        }
        h.post(new Runnable() {
            @Override
            public void run() {
                over(live);
                if (live != 0) return;
                h.removeCallbacks(look);
                codesFor.clear();
                h.removeCallbacks(alone);
                if (showOurs) h.postDelayed(alone, SHOW_ALONE_MS);
            }
        });
    }

    /** What another connection than this one has begun, and what still waits for it. */
    private static void over(int number) {
        if (doing >= 0 && doingOf != number && CarDo.moves(what)) CarDo.stop("the phone is gone");
        if (waiting != null && waiting.number != number) waiting = null;
    }

    /** The key is off: what still waits does not begin. */
    static void keyOff() {
        if (waiting != null) waiting.stop("The key is off");
    }

    private static final Runnable alone = new Runnable() {
        @Override
        public void run() {
            if (showOurs && live == 0 && host != null && host.showing() >= 0) host.showEnd("the phone is gone");
            showOurs = false;
        }
    };

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (live == 0) return;
            tell();
            h.postDelayed(this, LOOK_MS);
        }
    };

    /** Something has changed that the phone should know at once: the key is off. */
    static void soon() {
        look.run();
    }

    // ---------- the thread that writes ----------

    /** Everything for the phone goes through here, so it arrives in order, and the radio's screen waits for none of it. */
    private static final ExecutorService writer = Executors.newSingleThreadExecutor();

    /** The car's state as it was at one moment. Only the newest is worth sending. */
    private static final class State {
        final JSONObject j;
        final long at;
        final int number;

        State(JSONObject j, long at, int number) {
            this.j = j;
            this.at = at;
            this.number = number;
        }
    }

    private static final AtomicReference<State> due = new AtomicReference<State>();
    // the writer's own
    private static String said = "";
    private static long saidAt;
    private static int saidTo;

    private static final Runnable sayState = new Runnable() {
        @Override
        public void run() {
            State s = due.getAndSet(null);
            if (s == null) return;
            String text = s.j.toString();
            if (s.number == saidTo && text.equals(said) && s.at - saidAt < SAY_MS) return;
            try {
                // the radio's own clock: the phone sends it back with what it asks for, so the radio sees what comes too late
                if (!line.send(s.j.put("at", s.at), s.number)) return;
            } catch (JSONException e) {
                Journal.warn("phone: the car's state: " + e);
                return;
            }
            said = text;
            saidAt = s.at;
            saidTo = s.number;
        }
    };

    private static void tell() {
        final int number = live;
        final long now = SystemClock.elapsedRealtime();
        try {
            if (due.getAndSet(new State(state(), now, number)) == null) writer.execute(sayState);
        } catch (JSONException e) {
            Journal.warn("phone: the car's state: " + e);
        }
        if (Codes.reading || Codes.readAt == 0 || Codes.readAt == codesSaid) return;
        codesSaid = Codes.readAt;
        final ArrayList<Integer> ids = new ArrayList<Integer>(codesFor);
        codesFor.clear();
        if (Codes.found.isEmpty()) {
            // that is not "no codes": the phone keeps the list it has
            for (int id : ids) answer(number, id, CODES, NO, NOBODY);
            return;
        }
        final Read r = new Read(now);
        writer.execute(new Runnable() {
            @Override
            public void run() {
                boolean sent = false;
                try {
                    sent = line.send(r.json(), number);
                } catch (JSONException e) {
                    Journal.warn("phone: the codes: " + e);
                }
                final boolean there = sent;
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        if (number != live) return;
                        // done is what has gone out; otherwise the next look tries again
                        if (there) for (int id : ids) answer(number, id, CODES, YES, "");
                        else {
                            codesSaid = 0;
                            codesFor.addAll(ids);
                        }
                    }
                });
            }
        });
    }

    /** What the car's computers have answered, taken at one moment; the words to it are looked up by the thread that writes. */
    private static final class Read {
        final ArrayList<String[]> codes = new ArrayList<String[]>();
        final java.util.Set<String> there;
        final JSONArray silent = new JSONArray();
        final long ago;
        final int from;

        Read(long now) {
            ago = now - Codes.readAt;
            from = Codes.found.size();
            // in the order of the radio's own page: the engine first
            there = new java.util.HashSet<String>(Codes.found.keySet());
            for (String m : CodeSort.order(there)) for (String c : Codes.found.get(m)) codes.add(new String[]{c, m, Codes.current(m, c) ? "now" : ""});
            for (String[] m : Codes.MODULES) if (!Codes.found.containsKey(m[0]) || Tech2.half(m[0])) silent.put(m[1]);
        }

        JSONObject json() throws JSONException {
            // what is non-critical comes last, and in the lines of the radio's own page
            Map<String, List<Tech2.Trouble>> all = new LinkedHashMap<String, List<Tech2.Trouble>>();
            for (String[] c : codes) {
                if (!all.containsKey(c[1])) all.put(c[1], new ArrayList<Tech2.Trouble>());
                all.get(c[1]).add(new Tech2.Trouble(c[0], !c[2].isEmpty()));
            }
            Map<String, CodeSort.Line> quiet = new LinkedHashMap<String, CodeSort.Line>();
            for (CodeSort.Line x : CodeSort.groups(all, true, there).quiet) for (String[] c : x.all) quiet.put(c[0] + c[1], x);
            List<String[]> list = new ArrayList<String[]>();
            for (String[] c : codes) if (!quiet.containsKey(c[1] + c[0])) list.add(c);
            for (String k : quiet.keySet()) for (String[] c : codes) if (k.equals(c[1] + c[0])) list.add(c);
            JSONArray l = new JSONArray();
            for (String[] c : list) {
                JSONObject o = new JSONObject().put("c", c[0]).put("m", Codes.name(c[1])).put("now", !c[2].isEmpty());
                // the line it stands in, and why nobody has to do anything about it
                CodeSort.Line x = quiet.get(c[1] + c[0]);
                if (x != null) o.put("g", TroubleWords.title(x)).put("q", TroubleWords.plain(x, !there.contains(Tech2.RADIO)));
                // the same words as on the radio's own page, or none: GM's name, the part, and what it means
                CodeBook.Entry e = CodeBook.of(c[0], c[1]);
                if (e != null) {
                    o.put("d", e.name);
                    if (!e.part.isEmpty()) o.put("p", e.part);
                    String means = CodeBook.means(e);
                    if (!means.isEmpty()) o.put("x", means);
                }
                l.put(o);
            }
            // silent: who has not answered. Nobody knows anything about those, so no list is a clean bill for them
            return new JSONObject().put("t", "codes").put("ago", ago).put("from", from).put("list", l).put("silent", silent);
        }
    }

    // ---------- what the phone gets to see ----------

    /** Everything in one message, so nothing of an older one can be left. What the radio does not know is not in it. */
    static JSONObject state() throws JSONException {
        JSONObject j = new JSONObject().put("t", "car");
        if (host != null && host.ready()) j.put("up", true);
        if (CarLink.parked) j.put("off", true);
        boolean demo = Car.demoNow();
        // made-up numbers stay on the radio
        if (!demo && CarLink.talking()) {
            Car.tick(0f);
            j.put("car", true).put("open", Car.open).put("named", CarLink.named());
            number(j, "fuel", Car.fuelPct);
            number(j, "range", Car.rangeMi);
            number(j, "volts", Car.batteryV);
            number(j, "oil", Car.oilLife);
            JSONArray amber = new JSONArray();
            if (Warn.on("FUEL LEVEL LOW")) amber.put("fuel");
            if (Warn.on("BATTERY NOT CHARGING") || Warn.on("BATTERY VOLTAGE LOW") || Warn.on("BATTERY LOW") || Warn.on("BATTERY VOLTAGE HIGH") || Car.level(Car.BATTERY, Car.batteryV) > 0) amber.put("volts");
            if (amber.length() > 0) j.put("amber", amber);
            if (Car.moving()) j.put("how", "driving");
            else if (CarLink.engineRuns()) j.put("how", "engine");
            else if (CarLink.engineOff()) {
                j.put("how", "parked");
                if (CarLink.headlampsOn()) j.put("lamps", true);
            }
        }
        if (Units.metric) j.put("metric", true);
        // once it has been read from the settings: before that it would be black for a moment
        if (CarLook.home != null) j.put("color", CarLook.color == 0 ? "black" : CarLook.KEY[CarLook.color]);
        JSONObject no = new JSONObject();
        String lock = not(LOCK), doors = not(TRUNK), windows = not(DOWN), show = not(SHOW), map = not(MAP);
        if (lock != null) no.put(LOCK, lock);
        if (doors != null) no.put("doors", doors);
        if (windows != null) no.put("windows", windows);
        if (show != null) no.put(SHOW, show);
        // an address that waits on the phone goes on waiting until this is over
        if (map != null) no.put(MAP, map);
        if (no.length() > 0) j.put("no", no);
        long on = host == null ? -1 : host.showing();
        if (on >= 0) j.put(SHOW, on / 1000);
        else if (host != null && !host.showOver().isEmpty()) j.put("over", host.showOver());
        return j;
    }

    private static void number(JSONObject j, String name, float v) throws JSONException {
        if (!Float.isNaN(v) && !Float.isInfinite(v)) j.put(name, Math.round(v * 10) / 10.0);
    }

    // ---------- may it be now ----------

    /** Why this can't be done now, in words, or null. */
    static String not(String name) {
        if (name.equals(END) || name.equals(STILL) || name.equals(HOLD)) return null;
        if (host == null) return NO_SCREEN;
        if (Car.demoNow()) return DEMO;
        // it reads and switches step by step, and nothing gets in between: an answer to the phone would be taken for one to the job
        if (Job.busy() && !name.equals(MAP)) return JOB;
        if (name.equals(SHOW)) return host.urgent() != null ? host.urgent() : host.front(false) != null ? host.front(false) : host.showNot();
        if (name.equals(CODES)) return Sender.sendNot();
        if (name.equals(MAP)) return host.urgent() != null ? host.urgent() : host.front(true);
        String no = CarDo.not();
        if (no == null) no = host.urgent();
        if (no != null || name.equals(LOCK)) return no;
        if (CarLink.stands() < STANDS_MS) return WAIT;
        return null;
    }

    // ---------- requests ----------

    /**
     * The link's own thread. What keeps the windows moving, and Stop, are looked at right here, whatever the radio's screen is
     * doing. A field of another kind than it has to be is no field.
     */
    static void came(final JSONObject j, final int number) {
        if (number != live) return;
        Object n = j.opt("what"), i = j.opt("id"), t = j.opt("at");
        final int id = i instanceof Integer ? (Integer) i : -1;
        final String name = n instanceof String ? (String) n : "";
        final Long at = t instanceof Integer || t instanceof Long ? (Long) ((Number) t).longValue() : null;
        if (id < 0) return;
        JSONObject before = null;
        synchronized (SHARED) {
            boolean moves = windowsFor == id && windowsOf == number;
            if (name.equals(HOLD)) {
                long now = SystemClock.elapsedRealtime();
                // one that was on its way for so long says nothing about this moment; a phone may leave the time out
                if (j.has("at") && (at == null || Math.abs(now - at) > BEAT_MS)) return;
                beatOf = id;
                beatAt = now;
                if (moves) Sender.heldAlive(windows);
                return;
            }
            if (name.equals(STILL)) {
                stopped.put(id, null);
                if (moves) Sender.letGo(windows, "");
                return;
            }
            boolean twice = seen.containsKey(id);
            if (twice) before = seen.get(id);
            else seen.put(id, null);
            if (twice && before == null) return;
        }
        if (before != null) {
            send(before, number);
            return;
        }
        h.post(new Runnable() {
            @Override
            public void run() {
                // the connection broke meanwhile: nobody is there who could stop it
                if (number == live) asked(j, name, id, at, number);
                else Journal.note("phone: gone before " + name + " could be done");
            }
        });
    }

    private static void asked(JSONObject j, String name, int id, Long at, int number) {
        if (!NAMES.contains(name)) {
            Journal.warn("phone: asked for something that is not on the list");
            answer(number, id, "", NO, "The radio does not know this");
            return;
        }
        String no = not(name);
        // an address may wait, and Stop is never too late
        if (no == null && !name.equals(MAP) && !name.equals(END) && (at == null || Math.abs(SystemClock.elapsedRealtime() - at) > LATE_MS)) no = LATE;
        if (no != null) {
            Journal.note("phone: asked for " + name + ", not done: " + no);
            answer(number, id, name, NO, no);
            return;
        }
        Journal.note("phone: asked for " + name);
        if (name.equals(END)) {
            // also one that has not begun yet
            if (waiting != null) waiting.stop("Stopped before it began");
            if (host != null && host.showing() >= 0) host.showEnd("");
            showOurs = false;
            answer(number, id, name, YES, "");
            soon();
        } else if (name.equals(SHOW)) showStart(number, id);
        else if (name.equals(MAP)) {
            // the number of the address: it comes again when the phone has not heard that it is open already
            Object p = j.opt("place");
            long place = p instanceof Integer || p instanceof Long ? ((Number) p).longValue() : 0;
            no = place != 0 && place == placeOpen ? null : host.map(clean(j.optString("name")), clean(j.optString("addr")), j.optString("link"));
            if (no == null) placeOpen = place;
            answer(number, id, name, no == null ? YES : NO, no == null ? "" : no);
        } else if (name.equals(CODES)) codesRead(number, id);
        else begin(number, id, name, SystemClock.elapsedRealtime());
    }

    /** A light show that the phone wants, and that waits for the launcher to come to the front. */
    private static final class Wait implements Done {
        final int number, id;
        private final Host of = host;
        private final long since = SystemClock.elapsedRealtime();

        Wait(int number, int id) {
            this.number = number;
            this.id = id;
        }

        @Override
        public boolean wanted() {
            return waiting == this && number == live && of == host && SystemClock.elapsedRealtime() - since < SHOW_WAITS_MS;
        }

        void stop(String why) {
            waiting = null;
            answer(number, id, SHOW, NO, why);
        }

        @Override
        public void on(String no) {
            boolean ours = wanted();
            if (waiting == this) waiting = null;
            if (!ours) {
                // it was stopped in this very moment
                if (no == null) of.showEnd("");
                return;
            }
            showOurs = no == null;
            answer(number, id, SHOW, no == null ? YES : NO, no == null ? "" : no);
            soon();
        }
    }

    private static void showStart(int number, int id) {
        if (host.showing() >= 0) {
            answer(number, id, SHOW, YES, "");
            return;
        }
        if (waiting != null && waiting.wanted()) {
            answer(number, id, SHOW, NO, BUSY);
            return;
        }
        waiting = new Wait(number, id);
        answer(number, id, SHOW, SENT, "");
        host.showStart(waiting);
    }

    private static void codesRead(int number, int id) {
        long now = SystemClock.elapsedRealtime();
        boolean fresh = Codes.readAt != 0 && now - Codes.readAt < CODES_MS;
        if (!Codes.reading && !fresh && !Codes.readAll()) {
            answer(number, id, CODES, NO, "The car can't be asked now");
            return;
        }
        // it goes out with the next look, or when every module has had its time
        codesFor.add(id);
        codesSaid = 0;
        answer(number, id, CODES, SENT, "");
    }

    /** The locks, the trunk and the windows: CarDo does it and says how it went. */
    private static void begin(final int number, final int id, final String name, final long since) {
        // the last one may be over without anybody having looked
        if (doing >= 0) watch.run();
        int w = name.equals(LOCK) ? CarDo.LOCK : name.equals(UNLOCK) ? CarDo.UNLOCK : name.equals(TRUNK) ? CarDo.TRUNK
                : name.equals(DOWN) ? CarDo.WINDOWS_DOWN : CarDo.WINDOWS_UP;
        boolean halted, busy = false;
        long heard;
        // in one piece: a Stop from the link's thread comes before all of this or after it
        synchronized (SHARED) {
            if (number != live) return;
            halted = stopped.containsKey(id);
            heard = beatOf == id ? Math.max(beatAt, since) : since;
            if (!halted) {
                busy = CarDo.now() >= 0;
                if (!busy) CarDo.start(w, CarDo.moves(w) ? BEAT_MS : 0);
                if (!busy && CarDo.now() == w && CarDo.moves(w)) {
                    windows = CarDo.op();
                    windowsFor = id;
                    windowsOf = number;
                }
            }
        }
        if (halted) {
            answer(number, id, name, YES, "");
            return;
        }
        if (busy) {
            long now = SystemClock.elapsedRealtime();
            // from "All down" straight to "All up": the windows are still being stopped
            if (doing >= 0 && CarDo.moves(what) && (name.equals(DOWN) || name.equals(UP)) && now - since < TURN_MS && now - heard < BEAT_MS) {
                h.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (number != live) return;
                        String no = not(name);
                        if (no != null) answer(number, id, name, NO, no);
                        else begin(number, id, name, since);
                    }
                }, WATCH_MS);
            } else answer(number, id, name, NO, BUSY);
            return;
        }
        if (CarDo.now() < 0) {
            answer(number, id, name, NO, CarDo.said);
            return;
        }
        doing = id;
        doingOf = number;
        what = w;
        mine = CarDo.op();
        out = false;
        h.removeCallbacks(watch);
        h.postDelayed(watch, WATCH_MS);
    }

    private static final Runnable watch = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (doing < 0) return;
            String name = name(what);
            if (!out && Sender.heldOut(mine)) {
                out = true;
                answer(doingOf, doing, name, SENT, "");
            }
            boolean ours = CarDo.op() == mine;
            if (ours && CarDo.now() == what) {
                // what was true at the start has to stay true: somebody may start the engine
                String no = CarDo.moves(what) ? not(name) : null;
                if (no != null) CarDo.stop("it is not parked any more");
            }
            if (ours && CarDo.now() == what) {
                h.postDelayed(this, WATCH_MS);
                return;
            }
            int id = doing, went = ours ? CarDo.went : CarDo.SILENT;
            doing = -1;
            synchronized (SHARED) {
                windows = null;
                windowsFor = -1;
            }
            answer(doingOf, id, name, went == CarDo.ANSWERED ? YES : went == CarDo.SILENT ? SILENT : NO, ours ? CarDo.said : "");
        }
    };

    private static String name(int w) {
        return w == CarDo.LOCK ? LOCK : w == CarDo.UNLOCK ? UNLOCK : w == CarDo.TRUNK ? TRUNK : w == CarDo.WINDOWS_DOWN ? DOWN : UP;
    }

    private static void answer(int number, int id, String name, String how, String why) {
        try {
            JSONObject j = new JSONObject().put("t", "did").put("id", id).put("what", name).put("how", how);
            if (!why.isEmpty()) j.put("why", why);
            synchronized (SHARED) {
                if (number == live) seen.put(id, j);
            }
            send(j, number);
        } catch (JSONException e) {
            Journal.warn("phone: the answer: " + e);
        }
    }

    private static void send(final JSONObject j, final int number) {
        writer.execute(new Runnable() {
            @Override
            public void run() {
                line.send(j, number);
            }
        });
    }

    /** One line of plain text, not a page of it: it ends up in another app. */
    static String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) b.append(Character.isISOControl(c) ? ' ' : c);
        String t = b.toString().replaceAll("\\s+", " ").trim();
        return t.length() > 200 ? t.substring(0, 200) : t;
    }
}
