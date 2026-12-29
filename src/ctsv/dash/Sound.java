package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Locale;

/**
 * The Sound page's settings, and the messages that set the car's factory amplifier to them. The amplifier forgets everything
 * when the car sleeps and asks again, see Sender.
 */
final class Sound {
    private Sound() {
    }

    static final String[] FIELDS = {"Normal", "Talk", "Driver", "Rear", "Spacious"};

    private static final int[] FIELD_CODES = {0x00, 0x01, 0x05, 0x06, 0x07};

    static final int[][] tone = new int[3][3];
    static int preset, field, balance, fade, volume, nav;
    static boolean auto, chimesLoud;

    private static final String K = "s_";

    /** what the sliders allow; a damaged settings file may hold anything */
    private static int within(int v, int from, int to) {
        return Math.max(from, Math.min(to, v));
    }

    static void load(Context c) {
        SharedPreferences sp = Prefs.of(c);
        for (int p = 0; p < 3; p++) for (int t = 0; t < 3; t++) tone[p][t] = within(sp.getInt(K + "tone" + p + t, 0), -6, 6);
        preset = within(sp.getInt(K + "preset", 0), 0, tone.length - 1);
        field = within(sp.getInt(K + "field", 0), 0, FIELDS.length - 1);
        auto = sp.getBoolean(K + "auto", true);
        balance = within(sp.getInt(K + "balance", 0), -15, 15);
        fade = within(sp.getInt(K + "fade", 0), -15, 15);
        volume = within(sp.getInt(K + "volume", 14), 0, 28);
        nav = within(sp.getInt(K + "nav", 10), 0, 28);
        chimesLoud = sp.getBoolean(K + "chimes", false);
        chimesDue = sp.getBoolean(K + "chimesDue", false);
        prefs = sp;
    }

    /** The chimes were changed while the car did not listen: their volume goes along with the next full set. */
    private static boolean chimesDue;
    private static SharedPreferences prefs;

    static void chimesChanged() {
        chimesDue = true;
        if (prefs != null) prefs.edit().putBoolean(K + "chimesDue", true).apply();
    }

    /** The full set was handed over. */
    static void sent() {
        if (!chimesDue) return;
        chimesDue = false;
        if (prefs != null) prefs.edit().putBoolean(K + "chimesDue", false).apply();
    }

    static void changed(Context c) {
        SharedPreferences.Editor e = Prefs.of(c).edit();
        for (int p = 0; p < 3; p++) for (int t = 0; t < 3; t++) e.putInt(K + "tone" + p + t, tone[p][t]);
        e.putInt(K + "preset", preset).putInt(K + "field", field).putBoolean(K + "auto", auto).putInt(K + "balance", balance)
                .putInt(K + "fade", fade).putInt(K + "volume", volume).putInt(K + "nav", nav).putBoolean(K + "chimes", chimesLoud).apply();
    }

    private static String hx(int b) {
        return String.format(Locale.US, "%02X", Math.max(0, Math.min(255, b)));
    }

    static int levelByte(int level) {
        return Math.round(Math.max(0, Math.min(28, level)) * 255f / 28f);
    }

    static int sideByte(int v) {
        return Math.round(127.5f + 8.5f * Math.max(-15, Math.min(15, v)));
    }

    static int toneByte(int v) {
        return Math.round(127.5f + 21.25f * Math.max(-6, Math.min(6, v)));
    }

    static String volumeFrame() {
        return "8A 94 80 16 80 " + hx(levelByte(volume));
    }

    static String navFrame() {
        return "8A 94 80 16 A0 " + hx(levelByte(nav));
    }

    static String fadeFrame() {
        return "8A 94 80 17 80 " + hx(sideByte(-fade));
    }

    static String balanceFrame() {
        return "8A 94 80 18 80 " + hx(sideByte(balance));
    }

    static String toneFrame() {
        int[] t = tone[Math.max(0, Math.min(2, preset))];
        return "8A 94 80 19 80 F0 " + hx(toneByte(t[0])) + " " + hx(toneByte(t[1])) + " " + hx(toneByte(t[2]));
    }

    static String autoFrame() {
        return auto ? "8A 94 80 A1 80 01 FF" : "8A 94 80 21 80 01 FF";
    }

    static String fieldFrame() {
        int code = FIELD_CODES[Math.max(0, Math.min(FIELD_CODES.length - 1, field))];
        return code == 0 ? "8A 94 80 24 80 00 FF" : "8A 94 80 A4 80 " + hx(code) + " FF";
    }

    static String[] volumeFrames(int from) {
        if (volume == 0 && from > 0) return new String[]{"8A 94 80 93 80 00", volumeFrame()};
        if (from == 0 && volume > 0) return new String[]{"8A 94 80 13 80 00", volumeFrame()};
        return new String[]{volumeFrame()};
    }

    /** Muted when the driver has it at 0, and only then. */
    static String mute() {
        return volume == 0 ? "8A 94 80 93 80 00" : "8A 94 80 13 80 00";
    }

    static String[] all() {
        ArrayList<String> out = new ArrayList<String>();
        out.add(mute());
        out.add(volumeFrame());
        out.add(navFrame());
        out.add(fadeFrame());
        out.add(balanceFrame());
        out.add(toneFrame());
        out.add(autoFrame());
        out.add(fieldFrame());
        if (chimesDue) out.add(chimesFrame());
        return out.toArray(new String[0]);
    }

    static String[] answer(int item) {
        switch (item) {
            case 0x16:
                return new String[]{volumeFrame(), navFrame()};
            case 0x17:
                return new String[]{fadeFrame()};
            case 0x18:
                return new String[]{balanceFrame()};
            case 0x19:
                return new String[]{toneFrame()};
            case 0x21:
                return new String[]{autoFrame()};
            case 0x24:
                return new String[]{fieldFrame()};
            default:
                return new String[0];
        }
    }

    static String[] frames(String id, int volumeFrom) {
        switch (id) {
            case "bass":
            case "mid":
            case "treble":
            case "preset":
                return new String[]{toneFrame()};
            case "field":
                return new String[]{fieldFrame()};
            case "auto":
                return new String[]{autoFrame()};
            case "balance":
                return new String[]{balanceFrame()};
            case "fade":
                return new String[]{fadeFrame()};
            case "volume":
                return volumeFrames(volumeFrom);
            case "nav":
                return new String[]{navFrame()};
            case "chimes":
                return new String[]{chimesFrame(), CHIME_SAMPLE};
            default:
                return new String[0];
        }
    }

    static final String CHIME_SAMPLE = Sender.CHIME;

    static String chimesFrame() {
        return chimesLoud ? "88 96 80 10 FF FF" : "88 96 80 10 FF 00";
    }

    static String signed(int v) {
        return v > 0 ? "+" + v : Integer.toString(v);
    }

    static String side(int v, String neg, String pos) {
        return v == 0 ? "Center" : (v < 0 ? neg + " " + (-v) : pos + " " + v);
    }
}
