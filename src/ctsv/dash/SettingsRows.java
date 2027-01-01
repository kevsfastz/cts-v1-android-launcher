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
        if (s.startsWith("First make CTS-V the home screen")) return "First make CTS-V the home screen.";
        if (s.startsWith(MusicButton.GONE)) return "Your app is gone";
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

    static void sound(Rows l, Rows.Fmt signed, Rows.Fmt balance, Rows.Fmt fade) {
        l.col(0).group("Tone");
        l.slider("bass", "Bass", -6, 6, signed);
        l.slider("mid", "Mid", -6, 6, signed);
        l.slider("treble", "Treble", -6, 6, signed);
        // each of the three is a set of the three rows above it
        l.seg("preset", "Preset", "1", "2", "3");
        l.group("Surround");
        l.seg("field", "Sound field", Sound.FIELDS);
        l.sw("auto", "Automatic volume");
        l.col(1).group("Position");
        l.slider("balance", "Balance", -15, 15, balance);
        l.slider("fade", "Fade", -15, 15, fade);
        l.group("Levels");
        l.slider("volume", "Amplifier volume", 0, 28, null);
        l.slider("nav", "Navigation voice", 0, 28, null);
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
        l.col(0).group("Locks");
        lost(l, has[CarMenu.DELAYED], "Delayed locking");
        if (has[CarMenu.DELAYED] >= 0) l.sw("delayed", "Delayed locking").value = has[CarMenu.DELAYED];
        lost(l, has[CarMenu.DOORS], "Unlock at key off");
        if (has[CarMenu.DOORS] >= 0) l.seg("doors", "Unlock at key off", "None", "Driver door", "All doors").value = has[CarMenu.DOORS] == CarMenu.DOORS_ALL ? 2
                : has[CarMenu.DOORS] == CarMenu.DOORS_DRIVER ? 1 : 0;
        lost(l, has[CarMenu.WINDOW], "Lock passenger window");
        if (has[CarMenu.WINDOW] >= 0) l.sw("window", "Lock passenger window").value = has[CarMenu.WINDOW];
        l.group("Key fob");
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
        l.col(1).group("Seat memory");
        int seat = has[CarMenu.SEAT];
        lost(l, seat, "Recall", "Seat moves back to get out");
        if (seat >= 0) {
            int r = seat & CarMenu.RECALLS;
            l.seg("recall", "Recall", "Off", "At unlock", "At exit", "Key in").value = r == 0 ? 0 : r == CarMenu.RECALL_UNLOCK ? 1 : r == CarMenu.RECALL_EXIT ? 2 : r == CarMenu.RECALL_KEY ? 3 : -1;
            l.sw("autoExit", "Seat moves back to get out").value = seat & CarMenu.AUTO_EXIT;
        }
        l.group("Lights and mirrors");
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
        l.col(0).slider("bg", "Background", 0, steps, background).marks = true;
        l.sw("demo", "Demo data");
        l.value("show", "Start-up show", "Play");
        l.col(1).slider("night", "Night brightness", 5, 100, night);
        l.value("android", "Android settings", "Open");
        l.sw("home", "Radio's own home screen");
        l.across("about", "CTS-V launcher", "");
    }

    /** The colors of the car stand over these, see CarPicker: it fills in the year and the line under the name too. */
    static void vehicle(Rows l) {
        l.col(0).value("oilReset", "Oil life", "Reset");
        l.value("carMenu", "Locks, lights and seats", "Open");
        l.value("line", "Under the name", "Edit");
        l.col(1).seg("drl", "Daytime lights", Drl.LABELS).value = -1;
        l.seg("year", "Year", CarPicker.years("Auto"));
    }

    /** stays: the radio can stay on after the key is off. reports: this build can send some. */
    static void options(Rows l, boolean stays, boolean reports) {
        l.col(0).group("Buttons");
        l.seg("mapApp", "Map button", MapButton.NAMES);
        for (AppButton b : new AppButton[]{AppButton.CARPLAY, AppButton.MUSIC, AppButton.PHONE, AppButton.RADIO}) l.value(b.key, b.row, "Change");
        if (stays) {
            l.group("Key off");
            String[] t = new String[StayOn.MINUTES.length];
            for (int i = 0; i < t.length; i++) t[i] = i == 0 ? "Off" : StayOn.MINUTES[i] + " min";
            l.seg("stayOn", "Radio stays on after key off", t).sub = "Not tried on the car yet, it may not hold";
        }
        l.col(1).group("Weather");
        l.seg("stormAlerts", "Storm alerts", "All", "Serious only", "Off");
        l.group("Start");
        l.sw("sweep", "Gauge needles sweep at start");
        l.group("Help");
        if (reports) {
            l.value("report", "Something doesn't work", "Report");
            l.value("going", "How's it going?", "Tell me");
        }
        l.value("nodata", "No data from the car?", "Help");
        l.value("news", "What's new", "Show");
    }

    /** updates: this build looks for new versions. own: puts the rows of the add-on in, if there is one */
    static void system(Rows l, boolean updates, Runnable own) {
        l.col(0).group("Phone");
        l.sw("phoneNotify", "Phone notifications");
        l.value("phone", "Phone", "Get the app", "Options");
        l.sw("zlink", "CarPlay and Android Auto");
        l.group("Launcher");
        l.value("version", "Launcher", updates ? new String[]{"Check", "More"} : new String[]{"More"});
        l.value("names", "Drivers", "Driver 1", "Driver 2");
        l.seg("units", "Units", "Miles, °F", "Kilometers, °C");
        l.value("setup", "Set up this radio", "Open");
        l.col(1).group("The car");
        l.value("conn", "Connection", "Help");
        l.sw("sending", "Sending to the car");
        l.sw("boxPower", "USB power");
        l.value("unknown", "Car messages", "Bus log");
        l.value("codes", "Troubleshooting", "Open");
        l.group("Radio");
        l.value("wheel", "Steering wheel buttons", "Fix");
        l.value("restart", "This radio", "Restart");
        int n = l.items.size();
        l.col(Rows.BOTH);
        own.run();
        if (l.items.size() > n) l.across(n, "", "More", "");
    }

    /** Everything about the launcher itself. */
    static void support(Rows l, boolean updates, boolean reports) {
        l.col(0).group("Version");
        l.value("now", "This version", updates ? new String[]{"Check"} : new String[0]);
        if (updates) {
            l.sw("beta", "Get beta versions");
            l.value("before", "Previous version", "Go back");
        }
        l.group("Settings");
        l.value("save", "Copy of your settings", "Save", "Restore");
        l.col(1).group("Radio");
        l.value("radio", "This radio");
        l.group("Help");
        if (reports) {
            l.value("report", "Something doesn't work", "Report");
            l.value("going", "How's it going?", "Tell me");
        }
    }

    /** What comes over from the phone. The apps stand under it, each with its own switch: whoever adds them finds the columns ready. */
    static void phone(Rows l, String[] seconds) {
        l.col(0).group("Messages");
        l.step("secs", "Pop-up time", seconds);
        l.sw("notifyHideDriving", "Hide text while driving");
        l.sw("notifyFavOnly", "Favorites only (messages)");
        l.sw("notifySound", "App sounds in the car");
        l.sw("notifyFollowSilent", "Quiet when phone is silent");
        l.col(1).group("Phone app");
        l.value("get", "Get the phone app", "Show");
        l.value("pair", "Code for the phone app", "New");
        l.group("Quiet");
        l.value("muted", "Muted", "Unmute");
        l.value("block", "Blocked words", "Edit");
        l.across("apps", "Apps", "Each app shows up here after its first notification.");
        l.col(Rows.BOTH);
    }
}
