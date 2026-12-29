package ctsv.dash;

import java.util.Locale;

/**
 * What the bytes on the car's Class 2 bus mean.
 *
 * A frame is: priority, function, sender, item, data. The function is odd when a module reports something and even when
 * somebody asks for it. A signal is therefore known by function + sender + item; the priority byte only has to say
 * "report" (its low digit is 8 or A).
 *
 * Every signal here was checked against recordings of a 2006 CTS-V (LS2, 6-speed manual), see docs/SIGNALS.md. To add a signal: give it a name in name(), and read it in CarState.apply().
 */
final class Signals {
    private Signals() {
    }

    /** the senders */
    static final int ENGINE = 0x10, BRAKES = 0x28, DASH = 0x40, REAR = 0x42, AIR_BAG = 0x58, CLUSTER = 0x60, RADIO = 0x80,
            AMP = 0x81, KEYLESS = 0x86, XM = 0x89, ONSTAR = 0x97, CLIMATE = 0x99, SWITCHES = 0xA4, SEAT = 0xA6, THEFT = 0xC0,
            TESTER = 0xF1;

    /** function, sender and item in one number: the key every signal is known by */
    static int key(int function, int sender, int item) {
        return function << 16 | sender << 8 | item;
    }

    static final int
            RPM = 0x1B1010, SPEED = 0x291002, DISTANCE = 0x7B1006, FUEL_USED = 0x83100A, FUEL_LEVEL = 0x831012,
            COOLANT = 0x491010, OIL_PRESSURE = 0x4B1011, OIL_LIFE = 0x4B1014, INTAKE_AIR = 0x0B1020, TRANS_TEMP = 0x3B1010,
            GEAR = 0x3B1003, ACCELERATOR = 0x131011,
            ECONOMY_NOW = 0x836007, ECONOMY_AVERAGE = 0x836003, SPEED_AVERAGE = 0xEB6003,
            ODOMETER = 0x7B6001, BATTERY = 0x734008, POWER_MODE = 0xFF4006, CLOCK = 0xF94005,
            SIDE_G = 0x852803, WHEELS = 0x252809, OUTSIDE = 0xF39910, OUTSIDE_SENSOR = 0xB39920, DRIVER = 0xCFA407;

    /** the bus knows no longer frame, checksum included */
    static final int LONGEST = 12;

    /** counts of the engine computer's distance signal in one mile, measured over 20 miles of recorded driving */
    static final double COUNTS_PER_MILE = 4000;
    /** counts of its fuel signal in one gallon, measured against the cluster's own economy reading in steady driving */
    static final double COUNTS_PER_GALLON = 84000;

    /** the item byte carries on / off in its top bit for lamps, doors and buttons */
    static final int LAMP_HEAD = 0x01, LAMP_PARK = 0x04, LAMP_HIGH = 0x06, LAMP_FOG = 0x09, LAMP_DASH = 0x11;

    static int word(int[] f, int at) {
        return at + 1 < f.length ? f[at] << 8 | f[at + 1] : -1;
    }

    /** true for a report (the frames that carry news), false for a question or a scan tool's traffic */
    static boolean report(int[] f) {
        int low = f[0] & 0x0F;
        return low == 0x08 || low == 0x0A;
    }

    /** The car's position and its VIN: such a frame is never kept, shown, logged or recorded. ThisCar looks at the year in it and throws it away. */
    static boolean isPrivate(int[] f) {
        if (f.length < 4) return false;
        if (f[1] == 0xE9 && f[2] == ONSTAR) {
            int item = f[3] & 0x7F;
            return item >= 0x18 && item <= 0x1E && item != 0x1B;
        }
        return f[1] == 0xFB && f[2] == DASH && f[3] >= 0x02 && f[3] <= 0x05;
    }

