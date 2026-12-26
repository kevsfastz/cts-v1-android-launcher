package ctsv.notify;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The radio as the phone knows it: whether it is there, what it said about the car, and what it was asked for.
 *
 * The phone never sends a message for the car. It asks for one of a few things by name, and the radio decides (PhoneCar in the
 * launcher). What the car said last stays here with its time, also when the car is off. Main thread only, except heard().
 */
final class Radio {
    private Radio() {
    }

    /** What needs Android: Body does it. The tests have one of their own. */
    interface Phone {
        /** the time of day */
        long clock();

        /** null takes it away */
        void keep(String name, String text);

        String kept(String name);

        /** the processor stays awake for so long and no longer: only while the car may be left at any moment */
        void awake(long ms);

        /** overdue() is called after so long, also when the phone sleeps then or the app does not run any more; 0 takes it back */
        void wake(long ms);

        /** asks the phone where it is; the answer comes to spot() or noSpot() with this number */
        void whereAmI(int stay);

        void tellOpen(String title, String text);

        void untellOpen();

        void tellShow(boolean on);

        /** what became of "Stop" in the notification when it did not get to the radio, or null: it did, or it is not needed any more */
        void tellStop(String text);

        /** the place is not known any more, so nothing may lead there */
        void untellPlace();

        /** a pairing code is saved */
        boolean paired();

        boolean send(JSONObject j);

        /** the radio is gone and has not said so */
        void hangUp();
    }

    interface Answer {
        void on(String how, String why);
    }

    static final String LOCK = "lock", UNLOCK = "unlock", TRUNK = "trunk", DOWN = "down", UP = "up", HOLD = "hold", STILL = "still",
            SHOW = "show", END = "end", CODES = "codes", MAP = "map";
    /** it went out, it is done or the car answered, the car said nothing, why not; and the radio itself said nothing */
    static final String SENT = "sent", YES = "yes", SILENT = "silent", NO = "no", NOTHING = "nothing";

    /** connected means: heard from within so long */
    static final long HERE_MS = 5000L;
    /** what was left open is told after this */
    static final long LEFT_MS = 60000L;
    static final long ANSWER_MS = 3000L;
    /** while the windows move the radio hears from here this often; after a second without it they stop */
    static final long BEAT_MS = 250L;
    private static final long LOOK_MS = 1000L, GONE_MS = 20000L, DONE_MS = 12000L;
    /** what was left open is still worth saying after so long: when it was seen stands with it */
    private static final long STALE_MS = 3600000L;
    /** an address that waits for the radio is dropped after this */
    static final long PLACE_MS = 24 * 3600000L;
    /** "Stop" in the notification waits so long for a radio that is not there */
    static final long STOP_MS = 30000L;
    /** codes count as of now for so long */
    private static final long CODES_MS = 60000L;
    /** a place that is older says where the phone was before; one that is less exact is said to be near; and one from before the car stood is of the road */
    private static final long SPOT_OLD_MS = 120000L, ROLL_MS = 10000L;
    private static final float SPOT_GOOD_M = 50f, SPOT_MOST_M = 300f;
    private static final int PLACE_TRIES = 3;
    static final String BLACK = "black";

    private static final Handler h = new Handler(Looper.getMainLooper());
    private static Phone phone;
    private static final ArrayList<Runnable> screens = new ArrayList<Runnable>();

    /** a radio is connected; one that also tells about the car; and that one was heard from just now, with the key on */
    private static boolean joined, knowsCar, here;
    /** the number of the connection: what one of before still says is not listened to */
    private static final AtomicInteger links = new AtomicInteger();
    /** anything was heard, and a message about the car: only that one says what is so now */
    private static long heardAt, carAt;
    /** how far the radio's own clock is ahead of this phone's: from the message that was the quickest on its way */
    private static long ahead = Long.MIN_VALUE;
    /** the message of right now, and the last one of the car, kept */
    private static Seen now = new Seen(), last = new Seen();
    /** the color of the car, by the radio's name for it: kept, so it is right with the car switched off too */
    private static String color = BLACK;
    private static JSONObject no = new JSONObject();
    private static boolean fresh;
    /** the car has talked with its key on, and nobody has got out since, as far as is known */
    private static boolean drive;
    private static long droveAt;
    /** when to say what was left open, and what that was when the car was left. A door that opens later is somebody getting out */
    private static long due;
    private static int leftOpen;
    private static CodeList codes;
    /** the connection they came over, and when they were read, on the clock nobody can change */
    private static int codesOf = -1;
    private static long codesAt;
    private static Place place;
    private static int placeTries;
    private static boolean placeGoes;
    /** when the light show began, on this phone's clock, or -1 */
    private static long showAt = -1;
    private static String showOver = "";

