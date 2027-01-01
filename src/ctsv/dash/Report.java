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

    private static final int LONGEST = 400;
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

    /** The version, the radio and the car: goes along with a word about how it is going. */
    static String brief(Context c) {
        StringBuilder b = new StringBuilder();
        radio(c, b);
        car(b);
        b.append(LastRun.brief());
        return Scrub.text(b.toString());
    }

    private static void radio(Context c, StringBuilder b) {
        b.append("Launcher ").append(Journal.version(c)).append('\n');
        b.append("Radio: ").append(RadioKind.words(c)).append('\n');
        b.append("  ").append(Build.MANUFACTURER).append(", ").append(Build.MODEL).append(", ").append(Build.HARDWARE).append(", ").append(HeadUnit.prop("ro.board.platform"))
                .append(", Android ").append(Build.VERSION.RELEASE).append(", in truth API ").append(Build.VERSION.SDK_INT).append('\n');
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
    }

    private static void car(StringBuilder b) {
        b.append("Car: ").append(ThisCar.known() ? ThisCar.year() + (ThisCar.automatic() ? " by itself" : " picked") : "year not known").append(", ").append(CarLink.open() ? CarLink.adapter() : "not connected")
                .append(", ").append(BusLog.heard).append(" messages, ").append(BusLog.unknown()).append(" unknown\n");
    }

    /** What is sent with it. Not on the main thread: it reads the log. */
    static String about(Context c) {
        StringBuilder b = new StringBuilder();
        radio(c, b);
        b.append(LastRun.report());
        b.append(MusicGuard.report(c));
        b.append(AppPage.report(c));
        b.append("  CAN box ").append(sys(c, "Canset_User")).append(", ").append(sys(c, "canbus.can.id")).append(", ").append(sys(c, "canbus.car.brand.id")).append(", ")
                .append(sys(c, "canbus.car.plugin.name")).append('\n');
        String rights = HeadUnit.missingRights(c), helper = RootJob.helper();
        b.append("Set up: rights ").append(rights.isEmpty() ? "given" : "missing (" + rights + ")").append(", home screen ").append(Setup.isHome(c) ? "yes" : "no").append('\n');
        b.append("The radio's helper: ").append(helper).append('\n');
        if (!helper.equals("answers")) b.append(services());
        car(b);
        synchronized (buttons) {
            if (!buttons.isEmpty()) b.append("Steering wheel: ").append(buttons).append('\n');
        }
        b = new StringBuilder(Scrub.text(b.toString())).append('\n');
        ReportLines lines = new ReportLines();
        File dir = c.getExternalFilesDir(null);
        for (String name : new String[]{"launcher-older.log", "launcher.log"}) {
            File f = new File(dir, name);
            if (dir == null || !f.exists()) continue;
            try (FileInputStream in = new FileInputStream(f)) {
                // all of it: the radio was set up long before the latest lines, and the journal keeps the file small
                BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
                for (String l; (l = r.readLine()) != null; ) if (Scrub.may(l = ReportLines.whole(l))) lines.add(l.length() > LONGEST ? l.substring(0, LONGEST) : l);
            } catch (Exception e) {
                b.append("log: ").append(e.getClass().getSimpleName()).append('\n');
            }
        }
        for (String l : lines.pick()) {
            String s = Scrub.line(l);
            if (s != null) b.append(s).append('\n');
        }
        return b.toString().trim();
    }

    /**
     * What else runs on a radio whose helper does not answer: maybe it has one with another name. Of the maker's own settings
     * only the names, and the values that are a switch, a small number or a version: nobody knows what else a maker keeps there.
     */
    private static String services() {
        StringBuilder run = new StringBuilder(), own = new StringBuilder();
        try {
            Process p = Runtime.getRuntime().exec("/system/bin/getprop");
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            java.util.regex.Pattern one = java.util.regex.Pattern.compile("\\[(.+?)\\]: \\[(.*)\\]");
            for (String l; (l = r.readLine()) != null; ) {
                java.util.regex.Matcher m = one.matcher(l);
                if (!m.matches()) continue;
                if (m.group(1).startsWith("init.svc.")) {
                    if (m.group(2).equals("running") && run.length() < 1500) run.append(' ').append(m.group(1).substring(9));
                } else if (m.group(1).matches("(.*\\.)?xy[a-z]*(\\..*)?|.*\\.external\\..*") && own.length() < 1500) own.append("  ").append(Scrub.setting(m.group(1), m.group(2))).append('\n');
            }
            r.close();
        } catch (Exception e) {
            return "  services: " + e.getClass().getSimpleName() + "\n";
        }
        return "  services:" + run + "\n" + own;
    }

    private static String sys(Context c, String key) {
        String v = android.provider.Settings.System.getString(c.getContentResolver(), key);
        return v == null ? "-" : v;
    }

    /** the other side was there and did not take this one */
    static final String REFUSED = "It could not be sent (";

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
                    if (answer != 200) wrong = answer == 429 ? "Too many reports right now. Try again in an hour." : REFUSED + answer + "). Try again later.";
                } catch (Exception e) {
                    wrong = "It could not be sent. " + Same.noNet();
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
