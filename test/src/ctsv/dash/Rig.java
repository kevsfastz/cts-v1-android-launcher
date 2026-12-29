package ctsv.dash;

import android.os.Handler;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashMap;

/** A car on a table: a box or a scan tool, a bus that answers like the real one, and the launcher's own code between them. */
final class Rig {
    static CarState car;
    /** the engine is one of 2004 or 2005 and has its trouble codes on the body network */
    boolean ls6;
    static long carAt;
    static boolean quiet;
    /** the key is off: CarLink.parked */
    boolean parked;
    /** the launcher's main thread is busy: what the adapter says waits here */
    boolean stalled;
    private final ArrayList<Runnable> waiting = new ArrayList<Runnable>();

    private void main(Runnable r) {
        waiting.add(r);
        if (!stalled) deliver();
    }

    void deliver() {
        while (!waiting.isEmpty()) waiting.remove(0).run();
    }

    final ArrayList<String> events = new ArrayList<String>();
    BusAdapter adapter;
    Device device;
    String broken;
    /** next to a box: the cable that belongs to the engine alone, its reader, and why that one let go */
    ObdLinkAdapter own;
    Tool cable;
    String ownBroken;
    /** how long one turn of the readers takes, in ms, and how often the car says something */
    int step = 10, talkEvery = 100;
    /** what the car says all the time: the engine runs with 882 */
    String talk = "88 1B 10 10 0D C9";
    static final String STANDS = "88 1B 10 10 00 00", RUNS = "88 1B 10 10 0D C9";
    /** 30 mph: nothing but the engine is asked for then */
    static final String DRIVES = "88 29 10 02 18 24";

    /** The key is on, and the engine does not run. */
    Rig off() {
        talk = STANDS;
        device.answers.put(Sender.RPM, STANDS);
        Tool t = cable != null ? cable : device instanceof Tool ? (Tool) device : null;
        if (t != null && t.ecu != null) t.ecu.values.put("000C", "0000");
        if (device.module instanceof Ls6) ((Ls6) device.module).values.put("000C", "00 00");
        return this;
    }

    static boolean talking() {
        return !quiet && carAt > 0 && SystemClock.now - carAt < 3000;
    }

    /** What an adapter does on its side of the cable. */
    abstract static class Device implements SerialPort {
        final StringBuilder toRadio = new StringBuilder();
        final ArrayList<String> onBus = new ArrayList<String>(), wrote = new ArrayList<String>();
        /** the car's answers, by question */
        final HashMap<String, String> answers = new HashMap<String, String>();
        boolean deaf, takesNothing;
        /** something happens on another thread while the launcher writes this: the frame, without its spaces */
        String whileWriting;
        Runnable then;
        /** what may never happen, found on the adapter's side of the cable */
        final ArrayList<String> wrong = new ArrayList<String>();
        /** a module that thinks: it hears every frame of ours, and is asked at every turn whether it has something to say */
        java.util.function.Consumer<String> module;

        /** the brake computer's packet about its mode, for all cars without a brake computer of their own */
        static final String LAMPS = "6C 40 F1 2A 01 13", LAMPS_OFF = "6C F1 40 6A 13 10 10 00 00 00 00";
        static final String MODE = "6C 28 F1 2A 01 21", MODE_ON = "6C F1 28 6A 21 00 06 00 C0 A0 00";

