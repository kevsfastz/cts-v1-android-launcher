package ctsv.dash;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * The launcher's line to the car: finds the adapter on the USB, keeps it open, hands what the car says to CarState and
 * lets Sender put frames on the bus. It lives in the process, not in the screen, so it goes on while another app is in
 * front.
 *
 * Two threads: the reader (class Reader) talks to the adapter; everything the car says is handled on the main thread.
 */
final class CarLink {
    private CarLink() {
    }

    private static final String PERMISSION = "ctsv.dash.USB_PERMISSION";
    static final float TANK_GALLONS = 17.5f;

    private static final Handler h = new Handler(Looper.getMainLooper());
    private static Context app;
    private static UsbManager usb;
    private static Reader reader;
    private static CarState car;
    private static boolean open;
    private static String adapter = "";

    /** the driver turned the box off in Settings; it stays off through a key-on */
    private static volatile boolean switchedOff;
    /** its USB power is off because the key is */
    static volatile boolean parked;
    private static long poweredAt = -60000L;

    static volatile Runnable onKeyOn;

    static boolean open() {
        return open;
    }

    static float speedMph() {
        return car == null || !open ? Float.NaN : (float) car.speedMph(SystemClock.elapsedRealtime());
    }

    static String adapter() {
        return open ? adapter : "";
    }

    // ---------- the car's values, for the screens ----------

    /** Puts what the car said into Car, in the units the screens use. */
    static void fill() {
        if (car == null || !open) return;
        long now = SystemClock.elapsedRealtime();
        Car.rpm = (float) car.rpm;
        Car.speed = (float) car.speedMph(now);
        Car.coolantF = wholeF(car.coolantC);
        Car.transF = wholeF(car.transC);
        Car.intakeF = wholeF(car.intakeC);
        Car.oilPsi = (float) (car.oilKpa / 6.89476);
        Car.batteryV = (float) car.volts;
        Car.outsideF = (float) (car.outsideC() * 9 / 5 + 32);
        Car.fuelPct = kept("c2_fuelPct", car.fuelPct);
        Car.mpgAvg = kept("c2_mpgAvg", car.averageMpg);
        Car.avgSpeedMph = kept("c2_avgMph", car.averageMph);
        Car.rangeMi = Car.fuelPct / 100f * TANK_GALLONS * Car.mpgAvg;
        Car.oilLife = (float) car.oilLifePct;
        Car.mpgInst = (float) car.economyMpg(now);
        Car.lateralG = (float) car.sideG();
    }

    /** the cluster shows whole degrees, rounded down */
    private static float wholeF(double c) {
        return (float) Math.floor(c * 9 / 5 + 32);
    }

    private static final Map<String, Float> KEPT = new HashMap<String, Float>();

    /** A value the car says seldom: the last one stands until it says a new one, also over a restart. */
    private static float kept(String key, double said) {
        Float last = KEPT.get(key);
        if (last == null) {
            last = Prefs.of(app).getFloat(key, Float.NaN);
            KEPT.put(key, last);
        }
        if (Double.isNaN(said)) return last;
        float v = (float) said;
        if (Float.isNaN(last) || Math.abs(v - last) > 0.05f) {
            KEPT.put(key, v);
            Prefs.of(app).edit().putFloat(key, v).apply();
        }
        return v;
    }

    static void again() {
        if (car != null && open) car.again();
    }

    // ---------- start, power ----------

    private static void init(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        SharedPreferences sp = Prefs.of(app);
        Sender.allowed = sp.getBoolean("sending", true);
        switchedOff = !sp.getBoolean("boxPower", true);
        car = new CarState(TELL);
        // Android may start this process without a screen: the amplifier must still get the driver's settings
        Sound.load(app);
    }

