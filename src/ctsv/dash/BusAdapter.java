package ctsv.dash;

/**
 * The thing between the head unit's USB and the car's Class 2 wire. It turns its own language into frames and back.
 * Everything here runs on the reader's thread.
 */
abstract class BusAdapter {
    interface Sink {
        /** a frame off the bus, checksum checked and taken off */
        void frame(int[] f);

        /** the bus went to sleep */
        void quiet();

        /** our own frame went out and came back off the bus as it was sent */
        void sent(String frame);

        /** it did not go out; again = worth another try in a moment (the bus was only busy) */
        void failed(String frame, String why, boolean again);

        /** something about the adapter itself, for the log */
        void said(String what);
    }

    protected static final char PROMPT = '>';
    protected final SerialPort port;
    protected final Sink sink;
    private final StringBuilder pending = new StringBuilder();

    BusAdapter(SerialPort port, Sink sink) {
        this.port = port;
        this.sink = sink;
    }

    /** Right after the port was opened. False: this adapter does not answer. */
    boolean begin() {
        return true;
    }

    /** Reads what there is and passes it on. Returns true when anything at all came in. */
    boolean poll(long now) {
        String chunk = port.read();
        if (chunk.length() == 0) return false;
        pending.append(chunk);
        int from = 0;
        for (int i = 0; i < pending.length(); i++) {
            char c = pending.charAt(i);
            if (c != '\n' && c != '\r' && c != PROMPT) continue;
            String line = pending.substring(from, i).trim();
            from = i + 1;
            if (line.length() > 0) line(line, now);
            if (c == PROMPT) prompt(now);
        }
        pending.delete(0, from);
        // no adapter sends lines this long: whatever this is, start over
        if (pending.length() > 4096) pending.setLength(0);
        return true;
    }

    protected abstract void line(String line, long now);

    /** a scan tool is done with a command */
    protected void prompt(long now) {
    }

    /** True when a frame can be handed to send() now. Never for an adapter that only listens. */
    abstract boolean ready(long now);

    static final int TAKEN = 0, LATER = 1, BROKEN = 2;

    /** Hands over one frame. TAKEN: the outcome comes through the sink. LATER: the same frame again at the next turn. */
    abstract int send(String frame, long now);

    /** Why the port has to be opened again, or null. */
    String lost() {
        return null;
    }

    /** Nothing more to send for a while: go back to listening only. */
    void rest(long now) {
    }

    /** Leaves the bus alone and lets the port go. */
    void close() {
        port.close();
    }

    abstract String name();
}
