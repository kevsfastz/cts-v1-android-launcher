package ctsv.dash;

import java.util.regex.Pattern;

/**
 * What may leave the radio in a problem report: only log lines about the launcher and the car's connection, and nothing in
 * them that tells who or where somebody is. No Android in here, so the tests can play it.
 */
final class Scrub {
    private Scrub() {
    }

    /** the subjects a log line may have. test.py looks whether every word the source logs with is in here or in LEFT_OUT. */
    private static final Pattern MAY = Pattern.compile("(launcher|crash|car|box|head unit|usb|send|setup|helper|update|radio|wheel|codes|drl|car menu|car color|dim|dark|clock|"
            + "camera|reverse|allow|home|light show|traction|car test|car controls|at start|stay on|oil|settings|mode screen|spin picture|open picture|"
            + "job|test|fans|engine|asks|tech 2|gauges|book|picture of the car|bus log|recording|report|c2|asset|backdrop|keeping the backdrop|reading the kept backdrop|start-up|"
            + "moving the settings file|warning|stop-engine|audiowake|goback|music|musicwhy|reboot|storage|usboff|usbon|usbreset|zlink)\\b.*");
    /**
     * These stay on the radio on purpose. phone, voice: who wrote or called, and what. now playing: what he listens to. map, exit google
     * nav, gps: where he goes. weather: where he is. start, warm, audio: which apps he has, and an intent can hold a number. addon: somebody's own.
     */
    static final String LEFT_OUT = "phone|voice|now playing|map|exit google nav|gps|weather|start |warm|audio|addon";
    private static final Pattern TIME = Pattern.compile("\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3}  (PROBLEM )?");
    private static final Pattern[] OUT = {
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+"),                         // mail address
            Pattern.compile("\\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\\b"),            // network card, Bluetooth
            Pattern.compile("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b"),                         // network address
            Pattern.compile("\\b[A-HJ-NPR-Za-hj-npr-z0-9]{17}\\b"),                      // VIN
            Pattern.compile("\\b(?:[0-9A-Fa-f]{1,4}:){3,7}[0-9A-Fa-f]{0,4}\\b"),       // network address, the long kind
            Pattern.compile("-?\\b\\d{1,3}\\.\\d{3,}\\s*[,/ ]\\s*-?\\d{1,3}\\.\\d{3,}\\b"),  // a place, both numbers
            Pattern.compile("-?\\b\\d{1,3}\\.\\d{4,}\\b"),                               // a place
            Pattern.compile("(?<![0-9A-F]{2} )\\+?\\b\\d[\\d ()-]{7,}\\d\\b(?!:)"),   // phone number, not the car's own bytes
            Pattern.compile("(?<=/)(?:storage|sdcard|data/media)/[^\\s,;]*")};           // file names

    /** Is this one of the lines that may be sent at all? What stands in it is still to be looked at: line() does that. */
    static boolean may(String l) {
        java.util.regex.Matcher t = TIME.matcher(l);
        return t.lookingAt() && MAY.matcher(l.substring(t.end())).matches();
    }

    /** The line as it may be sent, or null. */
    static String line(String l) {
        java.util.regex.Matcher t = TIME.matcher(l);
        if (!t.lookingAt()) return null;
        String said = l.substring(t.end());
        return MAY.matcher(said).matches() ? l.substring(0, t.end()) + text(said) : null;
    }

    /** What a radio's own setting may show of itself: a switch, a small number, a version. */
    private static final Pattern PLAIN = Pattern.compile("|true|false|yes|no|on|off|running|stopped|-?\\d{1,4}|[vV]?\\d{1,3}(\\.\\d{1,3}){1,2}");
    /** a small number can still be somebody's: a PIN, the end of a serial number */
    private static final Pattern WHOSE = Pattern.compile("(?i).*(serial|imei|meid|iccid|uuid|guid|\\bmac|addr|user|owner|phone|tel|name|pass|pwd|\\bpin|key|token|code|licen|ssid|account|mail|vin|id)\\b.*|(?i).*(\\.|_)(sn|id)$");

    /** One of them for a report: the name, and the value only when it can't tell anything about the owner. */
    static String setting(String name, String value) {
        return name + (PLAIN.matcher(value).matches() && !WHOSE.matcher(name).matches() ? " = " + value : " (" + value.length() + " characters)");
    }

    private static final Pattern QUOTED = Pattern.compile("\"[^\"]*\"|(?<!\\w)'[^']*'(?!\\w)|\u201c[^\u201d]*\u201d|`[^`]*`"), CODE = Pattern.compile("\\b(java|javax|android|dalvik|libcore|sun|ctsv|org\\.json)\\.[A-Za-z]"),
            VALUE = Pattern.compile("\\bValue .*?( at \\S+)? of type "), PIECE = Pattern.compile("( at character \\d+) of .*"),
            PATH_FAILED = Pattern.compile("\\S*[/\\\\].*(: \\w+ failed: .*)$"), PATH_WHY = Pattern.compile("\\S*[/\\\\].*(\\s\\([A-Z][^()/\\\\]*\\))$"), PATH = Pattern.compile("\\S*[/\\\\].*"),
            TWO_NAMES = Pattern.compile("(?!Permission Denial|No )\\b\\p{Lu}\\p{Ll}+(?: \\p{Lu}[\\p{L}'.-]*)+");

