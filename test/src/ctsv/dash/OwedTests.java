package ctsv.dash;

import static ctsv.dash.Tests.buttons;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.count;
import static ctsv.dash.Tests.hears;
import static ctsv.dash.Tests.key;
import static ctsv.dash.Tests.parked;
import static ctsv.dash.Tests.same;
import static ctsv.dash.Tests.start;

import android.os.Handler;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What must never happen: something stays held in the car, something changes under a driver who has not asked for it, a guess is
 * told as if the car had said it. Each of these begins with the moment in which it could go wrong.
 */
final class OwedTests {
    private OwedTests() {
    }

    private static final String LOCK_ON = "8A C5 A4 A0 22", LOCK_OFF = "8A C5 A4 20 22", UNLOCK_ON = "8A C5 A4 A1 22";
    private static final String REVERSE_ON = LightShow.rear(LightShow.REVERSE);

    static void all() throws Exception {
        for (boolean tool : new boolean[]{false, true}) {
            whileItIsWritten(tool);
            busyAndStopped(tool);
            notedFirst(tool);
            onlyItsOwn(tool);
            showAfterShow(tool);
            musicHangs(tool);
            keyOff(tool);
            switchedOff(tool);
            automatic(tool);
            sameDrive(tool);
            wheel(tool);
            driveOff(tool);
            windows(tool);
            stayOn(tool);
        }
        neverForgotten();
        reverseLamps();
        listens();
        car();
        voltage();
        settings();
        book();
        CarTest.on = false;
        Car.moves = false;
        Car.traction = Car.TC_ON;
    }

    private static String w(boolean tool, String what) {
        return what + (tool ? ", cable: " : ", box: ");
    }

    private static List<String> since(Rig r, int at) {
        return new ArrayList<String>(r.device.onBus.subList(at, r.device.onBus.size()));
    }

