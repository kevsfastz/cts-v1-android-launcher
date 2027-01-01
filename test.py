"""Tests the part of the launcher that talks to the car, and the line to the phone app with both its ends, on this computer:
no car, no radio, no phone, no Android.

    python test.py                    everything that needs no recordings
    python test.py <folder> ...       and also plays recorded drives ("<ms> <frame>" on each line)
    python test.py pages              only the gauge pages, which takes a few seconds

Time is simulated, so an hour of driving takes seconds.
"""
import glob
import os
import re
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "build", "test")
REAL = ["Signals", "Night", "News", "LightShow", "Held", "Traction", "Amp", "Said", "Deaf", "CarTest", "CarDo", "AtStart", "StayOn", "KeyOff", "MapButton", "AppButton", "MusicButton", "PhoneThere", "AppOrder", "Restored", "HelperSays", "Units", "MyGauges", "ReportLines", "OilWatch", "Brakes", "CodeBook", "TroubleWords", "CodeSort", "ClearAll", "Codes", "Drl", "CarMenu", "Scrub", "Warnings", "CarState", "Sender", "BusAdapter", "BoxAdapter", "ObdLinkAdapter", "SerialPort", "UsbPort", "ZipSigned",
        "AskList", "Asks", "Engine", "Fast", "TestList", "Trial", "Fans", "LowBattery", "Job", "JobList", "BleedJob", "ValveJob", "FobJob", "LearnJob", "RotateJob", "TireIds", "Lane", "BrakeJob", "TractionJob", "SelfTestJob", "LevelJob",
        "CarOptions", "OptionJob", "OilJob", "CrankJob", "PedalJob", "SteerJob", "Ear", "Trace",
        "PhoneCar", "PhoneLink", "Wire", "MapPlace", "Book", "BookSends", "Find", "Wideband",
        "Lines", "AllSettings", "GaugePages", "Limits", "Setups", "ThisCar", "Miles", "Today", "Fluids", "ServiceLog",
        "Tech2", "JobRun", "Kept", "OptionSet", "TestRun", "Reads", "Pretend", "Tape", "Tires", "FanPick", "Taps",
        "Theme", "GaugeValue", "GaugeValues", "GaugeStyle", "GaugeScale", "GaugeSpot", "GaugeFace", "GaugePast", "GaugeFeed", "SaidOnce", "GaugeWhy", "Same", "GaugeDemo", "ShiftLight", "Climb", "WarmUp", "Trouble", "TrackRun", "TrackSet",
        "OwnLimits", "WidebandSet", "Spots", "OilReset",
        "Weather", "WeatherAlerts", "RainMap", "RainFrame", "MapFiles", "Download", "MusicStays", "Feedback", "Crash", "Deep", "SetupWhen", "Runs", "StillThere", "Falls", "Care", "Front", "Counters", "AfterCut", "Trip", "Again", "Rest", "TireSwap", "WhyWords", "Given", "Warn", "WarnQueue", "WarnRows", "World", "WakeSound", "ModeSize", "Qr"]
# the gauge, Tech 2 and tire pages as they are drawn and touched, see test/screen
SCREENS = ["GaugePage", "GaugeStrip", "GaugeContent", "GaugePlaces", "GaugeBoard", "Gauge", "GaugeParts", "GaugeSheet", "BigSheet", "EditSheet", "StyleSheet", "LookSheet", "LimitSheet", "PickSheet", "PagesSheet",
           "NameSheet", "TrackPage", "TrackSheet", "TrackMoreSheet", "TroubleView", "Glow", "WarmPage", "WarmSheet", "WidebandBlock", "WidebandSheet", "Ui", "Seg", "GaugeGround",
           "Deck", "TapBox", "Sheet", "SoftEdge", "Ink", "TopCar", "SearchBox", "Tech2Start", "Tech2Computer", "Tech2Live", "Tech2Watch", "Tech2Codes", "Folds", "ClearOne", "TroublePage", "TroublePart", "TroubleClear", "WarnPage", "Tech2Test", "Tech2Setup", "Tech2Option", "Tech2Job", "TirePages", "FanPanel", "Room", "RadarView",
           "Widgets", "Rows", "SettingsRows", "ColorPicker", "CarPicker", "CarMenu", "Drl", "MapButton", "AppButton", "StayOn", "Parts", "Choice", "NotifyCard", "PhoneSheet", "PhoneList", "InfoCard", "ServicePage", "TractionPage", "PhoneNote", "PhoneNotes"]
# the other end of the line, in the phone app
PHONE = ["Radio", "Seen", "Place", "CodeList", "Words", "Server", "Wire"]
# how often something is drawn and written
SCREENS += ["Glide"]


def android_jar():
    home = os.path.expanduser("~")
    for sdk in (os.environ.get("ANDROID_HOME"), os.path.join(home, "AppData", "Local", "Android", "Sdk"),
                os.path.join(home, "Library", "Android", "sdk"), os.path.join(home, "Android", "Sdk")):
        jars = glob.glob(os.path.join(sdk or "", "platforms", "android-*", "android.jar"))
        if jars:
            return jars[-1]
    sys.exit("No Android SDK found: set ANDROID_HOME.")


def compile_to(folder, files):
    """The names of the files go through a file: in a long folder they are too much for one command on Windows."""
    names = os.path.join(folder, "files.txt")
    with open(names, "w", encoding="utf-8") as f:
        f.write("\n".join('"%s"' % x.replace("\\", "/") for x in files))
    if subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", jar, "-d", folder, "@" + names]).returncode:
        sys.exit(1)


def colors():
    """Every color has a name, a size, a fingerprint and its small picture."""
    def words(name, field):
        text = open(os.path.join(HERE, "src", "ctsv", "dash", name + ".java"), encoding="utf-8").read()
        return [w.strip().strip('"') for w in re.search(field + r" = \{(.*?)\};", text, re.S).group(1).split(",")]
    keys = words("CarLook", "KEY")
    for name, field in (("CarLook", "NAME"), ("CarPacks", "SIZE"), ("CarPacks", "SHA256")):
        if len(words(name, field)) != len(keys):
            sys.exit("%s has %d of %s, there are %d colors" % (name, len(words(name, field)), field, len(keys)))
    if re.search(r"KEY = \{(.*?)\};", open(os.path.join(HERE, "test", "fake", "ctsv", "dash", "CarLook.java"), encoding="utf-8").read()).group(1) != ", ".join('"%s"' % k for k in keys):
        sys.exit("The colors in test/fake are not those of CarLook")
    phone = os.path.join(HERE, "phone", "assets", "car")
    for k in keys:
        for folder in ("car", "top"):
            if not os.path.exists(os.path.join(HERE, "assets", folder, (k or "black") + ".webp")):
                sys.exit("No picture in assets/%s for %s" % (folder, k or "black"))
        if not os.path.isdir(os.path.join(phone, k or "black")) or sorted(os.listdir(os.path.join(phone, k or "black"))) != sorted(os.listdir(os.path.join(phone, "black"))):
            sys.exit("The phone app does not have all pictures in " + (k or "black"))