    /** A module's name for the bus log, or its address. */
    static String module(int address) {
        switch (address) {
            case ENGINE: return "engine";
            case BRAKES: return "brake";
            case DASH: return "dash";
            case REAR: return "rear";
            case AIR_BAG: return "airbag";
            case CLUSTER: return "cluster";
            case RADIO: return "radio";
            case AMP: return "amplifier";
            case KEYLESS: return "keyless";
            case XM: return "XM";
            case ONSTAR: return "OnStar";
            case CLIMATE: return "climate";
            case SWITCHES: return "driver switches";
            case SEAT: return "memory seat";
            case THEFT: return "theft";
            case TESTER: return "scan tool";
            default:
                return address >= 0xA0 && address <= 0xA3 ? "door " + (address - 0x9F) : String.format(Locale.US, "%02X", address);
        }
    }

    /** What a frame is, in a few words for the bus log, or null when it is not known. */
    static String name(int[] f) {
        if (f.length < 4) return null;
        int fn = f[1], from = f[2], item = f[3], bare = item & 0x7F;
        if (f[0] == 0xA9 && fn == 0xEA && item == 0x48) return "asks for the units";
        if (!report(f)) return null;
        String on = (item & 0x80) != 0 ? " on" : " off";
        if (fn == 0xFF && item == 0x03) return "here I am";
        if (fn == 0xEA && f.length >= 5 && (item == 0xA0 || item == 0x20)) return "warning " + hex(f[4]) + (item == 0xA0 ? " on" : " off");
        if (fn == 0xC7 && from >= 0xA0 && from <= 0xA3) return "door " + (from - 0x9F) + ((item & 0x80) != 0 ? " open" : " closed");
        if (fn == 0xC7 && from == REAR) return "trunk" + ((item & 0x80) != 0 ? " open" : " closed");
        if (fn == 0xC7 && from == SWITCHES && item == 0x81) return "trunk button";
        if (fn == 0xC7 && from == KEYLESS && item == 0xA0) return "key fob";
        if (fn == 0xC4 && from == REAR) return "lock state";
        if (fn == 0xC5 && from == SWITCHES && (item == 0xA0 || item == 0xA1)) return item == 0xA0 ? "lock button" : "unlock button";
        if (fn == 0x33 && from == BRAKES && (bare == 0x22 || bare == 0x62)) return "brake pedal" + on;
        if (fn == 0x2B && from == BRAKES && f[0] == 0x88) return "traction control" + ((item & 0x80) != 0 ? " off" : " on");
        if (fn == 0x2B && from == CLUSTER) return "traction button" + on;
        if (fn == 0xDB && from == REAR && bare == 0x08) return "reverse" + on;
        if (fn == 0xDB && from == DASH) {
            if (bare == LAMP_HEAD) return "headlamps" + on;
            if (bare == LAMP_PARK) return "parking lamps" + on;
            if (bare == LAMP_HIGH) return "high beams" + on;
            if (bare == LAMP_FOG) return "fog lamps" + on;
        }
        if (fn == 0xDF && from == DASH && bare == LAMP_DASH) return "dash lights" + on + (f.length > 4 ? ", dimmer " + f[4] : "");
        if (fn == 0x94 && from == RADIO) return "amplifier setting";
        if (fn == 0x95 && from == AMP) return "amplifier answer";
        if (fn == 0xE9 && from == ONSTAR && bare == 0x1B) return "satellite time";
        if (fn == 0xEB && from == XM) return "XM text";
        if (fn == 0x15 && from == CLIMATE && item == 0x10) return "A/C button";
        switch (key(fn, from, item)) {
            case RPM: return "rpm " + word(f, 4) / 4;
            case SPEED: return "speed " + Math.round(word(f, 4) / 128.0 / 1.609344) + " mph";
            case DISTANCE: return "distance counter";
            case ODOMETER: return "odometer";
            case FUEL_USED: return "fuel counter";
            case FUEL_LEVEL: return "fuel level " + Math.round(at(f, 4) * 100f / 255) + " %";
            case COOLANT: return "coolant " + (at(f, 4) - 40) + " C";
            case OIL_PRESSURE: return "oil pressure " + at(f, 4) * 4 + " kPa";
            case OIL_LIFE: return "oil life " + Math.round(at(f, 4) * 100f / 255) + " %";
            case INTAKE_AIR: return "intake air " + (at(f, 4) - 40) + " C";
            case TRANS_TEMP: return "transmission " + (at(f, 4) - 40) + " C";
            case GEAR: return "gear";
            case ACCELERATOR: return "accelerator " + Math.round(at(f, 4) * 100f / 254) + " %";
            case ECONOMY_NOW: return "economy now";
            case ECONOMY_AVERAGE: return "average economy";
            case SPEED_AVERAGE: return "average speed";
            case BATTERY: return String.format(Locale.US, "battery %.2f V", word(f, 4) / 100.0);
            case POWER_MODE: return "key position " + hex(at(f, 4));
            case CLOCK: return "clock";
            case SIDE_G: return String.format(Locale.US, "side g %.2f", (byte) at(f, 4) / 100f);
            case WHEELS: return "wheel speeds";
            case OUTSIDE: return "outside " + (at(f, 4) / 2 - 40) + " C";
            case OUTSIDE_SENSOR: return "outside sensor " + (at(f, 4) - 40) + " C";
            case DRIVER: return "driver " + at(f, 4);
            case 0x836020: return "fuel level, cluster";
            default: return settings(fn, from) ? "setting" : null;
        }
    }