    static double lat = Double.NaN, lng = Double.NaN;
    /** looked up only when the owner looks: Body.street() */
    static String street = "";
    /** not exact enough to say that it is there, and when it was taken */
    static boolean near;
    static long spotAt;
    /** the number of the last time the car was left: a place that comes in later is of another one */
    private static int stay;

    // ---------- start ----------

    static void start(Phone p) {
        if (phone != null) return;
        phone = p;
        joined = knowsCar = here = fresh = placeGoes = drive = stopGoes = false;
        now = new Seen();
        no = new JSONObject();
        showAt = codesOf = -1;
        showOver = "";
        stopUntil = droveAt = 0;
        Seen s = load("seen");
        last = s == null ? new Seen() : s;
        color = isColor(p.kept("color")) ? p.kept("color") : BLACK;
        codes = p.kept("codes") == null ? null : CodeList.load(p.kept("codes"));
        place = p.kept("place") == null ? null : Place.load(p.kept("place"));
        loadSpot();
        // the phone was started again, or the app was, before it could say what was left open
        String[] kept = p.kept("due") == null ? new String[0] : p.kept("due").split(" ");
        long was = kept.length == 2 ? number(kept[0]) : 0, wait = was - p.clock();
        due = 0;
        if (was > 0 && wait > -STALE_MS && wait <= LEFT_MS) {
            due = was;
            leftOpen = (int) number(kept[1]);
            soon(Math.max(0, wait));
        } else if (kept.length > 0) p.keep("due", null);
    }

    /** For the tests. */
    static void forget() {
        for (Runnable r : new Runnable[]{look, after, beat, stopLate}) h.removeCallbacks(r);
        phone = null;
        links.incrementAndGet();
        asked.clear();
        screens.clear();
    }

    /**
     * Another code was saved: another car, or this phone has another owner. The next radio gets nothing that was meant for the
     * last one, and nobody sees where that car stands or what was wrong with it.
     */
    static void forgetCar() {
        if (phone == null) return;
        links.incrementAndGet();
        joined = knowsCar = here = drive = fresh = false;
        h.removeCallbacks(look);
        cut();
        notDue();
        phone.untellOpen();
        stopped();
        last = new Seen();
        showOver = "";
        codes = null;
        codesOf = -1;
        color = BLACK;
        place = null;
        stay++;
        forgetSpot();
        for (String s : new String[]{"seen", "codes", "color", "place", "known"}) phone.keep(s, null);
        changed();
    }

    private static Seen load(String name) {
        try {
            String s = phone.kept(name);
            return s == null ? null : Seen.of(new JSONObject(s));
        } catch (JSONException e) {
            return null;
        }
    }