    private static Object hidden(Class<?> c, String name) {
        try {
            java.lang.reflect.Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static Rig doors(boolean tool) {
        Rig r = parked(tool);
        for (String d : CarDo.DOOR) for (String way : new String[]{"10", "20", ""}) r.device.answers.put(CarDo.window(d, way), "6C F1 " + d + " EE 02 E1");
        return r;
    }

    private static void busy(Rig r, int times) {
        for (int i = 0; i < times; i++) {
            if (r.device instanceof Rig.Tool) ((Rig.Tool) r.device).luck.add("BUS BUSY");
            else ((Rig.Box) r.device).luck.add("busy");
        }
    }

    /** Stop comes from another thread in the very moment in which the adapter gets the message. */
    private static void whileItIsWritten(boolean tool) {
        String w = w(tool, "stopped while it is written");
        for (int door = 0; door < 4; door++) {
            Rig r = doors(tool);
            int at = r.device.onBus.size();
            CarDo.start(CarDo.WINDOWS_UP);
            r.device.whileWriting = "6C" + CarDo.DOOR[door] + "F1AE022020";
            r.device.then = () -> Sender.letGo(CarDo.op(), "");
            r.run(3000, true);
            List<String> out = since(r, at);
            check(w + "the message was on its way: " + out, out.contains(CarDo.window(CarDo.DOOR[door], CarDo.UP)));
            Tests.windowsOver(w + "window " + door, r, at);
        }
        Rig r = parked(tool);
        new Tests.BrakeBox(r);
        r.run(500, true);
        int at = r.device.onBus.size();
        Traction.tap(Car.TC_OFF, false);
        Traction.tap(Car.TC_OFF, false);
        r.device.whileWriting = "882B60A0";
        r.device.then = () -> Sender.letGo("the key is off");
        r.run(3000, true);
        List<String> out = buttons(r, at);
        check(w + "the traction button: " + out, out.contains(Traction.PRESS) && out.get(out.size() - 1).equals(Traction.LET_GO) && !Sender.holding());
        // the plug is pulled in that moment: it is owed to the next connection
        r = doors(tool);
        CarDo.start(CarDo.WINDOWS_DOWN);
        r.device.whileWriting = "6CA0F1AE021010";
        r.device.then = Sender::disconnected;
        r.run(200, true);
        Rig n = new Rig(tool);
        n.run(12000, true);
        check(w + "and the plug is out: told after the next check", n.device.onBus.contains(Tests.WINDOWS_OFF[0]));
    }

    /** The bus was busy, and by the time the adapter says so nobody wants it any more. */
    private static void busyAndStopped(boolean tool) {
        String w = w(tool, "busy, then stopped");
        Rig r = parked(tool);
        r.device.answers.put(LOCK_ON, "6A C4 42 8A 00");
        r.stalled = true;
        busy(r, 1);
        Held.Op o = Sender.hold(LOCK_ON, LOCK_OFF, 0, 300, true);
        int at = r.device.onBus.size();
        for (int i = 0; i < 100 && r.device instanceof Rig.Tool ? !((Rig.Tool) r.device).luck.isEmpty() : i < 100 && !((Rig.Box) r.device).luck.isEmpty(); i++) r.run(10, false);
        Sender.letGo(o, "");
        r.stalled = false;
        r.deliver();
        check(w + "not kept for another try by the way for questions", hidden(Sender.class, "retry") == null);
        r.run(3000, true);
        check(w + "it does not go out later: " + since(r, at), !since(r, at).contains(LOCK_ON) && !Sender.holding());
        check(w + "and that is no fault: " + Sender.sendNot(), Sender.sendNot() == null);
    }

    /** The launcher can be killed at any moment: what it holds is on the storage before the car hears of it. */
    private static void notedFirst(boolean tool) {
        String w = w(tool, "noted first");
        Rig r = doors(tool);
        final String[] note = {null};
        final ArrayList<Runnable> slow = new ArrayList<Runnable>();
        Sender.onHeld = Sender.onShow = (what, kept) -> {
            note[0] = what;
            if (kept != null) slow.add(kept);
        };
        int at = r.device.onBus.size();
        CarDo.start(CarDo.WINDOWS_UP);
        r.run(1000, true);
        same(w + "the note", String.join("|", Tests.WINDOWS_OFF), note[0]);
        for (String f : since(r, at)) check(w + "nothing goes out before the storage has it: " + f, !CarDo.isOurs(f));
        slow.remove(0).run();
        r.run(1000, true);
        check(w + "then it does", since(r, at).contains(CarDo.window("A3", CarDo.UP)));
        CarDo.halt();
        r.run(2000, true);
        check(w + "gone once the car has heard the end", !Sender.holding() && note[0] == null);
        // a storage that takes nothing
        at = r.device.onBus.size();
        CarDo.start(CarDo.WINDOWS_UP);
        r.run(5000, true);
        for (String f : since(r, at)) check(w + "no note, no message: " + f, !CarDo.isOurs(f));
        check(w + "and it says so: " + CarDo.said, CarDo.now() < 0 && CarDo.said.contains("did not go out"));
        slow.clear();
        // the same for the show
        at = r.device.onBus.size();
        check(w + "a show", Sender.showStart());
        Sender.show(LightShow.ALL);
        r.run(500, true);
        for (String f : since(r, at)) check(w + "show, nothing goes out before the storage has it: " + f, !LightShow.isShow(f));
        check(w + "show: the note", note[0] != null);
        slow.remove(0).run();
        r.run(500, true);
        check(w + "show: then it does", since(r, at).contains(LightShow.dash(LightShow.ALL)));
        Sender.showEnd("");
        r.run(2000, true);
        check(w + "show: gone once the car has its lights back", note[0] == null && !Sender.showUnfinished());
        Sender.onHeld = Sender.onShow = null;
    }

    /** Whoever can't begin, or is over, does not end what somebody else holds. */
    private static void onlyItsOwn(boolean tool) {
        String w = w(tool, "only its own");
        CarTest.on = true;
        Rig r = doors(tool);
        new Tests.BrakeBox(r);
        r.run(500, true);
        int at = r.device.onBus.size();
        CarDo.start(CarDo.WINDOWS_DOWN);
        r.run(1000, true);
        Traction.tap(Car.TC_OFF, false);
        Traction.tap(Car.TC_OFF, false);
        r.run(500, true);
        check(w + "traction can't begin now: " + Traction.said, Traction.want() < 0 && !Traction.said.isEmpty());
        CarTest.tap(CarTest.ITEMS.get(20));
        r.run(300, true);
        CarTest.stop("the page was left");
        AtStart.yield("a warning");
        StayOn.end("");
        r.run(500, true);
        check(w + "the windows go on: " + since(r, at), CarDo.now() == CarDo.WINDOWS_DOWN && !since(r, at).contains(Tests.WINDOWS_OFF[0]));
        Held.Op old = CarDo.op();
        CarDo.halt();
        r.run(2500, true);
        Tests.windowsOver(w + "and stop when they are told", r, at);
        CarDo.start(CarDo.WINDOWS_UP);
        r.run(1000, true);
        Sender.letGo(old, "late");
        Sender.heldAlive(old);
        r.run(300, true);
        check(w + "a late word about the one of before changes nothing", CarDo.now() == CarDo.WINDOWS_UP && Sender.holding(CarDo.op()) && !Sender.holding(old));
        CarDo.halt();
        r.run(2500, true);
        CarTest.on = false;
    }

    private static void showAfterShow(boolean tool) {
        String w = w(tool, "show after show");
        Rig r = Tests.ready(tool);
        check(w + "first", Sender.showStart());
        Sender.show(LightShow.REVERSE);
        r.run(700, true);
        check(w + "the reverse lamps are on", r.device.onBus.contains(REVERSE_ON));
        int at = r.device.onBus.size();
        busy(r, 2);
        Sender.showEnd("");
        check(w + "not before the car has its lights back", !Sender.showStart());
        for (int i = 0; i < 300 && !Sender.showStart(); i++) r.run(10, i % 10 == 0);
        check(w + "then again", Sender.showing());
        check(w + "both have heard the end by then: " + since(r, at), since(r, at).containsAll(Arrays.asList(LightShow.DASH_END, LightShow.REAR_END)));
        Sender.showEnd("");
        r.run(1500, true);
        // one of before that the car has not heard about
        Sender.showOwed();
        check(w + "not with one still owed from before", !Sender.showStart() && Sender.hold(LOCK_ON, LOCK_OFF, 0, 300, true) == null);
        Rig n = Tests.ready(tool);
        check(w + "it is told first", n.device.onBus.contains(LightShow.REAR_END) && Sender.showStart());
        Sender.showEnd("");
        n.run(1500, true);
    }

    /** The thread that listens hangs inside Android with the big lights on. */
    private static void musicHangs(boolean tool) {
        String w = w(tool, "the music hangs");
        Rig r = Tests.ready(tool);
        check(w + "begins", Sender.showStart());
        Sender.show(LightShow.HIGH | LightShow.REVERSE);
        r.run(600, true);
        int at = r.device.onBus.size();
        r.run(1200, true);
        check(w + "dark after a second: " + since(r, at), since(r, at).contains(LightShow.dash(0)) && since(r, at).contains(LightShow.rear(0)));
        r.run(4500, true);
        Tests.ends(w + "and over", r, at);
        same(w + "it says why", "the music can't be heard any more", Sender.showOver);
        // a short stop is only dark
        check(w + "again", Sender.showStart());
        Sender.show(LightShow.HIGH);
        r.run(2500, true);
        at = r.device.onBus.size();
        Sender.show(LightShow.FOG);
        r.run(300, true);
        check(w + "it goes on when the music is back", Sender.showing() && since(r, at).contains(LightShow.dash(LightShow.FOG)));
        Sender.showEnd("");
        r.run(1500, true);
    }

    /** The key goes off: the car says so, or the radio, and everything of ours ends with it. */
    private static void keyOff(boolean tool) {
        CarTest.on = true;
        for (boolean radio : new boolean[]{false, true}) for (int what = 0; what < 5; what++) {
            String w = w(tool, "key off") + (radio ? "the radio says it, " : "the car says it, ") + what + ": ";
            Rig r = Tests.ready(tool);
            Tests.BrakeBox b = new Tests.BrakeBox(r);
            for (String d : CarDo.DOOR) for (String way : new String[]{"10", "20", ""}) r.device.answers.put(CarDo.window(d, way), "6C F1 " + d + " EE 02 E1");
            AtStart.host = () -> true;
            AtStart.store = new Tests.Kept();
            key(r, "07");
            r.run(500, true);
            CarTest.Item fog = null, next = null;
            for (CarTest.Item i : CarTest.ITEMS) {
                if (i.name.equals("Front Fog Lamps")) fog = i;
                if (i.name.startsWith("High Beam")) next = i;
            }
            int at = r.device.onBus.size();
            String off = null;
            if (what == 0) {
                CarDo.start(CarDo.WINDOWS_UP);
                off = Tests.WINDOWS_OFF[3];
            } else if (what == 1) {
                Traction.tap(Car.STABILITY_OFF, false);
                Traction.tap(Car.STABILITY_OFF, false);
                off = Traction.LET_GO;
            } else if (what == 2) {
                CarTest.tap(fog);
                off = fog.off;
            } else if (what == 3) {
                Sender.showStart();
                Sender.show(LightShow.HIGH);
                off = LightShow.DASH_END;
            } else {
                AtStart.over();
                AtStart.sweep = true;
                r.talk = Rig.STANDS;
                key(r, "06");
                key(r, "07");
                off = AtStart.SWEEP_END;
            }
            r.run(900, true);
            check(w + "it is on: " + since(r, at), since(r, at).size() > 0 && !since(r, at).contains(off) && Sender.showUnfinished());
            // the next one is tapped in that moment, and a question waits
            if (what == 2) CarTest.tap(next);
            at = r.device.onBus.size();
            if (radio) {
                KeyOff.radio(true);
                r.parked = CarLink.parked = true;
            } else {
                hears(r);
                r.device.hear("28 FF 40 06 03 0A 0A");
                r.run(20, false);
            }
            if (radio) {
                check(w + "nothing new: " + Sender.sendNot(), Sender.hold(LOCK_ON, LOCK_OFF, 0, 300, true) == null && !Sender.showStart() && Sender.sendNot() != null);
                Sender.question(Sender.VOLTAGE);
            }
            r.run(700, true);
            List<String> out = since(r, at);
            check(w + "taken back within the moment that is left: " + out, out.contains(off) && !Sender.showUnfinished());
            r.run(5000, true);
            out = since(r, at);
            check(w + "and nothing begins any more: " + out, !out.contains(next.on) && CarDo.now() < 0 && Traction.want() < 0 && CarTest.now() == null && !Sender.showing());
            if (radio) check(w + "not even a question: " + out, !out.contains(Sender.VOLTAGE));
            r.parked = CarLink.parked = false;
            AtStart.sweep = false;
            AtStart.host = null;
            AtStart.store = null;
            AtStart.over();
        }
        // the engine stops in the middle of what was begun at start
        String w = w(tool, "the engine stops");
        AtStart.host = () -> true;
        AtStart.store = new Tests.Kept();
        AtStart.traction = AtStart.EVERYTHING_OFF;
        Rig r = parked(tool);
        Tests.BrakeBox b = new Tests.BrakeBox(r);
        key(r, "03");
        start(r, b);
        for (int i = 0; i < 500 && b.presses == 0; i++) r.run(10, i % 10 == 0);
        r.run(1000, true);
        check(w + "the button is held", Traction.want() >= 0);
        int at = r.device.onBus.size();
        r.talk = Rig.STANDS;
        r.run(1200, true);
        check(w + "let go: " + Traction.said, Traction.want() < 0 && buttons(r, at).contains(Traction.LET_GO) && !Sender.holding());
        AtStart.traction = AtStart.LEAVE;
        AtStart.host = null;
        AtStart.store = null;
        AtStart.over();
        CarTest.on = false;
    }

    /** "Sending to the car" is switched off in Settings while something is held. */
    private static void switchedOff(boolean tool) {
        String w = w(tool, "sending switched off");
        Rig r = doors(tool);
        int at = r.device.onBus.size();
        CarDo.start(CarDo.WINDOWS_UP);
        r.run(1000, true);
        Sender.allow(false);
        Sender.question(Sender.VOLTAGE);
        r.run(700, true);
        check(w + "taken back all the same: " + since(r, at), since(r, at).containsAll(Arrays.asList(Tests.WINDOWS_OFF)) && !Sender.holding());
        at = r.device.onBus.size();
        r.run(20000, true);
        same(w + "and then nothing", 0, since(r, at).size());
        Sender.allow(true);
        r.run(15000, true);
        check(w + "on again: " + Sender.sendNot(), Sender.sendNot() == null);
    }

    // ---------- the start of the car ----------

    private static void automatic(boolean tool) {
        Tests.Kept kept = new Tests.Kept();
        final boolean[] free = {true};
        for (int pick : new int[]{AtStart.TRACTION_OFF, AtStart.COMPETITIVE, AtStart.EVERYTHING_OFF}) for (int how = 0; how < 3; how++) {
            String w = w(tool, "at start, " + AtStart.CHOICE[pick]) + how + ": ";
            AtStart.store = kept;
            AtStart.host = () -> free[0];
            AtStart.traction = pick;
            Rig r = parked(tool);
            Tests.BrakeBox b = new Tests.BrakeBox(r);
            key(r, "03");
            free[0] = false;
            start(r, b);
            int was = b.presses;
            r.run(3000, true);
            // the radio takes long, and he is on the road by then; or he only rolls out of the garage
            if (how == 0) Car.moves = true;
            else if (how == 1) {
                hears(r);
                r.device.hear("88 29 10 02 01 40");
            }
            r.run(1000, true);
            free[0] = true;
            r.run(5000, true);
            if (how < 2) {
                same(w + "nothing changes under somebody who drives", was, b.presses);
                same(w + "and it says so", "You drove off first, so nothing was changed.", AtStart.said);
            } else check(w + "standing still it does", b.presses > was);
            // the first traffic light, still in the time for it
            Car.moves = false;
            hears(r);
            r.device.hear("88 29 10 02 00 00");
            was = b.presses;
            r.run(50000, true);
            if (how < 2) same(w + "nor at the first traffic light", was, b.presses);
        }
        // he drives off between the two presses for competitive
        String w = w(tool, "at start, off he goes");
        AtStart.traction = AtStart.COMPETITIVE;
        Rig r = parked(tool);
        Tests.BrakeBox b = new Tests.BrakeBox(r);
        key(r, "03");
        start(r, b);
        for (int i = 0; i < 1000 && b.presses == 0; i++) r.run(10, i % 10 == 0);
        r.run(150, true);
        Car.moves = true;
        r.run(6000, true);
        same(w + "no second press", 1, b.presses);
        same(w + "it says how far it got", "You drove off first, so it stopped at \"Traction off\". Stability is still on.", AtStart.said);
        Car.moves = false;
        // by hand it is still his own business
        hears(r);
        b.to(Car.TC_ON);
        r.run(6000, true);
        Car.moves = true;
        Traction.tap(Car.COMPETITIVE, false);
        Traction.tap(Car.COMPETITIVE, false);
        r.run(8000, true);
        same(w + "his own tap works on the road too", Car.COMPETITIVE, b.mode);
        Car.moves = false;
        end();
    }

    private static void end() {
        AtStart.traction = AtStart.LEAVE;
        AtStart.sweep = false;
        AtStart.store = null;
        AtStart.host = null;
        AtStart.over();
        Car.traction = Car.TC_ON;
    }

    /** The connection is gone for a moment, at a traffic light. */
    private static void sameDrive(boolean tool) {
        String w = w(tool, "the same drive");
        for (int pick : new int[]{AtStart.LEAVE, AtStart.COMPETITIVE}) {
            AtStart.store = new Tests.Kept();
            AtStart.host = () -> true;
            AtStart.traction = pick;
            AtStart.sweep = pick != AtStart.LEAVE;
            Rig r = parked(tool);
            r.device.answers.put(AtStart.SWEEP, "6C F1 60 EE 01 E1");
            r.device.answers.put(AtStart.SWEEP_END, "6C F1 60 EE 01 E1");
            Tests.BrakeBox b = new Tests.BrakeBox(r);
            key(r, "03");
            start(r, b);
            r.run(30000, true);
            if (pick != AtStart.LEAVE) same(w + "the start was had", Car.COMPETITIVE, b.mode);
            // whatever was picked later is for the next start
            AtStart.traction = AtStart.COMPETITIVE;
            AtStart.sweep = true;
            // three seconds without a word, as with a loose plug
            r.device.deaf = true;
            r.run(5000, false);
            if (!tool) ((Rig.Box) r.device).say("# bus quiet");
            r.run(500, false);
            r.device.deaf = false;
            int at = r.device.onBus.size(), was = b.presses;
            r.run(1000, true);
            key(r, "07");
            r.run(2000, true);
            // the brake computer says its mode, because he has pressed the button himself
            hears(r);
            b.to(Car.TC_ON);
            r.run(50000, true);
            same(w + "no new start: no press", was, b.presses);
            same(w + "and no sweep", 0, count(since(r, at), AtStart.SWEEP));
            // the key goes off and on: that is one
            key(r, "03");
            start(r, b);
            r.run(30000, true);
            same(w + "a real one", Car.COMPETITIVE, b.mode);
            check(w + "with its sweep", since(r, at).contains(AtStart.SWEEP));
        }
        end();
    }

    // ---------- the traction mode ----------

    /** The button on the wheel, and what the car said to it was missed. */
    private static void wheel(boolean tool) {
        String w = w(tool, "the wheel's button");
        Rig r = parked(tool);
        Tests.BrakeBox b = new Tests.BrakeBox(r);
        // and it can't be asked either
        b.noPacket = true;
        r.run(500, true);
        hears(r);
        b.to(Car.TC_OFF);
        r.run(300, true);
        same(w + "off", Car.TC_OFF, Car.traction);
        // a third of a second later he turns it on again, and only his press is heard
        hears(r);
        r.device.hear(Traction.PRESS);
        b.unheard = true;
        b.to(Car.TC_ON);
        b.unheard = false;
        r.run(200, true);
        r.device.hear(Traction.LET_GO);
        r.run(6000, true);
        check(w + "nobody knows the mode", !CarLink.tractionKnown());
        Traction.shown();
        int old = Car.traction;
        Car.traction = Car.TC_OFF;
        same(w + "the tag: every press leaves it open for a moment, so not at once", Car.TC_OFF, Traction.shown());
        r.run(1100, true);
        same(w + "the tag: but an old mode does not stay there", Car.TC_ON, Traction.shown());
        Car.traction = old;
        int was = b.presses;
        Traction.tap(Car.TC_ON, false);
        r.run(3000, true);
        same(w + "\"Everything on\" does not press on a guess: that would turn it off", was, b.presses);
        same(w + "it says what to do", Traction.UNKNOWN, Traction.said);

        // in the middle of a change that needs two presses
        hears(r);
        b.to(Car.TC_ON);
        r.run(6000, true);
        Car.traction = Car.TC_OFF;
        same(w + "the tag: known again, so it stands there again", Car.TC_OFF, Traction.shown());
        Car.traction = Car.TC_ON;
        Traction.tap(Car.COMPETITIVE, false);
        Traction.tap(Car.COMPETITIVE, false);
        for (int i = 0; i < 1000 && b.presses == was; i++) {
            b.unheard = true;
            r.run(10, i % 10 == 0);
        }
        r.run(8000, true);
        b.unheard = false;
        same(w + "no second press after one that was not answered", was + 1, b.presses);
        check(w + "it says so: " + Traction.said, Traction.said.equals(Traction.SILENT) && !CarLink.tractionKnown());

        // the messages alone
        CarState s = new CarState(Tests.quietEvents());
        long t = 100000;
        for (String f : new String[]{"88 2B 28 87", "8A EA 28 A0 9B 00"}) s.frame(Signals.bytes(f), t);
        s.frame(Signals.bytes(Traction.PRESS), t + 300);
        s.frame(Signals.bytes("08 FF 40 03"), t + 2000);
        check(w + "a word from before the press does not count", !s.tractionKnown() && s.tractionSaidAt() == 0);
        for (String f : new String[]{"88 2B 28 07", "8A EA 28 20 9B 00"}) s.frame(Signals.bytes(f), t + 2050);
        for (int i = 0; i < 8; i++) s.frame(Signals.bytes(Traction.LET_GO), t + 2500 + 800 * i);
        check(w + "one after it does, also while the cluster repeats that it was let go", s.tractionKnown());
        for (String f : new String[]{Traction.PRESS, "88 2B 28 87", "8A EA 28 A0 9B 00"}) s.frame(Signals.bytes(f), t + 20000);
        for (int i = 1; i < 9; i++) s.frame(Signals.bytes(Traction.PRESS), t + 20000 + 800 * i);
        check(w + "held for more than five seconds: it may have turned stability off as well", !s.tractionKnown());
    }

    /** "Everything off" at start, and he drives off just as the car has done it. */
    private static void driveOff(boolean tool) {
        String w = w(tool, "driven off");
        AtStart.store = new Tests.Kept();
        AtStart.host = () -> true;
        AtStart.traction = AtStart.EVERYTHING_OFF;
        Rig r = parked(tool);
        Tests.BrakeBox b = new Tests.BrakeBox(r);
        b.noPacket = true;
        key(r, "03");
        start(r, b);
        for (int i = 0; i < 1000 && b.mode == Car.TC_ON; i++) r.run(10, i % 10 == 0);
        r.run(1000, true);
        b.unheard = true;
        for (int i = 0; i < 1000 && b.mode != Car.STABILITY_OFF; i++) r.run(10, i % 10 == 0);
        Car.moves = true;
        r.run(1500, true);
        b.unheard = false;
        same(w + "stability is off, and nobody has heard it", Car.STABILITY_OFF, b.mode);
        same(w + "nothing is claimed", "You drove off first, so it stopped. The traction lights in the cluster show what is off now.", AtStart.said);
        check(w + "and the page does not know the mode either", !CarLink.tractionKnown());
        Car.moves = false;
        end();
    }

    // ---------- windows, locks, trunk ----------

    private static void windows(boolean tool) {
        String w = w(tool, "windows");
        Rig r = doors(tool);
        // a door that has not said anything is told once more, and only its own answer to that counts, not that it says something else
        final String left = CarDo.window("A2", CarDo.DOWN), yes = r.device.answers.remove(left);
        for (String[] second : new String[][]{{null, "No answer from the left rear window.", "" + CarDo.SILENT}, {yes, "", "" + CarDo.ANSWERED},
                {"6C F1 A2 7F AE 02 10 10 00 00 22", "The car said no for the left rear window.", "" + CarDo.NOT}}) {
            final int[] times = {0};
            final Rig rig = r;
            final java.util.function.Consumer<String> was = r.device.module;
            r.device.module = f -> {
                if (was != null) was.accept(f);
                if (f.equals(left) && ++times[0] == 2 && second[0] != null) rig.device.hear(second[0]);
            };
            int from = r.device.onBus.size();
            CarDo.start(CarDo.WINDOWS_DOWN);
            r.run(2500, true);
            CarDo.halt();
            r.run(4000, true);
            String how = w + "the left rear window, the second time " + second[0] + ": ";
            same(how + "said", second[1] + " " + second[2], CarDo.said + " " + CarDo.went);
            same(how + "told twice", 2, times[0]);
            for (String d : new String[]{"A0", "A1", "A3"}) same(how + "the others once, " + d, 1, java.util.Collections.frequency(since(r, from), CarDo.window(d, CarDo.DOWN)));
            r.device.module = was;
        }
        // the door gives the same answer to the end of it: that says nothing about the beginning
        String door = r.device.answers.remove("6C A2 F1 2A 01 11");
        CarDo.start(CarDo.WINDOWS_DOWN);
        r.run(1000, true);
        CarDo.halt();
        r.run(5000, true);
        r.device.answers.put("6C A2 F1 2A 01 11", door);
        same(w + "only the end was answered", "No answer from the left rear window.", CarDo.said);
        same(w + "and that is no success", CarDo.SILENT, CarDo.went);
        r.device.answers.put(CarDo.window("A2", CarDo.DOWN), "6C F1 A2 EE 02 E1");
        r.device.answers.put(Tests.WINDOWS_OFF[1], "6C F1 A1 7F AE 02 00 00 00 00 22");
        CarDo.start(CarDo.WINDOWS_DOWN);
        r.run(1000, true);
        CarDo.halt();
        r.run(3000, true);
        same(w + "a no to the end is none to the beginning", "", CarDo.said);
        int at = r.device.onBus.size();
        for (int no : new int[]{-1, 5, 9, 1000}) {
            CarDo.start(no);
            check(w + "no such thing: " + no + ", " + CarDo.said, CarDo.now() < 0 && !CarDo.said.isEmpty());
        }
        r.run(2000, true);
        for (String f : since(r, at)) check(w + "nothing went out: " + f, !CarDo.isOurs(f));
        CarDo.start(CarDo.TRUNK);
        r.run(3000, true);
        check(w + "silence is not \"it didn't open\": " + CarDo.said, CarDo.said.startsWith("The car didn't say") && CarDo.went == CarDo.SILENT);
        for (CarTest.Item i : CarTest.ITEMS) if (i.on.endsWith("02 02 02 00 00 00 00") && i.on.startsWith("6C A")) check(w + "the test page says how far it goes: " + i.name, i.name.contains("all the way"));
    }

    private static void stayOn(boolean tool) {
        String w = w(tool, "stay on");
        CarTest.on = true;
        StayOn.minutes = 10;
        // the battery has said nothing for a while, and says nothing when it is asked
        Rig r = parked(tool);
        r.device.answers.put(StayOn.ON, "6C F1 42 EE 01 E1");
        r.device.answers.put(StayOn.END, "6C F1 42 EE 01 E1");
        r.device.answers.remove(Sender.VOLTAGE);
        key(r, "07");
        r.run(6000, true);
        check(w + "there is an old word: " + CarLink.volts(), CarLink.volts() > 12);
        int at = r.device.onBus.size();
        key(r, "03");
        r.run(9000, true);
        check(w + "asked first: " + since(r, at), since(r, at).contains(Sender.VOLTAGE) && !since(r, at).contains(StayOn.ON));
        same(w + "and it does not begin on an old one", "Not kept on: the battery can't be read.", StayOn.said);
        check(w + "no word at all is no voltage", !StayOn.on());
        // it runs, and then the screen's thread hangs: nobody looks at the battery
        r = parked(tool);
        r.device.answers.put(StayOn.ON, "6C F1 42 EE 01 E1");
        r.device.answers.put(StayOn.END, "6C F1 42 EE 01 E1");
        key(r, "07");
        // something is still held when the key goes off: that is let go first, and then it begins
        CarDo.start(CarDo.WINDOWS_UP);
        r.run(500, true);
        key(r, "03");
        r.run(4000, true);
        check(w + "it begins once the rest is let go: " + StayOn.said, StayOn.on() && r.device.onBus.contains(StayOn.ON));
        at = r.device.onBus.size();
        r.stalled = true;
        r.run(9000, true);
        check(w + "nobody looks after it: given back, " + since(r, at), since(r, at).contains(StayOn.END) && since(r, at).lastIndexOf(StayOn.END) > since(r, at).lastIndexOf(StayOn.ON));
        r.stalled = false;
        r.deliver();
        Handler.run();
        r.run(1000, true);
        check(w + "and it says so: " + StayOn.said, !StayOn.on() && StayOn.said.contains("battery"));
        StayOn.minutes = 0;
        CarTest.on = false;
    }

    // ---------- without a car ----------

    /** An adapter that never says that it went out. */
    private static void neverForgotten() {
        Held h = new Held();
        long t = 1000;
        Held.Op o = h.hold(new String[]{"on"}, new String[]{"off"}, 0, 500, false, false, 0, "", t);
        check("owed: nothing before it is noted", h.next(t, false) == null);
        h.kept(o);
        Held.Message m = h.next(t, false);
        check("owed: goes out", h.begins(m));
        h.went(t, m);
        h.letGo(o, "");
        int told = 0;
        for (long end = t + 3600000; t < end; t += 100) {
            Held.Message b = h.next(t, false);
            if (b == null) continue;
            check("owed: only the end of it", b.text.equals("off") && h.begins(b));
            h.went(t, b);
            told++;
        }
        check("owed: still told after an hour, and not too often: " + told, told > 500 && told < 900 && h.busy() && h.busy(o));
        check("owed: nothing new meanwhile", h.hold(new String[]{"x"}, new String[]{"y"}, 0, 1, false, false, 0, "", t) == null);
        same("owed: and it is still known when the connection goes", Arrays.asList("off"), h.cut(""));

        // the light show: a network that is busy for a quarter of an hour, far longer than anybody tried before
        Rig r = Tests.ready(false);
        check("owed, show", Sender.showStart());
        Sender.show(LightShow.REVERSE);
        r.run(600, true);
        busy(r, 3000);
        Sender.showEnd("");
        final String[] note = {"on"};
        Sender.onShow = Tests.keeps(note);
        for (int i = 0; i < 90; i++) r.run(10000, true);
        check("owed, show: the note stays", note[0] != null && !Sender.showStart());
        ((Rig.Box) r.device).luck.clear();
        int at = r.device.onBus.size();
        for (int i = 0; i < 40; i++) r.run(10000, true);
        check("owed, show: told as soon as somebody listens, without a new key-on: " + since(r, at), since(r, at).contains(LightShow.REAR_END) && since(r, at).contains(LightShow.DASH_END));
        check("owed, show: and then the note goes", note[0] == null);
        Sender.onShow = null;
        r.run(2000, true);
    }

    /** One message got lost, and nobody knows what the rear module has. */
    private static void reverseLamps() {
        LightShow.Pace p = new LightShow.Pace();
        long t = 0;
        String have = null;
        for (int i = 0; i < 20; i++, t += 100) {
            String f = p.next(t, LightShow.REVERSE | LightShow.PARK);
            if (f != null) p.went(t, f);
            if (f != null && f.startsWith("6C 42")) have = f;
        }
        same("reverse lamps: on", REVERSE_ON, have);
        p.lost();
        int late = 0;
        for (int i = 0; i < 40; i++, t += 100) {
            // the busiest music: the dash module's lights change every time
            String f = p.next(t, i % 2 == 0 ? LightShow.HIGH : LightShow.FOG);
            if (f != null) p.went(t, f);
            if (f != null && f.startsWith("6C 42")) have = f;
            if (REVERSE_ON.equals(have)) late++;
        }
        check("reverse lamps: off again, after " + late, !REVERSE_ON.equals(have) && late <= 1);
        p.went(t, REVERSE_ON);
        for (int i = 0; i < 10; i++) {
            t += 100;
            String f = p.next(t, i % 2 == 0 ? LightShow.HIGH : LightShow.FOG);
            if (f != null) p.went(t, f);
            if (i == 0) same("reverse lamps: a light that goes out comes before one that goes on", LightShow.rear(0), f);
        }
        p.fresh();
        for (int i = 0; i < 20; i++, t += 100) {
            String f = p.next(t, LightShow.HIGH);
            if (f != null) p.went(t, f);
            check("reverse lamps: a song without them does not touch them", f == null || !f.startsWith("6C 42"));
        }
    }

    /** While the button is held the cable has to hear what the car says to it, and that it moves. */
    private static void listens() {
        Rig r = parked(true);
        new Tests.BrakeBox(r);
        r.run(500, true);
        Traction.tap(Car.STABILITY_OFF, false);
        Traction.tap(Car.STABILITY_OFF, false);
        int all = 0, hears = 0;
        for (int i = 0; i < 400; i++) {
            r.run(10, i % 10 == 0);
            all++;
            if (((Rig.Tool) r.device).listening) hears++;
        }
        check("held: the cable listens most of the time, " + hears + " of " + all, hears > all * 3 / 4);
        Traction.stop("");
        r.run(1500, true);
        // it was asked to stop listening for something that is not wanted any more
        r = parked(true);
        Held.Op o = Sender.hold(LOCK_ON, LOCK_OFF, 0, 300, true);
        for (int i = 0; i < 100 && ((Rig.Tool) r.device).listening; i++) r.run(10, false);
        Sender.letGo(o, "");
        r.run(150, false);
        check("held: back to listening by itself", ((Rig.Tool) r.device).listening);
        r.run(1000, true);
    }

    /** What the car has said about itself, and what follows from it. */
    private static void car() {
        // the ABS lamp comes on, and the engine is started with it
        for (boolean again : new boolean[]{true, false}) {
            Rig r = new Rig(false);
            CarState c = Rig.car;
            long t = SystemClock.now;
            for (String f : new String[]{"28 FF 40 06 07 0A 0A", "8A EA 28 A0 95 00"}) c.frame(Signals.bytes(f), t);
            c.frame(Signals.bytes("28 FF 40 06 08 0A 0A"), t + 2000);
            c.frame(Signals.bytes("08 FF 60 03"), t + 9000);
            check("ABS lamp: not while the starter turns", !r.events.contains("warning SERVICE ABS true"));
            c.frame(Signals.bytes("28 FF 40 06 07 0A 0A"), t + 9100);
            if (again) c.frame(Signals.bytes("8A EA 28 A0 95 00"), t + 9500);
            for (int i = 0; i < 20; i++) c.frame(Signals.bytes("08 FF 60 03"), t + 10000 + 500 * i);
            same("ABS lamp: still on after the start, " + again, 1, count(r.events, "warning SERVICE ABS true"));
        }
        // it goes out at the start: no fault
        Rig r = new Rig(false);
        long t = SystemClock.now;
        for (String f : new String[]{"28 FF 40 06 07 0A 0A", "8A EA 28 A0 95 00", "28 FF 40 06 08 0A 0A", "28 FF 40 06 07 0A 0A"}) Rig.car.frame(Signals.bytes(f), t);
        Rig.car.frame(Signals.bytes("8A EA 28 20 95 00"), t + 1000);
        for (int i = 0; i < 40; i++) Rig.car.frame(Signals.bytes("08 FF 60 03"), t + 2000 + 500 * i);
        check("ABS lamp: out after the start", !r.events.toString().contains("SERVICE ABS"));
    }

    private static void voltage() {
        // two low words close together, and then none for a minute
        Rig r = new Rig(false);
        Tests.volts(r, 12.2, 3, -1);
        Tests.volts(r, 10.6, 2, -1);
        for (int i = 0; i < 60; i++) {
            SystemClock.now += 1000;
            Rig.car.frame(Signals.bytes("08 FF 60 03"), SystemClock.now);
        }
        same("battery low: not from what was said a minute ago", 0, Tests.said(r, true));
        Tests.volts(r, 12.4, 1, -1);
        same("battery low: nor in the moment in which it is good again", 0, Tests.said(r, true));
        Tests.volts(r, 10.6, 1, -1);
        for (int i = 0; i < 40; i++) {
            SystemClock.now += 1000;
            Rig.car.frame(Signals.bytes("08 FF 60 03"), SystemClock.now);
        }
        Tests.volts(r, 10.6, 3, -1);
        same("battery low: nobody knows what was in between", 0, Tests.said(r, true));
        Tests.volts(r, 10.6, 9, -1);
        same("battery low: but now", 1, Tests.said(r, true));

        // the lowest word is too old, a later one is not
        CarState c = new CarState(Tests.quietEvents());
        long t = 100000;
        c.frame(Signals.bytes("88 1B 10 10 00 00"), t);
        for (Object[] v : new Object[][]{{0, "C8 73 40 08 03 84"}, {1000, "C8 73 40 08 03 B6"}, {2600, "C8 73 40 08 04 B0"}}) c.frame(Signals.bytes((String) v[1]), t + (Integer) v[0]);
        c.frame(Signals.bytes("88 1B 10 10 03 20"), t + 2700);
        same("starting: the lowest of the last moments", 9.5, c.startVolts);
        c.frame(Signals.bytes("C8 73 40 08 03 A2"), t + 3000);
        same("starting: and of the start itself", 9.3, c.startVolts);
        // nothing was heard from right before it: half a measurement is none
        c = new CarState(Tests.quietEvents());
        c.frame(Signals.bytes("88 1B 10 10 00 00"), t);
        c.frame(Signals.bytes("88 1B 10 10 03 20"), t + 5000);
        c.frame(Signals.bytes("C8 73 40 08 04 A2"), t + 5500);
        check("starting: no number without the moment that counts", Double.isNaN(c.startVolts));
    }

    private static void settings() {
        for (Object no : new Object[]{null, -1, 4, 99, Integer.MAX_VALUE, "3", 3L, 3f, true}) same("a setting that is none: " + no, AtStart.LEAVE, AtStart.picked(no));
        for (int i = 0; i < AtStart.CHOICE.length; i++) same("a setting", i, AtStart.picked(i));
        for (Object no : new Object[]{null, -1, 1, 11, 100000, "10", 10L}) same("minutes that are none: " + no, 0, StayOn.picked(no));
        for (int m : StayOn.MINUTES) same("minutes", m, StayOn.picked(m));
        // what a radio tells about itself in a report
        same("report: a switch", "sys.xy.gps = 1", Scrub.setting("sys.xy.gps", "1"));
        same("report: a version", "ro.xyauto.ver = 2.10.3", Scrub.setting("ro.xyauto.ver", "2.10.3"));
        for (String[] p : new String[][]{{"persist.xy.serial", "1234"}, {"persist.xy.sn", "77"}, {"sys.xyauto.device.id", "12"}, {"sys.xy.user", "1"}, {"persist.xy.bt.name", "on"},
                {"sys.xy.wifi", "HomeNet"}, {"sys.xy.any", "123456"}, {"sys.xy.any", "10.0.0.5"}, {"sys.xy.any", "Kitchen 4"}}) {
            String s = Scrub.setting(p[0], p[1]);
            same("report: only that it is there: " + p[0], p[0] + " (" + p[1].length() + " characters)", s);
        }
    }

    private static void book() throws Exception {
        CodeBook.Shelf real = CodeBook.shelf;
        final boolean[] gone = {true};
        final String gm = "P0100\tGM's name\tThe part\tWhat it means.\nC0035\tLeft\tLeft wheel\tMeans.\n", general = "P0100\tother\nP0110\tonly here\nC0035\tRight\nC0040\tRight\nU0100\tbus\nB0001\tbag\n";
        CodeBook.shelve(n -> {
            if (n.equals(CodeBook.GENERAL) && gone[0]) throw new java.io.IOException("gone");
            return new java.io.ByteArrayInputStream((n.equals(CodeBook.GM) ? gm : general).getBytes());
        });
        same("codes: GM's list alone", "The part", CodeBook.title("P0100"));
        check("codes: the other one is missing", !CodeBook.known("P0110"));
        gone[0] = false;
        check("codes: and is there as soon as it can be read", CodeBook.known("P0110"));
        same("codes: GM first", "GM's name", CodeBook.name("P0100"));
        for (String no : new String[]{"C0040", "U0100", "B0001"}) check("codes: the general list knows nothing about this car: " + no, !CodeBook.known(no));
        check("codes: its words are for the engine computer's codes", CodeBook.of("P0110", "10") != null && CodeBook.of("P0110", "40") == null && CodeBook.of("P0100", "40") != null);
        same("codes: no words then", CodeBook.NO_WORDS + "//", CodeBook.title("P0110", "40") + "/" + CodeBook.means("P0110", "40") + "/");
        CodeBook.shelve(n -> {
            if (n.equals(CodeBook.GM) && !gone[0]) throw new java.io.IOException("gone");
            return new java.io.ByteArrayInputStream((n.equals(CodeBook.GM) ? gm : general).getBytes());
        });
        CodeBook.known("P0100");
        gone[0] = true;
        same("codes: half a book is not kept", "The part", CodeBook.title("P0100"));
        CodeBook.shelve(real);
    }
}
