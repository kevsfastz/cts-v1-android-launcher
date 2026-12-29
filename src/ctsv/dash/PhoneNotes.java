package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.Locale;

/**
 * Today's messages and the rules for them: what pops up, what only goes to the list, what is muted. The list is forgotten at
 * midnight.
 */
final class PhoneNotes {
    private PhoneNotes() {
    }

    static final ArrayList<PhoneNote> list = new ArrayList<PhoneNote>();
    static final int MAX = 50;

    static Runnable onChange;
    private static Context app;

    static boolean muteKeyOff;

    static final int[] SECS = {5, 8, 10, 15, 20, 30};
    static final String[] SECS_TEXT = {"5 s", "8 s", "10 s", "15 s", "20 s", "30 s"};
    static final String[] QUICK = {"Driving, I'll call you later", "On my way", "Can't talk, driving", "Be there in 10", "OK"};

    interface Forget {
        void gone(PhoneNote n);
    }

    static Forget onForget;

    /** Android has just opened this app's storage: before that there was no list to read. */
    static void unlocked() {
        if (app != null && list.isEmpty()) load();
    }

    /** A new pairing code is for a new phone: nothing of the old one stays on the radio. */
    static void forgetAll() {
        list.clear();
        for (String d : new String[]{"icons", "snd"}) {
            File[] all = new File(app.getFilesDir(), d).listFiles();
            if (all != null) for (File f : all) f.delete();
        }
        p().edit().remove("notifyApps").remove("phoneIp").apply();
        changed();
    }

    static void init(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        if (PhoneLink.appCtx == null) PhoneLink.appCtx = app;
        load();
    }

    private static SharedPreferences p() {
        return Prefs.of(app);
    }

    static long holdMs() {
        return SECS[secsIndex()] * 1000L;
    }

    static int secsIndex() {
        return Math.max(0, Math.min(SECS.length - 1, p().getInt("notifySecsIx", 2)));
    }

    static void setSecsIndex(int i) {
        p().edit().putInt("notifySecsIx", i).apply();
    }

    static boolean sounds() {
        return p().getBoolean("notifySound", true);
    }

    static boolean followSilent() {
        return p().getBoolean("notifyFollowSilent", true);
    }

    static boolean hideDriving() {
        return p().getBoolean("notifyHideDriving", true);
    }

    /** The car moves and the driver wants no text then: the pop-up, the large card and the list all ask here. */
    static boolean hiddenNow() {
        return hideDriving() && Car.speedNow() >= 5f;
    }

    static boolean favOnly() {
        return p().getBoolean("notifyFavOnly", false);
    }

    static void setBool(String k, boolean v) {
        p().edit().putBoolean(k, v).apply();
    }

    static ArrayList<String> blockWords() {
        ArrayList<String> out = new ArrayList<String>();
        for (String w : p().getString("notifyBlock", "").split("\n")) if (w.trim().length() > 0) out.add(w.trim());
        return out;
    }

    static void setBlockWords(String lines) {
        p().edit().putString("notifyBlock", lines == null ? "" : lines.trim()).apply();
    }

    static long muteUntil() {
        return p().getLong("notifyMuteUntil", 0L);
    }

    static void muteFor(long ms) {
        muteEnd = android.os.SystemClock.elapsedRealtime() + ms;
        p().edit().putLong("notifyMuteUntil", Today.now() + ms).apply();
    }

    static boolean muteAllNow() {
        return muteKeyOff || muteLeft() > 0;
    }

    /** "1 hour" is the longest there is to pick */
    private static final long MUTE_MOST = 60 * 60000L;
    /** picked in this run, by the clock nobody sets; 0 = from before the start */
    private static long muteEnd;

    /** For how much longer nothing rings. After a start only the radio's date can say it: one that has gone back by years must not mute the phone for years. */
    private static long muteLeft() {
        if (muteEnd != 0) return Math.max(0L, muteEnd - android.os.SystemClock.elapsedRealtime());
        return Today.ahead(muteUntil(), MUTE_MOST) ? muteUntil() - Today.now() : 0L;
    }

