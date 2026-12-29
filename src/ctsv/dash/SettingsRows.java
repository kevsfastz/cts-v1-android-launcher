package ctsv.dash;

/**
 * What stands on the pages where something is set, and in which order: what is wanted most comes first, what is set once and left alone
 * comes last. Only the rows; what a tap on one does is in LauncherActivity, by its id.
 */
final class SettingsRows {
    private SettingsRows() {
    }

    /** Android has a page for this right, and Set up this radio opens it. */
    static final String NIGHT_NOT = "Android does not allow it yet. Go to Settings, System, Set up this radio.";

    /** What the quiet line of a row says in place of a sentence that is too long for it; all of it comes after a tap on the row. */
    static String brief(String s) {
        if (s.startsWith(Same.NO_CAR)) return Same.NO_CAR_SHORT;
        // beside a slider there is even less room
        if (s.equals(NIGHT_NOT)) return "Not allowed yet";
        // the light in front: Drl
        if (s.startsWith("Tap ") && s.contains(" again to save")) return "Tap it again to save it to the car.";
        if (s.startsWith("Saving ")) return "Saving, one moment...";
        if (s.startsWith("Saved: ")) return "Saved. Key off for 10 s, then on.";
        if (s.startsWith("Saved, but")) return "Saved, but the car did not confirm it.";
        if (s.startsWith("No answer to the save")) return "No answer. It may not be saved.";
        if (s.startsWith("The old setting can't")) return "Nothing was changed.";
        // the year: ThisCar
        if (s.startsWith("You picked ") && s.endsWith("the car says the same.")) return "The car says the same.";
        if (s.startsWith("You picked ") && s.contains(". ")) return s.substring(s.indexOf(". ") + 2);
        if (s.startsWith("The car says it is not a CTS-V.")) return "Not a CTS-V. Pick it yourself.";
        int end = s.indexOf(". ");
        return end > 0 ? s.substring(0, end + 1) : s;
    }

    /** The choice of the three presets stands over the list and stays there: each of them is a set of the first three rows. */
    static void sound(Rows l, Rows.Fmt signed, Rows.Fmt balance, Rows.Fmt fade) {
        l.slider("bass", "Bass", -6, 6, signed);
        l.slider("mid", "Mid", -6, 6, signed);
        l.slider("treble", "Treble", -6, 6, signed);
        l.slider("balance", "Balance", -15, 15, balance);
        l.slider("fade", "Fade", -15, 15, fade);
        l.slider("volume", "Amplifier volume", 0, 28, null);
        l.slider("nav", "Navigation voice", 0, 28, null);
        l.seg("field", "Sound field", Sound.FIELDS);
        l.sw("auto", "Automatic volume");
        l.seg("chimes", "Chimes", "Normal", "Louder");
        l.seg("reverse", "Audio in reverse", "Muted", "Uninterrupted");
        l.sw("awake", "Keep the first word of prompts");
    }

    /** The car had it, and has not said what it is now: the row stays, without a value. */
    private static void lost(Rows l, int has, String... labels) {
        if (has == CarMenu.LOST) for (String s : labels) l.value("lost", s).text = "--";
    }

    /** The factory radio's menu. Only what this car has answered to is in it. has: CarMenu.has */
    static void locks(Rows l, int[] has) {
        lost(l, has[CarMenu.DELAYED], "Delayed locking");
        if (has[CarMenu.DELAYED] >= 0) l.sw("delayed", "Delayed locking").value = has[CarMenu.DELAYED];
        lost(l, has[CarMenu.DOORS], "Unlock at key off");
        if (has[CarMenu.DOORS] >= 0) l.seg("doors", "Unlock at key off", "None", "Driver door", "All doors").value = has[CarMenu.DOORS] == CarMenu.DOORS_ALL ? 2
                : has[CarMenu.DOORS] == CarMenu.DOORS_DRIVER ? 1 : 0;
        lost(l, has[CarMenu.WINDOW], "Lock passenger window");
        if (has[CarMenu.WINDOW] >= 0) l.sw("window", "Lock passenger window").value = has[CarMenu.WINDOW];
        int li = has[CarMenu.LIGHTS];
        lost(l, li, "Lights flash at lock", "Lights flash at unlock", "Exterior lights at unlock");
        lost(l, has[CarMenu.HORN], "Horn sounds at lock");
        if (li >= 0) l.sw("flashLock", "Lights flash at lock").value = li & CarMenu.FLASH_LOCK;
        // GM: the horn only goes with the lights
        if (has[CarMenu.HORN] >= 0 && (li < 0 || (li & CarMenu.FLASH_LOCK) != 0)) l.sw("horn", "Horn sounds at lock").value = has[CarMenu.HORN];
        if (li >= 0) {
            l.sw("flashUnlock", "Lights flash at unlock").value = li & CarMenu.FLASH_UNLOCK;
            l.sw("lightsUnlock", "Exterior lights at unlock").value = li & CarMenu.LIGHTS_UNLOCK;
        }
        int seat = has[CarMenu.SEAT];
        lost(l, seat, "Recall", "Seat moves back to get out");
        if (seat >= 0) {
            int r = seat & CarMenu.RECALLS;
            Rows.Item it = l.seg("recall", "Recall", "Off", "At unlock", "At exit", "Key in");
            it.sub = "Seat memory";
            it.value = r == 0 ? 0 : r == CarMenu.RECALL_UNLOCK ? 1 : r == CarMenu.RECALL_EXIT ? 2 : r == CarMenu.RECALL_KEY ? 3 : -1;
            l.sw("autoExit", "Seat moves back to get out").value = seat & CarMenu.AUTO_EXIT;
        }
        lost(l, has[CarMenu.TWILIGHT], "Headlights stay on");
        if (has[CarMenu.TWILIGHT] >= 0) {
            int at = 0;
            for (int i = 0; i < CarMenu.SECONDS.length; i++) if (CarMenu.SECONDS[i] <= has[CarMenu.TWILIGHT]) at = i;
            l.step("twilight", "Headlights stay on", "Off", "0:15", "0:30", "1:00", "1:30", "2:00", "2:30", "3:00").value = at;
        }
        lost(l, has[CarMenu.MIRROR], "Mirror tilts in reverse");
        if (has[CarMenu.MIRROR] >= 0) l.sw("mirror", "Mirror tilts in reverse").value = has[CarMenu.MIRROR];
    }