    /**
     * What an exception says of itself. A lot of it is Android's own words, and they are what helps; but a file, an address, a name or
     * half a message can be in it. So what stands in quotes stays only when it is code, and of a file or an address only why it failed.
     */
    static String error(String s) {
        int end = s.indexOf('\n');
        if (end >= 0) s = s.substring(0, end);
        if (s.length() > 600) s = s.substring(0, 600);
        java.util.regex.Matcher q = QUOTED.matcher(s);
        StringBuffer b = new StringBuffer();
        while (q.find()) q.appendReplacement(b, java.util.regex.Matcher.quoteReplacement(CODE.matcher(q.group()).find() && q.group().indexOf('/') < 0 ? q.group() : "..."));
        q.appendTail(b);
        s = b.toString().replaceAll("\\{.*\\}", "{...}");
        s = VALUE.matcher(s).replaceAll("Value ... of type ");
        s = PIECE.matcher(s).replaceAll("$1 of ...");
        s = PATH_FAILED.matcher(s).replaceAll("...$1");
        s = PATH_WHY.matcher(s).replaceAll("...$1");
        s = PATH.matcher(s).replaceAll("...");
        s = TWO_NAMES.matcher(s).replaceAll("...");
        // the number of an object looks like a mail address, and says nothing
        s = s.replaceAll("([\\w$]+)@[0-9a-f]{3,8}(?![\\w.])", "$1");
        s = text(s).trim();
        return s.length() > 300 ? s.substring(0, 300) : s;
    }

    /** What Android, Java and the network say, as far as it helps: from their beginning, and nothing behind it. A word that is not theirs can be a name. */
    private static final Pattern KNOWN = Pattern.compile("(?:" + String.join("|",
            "Attempt to [\\w ]+(?:'[^']*'|\\.\\.\\.)?(?: on a null (?:object reference|array))?",
            // numbers, and the words around them
            "(?i:(?>length|index|size|begin|end|start|count|regionStart|regionLength|position|limit|offset|toIndex|fromIndex|out of range|out of bounds|for|string|invalid|is|bytes?|zero|capacity|radius|width|height|must be|x|y|[-\\d=:;,<>+(). ])){6,}(?![\\p{L}\\p{N}])",
            "Can't (?:create handler inside|toast on a) thread that has(?:n't| not) called Looper\\.prepare\\(\\)",
            "Only the original thread that created a view hierarchy can touch its views\\.",
            "Failed to allocate a \\d+ byte allocation with \\d+ free bytes and \\d+[KMG]?B until OOM",
            "divide by zero", "Java heap space", "stack size \\d+[KM]B", "pthread_create \\([\\w ]{1,20}\\) failed: Try again", "Could not allocate JNI Env",
            "Canvas: trying to (?:use a recycled bitmap(?: android\\.graphics\\.Bitmap)?|draw too large ?\\(\\d+ ?bytes\\) bitmap)", "Can't \\w+ a recycled bitmap", "Cannot draw recycled bitmaps",
            "No value for [\\w.]{1,30}$", "[\\w.$\\[;]*\\.[\\w.$\\[;]+ cannot be cast to [\\w.$\\[;]*\\.[\\w$\\[;]+",
            "Unable to (?:start|resume|pause|stop|destroy|instantiate|create|bind to|unbind) (?:activity|application|service|receiver|provider)(?: ComponentInfo\\{\\.\\.\\.\\}| ctsv\\.[\\w.]+)?",
            "Unable to add window(?: -- token [\\w.$]+ is not valid; is your activity running\\?)?",
            "Unable to resolve host \\.\\.\\.(?:: No address associated with hostname)?",
            "failed to connect to \\.\\.\\.(?: \\(port \\d+\\))?(?: after \\d+ms)?(?:: \\w+ failed: E[A-Z]+ \\([A-Za-z ]+\\))?",
            "(?:\\.\\.\\.: )?\\w+ failed: E[A-Z]+ \\([A-Za-z ]+\\)",
            "\\.\\.\\. \\((?:Permission denied|Access is denied|No such file or directory|Is a directory|Not a directory|Read-only file system|No space left on device|Too many open files|Input/output error)\\)",
            "Permission Denial: [a-z]+(?: Intent| provider)?(?: \\{\\.\\.\\.\\})?(?: \\(pid=\\d+, uid=\\d+\\))?(?: requires android\\.permission\\.\\w+)?",
            "[Nn]either user \\d+ nor current process has android\\.permission\\.\\w+",
            "No Activity found to handle Intent \\{\\.\\.\\.\\}", "Not allowed to (?:start service|bind to service) Intent \\{\\.\\.\\.\\}(?: ?: app is in background)?", "Service Intent must be explicit",
            "Bad notification for startForeground", "Context\\.startForegroundService\\(\\) did not then call Service\\.startForeground\\(\\)", "(?:Receiver|Service) not registered",
            "Calling startActivity\\(\\) from outside of an Activity\\s+context requires the FLAG_ACTIVITY_NEW_TASK flag",
            "The specified child already has a parent\\. You must call removeView\\(\\) on the child's parent first\\.", "Resource ID #0x[0-9a-f]+",
            "Value \\.\\.\\. of type [\\w.$]+ cannot be converted to \\w+", "(?:Unterminated \\w+|End of input) at character \\d+ of", "For input string: \\.\\.\\.", "multiple points", "empty String", "Comparison method violates its general contract!",
            "(?i:(?:connect |read |ssl handshake )?timed out|timeout)", "Connection (?:reset|refused|closed)(?: by peer)?", "(?:Socket|Stream|stream)(?: is)? closed", "closed", "Broken pipe", "unexpected end of stream",
            "Network is unreachable", "Software caused connection abort", "Trust anchor for certification path not found\\.", "Chain validation failed", "No address associated with hostname",
            "data parcel size \\d+ bytes", "\\S+ in credential encrypted storage are not available until after user is unlocked") + ")");

