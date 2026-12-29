package ctsv.dash;

import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Does the music go on when the driver goes home? Android closes apps in the background when it saves battery or runs out of
 * memory, and a radio's maker may close them too. Here is which player still needs Android's permission to go on, what became of the
 * music in the two minutes after going home, and whether the driver has to be told. What touches the radio is in MusicGuard. No Android in
 * here but the settings' own interface.
 */
final class MusicStays {
    private MusicStays() {
    }

    /** the setting: one line for each player, and one for "Don't show this again" */
    static final String KEY = "musicStays";

    // ---------- the permission ----------

    static boolean isName(String pkg) {
        return pkg != null && pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+") && pkg.length() < 120;
    }

    private static List<Object> all(SharedPreferences sp) {
        Object v = sp.getAll().get(KEY);
        return Lines.read(v instanceof String ? (String) v : "");
    }

    private static JSONObject of(List<Object> l, String pkg) {
        for (Object o : l) if (o instanceof JSONObject && pkg.equals(((JSONObject) o).opt("pkg"))) return (JSONObject) o;
        return null;
    }

    private static void put(SharedPreferences sp, String pkg, String name, Object v) {
        List<Object> l = all(sp);
        JSONObject o = of(l, pkg);
        if (o == null) {
            o = new JSONObject();
            Lines.put(o, "pkg", pkg);
            l.add(o);
        }
        Lines.put(o, name, v);
        sp.edit().putString(KEY, Lines.write(l)).apply();
    }

    /**
     * Which players have to get the permission now. there: the ones on the radio, each with when it was installed. free: those Android lets
     * run anyway. Each one gets it once; what the driver takes away again stays away. The radio's own update, or installing the app
     * again, wipes it: then it is given again.
     */
    static List<String> need(SharedPreferences sp, Map<String, Long> there, Set<String> free, String radio) {
        List<String> out = new ArrayList<String>();
        List<Object> l = all(sp);
        for (String p : there.keySet()) {
            JSONObject o = of(l, p);
            if (isName(p) && !free.contains(p) && !(o != null && mark(radio, there.get(p)).equals(o.opt("given")))) out.add(p);
        }
        return out;
    }

    private static String mark(String radio, Long installed) {
        return radio + "|" + installed;
    }

    static void given(SharedPreferences sp, Collection<String> pkgs, Map<String, Long> there, String radio) {
        for (String p : pkgs) if (there.containsKey(p)) put(sp, p, "given", mark(radio, there.get(p)));
    }

    /** The same line for each of them, and then how many of them Android names in its list. The names were looked at before. */
    static String script(List<String> pkgs) {
        StringBuilder names = new StringBuilder();
        for (String p : pkgs) if (isName(p)) names.append(names.length() == 0 ? "" : " ").append(p);
        return "for p in " + names + "; do\ndumpsys deviceidle whitelist +$p >/dev/null 2>&1\ncmd appops set $p RUN_IN_BACKGROUND allow >/dev/null 2>&1\ncmd appops set $p RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1\ndone\n"
                + "N=0; W=$(dumpsys deviceidle whitelist)\nfor p in " + names + "; do case \"$W\" in *,$p,*) N=$((N+1));; esac; done\necho \"kept $N\" > $STATE";
    }

    // ---------- after going home ----------

    /** What can be seen of the player. CANT_TELL: Android has not given the launcher the right to see players. */
    static final int PLAYS = 0, SILENT = 1, GONE = 2, CANT_TELL = 3;
    /** What became of it. ENDED: the sound is over, and nobody can say more. */
    static final int GOES_ON = 0, PAUSED = 1, CLOSED = 2, ENDED = 3;

    /**
     * Measured on Android 9 on 12/25/2026: a player without the right to go on, or without a service in front, is ended 59 to 65 seconds
     * after going home, whichever home screen it is, Android's own too. Others are closed right away. So it is watched for almost two
     * minutes, closely in the first ten seconds.
     */
    static final long LOOK_MS = 500L, LATER_MS = 3000L;
    private static final long CLOSELY_MS = 10000L, LONGEST_MS = 110000L, IDLE_FROM_MS = 55000L, IDLE_TO_MS = 75000L;
    /** one app hands over to itself now and then, and two seconds without a sound can be the gap between two songs */
    private static final long GONE_MS = 1000L, QUIET_MS = 2500L;

