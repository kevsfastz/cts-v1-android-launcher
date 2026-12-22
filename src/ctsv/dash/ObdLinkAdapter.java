package ctsv.dash;

/**
 * An OBDLink EX (or another scan tool cable with an STN chip) in the car's OBD port: nothing to build.
 *
 * The tool either listens or sends. STMA listens to everything until a character comes in; STPX sends one frame, hands
 * over the answers to it and gives its prompt again. So for every frame the listening is interrupted for about a fifth of
 * a second, and then goes on at once. The tool itself watches the wire while it sends and says so when something is wrong.
 *
 * The commands are from the "OBDLink Family Reference and Programming Manual": protocol 12 is raw J1850 VPW.
 */
final class ObdLinkAdapter extends BusAdapter {
    static final int BAUD = 115200;

    private static final long QUIET_MS = 3000L, SETUP_MS = 3000L, SETTLE_MS = 300L;
    /** between two frames it listens at least this long, so a door or a warning is not missed */
    private static final long LISTEN_MS = 350L;
    /** the prompt has to come within this */
    private static final long STOP_MS = 1000L, SEND_MS = 2000L;
    /** at its prompt with nothing to send: back to listening */
    private static final long IDLE_MS = 60L;
    /** the car's modules answer within a few hundredths of a second; the tool waits this long for one more */
    private static final int ANSWER_MS = 100, ANSWERS = 6;
    private static final String[] SETUP = {"ATE0", "ATL0", "ATS1", "ATH1", "ATAL", "ATIFR0", "ATR1", "STP 12", "STCMM 0"};

    private static final int LISTENING = 0, STOPPING = 1, AT_PROMPT = 2, SENDING = 3;
    private int state = LISTENING;
    private long since;
    private String waiting, trouble;
    private boolean told;

    private long heardAt;
    private boolean quietSaid;
    private String lost;
    private String tool = "OBDLink";

    ObdLinkAdapter(SerialPort port, Sink sink) {
        super(port, sink);
    }

    @Override
    String name() {
        return tool;
    }

    @Override
    boolean begin() {
        port.write("\r");
        settle();
        command("ATZ");
        settle();
        String id = command("STDI");
        if (!id.contains("OBDLink") && !id.contains("STN")) return false;
        // it still repeats what it is told at this point
        tool = id.replace("STDI", "").trim();
        for (String c : SETUP) {
            String a = command(c);
            // STCMM is for CAN and may be unknown to older tools
            if (!a.contains("OK") && !c.startsWith("STCMM")) {
                sink.said(c + " was not accepted: " + a.trim());
                return false;
            }
        }
        return port.write("STMA\r");
    }

    /** Throws away what is still coming, so no old prompt is taken for the next command's. */
    private void settle() {
        long end = System.nanoTime() + SETUP_MS * 1000000L, still = System.nanoTime() + SETTLE_MS * 1000000L;
        while (System.nanoTime() < Math.min(end, still)) if (port.read().length() > 0) still = System.nanoTime() + SETTLE_MS * 1000000L;
    }

    /** Sends a command to the tool and waits for its prompt. A read may return at once with nothing. */
    private String command(String c) {
        StringBuilder a = new StringBuilder();
        port.write(c + "\r");
        for (long end = System.nanoTime() + SETUP_MS * 1000000L; System.nanoTime() < end; ) {
            a.append(port.read());
            if (a.indexOf(">") >= 0) break;
        }
        return a.toString().replace('\r', ' ').replace('\n', ' ').replace(">", "");
    }

