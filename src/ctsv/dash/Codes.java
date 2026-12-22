package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** The Trouble codes page: asks every module at once, collects the answers, clears one module at a time. */
final class Codes {
    private Codes() {
    }

    static final String READ_ALL = "6C FE F1 19 1A FF 00";

    static final String[][] MODULES = {
            {"10", "Engine"}, {"28", "ABS"}, {"58", "Airbag"}, {"60", "Cluster"}, {"40", "Dash module"},
            {"42", "Rear module"}, {"99", "Climate"}, {"97", "OnStar"}, {"89", "XM"}, {"81", "Amplifier"},
            {"86", "Keyless"}, {"A6", "Memory seat"}, {"A4", "Driver switches"}, {"A0", "Door LF"},
            {"A1", "Door RF"}, {"A2", "Door LR"}, {"A3", "Door RR"}, {"C0", "Module C0"}};

    static final String[][] NAMES = {
            {"B0058", "Right Front Pretensioner Deployment Loop Open"},
            {"B0059", "Right Front Pretensioner Deployment Loop Voltage Out of Range"},
            {"B0065", "Left Front Pretensioner Deployment Loop Open"},
            {"B0066", "Left Front Pretensioner Deployment Loop Voltage Out of Range"},
            {"B0092", "Passenger Presence System Performance"},
            {"B1004", "Keep Alive Memory (KAM) Reset"},
            {"B1009", "EEPROM Checksum Mismatch"},
            {"B1327", "Device Power Circuit Low"},
            {"B1420", "Device Voltage"},
            {"B1740", "Seat Front Down Switch Circuit"},
            {"B1826", "Seat Recline Position Sensor Circuit Range/Performance"},
            {"B1830", "Seat Lumbar Forward Switch Circuit"},
            {"B1850", "Seat Lumbar Horizontal Position Sensor Circuit"},
            {"B1851", "Seat Lumbar Horizontal Position Sensor Circuit Range/Performance"},
            {"B2365", "Seat Rear Vertical Position Sensor Circuit"},
            {"B2376", "Seat Assembly Horizontal Position Sensor Circuit Range/Performance"},
            {"B2476", "Cellular Phone Select Service Switch Malfunction (3 button assembly)"},
            {"B3832", "Left Front/Driver Window Express Up System/Function Not Initialized"},
            {"C0461", "Steering Position Sensor Range/Performance"},
            {"P0446", "Evaporative Emissions (EVAP) Vent System Performance"},
            {"P1689", "Traction Control Delivered Torque Output Circuit"},
            {"U1000", "Class 2 Data Link Malfunction"},
            {"U1016", "Lost communication with a module"},
            {"U1040", "Lost communication with a module"},
            {"U1064", "Lost communication with a module"},
            {"U1096", "Lost communication with a module"},
            {"U1164", "Lost communication with a module"}};

    static String describe(String code) {
        for (String[] n : NAMES) if (n[0].equals(code)) return n[1];
        return "No description for this code in the launcher";
    }

    static String info(String module) {
        List<String> l = found.get(module);
        if (l == null || l.isEmpty()) return name(module) + ": " + text(module);
        StringBuilder s = new StringBuilder(name(module)).append("\n");
        for (int pass = 0; pass < 2; pass++) {
            for (String c : l) {
                if (current(module, c) != (pass == 0)) continue;
                s.append("\n").append(c).append(pass == 0 ? "  now" : "  history").append("   ").append(describe(c));
            }
        }
        return s.toString();
    }

    static final LinkedHashMap<String, List<String>> found = new LinkedHashMap<String, List<String>>();

    static final LinkedHashMap<String, Integer> status = new LinkedHashMap<String, Integer>();
    static boolean reading;
    static long readAt;

    static final LinkedHashMap<String, String> cleared = new LinkedHashMap<String, String>();
    static Runnable onChange;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final long READ_MS = 3000L, CLEAR_MS = 3000L;

