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

        /**
         * What came back to a message on the engine's own network: every answer with its sender in front ({0x7E8, 0x62, ...}), none
         * when nobody said anything. trouble: the adapter could not do it, or does not know how it went; null = it could.
         */
        default void answer(String frame, java.util.List<int[]> data, String trouble) {
        }

        /** a packet the engine computer sends by itself, without its sender: {0xFE, ...} */
        default void packet(int[] d) {
        }
    }

    protected static final char PROMPT = '>';
    protected final SerialPort port;
    /** a light show runs: messages have to go out at once */
    protected boolean live;
    /** questions are waiting: a silent car must not hold them up */
    private boolean eager;
    protected final Sink sink;
    private final StringBuilder pending = new StringBuilder();
    /** how many characters came in since it was opened, and how many lines of them were damaged */
    protected long came, damaged;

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
        came += chunk.length();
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

    final void live(boolean on) {
        if (on == live) return;
        live = on;
        port.hurry(live || eager);
    }

    final void eager(boolean on) {
        if (on == eager) return;
        eager = on;
        port.hurry(live || eager);
    }

    /** It can put this one on a wire. */
    boolean carries(String frame) {
        return !Sender.onCan(frame);
    }

    /** The same as ready(), for something short: it has listened to the body network for so many ms by now. */
    boolean ready(long now, long heard) {
        return ready(now);
    }

    /** In how many ms ready() will be true, 0 = it is, or nobody knows. */
    long until(long now) {
        return 0;
    }

    /** For how many ms it has not heard the body network, 0 while it listens. */
    long away(long now) {
        return 0;
    }

    /** Since it left the body network it has asked something already. */
    boolean asked() {
        return true;
    }

    /** It is on the engine's own network. */
    boolean over() {
        return false;
    }

    /** Nothing more to send now: back to listening to the body network, at once. */
    void home(long now) {
    }

    /** On the engine's network, at its prompt: listen to the packets the engine computer sends by itself. */
    void hear(long now) {
    }

    /** That is over: back to its prompt, from where it goes home or sends something. */
    void leave(long now) {
    }

    boolean hearing() {
        return false;
    }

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

    /** For the log, when it is opened again because it heard nothing: what can be said about it, with a space in front, or "". */
    String about() {
        return "";
    }

    abstract String name();
}