        Device() {
            answers.put("49 FE F1 06", "28 FF 40 06 07 0A 0A");
            answers.put("C9 72 F1 08", "C8 73 40 08 05 50");
            answers.put("E9 4A F1 14", "C8 4B 10 14 F2");
            answers.put("89 48 F1 10", "68 49 10 10 7F");
            answers.put("C9 0A F1 20", "A8 0B 10 20 41");
            answers.put("89 CE F1 07", "88 CF A4 07 01");
            answers.put("A9 DE F1 11", "48 DF 40 11 00");
            answers.put("A9 DA F1 01", "AA DB 40 01");
            answers.put("A9 DA F1 04", "2A DB 40 04");
            answers.put("A9 DA F1 09", "8A DB 40 09");
            answers.put("89 F2 F1 10", "68 F3 99 10 8B");
            answers.put("A9 4A F1 11", "88 4B 10 11 40");
            answers.put("89 1A F1 10", "88 1B 10 10 0D C9");
            answers.put("C9 82 F1 12", "A8 83 10 12 33");
            answers.put("A9 84 F1 03", "68 85 28 03 00");
            answers.put(MODE, MODE_ON);
            answers.put(LAMPS, LAMPS_OFF);
            // what is asked again next to the engine's values: the key is on, everything is closed
            answers.put("6C 40 F1 2A 01 10", "6C F1 40 6A 10 80 7B 07 00 00 00");
            answers.put("6C 42 F1 2A 01 10", "6C F1 42 6A 10 00 00 7B 00 00 00");
            for (String d : new String[]{"A0", "A1", "A2", "A3"}) answers.put("6C " + d + " F1 2A 01 11", "6C F1 " + d + " 6A 11 00 00 00 00 00 00");
        }

        @Override
        public String read() {
            String s = toRadio.toString();
            toRadio.setLength(0);
            return s;
        }

        @Override
        public boolean write(String s) {
            if (takesNothing) return false;
            wrote.add(s.trim());
            if (whileWriting != null && s.replaceAll("[ :,]|STPX H|TX|D(?=:)", "").contains(whileWriting)) {
                whileWriting = null;
                then.run();
            }
            took(s);
            return true;
        }

        abstract void took(String s);

        /** a frame from the car */
        abstract void hear(String frame);

        void transmit(String frame) {
            onBus.add(frame);
            String a = answers.get(frame);
            if (a != null && !deaf) hear(a);
            if (module != null && !deaf) module.accept(frame);
        }

        @Override
        public void close() {
        }
    }

    static String withCrc(String frame) {
        int[] f = Signals.bytes(frame);
        return frame + " " + Signals.hex(Signals.crc(f, f.length));
    }

    static final class Box extends Device {
        boolean on;
        /** how long the box takes to put a frame on the bus */
        long takes;
        private final ArrayList<String> later = new ArrayList<String>();
        private final ArrayList<Long> laterAt = new ArrayList<Long>();

        @Override
        public String read() {
            while (!later.isEmpty() && laterAt.get(0) <= SystemClock.now) {
                laterAt.remove(0);
                fare(later.remove(0));
            }
            return super.read();
        }
        /** what happens to the next frames: "ok", "busy", "changed", "lost" */
        final ArrayList<String> luck = new ArrayList<String>();

        @Override
        void took(String line) {
            String s = line.trim();
            if (s.equals("TX ON")) {
                on = true;
                say("# TX on");
            } else if (s.equals("TX OFF")) on = false;
            else if (s.startsWith("TX ")) {
                if (!on) {
                    say("# TX is off");
                    return;
                }
                later.add(s);
                laterAt.add(SystemClock.now + takes);
            }
        }

        private void fare(String s) {
                String l = luck.isEmpty() ? "ok" : luck.remove(0);
                if (l.equals("busy")) say("# TX gave up: bus never idle");
                else if (l.equals("changed")) say("# TX echo MISMATCH");
                else if (l.equals("lost")) say("# TX no echo");
                else if (l.equals("silent")) onBus.add(s.substring(3));
                else {
                    // as its firmware does: every message off the bus, our own as well, and then how that one went
                    hear(s.substring(3));
                    say("# TX echo ok (tries 1)");
                    transmit(s.substring(3));
                }
        }

        void say(String s) {
            toRadio.append(s).append("\r\n");
        }

        @Override
        void hear(String frame) {
            say(SystemClock.now % 1000000 + "  " + withCrc(frame) + "  ok");
        }
    }