    static JSONObject muted(String which) {
        try {
            return new JSONObject(p().getString(which, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static void mute(String which, String id, String name, boolean on) {
        JSONObject m = muted(which);
        try {
            if (on) m.put(id, name);
            else m.remove(id);
        } catch (Exception ignored) {
        }
        p().edit().putString(which, m.toString()).apply();
    }

    static void unmuteAll() {
        muteKeyOff = false;
        muteEnd = 0;
        p().edit().putLong("notifyMuteUntil", 0L).putString("muteApps", "{}").putString("muteConvs", "{}").apply();
    }

    static String muteText() {
        ArrayList<String> parts = new ArrayList<String>();
        if (muteKeyOff) parts.add("all until key off");
        else if (muteLeft() > 0)
            parts.add("all until " + new java.text.SimpleDateFormat("h:mm a", Locale.US).format(new java.util.Date(Today.now() + muteLeft())));
        int a = muted("muteApps").length(), cv = muted("muteConvs").length();
        if (a > 0) parts.add(a + (a == 1 ? " app" : " apps"));
        if (cv > 0) parts.add(cv + (cv == 1 ? " chat" : " chats"));
        if (parts.isEmpty()) return "Nothing";
        StringBuilder b = new StringBuilder();
        for (String s : parts) b.append(b.length() == 0 ? "" : ", ").append(s);
        return b.toString();
    }

    static final int DROP = 0, LIST = 1, POP = 2;

    static int decide(PhoneNote n, StringBuilder why) {
        if (NotifyCard.off(app, n.pkg)) {
            why.append("the app is off in Settings");
            return DROP;
        }
        if (n.dnd) {
            why.append("the phone's Do Not Disturb");
            return LIST;
        }
        if (muteAllNow()) {
            why.append("everything muted");
            return LIST;
        }
        if (muted("muteApps").has(n.pkg)) {
            why.append("the app is muted");
            return LIST;
        }
        if (muted("muteConvs").has(n.conv)) {
            why.append("the chat is muted");
            return LIST;
        }
        String all = (n.title + " " + n.text).toLowerCase(Locale.US);
        for (String w : blockWords()) {
            if (all.contains(w.toLowerCase(Locale.US))) {
                why.append("a blocked word");
                return LIST;
            }
        }
        if (favOnly() && n.message() && !n.fav) {
            why.append("not a favorite");
            return LIST;
        }
        return POP;
    }

    static boolean sound(PhoneNote n) {
        if (!sounds() || n.snd.isEmpty()) return false;
        if (followSilent() && n.quiet) return false;
        return !HeadUnit.reversing();
    }

    static void add(PhoneNote n) {
        dropOld();
        for (int i = 0; i < list.size(); i++) {
            PhoneNote o = list.get(i);
            if (o.key.equals(n.key) || (!n.conv.isEmpty() && o.conv.equals(n.conv))) {
                list.remove(i);
                break;
            }
        }
        list.add(0, n);
        while (list.size() > MAX) list.remove(list.size() - 1);
        changed();
    }

    static PhoneNote byKey(String key) {
        for (PhoneNote n : list) if (n.key.equals(key)) return n;
        return null;
    }

    static int unread() {
        int c = 0;
        for (PhoneNote n : list) if (n.unread) c++;
        return c;
    }

    static void read(PhoneNote n) {
        if (n == null || !n.unread) return;
        n.unread = false;
        changed();
    }

    static void removedOnPhone(String key) {
        PhoneNote n = byKey(key);
        if (n != null) {
            read(n);
            if (onForget != null) onForget.gone(n);
        }
    }

    static void clear(PhoneNote n) {
        if (!list.remove(n)) return;
        if (!n.madeUp) PhoneLink.send(new JSONObjectB().p("t", "dismiss").p("key", n.key).j);
        if (onForget != null) onForget.gone(n);
        changed();
    }

    static void clearAll() {
        for (PhoneNote n : new ArrayList<PhoneNote>(list)) {
            if (!n.madeUp) PhoneLink.send(new JSONObjectB().p("t", "dismiss").p("key", n.key).j);
            if (onForget != null) onForget.gone(n);
        }
        list.clear();
        changed();
    }

    /** The radio has slept, maybe into another day: "today" are only those of today. */
    static void woke() {
        dropOld();
    }

    private static void dropOld() {
        // the radio has lost the date: nobody knows what is from yesterday
        if (!Today.known()) return;
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        long midnight = c.getTimeInMillis();
        boolean any = false;
        for (Iterator<PhoneNote> it = list.iterator(); it.hasNext(); ) {
            PhoneNote n = it.next();
            // it came while the radio did not know the date
            if (!Today.known(n.at)) n.at = Today.now();
            if (n.at < midnight) {
                it.remove();
                any = true;
            }
        }
        if (any) changed();
    }

    private static void changed() {
        if (onChange != null) onChange.run();
        save();
    }

    private static boolean saving;

    private static File file() {
        return new File(app.getFilesDir(), "phone_notes.json");
    }

    private static void save() {
        if (app == null || saving) return;
        saving = true;
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                saving = false;
                final JSONArray a = new JSONArray();
                for (PhoneNote n : list) a.put(n.save());
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            File f = file(), tmp = new File(f.getPath() + ".new");
                            FileOutputStream o = new FileOutputStream(tmp);
                            o.write(a.toString().getBytes(StandardCharsets.UTF_8));
                            o.getFD().sync();
                            o.close();
                            if (!tmp.renameTo(f)) Journal.warn("phone notes: could not save");
                        } catch (Exception e) {
                            Journal.warn("phone notes save: " + e);
                        }
                    }
                }, "phone-notes-save").start();
            }
        }, 1500);
    }

    private static void load() {
        try {
            File f = file();
            if (!f.exists()) return;
            byte[] b = new byte[(int) f.length()];
            FileInputStream in = new FileInputStream(f);
            int got = 0;
            while (got < b.length) {
                int r = in.read(b, got, b.length - got);
                if (r < 0) break;
                got += r;
            }
            in.close();
            JSONArray a = new JSONArray(new String(b, 0, got, StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                PhoneNote n = PhoneNote.from(a.getJSONObject(i), PhoneLink.icon(a.getJSONObject(i).optString("pkg")));
                list.add(n);
            }
            dropOld();
            Journal.debug("phone notes: " + list.size() + " from today");
        } catch (Exception e) {
            Journal.warn("phone notes load: " + e);
        }
    }

    static final class JSONObjectB {
        final JSONObject j = new JSONObject();

        JSONObjectB p(String k, Object v) {
            try {
                j.put(k, v);
            } catch (Exception ignored) {
            }
            return this;
        }
    }
}
