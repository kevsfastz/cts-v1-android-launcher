package ctsv.dash;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every setting the launcher has or ever had, in one place: its name, what it has to be, and whether it belongs into the copy on
 * the radio's storage. People put a lot of work into them, so nothing of it may get lost, with no update and on no way back.
 *
 * The rules:
 * - a name stays what it is for ever. It never becomes another kind of value and never means something else; what has to be
 *   different gets a new name, and steps() fills the new one from the old one;
 * - the old one stays there and is kept up to date where it can be: after "Go back a version" the older launcher reads it;
 * - a step looks at what is there, not at the version number: after going back and forth that one says nothing about who wrote last;
 * - what this version doesn't know was written by a newer one. It is never deleted, goes into the copy, and comes back with it;
 * - an entry that is damaged costs only itself;
 * - a new setting that belongs to this one radio and may never leave it has a name with "_" in front: an older version, which
 *   doesn't know it, keeps it out of the copy by that.
 *
 * test.py looks whether every name in the source is in here. No Android in here, so the tests can play it.
 */
final class AllSettings {
    private AllSettings() {
    }

    /** 1 = up to 2.1.0, 2 = 2.2.0. Those two never wrote it down. */
    static final int VERSION = 3;
    static final String AT = "settingsVersion", LATER = "settingsLater";
    /** letters in one text; the ones with a list of things in them may be longer */
    static final int LONGEST = 20000, LONGEST_LIST = 400000;

    static final class One {
        final String name;
        /** b yes or no, i whole number, l large whole number, f number, t text */
        final char kind;
        /** false: it belongs to this one radio, or it is what the car or the radio said last */
        final boolean copy;
        final int longest;
        /** the first version of the settings that knew it */
        final int since;

        One(String name, char kind, boolean copy, int longest, int since) {
            this.name = name;
            this.kind = kind;
            this.copy = copy;
            this.longest = longest;
            this.since = since;
        }
    }

    private static final LinkedHashMap<String, One> ALL = new LinkedHashMap<String, One>();

    /** while the list below is read */
    private static int since = 1;

    private static void add(char kind, boolean copy, int longest, String names) {
        for (String n : names.trim().split(" +")) if (n.length() > 0) ALL.put(n, new One(n, kind, copy, longest, since));
    }

    static {
        // ---------- what the driver has set: it goes into the copy ----------
        // up to 2.1.0
        add('b', true, 0, "audioAwake boxPower metric notifyFavOnly notifyFollowSilent notifyHideDriving notifySound phoneNotify sending tripFed updateBeta s_auto s_chimes zlink");
        add('i', true, 0, "carYear bg driver nightPct notifySecsIx s_balance s_fade s_field s_nav s_preset s_volume "
                + "s_tone00 s_tone01 s_tone02 s_tone10 s_tone11 s_tone12 s_tone20 s_tone21 s_tone22");
        add('l', true, 0, "notifyMuteUntil");
        add('f', true, 0, "bestG fuelUsed tripA tripB c2_avgMph c2_fuelPct c2_mpgAvg");
        add('t', true, LONGEST, "carColor carLine hidden name1 name2 notifyApps notifyBlock notifyOff theme theme1 theme2 updateSkip muteApps");
        // 2.2.0
        since = 2;
        add('b', true, 0, "appsMine startSweep");
        add('i', true, 0, "startTraction stayOnMin mapApp myGaugesCount");
        add('t', true, LONGEST, "appsOrder myGauges");
        // since version 3 of the settings
        since = 3;
        add('b', true, 0, "shiftWarm");
        add('i', true, 0, "shiftRpm shiftColor fanSpeed fanMinutes weatherAlerts radarZoom");
        add('i', true, 0, "shiftStyle troubleLook warmOil warmCoolant warmTrans");
        add('t', true, LONGEST, "gaugePagesOld limits musicApp carplayApp phoneApp radioApp wideband tech2Watch");
        add('t', true, LONGEST_LIST, "gaugePages tireSensors carBefore service");

        // ---------- what belongs to this radio, and what is only remembered: it stays here ----------
        add('b', false, 0, "_phoneScreenOnce _phoneStepsQuiet boxSeen demo displayOff headlampsOn homeGuard rightsGiven setupDone setupStarted wakeshow startTractionAsk s_chimesDue");
        add('i', false, 0, "bootSeen wakeBoot startHad carYearSeen settingsVersion oilLifeLast _weatherHint");
        add('l', false, 0, "updateLater updateLooked wakeE wakeSlept wakeU brakeCodesAt startVoltsAt odometer");
        add('f', false, 0, "startVolts");
        add('t', false, LONGEST, "_translated");
        // the line to the phone, and whom the driver talks to, are nobody else's business
        add('t', false, LONGEST, "bgCache lastBoot leavingVersion previousVersion muteConvs pairCode pairKey phoneIp brakeCodes warnOn fluidsSaid weatherSeen musicStays feedbackOwed _newsSeen _replyName _setupOpen");
        add('t', false, LONGEST_LIST, LATER);
        // what the launcher has changed in this one car: whole blocks, only good for it
        add('t', false, LONGEST_LIST, "_carShelf");
        add('b', true, 0, Addon.get().switches());
    }