def settings():
    """Every name a setting is read or written with is in AllSettings, as the kind it is there: only so it lives through every update and is in the copy."""
    src = {os.path.basename(f)[:-5]: open(f, encoding="utf-8").read() for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java"))}
    for name, text in src.items():
        # before Android has unlocked the storage only Prefs knows where to look; anywhere else it is a crash at every cold start
        if name != "Prefs" and re.search(r"\bget(Default)?SharedPreferences\(", text):
            sys.exit(name + " opens a settings file by itself: that is for Prefs")
    known = {}
    for kind, names in re.findall(r"add\('(\w)', \w+, \w+, ((?:\s*\+?\s*\"[^\"]*\"|\s*\+?\s*LATER)+)\)", src["AllSettings"]):
        for n in " ".join(re.findall(r'"([^"]*)"', names)).split() + (["settingsLater"] if "LATER" in names else []):
            if n in known:
                sys.exit("Twice in AllSettings: " + n)
            known[n] = kind
    words = {}
    for name, text in src.items():
        for line in re.findall(r"static final String ([^;(]*);", text):
            for n, v in re.findall(r'(\w+) = "([^"]*)"', line):
                words[name + "." + n] = v
    kinds, seen = {"Boolean": "b", "Int": "i", "Long": "l", "Float": "f", "String": "t"}, 0
    for name, text in src.items():
        for how, kind, arg in re.findall(r"\b(get|put)(String|Boolean|Int|Long|Float)\(\s*([^,;]+?)\s*,", text):
            # what has another first word is no setting of ours, or one of the few whose names are put together
            n = arg[1:-1] if re.fullmatch(r'"\w+"', arg) else words.get(arg if "." in arg else name + "." + arg)
            if n is None or (name, n) in (("CarLink", "held"), ("CarLink", "show"), ("CarLink", "engine")):
                continue
            seen += 1
            if known.get(n) != kinds[kind]:
                sys.exit("%s: the setting %s (%s) is not like that in AllSettings" % (name, n, kind))
    # two of them would each keep half of what the car had before a job changed it
    shelves = [n for n, t in src.items() for _ in re.findall(r"Job\.shelf = ", t)]
    if shelves != ["CarLink"]:
        sys.exit("The shelf of the jobs is set in " + ", ".join(shelves))
    # the second half of a double tap would start what nobody has read
    for name in ("Deck", "FanPanel"):
        if "TapBox" not in src[name] or ".stands();" not in src[name]:
            sys.exit(name + " takes taps at once: see Taps")
    # a page that fades away begins nothing any more: nobody would see it, and nothing would end it
    if src["CarControlsPage"].count("if (!here()) return;") < 2 or "return a.resumed && a.cur == page;" not in src["CarControlsPage"]:
        sys.exit("Car controls begin something from a page that is not in front")
    # what was asked or confirmed for one car counts for nothing with the next
    if not re.search(r"private static void opened\([^}]*World\.anew\(\);", src["CarLink"]):
        sys.exit("A new connection is not another World any more")
    if seen < 100:
        sys.exit("Only %d places with settings found: the look at them does not work any more" % seen)


def drawing():
    """While a gauge is drawn nothing new is made: the radio would have to clean up behind it, and the needles stand still for that long."""
    parts, seen = ("Gauge", "Glow", "Track", "Trouble", "Warm", "Wideband", "ShiftLight", "BigSheet", "EditSheet", "StyleSheet", "LimitSheet", "PickSheet", "PagesSheet", "NameSheet", "LookSheet", "SoftEdge"), 0
    for path in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java")):
        name = os.path.basename(path)[:-5]
        if not name.startswith(parts) or name.startswith(("Gauges", "TroubleWords", "TroublePage")):
            continue
        text = open(path, encoding="utf-8").read()
        for m in re.finditer(r"\b(\w+)\([^()]*\bCanvas \w+[^()]*\) \{", text):
            at, deep = m.end(), 1
            while deep:
                deep += {"{": 1, "}": -1}.get(text[at], 0)
                at += 1
            seen += 1
            for line in text[m.end():at].split("\n"):
                # what is made the first time only and kept is fine
                if re.search(r"\bnew\b", line) and "== null)" not in line or re.search(r"\bRing\.of\(|String\.|\"\s*\+|\+\s*\"|\bUi\.paint\(|\.text\(|\.end\(|\bformat\(|\.substring\(", line):
                    sys.exit("%s.%s makes something new while it draws: %s" % (name, m.group(1), line.strip()))
    if seen < 60:
        sys.exit("Only %d places that draw found: the look at them does not work any more" % seen)


def fades():
    """No list fades out with what Android has for it: that goes through a copy of the screen, and on Android 9 the launcher ended there while a list was rolled. A line of text that runs through does the same."""
    for path in [f for top in ("src", "res", os.path.join("phone", "src"), os.path.join("phone", "res")) for f in glob.glob(os.path.join(HERE, top, "**", "*.*"), recursive=True) if f.endswith((".java", ".xml"))]:
        text = open(path, encoding="utf-8").read()
        bad = re.search(r"(?i)fadingEdge|marquee|\w+_SAVE_FLAG|saveUnclippedLayer", text)
        if bad:
            sys.exit("%s: %s, use SoftEdge instead" % (os.path.basename(path), bad.group()))
        # Android's own lists do not know ours: each one of them in the launcher says it
        if not os.path.relpath(path, HERE).startswith("phone") and len(re.findall(r"\bextends (?:ListView|GridView)\b|new (?:android\.widget\.)?(?:ListView|GridView)\(", text)) != len(re.findall(r"\bSoftEdge\.over\(", text)):
            sys.exit(os.path.basename(path) + ": a list without a soft edge")


def gauges():
    """What the gauge pages promise and only the screen shows."""
    src = {os.path.basename(f)[:-5]: open(f, encoding="utf-8").read() for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java"))}
    mine = [n for n in src if n.startswith(("Gauge", "Track", "Trouble", "Warm", "Wideband")) and not n.startswith("Gauges") and n != "TroublePage"]
    for name in mine:
        for m in re.finditer(r"public void run\(\) \{(.*?postOnAnimation\(this\).*?)\n    \};", src[name], re.S):
            if "isShown()" not in m.group(1):
                sys.exit(name + ": this goes on with every picture after the page was left")
    for what, where, how in (("no message over a warning of the Track page", "LauncherActivity", r"String notifyBlocked\(\) \{[^}]*mine\.trouble\(\)"),
                             ("the pictures go when the radio needs memory", "LauncherActivity", r"void onTrimMemory\(int level\) \{[^}]*mine\.trim\(\)"),
                             ("the pictures go when the page was left", "GaugePage", r"void left\(\) \{[^}]*(?:\{[^}]*\}[^}]*)*postDelayed\(gone"),
                             ("the light behind the pages goes to the edges of a wide screen", "Backdrop", r"dst\.set\(0f, 0f, Ui\.W, Ui\.H\)"),
                             ("a new page opens in Edit", "PagesSheet", r"pages\(\)\.fresh\(\)[^}]*g\.toEdit\(PagesSheet\.this\)")):
        if not re.search(how, src[where]):
            sys.exit("Not so any more: " + what)


def body(text, begins):
    """The part of a source that begins with these words, up to its last bracket."""
    if begins not in text:
        sys.exit("Not there any more: " + begins)
    at = text.index("{", text.index(begins)) + 1
    start, deep = at, 1
    while deep:
        deep += {"{": 1, "}": -1}.get(text[at], 0)
        at += 1
    return text[start:at]


def joined():
    """What one part of the launcher has to do for another, where only the screen shows it: the tests can't play that."""
    src = {os.path.basename(f)[:-5]: open(f, encoding="utf-8").read() for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java"))}
    for name, text in src.items():
        if "STAND-IN" in text:
            sys.exit(name + " still has a stand-in for something")
        # whoever writes a file for the owner asks for the storage first
        if re.search(r"\bKeep\.(table|saveLog)\(", text) and not re.search(r"\ba\.storage\(", text):
            sys.exit(name + " writes to the storage and never asks whether it may")
    for what, how in (("the owner's limits on the performance page", r"p == perf\) arcCool\.zones\(Limits\.arcs"), ("Track on the home screen", r"void openTrack\(\) \{\s+mine\.open\(\"track\"\)"),
                      ("Tech 2 on the home screen", r"void openTech2\(\) \{[^}]*tech2\.open\(home, new Tech2Start"), ("Tires on the vehicle page", r"void openTires\(\) \{\s+tires\.open\(vehicle, "),
                      ("Service on the vehicle page", r"service\.open\(\)"), ("the oil life reset in Settings", r"OilReset\.tap\(\)")):
        if not re.search(how, src["LauncherActivity"]):
            sys.exit("Not connected any more: " + what)
    # Android tells every view of the window when the launcher comes back, also those of pages that are not open
    for name, text in src.items():
        if "void onVisibilityChanged(" in text and "isShown()" not in body(text, "void onVisibilityChanged("):
            sys.exit(name + " believes that it is seen whenever the launcher comes back")
    # the icon is for Android's own lists: the launcher is one app there, and none in its own
    manifest = open(os.path.join(HERE, "AndroidManifest.xml"), encoding="utf-8").read()
    if 'android:icon="@mipmap/ic_launcher"' not in manifest or len(glob.glob(os.path.join(HERE, "res", "mipmap-*", "ic_launcher.png"))) != 5:
        sys.exit("The launcher has no icon: Android would show its own")
    # after an update that Android has asked about nobody else opens the launcher again
    if not re.search(r'android:name="\.AfterUpdate"\s+android:exported="false">\s*<intent-filter>\s*<action android:name="android\.intent\.action\.MY_PACKAGE_REPLACED" />', manifest):
        sys.exit("Nobody hears that another version of the launcher is on")
    if manifest.count("android.intent.category.LAUNCHER") != 1 or manifest.count("android.intent.category.HOME") != 1:
        sys.exit("The launcher is in Android's lists more than once")
    if len(re.findall(r"activityInfo\.packageName\.equals\(getPackageName\(\)\)", body(src["LauncherActivity"], "void loadApps(final Runnable then)"))) != 2:
        sys.exit("The launcher lists itself in All Apps")
    # Front says who may come to the front; these have to ask it
    for what, name, begins, how in (("a red warning that switches the display on", "LauncherActivity", "void warnCame(", r"if \(Front\.lights\(e\.kind\)\) displayOn\("),
                                    ("a storm alert that does", "LauncherActivity", "void alertCame(", r"if \(Front\.lights\(e\.kind\)\) displayOn\("),
                                    ("phone messages that wait for a gauge in the red", "LauncherActivity", "String notifyBlocked()", r"if \(resumed && mine != null && mine\.trouble\(\)\) return "),
                                    ("\"Trunk open\" that waits for a job", "LauncherActivity", "void checkOpen()", r"boolean front = Front\.turn\(Front\.DOOR, cardFree\(\), "),
                                    ("the stuck amplifier that does", "LauncherActivity", "void checkAmp()", r"!ampAcked && Front\.turn\(Front\.AMP, cardFree\(\), "),
                                    ("the driver's card that does", "LauncherActivity", "void driverChanged(", r"boolean front = cardFree\(\), turn = Front\.turn\(Front\.DRIVER, front, [^;]*;\s+driverOwed = jobOn\(\) \|\| front && !turn;"),
                                    ("the driver's card after the job", "LauncherActivity", "void feed()", r"if \(driverOwed && Front\.turn\(Front\.DRIVER, cardFree\(\), [^;]*\) driverShow\(\);"),
                                    ("the phone app by its QR code, of the same version", "PhoneApp", "static String link(String version)", r"/releases/download/v\" \+ version \+ \"/ctsv-notify-\" \+ version \+ \"\.apk"),
                                    ("the large card for the headlamps, as the factory has it", "LauncherActivity", "void warnCame(Warn.Entry e)", r"if \(e\.text\.equals\(Warn\.HEADLAMPS\)\) \{\s+checkLamp\(\);\s+return;"),
                                    ("and that it stands as long as the car suggests them", "LauncherActivity", "void checkLamp()", r"boolean want = Warn\.lamps && !lampAcked &&[\s\S]*lampCard\.set\(this, \"headlamps\", \"Headlights suggested\", \"Turn on your headlights\""),
                                    ("the card for the amplifier", "LauncherActivity", "void warnCame(Warn.Entry e)", r"if \(e\.text\.equals\(Warn\.AMP\)\) \{\s+e\.shown = true;\s+checkAmp\(\);"),
                                    ("the amplifier's card that makes way for a door", "LauncherActivity", "void checkOpen()", r"if \(ampShown\) checkAmp\(\);"),
                                    ("a red warning that waited, and the display is off", "LauncherActivity", "void nextBanner()", r"if \(Front\.lights\(e\.kind\)\) displayOn\("),
                                    ("the warnings that waited for the display", "LauncherActivity", "Runnable waiting = ", r"!bannerBusy && .*nextBanner\(\);"),
                                    ("the display that says it is on again", "Dark", "void on(String", r"if \(lit != null\) h\.post\(lit\);"),
                                    ("a warning over whatever card is open", "LauncherActivity", "void showBanner(", r"banner\.bringToFront\(\);"),
                                    ("a card that is opened under a warning", "LauncherActivity", "private boolean info(boolean large, boolean warns", r"if \(bannerBusy\) banner\.bringToFront\(\);"),
                                    ("no card by itself under a warning", "LauncherActivity", "boolean idle()", r"&& !bannerBusy &&"),
                                    ("the update card that asks for that", "LauncherActivity", "Runnable updateLook = ", r"if \(idle\(\)\) showUpdate\(\);"),
                                    ("the music card that does", "LauncherActivity", "void musicEnded(", r"if \(!idle\(\)\) \{"),
                                    ("the news card that does", "LauncherActivity", "Runnable newsLook = ", r"if \(news != null && \(cur != home \|\| Car\.moving\(\)\)\) \{\s+news\.close\(\);[\s\S]*else if \(news == null && idle\(\) && [^;]*whatsNew\(\)\)"),
                                    ("the news card that goes with the page", "LauncherActivity", "void go(final Page p)", r"cur = p;\s+if \(news != null\) newsLook\.run\(\);"),
                                    ("a low fluid that is put away with its button only", "LauncherActivity", "void buildWarnings()", r"else if \(!button \|\| !Fluids\.one\(e\.text\)\) explain\("),
                                    ("the traction tag that leaves the names of the gauge pages alone", "LauncherActivity", "void showTag(", r"modeTag\.place\(cur == mine\.page, cur == null \? -1f : cur\.tag\)\) modeTag\.setAlpha\(0f\);\s+mine\.tag\(st != Car\.TC_ON\);"),
                                    ("the tag that goes to its place with the page", "LauncherActivity", "void go(", r"\|\| p == mine\.page \|\| old == mine\.page \|\| old == null \|\| old\.tag != p\.tag\) showTag\("),
                                    ("the tag that is not over Edit", "LauncherActivity", "boolean tagless(", r"\|\| p == mine\.page && mine\.covered\(\)"),
                                    ("the tag that looks when Edit opens and closes", "LauncherActivity", "void feed()", r"\|\| tagOff != tagless\(cur\)\) && !mode\.active\(\)"),
                                    ("the background that is smaller with 1 GB and must not show its dots", "Backdrop", "void paint(", r"pic\.getWidth\(\) == Ui\.W && pic\.getHeight\(\) == Ui\.H \? null : paint"),
                                    ("the smaller background that is an ordinary picture", "Backdrop", "Bitmap baked(", r"if \(Room\.little\) o\.inSampleSize = 2;\s+else o\.inPreferredConfig = Bitmap\.Config\.HARDWARE;"),
                                    ("the one of another strength too", "Backdrop", "Bitmap toGlass(", r"if \(Room\.little\) \{[^}]*return soft;\s+\}"),
                                    ("the clips of the traction button that keep their shape", "ModeScreen", "protected void onSizeChanged(", r"tex\.setTransform\(m\);\s+fills = ModeSize\.fills\(w, h\);"),
                                    ("the launcher that lets go when it is left", "LauncherActivity", "protected void onStop()", r"mine\.trim\(\);\s+light\(\);"),
                                    ("the memory that goes back to the radio", "LauncherActivity", "private void light()", r"Ui\.trim\(\);\s+Look\.trim\(\);[^}]*Room\.back\(\);"),
                                    ("the car pictures that go at once and not some time", "CarSpin", "Runnable gone = ", r"if \(s != null\) s\.recycle\(\);[^}]*\}[^}]*Room\.back\(\);"),
                                    ("the traction screen that leaves a job alone", "LauncherActivity", "void traction(int", r"if \(to != Car\.TC_ON && jobOn\(\)\) \{"),
                                    ("a call that makes the music quiet", "MusicGuard", "Runnable look = ", r"HeadUnit\.reversing\(\) \|\| talks\(\)\) \{\s+end\(\);"),
                                    ("a voice reply that does", "Voice", "boolean start(", r"MusicGuard\.touched\(null\);\s+if \(am != null\) am\.requestAudioFocus\("),
                                    ("a service log that writes on into the one that came back", "Keep", "static String restore(", r"into\(Prefs\.of\(c\)\.edit\(\), all\)\.commit\(\)\) \{[^}]+\}\s+(//.*\s+)?ServiceLog\.load\(Prefs\.of\(c\)\);"),
                                    ("a second copy that is always the newest", "Keep", "static void second(", r"synchronized \(copies\) \{\s+(//.*\s+)?if \(mine != copies\.get\(\)\) return;"),
                                    ("a list of the crashes that is tried again when it could not be written", "LastRun", "synchronized void write()", r"runs\.write\(\), false\);\s+dirty = false;"),
                                    ("a tap that counts for the banner it began on", "LauncherActivity", "    void build() {", r"held\[0\] = bannerToken;[\s\S]*if \(held\[0\] != bannerToken \|\| !on\[0\]\.equals\(x == null \? \"\" : x\.key\)\) return;"),
                                    ("the weather page that rests behind another app", "WeatherPage", "public void changed()", r"if \(inFront && has\(a\.cur\)\) fill\(\);"),
                                    ("messages of yesterday, and a card that says now, when the radio wakes", "LauncherActivity", "void wakeLook(", r"if \(asleep >= WAKE_OFF_MS\) \{[^}]*PhoneNotes\.woke\(\);\s+if \(notify != null\) notify\.woke\(\);"),
                                    ("a card that says how old it is", "NotifyCard", "protected void onDraw(", r"System\.currentTimeMillis\(\) - note\.at < NEW_MS \? \"now\" :"),
                                    ("a phone that goes while somebody speaks", "Voice", "boolean start(", r"if \(!PhoneLink\.send\(j, line\)\) \{\s+why = NO_PHONE;\s+break;"),
                                    ("and says so", "NotifyOver", "private void mic(", r"why\.equals\(Voice\.NO_PHONE\)[^{]*\{\s+done\(n, \"Phone not connected\"\);"),
                                    ("a full storage that is not the internet's fault", "Update", "static void install(", r"catch \(Download\.NoRoom e\) \{\s+fail\(host, \"Not enough room"),
                                    ("storm alerts that can't come, in Options", "LauncherActivity", "void stormNote()", r"Weather\.deaf\(\);\s+optionRows\.sub\(\"stormAlerts\","),
                                    ("and at once", "WeatherPage", "public void changed()", r"a\.stormNote\(\);"),
                                    ("a forecast of last night", "WeatherPage", "private void fill()", r"Weather\.trouble\(\) \|\| Weather\.old\(\)\) && Weather\.freshAt\(\) > 0"),
                                    ("a storm alert that comes over the details of another one", "WeatherPage", "WeatherAlerts.Alert top()", r"a\.cur != details \|\| !then\.contains\(x\.key\)"),
                                    ("a radar picture that can't be read", "RadarView", "private static void rain(", r"Weather\.broken\(l\.box\.key\(\), -1, p\.at\);"),
                                    ("roads that can't be read", "RadarView", "private static void lines(", r"if \(made == null\) \{[^}]*Weather\.broken\(l\.box\.key\(\), which, 0\);"),
                                    ("only real players get the right to go on", "MusicGuard", "static void met(", r"!MusicStays\.shouldPlay\(pkg, players\(\), true, film\(pkg\), system\(pkg\)\)\) return;"),
                                    ("the demo's codes, the same as on the Tech 2 pages", "CodeSort", "List<Tech2.Trouble>> read()", r"Tech2\.codes\(c\)"),
                                    ("the warnings page, when the car is not heard any more", "LauncherActivity", "Runnable tick = ", r"cur == warnings\) warnList\.look\(\);"),
                                    ("clear all, when its page is left", "LauncherActivity", "void letGo(", r"trouble\.deck\.left\(why\);"),
                                    ("a message while the phone's own screen is on", "NotifyOver", "void came(JSONObject j", r"if \(what == PhoneNotes\.POP && gate\.phoneScreen\(\)\) \{\s+what = PhoneNotes\.LIST;[\s\S]*if \(what == PhoneNotes\.LIST\) \{[^}]*return;"),
                                    ("one that waits when it comes on", "NotifyOver", "private void next()", r"if \(gate\.phoneScreen\(\)\) \{\s+queue\.clear\(\);"),
                                    ("CarPlay that was switched off with a phone on it", "ZLink", "private static void apply(", r"if \(!on\) PhoneThere\.off\(\);"),
                                    ("an app that is opened in the first seconds of a start", "MusicGuard", "private static ApplicationInfo info(", r"if \(app == null\) return null;"),
                                    ("and what it does to the sound", "MusicGuard", "static void opens(", r"if \(app == null \|\| pkg == null \|\|"),
                                    ("a player that came up while the helper was busy", "MusicGuard", "private static void allow()", r"if \(asking\) \{\s+again = true;[\s\S]*if \(again\) allow\(\);"),
                                    ("nothing of an app's own words about its crash", "MusicGuard", "private static void why(", r"MusicStays\.event\(state\.substring\(3\)\)"),
                                    ("feedback that is nowhere but on the page", "FeedbackPage", "private void out(", r"if \(waits && !kept\) \{"),
                                    ("a player that Android ended while another app was in front", "MusicGuard", "static void home()", r"np\.playerOf\(gone\) == MusicStays\.GONE;[\s\S]*seen = p != null \|\| before;"),
                                    ("the radio that ends its apps when the key goes off", "LauncherActivity", "power = new BroadcastReceiver()", r"KEY_OFF\.equals\(a\)\) \{\s+counted\(false\);\s+displayOn\(\"key off\"\);\s+MusicGuard\.keyOff\(\);"),
                                    ("a radar box that says why it is empty", "RadarView", "protected void onDraw(", r"String none = Weather\.noRadar\(\);"),
                                    ("a map without rain or roads that says so, for as much as is seen of it", "RadarView", "protected void onDraw(", r"String some = Weather\.onRadar\(w / z, h / z, shows\(\)\);"),
                                    ("a radar picture that was looked at for rain", "RadarView", "private static void rain(", r"Weather\.rain\.counted\(l\.box\.key\(\), p\.at, f\.squares\);"),
                                    ("a radar of which nothing stays unpacked when the page is left", "WeatherPage", "private void gone()", r"v\.run\(false, false\);[\s\S]*Weather\.page\(false\);\s+RadarView\.drop\(\);"),
                                    ("a button that only plays what can be played", "WeatherPage", "private void fillKeys()", r"play\.set\([^;]*, far\.plays\(\)\);"),
                                    ("a warning for whole counties that he may have left", "WeatherPage", "private void buildDetails()", r"one\.shape == null && !Weather\.asked\(\)\) return;"),
                                    ("and nothing at all when the radio sleeps", "WeatherPage", "void sleeps()", r"RadarView\.drop\(\);\s+Weather\.sleeps\(\);"),
                                    ("which it hears when the key goes off", "LauncherActivity", "power = new BroadcastReceiver()", r"ACTION_SCREEN_OFF\.equals\(a\)\) \{[^}]*if \(built\) weather\.sleeps\(\);[\s\S]*KEY_OFF\.equals\(a\)\) \{[^}]*if \(built\) weather\.sleeps\(\);"),
                                    ("a radar that gives way when Android needs memory", "LauncherActivity", "public void onTrimMemory(", r"level != TRIM_MEMORY_UI_HIDDEN && weather != null\) weather\.little\(\);"),
                                    ("a radar that waits for a job, a test and Track", "LauncherActivity", "public boolean spare()", r"deck\(cur\) == null && cur != show\.page && [\s\S]*!\(cur == mine\.page && mine\.onTrack\(\)\)[\s\S]*!MusicGuard\.memory\(LauncherActivity\.this\)\.lowMemory;"),
                                    ("a picture that is unpacked while an answer is slow", "RadarView", "void start()", r"Weather\.quick\.execute\(this\);"),
                                    ("the memory as it is when home comes up", "MusicGuard", "static void home()", r"CarLink\.parked\) return;\s+MusicStays\.Memory room = room\(app\);[\s\S]*SystemClock\.elapsedRealtime\(\), room\);"),
                                    ("and at a start before anything is loaded", "LauncherActivity", "protected void onCreate(", r"return;\s+\}\s+MusicGuard\.arrives\(this\);\s+Journal\.start\(this\);"),
                                    ("a memory card that comes with the permission too", "MusicGuard", "static boolean stillOwed(", r"== MusicStays\.MEMORY \|\| !Boolean\.TRUE\.equals\(free\(pkg\)\)"),
                                    ("a start that only waits when it could be the third crash", "LastRun", "static void look(", r"boolean wait = runs\.row\(\);[\s\S]*t\.start\(\);\s+if \(!wait\) return;\s+try \{\s+t\.join\(LOOK_MS \+ 500L\);"),
                                    ("an end nobody knows the reason of", "LastRun", "static void start(", r"if \(runs\.open\(\)\.isEmpty\(\)\) told\(e\);\s+else look\(c, e\);\s+if \(loop\)"),
                                    ("Setup for who has picked CTS-V in Android's own question", "LauncherActivity", "Runnable setupLook = ", r"!Setup\.neededLater\(LauncherActivity\.this\)\) return;\s+if \(idle\(\) && !jobOn\(\) && bannerAlert == null && !newsDue\(\)\) openSetup\(\);"),
                                    ("and it is looked for after every start", "LauncherActivity", "Runnable afterStart = ", r"h\.post\(setupLook\);[\s\S]*h\.postDelayed\(setupLook, [\s\S]*if \(newsDue\(\)\) h\.postDelayed\(newsLook, 5000L\);"),
                                    ("Setup that writes down that it is through and not closed", "Setup", "private void over()", r"^\s+finished = true;\s+keepOpen\(\);"),
                                    ("and that in one go with what is left to do", "Setup", "private void keepOpen()", r"i <= ZONE; i\+\+\) todo \|= state\[i\] != GOOD;[\s\S]*line = todo \|\| restart \? new SetupWhen\.Open\([\s\S]*restart \? LastRun\.boot\(a\) : \"\"[\s\S]*edit\(\)\.putBoolean\(DONE, true\)\.putString\(SetupWhen\.OPEN, line\)\.commit\(\)"),
                                    ("nothing that says it is through before that", "Setup", "private void wheel(String s)", r"^(?!.*DONE)[\s\S]*working = false;\s+over\(\);"),
                                    ("a restart that is over, however he did it", "Setup", "private void goOn(SetupWhen.Open open)", r"restart = open\.restarts\(LastRun\.boot\(a\)\);[\s\S]*open\.restart\.isEmpty\(\) \|\| restart \? open\.said : \"Fixed\""),
                                    ("Setup that goes on in a new launcher", "Setup", "Setup(LauncherActivity a, Host host)", r"Open\.of\(Prefs\.of\(a\)\);[\s\S]*if \(open != null && [^\n]*\) goOn\(open\);\s+else if \(CarLook\.year"),
                                    ("and looks again when he is back from one of Android's pages", "Setup", "public void onWindowFocusChanged(", r"set\(ZONE, GOOD, ZONE_NAMES\[zone\]\);\s+keepOpen\(\);"),
                                    ("Setup that is closed for good", "Setup", "void close()", r"putBoolean\(DONE, true\)\.remove\(SetupWhen\.OPEN\)"),
                                    ("a new version that opens itself", "AfterUpdate", "public void onReceive(", r"MY_PACKAGE_REPLACED\.equals\([\s\S]*!Front\.updated\(by\(c\), c\.getPackageName\(\), LauncherActivity\.now != null\)\) return;[\s\S]*startActivity\("),
                                    ("words that are true before Android asks", "Update", "static void install(final Context c, final String v, final Host host)", r"RootJob\.answers\(\) \? ITSELF : \"[^\"]*If Android asks, allow it\.\" \+ \(AfterUpdate\.comes\(c\) \? \"\" : \" Then press Home\.\"\)"),
                                    ("a car page with nothing of Setup under it", "Setup", "private void askCar()", r"rest\(INVISIBLE\);[\s\S]*removeView\(page\);\s+rest\(VISIBLE\);"),
                                    ("a run that somebody has seen says so at once", "LastRun", "static void front(", r"runs\.seen = true;\s+note\.now = true;"),
                                    ("the older pages ask for what the car said when nobody listened", "LauncherActivity", "void feed()", r"missedLook\(\);[\s\S]*missed\.now\(\"cool\", up\), intake = missed\.now\(\"intake\", up\)[\s\S]*num\(missed\.now\(\"life\", up\)"),
                                    ("and not while the pages are still being built", "LauncherActivity", "private void missedLook()", r"boolean on = built && resumed && !booting && !dark\.up\(\)"),
                                    ("and not when the launcher is behind something else", "LauncherActivity", "protected void onPause()", r"resumed = false;[\s\S]*mine\.look\(\);\s+missedLook\(\);"),
                                    ("an entry that only gets a note", "ServicePage", "private void save()", r"change\(entry, day\.equals\(dayWas\) \? null : day, miles\.said\(\)\.equals\(milesWas\) \? null :"),
                                    ("a deleted entry that could not be deleted", "ServicePage", "private void buildDone()", r"if \(ServiceLog\.remove\(entry\)\) back\(\);\s+else doneHead\.say\(ServiceLog\.wrong\(\)"),
                                    ("a copy no older version writes over", "Keep", "static String save(", r"!write\(fromThree\(\), all\)"),
                                    ("a warning to stop the engine that ends a test and a job", "LauncherActivity", "void showStop(", r"\bJob\.yield\("),
                                    ("a box that turns up after the cable", "CarLink", "private String readUntilLost(", r"if \(!withBox && Sender\.nothingOn\(\) && turnedUp\(\)\) return "),
                                    ("a box that says nothing, and the cable that is taken then", "CarLink", "private void listen(final BusAdapter a", r"if \(withBox && why\.startsWith\(Deaf\.SILENT\)\) dumb = name;"),
                                    ("a cable that hears nothing with the key on", "CarLink", "private String readUntilLost(", r"deaf\.over\(now, any, quiet, talking\(now\), !withBox\);\s+if \(over != null\) return "),
                                    ("the oil alarm without an engine speed from before the key", "CarLink", "private static void heard(int[] f, boolean mine)", r"OilWatch\.look\(car\);"),
                                    ("the warnings of before, when the key is off", "CarLink", "private static void closed(", r"car\.forget\(\);\s+if \(parked \|\| why\.equals\(SLEPT\)\) \{\s+warningsOver\(\);"),
                                    ("the warnings of before, when the radio says a new key", "CarLink", "static void power(Context c", r"if \(on && parked\) \{\s+Sender\.newKey\(\);\s+warningsOver\(\);"),
                                    ("the warnings of before, after a restart", "CarLink", "private static void init(Context c)", r"warningsNoted\(all\.get\(\"warnOn\"\)\);"),
                                    ("the warnings of before, when the radio has ended the launcher with the key off", "CarLink", "private static void warningsNoted(", r"if \(LastRun\.byKey\(\)\) \{\s+noteWarnings\(\);\s+return;[\s\S]*car\.stood\("),
                                    ("the end of that run", "LastRun", "static void start(", r"byKey = e != null && e\.kind == Runs\.KEY;"),
                                    ("the warnings of before, when nothing of them was on the screen", "CarLink", "public void warningsKept(", r"noteWarnings\(\);"),
                                    ("the airbag light that nobody has heard, before the car's next word is looked at", "CarLink", "private static void heard(int[] f, boolean mine)", r"Sender\.missed\(car\);\s+String name = mine \? null : car\.frame\(f, now\);"),
                                    ("and its computer that is asked then", "CarLink", "public void airBagUnsure(", r"Codes\.airBag\(\);"),
                                    ("the key for the amplifier, also when the car had to be asked for it", "CarLink", "public void key(", r"Amp\.key\(position\);"),
                                    ("the warnings of before, in the list", "CarLink", "public void warningBefore(", r"Warn\.list\(text, \"was on at \" \+ Warn\.clock\("),
                                    ("the USB power only goes when the key is still off", "CarLink", "static void power(Context c", r"\"usboff\", \"sleep 2\\n\" \+ head \+ PhoneThere\.DETACH \+ \"sleep 1\\n"),
                                    ("the voltage of now in the warning about it", "CarLink", "static void fill()", r"if \(car\.batteryLow\(\) && Warn\.on\(Warn\.BATTERY_LOW\)\)"),
                                    ("no warnings, and nobody hears the car", "WarnPage", "private static boolean deaf()", r"!Car\.demoNow\(\) && !CarLink\.talking\(\)"),
                                    ("no warnings, and the car goes away while the page is open", "LauncherActivity", "final Runnable tick = new Runnable()", r"if \(built && cur == warnings\) warnList\.look\(\);"),
                                    ("the last letter of a pill, which a clipped row of the same color cuts", "Widgets", "static final class Pill extends View", r"tp\.setColor\(beside\("),
                                    ("a cable that Android has not allowed", "Setup", "private final Runnable cable = new Runnable()", r"CarLink\.notAllowed\(\) \?"),
                                    ("the amplifier when something begins to play", "NowPlaying", "private void choose()", r"if \(playing != was\) Amp\.music\(playing\);"),
                                    ("the card for a stuck amplifier", "LauncherActivity", "void checkAmp()", r"Front\.turn\(Front\.AMP, [\s\S]*Amp\.steps\(\), \"Got it\""),
                                    ("the button back on that card, before another one is up", "LauncherActivity", "private boolean info(boolean large, boolean warns", r"infoCard = null;\s+nameCard = under;[\s\S]*if \(ampShown\) \{\s+ampShown = false;\s+ampAcked = Warn\.on\(Warn\.AMP\);"),
                                    ("the codes that are read for a warning, and what may have begun since", "LauncherActivity", "private final Runnable readBrakes = ", r"if \(jobOn\(\) \|\| Codes\.taken\(\)\) \{\s+h\.postDelayed\(this, 2000L\);\s+return;\s+\}[\s\S]*trouble\.read\(\);"),
                                    ("the radio's own home screen: what the switch says is what is asked for", "LauncherActivity", "private void homeAsked(boolean on)", r"if \(!on && !Setup\.isHome\(this\)\) \{[\s\S]*HomeGuard\.set\(this, on\);"),
                                    ("the name in a report that does not lie over the words above it", "ReportCard", "ReportCard(LauncherActivity act, Runnable onClosed)", r"addView\(said, Ui\.at\(148f, 92f, 728f, 96f\)\);\s+name = new Parts\.Name\(a, this, this, 148f, 203f, 728f, 42f,"),
                                    ("a new key for owners with the cable alone", "CarLink", "static void power(Context c", r"if \(on && parked\) Sender\.newKey\(\);\s+parked = !on;"),
                                    ("the plain lines, once with each key", "Sender", "static void newKey()", r"Warn\.newKey\(\);\s+Amp\.newKey\(\);"),
                                    ("another choice for the start, and how the last one went", "TractionPage", "public void on(int i)", r"AtStart\.picks\(\);"),
                                    ("the test of the reverse lamps that is not taken for reverse", "Deck", "private final Runnable look = ", r"HeadUnit\.reversing\(\) && !Trial\.reverses\(\)\) s\.calm\("),
                                    ("the motors that rest when the launcher begins", "CarLink", "static void init(", r"\bRest\.begun\("),
                                    ("the reader that hears the car itself", "CarLink", "public void frame(final int[] f)", r"boolean mine = Sender\.echo\(f\);[\s\S]*if \(!mine\) Ear\.heard\(f, .*\s+post\("),
                                    ("a lowest and a highest that go on behind another app", "CarLink", "private static void heard(", r"if \(!mine && key == Signals\.RPM\) GaugeFeed\.past\(car\.rpmShown\(\), now\);"),
                                    ("a drive that ends with the key, and not with the cable", "CarLink", "static void power(Context c", r"if \(!on\) \{\s+KeyOff\.radio\(!switchedOff\);\s+GaugePast\.left\(\);"),
                                    ("or with the radio's sleep", "CarLink", "private static void closed(", r"if \(parked \|\| why\.equals\(SLEPT\)\) \{[^}]*GaugePast\.left\(\);\s+\}"),
                                    ("or with the car's own word, whatever is in front", "CarLink", "private static void heard(", r"if \(car\.engineOff\(\)\) GaugePast\.left\(\);"),
                                    ("running lights nobody knows once the cable is gone", "CarLink", "private static void closed(", r"Drl\.forget\(Same\.NO_CAR\);"),
                                    ("or the car asleep", "CarLink", "private static void quiet()", r"Sender\.quiet\(\);[\s\S]*Drl\.forget\(Sender\.why\(\)\);"),
                                    ("the vehicle settings that follow the car while they are open", "LauncherActivity", "void feed()", r"if \(cur == settings && setTab == 1\) \{\s+fillOil\(\);\s+Drl\.look\(\);"),
                                    ("the line under Performance that knows the warnings and the transmission", "LauncherActivity", "void feed()", r"Car\.level\(Car\.TRANS, Car\.transF\)[\s\S]*Warn\.count\(\);[\s\S]*Limits\.line\(on, worst, Car\.rpm, known\)"),
                                    ("a run on the Track page that belongs to one drive", "TrackPage", "void feed(", r"run\.started\(GaugePast\.started\(\), GaugePast\.rested\(\)\);\s+run\.heard\("),
                                    ("a radio that may not dim, and says so", "LauncherActivity", "void settingsTab(", r"Dim\.can\(this\) \? \"\" : SettingsRows\.NIGHT_NOT"),
                                    ("a radio without the helper, and the row that says so", "LauncherActivity", "private RootJob.Done helped(", r"state == null \? HeadUnit\.helpNot\(LauncherActivity\.this\) : \"\"[\s\S]*restartLabel\(\"Restart\"\);\s+else fillSound\(\);"),
                                    ("the restart that asks it", "LauncherActivity", "private void restartNow()", r"\"Settings restart\", 4000L, helped\(systemRows, \"restart\"\)\)"),
                                    ("the phone that leaves a job and an update alone", "PhoneHost", "public String front(", r"if \(Update\.installing \|\| a\.jobOn\(\)\) return PhoneCar\.JOB;"),
                                    ("the phone that knows when Android blocks the map", "PhoneHost", "public String front(", r"Front\.behind\(Build\.VERSION\.SDK_INT, a\.started\) && !Settings\.canDrawOverlays\(a\)")):
        if not re.search(how, body(src[name], begins)):
            sys.exit("Not connected any more: " + what)
    # the page after three crashes comes up without anything that may be what crashes; only a tap touches it
    if re.search(r"\b(Prefs|CarLook|Update|Feedback\.name|Report\.about|Ui)\b[.(]", body(src["SafeActivity"], "protected void onCreate(")):
        sys.exit("The page after three crashes needs the settings before it is there")
    # a thread is named in a report only when nobody can be called like that
    threads = re.compile(re.search(r'Pattern THREADS = Pattern\.compile\((.*?)\);', src["Scrub"], re.S).group(1).replace('"\n            + "', "").strip('"').replace("\\\\", "\\"))
    ours = [n for t in src.values() for n in re.findall(r'new (?:Handler)?Thread\("([^"]+)"', t)] + re.findall(r'extends Thread .*?super\("([^"]+)"', src["CarLink"], re.S)
    strange = [n for n in ours if not threads.fullmatch(n)]
    if strange or len(ours) < 15:
        sys.exit("Threads the crash log does not name (Scrub.THREADS): " + ", ".join(strange))
    # what changes all the time on the road stays out of the large file; the key takes it there
    for text in (src["Trip"], src["Miles"], body(src["CarLink"], "float kept(")):
        if ".edit()" in text or "Prefs." in text:
            sys.exit("What the car counts is written past Counters")
    power = body(src["LauncherActivity"], "power = new BroadcastReceiver()")
    for what, text, how in (("the key goes off", power, r"HeadUnit\.KEY_OFF\.equals\(a\)\) \{\s+counted\(false\);"), ("the screen goes off", power, r"ACTION_SCREEN_OFF\.equals\(a\)\) \{\s+counted\(false\);"),
                            ("before Go back", src["LauncherActivity"], r"if \(!counted\(true\)\) \{\s+supSaid = FULL;\s+fillSupport\(\);\s+return;\s+\}\s+Update\.goBack\("), ("before a copy", src["LauncherActivity"], r"String wrong = !counted\(true\) \? FULL : restore \?"),
                            ("the car goes to sleep", body(src["CarLink"], "void quiet()"), r"\bsettle\(\);"), ("the cable is gone", body(src["CarLink"], "void closed("), r"\bsettle\(\);")):
        if not re.search(how, text):
            sys.exit("The trips and the odometer are not written down when: " + what)
    # the book of the Tech 2 has 900 values: nobody reads it before somebody looks at them
    if re.search(r"\b(mine|Tech2|Book)\.", body(src["LauncherActivity"], "final Runnable afterStart = ")):
        sys.exit("The Tech 2 book is read at every start")
    for name, text in src.items():
        if name not in ("GaugePage", "Tech2") and re.search(r"\bBook\.of\(|\bTech2\.read\(", text):
            sys.exit(name + " reads the Tech 2 book by itself")


def boxes():
    """Ui.at() has the margins of a wide screen in it. In a box that was put somewhere with it they would count twice: what stands there goes to the right and is cut off."""
    src = {os.path.basename(f)[:-5]: open(f, encoding="utf-8").read() for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java"))}
    # views that hold others, by their class
    holds = set(n for text in src.values() for n in re.findall(r"class (\w+) extends (?:android\.widget\.)?FrameLayout\b", text))
    seen, inside = 0, set()
    for name, text in src.items():
        typed = dict((v, t) for t, v in re.findall(r"\b(\w+)(?:\[\])? (\w+)(?: =|;|,)", text))
        inner = set()
        for box, what in re.findall(r"(\w+(?:\.v)?)\.addView\(([\w.]+)(?:\[\w+\])?(?: = new \w+\([^;]*?\))?, Ui\.at\(", text):
            seen += 1
            inner.add(what)
            if typed.get(what) in holds:
                inside.add(typed[what])
        more = True
        while more:
            found = set(w for b in inner for w in re.findall(r"(?<![\w.])" + re.escape(b) + r"\.addView\((\w+)[,)]", text)) - inner
            inner |= found
            more = bool(found)
        for b in inner:
            for bad in (r"(?<![\w.])%s\.addView\([^;]*\bUi\.at\(", r"(?<![\w.])%s\.addView\(a\.textAt\(", r"(?<!in\()a\.pillIn\(%s,", r"(?<![\w.])%s\.setLayoutParams\(Ui\.at\("):
                # what is put on a page and then on another place of the same page stays where it is
                m = re.search(bad % re.escape(b), text)
                if m and not (bad.endswith(r"setLayoutParams\(Ui\.at\(") and not re.search(r"(?<![\w.])(%s)\.addView\(%s[,)]" % ("|".join(map(re.escape, inner)), re.escape(b)), text)):
                    sys.exit("%s: in the box %s the margins of the screen count twice: %s" % (name, b, m.group(0)))
    for name, text in src.items():
        for c in inside:
            m = re.search(r"class " + c + r" extends (?:android\.widget\.)?FrameLayout\b", text)
            if m and re.search(r"(?<![\w.])addView\([^;]*\bUi\.at\(", body(text, m.group(0))):
                sys.exit("%s: %s stands at a place of its own, and in it the margins of the screen count twice" % (name, c))
    # a place on the glass, and a window that has to be as high as what stands in it
    for what, name, how in (("the touches beside the fans", "FanPanel", r"e\.getX\(\) < Ui\.ox \+ FanPanel\.X \* Ui\.s"),
                            ("the window of a warning over another app", "WarnOver", r"window\(Ui\.px\(TALL\) \+ margin,")):
        if not re.search(how, src[name]):
            sys.exit("The margins of a wider or higher screen are left out: " + what)
    if seen < 80 or not inside:
        sys.exit("Only %d places found where something is put on a page: the look at them does not work any more" % seen)


def once():
    """What only one place may do. Two parts that both do it look fine alone, and the last one wins."""
    text = "\n".join(open(f, encoding="utf-8").read() for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java")))
    for what, how in (("Who hears of the service log", r"\bServiceLog\.onChange = new"), ("Who hears of the codes", r"\bCodes\.onChange = new"),
                      ("Who hears of the car's year", r"\bThisCar\.onChange = new")):
        n = len(re.findall(how, text))
        if n != 1:
            sys.exit("%s: %d places in the source set it, not one" % (what, n))


def quick():
    """What was measured as too much for a slow radio and is not visible on any page: that it does not come back."""
    src = {os.path.basename(f)[:-5]: open(f, encoding="utf-8").read() for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java"))}
    for what, name, begins, how in (("the bus log that is only written while it is on the glass", "LauncherActivity", "    void build() {", r"BusLog\.onChange = [\s\S]*if \(cur == buslog\) refreshLog\(\);"),
                                    ("and that is there when it is opened", "LauncherActivity", "void go(", r"if \(p == buslog\) \{[^}]*refreshLog\(\);"),
                                    ("the words of the Performance page that stay as they are", "LauncherActivity", "void feed()", r"put\(perfIntake, [\s\S]*put\(perfBatt, [\s\S]*put\(perfLat, [\s\S]*put\(perfLine, "),
                                    ("the apps that are read after the start", "LauncherActivity", "protected void onCreate(", r"h\.postDelayed\(appsSoon, \d+\);"),
                                    ("and at once when somebody opens them", "LauncherActivity", "void go(", r"if \(p == apps\) loadApps\(null\);"),
                                    ("the Phone button asks when nobody knows the app", "LauncherActivity", "void build()", r"i == 4\) openApp\(AppButton\.PHONE\);"),
                                    ("the Radio button too", "LauncherActivity", "void openIcon(", r"openApp\(AppButton\.RADIO\);"),
                                    ("and CarPlay / Auto", "LauncherActivity", "void openMapButton(", r"openApp\(AppButton\.CARPLAY\);"),
                                    ("it looks once more, and then it asks: no button ends with only a message", "LauncherActivity", "void openApp(", r"loadApps\([\s\S]*!opened\(b\)\) music\.ask\(b, from\);"),
                                    ("ZLink and its steps only when it is ZLink", "LauncherActivity", "private boolean opened(", r"pkg\.equals\(ZLink\.PKG\)\) openZLink\(\);"),
                                    ("a report says what the three buttons open", "Report", "static String about(", r"AppPage\.report\(c\)"),
                                    ("the font that is ready before the pages", "LauncherActivity", "protected void onCreate(", r"Ui\.ahead\(this\);[\s\S]*setContentView\("),
                                    ("the launcher that is translated after an update", "LauncherActivity", "Runnable afterStart = ", r"Whole\.soon\(a\);"),
                                    ("and not again once Android has said no", "Whole", "private static void begin(", r"public void run\(\) \{[^{]*>= MOST\) return;\s+if \(Car\.moving"),
                                    ("nor for ever when it says nothing", "Whole", "private static void ask(", r"if \(!p\.waitFor\(LONGEST_MIN, TimeUnit\.MINUTES\)\) \{[\s\S]*getInputStream\(\)\.read\(b\)"),
                                    ("and not on the road", "Whole", "private static void begin(", r"if \(Car\.moving\(\) \|\| Update\.installing\) \{\s+h\.postDelayed\(this, "),
                                    ("the car pictures that are not read on the way to another page", "CarSpin", "private void readAll()", r"loader\.postDelayed\(rest, 1500\);"),
                                    ("nor after somebody has gone on", "CarSpin", "protected void onVisibilityChanged(", r"if \(rest != null && !begun\) loader\.removeCallbacks\(rest\);\s+if \(seen\) \{"),
                                    ("but at once for a finger", "CarSpin", "private void hurry()", r"if \(rest == null\) return;\s+loader\.removeCallbacks\(rest\);\s+loader\.post\(rest\);"),
                                    ("the song that is not drawn again every second", "NowPlaying", "private void choose()", r"if \(!other && there && playing == played\) return;\s+invalidate\(\);"),
                                    ("a hand that rests until it has gone a pixel", "GaugeBoard", "class Hand extends", r"next\.in\(g\.rest\(\)\);"),
                                    ("the two on the Performance page too", "Gauges", "protected void onDraw(", r"if \(rest >= 0L\) next\.in\(rest\);")):
        if not re.search(how, body(src[name], begins)):
            sys.exit("Slow again: " + what)
    # each of them is worked out by Android when it is first needed: the ones of the start belong into the list that another thread goes through
    first = re.search(r"int\[\] FIRST = \{([^}]*)\};", src["Ui"])
    if not first or len(first.group(1).split(",")) < 20 or len(first.group(1).split(",")) % 2:
        sys.exit("Slow again: the weights of the font for the start")


def logs():
    """Every word a log line begins with may go into a report, or stays out of it on purpose: a new one is neither until somebody has thought about it."""
    src = {os.path.basename(f)[:-5]: open(f, encoding="utf-8").read() for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java"))}
    words = "".join(re.findall(r'"([^"]*)"', re.search(r"Pattern MAY = Pattern.compile\((.*?)\);", src["Scrub"], re.S).group(1))).replace("\\\\", "\\")
    may, out = re.compile(words), re.compile("(" + re.search(r'LEFT_OUT = "([^"]*)"', src["Scrub"]).group(1) + ")")
    seen, new = 0, []
    for name, text in src.items():
        for said in re.findall(r"Journal\.(?:note|warn)\(\s*(?:String\.format\(Locale\.US,\s*)?\"([^\"]*)\"", text) + [n + ":" for n in re.findall(r"RootJob\.(?:run|install)\(\w+,\s*\"(\w+)\"", text)]:
            seen += 1
            if not may.match(said) and not out.match(said):
                new.append(name + ": " + said)
    if new or seen < 100:
        sys.exit("Log lines nobody has decided about (Scrub.MAY or Scrub.LEFT_OUT): " + "; ".join(sorted(set(new))))
    print("log lines: %d, each one may go into a report or is left out on purpose" % seen)


def wording():
    """One thing is said in one way, in both apps: the old ways do not come back, and the sentences of Same stand nowhere else."""
    old = {"Same.PARKED": r"[Oo]nly while (it is |the car is )?parked|[Oo]nly while the car stands still\.?$", "Same.NO_CAR": r"[Cc]ar is not connected( yet)?\.?$|Car not connected|Is the car connected",
           "Same.NO_ANSWER": r"No answer from the car|The car (didn't|did not) answer|The computer did not answer", "Tell me": r"\b[Tt]ell us\b|let us know", "Tap again": r"^Confirm$",
           "OK, got it": r"Acknowledge", "Left rear": r"[Rr]ear (left|right)\b", "radio": r"this unit|[Hh]ead unit", "Turn on your headlights": r"the headlamps", "62%": r"\d %(?!0)", "airbag": r"\b[Aa]ir bag", "Reading...": r"\w \.\.\."}
    here = [m for m in re.findall(r'"([^"]*)"', open(os.path.join(HERE, "src", "ctsv", "dash", "Same.java"), encoding="utf-8").read())]
    bad = []
    for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java")) + glob.glob(os.path.join(HERE, "phone", "src", "ctsv", "notify", "*.java")):
        name = os.path.basename(f)
        # the phone's Words knows the old ways on purpose, for radios with an older version
        if name in ("Same.java", "Words.java", "Scrub.java"):
            continue
        for line in open(f, encoding="utf-8"):
            if line.lstrip().startswith(("//", "*", "/*")) or re.search(r"Journal\.|Log\.", line):
                continue
            for said in re.findall(r'"((?:[^"\\]|\\.)*)"', line):
                bad += ["%s: \"%s\", say it with %s" % (name, said, better) for better, how in old.items() if re.search(how, said)]
                bad += ["%s: \"%s\" stands in Same" % (name, said) for h in here if said == h]
    if bad:
        sys.exit("One thing said in two ways:\n  " + "\n  ".join(bad))


def power():
    """The radio may lose its power in any second, and stand in 2018 afterwards."""
    src = {os.path.basename(f)[:-5]: open(f, encoding="utf-8").read() for f in glob.glob(os.path.join(HERE, "src", "ctsv", "dash", "*.java"))}
    # a file that gets its name in the end is on the storage before that. Without it the name is there after a power cut and the file is empty
    for name, text in src.items():
        for m in re.finditer(r"new (?:java\.io\.)?FileOutputStream\((?!file, true)", text):
            if ".getFD().sync()" not in text[m.end():m.end() + 1700] and (name, text[m.end():text.index(")", m.end())]) not in UNSAFE:
                sys.exit("%s writes a file that may be empty after a power cut: %s" % (name, text[m.start():text.index(";", m.start())]))
    # the radio's own clock is for Today, which knows when it is wrong. These have looked at it themselves
    for name, text in src.items():
        n = len(re.findall(r"System\.currentTimeMillis\(\)|new (?:java\.util\.)?Date\(\)", text))
        if n > CLOCKS.get(name, 0):
            sys.exit("%s asks the radio's clock %d times, not %d: it may stand in 2018, see Today" % (name, n, CLOCKS.get(name, 0)))
    for what, name, begins, how in (("the settings file that is whole, before Android takes the old one", "Prefs", "private static Context early(", r"looked\.add\(name\) && AfterCut\.newer\(file\)\)[\s\S]*moveSharedPreferencesFrom"),
                                    ("settings that go to the storage when the key goes off", "LauncherActivity", "power = new BroadcastReceiver()", r"KEY_OFF\.equals\(a\)\) \{\s+counted\(false\);[^}]*Prefs\.hurry\(c\);[^}]*Keep\.second\(c\);"),
                                    ("and when only the screen does", "LauncherActivity", "power = new BroadcastReceiver()", r"ACTION_SCREEN_OFF\.equals\(a\)\) \{\s+counted\(false\);[^}]*Prefs\.hurry\(c\);[^}]*Keep\.second\(c\);"),
                                    ("the settings before the small file", "Prefs", "static void hurry(", r"surely\(settings, \"settings\"\);\s+surely\(counters, "),
                                    ("and once more when the storage did not take them", "Prefs", "private static void surely(", r"if \(!sp\.edit\(\)\.commit\(\) && !sp\.edit\(\)\.commit\(\)\) Journal\.warn\("),
                                    ("and not by the screen's thread", "Prefs", "static void hurry(", r"new Thread\("),
                                    ("restored settings that a power cut says nothing against", "Keep", "static void guard(", r"AfterCut\.again\(old\(m\), LastRun\.boot\(early\)\)"),
                                    ("the trips after the second copy was needed", "Keep", "static void ready(", r"Counters\.asLast\(all, Prefs\.counters\(early\)\.getAll\(\)\)"),
                                    ("a recording that goes to the storage while it runs", "Tech2Watch", "long look()", r"if \(tape\.keep\(\)\) Keep\.soFar\(name, tape\.rows\(\)\);"),
                                    ("a part of a recording that comes late", "Keep", "static void soFar(", r"int part = order\.part\(\);\s+new Thread\([\s\S]*synchronized \(order\) \{\s+if \(order\.late\(name, part\)\) return;"),
                                    ("and the end of it", "Keep", "static String table(", r"synchronized \(order\) \{\s+order\.end\(name\);"),
                                    ("the clock that is asked for as long as the date is wrong", "Clock", "private static void look(", r"i < TRIES \|\| !Today\.known\(\)"),
                                    ("the date from the satellites", "Gps", "static void start(", r"if \(!Today\.known\(\)\) Clock\.gps\("),
                                    ("a phone that is not muted for years", "PhoneNotes", "private static long muteLeft()", r"Today\.ahead\(muteUntil\(\), MUTE_MOST\)"),
                                    ("messages that are not thrown away by a wrong date", "PhoneNotes", "private static void dropOld()", r"^[^;]*if \(!Today\.known\(\)\) return;"),
                                    ("recordings that are not thrown away by one", "BusLog", "private static void tidy(", r"Today\.tooMany\(all, FILES_KEPT\)")):
        if not re.search(how, body(src[name], begins)):
            sys.exit("Not so any more after a power cut: " + what)
    # between the look at a file and the moment Android has it nobody else may ask for it: Android would take the old one
    if len(re.findall(r"static synchronized SharedPreferences (?:of|owed|counters)\(", src["Prefs"])) != 3 or len(re.findall(r"getSharedPreferences\(", src["Prefs"])) != 3:
        sys.exit("Not so any more after a power cut: one lock for a settings file, until Android has it")


# written and used up in the same run; the roads of the radar carry a sum, and a broken file is as if it had never been there
UNSAFE = {("RootJob", "f"), ("RootJob", "script"), ("MapFiles", "part")}
# how often each of them asks the radio's own clock: MapFiles only for which map was looked at last, NotifyCard for the word "now"
CLOCKS = {"BusLog": 1, "CarLink": 3, "Clock": 2, "Falls": 1, "Journal": 1, "LastRun": 1, "LauncherActivity": 4, "MapFiles": 1, "MusicGuard": 1, "NotifyCard": 1, "PhoneNote": 2, "Today": 1, "TroublePage": 1, "Update": 4}


colors()
settings()
power()
drawing()
fades()
gauges()
once()
quick()
boxes()
joined()
logs()
wording()
shutil.rmtree(OUT, ignore_errors=True)
os.makedirs(OUT)
sources = [os.path.join(HERE, "src", "ctsv", "dash", n + ".java") for n in REAL]
sources += [os.path.join(HERE, "phone", "src", "ctsv", "notify", n + ".java") for n in PHONE]
for folder in ("fake", "src"):
    sources += glob.glob(os.path.join(HERE, "test", folder, "**", "*.java"), recursive=True)
jar = android_jar()
compile_to(OUT, sources)
# the gauge pages themselves: the real ones, on a screen that is only a picture here
screens = OUT + "-screens"
shutil.rmtree(screens, ignore_errors=True)
os.makedirs(screens)
sources = [os.path.join(HERE, "src", "ctsv", "dash", n + ".java") for n in REAL + SCREENS if n not in ("PhoneCar", "PhoneLink", "Wire", "MapPlace")]
sources += [os.path.join(HERE, "test", "src", "ctsv", "dash", n + ".java") for n in ("Rig", "FakePrefs", "Says")]
for folder in ("fake", "screen"):
    sources += glob.glob(os.path.join(HERE, "test", folder, "**", "*.java"), recursive=True)
compile_to(screens, sources)
# they have nothing to do with each other, so they run side by side
halves = [("The car", OUT, "Tests", ["car"] + sys.argv[1:]), ("The pages", screens, "ScreenTests", []), ("The phone app", OUT, "Tests", ["phone"])]
if sys.argv[1:] == ["pages"]:
    halves = halves[1:2]
running = [(name, subprocess.Popen(["java", "-Djava.awt.headless=true", "-Dassets=" + os.path.join(HERE, "assets"), "-cp", where + os.pathsep + jar, "ctsv.dash." + main] + words, stdout=subprocess.PIPE,
                                   stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")) for name, where, main, words in halves]
wrong = 0
sys.stdout.reconfigure(errors="replace")
for name, p in running:
    print(name + ":\n" + p.communicate()[0], flush=True)
    wrong |= p.returncode
sys.exit(1 if wrong else 0)
