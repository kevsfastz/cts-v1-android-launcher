package ctsv.dash;

import java.util.Map;

/**
 * The buttons that open an app of the radio itself: CarPlay / Auto, Phone and Radio. Every make of radio has other apps for them. The ones
 * that are known open without a question, as they always did. On any other radio the first tap asks which app it is, and keeps the answer:
 * nobody has to know the apps of all radios. What the driver has picked himself comes before a known one. The Music button is asked for on
 * the same page, and has its own rules, see MusicButton.
 */
final class AppButton {
    /** the radio's app for CarPlay and Android Auto on the radios this was made on, see ZLink */
    static final String ZLINK = "com.zjinnova.zlink";

    static final AppButton MUSIC = new AppButton(MusicButton.KEY, "Music button", "Music button", "Which app should it open?", "Music apps", "ic_music.png", new String[0], new String[0]);
    private static final String ONCE = "Tap it once. You can change it in Settings, Options.";
    static final AppButton CARPLAY = new AppButton("carplayApp", "CarPlay / Auto", "Which app is your CarPlay or Android Auto?", ONCE, "CarPlay apps", "ic_carplay.png", new String[0],
            new String[]{"carplay", "androidauto", "zlink", "tlink", "carlink", "autokit", "speedplay", "phonelink", "easyconn", "carbit", "carlife", "hicar", "mirror"});
    static final AppButton PHONE = new AppButton("phoneApp", "Phone button", "Which app makes your calls?", ONCE, "Phone apps", "dk_phone.png", new String[]{"com.autochips.bluetooth"},
            new String[]{"bluetooth", "btphone", "phone", "dialer", "calls"});
    static final AppButton RADIO = new AppButton("radioApp", "Radio button", "Which app is your radio?", ONCE, "Radio apps", "ic_radio.png", new String[]{"com.android.fmradio", "com.acloud.stub.extradio"},
            new String[]{"radio"});
    /** the ones that ask */
    static final AppButton[] ASKS = {CARPLAY, PHONE, RADIO};

    /** the setting: the app as Android writes it, "package/screen". "" or not there = nothing was picked */
    final String key;
    /** its row in the settings; what stands over the page, and under that; the first of the two words there; the picture for "Automatic" */
    final String row, title, line, some, icon;
    private final String[] known, words;

    private AppButton(String key, String row, String title, String line, String some, String icon, String[] known, String[] words) {
        this.key = key;
        this.row = row;
        this.title = title;
        this.line = line;
        this.some = some;
        this.icon = icon;
        this.known = known;
        this.words = words;
    }

    /** The one with this row in the settings, or null. */
    static AppButton of(String id) {
        for (AppButton b : ASKS) if (b.key.equals(id)) return b;
        return null;
    }

    String[] known() {
        return known.clone();
    }

    /**
     * What it opens: "package/screen", or only the package of a known one; "" = nothing is picked and nothing is known, so it has to ask.
     * here: the apps of this radio by those names, with what stands under their icons. zlink: ZLink is on this radio, switched on or off.
     */
    String opens(String kept, Map<String, String> here, boolean zlink) {
        String own = MusicButton.app(kept);
        zlink &= this == CARPLAY;
        if (!own.isEmpty()) {
            if (zlink && own.equals(ZLINK)) return ZLINK;
            if (here.containsKey(kept)) return kept;
            // an update may have given it another first screen
            for (String n : here.keySet()) if (MusicButton.app(n).equals(own)) return n;
        }
        if (zlink) return ZLINK;
        for (String p : known) for (String n : here.keySet()) if (MusicButton.app(n).equals(p)) return p;
        if (this == CARPLAY) for (Map.Entry<String, String> e : here.entrySet()) if (MapButton.opensPhone(e.getValue(), MusicButton.app(e.getKey()))) return e.getKey();
        return "";
    }

    /** It may be this one: then it stands in front of all the others. */
    boolean likely(String label, String pkg) {
        // Google's own Android Auto is the half for the phone, and an app for a phone's screen makes no calls
        if (this == CARPLAY && pkg.equals("com.google.android.projection.gearhead")) return false;
        if (this == PHONE && CARPLAY.likely(label, pkg)) return false;
        String s = label.toLowerCase(java.util.Locale.US).replace(" ", ""), p = pkg.toLowerCase(java.util.Locale.US);
        for (String w : words) if (s.contains(w) || p.contains(w)) return true;
        return this == RADIO && (" " + label.toLowerCase(java.util.Locale.US).replaceAll("[^a-z]+", " ") + " ").contains(" fm ");
    }

    /** What the driver has to know about his choice, or "". opens, name: what it opens now, and what that is called. */
    String note(String kept, String opens, String name) {
        String own = MusicButton.app(kept);
        return own.isEmpty() || opens.isEmpty() || own.equals(MusicButton.app(opens)) ? "" : MusicButton.GONE + ", " + name + " opens";
    }

    /** For a report: which app each of the three opens, by its package. opens: in the order of ASKS. Nothing else of what is on his radio. */
    static String report(String... opens) {
        String[] name = {"CarPlay", "Phone", "Radio"};
        StringBuilder b = new StringBuilder("Buttons:");
        for (int i = 0; i < name.length; i++) b.append(i == 0 ? " " : ", ").append(name[i]).append(' ').append(MusicButton.app(opens[i]).isEmpty() ? "not there" : MusicButton.app(opens[i]));
        return b.append('\n').toString();
    }
}
