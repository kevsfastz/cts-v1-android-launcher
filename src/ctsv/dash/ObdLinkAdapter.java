package ctsv.dash;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * An OBDLink EX (or another scan tool cable with an STN chip) in the car's OBD port: nothing to build.
 *
 * The tool either listens or sends. STMA listens to everything until a character comes in; STPX sends one frame, hands
 * over the answers to it and gives its prompt again. So for every frame the listening is interrupted for about a fifth of
 * a second, and then goes on at once. The tool itself watches the wire while it sends and says so when something is wrong.
 *
 * It hears one network at a time. For the engine's own network (CAN) it goes over there and comes back: measured in the car on
 * 12/25/2026, 26 ms on average and 44 at worst with one question. How long it may stay is up to Sender. Next to a box, which has
 * the body network, it belongs to the engine alone and stays there.
 *
 * The commands are from the "OBDLink Family Reference and Programming Manual": protocol 12 is raw J1850 VPW, 33 is CAN with
 * 11 bits and 500 kbit/s and the length bytes of ISO 15765.
 */
final class ObdLinkAdapter extends BusAdapter {
    static final int BAUD = 115200;

    private static final long QUIET_MS = 3000L, SETUP_MS = 3000L;
    /** real time, so the tests make it shorter */
    static long settleMs = 300L;
    /** between two frames it listens at least this long, so a door or a warning is not missed */
    private static final long LISTEN_MS = 350L;
    /** the prompt has to come within this */
    private static final long STOP_MS = 1000L, SEND_MS = 2000L;
    /** at its prompt with nothing to send: back to listening */
    private static final long IDLE_MS = 60L;
    /** the car's modules answer within a few hundredths of a second; the tool waits this long for one more */
    private static final int ANSWER_MS = 100, ANSWERS = 6;
    /**
     * Eighteen computers say their trouble codes at once, 50 to 65 messages one right after the other, never more than 23 ms apart. After the
     * number it waits for the tool is deaf until it listens again: with 6 one or two were lost each time, and always about the same ones.
     */
    private static final int ALL_ANSWERS = 200;
    /** for a light show and a question for one value: the module's one answer is enough, it comes after 18 ms and never took longer than 37 */
    private static final int LIVE_ANSWER_MS = 45, LIVE_ANSWERS = 1;
    /** and the tool listens only a moment in between: long enough to hear that the car moves */
    private static final long LIVE_LISTEN_MS = 40L;
    /**
     * To the tool only that is an answer which comes to this request: from the computer that was asked, or with the function one higher.
     * What the car says to a press of the traction button or of the lock switch is neither, and the tool keeps it to itself while it waits
     * (12/26/2026: the car locked, unlocked and switched its traction control, and nothing of it was heard). So after everything that is
     * no question it does not wait, and listens again at once.
     */
    private static final int NOBODY_MS = 5;
    /** "we are here" is never answered on the body network: 429 of them in the recordings */
    private static final int HERE_MS = 20;
    private static final String BODY_NET = "STP 12", ENGINE_NET = "STP 33";
    private static final String[] SETUP = {"ATE0", "ATL0", "ATS1", "ATH1", "ATAL", "ATIFR0", "ATR1", BODY_NET, "STCMM 0"};
    /** what lets the packets and the trouble codes of the engine through, which come from another sender than its answers; and back */
    private static final String[] WIDE = {"ATCRA XE8", "STFPA 5E8,7FF", "STFPA 7E8,7FF"}, NARROW = {"STFPC", "ATAR", "STFA"};
    private static final int REPEATS = 3;

    private static final int LISTENING = 0, STOPPING = 1, AT_PROMPT = 2, SENDING = 3, CHANGING = 4, HEARING = 5;
    private int state = LISTENING;
    private long since;
    private String waiting, trouble;
    private boolean told;

    /** it belongs to the engine: the body network is somebody else's */
    private final boolean engineOnly;
    /** the network it is on now is the engine's; wide: with the filters above */
    private boolean engine, wide;
    /** it stays over there for the packets of the engine computer, for a few seconds: see Lane */
    private boolean stays;
    /** settings that still have to be made, and where it goes after the last of them */
    private final ArrayDeque<String> todo = new ArrayDeque<String>();
    private String doing;
    private boolean okay, thenListen;
    private int repeats;
    /** since when the body network is not heard, 0 = it is; since when it is again after something that took long */
    private long goneAt, longAt;
    /** it was away for something short only; it has asked something since it left; it left for a question, and not for what waits in line */
    private boolean brief, asked, visit;
    private final ArrayList<int[]> answers = new ArrayList<int[]>();

    private long heardAt;
    private boolean quietSaid;
    private String lost;
    private String tool = "OBDLink";

    ObdLinkAdapter(SerialPort port, Sink sink) {
        this(port, sink, false);
    }

