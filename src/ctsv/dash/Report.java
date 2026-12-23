package ctsv.dash;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.Locale;

/**
 * "Report a problem": what somebody needs to know to help with a radio he has never seen. The driver reads all of it before
 * it goes out, and gets a short code to mention. Only Scrub decides which log lines are in it.
 */
final class Report {
    private Report() {
    }

    private static final int LINES = 160, MOST = 60000, TAIL = 200000, LONGEST = 400;
    /** what somebody can write himself */
    static final int WORDS = 1500;
    /** no letters and digits that look alike */
    private static final String LETTERS = "ACDEFGHJKLMNPQRTUVWXY34679";
    private static final Handler H = new Handler(Looper.getMainLooper());

    /** the last things the radio's CAN box said about the steering wheel, for radios with other buttons */
    private static final ArrayDeque<String> buttons = new ArrayDeque<String>();

    static boolean on() {
        return Config.REPORTS.startsWith("https://");
    }

    static void button(byte[] v) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; v != null && i < v.length && i < 12; i++) b.append(String.format(Locale.US, "%02X ", v[i]));
        synchronized (buttons) {
            buttons.add(b.toString().trim());
            if (buttons.size() > 24) buttons.remove();
        }
    }

    static String code() {
        SecureRandom r = new SecureRandom();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 5; i++) b.append(LETTERS.charAt(r.nextInt(LETTERS.length())));
        return b.toString();
    }

    /** What goes out: his own words, then exactly what the card has shown. */
    static String whole(String problem, String about) {
        String p = Scrub.text(problem.trim());
        String all = (p.length() > WORDS ? p.substring(0, WORDS) : p) + "\n\n" + about;
        // the other side counts bytes
        while (bytes(all) > MOST) all = all.substring(0, all.length() - Math.max(1, (bytes(all) - MOST) / 4));
        return all;
    }

    private static int bytes(String s) {
        return s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    }

    /** What is sent with it. Not on the main thread: it reads the log. */
    static String about(Context c) {
        StringBuilder b = new StringBuilder();
        b.append("Launcher ").append(Journal.version(c)).append('\n');
        b.append("Radio: ").append(RadioKind.words(c)).append('\n');
        b.append("  ").append(Build.MANUFACTURER).append(", ").append(Build.MODEL).append(", ").append(Build.HARDWARE).append(", ").append(HeadUnit.prop("ro.board.platform"))
                .append(", Android ").append(Build.VERSION.RELEASE).append('\n');
        b.append("  ").append(Build.DISPLAY).append(", ").append(HeadUnit.prop("ro.build.type")).append('\n');
        b.append("  screen ").append(c.getResources().getDisplayMetrics().widthPixels).append(" x ").append(c.getResources().getDisplayMetrics().heightPixels).append('\n');
        for (String p : new String[]{"com.kyhero.car.myhost", "com.xyauto.Settings", "com.android.systemui"}) {
            try {
                String v = c.getPackageManager().getPackageInfo(p, 0).versionName;
                b.append("  ").append(p).append(' ').append(v).append('\n');
            } catch (android.content.pm.PackageManager.NameNotFoundException e) {
                b.append("  ").append(p).append(" is not there\n");
            }
        }
        b.append("  CAN box ").append(sys(c, "Canset_User")).append(", ").append(sys(c, "canbus.can.id")).append(", ").append(sys(c, "canbus.car.brand.id")).append(", ")
                .append(sys(c, "canbus.car.plugin.name")).append('\n');
        b.append("Set up: rights ").append(HeadUnit.allAllowed(c) ? "given" : "missing").append(", home screen ").append(Setup.isHome(c) ? "yes" : "no").append('\n');
        b.append("Car: ").append(CarLook.year == 0 ? "year not chosen" : String.valueOf(CarLook.year)).append(", ").append(CarLink.open() ? CarLink.adapter() : "not connected")
                .append(", ").append(BusLog.heard).append(" messages, ").append(BusLog.unknown()).append(" unknown\n");
        synchronized (buttons) {
            if (!buttons.isEmpty()) b.append("Steering wheel: ").append(buttons).append('\n');
        }
        b = new StringBuilder(Scrub.text(b.toString())).append('\n');
        ArrayDeque<String> last = new ArrayDeque<String>();
        File dir = c.getExternalFilesDir(null);
        for (String name : new String[]{"launcher-older.log", "launcher.log"}) {
            File f = new File(dir, name);
            if (dir == null || !f.exists()) continue;
            try (FileInputStream in = new FileInputStream(f)) {
                // the end of it is enough
                in.getChannel().position(Math.max(0, f.length() - TAIL));
                BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
                for (String l; (l = r.readLine()) != null; ) {
                    String s = Scrub.line(l.length() > LONGEST ? l.substring(0, LONGEST) : l);
                    if (s == null) continue;
                    last.add(s);
                    if (last.size() > LINES) last.remove();
                }
            } catch (Exception e) {
                b.append("log: ").append(e.getClass().getSimpleName()).append('\n');
            }
        }
        for (String l : last) b.append(l).append('\n');
        return b.toString().trim();
    }

    private static String sys(Context c, String key) {
        String v = android.provider.Settings.System.getString(c.getContentResolver(), key);
        return v == null ? "-" : v;
    }

    interface Done {
        /** null = it went out */
        void on(String wrong);
    }

    static void send(final String code, final String text, final Done done) {
        new Thread("report") {
            @Override
            public void run() {
                String wrong = null;
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(Config.REPORTS).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(20000);
                    c.setDoOutput(true);
                    c.setRequestProperty("Content-Type", "text/plain; charset=utf-8");
                    c.setRequestProperty("X-Report-Code", code);
                    byte[] b = text.getBytes("UTF-8");
                    c.setFixedLengthStreamingMode(b.length);
                    OutputStream o = c.getOutputStream();
                    o.write(b);
                    o.close();
                    int answer = c.getResponseCode();
                    InputStream in = answer < 400 ? c.getInputStream() : null;
                    if (in != null) in.close();
                    if (answer != 200) wrong = answer == 429 ? "Too many reports right now. Try again in an hour." : "It could not be sent (" + answer + "). Try again later.";
                } catch (Exception e) {
                    wrong = "It could not be sent. Check the radio's internet and try again.";
                    Journal.warn("report: " + e);
                } finally {
                    if (c != null) c.disconnect();
                }
                final String w = wrong;
                H.post(new Runnable() {
                    @Override
                    public void run() {
                        Journal.note("report: " + (w == null ? "sent, " + code : w));
                        done.on(w);
                    }
                });
            }
        }.start();
    }
}
