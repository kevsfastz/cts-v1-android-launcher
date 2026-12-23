package ctsv.dash;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/**
 * A copy of the settings on the radio's shared storage. Updates keep the settings anyway; this one also outlives the app
 * itself. Only what is listed here goes in or comes back, each as what it has to be. What belongs to this one radio (the
 * phone's pairing code, what was set up) and whom the driver talks to is not in it.
 */
final class Keep {
    private Keep() {
    }

    private static final Map<String, String> KIND = new HashMap<String, String>();

    private static void kind(String k, String names) {
        for (String n : names.split(" ")) KIND.put(n, k);
    }

    static {
        kind("b", "audioAwake boxPower metric notifyFavOnly notifyFollowSilent notifyHideDriving notifySound phoneNotify sending tripFed updateBeta s_auto s_chimes zlink");
        kind("i", "carYear bg driver nightPct notifySecsIx s_balance s_fade s_field s_nav s_preset s_volume "
                + "s_tone00 s_tone01 s_tone02 s_tone10 s_tone11 s_tone12 s_tone20 s_tone21 s_tone22");
        kind("l", "notifyMuteUntil");
        kind("f", "bestG fuelUsed tripA tripB c2_avgMph c2_fuelPct c2_mpgAvg");
        kind("t", "carColor carLine hidden name1 name2 notifyApps notifyBlock notifyOff theme theme1 theme2 updateSkip");
        String own = Addon.get().switches();
        if (own.length() > 0) kind("b", own);
    }

    private static final int MOST = 1000000;

    static File file() {
        return new File(Environment.getExternalStorageDirectory(), "CTS-V/settings.json");
    }

    static boolean allowed(Context c) {
        return HeadUnit.allowed(c, Manifest.permission.WRITE_EXTERNAL_STORAGE) && HeadUnit.allowed(c, Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    /** "Dec 23, 10:12 AM", or "" when there is none */
    static String when(Context c) {
        return allowed(c) && file().exists() ? new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date(file().lastModified())) : "";
    }

    /** Can be told without the right to read it: is there a copy at all, from before the app was taken off the radio? */
    static boolean there() {
        return file().exists();
    }

    /** null = saved */
    static String save(Context c) {
        try {
            JSONObject all = new JSONObject();
            for (Map.Entry<String, ?> e : Prefs.of(c).getAll().entrySet()) {
                Object v = e.getValue();
                String k = v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Float ? "f" : "t";
                if (v == null || !k.equals(KIND.get(e.getKey()))) continue;
                all.put(e.getKey(), new JSONObject().put(k, v instanceof Float ? Double.valueOf(((Float) v).doubleValue()) : v));
            }
            JSONObject o = new JSONObject().put("launcher", Journal.version(c)).put("settings", all);
            File f = file(), part = new File(f.getPath() + ".part");
            if (!f.getParentFile().isDirectory() && !f.getParentFile().mkdirs()) return "The storage can't be written.";
            FileOutputStream out = new FileOutputStream(part);
            out.write(o.toString(1).getBytes("UTF-8"));
            out.getFD().sync();
            out.close();
            if (!part.renameTo(f)) return "The storage can't be written.";
            Journal.note("settings: saved, " + all.length());
            return null;
        } catch (Exception e) {
            Journal.warn("settings: not saved: " + e.getClass().getSimpleName());
            return "The settings could not be saved.";
        }
    }

    /** null = restored; it shows after the launcher was started again */
    static String restore(Context c) {
        final String no = "That file is not a copy of the settings.";
        SharedPreferences.Editor e = Prefs.of(c).edit();
        int n = 0;
        try {
            JSONObject all = new JSONObject(read(file())).getJSONObject("settings");
            for (Iterator<String> i = all.keys(); i.hasNext(); ) {
                String k = i.next(), kind = KIND.get(k);
                JSONObject one = all.optJSONObject(k);
                if (kind == null || one == null || !one.has(kind)) continue;
                if (kind.equals("b")) e.putBoolean(k, one.getBoolean("b"));
                else if (kind.equals("i")) e.putInt(k, one.getInt("i"));
                else if (kind.equals("l")) e.putLong(k, one.getLong("l"));
                else if (kind.equals("f")) e.putFloat(k, (float) one.getDouble("f"));
                else if (one.getString("t").length() <= 20000) e.putString(k, one.getString("t"));
                n++;
            }
        } catch (Exception x) {
            Journal.warn("settings: not restored: " + x.getClass().getSimpleName());
            return no;
        }
        if (n == 0) return no;
        Context early = c.getApplicationContext().createDeviceProtectedStorageContext();
        try {
            // what is there now is written out and put aside, for the case that the launcher can't live with the others
            Prefs.of(c).edit().commit();
            copy(prefs(early), aside(early));
            if (!mark(early).createNewFile() && mark(early).length() > 0) throw new IOException("the mark is still there");
        } catch (IOException x) {
            forget(early);
            Journal.warn("settings: not restored: " + x);
            return "The settings could not be saved.";
        }
        if (!e.commit()) {
            forget(early);
            return "The settings could not be saved.";
        }
        Journal.note("settings: restored, " + n);
        return null;
    }

    private static String read(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) {
                o.write(b, 0, n);
                if (o.size() > MOST) throw new IOException("too long");
            }
            return o.toString("UTF-8");
        }
    }

    // ---------- a way out when the launcher can't live with what came back ----------

    private static File prefs(Context early) {
        return new File(early.getDataDir(), "shared_prefs/ctsv.xml");
    }

    private static File aside(Context early) {
        return new File(early.getFilesDir(), "settings-before.xml");
    }

    /** there since a restore: empty = not started with it yet, longer = one start has begun */
    private static File mark(Context early) {
        return new File(early.getFilesDir(), "settings-restored");
    }

    private static void copy(File from, File to) throws IOException {
        try (FileInputStream in = new FileInputStream(from); FileOutputStream o = new FileOutputStream(to)) {
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            o.getFD().sync();
        }
    }

    private static void forget(Context early) {
        mark(early).delete();
        aside(early).delete();
    }

    /** Before the settings are read for the first time. When the start before this one did not get far with restored settings, the old ones come back. */
    static void guard(Context early) {
        File m = mark(early);
        if (!m.exists()) return;
        try {
            if (m.length() == 0) {
                try (FileOutputStream o = new FileOutputStream(m)) {
                    o.write('1');
                }
                return;
            }
            copy(aside(early), prefs(early));
            new File(prefs(early).getPath() + ".bak").delete();
            Journal.warn("settings: the restored ones did not work, the ones from before are back");
        } catch (IOException e) {
            Journal.warn("settings: " + e);
        }
        forget(early);
    }

    /** The launcher runs well with them. */
    static void well(Context c) {
        forget(c.getApplicationContext().createDeviceProtectedStorageContext());
    }
}