    ObdLinkAdapter(SerialPort port, Sink sink, boolean engineOnly) {
        super(port, sink);
        this.engineOnly = engineOnly;
    }

    @Override
    String name() {
        return tool;
    }

    @Override
    boolean begin() {
        // an empty line would say its last command again, whatever that was. Any letter ends a listening, or it says its name
        port.write("ATI\r");
        settle();
        command("ATZ");
        settle();
        String id = command("STDI");
        if (!id.contains("OBDLink") && !id.contains("STN")) return false;
        // it still repeats what it is told at this point
        tool = id.replace("STDI", "").trim();
        for (String c : SETUP) {
            if (engineOnly && c.equals(BODY_NET)) c = ENGINE_NET;
            String a = command(c);
            // STCMM is for CAN and may be unknown to older tools
            if (!a.contains("OK") && !c.startsWith("STCMM")) {
                sink.said(c + " was not accepted: " + a.trim());
                return false;
            }
        }
        if (engineOnly) {
            engine = true;
            state = AT_PROMPT;
            return true;
        }
        return port.write("STMA\r");
    }

    /** Throws away what is still coming, so no old prompt is taken for the next command's. */
    private void settle() {
        long end = System.nanoTime() + SETUP_MS * 1000000L, still = System.nanoTime() + settleMs * 1000000L;
        while (System.nanoTime() < Math.min(end, still)) if (port.read().length() > 0) still = System.nanoTime() + settleMs * 1000000L;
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
        else if (state == CHANGING && now - since > STOP_MS) lost = "the scan tool did not take " + doing;
        else if (state == SENDING && now - since > SEND_MS) {
            // nobody knows whether it went out: a fault like any other
            String f = waiting;
            waiting = null;
            if (engine) sink.answer(f, new ArrayList<int[]>(answers), "the scan tool did not say how it went");
            else sink.failed(f, "the scan tool did not say how it went", false);
            lost = "the scan tool did not finish sending";
            state = AT_PROMPT;
        } else if (state == AT_PROMPT && !engineOnly && lost == null && now - since > IDLE_MS) home(now);
        // the tool does not say that the bus sleeps: silence says it
        if (!engineOnly && !quietSaid && now - heardAt > QUIET_MS) {
            quietSaid = true;
            sink.quiet();
        }
        return any;
    }

    private void listen(long now) {
        // it may not have heard that: then it is still at its prompt, where an empty line is dangerous, see close()
        boolean out = port.write("STMA\r");
        if (!out) lost = "the scan tool did not take a whole line";
        state = out ? LISTENING : AT_PROMPT;
        since = now;
        if (!brief) longAt = now;
        goneAt = 0;
        asked = visit = false;
    }

    @Override
    void hear(long now) {
        if (state != AT_PROMPT || lost != null) return;
        stays = !engineOnly;
        if (!wide || !engine) {
            go(true, true, now);
            return;
        }
        boolean out = port.write("STM\r");
        if (!out) lost = "the scan tool did not take a whole line";
        state = out ? HEARING : AT_PROMPT;
        since = now;
    }

    @Override
    void leave(long now) {
        if (state != HEARING) return;
        if (!port.write("\r")) broken();
        state = STOPPING;
        since = now;
    }

    @Override
    boolean hearing() {
        return state == HEARING;
    }

    @Override
    protected void line(String line, long now) {
        if (line.contains("ELM327") || line.contains("LV RESET")) {
            lost = "the scan tool restarted";
            return;
        }
        if (state == CHANGING) {
            okay |= line.equals("OK");
            return;
        }
        if (engine) {
            ofEngine(line, now);
            return;
        }
        int[] f = frame(line);
        if (f != null) {
            heardAt = now;
            quietSaid = false;
            // an answer: the frame is out. That is said before the answer is handed on, whoever asked expects it that way.
            if (state == SENDING) wentOut();
            sink.frame(f);
        } else if (state == SENDING) {
            // nobody answered, or an answer came in damaged: the frame itself is out
            boolean out = line.contains("NO DATA") || line.contains("DATA ERROR") || line.contains("RX ERROR");
            if (!out && trouble == null) trouble = line;
        } else if (state == LISTENING) {
            damaged++;
            // a frame cut short, or the tool's buffer ran over; not the line itself, it may hold a piece of the position
            sink.said("a damaged line, " + line.length() + " characters");
        }
    }

    private void ofEngine(String line, long now) {
        int[] d = can(line);
        if (d != null && d[0] == PACKETS && d[1] != CODE) {
            // the car is awake as long as these come
            heardAt = now;
            quietSaid = false;
            sink.packet(Arrays.copyOfRange(d, 1, d.length));
        }
        else if (d != null && state == SENDING) answers.add(d);
        else if (d == null && state == SENDING && trouble == null && !line.contains("NO DATA") && !line.matches("[57]E8.*")) trouble = line;
    }