    private static long number(String s) {
        try {
            return s == null ? 0 : Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static void watch(Runnable screen) {
        if (!screens.contains(screen)) screens.add(screen);
        // the phone may have slept since the last word of the radio
        if (joined && knowsCar) look.run();
    }

    static void unwatch(Runnable screen) {
        screens.remove(screen);
    }

    private static void changed() {
        for (Runnable r : new ArrayList<Runnable>(screens)) r.run();
    }

    // ---------- the link ----------

    /** Any thread: a message of the radio, if it is one for here. link: what joined() gave out for its connection. */
    static boolean heard(final JSONObject j, final int link) {
        final String t = j.optString("t");
        if (!t.equals("car") && !t.equals("codes") && !t.equals("did")) return false;
        final long at = SystemClock.elapsedRealtime();
        h.post(new Runnable() {
            @Override
            public void run() {
                if (phone == null || !joined || link != links.get()) return;
                heardAt = at;
                if (t.equals("car")) car(j, at);
                else if (t.equals("codes")) codes(j, at);
                else did(j);
            }
        });
        return true;
    }

    /** Any thread: a radio has connected, maybe in place of one that has not said goodbye. car: it is one that tells about the car. Its number. */
    static int joined(final boolean car) {
        final int link = links.incrementAndGet();
        h.post(new Runnable() {
            @Override
            public void run() {
                if (phone == null || link != links.get()) return;
                // what the last connection said and had going on is over: the car has to say again how it is
                here = false;
                cut();
                now = new Seen();
                no = new JSONObject();
                showOver = "";
                joined = fresh = true;
                ahead = Long.MIN_VALUE;
                knowsCar = car;
                heardAt = carAt = SystemClock.elapsedRealtime();
                if (!known()) phone.keep("known", "1");
                h.removeCallbacks(look);
                if (car) h.postDelayed(look, LOOK_MS);
                changed();
            }
        });
        return link;
    }

    /** Any thread: this connection has ended. One that another has taken the place of already changes nothing. */
    static void left(final int link) {
        h.post(new Runnable() {
            @Override
            public void run() {
                if (phone == null || !joined || link != links.get()) return;
                joined = false;
                h.removeCallbacks(look);
                away(false);
                changed();
            }
        });
    }

    /** The one there is now. */
    static int link() {
        return links.get();
    }

    /** Looks once a second whether the radio still talks about the car: Wi-Fi does not say when the other side is gone. */
    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (!joined || !knowsCar) return;
            long t = SystemClock.elapsedRealtime();
            if (here && t - carAt >= HERE_MS) {
                away(false);
                changed();
            }
            if (t - heardAt >= GONE_MS) {
                phone.hangUp();
                return;
            }
            late();
            h.postDelayed(this, LOOK_MS);
        }
    };

    private static void car(JSONObject j, long at) {
        Seen s = Seen.of(j);
        carAt = at;
        ahead = Math.max(ahead, j.optLong("at") - at);
        no = j.optJSONObject("no") == null ? new JSONObject() : j.optJSONObject("no");
        if (!s.off && !here) arrive();
        if (s.car) {
            if (!s.off) drive = true;
            if (s.how.equals(Seen.DRIVING)) droveAt = at;
            // with the engine off the radio may be gone at any moment without a word, and that has to be noticed. On the road the phone may sleep
            if (here && s.how.equals(Seen.PARKED)) phone.awake(2 * HERE_MS);
            Seen keep = Seen.of(j);
            keep.at = phone.clock();
            // a new drive begins with nothing: what it does not say must not look as if it were from now
            if (!fresh) keep.fill(last);
            fresh = false;
            boolean news = keep.open != last.open || keep.named != last.named || keep.off != last.off || keep.at - savedAt >= SAVE_MS || keep.at < savedAt;
            last = keep;
            if (news) save();
            if (keep.how.equals(Seen.DRIVING) && !Double.isNaN(lat)) forgetSpot();
        }
        now = s;
        // a radio that does not say it changes nothing
        String c = j.optString("color");
        if (isColor(c) && !c.equals(color)) phone.keep("color", color = c);
        boolean was = showAt >= 0;
        showAt = here && j.has(SHOW) ? at - j.optLong(SHOW) * 1000L : -1;
        showOver = j.optString("over");
        if (was != showAt >= 0) phone.tellShow(showAt >= 0);
        if (s.off) away(true);
        if (here && s.up) sendPlace();
        if (here && stopUntil != 0) stopAgain();
        changed();
    }

    /** It becomes part of a file's name. */
    private static boolean isColor(String s) {
        return s != null && s.matches("[a-z]{1,16}");
    }

    /** its values are written down now and then, and when the drive is over */
    private static final long SAVE_MS = 30000L;
    private static long savedAt;

    private static void save() {
        savedAt = last.at;
        phone.keep("seen", last.save());
    }

    private static void arrive() {
        here = true;
        fresh = true;
        placeTries = 0;
        // a place that is still being looked for is the one of a car that nobody has left
        stay++;
        notDue();
        phone.untellOpen();
    }

    /** What this connection had going on is over: the windows, the light show, and every request without its answer. */
    private static void cut() {
        if (showAt >= 0) phone.tellShow(false);
        showAt = -1;
        for (Asked a : new ArrayList<Asked>(asked)) end(a, NOTHING, "Not connected");
        h.removeCallbacks(beat);
        moving = -1;
    }