    /** Answers the way the OBDLink manual says an STN chip does. */
    static final class Tool extends Device {
        boolean listening;
        /** how the next frames fare: "ok", or what the tool says instead */
        final ArrayList<String> luck = new ArrayList<String>();
        /** what the car says while the tool does not listen is lost, like in the car */
        int missed;
        private boolean sending;
        /** how long the tool takes to stop listening, and to send and collect the answer; its waiting time and answers count too */
        long stopMs, sendMs;
        /** the engine computer in the OBD port, or null: this car has none there */
        Ecu ecu;
        /** how long it takes to change over to the other network, for a setting, and for a question to the engine and its answer */
        long changeMs, settingMs, askMs;
        /** the next messages to the engine fare like this: what the tool says instead */
        final ArrayList<String> canLuck = new ArrayList<String>();
        /** the network it is on, and whether it hears the packets of the engine computer */
        int net = 12;
        boolean wide, monitors;
        private int filters;
        /** the next changes to this network fail: "STP 12" or "STP 33" */
        final ArrayList<String> stuck = new ArrayList<String>();
        /** since when nobody hears the body network, the longest time of that, all of them */
        long goneAt = -1, goneMost;
        final ArrayList<Long> gone = new ArrayList<Long>();

        /** About as slow as the one in the car on 12/25/2026: 26 ms over there and back with one question. */
        Tool real(Ecu e) {
            ecu = e;
            stopMs = 4;
            changeMs = 4;
            settingMs = 3;
            askMs = 12;
            sendMs = 25;
            return this;
        }

        private void deafSince(boolean deaf) {
            if (deaf && goneAt < 0) goneAt = SystemClock.now;
            else if (!deaf && goneAt >= 0) {
                gone.add(SystemClock.now - goneAt);
                goneMost = Math.max(goneMost, SystemClock.now - goneAt);
                goneAt = -1;
            }
        }
        private final ArrayList<String> later = new ArrayList<String>();
        private final ArrayList<Long> laterAt = new ArrayList<Long>();

        @Override
        public String read() {
            while (!later.isEmpty() && laterAt.get(0) <= SystemClock.now) {
                laterAt.remove(0);
                toRadio.append(later.remove(0));
            }
            return super.read();
        }

        /** What was said since `from` comes only after ms. */
        private void hold(int from, long ms) {
            if (ms <= 0) return;
            later.add(toRadio.substring(from));
            laterAt.add(SystemClock.now + ms);
            toRadio.setLength(from);
        }

        @Override
        void took(String s) {
            if (listening || monitors) {
                // any character ends the listening and is thrown away
                if (listening) deafSince(true);
                listening = monitors = false;
                int from = toRadio.length();
                toRadio.append("STOPPED\r\r>");
                hold(from, stopMs);
                return;
            }
            String c = s.trim();
            int from = toRadio.length();
            if (c.length() == 0) {
                wrong.add("an empty line at the prompt: it would say the last command again");
                toRadio.append("\r>");
            } else if (!later.isEmpty() || waits > 0) wrong.add("the tool is not done yet: " + c);
            else if (c.equals("STDI")) toRadio.append("STDI\rOBDLink EX r2.5.1\r\r>");
            else if (c.equals("ATZ")) toRadio.append("\r\rELM327 v1.4b\r\r>");
            else if (c.equals("STMA")) {
                if (net != 12) wrong.add("listening to everything on the engine's network");
                listening = true;
                deafSince(false);
            } else if (c.equals("STM")) {
                if (net != 33) wrong.add("listening for packets on the body network");
                monitors = true;
            } else if (c.equals("STP 12") || c.equals("STP 33")) {
                if (stuck.remove(c)) toRadio.append("?\r\r>");
                else {
                    net = c.equals("STP 12") ? 12 : 33;
                    if (wide || filters > 0) wrong.add("the filters of before are still there");
                    toRadio.append("OK\r\r>");
                }
                hold(from, changeMs);
            } else if (c.startsWith("STPX H:7E0, ")) can(c);
            else if (c.startsWith("STPX ")) {
                if (net != 12) wrong.add("a body message on the engine's network: " + c);
                send(c);
            } else {
                // one after the other: the filters for the packets, and what takes them away
                if (c.equals("ATCRA XE8") && net == 33) filters = 1;
                else if (c.startsWith("STFPA ") && c.endsWith(",7FF") && filters > 0) filters++;
                else if (c.equals("STFPC") || c.equals("ATAR") || c.equals("STFA")) filters = 0;
                wide = filters == 3;
                toRadio.append("OK\r\r>");
                hold(from, settingMs);
            }
        }