    /** who sends what the engine computer says: to a question, and by itself. A trouble code comes like a packet and begins with 81 */
    static final int ANSWERER = 0x7E8, PACKETS = 0x5E8, CODE = 0x81;

    /**
     * A line from the engine's own network, {sender, data}, or null when it holds none that is whole. "7E8 04 41 0C 00 00" has its
     * length in front; "5E8 FE 0C E4 00 00 <DATA ERROR" has none, which is what the tool complains about: the bytes are right.
     */
    static int[] can(String line) {
        int cut = line.indexOf('<');
        String s = (cut < 0 ? line : line.substring(0, cut)).replace(" ", "");
        if (!s.matches("[57]E8([0-9A-F]{2}){1,8}")) return null;
        boolean by = s.charAt(0) == '5';
        int n = (s.length() - 3) / 2, len = Integer.parseInt(s.substring(3, 5), 16), from = by ? 0 : 1;
        // an answer that says how long it is, and is not that long, is a piece of one
        if (!by && (cut >= 0 || len < 1 || len > 7 || len > n - 1)) return null;
        int[] d = new int[by ? n + 1 : len + 1];
        d[0] = by ? PACKETS : ANSWERER;
        for (int i = 1; i < d.length; i++) d[i] = Integer.parseInt(s.substring(1 + 2 * (i + from), 3 + 2 * (i + from)), 16);
        return d;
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
        } else if (state == STOPPING || state == HEARING) {
            state = AT_PROMPT;
            since = now;
        } else if (state == CHANGING) {
            changed(now);
        } else if (state == SENDING) {
            String f = waiting;
            waiting = null;
            if (engine) {
                state = AT_PROMPT;
                since = now;
                sink.answer(f, new ArrayList<int[]>(answers), answers.isEmpty() && trouble != null ? "the scan tool says " + shortened(trouble) : null);
                return;
            }
            // answered, or sent and nobody had anything to say to it ("NO DATA")
            if (!told && trouble == null) {
                told = true;
                sink.sent(f);
            } else if (!told) sink.failed(f, "the scan tool says " + shortened(trouble), trouble.contains("BUSY"));
            listen(now);
        }
    }

    // ---------- from one network to the other ----------

    private void go(boolean toEngine, boolean withPackets, long now) {
        todo.clear();
        if (!toEngine) stays = false;
        if (wide && !(toEngine && withPackets)) todo.addAll(Arrays.asList(NARROW));
        if (toEngine != engine) todo.add(toEngine ? ENGINE_NET : BODY_NET);
        if (toEngine && withPackets && !wide) todo.addAll(Arrays.asList(WIDE));
        thenListen = false;
        repeats = 0;
        step(now);
    }

    private void step(long now) {
        doing = todo.peek();
        okay = false;
        state = CHANGING;
        since = now;
        if (!port.write(doing + "\r")) lost = "the scan tool did not take a whole line";
    }

    private void changed(long now) {
        if (!okay) {
            // nothing on the wrong network, and never without a way back
            if (++repeats < REPEATS) step(now);
            else lost = "the scan tool did not take " + doing;
            return;
        }
        repeats = 0;
        String c = todo.poll();
        if (ENGINE_NET.equals(c)) engine = true;
        else if (BODY_NET.equals(c)) engine = wide = false;
        else if (NARROW[NARROW.length - 1].equals(c)) wide = false;
        else if (WIDE[WIDE.length - 1].equals(c)) wide = true;
        if (!todo.isEmpty()) {
            step(now);
            return;
        }
        state = AT_PROMPT;
        since = now;
        if (thenListen) {
            thenListen = false;
            listen(now);
        }
    }

    @Override
    void home(long now) {
        if (engineOnly || state != AT_PROMPT || lost != null) return;
        if (!engine && !wide) {
            listen(now);
            return;
        }
        go(false, false, now);
        thenListen = true;
    }

    @Override
    long away(long now) {
        return goneAt == 0 ? 0 : Math.max(1, now - goneAt);
    }

    @Override
    boolean asked() {
        return asked;
    }

    @Override
    boolean over() {
        return engine;
    }

    @Override
    boolean carries(String frame) {
        return Sender.onCan(frame) || !engineOnly;
    }

    private static String shortened(String s) {
        return s.length() > 24 ? s.substring(0, 24) : s;
    }

    /** With ATAL and the raw protocol each line is a whole frame with its checksum. */
    static int[] frame(String line) {
        int[] all = Signals.bytes(line);
        if (all == null || all.length < 3 || all.length > Signals.LONGEST || Signals.crc(all, all.length - 1) != all[all.length - 1]) return null;
        return Arrays.copyOf(all, all.length - 1);
    }

    /** It starts anew, for example when the starter pulls the voltage down, and has lost its settings then. */
    @Override
    String lost() {
        return lost;
    }

    @Override
    boolean ready(long now) {
        // on a visit it is at its prompt as well, but the body network has not been heard for long enough yet
        return lost == null && ((state == AT_PROMPT && (!visit || longEnough(now) == 0)) || (state == LISTENING && now - since >= LIVE_LISTEN_MS && longEnough(now) == 0));
    }

    /** What is left of the time it has to listen after something that took long. */
    private long longEnough(long now) {
        return Math.max(0, longAt + (live ? LIVE_LISTEN_MS : LISTEN_MS) - now);
    }

    @Override
    long until(long now) {
        return lost != null || (state != LISTENING && state != AT_PROMPT) ? 0 : Math.max(state == LISTENING ? since + LIVE_LISTEN_MS - now : 0, longEnough(now));
    }

    @Override
    boolean ready(long now, long heard) {
        return lost == null && (state == AT_PROMPT || ((state == LISTENING || state == HEARING) && now - since >= heard));
    }

    @Override
    int send(String frame, long now) {
        boolean toEngine = Sender.onCan(frame);
        int[] f = toEngine ? null : Signals.bytes(frame);
        if (toEngine ? frame.length() < 6 : engineOnly || f == null || f.length < 4) return BROKEN;
        if (state == LISTENING || state == HEARING) {
            since = now;
            if (state == LISTENING) {
                goneAt = now;
                brief = true;
                visit = toEngine || AskList.isQuestion(frame);
            }
            // any character ends the listening; the frame follows once the prompt is there, if it is still wanted then
            if (!port.write("\r")) return broken();
            state = STOPPING;
            return LATER;
        }
        if (state != AT_PROMPT) return LATER;
        // their answers come from another sender: the filters have to let that through before the question
        boolean codes = toEngine && (frame.startsWith("7E0 A9") || (!engineOnly && frame.startsWith("7E0 AA 04")));
        if (toEngine != engine || (codes && !wide) || (wide && !engineOnly && !codes && !stays)) {
            go(toEngine, codes, now);
            return LATER;
        }
        since = now;
        String all = frame.replace(" ", ""), how;
        if (toEngine) how = "STPX H:7E0, D:" + all.substring(3) + wait(all.substring(3, 5));
        else {
            // trouble codes are the one thing that comes in several answers
            boolean here = all.endsWith("F13F"), one = (live && !all.startsWith("F119", 4)) || here || AskList.isQuestion(frame);
            brief &= one;
            how = "STPX H:" + all.substring(0, 6) + ", D:" + all.substring(6) + ", T:" + (here ? HERE_MS : !asks(f) ? NOBODY_MS : one ? LIVE_ANSWER_MS : ANSWER_MS) + ", R:" + (frame.equals(Codes.READ_ALL) ? ALL_ANSWERS : one || !asks(f) || (f[1] != 0xFE && f[3] != 0x19 && (f[0] & 0x0F) == 0x0C) ? LIVE_ANSWERS : ANSWERS);
        }
        if (!port.write(how + "\r")) return broken();
        state = SENDING;
        asked = true;
        waiting = frame;
        trouble = null;
        told = false;
        answers.clear();
        return TAKEN;
    }

    /** Somebody answers this in the way the tool knows: it is from the tester, or a question of the radio's own. */
    static boolean asks(int[] f) {
        int kind = f[0] & 0x0F;
        // what the keyless entry computer says when it learns fobs comes from it as from the fob, and nobody knows how soon
        if (f[1] == 0x86 && f.length > 5 && f[3] == 0xAE && f[5] == 0x80) return false;
        return f[2] == Signals.TESTER || kind == 0x09 || kind == 0x0B;
    }

    /** How long the engine computer has for its answer: to a question it came within 22 ms in the car, whole way included. */
    private static String wait(String service) {
        if (service.equals("22") || service.equals("1A") || service.equals("3E")) return ", T:30, R:1";
        // "send by yourself": nothing has to come
        if (service.equals("AA")) return ", T:20, R:1";
        // every trouble code is an answer of its own, and how many there are is not known before
        if (service.equals("A9")) return ", T:150, R:60";
        if (service.equals("04")) return ", T:500, R:1";
        return ", T:100, R:1";
    }

    private int broken() {
        lost = "the scan tool did not take a whole line";
        return BROKEN;
    }

    /** The voltage at the port and the network it is on, as the tool sees them: nothing of this goes to the car. */
    @Override
    String about() {
        String heard = came + " characters came in, " + damaged + " damaged lines";
        port.write("ATI\r");
        settle();
        return " (" + heard + ", " + command("ATRV").trim() + ", " + command("STPRS").trim() + ")";
    }

    @Override
    void close() {
        // only what ends a listening: at its prompt an empty line would say the last command again
        if (state == LISTENING || state == HEARING) port.write("\r");
        super.close();
    }
}