    /**
     * The key is off, or the radio is not heard any more. Only with the key off, or when the engine was off already, somebody has
     * parked: with the engine running it may be Wi-Fi alone that is gone, at a traffic light.
     */
    private static void away(boolean off) {
        if (here) {
            here = false;
            cut();
            if (!fresh && last.at > 0) save();
        }
        if (!drive || !off && !last.how.equals(Seen.PARKED)) return;
        drive = false;
        phone.whereAmI(++stay);
        leftOpen = last.open;
        if (leftOpen == 0) return;
        due = phone.clock() + LEFT_MS;
        phone.keep("due", due + " " + leftOpen);
        soon(LEFT_MS);
    }

    /** By the phone's alarm: it wakes the phone, and it comes when Android has stopped the app meanwhile. The other one is for a phone that is awake. */
    private static void soon(long ms) {
        h.removeCallbacks(after);
        h.postDelayed(after, ms);
        phone.wake(Math.max(1, ms));
    }

    private static void notDue() {
        h.removeCallbacks(after);
        if (due == 0) return;
        due = 0;
        phone.keep("due", null);
        phone.wake(0);
    }

    private static final Runnable after = new Runnable() {
        @Override
        public void run() {
            if (phone == null || here || due == 0) return;
            notDue();
            String what = Words.open(leftOpen & last.open);
            if (what.isEmpty()) return;
            phone.tellOpen(what, "Seen at " + Words.clock(last.at) + (last.off ? ", when the car switched off." : ", when the radio was last connected."));
        }
    };

    /** The phone's alarm. */
    static void overdue() {
        // Android lets several alarms go together, so it can be early too
        if (phone != null && due != 0 && phone.clock() >= due - 5000) after.run();
    }

    // ---------- where it is parked ----------

    /** The phone's own place at the end of the drive, how exact it is, and how long ago it was taken. Kept on this phone only. */
    static void spot(int of, double la, double ln, float meters, long ageMs) {
        if (phone == null || of != stay || here) return;
        // the old place would be the one of another day, and one from the road is several streets away
        if (ageMs > SPOT_OLD_MS || !(meters <= SPOT_MOST_M) || droveAt != 0 && SystemClock.elapsedRealtime() - ageMs < droveAt - ROLL_MS) {
            noSpot(of);
            return;
        }
        lat = la;
        lng = ln;
        street = "";
        near = meters > SPOT_GOOD_M;
        spotAt = phone.clock() - ageMs;
        keepSpot();
        changed();
    }

    static void noSpot(int of) {
        if (phone == null || of != stay || here) return;
        forgetSpot();
        changed();
    }

    /** What the phone's address lookup says about this place. */
    static void street(double la, double ln, String name) {
        if (phone == null || la != lat || ln != lng) return;
        street = name;
        keepSpot();
        changed();
    }

    private static void keepSpot() {
        try {
            phone.keep("spot", new JSONObject().put("lat", lat).put("lng", lng).put("street", street).put("near", near).put("at", spotAt).toString());
        } catch (JSONException e) {
            Log.w(Server.TAG, "spot: " + e.getClass().getSimpleName());
        }
    }

    static void forgetSpot() {
        boolean was = !Double.isNaN(lat);
        lat = lng = Double.NaN;
        street = "";
        near = false;
        spotAt = 0;
        phone.keep("spot", null);
        if (was) phone.untellPlace();
    }

    private static void loadSpot() {
        lat = lng = Double.NaN;
        street = "";
        near = false;
        spotAt = 0;
        String s = phone.kept("spot");
        if (s == null) return;
        try {
            JSONObject j = new JSONObject(s);
            lat = j.optDouble("lat");
            lng = j.optDouble("lng");
            street = j.optString("street");
            near = j.optBoolean("near");
            spotAt = j.optLong("at");
        } catch (JSONException e) {
            forgetSpot();
        }
    }

    // ---------- for the screens ----------

    static boolean here() {
        return here;
    }

    /** Connected to a radio that does not tell about the car yet. */
    static boolean old() {
        return joined && !knowsCar;
    }

    static boolean joined() {
        return joined;
    }

