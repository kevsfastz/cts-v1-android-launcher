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
    static final float TANK_GALLONS = (float) Limits.TANK_GALLONS;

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
    private static volatile long parkedAt;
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
        Car.rpm = (float) car.rpmShown();
        Car.speed = (float) car.speedMph(now);
        Car.coolantF = wholeF(car.coolantC);
        Car.transF = wholeF(car.transC);
        Car.intakeF = wholeF(car.intakeC);
        Car.oilPsi = (float) (car.oilShown() / 6.89476);
        Car.batteryV = (float) car.volts;
        Car.outsideF = (float) (car.outsideC() * 9 / 5 + 32);
        Car.fuelPct = kept(Counters.FUEL_LEFT, car.fuelPct);
        Car.mpgAvg = kept(Counters.MPG, car.averageMpg);
        Car.avgSpeedMph = kept(Counters.MPH, car.averageMph);
        Car.rangeMi = Car.fuelPct / 100f * TANK_GALLONS * Car.mpgAvg;
        Car.oilLife = (float) car.oilLifePct;
        Car.mpgInst = (float) car.economyMpg(now);
        Car.lateralG = (float) car.sideG();
        // the number of now, not the one it came with
        if (car.batteryLow() && Warn.on(Warn.BATTERY_LOW)) Warn.set(Warn.BATTERY_LOW, true, String.format(java.util.Locale.US, "%.1f V", car.volts));
        startVolts();
    }

    /** the cluster shows whole degrees, rounded down */
    private static float wholeF(double c) {
        return (float) Math.floor(c * 9 / 5 + 32);
    }

    /** A value the car says seldom: the last one stands until it says a new one, also over a restart. */
    private static float kept(String key, double said) {
        float last = Counters.number(key), v = (float) said;
        if (Double.isNaN(said)) return last;
        if (Float.isNaN(last) || Math.abs(v - last) > 0.05f) {
            Counters.put(key, v);
            Counters.look();
        }
        return v;
    }

    private static float startV = Float.NaN;
    private static long startWall = -1, startOf;

    /** The lowest voltage at the last start that was heard from its beginning, also from before the radio slept; NaN = none yet. */
    static float startVolts() {
        if (app == null) return Float.NaN;
        if (startWall < 0) {
            startV = Prefs.of(app).getFloat("startVolts", Float.NaN);
            startWall = Prefs.of(app).getLong("startVoltsAt", 0L);
        }
        if (car != null && open && !Double.isNaN(car.startVolts) && (car.startAt != startOf || (float) car.startVolts != startV)) {
            if (car.startAt != startOf) startWall = System.currentTimeMillis();
            startOf = car.startAt;
            startV = (float) car.startVolts;
            Prefs.of(app).edit().putFloat("startVolts", startV).putLong("startVoltsAt", startWall).apply();
        }
        // the engine was started before the radio knew the date
        if (startOf != 0 && !Today.known(startWall) && Today.known()) {
            startWall = Today.now() - (SystemClock.elapsedRealtime() - startOf);
            Prefs.of(app).edit().putLong("startVoltsAt", startWall).apply();
        }
        return startV;
    }

    /** when that was, by the radio's clock */
    static long startVoltsAt() {
        return Math.max(0L, startWall);
    }

    static void again() {
        if (car != null && open) car.again();
    }

    /** It is plugged in, and Android has not allowed it: that is asked once for each time it is plugged in. */
    static boolean notAllowed() {
        return !open && reader != null && reader.asked != null;
    }

    // ---------- start, power ----------

    private static void init(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        Rest.begun(SystemClock.elapsedRealtime());
        CodeBook.shelf = new CodeBook.Shelf() {
            @Override
            public java.io.InputStream open(String name) throws java.io.IOException {
                return app.getAssets().open(name);
            }
        };
        SharedPreferences sp = Prefs.of(app);
        Sender.allowed = sp.getBoolean("sending", true);
        switchedOff = !sp.getBoolean("boxPower", true);
        car = new CarState(TELL);
        // Android may start this process without a screen: the amplifier must still get the driver's settings
        Sound.load(app);
        // the last light show was cut off with the launcher: the car has to hear that it is over
        SharedPreferences owed = Prefs.owed(app);
        if (owed.getString("show", null) != null) Sender.showOwed();
        // the same for a button that was still held
        String off = owed.getString("held", null);
        if (off != null) Sender.heldOwed(off);
        // and for what was switched on in the engine computer
        String on = owed.getString("engine", null);
        if (on != null) Sender.engineOwed(on);
        Sender.onEngine = note(owed, "engine");
        // what the car had before a job changed it: in the settings, so it lives through every update
        Job.shelf = new Kept(sp);
        Drl.sp = sp;
        Sender.onHeld = note(owed, "held");
        Sender.onShow = note(owed, "show");
        // a setting that can't be read, or that is none of ours, changes nothing in the car
        Map<String, ?> all = sp.getAll();
        AtStart.traction = AtStart.picked(all.get("startTraction"));
        AtStart.sweep = Boolean.TRUE.equals(all.get("startSweep"));
        StayOn.minutes = StayOn.picked(all.get("stayOnMin"));
        // what this start has had already is kept with the number of the radio's own start: after that one it is a new day
        final int boot = boot() * (AtStart.BITS + 1);
        warningsNoted(all.get("warnOn"));
        AtStart.store = new AtStart.Store() {
            @Override
            public int done() {
                int v = Prefs.of(app).getInt("startHad", -1);
                return v >= 0 && (v & ~AtStart.BITS) == boot ? v & AtStart.BITS : 0;
            }

            @Override
            public void done(int bits) {
                Prefs.of(app).edit().putInt("startHad", boot | bits).apply();
            }
        };
        // the words for the trouble codes are two large files: read before anybody needs them, and not by the screen's thread
        Thread words = new Thread("code book") {
            @Override
            public void run() {
                CodeBook.read();
            }
        };
        words.setDaemon(true);
        words.setPriority(Thread.MIN_PRIORITY);
        words.start();
    }

    private static final java.util.concurrent.ExecutorService notes = java.util.concurrent.Executors.newSingleThreadExecutor();

    /**
     * What the car still has to hear, in a small file of its own. It is on the storage before the first message goes out, so the
     * screen's thread does not wait for it, but the message does.
     */
    private static Sender.Note note(final SharedPreferences owed, final String name) {
        return new Sender.Note() {
            @Override
            public void note(final String what, final Runnable kept) {
                notes.execute(new Runnable() {
                    @Override
                    @android.annotation.SuppressLint("ApplySharedPref")
                    public void run() {
                        SharedPreferences.Editor e = owed.edit();
                        boolean ok = (what == null ? e.remove(name) : e.putString(name, what)).commit();
                        if (!ok) Journal.warn("send: the radio's storage did not take a note, so nothing goes out");
                        else if (kept != null) kept.run();
                    }
                });
            }
        };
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
                    if (d != null) reader.gone = line.gone = d.getDeviceName();
                }
                // somebody has changed something: a box that said nothing gets another try
                if (!PERMISSION.equals(intent.getAction())) reader.dumb = null;
                reader.wake();
                line.wake();
            }
        }, f);
        app.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String said = PhoneThere.said(intent.getStringExtra(PhoneThere.STATUS), intent.getStringExtra(PhoneThere.MODE), SystemClock.elapsedRealtime());
                if (said != null) Journal.note("usb: CarPlay or Android Auto " + said);
                // from now on he knows how it goes
                if (said != null && PhoneThere.connected() && !Prefs.of(context).getBoolean(PhoneThere.ONCE, false)) Prefs.of(context).edit().putBoolean(PhoneThere.ONCE, true).apply();
            }
        }, new IntentFilter(PhoneThere.SAYS));
        reader = new Reader();
        reader.start();
        line = new EngineLine();
        line.start();
    }

    /** The adapter was plugged in, or Android started this process for something else: listen even without a screen. */
    static void nudge(Context c) {
        // the page after three crashes uses nothing of the car: Android starts this process for other reasons too
        if (LastRun.loop()) return;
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

    /** The USB socket's 5 V follow the key, so the box does not empty the battery. */
    static void power(Context c, boolean on, String why) {
        init(c);
        if (on && switchedOff) {
            if (parked) return;
            on = false;
            why = "Box power is off in Settings";
        }
        long now = SystemClock.elapsedRealtime();
        if (!on) {
            KeyOff.radio(!switchedOff);
            GaugePast.left();
            if (!parked) parkedAt = now;
        }
        if (on && !parked && now - poweredAt < 15000L) return;
        // without a box the USB socket is none of our business
        if (!Prefs.of(app).getBoolean("boxSeen", false)) {
            // with the cable alone the car's own word about the key is often from before the connection
            if (on && parked) Sender.newKey();
            parked = !on;
            if (on && reader != null) reader.wake();
            return;
        }
        // the job runs a little later: it looks once more at what is wanted by then
        String want = RootJob.mark(app, "usbwant", on ? "on" : "off");
        String head = "[ \"$(cat " + want + ")\" = " + (on ? "on" : "off") + " ] || { echo " + (on ? "on" : "off") + "-not-wanted > $STATE; exit; }\n";
        // the radio's own key signal: a new drive, whatever went wrong in the last one
        boolean parkedBefore = parked;
        if (on && parked) {
            Sender.newKey();
            warningsOver();
        }
        parked = !on;
        Journal.note("box: power " + (on ? "on" : "off") + " (" + why + ")");
        if (!on) {
            // The key may be on again by then: on 12/28/2026, 16:34:05, the power went away 0.8 s after it, and the box was gone for seven seconds.
            // So it waits first and looks once more, and the job for "on" does not wait longer than this one takes
            RootJob.run(app, "usboff", "sleep 2\n" + head + PhoneThere.DETACH + "sleep 1\ndumpsys usb set-port-roles otg sink device\necho off > $STATE", "off", why, 9000L, new RootJob.Done() {
                @Override
                public void on(String state) {
                    if ("off".equals(state)) Journal.note("box: its USB power is off");
                }
            });
            return;
        }
        poweredAt = now;
        if (parkedBefore) PhoneThere.newKey(now);
        // the key goes further while a phone is on it already: its socket stays as it is
        else if (PhoneThere.onSocket()) {
            if (reader != null) reader.wake();
            return;
        }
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
        ThisCar.forget();
        World.anew();
        OptionSet.forget();
        Codes.forget();
        Engine.year = ThisCar.year();
        Sender.connected();
        Journal.note("box: connected, " + name);
        BusLog.connected(true);
    }

    private static final String SLEPT = "the unit slept";

    private static void closed(String why) {
        open = false;
        Sender.disconnected();
        AtStart.lost("the car is not connected any more");
        CarMenu.forget(Same.NO_CAR);
        Drl.forget(Same.NO_CAR);
        settle();
        OilWatch.reset();
        car.forget();
        if (parked || why.equals(SLEPT)) {
            warningsOver();
            GaugePast.left();
        }
        Fluids.lost();
        Journal.note("box: let go: " + why);
        BusLog.connected(false);
    }

    /** mine: said by us in the engine computer's name, see Sender.echo(): the car has said nothing. */
    private static void heard(int[] f, boolean mine) {
        if (!open) return;
        if (Signals.isPrivate(f)) {
            ThisCar.heard(f);
            return;
        }
        Miles.heard(f);
        long now = SystemClock.elapsedRealtime();
        Sender.missed(car);
        String name = mine ? null : car.frame(f, now);
        String bytes = Signals.hex(f);
        int key = f.length > 3 ? Signals.key(f[1], f[2], f[3]) : 0;
        if (!mine && (key == Signals.RPM || key == Signals.OIL_PRESSURE)) OilWatch.look(car);
        if (!mine && key == Signals.RPM) GaugeFeed.past(car.rpmShown(), now);
        // the car's own word that its key is off, also while another app is in front
        if (car.engineOff()) GaugePast.left();
        if (key == Signals.OIL_LIFE) ServiceLog.oilLife(car.oilLifePct);
        BusLog.add(bytes, f, name);
        Sender.heard(f, bytes);
        Codes.heard(bytes);
        Drl.heard(bytes);
        CarMenu.heard(bytes);
    }

    private static void quiet() {
        if (!open) return;
        car.quiet();
        Fluids.lost();
        OilWatch.reset();
        Sender.quiet();
        // a loose plug looks the same: only the key's position, or the radio's own key signal, make a new start of it
        AtStart.lost("the car is not heard any more");
        CarMenu.forget(Sender.SLEEPS);
        Drl.forget(Sender.why());
        settle();
    }

    // ---------- what CarState reports ----------

    private static final long TRIP_MS = 5000L;
    private static double miles, gallons;
    private static boolean tripDue;
    private static long tripAt;

    /** The car goes to sleep, the cable is gone, or the key goes off: what was counted is written down. */
    static void settle() {
        settleTrip();
        Counters.settle();
    }

    /** not for every hundred feet */
    static void settleTrip() {
        if (!tripDue) return;
        Trip.add((float) miles, (float) gallons);
        miles = gallons = 0;
        tripDue = false;
        tripAt = SystemClock.elapsedRealtime();
    }

    private static String noted = "";

    /** What is on is known after a restart of the launcher too, as long as the radio is the same and nobody has heard that the key was off. */
    private static void noteWarnings() {
        String s = car == null ? "" : car.standing();
        if (s.equals(noted)) return;
        noted = s;
        Prefs.of(app).edit().putString("warnOn", s.isEmpty() ? "" : boot() + "/" + System.currentTimeMillis() + "/" + s).apply();
    }

    private static int boot() {
        return android.provider.Settings.Global.getInt(app.getContentResolver(), "boot_count", 0);
    }

    private static void warningsNoted(Object kept) {
        String[] w = kept instanceof String ? ((String) kept).split("/") : new String[0];
        if (w.length != 3 || !w[0].equals("" + boot()) || !w[1].matches("\\d{1,15}")) return;
        noted = w[2];
        // the radio has ended the launcher after the key was off: that is over
        if (LastRun.byKey()) {
            noteWarnings();
            return;
        }
        // it was in this start of the radio: more than that is a clock that was set right in between
        long up = SystemClock.elapsedRealtime();
        car.stood(w[2], Math.max(0, Math.min(up, System.currentTimeMillis() - Long.parseLong(w[1]))), up);
    }

    /** The key is off: what was on is over, and is said again when it is still so. */
    private static void warningsOver() {
        if (car == null) return;
        car.over();
        noteWarnings();
    }

    private static final CarState.Events TELL = new CarState.Events() {
        @Override
        public void warning(String text, boolean on) {
            Warn.set(text, on, on && text.equals(Warn.BATTERY_LOW) ? String.format(java.util.Locale.US, "%.1f V", car.volts) : "");
            noteWarnings();
        }

        @Override
        public void warningDropped(String text) {
            Warn.drop(text);
            noteWarnings();
        }

        @Override
        public void warningBefore(String text, long ago) {
            // the driver has been told when it came: it only stands in the list again
            Warn.list(text, "was on at " + Warn.clock(SystemClock.elapsedRealtime() - ago));
        }

        @Override
        public void warningsKept() {
            noteWarnings();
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
            AtStart.mode();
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
            Fluids.engine(runs);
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

    /** The car has said which traction mode it is in. */
    static boolean tractionKnown() {
        return car != null && open && car.tractionKnown();
    }

    static long tractionSaidAt() {
        return car.tractionSaidAt();
    }

    /** The launcher presses the button: from now on only what the car says counts. */
    static void tractionDoubt() {
        if (car != null) car.tractionDoubt();
    }

    /** Main thread: what the car has said, or null when it is not there. */
    static CarState state() {
        return open ? car : null;
    }

    /** Main thread: from the packets of the engine computer, while the cable is not on the body network. */
    static void engineSaid(int rpm, int oil, int coolant) {
        if (!open || car == null) return;
        car.engineSaid(rpm, oil, coolant, SystemClock.elapsedRealtime());
        OilWatch.look(car);
    }

    /** The car has said that it moves, however slowly. */
    static boolean rolls() {
        return car != null && open && car.rolls();
    }

    static double volts() {
        return car.volts;
    }

    // for the phone, see PhoneCar

    static int named() {
        return car == null || !open ? 0 : car.named();
    }

    static boolean headlampsOn() {
        return car != null && open && car.headlampsOn();
    }

    static long stands() {
        return car == null || !open ? 0 : car.stands(SystemClock.elapsedRealtime());
    }

    static boolean engineOff() {
        return car != null && open && car.engineOff();
    }

    static boolean engineRuns() {
        return car != null && open && car.engineRuns();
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

    private static EngineLine line;

    /**
     * The cable next to a box: the box has the body network, and the cable stays on the engine's own, on this thread. Without a box
     * there is nothing to do here, the reader uses the cable for both.
     */
    private static final class EngineLine extends Thread {
        private static final long LOOK_MS = 2000L, AGAIN_MOST_MS = 30000L;
        private final Object lock = new Object();
        private boolean woken;
        volatile String gone;
        /** the cable is open here */
        volatile boolean holds;
        private String asked, said = "";

        EngineLine() {
            super("engine-link");
            setDaemon(true);
        }

        void wake() {
            synchronized (lock) {
                woken = true;
                lock.notifyAll();
            }
        }

        private void pause(long ms) throws InterruptedException {
            synchronized (lock) {
                if (!woken) lock.wait(ms);
                woken = false;
            }
        }

        private void say(String what) {
            if (what.equals(said)) return;
            said = what;
            Journal.note("engine: " + what);
        }

        private boolean mine() {
            return !parked && reader != null && reader.withBox;
        }

        private UsbDevice cable() {
            if (!mine()) return null;
            for (UsbDevice d : usb.getDeviceList().values()) if (UsbPort.isFtdi(d)) return d;
            return null;
        }

        @Override
        public void run() {
            long wait = LOOK_MS;
            while (true) {
                try {
                    boolean was = false;
                    try {
                        UsbDevice d = cable();
                        if (d != null) was = use(d);
                    } catch (IOException e) {
                        say("the cable is on the USB, but " + e.getMessage());
                    } catch (RuntimeException e) {
                        say("USB: " + e);
                    } finally {
                        holds = false;
                    }
                    wait = was ? LOOK_MS : Math.min(wait * 2, AGAIN_MOST_MS);
                    pause(wait);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }

        /** Until there is a reason to let go. False: it could not even begin. */
        private boolean use(UsbDevice d) throws IOException {
            String name = d.getDeviceName();
            if (!usb.hasPermission(d)) {
                if (name.equals(asked)) return false;
                asked = name;
                say("asking Android for the cable");
                usb.requestPermission(d, PendingIntent.getBroadcast(app, 0, new Intent(PERMISSION).setPackage(app.getPackageName()), 0));
                return false;
            }
            asked = null;
            holds = true;
            // the box may be gone since: then the other thread wants the cable, and looks here right after it has said so
            if (!mine()) return false;
            gone = null;
            BusAdapter a = new ObdLinkAdapter(UsbPort.open(usb, d, ObdLinkAdapter.BAUD), sink, true);
            if (!a.begin()) {
                a.close();
                throw new IOException("it does not answer like an OBDLink");
            }
            Sender.engineOpened();
            say("the cable is there for the engine alone, the box has the rest");
            String why = untilLost(a, name);
            try {
                a.close();
            } catch (RuntimeException ignored) {
            }
            Sender.engineClosed(why);
            say("let go: " + why);
            return true;
        }

        private String untilLost(BusAdapter a, String name) {
            long checkAt = SystemClock.elapsedRealtime() + LOOK_MS;
            try {
                while (true) {
                    long now = SystemClock.elapsedRealtime();
                    if (name.equals(gone)) return "the cable was unplugged";
                    if (parked && !(Sender.engineUnfinished() && now - parkedAt < 700L)) return "the key is off";
                    if (!parked && !mine()) return "the box is gone";
                    String broken = Sender.engineTurn(a, now);
                    if (broken != null) return broken;
                    a.poll(now);
                    if (a.lost() != null) return a.lost();
                    if (now >= checkAt) {
                        checkAt = now + LOOK_MS;
                        if (!usb.getDeviceList().containsKey(name)) return "the cable is not on the USB any more";
                    }
                }
            } catch (RuntimeException e) {
                return "reading failed: " + e;
            }
        }

        private final BusAdapter.Sink sink = new BusAdapter.Sink() {
            @Override
            public void frame(int[] f) {
            }

            @Override
            public void quiet() {
            }

            @Override
            public void sent(String frame) {
            }

            @Override
            public void failed(String frame, String why, boolean again) {
            }

            @Override
            public void said(String what) {
                Journal.debug("engine: " + what);
            }

            @Override
            public void answer(String frame, java.util.List<int[]> data, String trouble) {
                Runnable r = Sender.engineSaid(frame, data, trouble, SystemClock.elapsedRealtime());
                if (r != null) control(r);
            }

            @Override
            public void packet(int[] d) {
                for (Runnable r : Fast.packet(d, SystemClock.elapsedRealtime())) post(r);
            }
        };
    }

    private static final class Reader extends Thread {
        private static final long RETRY_MS = 1000L, RETRY_MOST_MS = 15000L;
        private static final long SLEPT_MS = 2000L;
        /** whether it is time to open the adapter again */
        private final Deaf deaf = new Deaf();
        /** after this long without an adapter the USB socket is switched off and on, a few times at most */
        private static final long MISSING_MS = 20000L, RESET_GAP_MS = 60000L;
        private static final int RESETS = 3;

        private final Object lock = new Object();
        private boolean woken;
        volatile String gone;

        private String said = "", asked;
        private long missingSince = -1, resetAt = -RESET_GAP_MS, sleptWhenMissing = -1;
        private int resets;

        private volatile long carAt;
        private volatile boolean quiet;
        /** it has, or had last, a box: a cable that is there too belongs to the engine */
        volatile boolean withBox;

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
                        if (parked) deaf.newKey();
                        // a cable in the other USB socket keeps its power with the key off: it is left alone until the next key-on
                        UsbDevice d = parked ? null : find();
                        if (d != null) {
                            name = d.getDeviceName();
                            a = connect(d, name);
                        }
                    } catch (IOException e) {
                        if (withBox) dumb = name;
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

        /** the USB name of a box that can't be opened or says nothing: a cable that is there too is taken instead */
        private volatile String dumb;

        /**
         * The cable has the body network, and a box is on the USB by now: after a start the one is sometimes there seconds before the
         * other. Then the box takes the body network and the cable the engine's, as if both had been there. Without Android's yes it stays.
         */
        private boolean turnedUp() {
            for (UsbDevice d : usb.getDeviceList().values()) {
                String name = d.getDeviceName();
                if (!known(d) || UsbPort.isFtdi(d) || name.equals(dumb)) continue;
                if (usb.hasPermission(d)) return true;
                if (name.equals(asked)) continue;
                asked = name;
                usb.requestPermission(d, PendingIntent.getBroadcast(app, 0, new Intent(PERMISSION).setPackage(app.getPackageName()), 0));
            }
            return false;
        }

        private UsbDevice find() throws InterruptedException {
            UsbDevice cable = null, silent = null;
            for (UsbDevice d : usb.getDeviceList().values()) {
                if (!known(d)) {
                    PhoneThere.usb(d.getDeviceName(), d.getDeviceClass());
                    continue;
                }
                if (d.getDeviceName().equals(dumb)) silent = d;
                else if (!UsbPort.isFtdi(d)) {
                    withBox = true;
                    if (line != null) line.wake();
                    return d;
                }
                else cable = d;
            }
            if (cable == null && silent != null) {
                withBox = true;
                return silent;
            }
            withBox = false;
            if (cable != null) {
                // without the box the cable is needed here: the engine's thread lets it go first
                for (int i = 0; i < 40 && line != null && line.holds; i++) pause(50);
                return line != null && line.holds ? null : cable;
            }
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
            // the cable goes over to the engine's own network and back; with a box that is the other thread's, see EngineLine
            if (a.begin()) return a;
            a.close();
            throw new IOException("it does not answer like an OBDLink");
        }

        private final BusAdapter.Sink sink = new BusAdapter.Sink() {
            @Override
            public void frame(final int[] f) {
                if (f.length < 3) return;
                final boolean mine = Sender.echo(f);
                // a scan tool's questions and our own frames do not prove that the car is awake
                if (!mine && f[2] != Signals.TESTER && f[2] != Signals.RADIO && !(f.length > 3 && f[3] == Signals.TESTER)) {
                    carAt = SystemClock.elapsedRealtime();
                    quiet = false;
                }
                if (!mine) Ear.heard(f, SystemClock.elapsedRealtime());
                post(new Runnable() {
                    @Override
                    public void run() {
                        heard(f, mine);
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
                final Object what = Sender.landed(frame, true, false);
                control(new Runnable() {
                    @Override
                    public void run() {
                        Sender.sent(frame, what);
                    }
                });
            }

            @Override
            public void failed(final String frame, final String why, final boolean again) {
                // at once, here: the main thread may be busy, and after a fault nothing more may go out in the meantime
                final Object what = Sender.landed(frame, false, again);
                control(new Runnable() {
                    @Override
                    public void run() {
                        Sender.failed(frame, what, why, again);
                    }
                });
            }

            @Override
            public void said(String what) {
                Journal.debug("box: " + what);
            }

            @Override
            public void packet(int[] d) {
                // the cable stays with the engine for a few seconds: these come from an awake car like everything else
                carAt = SystemClock.elapsedRealtime();
                quiet = false;
                for (Runnable r : Lane.packet(d, carAt)) post(r);
            }

            @Override
            public void answer(String frame, java.util.List<int[]> data, String trouble) {
                Runnable r = Sender.engineSaid(frame, data, trouble, SystemClock.elapsedRealtime());
                if (r != null) control(r);
            }
        };

        private void listen(final BusAdapter a, String name) {
            gone = null;
            carAt = 0;
            quiet = false;
            Sender.newPort();
            Engine.fresh(a.carries(Engine.ON_CAN) || Sender.ownEngine());
            final String kind = a.name();
            control(new Runnable() {
                @Override
                public void run() {
                    opened(kind);
                }
            });
            final String why = readUntilLost(a, name);
            if (withBox && why.startsWith(Deaf.SILENT)) dumb = name;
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
            long checkAt = openedAt + 2000L;
            deaf.opened(openedAt);
            try {
                while (true) {
                    long now = SystemClock.elapsedRealtime();
                    if (name.equals(gone)) return "unplugged";
                    // what the engine said last must not stand there at the next key-on
                    // a light show and a held button get their last messages out before that: the power of the box still takes a moment to go
                    if (parked && !(Sender.showUnfinished() && now - parkedAt < 700L)) {
                        deaf.newKey();
                        return "the key is off";
                    }
                    if (slept() - sleptAtOpen >= SLEPT_MS) {
                        deaf.slept();
                        return SLEPT;
                    }
                    // with the key off nothing goes out, however long its power takes to go
                    String broken = Sender.turn(a, now, talking(now) && (!parked || Sender.showUnfinished()));
                    if (broken != null) return broken;
                    boolean any = a.poll(now);
                    now = SystemClock.elapsedRealtime();
                    String lost = a.lost();
                    if (lost != null) return lost;
                    String over = deaf.over(now, any, quiet, talking(now), !withBox);
                    if (over != null) return over + a.about();
                    if (now >= checkAt) {
                        checkAt = now + 2000L;
                        if (!usb.getDeviceList().containsKey(name)) return "no longer on the USB";
                        if (!withBox && Sender.nothingOn() && turnedUp()) return "a box is on the USB now: it takes the car's network, the cable the engine's";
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
            // something else hangs on that socket. Once it is gone the time begins again
            if (missingSince < 0 || PhoneThere.onSocket()) missingSince = up;
            if (up - missingSince < MISSING_MS || up - resetAt < RESET_GAP_MS || resets >= RESETS) return;
            resets++;
            resetAt = up;
            Journal.note("box: missing for " + (up - missingSince) / 1000 + " s, USB socket off and on (" + resets + " of " + RESETS + ")");
            RootJob.run(app, "usbreset", PhoneThere.resetJob(RootJob.path(app, "usbwant")), "reset", "box missing", 10000L);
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
