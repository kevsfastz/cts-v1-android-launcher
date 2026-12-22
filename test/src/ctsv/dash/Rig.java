package ctsv.dash;

import android.os.Handler;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashMap;

/** A car on a table: a box or a scan tool, a bus that answers like the real one, and the launcher's own code between them. */
final class Rig {
    static CarState car;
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

        @Override
        void took(String s) {
            if (listening) {
                // any character ends the listening and is thrown away
                listening = false;
                toRadio.append("STOPPED\r\r>");
                return;
            }
            String c = s.trim();
            if (c.length() == 0) toRadio.append("\r>");
            else if (c.equals("STDI")) toRadio.append("STDI\rOBDLink EX r2.5.1\r\r>");
            else if (c.equals("ATZ")) toRadio.append("\r\rELM327 v1.4b\r\r>");
            else if (c.equals("STMA")) listening = true;
            else if (c.startsWith("STPX ")) send(c);
            else toRadio.append("OK\r\r>");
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
            transmit((m.group(1) + m.group(2)).replaceAll("(..)(?!$)", "$1 "));
            sending = false;
            if (toRadio.length() == before) toRadio.append("NO DATA\r");
            toRadio.append("\r>");
        }

        @Override
        void hear(String frame) {
            if (listening || sending) toRadio.append(withCrc(frame)).append(" \r");
            else missed++;
        }
    }

    Rig(boolean tool) {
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
            }

            @Override
            public void driver(int number) {
                events.add("driver " + number);
            }

            @Override
            public void traction(int state) {
                events.add("traction " + state);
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
        BusAdapter.Sink sink = new BusAdapter.Sink() {
            @Override
            public void frame(int[] f) {
                if (f[2] != Signals.TESTER && f[2] != Signals.RADIO) {
                    carAt = SystemClock.now;
                    quiet = false;
                }
                if (Signals.isPrivate(f)) return;
                main(() -> {
                    car.frame(f, SystemClock.now);
                    Sender.heard(f, Signals.hex(f));
                });
            }

            @Override
            public void quiet() {
                quiet = true;
                Sender.drop();
                main(() -> {
                    car.quiet();
                    Sender.quiet();
                });
            }

            @Override
            public void sent(String frame) {
                main(() -> Sender.sent(frame));
            }

            @Override
            public void failed(String frame, String why, boolean again) {
                if (!again) Sender.halt();
                main(() -> Sender.failed(frame, why, again));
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
        // the box is told once to keep its transmitter off, whatever was going on before
        if (!tool) {
            if (!device.wrote.equals(java.util.Collections.singletonList("TX OFF"))) broken = "the box was not told to keep still";
            device.wrote.clear();
        }
        Sender.connected();
    }

    /** Lets time pass in steps of 10 ms; the car says something every 100 ms when it is awake. */
    void run(long ms, boolean carTalks) {
        for (long t = 0; t < ms; t += 10) {
            SystemClock.now += 10;
            if (carTalks && t % 100 == 0) device.hear("88 1B 10 10 0D C9");
            String b = Sender.turn(adapter, SystemClock.now, talking() && !parked);
            if (b != null) broken = b;
            if (adapter.lost() != null) broken = adapter.lost();
            adapter.poll(SystemClock.now);
            if (!stalled) Handler.run();
        }
    }
}