    /** It has been connected to a radio before, with the code that is saved now. */
    static boolean known() {
        return phone != null && phone.kept("known") != null;
    }

    /** A code is saved: also by the version of before, which did not write down that it was connected. */
    static boolean paired() {
        return phone != null && (known() || phone.paired());
    }

    static Seen now() {
        return now;
    }

    static Seen last() {
        return last;
    }

    /** The key is on and the car talks: what now() has is from this moment. */
    static boolean live() {
        return here && now.car;
    }

    /** Why the radio would not do this now, in words, or null. Names: lock, doors, windows, show. */
    static String not(String name) {
        if (!here) return "Not connected";
        if (!no.has(name)) return null;
        // a no without a reason is still a no
        String why = Words.bare(no.optString(name));
        return why.isEmpty() ? "Not possible now" : why;
    }

    static String color() {
        return color;
    }

    static CodeList codes() {
        return codes;
    }

    /** For so many seconds the light show runs, or -1. */
    static long showing() {
        return showAt < 0 ? -1 : Math.max(0, SystemClock.elapsedRealtime() - showAt) / 1000L;
    }

    static String showOver() {
        return showOver;
    }

    private static void codes(JSONObject j, long at) {
        long ago = Math.max(0, j.optLong("ago"));
        codes = CodeList.of(j, phone.clock() - ago);
        codesAt = at - ago;
        codesOf = links.get();
        phone.keep("codes", codes.save());
        changed();
    }

    /** For so many ms the codes have been as they are, or -1: they are not of this drive, whatever the phone's clock says. */
    static long codesAge() {
        return codes == null || codesOf != links.get() ? -1 : Math.max(0, SystemClock.elapsedRealtime() - codesAt);
    }

    /** What the list says is so now: the car talks, and it was read a moment ago. */
    static boolean codesNow() {
        return live() && codesAge() >= 0 && codesAge() < CODES_MS;
    }

    // ---------- asking ----------

    private static final class Asked {
        int id;
        String what;
        Answer answer;
        long until;
    }

    private static final ArrayList<Asked> asked = new ArrayList<Asked>();
    private static int ids;