    /** What was free when home came up, before the launcher has loaded anything: afterwards what Android has closed is free again. In MB, by Android's own count. */
    static final class Memory {
        final long free, total, under;
        final boolean low, young;

        /** under: when less than that is free Android closes apps. low: Android says that it is so. young: the launcher had just been started, because Android had closed it too. */
        Memory(long free, long total, long under, boolean low, boolean young) {
            this.free = free;
            this.total = total;
            this.under = under;
            this.low = low;
            this.young = young;
        }

        /** So little that Android closes players. Measured on 12/25/2026 on a virtual Android 9 with 992 MB: players were ended with 104, 152 and 166 MB free. */
        boolean little() {
            return low || free <= Math.max(under, Math.min(170, total * 17 / 100));
        }
    }

    /** One time of going home with music on. */
    static final class Trip {
        /** the player, or the app he came from when the player can't be seen; "" = not known */
        final String pkg;
        private final long begun;
        private final Memory memory;
        private long gone = -1, silent = -1, still = -1, over = -1;

        Trip(String pkg, long now, Memory memory) {
            this.pkg = pkg;
            this.memory = memory;
            begun = now;
        }

        long age(long now) {
            return now - begun;
        }

        /** When to look the next time. */
        long pause(long now) {
            return now - begun < CLOSELY_MS ? LOOK_MS : LATER_MS;
        }

        /** What became of it, or -1 while that is not sure yet. sound: something is heard from the radio at all. */
        int look(int player, boolean sound, long now) {
            // as long as something is heard nobody has closed it: some take their player away and play on
            gone = player != GONE || sound ? -1 : gone < 0 ? now : gone;
            silent = player != SILENT ? -1 : silent < 0 ? now : silent;
            still = player != CANT_TELL || sound ? -1 : still < 0 ? now : still;
            if (gone >= 0 && now - gone >= GONE_MS) return over(CLOSED, gone);
            if (still >= 0 && now - still >= QUIET_MS) return over(ENDED, still);
            if (silent >= 0 && now - silent >= QUIET_MS) return over(PAUSED, silent);
            return now - begun >= LONGEST_MS ? GOES_ON : -1;
        }

        private int over(int how, long since) {
            over = since - begun;
            return how;
        }

        /**
         * Where only the sound is known: when it stops at once, or after the minute Android gives, then it was Android. At any other time he
         * may have paused it himself, or it was the last song.
         */
        private boolean byAndroid() {
            return over >= 0 && (over <= CLOSELY_MS || over >= IDLE_FROM_MS && over <= IDLE_TO_MS);
        }

        /** What Android had for a reason. The memory is gone right when home comes up; to save battery it takes its time, or closes at once too. */
        private int reason(Boolean free) {
            boolean little = memory.little();
            if (little && over >= 0 && over <= CLOSELY_MS) return MEMORY;
            return Boolean.TRUE.equals(free) ? NONE : little ? BOTH : BATTERY;
        }
    }

    /**
     * Somebody talks: a call, or an assistant that listens. Then the music is quiet because of that, whatever becomes of it. mode: Android's
     * own, 0 = nobody is on the phone, 1 = it rings, 2 and 3 = a call. usages: what is heard now, by Android's numbers.
     */
    static boolean talks(int mode, int[] usages) {
        if (mode > 0) return true;
        // a call, its tones, the ring, an assistant
        for (int u : usages) if (u == 2 || u == 3 || u == 6 || u == 16) return true;
        return false;
    }

    private static final java.util.regex.Pattern EVENT = java.util.regex.Pattern.compile("am_(kill|proc_died|low_memory|crash|anr)\\b\\s*:?\\s*\\[?(.*?)\\]?$"),
            WHY = java.util.regex.Pattern.compile("(empty|cached) #\\d+|empty for \\d+s|too many cached|remove task|stop|kill background|excessive (cpu|wake)|start timeout|error during init|crash|bg anr|user request after error|permissions revoked|Input dispatching timed out|executing service|Broadcast of Intent"),
            KIND = java.util.regex.Pattern.compile("(java|javax|android|dalvik|libcore)\\.[\\w.$]+|Native crash");