    @Override
    boolean poll(long now) {
        if (heardAt == 0) heardAt = now;
        boolean any = super.poll(now);
        if (state == STOPPING && now - since > STOP_MS) lost = "the scan tool did not stop listening";
        else if (state == SENDING && now - since > SEND_MS) {
            // nobody knows whether it went out: a fault like any other
            sink.failed(waiting, "the scan tool did not say how it went", false);
            waiting = null;
            lost = "the scan tool did not finish sending";
            state = AT_PROMPT;
        } else if (state == AT_PROMPT && lost == null && now - since > IDLE_MS) listen(now);
        // the tool does not say that the bus sleeps: silence says it
        if (!quietSaid && now - heardAt > QUIET_MS) {
            quietSaid = true;
            sink.quiet();
        }
        return any;
    }

    private void listen(long now) {
        if (!port.write("STMA\r")) lost = "the scan tool did not take a whole line";
        state = LISTENING;
        since = now;
    }

    @Override
    protected void line(String line, long now) {
        int[] f = frame(line);
        if (f != null) {
            heardAt = now;
            quietSaid = false;
            // an answer: the frame is out. That is said before the answer is handed on, whoever asked expects it that way.
            if (state == SENDING) wentOut();
            sink.frame(f);
        } else if (line.contains("ELM327") || line.contains("LV RESET")) {
            lost = "the scan tool restarted";
        } else if (state == SENDING) {
            // nobody answered, or an answer came in damaged: the frame itself is out
            boolean out = line.contains("NO DATA") || line.contains("DATA ERROR") || line.contains("RX ERROR");
            if (!out && trouble == null) trouble = line;
        } else if (state == LISTENING) {
            // a frame cut short, or the tool's buffer ran over; not the line itself, it may hold a piece of the position
            sink.said("a damaged line, " + line.length() + " characters");
        }
    }

    private void wentOut() {
        if (told || waiting == null) return;
        told = true;
        sink.sent(waiting);
    }

    @Override
    protected void prompt(long now) {
        if (state == LISTENING) {
            // at its prompt it no longer listens, and nobody told it to stop
            if (lost == null) lost = "the scan tool stopped listening";
        } else if (state == STOPPING) {
            state = AT_PROMPT;
            since = now;
        } else if (state == SENDING) {
            String f = waiting;
            // answered, or sent and nobody had anything to say to it ("NO DATA")
            if (told || trouble == null) wentOut();
            else sink.failed(f, "the scan tool says " + shortened(trouble), trouble.contains("BUSY"));
            waiting = null;
            listen(now);
        }
    }

    private static String shortened(String s) {
        return s.length() > 24 ? s.substring(0, 24) : s;
    }

    /** With ATAL and the raw protocol each line is a whole frame with its checksum. */
    static int[] frame(String line) {
        int[] all = Signals.bytes(line);
        if (all == null || all.length < 3 || all.length > Signals.LONGEST || Signals.crc(all, all.length - 1) != all[all.length - 1]) return null;
        return java.util.Arrays.copyOf(all, all.length - 1);
    }

    /** It starts anew, for example when the starter pulls the voltage down, and has lost its settings then. */
    @Override
    String lost() {
        return lost;
    }

    @Override
    boolean ready(long now) {
        return lost == null && (state == AT_PROMPT || (state == LISTENING && now - since >= LISTEN_MS));
    }

    @Override
    int send(String frame, long now) {
        int[] f = Signals.bytes(frame);
        if (f == null || f.length < 4) return BROKEN;
        since = now;
        if (state == LISTENING) {
            // any character ends the listening; the frame follows once the prompt is there, if it is still wanted then
            if (!port.write("\r")) return broken();
            state = STOPPING;
            return LATER;
        }
        String all = frame.replace(" ", "");
        if (!port.write("STPX H:" + all.substring(0, 6) + ", D:" + all.substring(6) + ", T:" + ANSWER_MS + ", R:" + ANSWERS + "\r")) return broken();
        state = SENDING;
        waiting = frame;
        trouble = null;
        told = false;
        return TAKEN;
    }

    private int broken() {
        lost = "the scan tool did not take a whole line";
        return BROKEN;
    }

    @Override
    void close() {
        port.write("\r");
        super.close();
    }
}