    /** Asks the radio for one of the names. The answer comes as SENT first, and then how it went. Returns its number. */
    static int ask(String what, JSONObject with, Answer answer) {
        final Asked a = new Asked();
        a.id = ++ids;
        a.what = what;
        a.answer = answer;
        long t = SystemClock.elapsedRealtime();
        a.until = t + ANSWER_MS;
        if (!here) {
            if (answer != null) answer.on(NOTHING, "Not connected");
            return a.id;
        }
        asked.add(a);
        try {
            JSONObject j = with == null ? new JSONObject() : with;
            // the radio's own clock, so it can tell what was on its way for too long
            j.put("t", "do").put("id", a.id).put("what", what).put("at", ahead == Long.MIN_VALUE ? 0 : t + ahead);
            if (!phone.send(j)) end(a, NOTHING, "Not connected");
        } catch (JSONException e) {
            end(a, NOTHING, "Not connected");
        }
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                late();
            }
        }, ANSWER_MS);
        return a.id;
    }

    private static void did(JSONObject j) {
        int id = j.optInt("id", -1);
        String how = j.optString("how");
        for (Asked a : new ArrayList<Asked>(asked)) {
            if (a.id != id) continue;
            if (how.equals(SENT)) {
                a.until = SystemClock.elapsedRealtime() + DONE_MS;
                if (a.answer != null) a.answer.on(SENT, "");
            } else end(a, how.equals(YES) || how.equals(SILENT) ? how : NO, Words.bare(j.optString("why")));
        }
        changed();
    }

    private static void late() {
        long t = SystemClock.elapsedRealtime();
        for (Asked a : new ArrayList<Asked>(asked)) if (t >= a.until) end(a, NOTHING, "No answer from the radio");
    }

    private static void end(Asked a, String how, String why) {
        if (!asked.remove(a)) return;
        if (a.id == moving) halt();
        if (a.answer != null) a.answer.on(how, why);
    }

    // ---------- the windows: one tap all the way, and Stop ----------

    private static int moving = -1;

    static void windows(boolean up, Answer answer) {
        halt();
        int id = ask(up ? UP : DOWN, null, answer);
        // it did not even get out: nothing moves, and nothing has to be kept going
        for (Asked a : asked) if (a.id == id) moving = id;
        if (moving < 0) return;
        h.removeCallbacks(beat);
        h.postDelayed(beat, BEAT_MS);
    }

    /** Stop, or the page is not in front any more. */
    static void halt() {
        int id = moving;
        moving = -1;
        h.removeCallbacks(beat);
        if (id >= 0) tellWindows(STILL, id);
    }

    static boolean moves() {
        return moving >= 0;
    }

    private static final Runnable beat = new Runnable() {
        @Override
        public void run() {
            if (moving < 0) return;
            tellWindows(HOLD, moving);
            h.postDelayed(this, BEAT_MS);
        }
    };

    private static void tellWindows(String what, int id) {
        try {
            JSONObject j = new JSONObject().put("t", "do").put("what", what).put("id", id);
            // the radio's clock: one that was on its way for too long does not keep them going. Stop is never too late
            if (what.equals(HOLD) && ahead != Long.MIN_VALUE) j.put("at", SystemClock.elapsedRealtime() + ahead);
            phone.send(j);
        } catch (JSONException e) {
            Log.w(Server.TAG, what + ": " + e);
        }
    }

    // ---------- the light show's Stop, in the notification ----------

    /** until when a Stop waits for the radio, or 0 */
    private static long stopUntil;
    private static boolean stopGoes;

    /** It can be tapped before the radio is back, or when the app was only just started for it: then it goes out as soon as it can. */
    static void stopShow() {
        if (phone == null) return;
        stopUntil = SystemClock.elapsedRealtime() + STOP_MS;
        h.removeCallbacks(stopLate);
        h.postDelayed(stopLate, STOP_MS);
        if (here) stopAgain();
        else phone.tellStop("Not connected to the radio. It is stopped as soon as the radio is back.");
    }

    private static void stopAgain() {
        if (stopGoes) return;
        stopGoes = true;
        ask(END, null, new Answer() {
            @Override
            public void on(String how, String why) {
                if (how.equals(SENT)) return;
                stopGoes = false;
                if (how.equals(YES)) stopped();
                else if (stopUntil != 0) phone.tellStop("The radio did not answer yet. It is asked again.");
            }
        });
    }

    private static void stopped() {
        h.removeCallbacks(stopLate);
        if (stopUntil == 0) return;
        stopUntil = 0;
        phone.tellStop(null);
    }

    private static final Runnable stopLate = new Runnable() {
        @Override
        public void run() {
            if (phone == null || stopUntil == 0) return;
            stopUntil = 0;
            phone.tellStop("The radio did not answer. Stop it on the radio's screen.");
        }
    };

    // ---------- a place for the radio's map ----------

    /** What waits for the next time the car is on, or null. There is only one, and not for longer than a day. */
    static Place place() {
        if (place != null && Math.abs(phone.clock() - place.at) > PLACE_MS) {
            place = null;
            phone.keep("place", null);
        }
        return place;
    }

    static void hold(Place p) {
        place = p;
        placeTries = 0;
        if (p != null) p.at = phone.clock();
        phone.keep("place", p == null ? null : p.save());
        if (here && now.up) sendPlace();
        changed();
    }

    /** The same place with its address, which took a moment. Once it has gone out, or was taken back, that is too late. */
    static void better(Place p) {
        if (place() == null || place.id != p.id || placeGoes) return;
        p.at = place.at;
        place = p;
        phone.keep("place", p.save());
        changed();
    }

    static int send(Place p, Answer answer) {
        try {
            return ask(MAP, p.json(), answer);
        } catch (JSONException e) {
            answer.on(NO, "This place can't be sent");
            return -1;
        }
    }

    private static void sendPlace() {
        // the radio says so while it is in the middle of something: that costs none of the tries
        if (place() == null || placeGoes || placeTries >= PLACE_TRIES || no.has(MAP)) return;
        final Place p = place;
        placeGoes = true;
        placeTries++;
        send(p, new Answer() {
            @Override
            public void on(String how, String why) {
                if (how.equals(SENT)) return;
                placeGoes = false;
                // another one may have taken its place meanwhile
                if (how.equals(YES) && place != null && place.id == p.id) hold(null);
            }
        });
    }
}
