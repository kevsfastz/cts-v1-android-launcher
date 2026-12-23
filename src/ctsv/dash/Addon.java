package ctsv.dash;

import android.content.Context;

/**
 * Hooks for features that are kept outside this repository.
 *
 * build.py compiles the private folder (settings file, "private.dir") together with this source when there is one. If it
 * holds a class ctsv.dash.PrivateAddon that extends this one, the launcher uses it; otherwise nothing below does anything.
 * All calls come on the main thread unless said otherwise.
 */
class Addon {
    private static Addon one;

    static synchronized Addon get() {
        if (one == null) {
            try {
                one = (Addon) Class.forName("ctsv.dash.PrivateAddon").getDeclaredConstructor().newInstance();
            } catch (ClassNotFoundException e) {
                one = new Addon();
            } catch (Throwable t) {
                Journal.warn("addon: could not be started", t);
                one = new Addon();
            }
        }
        return one;
    }

    /** Warnings.add(number, text) for warnings that are not in the public list. Any thread. */
    void warnings() {
    }

    /** The pages are built. */
    void start(LauncherActivity a) {
    }

    void stop(LauncherActivity a) {
    }

    /** A few seconds after every start of the launcher: the place for work that needs root. */
    void afterStart(Context c) {
    }

    /** What it has on the glass right now, in words ("a road alert"), or null. Phone messages wait for it. */
    String showing() {
        return null;
    }

    /** Something more important needs the glass. */
    void hide() {
    }

    /** Its own rows in Settings, System, under Alerts. */
    void rows(Controls.Form f) {
    }

    /** The names of its own on/off settings, with a space between them: they belong in the copy of the settings too. */
    String switches() {
        return "";
    }

    /** Its rows need their values. */
    void fill(Controls.Form f) {
    }

    /** One of its rows was touched; false when the row is not its own. */
    boolean touched(LauncherActivity a, Controls.Form.Item row) {
        return false;
    }

    /** The launcher was opened with extras; true when they were for the add-on. */
    boolean opened(LauncherActivity a, android.content.Intent in) {
        return false;
    }
}