    /**
     * What Android wrote down about the end of an app, for the log: what it was, its numbers, and why when it is one of Android's own
     * reasons. The rest of such a line belongs to the app: with a crash it is what the app was just doing, and with whom.
     */
    static String event(String line) {
        java.util.regex.Matcher m = EVENT.matcher(line.trim());
        if (!m.find()) return "nothing";
        StringBuilder b = new StringBuilder("am_").append(m.group(1));
        String[] all = m.group(2).split(",");
        for (int i = 0; i < all.length && i < 8; i++) {
            String s = all[i].trim();
            java.util.regex.Matcher why = WHY.matcher(s);
            if (s.matches("-?\\d{1,7}")) b.append(' ').append(s);
            else if (i >= 4 && why.lookingAt()) b.append(", ").append(why.group());
            else if (i == 4 && KIND.matcher(s).matches()) b.append(", ").append(s);
            else if (i >= 4) break;
        }
        return b.toString();
    }

    /** The last few, in words for a report. */
    private static final ArrayDeque<String> seen = new ArrayDeque<String>();
    private static final int MOST_SEEN = 6;

    static final String[] WORDS = {"went on", "was paused", "was closed", "ended"};

    /** free: Android lets it run in the background; null = could not be asked. now -1: it was over before he went home. after: the MB that are free now. */
    static String note(Trip t, int became, long now, Boolean free, long after, String notification) {
        Memory m = t.memory;
        String s = (t.pkg.isEmpty() ? "a player" : t.pkg) + " " + WORDS[became] + (now < 0 ? " while another app was in front" : " after going home, " + String.format(java.util.Locale.US, "%.1f", (now - t.begun) / 1000.0) + " s") + ", battery saving "
                + (free == null ? "not known" : free ? "off for it" : "on for it") + ", memory " + m.free + " MB free of " + m.total + (now < 0 ? " at home" : " before") + " (low under " + m.under + "), " + after + " after"
                + (m.low ? ", Android said it was low" : "") + (m.young ? ", the launcher had just been started again" : "")
                + (notification.isEmpty() ? "" : ", its notification went away: " + notification);
        synchronized (seen) {
            seen.add(s);
            while (seen.size() > MOST_SEEN) seen.remove();
        }
        return s;
    }

    static List<String> seen() {
        synchronized (seen) {
            return new ArrayList<String>(seen);
        }
    }

    /** They end when they are left, and that is how they are meant to be. */
    private static final Set<String> FILMS = new TreeSet<String>(java.util.Arrays.asList("com.google.android.youtube", "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "com.hulu.plus",
            "com.disney.disneyplus", "com.plexapp.android", "org.videolan.vlc", "tv.twitch.android.app", "com.hbo.hbonow", "com.wbd.stream", "com.peacocktv.peacockandroid", "com.zhiliaoapp.musically"));

    static boolean isFilm(String pkg) {
        return FILMS.contains(pkg);
    }

    /**
     * Is this an app whose music should have gone on? of: what stands in the list of music apps. seen: Android has shown its player, so it
     * played; without that right it is only the app he came from, and that may be the map that was just talking. film: it says itself that
     * it is for video. The radio's own apps are none of ours.
     */
    static boolean shouldPlay(String pkg, String of, boolean seen, boolean film, boolean system) {
        if (system || !isName(pkg)) return false;
        return players(of, new ArrayList<String>()).contains(pkg) || seen && !film && !FILMS.contains(pkg);
    }

    /** Why Android may have closed it. */
    static final int NONE = -1, BATTERY = 0, MEMORY = 1, BOTH = 2;

    /**
     * Has the driver to be told? Once for each app. One that is allowed to go on already is not closed to save battery, but it is when the
     * memory is gone. It is owed until the card was on the glass, also over the next start: he may turn the key off before that.
     */
    static boolean tell(SharedPreferences sp, Trip t, int became, Boolean free) {
        int why = t.reason(free);
        if (became != CLOSED && became != ENDED || became == ENDED && !t.byAndroid() || t.pkg.isEmpty() || why == NONE) return false;
        List<Object> l = all(sp);
        if (isQuiet(l)) return false;
        JSONObject o = of(l, t.pkg);
        if (o != null && (o.optBoolean("told") || o.optBoolean("owed"))) return false;
        put(sp, t.pkg, "owed", Boolean.TRUE);
        put(sp, t.pkg, "why", why == BATTERY ? null : why);
        put(sp, t.pkg, "known", null);
        return true;
    }

