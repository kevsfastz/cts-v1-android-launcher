package ctsv.dash;

import java.util.regex.Pattern;

/**
 * What may leave the radio in a problem report: only log lines about the launcher and the car's connection, and nothing in
 * them that tells who or where somebody is. No Android in here, so the tests can play it.
 */
final class Scrub {
    private Scrub() {
    }

    /** the subjects a log line may have; phone messages, music, places and names have others */
    private static final Pattern MAY = Pattern.compile("(launcher|car|box|usb|send|setup|update|radio|wheel|codes|drl|car menu|car color|dim|dark|clock|"
            + "camera|reverse|allow|home|oil|settings|mode screen|spin picture|open picture)\\b.*");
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

    /** The line as it may be sent, or null. */
    static String line(String l) {
        java.util.regex.Matcher t = TIME.matcher(l);
        if (!t.lookingAt()) return null;
        String said = l.substring(t.end());
        return MAY.matcher(said).matches() ? l.substring(0, t.end()) + text(said) : null;
    }

    static String text(String s) {
        for (Pattern p : OUT) s = p.matcher(s).replaceAll("...");
        return s;
    }
}
