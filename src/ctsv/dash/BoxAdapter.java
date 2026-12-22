package ctsv.dash;

/**
 * An Arduino Class 2 box that speaks plain lines (docs/DEVELOPERS.md, "The cable, and the box"):
 *
 *   in   179894  88 25 28 07 00 18  ok     its clock, the frame with its checksum, and whether the checksum was right
 *   in   # bus quiet                       anything that begins with # is about the box itself
 *   out  TX ON / TX OFF                    it only drives the bus in between
 *   out  TX 49 FE F1 06                    one frame; the box adds the checksum
 *   in   # TX echo ok ...                  the frame came back off the bus as it was sent
 *
 * The box is left with its transmitter off whenever there is nothing to send.
 */
final class BoxAdapter extends BusAdapter {
    static final int BAUD = 250000;
    /** the box needs a moment between two lines */
    private static final long GAP_MS = 80L;
    /** how a frame fared comes well within this */
    private static final long RESULT_MS = 1000L;

    private boolean transmitting;
    private String torn;
    private String waiting;
    private long wroteAt = -GAP_MS;

    BoxAdapter(SerialPort port, Sink sink) {
        super(port, sink);
    }

    /** Whatever an earlier program left half written in the box becomes nonsense with this, and its transmitter is off. */
    @Override
    boolean begin() {
        port.write("TX OFF\n");
        return true;
    }

    /** No word about a frame: nobody knows whether it went out. That is a fault like any other. */
    @Override
    boolean poll(long now) {
        boolean any = super.poll(now);
        if (waiting != null && now - wroteAt >= RESULT_MS) {
            String f = waiting;
            waiting = null;
            sink.failed(f, "the box did not say how it went", false);
        }
        return any;
    }

    @Override
    String lost() {
        return torn;
    }

    @Override
    String name() {
        return "Class 2 box";
    }

    @Override
    protected void line(String line, long now) {
        if (line.charAt(0) == '#') {
            about(line);
            return;
        }
        int[] f = frame(line);
        if (f != null) sink.frame(f);
    }

    /** The frame in a line, without its checksum, or null when the line holds none that is right. */
    static int[] frame(String line) {
        int end = line.lastIndexOf(" ok");
        if (end < 0 || (end + 3 < line.length() && line.charAt(end + 3) > ' ')) return null;
        String[] words = line.substring(0, end).trim().split(" +");
        // the box's clock comes first, two spaces before the frame; in the first moments it can look like a byte ("42")
        int gap = line.trim().indexOf("  ");
        int from = words.length > 1 && (!isByte(words[0]) || gap == words[0].length()) ? 1 : 0;
        int n = words.length - from;
        if (n < 3 || n > Signals.LONGEST) return null;
        int[] all = new int[n];
        for (int i = 0; i < n; i++) {
            if (!isByte(words[from + i])) return null;
            all[i] = Integer.parseInt(words[from + i], 16);
        }
        if (Signals.crc(all, n - 1) != all[n - 1]) return null;
        return java.util.Arrays.copyOf(all, n - 1);
    }

    private static boolean isByte(String w) {
        return w.length() == 2 && Character.digit(w.charAt(0), 16) >= 0 && Character.digit(w.charAt(1), 16) >= 0;
    }

    private void about(String line) {
        if (line.startsWith("# bus quiet")) {
            sink.quiet();
            return;
        }
        String frame = waiting;
        if (line.startsWith("# TX echo ok")) {
            waiting = null;
            if (frame != null) sink.sent(frame);
            return;
        }
        String why = trouble(line);
        if (why == null) {
            sink.said(line.substring(1).trim());
            return;
        }
        waiting = null;
        sink.failed(frame, why, line.contains("never idle"));
    }

    private static String trouble(String line) {
        if (line.startsWith("# TX echo MISMATCH")) return "the frame came back changed";
        if (line.startsWith("# TX no echo")) return "the frame never came back";
        if (line.startsWith("# TX fault")) return line.contains("follow") ? "the bus did not follow the box: check its wiring and power" : "the box stopped driving the bus";
        if (line.startsWith("# TX") && line.contains("gave up")) return line.contains("never idle") ? "the bus was busy" : "the box could not get a turn on the bus";
        if (line.startsWith("# TX is off")) return "the box says its transmitter is off";
        if (line.startsWith("# cycle counter")) return "the box's clock is not running right";
        return null;
    }

    @Override
    boolean ready(long now) {
        // one frame at a time: the box does not say which one its answer is about
        return waiting == null && now - wroteAt >= GAP_MS;
    }

    @Override
    int send(String frame, long now) {
        // switching the transmitter on is a line of its own: the frame follows at the next turn
        if (!transmitting) {
            if (!write("TX ON", now)) return BROKEN;
            transmitting = true;
            return LATER;
        }
        if (!write("TX " + frame, now)) return BROKEN;
        waiting = frame;
        return TAKEN;
    }

    @Override
    void rest(long now) {
        if (transmitting && now - wroteAt >= GAP_MS && write("TX OFF", now)) transmitting = false;
    }

    @Override
    void close() {
        if (transmitting) port.write("TX OFF\n");
        transmitting = false;
        super.close();
    }

    private boolean write(String line, long now) {
        wroteAt = now;
        if (port.write(line + "\n")) return true;
        // a piece of the line may have gone out: the port is opened again before anything else is written
        torn = "the box did not take a whole line";
        return false;
    }
}