    static void display(Rows l, ColorPicker colors, int steps, Rows.Fmt background, Rows.Fmt night) {
        l.block("colors", colors, ColorPicker.HIGH);
        l.slider("bg", "Background", 0, steps, background).marks = true;
        l.slider("night", "Night brightness", 5, 100, night);
        l.sw("demo", "Demo data");
        l.value("show", "Start-up show", "Play");
        l.value("android", "Android settings", "Open");
        l.sw("home", "Radio's own home screen");
        l.note("about", "CTS-V launcher", "");
    }

    /** The colors, the year and the line under the name come behind these, see CarPicker. */
    static void vehicle(Rows l) {
        l.value("oilReset", "Oil life", "Reset");
        l.value("carMenu", "Locks, lights and seats", "Open");
        l.seg("drl", "Daytime running lights", Drl.LABELS).value = -1;
    }

    /** stays: the radio can stay on after the key is off. reports: this build can send some. */
    static void options(Rows l, boolean stays, boolean reports) {
        l.seg("mapApp", "Map button opens", MapButton.NAMES);
        l.seg("stormAlerts", "Storm alerts", "All", "Serious only", "Off");
        l.sw("sweep", "Gauge needles sweep at start");
        if (stays) {
            String[] t = new String[StayOn.MINUTES.length];
            for (int i = 0; i < t.length; i++) t[i] = i == 0 ? "Off" : StayOn.MINUTES[i] + " min";
            l.seg("stayOn", "Radio stays on after key off", t).sub = "Not tried on the car yet, it may not hold";
        }
        if (reports) {
            l.value("report", "Something doesn't work", "Report");
            l.value("going", "How's it going?", "Tell me");
        }
        l.value("nodata", "No data from the car?", "Help");
        l.value("news", "What's new", "Show");
    }

    /** updates: this build looks for new versions. own: puts the rows of the add-on in, if there is one */
    static void system(Rows l, boolean updates, Runnable own) {
        l.value("version", "Launcher", updates ? new String[]{"Check", "More"} : new String[]{"More"});
        l.sw("phoneNotify", "Phone notifications");
        l.value("phone", "Phone", "Get the app", "Options");
        l.value("name1", "Driver 1", "Edit");
        l.value("name2", "Driver 2", "Edit");
        l.value("conn", "Connection", "Help").sub = "The car";
        l.sw("sending", "Sending to the car");
        l.sw("boxPower", "USB power");
        l.value("unknown", "Car messages", "Bus log");
        l.value("codes", "Troubleshooting", "Open");
        l.seg("units", "Units", "Miles, °F", "Kilometers, °C");
        l.value("wheel", "Steering wheel buttons", "Fix");
        l.sw("zlink", "Phone link (ZLink)");
        own.run();
        l.value("restart", "This radio", "Restart");
        l.value("setup", "Set up this radio", "Open");
    }

    /** Everything about the launcher itself. */
    static void support(Rows l, boolean updates, boolean reports) {
        l.value("now", "This version", updates ? new String[]{"Check"} : new String[0]);
        if (updates) {
            l.sw("beta", "Get beta versions");
            l.value("before", "Previous version", "Go back");
        }
        l.value("save", "Copy of your settings", "Save", "Restore");
        l.value("radio", "This radio");
        if (reports) {
            l.value("report", "Something doesn't work", "Report");
            l.value("going", "How's it going?", "Tell me");
        }
    }

    /** What comes over from the phone. The apps stand behind it, each with its own switch. */
    static void phone(Rows l, String[] seconds) {
        l.step("secs", "Pop-up time", seconds);
        l.sw("notifyHideDriving", "Hide text while driving");
        l.sw("notifyFavOnly", "Favorites only (messages)");
        l.sw("notifySound", "App sounds in the car");
        l.sw("notifyFollowSilent", "Quiet when phone is silent");
        l.value("get", "Get the phone app", "Show");
        l.value("pair", "Code for the phone app", "New");
        l.value("muted", "Muted", "Unmute");
        l.value("block", "Blocked words", "Edit");
        l.note("apps", "Apps", "Each app shows up here after its first notification.");
    }
}