    static One find(String name) {
        return ALL.get(name);
    }

    static List<One> all() {
        return new ArrayList<One>(ALL.values());
    }

    static char kind(Object v) {
        return v instanceof Boolean ? 'b' : v instanceof Integer ? 'i' : v instanceof Long ? 'l' : v instanceof Float ? 'f' : v instanceof String ? 't' : '?';
    }

    // ---------- from an older version to this one ----------

    /**
     * What has to change in these settings before the launcher reads them; null = away with it. At every start: it is empty when
     * there is nothing to do.
     */
    static Map<String, Object> steps(Map<String, ?> have) {
        LinkedHashMap<String, Object> to = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, ?> e : have.entrySet()) {
            One o = find(e.getKey());
            // one of another kind would stop the launcher where it is read
            if (o != null && kind(e.getValue()) != o.kind) to.put(o.name, as(o.kind, e.getValue()));
        }
        known(have, to);
        try {
            GaugePages.fromOld(have, to);
        } catch (RuntimeException e) {
            Journal.warn("settings: gauge pages: " + e.getClass().getSimpleName());
        }
        Object at = to.containsKey(AT) ? to.get(AT) : have.get(AT);
        // never down: a newer version was here, and what it has written is still there
        if (!(at instanceof Integer) || (Integer) at < VERSION) to.put(AT, VERSION);
        return to;
    }

    /** What an older version has kept for a newer one: some of it may be known by now. */
    private static void known(Map<String, ?> have, Map<String, Object> to) {
        Object kept = to.containsKey(LATER) ? to.get(LATER) : have.get(LATER);
        if (!(kept instanceof String)) return;
        JSONObject l;
        try {
            l = Lines.object((String) kept);
        } catch (JSONException e) {
            to.put(LATER, null);
            return;
        } catch (RuntimeException e) {
            to.put(LATER, null);
            return;
        }
        boolean took = false;
        for (String name : names(l)) {
            One o = find(name);
            if (o == null) continue;
            Object v = o.copy ? open(o.kind, o.longest, l.optJSONObject(name)) : null;
            // what is set here since then counts
            if (v != null && !have.containsKey(name)) to.put(name, v);
            l.remove(name);
            took = true;
        }
        if (took) to.put(LATER, l.length() == 0 ? null : l.toString());
    }

    /** The same value as another kind, when nothing of it gets lost; otherwise null. */
    private static Object as(char kind, Object v) {
        if (!(v instanceof Number)) return null;
        double d = ((Number) v).doubleValue();
        if (Double.isNaN(d) || Double.isInfinite(d)) return null;
        if (kind == 'i') return d == (int) d ? (Object) (int) d : null;
        if (kind == 'l') return d == (long) d ? (Object) (long) d : null;
        return kind == 'f' ? (Object) (float) d : null;
    }

    // ---------- the copy ----------

    /**
     * The settings as a file. It is written the way 2.1.0 and 2.2.0 can read it too: name, kind, value. all: the launcher's own second
     * copy, which nobody else can read, has everything in it.
     */
    static String copy(Map<String, ?> have, String launcher, boolean all) throws JSONException {
        JSONObject settings = new JSONObject(), later = new JSONObject();
        for (Map.Entry<String, ?> e : have.entrySet()) {
            One o = find(e.getKey());
            JSONObject v = boxed(e.getValue());
            if (v == null) continue;
            if (o == null) {
                if (!e.getKey().startsWith("_") || all) later.put(e.getKey(), v);
            } else if ((o.copy || all) && kind(e.getValue()) == o.kind) settings.put(o.name, v);
        }
        Object kept = have.get(LATER);
        if (!all && kept instanceof String) {
            try {
                JSONObject l = Lines.object((String) kept);
                for (String name : names(l)) if (!later.has(name) && find(name) == null && !name.startsWith("_") && l.optJSONObject(name) != null) later.put(name, l.optJSONObject(name));
            } catch (JSONException e) {
                Journal.warn("settings: what was kept for a newer version can't be read");
            }
        }
        JSONObject o = new JSONObject().put("launcher", launcher).put("version", VERSION).put("settings", settings);
        if (later.length() > 0) o.put("later", later);
        return o.toString();
    }

    /**
     * What this file brings, or null when it is no copy of the settings. It comes from a place where any app can write: only what is
     * in the list above and belongs into a copy comes in, each as what it has to be. What nobody knows here is put aside for the
     * version that does. all: it is the launcher's own second copy.
     */
    static Map<String, Object> back(String text, Map<String, ?> have, boolean all) {
        JSONObject root, settings;
        try {
            root = Lines.object(text);
            settings = root.optJSONObject("settings");
        } catch (JSONException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
        if (settings == null) return null;
        LinkedHashMap<String, Object> to = new LinkedHashMap<String, Object>();
        JSONObject aside = new JSONObject();
        for (JSONObject part : new JSONObject[]{settings, root.optJSONObject("later")}) {
            if (part == null) continue;
            for (String name : names(part)) {
                JSONObject v = part.optJSONObject(name);
                One o = find(name);
                if (v == null || (o != null && !o.copy && !all)) continue;
                if (o == null) {
                    // one that is in use here (a newer version was here before) takes the other value at once: put aside it would never count
                    aside(aside, name, v, all || (have.containsKey(name) && !name.startsWith("_")), to);
                    continue;
                }
                Object x = open(o.kind, o.longest, v);
                if (x == null) continue;
                if (o.name.equals(Restored.START) && !all) {
                    to.put(Restored.ASK, Restored.asks((Integer) x));
                    x = Restored.start((Integer) x);
                }
                if (!all) x = joined(o.name, have.get(o.name), x);
                to.put(o.name, x);
            }
        }
        if (to.isEmpty() && aside.length() == 0) return null;
        if (aside.length() > 0) {
            Object kept = have.get(LATER);
            if (kept instanceof String) {
                try {
                    JSONObject l = Lines.object((String) kept);
                    for (String name : names(l)) if (!aside.has(name)) aside.put(name, l.opt(name));
                } catch (JSONException e) {
                    Journal.warn("settings: what was kept for a newer version can't be read");
                }
            }
            String s = aside.toString();
            if (s.length() <= LONGEST_LIST) to.put(LATER, s);
        }
        return to;
    }

    /**
     * The copy the owner sees, and the second one that only the versions from 3 on write. After "Go back a version" the older launcher
     * writes its own over the first one and leaves out what it doesn't know. That comes from the second one then, but only where
     * nothing is set here.
     */
    static Map<String, Object> back(String text, String second, Map<String, ?> have) {
        Map<String, Object> to = back(text, have, false);
        int wrote = wrote(text);
        // one of this version is whole by itself: whatever is wrong with the second one must not stop it
        Map<String, Object> more = to == null || second.isEmpty() || wrote >= VERSION ? null : back(second, have, false);
        if (more == null) return to;
        for (Map.Entry<String, Object> e : more.entrySet()) {
            One o = find(e.getKey());
            if (o == null || o.since <= wrote || to.containsKey(o.name) || !(o.copy || o.name.equals(LATER))) continue;
            if (!have.containsKey(o.name) || LISTS.contains(o.name)) to.put(o.name, e.getValue());
        }
        return to;
    }

    /** Which version of the settings this copy is from. The first two never wrote it down. */
    private static int wrote(String text) {
        try {
            JSONObject o = Lines.object(text);
            return o.optInt("version", o.optString("launcher").startsWith("2.2") ? 2 : 1);
        } catch (JSONException e) {
            return VERSION;
        }
    }

    private static void aside(JSONObject aside, String name, JSONObject v, boolean now, Map<String, Object> to) {
        if (!name.matches("[A-Za-z0-9_.-]{1,60}")) return;
        for (char k : "bilft".toCharArray()) {
            Object x = v.length() == 1 ? open(k, LONGEST_LIST, v) : null;
            if (x == null) continue;
            // the launcher's own second copy: it was a setting of its own, and is one again
            if (now) to.put(name, x);
            else if (!name.startsWith("_")) Lines.put(aside, name, v);
            return;
        }
    }

    /** Lists the owner has gone on writing since the copy was made: what is in one of the two is in there afterwards. */
    private static final List<String> LISTS = java.util.Arrays.asList(ServiceLog.KEY, Setups.BEFORE, Setups.TIRES);

    /** What is here and what is in the file don't fit into one setting together: then nothing comes back, and he is told why. */
    static final class TooLong extends RuntimeException {
    }

    static String notTooLong(String joined) {
        if (joined.length() > LONGEST_LIST) throw new TooLong();
        return joined;
    }

    private static Object joined(String name, Object here, Object file) {
        String h = here instanceof String ? (String) here : "";
        if (name.equals(ServiceLog.KEY)) return ServiceLog.join(h, (String) file);
        return name.equals(Setups.BEFORE) || name.equals(Setups.TIRES) ? Setups.join(h, (String) file) : file;
    }

    private static JSONObject boxed(Object v) throws JSONException {
        char k = kind(v);
        if (k == '?') return null;
        if (k == 'f') {
            float f = (Float) v;
            // JSON has no word for it, and nobody has set it
            return Float.isNaN(f) || Float.isInfinite(f) ? null : new JSONObject().put("f", (double) f);
        }
        return new JSONObject().put(String.valueOf(k), v);
    }

    /** The value out of {"i":5}, or null when it is not what it has to be. */
    private static Object open(char kind, int longest, JSONObject v) {
        Object x = v == null ? null : v.opt(String.valueOf(kind));
        if (x == null) return null;
        if (kind == 'b') return x instanceof Boolean ? x : null;
        if (kind == 't') return x instanceof String && ((String) x).length() <= longest ? x : null;
        return x instanceof Number ? as(kind, x) : null;
    }

    private static List<String> names(JSONObject o) {
        List<String> l = new ArrayList<String>();
        for (Iterator<String> i = o.keys(); i.hasNext(); ) l.add(i.next());
        return l;
    }

    /** The settings with these changes in them. */
    static Map<String, Object> with(Map<String, ?> have, Map<String, Object> changes) {
        HashMap<String, Object> m = new HashMap<String, Object>(have);
        for (Map.Entry<String, Object> e : changes.entrySet()) {
            if (e.getValue() == null) m.remove(e.getKey());
            else m.put(e.getKey(), e.getValue());
        }
        return m;
    }

    /** Writes the changes down. */
    static android.content.SharedPreferences.Editor into(android.content.SharedPreferences.Editor e, Map<String, Object> changes) {
        for (Map.Entry<String, Object> c : changes.entrySet()) {
            Object v = c.getValue();
            if (v instanceof Boolean) e.putBoolean(c.getKey(), (Boolean) v);
            else if (v instanceof Integer) e.putInt(c.getKey(), (Integer) v);
            else if (v instanceof Long) e.putLong(c.getKey(), (Long) v);
            else if (v instanceof Float) e.putFloat(c.getKey(), (Float) v);
            else if (v instanceof String) e.putString(c.getKey(), (String) v);
            else e.remove(c.getKey());
        }
        return e;
    }
}