    static boolean readAll() {
        if (!Sender.tech(READ_ALL)) return false;
        found.clear();
        cleared.clear();
        status.clear();
        reading = true;
        readAt = SystemClock.elapsedRealtime();
        H.removeCallbacks(readDone);
        H.postDelayed(readDone, READ_MS);
        tell();
        return true;
    }

    private static final Runnable readDone = new Runnable() {
        @Override
        public void run() {
            reading = false;
            Journal.note("codes: read, " + found.size() + " modules answered: " + summary());
            tell();
        }
    };

    static boolean clear(final String module) {
        if (!Sender.tech("6C " + module + " F1 14")) return false;
        cleared.put(module, "Clearing");
        H.postDelayed(new Runnable() {
            @Override
            public void run() {
                if ("Clearing".equals(cleared.get(module))) {
                    Sender.forget("6C " + module + " F1 14");
                    cleared.put(module, "No answer");
                    tell();
                }
            }
        }, CLEAR_MS);
        tell();
        return true;
    }

    static void heard(String bytes) {
        if (bytes == null || !bytes.startsWith("6C F1 ")) return;
        String[] b = bytes.split(" ");
        if (b.length < 4) return;
        String module = b[2];
        if (b[3].equals("59") && b.length >= 6) {
            int hi = Integer.parseInt(b[4], 16), lo = Integer.parseInt(b[5], 16);
            List<String> l = found.get(module);
            if (l == null) {
                l = new ArrayList<String>();
                found.put(module, l);
            }
            if (hi != 0 || lo != 0) {
                String c = code(hi, lo);
                if (!l.contains(c)) l.add(c);
                if (b.length >= 7) status.put(module + c, Integer.parseInt(b[6], 16));
            }
            tell();
        } else if (b[3].equals("54")) {
            cleared.put(module, "Cleared");
            Journal.note("codes: " + name(module) + " cleared");
            tell();
        } else if (b[3].equals("7F") && b.length >= 5 && b[4].equals("14")) {
            cleared.put(module, "Refused");
            Journal.note("codes: " + name(module) + " refused the clear: " + bytes);
            tell();
        }
    }

    static String code(int hi, int lo) {
        return "PCBU".charAt(hi >> 6) + String.format(Locale.US, "%d%X%02X", (hi >> 4) & 3, hi & 15, lo);
    }

    static String name(String module) {
        for (String[] m : MODULES) if (m[0].equals(module)) return m[1];
        return "Module " + module;
    }

    static String text(String module) {
        String c = cleared.get(module);
        if (c != null) return c;
        List<String> l = found.get(module);
        if (l == null) return reading ? "..." : (readAt == 0 ? "--" : "No answer");
        if (l.isEmpty()) return "No codes";

        List<String> o = new ArrayList<String>();
        for (String x : l) if (current(module, x)) o.add(x + " now");
        for (String x : l) if (!current(module, x)) o.add(x);
        if (o.size() <= 2) return join(o, o.size());
        int now = 0;
        for (String x : l) if (current(module, x)) now++;
        return o.size() + " codes" + (now > 0 ? ", " + now + " now" : "");
    }

    static boolean current(String module, String code) {
        Integer st = status.get(module + code);
        return st != null && (st & 0x02) != 0;
    }

    static String all(String module) {
        List<String> l = found.get(module);
        return l == null ? "" : join(l, l.size());
    }

    private static String join(List<String> l, int n) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < n; i++) s.append(i == 0 ? "" : ", ").append(l.get(i));
        return s.toString();
    }

    private static String summary() {
        StringBuilder s = new StringBuilder();
        for (String m : found.keySet()) s.append(name(m)).append(' ').append(all(m).length() == 0 ? "none" : all(m)).append("; ");
        return s.toString();
    }

    private static void tell() {
        if (onChange != null) onChange.run();
    }
}