        /** To the engine computer, on its own network. */
        private void can(String c) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("STPX H:7E0, D:((?:[0-9A-F]{2})+), T:(\\d+), R:(\\d+)").matcher(c);
            if (!m.matches() || m.group(1).length() > 14) wrong.add("not for the engine: " + c);
            if (net != 33) wrong.add("an engine message on the body network: " + c);
            int from = toRadio.length();
            long ms = askMs;
            String l = canLuck.isEmpty() ? "ok" : canLuck.remove(0);
            if (l.equals("silent")) return;
            if (!l.equals("ok")) toRadio.append(l).append("\r");
            else if (ecu == null) toRadio.append("CAN ERROR\r");
            else {
                java.util.List<String> a = ecu.told(m.group(1));
                int n = 0;
                for (String x : a) if (x.startsWith("7E8") || wide) {
                    toRadio.append(x).append(" \r");
                    n++;
                }
                if (n == 0) toRadio.append("NO DATA\r");
                if (n < Integer.parseInt(m.group(3))) ms += Integer.parseInt(m.group(2));
                ms += Math.max(0, n - 1) * 10;
            }
            toRadio.append("\r>");
            hold(from, ms);
        }

        private void send(String c) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("STPX H:([0-9A-F]{6}), D:((?:[0-9A-F]{2})+), T:\\d+, R:\\d+").matcher(c);
            if (!m.matches()) {
                toRadio.append("?\r\r>");
                return;
            }
            String l = luck.isEmpty() ? "ok" : luck.remove(0);
            if (l.equals("silent")) return;
            if (!l.equals("ok")) {
                toRadio.append(l).append("\r\r>");
                return;
            }
            int before = toRadio.length();
            sending = true;
            asked = Signals.bytes((m.group(1) + m.group(2)).replaceAll("(..)(?!$)", "$1 "));
            transmit((m.group(1) + m.group(2)).replaceAll("(..)(?!$)", "$1 "));
            sending = false;
            // R: is how many answers it waits for, T: how long after the last one
            java.util.regex.Matcher w = java.util.regex.Pattern.compile("T:(\\d+), R:(\\d+)").matcher(c);
            boolean all = w.find() && toRadio.length() > before && Integer.parseInt(w.group(2)) <= 1;
            int come = toRadio.substring(before).split("\r", -1).length - 1, most = Integer.parseInt(w.group(2));
            if (sendMs > 0 && most > 1 && come < most) {
                // it waits for more of them, and is deaf for everything else
                hold(before, sendMs);
                waits = most - come;
                waitMs = Integer.parseInt(w.group(1));
                waitFrom = SystemClock.now + sendMs;
                came = come > 0;
                return;
            }
            boolean nobody = toRadio.length() == before;
            if (nobody) toRadio.append("NO DATA\r");
            toRadio.append("\r>");
            if (sendMs > 0) hold(before, (nobody ? Math.min(ALONE_MS, sendMs) : sendMs) + (all ? 0 : Integer.parseInt(w.group(1))));
        }

        private int[] asked;
        /** what the car says to something in a way the tool does not take for an answer, and when: not in the same moment, like the real one */
        private final ArrayList<String> soon = new ArrayList<String>();
        private final ArrayList<Long> soonAt = new ArrayList<Long>();
        long repliesMs = 35;
        /** the message itself, five bytes at 10 kbit, and the way through the USB: sendMs has the answer in it as well */
        private static final long ALONE_MS = 10;

        /** As the tool sees it: from the computer that was asked, or to that function. Everything else it keeps to itself while it waits. */
        private boolean answers(String frame) {
            int[] f = Signals.bytes(frame);
            return (asked[0] & 0x0F) == 0x0C ? f[1] == asked[2] && (f[2] == asked[1] || asked[1] == 0xFE) : f[1] == asked[1] + 1;
        }

        /** after a message with several answers: how many more it waits for, for how long after the last one, and whether one came */
        private int waits;
        private long waitMs, waitFrom;
        private boolean came;

        private void after(String s) {
            // in the order in which it was said
            if (later.isEmpty()) toRadio.append(s);
            else {
                later.add(s);
                laterAt.add(Math.max(SystemClock.now, laterAt.get(laterAt.size() - 1)));
            }
        }

        private void waited() {
            waits = 0;
            after((came ? "" : "NO DATA\r") + "\r>");
        }

        /** Every turn: what the engine computer sends by itself. */
        void turn() {
            if (waits > 0 && SystemClock.now - waitFrom >= waitMs) waited();
            while (!soon.isEmpty() && soonAt.get(0) <= SystemClock.now) {
                soonAt.remove(0);
                hear(soon.remove(0));
            }
            if (ecu == null) return;
            for (String l : ecu.turn()) if (monitors && net == 33 && (wide || l.startsWith("7E8"))) toRadio.append(l).append("\r");
        }

        /** The voltage drops: it begins anew and has forgotten everything. */
        void restart() {
            later.clear();
            laterAt.clear();
            waits = 0;
            toRadio.append("\r\rLV RESET\r\rELM327 v1.4b\r\r>");
            listening = monitors = wide = false;
            filters = 0;
            net = 12;
        }

        @Override
        void hear(String frame) {
            if (sending && !answers(frame)) {
                soon.add(frame);
                soonAt.add(SystemClock.now + repliesMs);
            } else if (listening || sending) toRadio.append(withCrc(frame)).append(" \r");
            else if (waits > 0 && answers(frame)) {
                after(withCrc(frame) + " \r");
                came = true;
                waitFrom = SystemClock.now;
                if (--waits == 0) waited();
            } else missed++;
        }
    }

    /** The engine computer of a 2006 on its own network, as it behaved in the car on 12/25/2026. */
    static final class Ecu {
        /** by number: the bytes it answers */
        final HashMap<String, String> values = new HashMap<String, String>();
        /** everything it was told, and when */
        final ArrayList<String> told = new ArrayList<String>();
        final ArrayList<Long> toldAt = new ArrayList<Long>();
        /** what is switched on: the first two bytes of the test, and the rest. It lets go 5 s after the last "we are here" */
        final HashMap<String, String> on = new HashMap<String, String>();
        /** trouble codes, "04460010": code, how, state */
        final ArrayList<String> codes = new ArrayList<String>();
        /** it says "not now" so many times to what gives something back */
        int offs;
        /** the end of the code list gets lost so many times */
        int torn;
        boolean silent, refuses, noPackets;
        /** this packet never gets to the cable */
        String lost = "";
        /** says nothing at all to this service */
        String deafTo = "";
        /** says this to what begins like that, and does nothing: "7FAE78", or "" for nothing at all */
        final HashMap<String, String> instead = new HashMap<String, String>();
        /** says "not now" to this service, once each */
        final ArrayList<String> notNow = new ArrayList<String>();
        long hereAt;
        /** packets it sends by itself */
        final HashMap<String, String[]> packets = new HashMap<String, String[]>();
        final ArrayList<String> sends = new ArrayList<String>();
        int sent;
        private long sentAt;
        int oil = 0x9E;

        Ecu() {
            values.put("000C", "0CE4");
            values.put("000E", "A2");
            values.put("12B4", "20");
            values.put("0010", "0312");
            values.put("0005", "7E");
            values.put("1470", "4A");
            values.put("1154", "78");
            values.put("0041", "00076100");
            values.put("0042", "3840");
        }

        private static String wire(String data) {
            return "7E8 " + Signals.spaced(String.format("%02X", data.length() / 2) + data);
        }

        /** All relays that are on, for whoever wants to see the fans. */
        String on(String id) {
            String v = on.get(id);
            return v == null ? "" : v;
        }

        java.util.List<String> told(String d) {
            ArrayList<String> a = new ArrayList<String>();
            told.add(d);
            toldAt.add(SystemClock.now);
            turn();
            if (silent || (!deafTo.isEmpty() && d.startsWith(deafTo))) return a;
            for (String k : instead.keySet()) if (d.startsWith(k)) {
                if (!instead.get(k).isEmpty()) a.add(wire(instead.get(k)));
                return a;
            }
            String service = d.substring(0, 2), yes = String.format("%02X", Integer.parseInt(service, 16) + 0x40);
            if (notNow.remove(service)) {
                a.add(wire("7F" + service + "22"));
                return a;
            }
            if (service.equals("3E")) {
                hereAt = SystemClock.now;
                a.add(wire("7E"));
            } else if (service.equals("22")) {
                String v = values.get(d.substring(2));
                a.add(wire(v == null || refuses ? "7F2231" : yes + d.substring(2) + v));
            } else if (d.equals("1A6D")) a.add(wire("5A6D" + String.format("%02X", oil)));
            else if (service.equals("3B") && d.length() == 6) {
                oil = Integer.parseInt(d.substring(4), 16);
                a.add(wire("7B6D"));
            } else if (service.equals("AE")) {
                hereAt = SystemClock.now;
                if (d.substring(4).matches("0+") && offs-- > 0) {
                    a.add(wire("7FAE22"));
                    return a;
                }
                if (d.substring(4).matches("0+")) on.remove(d.substring(2, 4));
                else if (!refuses) on.put(d.substring(2, 4), d.substring(4));
                a.add(wire(refuses && !d.substring(4).matches("0+") ? "7FAE22" : "EE" + d.substring(2, 4)));
            } else if (service.equals("2C")) {
                packets.put(d.substring(2, 4), new String[]{d.substring(4, 8), d.length() > 8 ? d.substring(8, 12) : ""});
                a.add(wire(noPackets ? "7F2C31" : "6C" + d.substring(2, 4)));
            } else if (d.startsWith("AA04")) {
                hereAt = SystemClock.now;
                sends.clear();
                for (int i = 4; i < d.length(); i += 2) sends.add(d.substring(i, i + 2));
                sentAt = SystemClock.now;
            } else if (d.equals("AA00")) sends.clear();
            else if (d.equals("A981FF")) {
                for (String c : codes) a.add("5E8 " + Signals.spaced("81" + c + "000000") + " <DATA ERROR");
                if (torn-- <= 0) a.add("5E8 81 00 00 00 FF 00 00 00 <DATA ERROR");
            } else if (d.equals("04")) {
                codes.clear();
                a.add(wire("44"));
            } else a.add(wire("7F" + service + "11"));
            return a;
        }

        /** What it says by itself now. */
        java.util.List<String> turn() {
            ArrayList<String> a = new ArrayList<String>();
            if (silent) return a;
            if (SystemClock.now - hereAt > 4900 && (!on.isEmpty() || !sends.isEmpty())) {
                on.clear();
                sends.clear();
                a.add("7E8 01 60");
            }
            if (!sends.isEmpty() && SystemClock.now - sentAt >= 25) {
                sentAt = SystemClock.now;
                for (String id : sends) {
                    String[] p = packets.get(id);
                    if (p == null || id.equals(lost)) continue;
                    String v = values.get(p[0]) + (p[1].isEmpty() ? "" : values.get(p[1]));
                    a.add("5E8 " + Signals.spaced((id + v + "00000000000000").substring(0, 16)) + " <DATA ERROR");
                    sent++;
                }
            }
            return a;
        }
    }

    /** The body's side of a 2006 engine: it knows its codes there and nothing else. Of a 2004: everything. */
    Ls6 ls6() {
        return new Ls6(this);
    }

    static final class Ls6 implements java.util.function.Consumer<String> {
        final Rig r;
        final HashMap<String, String> values = new HashMap<String, String>();
        final HashMap<String, String> on = new HashMap<String, String>();
        long hereAt;
        int oil = 0x50;
        boolean silent;
        /** and whoever else thinks in this car */
        java.util.function.Consumer<String> more;

        Ls6(Rig r) {
            this.r = r;
            values.put("000C", "0B B8");
            values.put("0005", "7D");
            values.put("119F", "50");
            r.device.module = this;
        }

        @Override
        public void accept(String f) {
            if (more != null) more.accept(f);
            if (SystemClock.now - hereAt > 4900) on.clear();
            if (silent || f.isEmpty()) return;
            if (f.equals("6C FE F1 3F")) hereAt = SystemClock.now;
            if (!f.startsWith("6C 10 F1 ")) return;
            String d = f.substring(9);
            if (d.startsWith("22 ") && d.endsWith(" 01")) {
                String n = d.substring(3, 8), v = values.get(n.replace(" ", ""));
                r.device.hear("6C F1 10 " + (v == null ? "7F 22 " + n + " 01 12" : "62 " + n + " " + v));
            } else if (d.equals("3C 6D")) r.device.hear("6C F1 10 7C 6D " + Signals.hex(oil));
            else if (d.startsWith("3B 6D ")) {
                oil = Integer.parseInt(d.substring(6), 16);
                r.device.hear("6C F1 10 7B 6D");
            } else if (d.startsWith("AE ")) {
                hereAt = SystemClock.now;
                if (d.substring(6).matches("[0 ]+")) on.remove(d.substring(3, 5));
                else on.put(d.substring(3, 5), d.substring(6));
                r.device.hear("6C F1 10 EE " + d.substring(3, 5));
            }
        }
    }

    /** What both adapters do with the engine's own network. */
    private abstract class Sink implements BusAdapter.Sink {
        @Override
        public void answer(String frame, java.util.List<int[]> data, String trouble) {
            Runnable todo = Sender.engineSaid(frame, data, trouble, SystemClock.now);
            if (todo != null) main(todo);
        }

        @Override
        public void packet(int[] d) {
            for (Runnable todo : Fast.packet(d, SystemClock.now)) main(todo);
        }
    }

    /** Next to a box: the cable goes into the OBD port and belongs to the engine. */
    void plug(Ecu e) {
        final Tool t = new Tool();
        cable = t;
        ownBroken = null;
        own = new ObdLinkAdapter(t, new Sink() {
            @Override
            public void frame(int[] f) {
                t.wrong.add("a body message from the engine's cable");
            }

            @Override
            public void quiet() {
                t.wrong.add("the engine's cable says that the car sleeps");
            }

            @Override
            public void sent(String frame) {
            }

            @Override
            public void failed(String frame, String why, boolean again) {
                t.wrong.add("failed: " + why);
            }

            @Override
            public void said(String what) {
            }
        }, true);
        if (!own.begin()) ownBroken = "did not begin";
        t.real(e);
        Sender.engineOpened();
    }

    void unplug(String why) {
        own = null;
        Sender.engineClosed(why);
    }

    Rig(boolean tool) {
        this(tool, null);
    }

    /** ecu: with the cable, the engine computer in the port. */
    Rig(boolean tool, Ecu ecu) {
        // nothing left of the last test, and of its jobs
        if (Job.busy()) Job.now().stop("");
        Fans.end("");
        Trial.stop("");
        Sender.engineClosed("another test");
        Codes.forget();
        Job.shelf = null;
        CarLink.parked = false;
        quiet = false;
        carAt = 0;
        car = new CarState(new CarState.Events() {
            @Override
            public void warning(String text, boolean on) {
                events.add("warning " + text + " " + on);
            }

            @Override
            public void warningDropped(String text) {
                events.add("dropped " + text);
            }

            @Override
            public void open(int part, boolean isOpen) {
                events.add("open " + part + " " + isOpen);
                Car.open = isOpen ? Car.open | 1 << part : Car.open & ~(1 << part);
            }

            @Override
            public void driver(int number) {
                events.add("driver " + number);
            }

            @Override
            public void traction(int state) {
                events.add("traction " + state);
                Car.traction = state;
                AtStart.mode();
            }

            @Override
            public void sideG(float g) {
            }

            @Override
            public void trip(double miles, double gallons) {
            }

            @Override
            public void keyTurned() {
                events.add("key turned");
                Sender.newKey();
            }

            @Override
            public void keyOn() {
                events.add("key on");
                Sender.keyOn();
            }

            @Override
            public void key(int position) {
                KeyOff.position(position);
                Amp.key(position);
            }

            @Override
            public void airBagUnsure() {
                Codes.airBag();
            }

            @Override
            public void engine(boolean runs, boolean first) {
                AtStart.engine(runs, first);
            }

            @Override
            public void lights(boolean night, int dimmer) {
                events.add("lights " + night + " " + dimmer);
            }

            @Override
            public void headlamps(boolean on) {
                events.add("headlamps " + on);
            }

            @Override
            public void satelliteTime(long utc) {
            }
        });
        device = tool ? new Tool() : new Box();
        BusAdapter.Sink sink = new Sink() {
            @Override
            public void packet(int[] d) {
                carAt = SystemClock.now;
                quiet = false;
                for (Runnable todo : Lane.packet(d, SystemClock.now)) main(todo);
            }

            @Override
            public void frame(int[] f) {
                boolean mine = Sender.echo(f);
                if (!mine && f[2] != Signals.TESTER && f[2] != Signals.RADIO) {
                    carAt = SystemClock.now;
                    quiet = false;
                }
                if (Signals.isPrivate(f)) return;
                if (!mine) Ear.heard(f, SystemClock.now);
                main(() -> {
                    Sender.missed(car);
                    if (!mine) car.frame(f, SystemClock.now);
                    Sender.heard(f, Signals.hex(f));
                    Codes.heard(Signals.hex(f));
                    Drl.heard(Signals.hex(f));
                });
            }

            @Override
            public void quiet() {
                quiet = true;
                Sender.drop();
                main(() -> {
                    car.quiet();
                    Sender.quiet();
                    AtStart.lost("the car is not heard any more");
                });
            }

            @Override
            public void sent(String frame) {
                Object what = Sender.landed(frame, true, false);
                main(() -> Sender.sent(frame, what));
            }

            @Override
            public void failed(String frame, String why, boolean again) {
                Object what = Sender.landed(frame, false, again);
                main(() -> Sender.failed(frame, what, why, again));
            }

            @Override
            public void said(String what) {
            }
        };
        adapter = tool ? new ObdLinkAdapter(device, sink) : new BoxAdapter(device, sink);
        Sender.allow(false);     // a new launcher: nothing left of the last test
        Sender.allow(true);
        Sender.newPort();
        if (!adapter.begin()) broken = "did not begin";
        // the clock of the tests stands still while it begins
        if (ecu != null) ((Tool) device).real(ecu);
        Engine.fresh(adapter.carries(Engine.ON_CAN));
        // the box is told once to keep its transmitter off, whatever was going on before
        if (!tool) {
            if (!device.wrote.equals(java.util.Collections.singletonList("TX OFF"))) broken = "the box was not told to keep still";
            device.wrote.clear();
        }
        Sender.connected();
    }

    /** What the last test still owed to its car is not the next one's. */
    static void fresh() {
        Sender.allow(false);
        Sender.allow(true);
        // and its motors have rested
        for (Rest m : new Rest[]{Rest.PUMP, Rest.STARTER, Rest.SPEED}) m.on(-100000L);
        for (String field : new String[]{"heldBefore", "engineBefore"}) try {
            java.lang.reflect.Field f = Sender.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(null, null);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    /** Lets time pass in steps of 10 ms, or as step says; the car says something every 100 ms when it is awake. */
    void run(long ms, boolean carTalks) {
        for (long t = 0; t < ms; t += step) {
            SystemClock.now += step;
            if (carTalks && t % talkEvery < step) device.hear(talk);
            if (device.module != null && !device.deaf) device.module.accept("");
            if (device instanceof Tool) ((Tool) device).turn();
            // as in CarLink: with the key off only what still has to be let go
            String b = Sender.turn(adapter, SystemClock.now, talking() && (!parked || Sender.showUnfinished()));
            if (b != null) broken = b;
            if (adapter.lost() != null) broken = adapter.lost();
            adapter.poll(SystemClock.now);
            if (own != null) {
                cable.turn();
                String c = Sender.engineTurn(own, SystemClock.now);
                if (c == null) c = own.lost();
                if (c == null) own.poll(SystemClock.now);
                else {
                    ownBroken = c;
                    unplug(c);
                }
            }
            if (!stalled) Handler.run();
        }
    }
}