    /** The modules repeat a setting back when it is read or changed (locks, lights, seat, mirror, chimes). */
    private static boolean settings(int fn, int from) {
        boolean kind = fn == 0xCF || fn == 0x97 || fn == 0xDB || fn == 0xC9 || fn == 0xC5 || fn == 0xCB || fn == 0xC3;
        return kind && (from == SWITCHES || from == AMP || from == DASH || from == SEAT || from == REAR || from == 0xA1);
    }

    private static int at(int[] f, int i) {
        return i < f.length ? f[i] : 0;
    }

    private static final char[] DIGITS = "0123456789ABCDEF".toCharArray();

    static String hex(int b) {
        return new String(new char[]{DIGITS[b >> 4 & 15], DIGITS[b & 15]});
    }

    /** "8A EA 28 A0": written by hand because it runs for every frame. */
    static String hex(int[] f) {
        char[] c = new char[Math.max(0, f.length * 3 - 1)];
        for (int i = 0; i < f.length; i++) {
            c[i * 3] = DIGITS[f[i] >> 4 & 15];
            c[i * 3 + 1] = DIGITS[f[i] & 15];
            if (i < f.length - 1) c[i * 3 + 2] = ' ';
        }
        return new String(c);
    }

    /** "22000C" as "22 00 0C". */
    static String spaced(String hex) {
        return hex.replaceAll("(..)(?!$)", "$1 ");
    }

    /** The bytes of "8A EA 28 A0", or null when it is anything else. */
    static int[] bytes(String s) {
        int n = (s.length() + 1) / 3;
        if (n == 0 || s.length() != n * 3 - 1) return null;
        int[] f = new int[n];
        for (int i = 0; i < n; i++) {
            int hi = Character.digit(s.charAt(i * 3), 16), lo = Character.digit(s.charAt(i * 3 + 1), 16);
            if (hi < 0 || lo < 0 || (i < n - 1 && s.charAt(i * 3 + 2) != ' ')) return null;
            f[i] = hi << 4 | lo;
        }
        return f;
    }

    /** The bus's own checksum over the first n bytes (SAE J1850 CRC). */
    static int crc(int[] f, int n) {
        int c = 0xFF;
        for (int i = 0; i < n; i++) {
            c ^= f[i];
            for (int k = 0; k < 8; k++) c = (c & 0x80) != 0 ? (c << 1 ^ 0x1D) & 0xFF : c << 1 & 0xFF;
        }
        return c ^ 0xFF;
    }
}