    /** What the card has to be about. */
    static int why(SharedPreferences sp, String pkg) {
        JSONObject o = of(all(sp), pkg);
        int w = o == null ? BATTERY : o.optInt("why", BATTERY);
        return w == MEMORY || w == BOTH ? w : BATTERY;
    }

    /** Android has written down that it was out of memory when this one ended. */
    static void known(SharedPreferences sp, String pkg) {
        put(sp, pkg, "known", Boolean.TRUE);
    }

    /** The words of the card. Without Android's own word nobody knows who has closed it. */
    static String words(SharedPreferences sp, String pkg, String name) {
        int why = why(sp, pkg);
        String all = "\"All apps\". Then tap " + name + " and choose \"Don't optimize\".";
        if (why == MEMORY) return (of(all(sp), pkg).optBoolean("known") ? "Your radio ran out of memory, so Android closed " + name : "Your radio was almost out of memory, so Android may have closed " + name)
                + ". Close apps you don't need, like the map, or turn off the ones that start by themselves.";
        if (why == BOTH) return "Your radio was almost out of memory. Android may have closed " + name + " because of that, or to save battery.\n\nClose apps you don't need, like the map. For the battery, tap the button. Tap \"Not optimized\" at the top and pick "
                + all;
        return "The launcher did not close it. Android may do that to save battery or memory, at once or about a minute later.\n\nTap the button. Tap \"Not optimized\" at the top and pick " + all;
    }

    /**
     * For the helper: the last thing Android wrote down about this player since then, and in front of it "low" when after its end Android
     * was out of memory: it says so when nothing is left that it could close first. One that has crashed did not end because of that.
     * since: by the radio's clock, "12-25 19:19:40.000". An end from before that is another one.
     */
    static String ask(String pkg, String since) {
        return "logcat -d -b events -t '" + since + "' | grep -E 'am_kill|am_proc_died|am_low_memory|am_crash|am_anr' | {\nR=; L=; C=\nwhile read -r x; do case \"$x\" in\n"
                + "*am_crash*" + pkg + "*) R=\"am_${x#*am_}\"; L=; C=1;;\n*" + pkg + "*) R=\"am_${x#*am_}\"; L=;;\n*am_low_memory*) [ -n \"$R\" ] && [ -z \"$C\" ] && L=\"low \";;\nesac; done\n"
                + "echo \"why $L${R:-nothing}\" > $STATE\n}";
    }

    static boolean outOfMemory(String state) {
        return state != null && state.startsWith("why low ");
    }

    private static boolean isQuiet(List<Object> l) {
        for (Object o : l) if (o instanceof JSONObject && ((JSONObject) o).optBoolean("quiet")) return true;
        return false;
    }

    /** Those he has not been told about yet. */
    static List<String> owed(SharedPreferences sp) {
        List<String> out = new ArrayList<String>();
        List<Object> l = all(sp);
        if (!isQuiet(l)) for (Object o : l) if (o instanceof JSONObject && ((JSONObject) o).optBoolean("owed") && isName(Lines.text((JSONObject) o, "pkg", 120))) out.add(Lines.text((JSONObject) o, "pkg", 120));
        return out;
    }

    /** The card for it is on the glass, or there is no need for it any more. */
    static void told(SharedPreferences sp, String pkg) {
        put(sp, pkg, "owed", null);
        put(sp, pkg, "told", Boolean.TRUE);
    }

    /** "Don't show this again": for no app. */
    static void quiet(SharedPreferences sp) {
        put(sp, "", "quiet", Boolean.TRUE);
    }

    /** Android's numbers for why a notification went away, those that say something about an app that is gone. */
    static String away(int reason) {
        switch (reason) {
            case 4: return "an error in the app (4)";
            case 5: return "the app was changed (5)";
            case 6: return "the app was stopped by somebody (6)";
            case 7: return "the app was blocked (7)";
            case 8: case 9: return "the app took it away or ended (" + reason + ")";
            case 15: return "the profile was switched off (15)";
            default: return "reason " + reason;
        }
    }

    /** The players the launcher knows, and whatever else is seen playing. */
    static Set<String> players(String config, Collection<String> also) {
        Set<String> s = new TreeSet<String>();
        for (String p : config.trim().split("\\s+")) if (isName(p)) s.add(p);
        for (String p : also) if (isName(p)) s.add(p);
        return s;
    }
}
