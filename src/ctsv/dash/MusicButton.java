package ctsv.dash;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Which app the Music button opens: in the bottom bar, and on the Map page while nothing plays. Whoever has picked none gets the first of
 * the known players that is on the radio, as it always was. It can be any app, also the one for CarPlay and Android Auto: then the music
 * of the phone is behind it.
 */
final class MusicButton {
    private MusicButton() {
    }

    /** the setting: the app as Android writes it, "package/screen". "" or not there = automatic */
    static final String KEY = "musicApp";
    static final String AUTO = "Automatic", GONE = "The app you picked is not on this radio", NONE = "There is no music app on this radio yet";

    /** The package of what is kept, "" = automatic. What is no name of an app counts as none. */
    static String app(String kept) {
        if (kept == null) return "";
        int cut = kept.indexOf('/');
        String pkg = cut < 0 ? kept : kept.substring(0, cut);
        return MusicStays.isName(pkg) ? pkg : "";
    }

    /** In the order they are tried: his own, then the known ones. */
    static String[] order(String app, String known) {
        Set<String> l = new LinkedHashSet<String>();
        if (!app.isEmpty()) l.add(app);
        for (String p : known.trim().split("\\s+")) if (MusicStays.isName(p)) l.add(p);
        return l.toArray(new String[0]);
    }

    /** The first of them that is on this radio, "" = none. */
    static String opens(String[] order, Collection<String> here) {
        for (String p : order) if (here.contains(p)) return p;
        return "";
    }

    /** What stands in the settings: the name of the app that opens. */
    static String says(String app, String opens, String name) {
        return opens.isEmpty() ? "None" : app.equals(opens) ? name : AUTO + ": " + name;
    }

    /** What the driver has to know about his choice, or "". */
    static String note(String app, String opens, String name) {
        if (opens.isEmpty()) return NONE;
        return app.isEmpty() || app.equals(opens) ? "" : GONE + ", " + name + " opens";
    }
}