    static void start(Context c) {
        init(c);
        if (reader != null) {
            reader.wake();
            return;
        }
        PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
        power(c, pm == null || pm.isInteractive(), "launcher start");
        usb = (UsbManager) app.getSystemService(Context.USB_SERVICE);
        if (usb == null) {
            Journal.warn("box: this unit cannot be a USB host");
            return;
        }
        IntentFilter f = new IntentFilter(PERMISSION);
        f.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
        f.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        app.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(intent.getAction())) {
                    UsbDevice d = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                    if (d != null) reader.gone = d.getDeviceName();
                }
                reader.wake();
            }
        }, f);
        reader = new Reader();
        reader.start();
    }

    /** The adapter was plugged in, or Android started this process for something else: listen even without a screen. */
    static void nudge(Context c) {
        if (reader != null) {
            reader.wake();
            return;
        }
        if (LauncherActivity.alive) return;
        final Context a = c.getApplicationContext();
        if (Startup.bootAnimationRunning()) {
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    nudge(a);
                }
            }, 3000L);
            return;
        }
        Journal.start(a);
        Car.load(a);
        start(a);
    }

    /** Settings: Box power. */
    static void switchPower(Context c, boolean on) {
        init(c);
        Prefs.of(c).edit().putBoolean("boxPower", on).apply();
        switchedOff = !on;
        if (on) poweredAt = -60000L;
        power(c, on, "Settings");
    }

    /** Takes our adapter off the USB in good order before its power goes. */
    private static final String DETACH = "for d in /sys/bus/usb/devices/1-*; do grep -qE '^(2341|0403)$' $d/idVendor 2>/dev/null && [ -e $d/remove ] && echo 1 > $d/remove; done; sleep 2\n";

    /** The USB socket's 5 V follow the key, so the box does not empty the battery. */
    static void power(Context c, boolean on, String why) {
        init(c);
        if (on && switchedOff) {
            if (parked) return;
            on = false;
            why = "Box power is off in Settings";
        }
        long now = SystemClock.elapsedRealtime();
        if (on && !parked && now - poweredAt < 15000L) return;
        // without a box the USB socket is none of our business
        if (!Prefs.of(app).getBoolean("boxSeen", false)) {
            parked = !on;
            if (on && reader != null) reader.wake();
            return;
        }
        // the job runs a little later: it looks once more at what is wanted by then
        String want = RootJob.mark(app, "usbwant", on ? "on" : "off");
        String head = "[ \"$(cat " + want + ")\" = " + (on ? "on" : "off") + " ] || { echo " + (on ? "on" : "off") + "-not-wanted > $STATE; exit; }\n";
        // the radio's own key signal: a new drive, whatever went wrong in the last one
        if (on && parked) Sender.newKey();
        parked = !on;
        Journal.note("box: power " + (on ? "on" : "off") + " (" + why + ")");
        if (!on) {
            RootJob.run(app, "usboff", head + DETACH + "dumpsys usb set-port-roles otg sink device\necho off > $STATE", "off", why, 7000L);
            return;
        }
        poweredAt = now;
        RootJob.run(app, "usbon", head + "dumpsys usb | grep -q 'currentPowerRole=sink' && dumpsys usb set-port-roles otg source host\n"
                + "echo on > $STATE", "on", why);
        if (reader != null) reader.wake();
    }

    // ---------- from the reader to the main thread ----------

    private static final ArrayDeque<Runnable> inbox = new ArrayDeque<Runnable>();
    private static boolean emptying;

    /** In order, and without one message per frame: the bus says some fifty things a second. */
    private static void post(Runnable r) {
        synchronized (inbox) {
            // a main thread that hangs for minutes: what the car said meanwhile may get lost, but nothing else
            if (inbox.size() > 5000) return;
        }
        control(r);
    }

    /** Connected, let go, asleep, sent, failed: never dropped. */
    private static void control(Runnable r) {
        synchronized (inbox) {
            inbox.add(r);
            if (emptying) return;
            emptying = true;
        }
        h.post(empty);
    }

    private static final Runnable empty = new Runnable() {
        @Override
        public void run() {
            // in portions, so a burst cannot hold up the screen
            for (int n = 0; n < 150; n++) {
                Runnable r;
                synchronized (inbox) {
                    r = inbox.poll();
                    if (r == null) {
                        emptying = false;
                        return;
                    }
                }
                try {
                    r.run();
                } catch (RuntimeException e) {
                    Journal.warn("box: a frame could not be handled", e);
                }
            }
            h.post(this);
        }
    };

    private static void opened(String name) {
        LauncherActivity.endDemo();
        open = true;
        adapter = name;
        car.forget();
        Sender.connected();
        Journal.note("box: connected, " + name);
        BusLog.connected(true);
    }

    private static void closed(String why) {
        open = false;
        Sender.disconnected();
        CarMenu.forget("Car not connected.");
        settleTrip();
        OilWatch.reset();
        car.forget();
        Journal.note("box: let go: " + why);
        BusLog.connected(false);
    }

    private static void heard(int[] f) {
        if (!open || Signals.isPrivate(f)) return;
        long now = SystemClock.elapsedRealtime();
        String name = car.frame(f, now);
        String bytes = Signals.hex(f);
        int key = f.length > 3 ? Signals.key(f[1], f[2], f[3]) : 0;
        if (key == Signals.RPM || key == Signals.OIL_PRESSURE) OilWatch.look(car.oilKpa / 6.89476, car.rpm);
        BusLog.add(bytes, f, name);
        Sender.heard(f, bytes);
        Codes.heard(bytes);
        Drl.heard(bytes);
        CarMenu.heard(bytes);
    }

    private static void quiet() {
        if (!open) return;
        car.quiet();
        OilWatch.reset();
        Sender.quiet();
        CarMenu.forget("The car sleeps. Turn the key on and open this page again.");
        settleTrip();
    }

    // ---------- what CarState reports ----------

    private static final long TRIP_MS = 5000L;
    private static double miles, gallons;
    private static boolean tripDue;
    private static long tripAt;

    /** the trip is written to storage, so not for every hundred feet */
    static void settleTrip() {
        if (!tripDue) return;
        Trip.add(app, (float) miles, (float) gallons);
        miles = gallons = 0;
        tripDue = false;
        tripAt = SystemClock.elapsedRealtime();
    }

    private static final CarState.Events TELL = new CarState.Events() {
        @Override
        public void warning(String text, boolean on) {
            Warn.set(text, on, "");
        }

        @Override
        public void warningDropped(String text) {
            Warn.drop(text);
        }

        @Override
        public void open(int part, boolean isOpen) {
            Car.tick(0f);
            Car.setOpen(part == CarState.TRUNK ? Car.TRUNK : 1 << part, isOpen);
        }

        @Override
        public void driver(int d) {
            Car.setDriver(app, d);
        }

        @Override
        public void traction(int state) {
            Car.setTraction(state);
        }

        @Override
        public void sideG(float g) {
            Car.sawG(app, g);
        }

        @Override
        public void trip(double mi, double gal) {
            miles += mi;
            gallons += gal;
            tripDue = true;
            if (!Trip.fed || SystemClock.elapsedRealtime() - tripAt >= TRIP_MS) settleTrip();
        }

        @Override
        public void keyTurned() {
            Sender.newKey();
        }

        @Override
        public void keyOn() {
            Runnable k = onKeyOn;
            if (k != null) h.post(k);
            Sender.keyOn();
        }

        @Override
        public void lights(boolean night, int dimmer) {
            Dim.set(app, night, dimmer);
        }

        @Override
        public void headlamps(boolean on) {
            Dim.headlamps(app, on);
        }

        @Override
        public void satelliteTime(long utc) {
            Clock.gps(utc, SystemClock.elapsedRealtime());
        }
    };

    static long voltsAt() {
        return car.voltsAt;
    }

    static long oilLifeAt() {
        return car.oilLifeAt;
    }

    /** The car is awake and we hear it. Any thread. */
    static boolean talking() {
        Reader r = reader;
        return r != null && r.talking(SystemClock.elapsedRealtime());
    }

    // ---------- the reader ----------

    /** Is this USB device one we know how to talk to? */
    static boolean known(UsbDevice d) {
        return (d.getVendorId() == 0x2341 && d.getProductId() == 0x0074) || UsbPort.isFtdi(d);
    }

    private static final class Reader extends Thread {
        private static final long RETRY_MS = 1000L, RETRY_MOST_MS = 15000L;
        /** an adapter that says nothing at all is opened again; so is one that lost the car */
        private static final long SILENT_MS = 5000L, DEAF_MS = 10000L, DEAF_COLD_MS = 30000L, DEAF_MOST_MS = 60000L, SLEPT_MS = 2000L;
        /** after this long without an adapter the USB socket is switched off and on, a few times at most */
        private static final long MISSING_MS = 20000L, RESET_GAP_MS = 60000L;
        private static final int RESETS = 3;

        private final Object lock = new Object();
        private boolean woken;
        volatile String gone;

        private String said = "", asked;
        private long missingSince = -1, resetAt = -RESET_GAP_MS, sleptWhenMissing = -1, patience = DEAF_COLD_MS;
        private int resets;

        private volatile long carAt;
        private volatile boolean quiet;

        Reader() {
            super("car-link");
            setDaemon(true);
        }

        void wake() {
            synchronized (lock) {
                woken = true;
                lock.notifyAll();
            }
        }

        private boolean pause(long ms) throws InterruptedException {
            synchronized (lock) {
                if (!woken) lock.wait(ms);
                boolean w = woken;
                woken = false;
                return w;
            }
        }

        private void say(String what) {
            if (what.equals(said)) return;
            said = what;
            Journal.note("box: " + what);
        }

        private long slept() {
            return SystemClock.elapsedRealtime() - SystemClock.uptimeMillis();
        }

        @Override
        public void run() {
            long wait = RETRY_MS;
            while (true) {
                try {
                    BusAdapter a = null;
                    String name = null;
                    try {
                        // a cable in the other USB socket keeps its power with the key off: it is left alone until the next key-on
                        UsbDevice d = parked ? null : find();
                        if (d != null) {
                            name = d.getDeviceName();
                            a = connect(d, name);
                        }
                    } catch (IOException e) {
                        say("on the USB, but " + e.getMessage());
                    } catch (RuntimeException e) {
                        say("USB: " + e);
                    }
                    if (a == null) {
                        wait = pause(wait) ? RETRY_MS : Math.min(wait * 2, RETRY_MOST_MS);
                        continue;
                    }
                    wait = RETRY_MS;
                    said = "";
                    found();
                    listen(a, name);
                    pause(RETRY_MS);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }

        private UsbDevice find() {
            UsbDevice cable = null;
            for (UsbDevice d : usb.getDeviceList().values()) {
                if (!known(d)) continue;
                if (!UsbPort.isFtdi(d)) return d;
                cable = d;
            }
            if (cable != null) return cable;
            asked = null;
            say("nothing on the USB");
            missing();
            return null;
        }

        private BusAdapter connect(UsbDevice d, String name) throws IOException {
            if (!usb.hasPermission(d)) {
                if (!name.equals(asked)) {
                    asked = name;
                    say("asking Android for it");
                    usb.requestPermission(d, PendingIntent.getBroadcast(app, 0, new Intent(PERMISSION).setPackage(app.getPackageName()), 0));
                }
                return null;
            }
            asked = null;
            boolean cable = UsbPort.isFtdi(d);
            UsbPort port = UsbPort.open(usb, d, cable ? ObdLinkAdapter.BAUD : BoxAdapter.BAUD);
            BusAdapter a = cable ? new ObdLinkAdapter(port, sink) : new BoxAdapter(port, sink);
            if (a.begin()) return a;
            a.close();
            throw new IOException("it does not answer like an OBDLink");
        }

        private final BusAdapter.Sink sink = new BusAdapter.Sink() {
            @Override
            public void frame(final int[] f) {
                if (f.length < 3) return;
                // a scan tool's questions and our own frames do not prove that the car is awake
                if (f[2] != Signals.TESTER && f[2] != Signals.RADIO && !(f.length > 3 && f[3] == Signals.TESTER)) {
                    carAt = SystemClock.elapsedRealtime();
                    quiet = false;
                }
                post(new Runnable() {
                    @Override
                    public void run() {
                        heard(f);
                    }
                });
            }

            @Override
            public void quiet() {
                quiet = true;
                Sender.drop();
                control(new Runnable() {
                    @Override
                    public void run() {
                        CarLink.quiet();
                    }
                });
            }

            @Override
            public void sent(final String frame) {
                control(new Runnable() {
                    @Override
                    public void run() {
                        Sender.sent(frame);
                    }
                });
            }

            @Override
            public void failed(final String frame, final String why, final boolean again) {
                // at once, here: the main thread may be busy, and nothing more may go out in the meantime
                if (!again) Sender.halt();
                control(new Runnable() {
                    @Override
                    public void run() {
                        Sender.failed(frame, why, again);
                    }
                });
            }

            @Override
            public void said(String what) {
                Journal.debug("box: " + what);
            }
        };

        private void listen(final BusAdapter a, String name) {
            gone = null;
            carAt = 0;
            quiet = false;
            Sender.newPort();
            final String kind = a.name();
            control(new Runnable() {
                @Override
                public void run() {
                    opened(kind);
                }
            });
            final String why = readUntilLost(a, name);
            try {
                a.close();
            } catch (RuntimeException ignored) {
            }
            control(new Runnable() {
                @Override
                public void run() {
                    closed(why);
                }
            });
        }

        /** Reads and writes until there is a reason to let go, and returns the reason. */
        private String readUntilLost(BusAdapter a, String name) {
            final long openedAt = SystemClock.elapsedRealtime(), sleptAtOpen = slept();
            long heardAt = openedAt, checkAt = openedAt + 2000L, limit = patience;
            boolean anything = false;
            try {
                while (true) {
                    long now = SystemClock.elapsedRealtime();
                    if (name.equals(gone)) return "unplugged";
                    // what the engine said last must not stand there at the next key-on
                    if (parked) return "the key is off";
                    if (slept() - sleptAtOpen >= SLEPT_MS) {
                        patience = DEAF_MS;
                        return "the unit slept";
                    }
                    // with the key off nothing goes out, however long its power takes to go
                    String broken = Sender.turn(a, now, talking(now) && !parked);
                    if (broken != null) return broken;
                    anything |= a.poll(now);
                    now = SystemClock.elapsedRealtime();
                    String lost = a.lost();
                    if (lost != null) return lost;
                    if (!anything && !quiet && now - openedAt >= SILENT_MS) return "it said nothing in " + SILENT_MS / 1000 + " s";
                    if (talking(now)) {
                        heardAt = now;
                        limit = DEAF_MS;
                        patience = DEAF_COLD_MS;
                    } else if (anything && !quiet && now - heardAt >= limit) {
                        patience = Math.min(limit * 2, DEAF_MOST_MS);
                        return "nothing from the car in " + limit / 1000 + " s, and no word that the bus sleeps";
                    }
                    if (now >= checkAt) {
                        checkAt = now + 2000L;
                        if (!usb.getDeviceList().containsKey(name)) return "no longer on the USB";
                    }
                }
            } catch (RuntimeException e) {
                return "reading failed: " + e;
            }
        }

        boolean talking(long now) {
            return !quiet && carAt > 0 && now - carAt < 3000L;
        }

        private void missing() {
            // without a box the USB socket belongs to other things: a music stick, a phone on a cable
            if (parked || !Prefs.of(app).getBoolean("boxSeen", false)) {
                missingSince = -1;
                return;
            }
            long up = SystemClock.uptimeMillis(), slept = slept();
            if (sleptWhenMissing < 0 || slept - sleptWhenMissing > 1000L) {
                sleptWhenMissing = slept;
                resets = 0;
                missingSince = up;
            }
            if (missingSince < 0) missingSince = up;
            if (up - missingSince < MISSING_MS || up - resetAt < RESET_GAP_MS || resets >= RESETS) return;
            resets++;
            resetAt = up;
            Journal.note("box: missing for " + (up - missingSince) / 1000 + " s, USB socket off and on (" + resets + " of " + RESETS + ")");
            RootJob.run(app, "usbreset", "[ \"$(cat " + RootJob.path(app, "usbwant") + ")\" = off ] && { echo reset-not-wanted > $STATE; exit; }\n"
                    + DETACH + "dumpsys usb set-port-roles otg sink device\nsleep 3\n"
                    + "dumpsys usb set-port-roles otg source host\necho reset > $STATE", "reset", "box missing", 10000L);
        }

        private void found() {
            if (resets > 0) Journal.note("box: back after " + resets + " USB resets");
            if (!Prefs.of(app).getBoolean("boxSeen", false)) Prefs.of(app).edit().putBoolean("boxSeen", true).apply();
            missingSince = -1;
            resets = 0;
            sleptWhenMissing = slept();
        }
    }
}