    /** What an exception says that somebody else has thrown: only when it is one of those everybody gets. "" = nobody knows what is in it. */
    static String known(String s) {
        java.util.regex.Matcher m = KNOWN.matcher(error(s));
        return m.lookingAt() ? m.group().trim() : "";
    }

    /** Words that such messages are made of; every other one could be somebody's. */
    private static final java.util.Set<String> ABORT = new java.util.HashSet<String>(java.util.Arrays.asList(("a address an and any are art at bad be been bitmap block buffer by byte bytes call called cannot check code context could "
            + "corruption corrupt count create current data dead deadlock debug detected did display does draw driver egl empty end error exceeded exception exit expected failed failure fatal file for format found frame free from "
            + "got gpu handle has heap id illegal in index input invalid is it java jni layer length lock locked longer lost main map memory message method missing more mutex native no non not null number object of offset on only or out over "
            + "overflow owned pointer passed pending pixel program queue read reference region release render resource resources result runtime set shader size stack start state status still string surface swap texture than that the this "
            + "thread time to too type unable under unexpected unknown unlock up utf-8 valid value version vm was when while width height window with without write wrong x y zero application assertion abort aborted abort_message").split(" ")));
    private static final Pattern CODE_WORD = Pattern.compile("[a-z]+[A-Z0-9]\\w*|\\w*[A-Za-z]_\\w*|(?:\\w+::)+~?\\w*|0x[0-9a-f]+|-?\\d{1,9}|[A-Z]{2,3}");

    /** The message of a crash in Android's own code: what is code and what such messages say stays, everything else goes. */
    static String abort(String s) {
        StringBuilder b = new StringBuilder();
        for (String w : error(s).split("\\s+")) {
            if (w.isEmpty()) continue;
            String in = w.replaceAll("^[^\\w-]+|[^\\w]+$", "");
            boolean may = in.isEmpty() ? w.matches("[-=!:.,;<>()|&+*]{1,3}") : CODE_WORD.matcher(in).matches() || ABORT.contains(in.toLowerCase(java.util.Locale.US));
            if (may) b.append(b.length() == 0 ? "" : " ").append(w);
            else if (!b.toString().endsWith("...")) b.append(b.length() == 0 ? "" : " ").append("...");
        }
        String all = text(b.toString()).trim();
        return all.length() > 200 ? all.substring(0, 200) : all;
    }

    /** Threads the launcher starts itself, and Android's own. Any other one may be called after somebody. test.py looks whether ours are all here. */
    private static final Pattern THREADS = Pattern.compile("main|still there|last run|crash|journal|settings|settings now|recording|car-link|engine-link|bus-recorder|code book|car color|carspin|room|fonts|translate|feedback|report|report text|ctsv-startup|ctsv-startup-prime|book|search|update check|update|go back|"
            + "Thread-\\d+|Binder:\\d+_\\w+|AsyncTask #\\d+|pool-\\d+-thread-\\d+|Timer-\\d+|RenderThread|queued-work-looper|\\w+Daemon");

    static String thread(String name) {
        return name != null && THREADS.matcher(name).matches() ? name : "a thread";
    }

    static String text(String s) {
        for (Pattern p : OUT) s = p.matcher(s).replaceAll("...");
        return s;
    }
}
