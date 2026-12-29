package ctsv.notify;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** A phone on a table: the app's own link and memory, with a storage, a place and notifications that a test can look at. */
public final class Handset implements Radio.Phone {
    public final HashMap<String, String> kept = new HashMap<String, String>();
    /** every notification, "- " in front of one that was taken away */
    public final List<String> told = new ArrayList<String>();
    /** what came back to the last request */
    /** to the last tap. A late one to a tap before it goes into the list of that one, as each tap of the app has its own answer */
    public List<String> answers = new ArrayList<String>();
    /** what the radio asked the older part of the app for */
    public final List<String> commands = new ArrayList<String>();
    public int whereAsked;
    /** the time of day at the start of the test's own clock */
    public long day = 1766602320000L - 1000000L;
    private Server server;

    public Handset() {
        Radio.forget();
        Radio.start(this);
    }

    /** The app was started again: only what is in the storage is left. */
    public void again() {
        Radio.forget();
        Radio.start(this);
    }

    public void open(byte[] key) {
        server = new Server();
        server.tcp = server.udp = 0;
        Server.wrong = false;
        server.listener = c -> {
            commands.add(c.optString("t"));
            return c.optString("t").equals("read") ? new JSONObject().put("t", "res").put("id", c.optInt("id")).put("ok", true) : null;
        };
        Server.pairing = key;
        server.start();
    }

    public int port() {
        return server.port();
    }

    public void close() {
        server.stop();
    }

    /** The connection breaks, and nobody says goodbye. */
    public void drop() {
        server.dropAll();
    }

    public void message(String json) {
        server.broadcast("app", json, null);
    }

    /** As Listener does it with a notification. */
    public void posted(String key, String title) {
        String j = "{\"t\":\"n\",\"key\":\"" + key + "\",\"title\":\"" + title + "\"}";
        if (server.anyClient()) server.broadcast("app", j, null);
        else if (server.soon()) server.keep("app", j, null);
    }

    /** The radio comes back between the two questions of posted(). */
    public void between(String key, String title) {
        if (server.soon()) server.keep("app", "{\"t\":\"n\",\"key\":\"" + key + "\",\"title\":\"" + title + "\"}", null);
    }

    /** A message hangs in the line to the radio: all that is sent waits behind it, until this is counted down. */
    public java.util.concurrent.CountDownLatch hangs() {
        final java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1);
        try {
            java.lang.reflect.Field f = Server.class.getDeclaredField("sender");
            f.setAccessible(true);
            ((java.util.concurrent.ExecutorService) f.get(server)).execute(() -> {
                try {
                    l.await();
                } catch (InterruptedException ignored) {
                }
            });
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        return l;
    }

    /** What stands beside the engine on the page with the codes. */
    public static String engineSays(String sent) {
        try {
            CodeList l = CodeList.of(new JSONObject(sent), 5);
            return l.engineSays() + "/" + CodeList.load(l.save()).engineSays();
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public void cleared(String key) {
        server.drop(key);
    }

    public boolean radio() {
        return server.anyClient();
    }

    public static boolean wrong() {
        return Server.wrong;
    }

    // ---------- the storage and the rest of the phone ----------

    @Override
    public long clock() {
        return day + android.os.SystemClock.now;
    }

    @Override
    public void keep(String name, String text) {
        if (text == null) kept.remove(name);
        else kept.put(name, text);
    }

    @Override
    public String kept(String name) {
        return kept.get(name);
    }

    /** until when the phone may not sleep, how long that was altogether, and when its alarm goes off, or 0 */
    public long awakeTo, awakeFor, alarm;

    @Override
    public void awake(long ms) {
        long now = android.os.SystemClock.now;
        awakeFor += now + ms - Math.max(now, awakeTo);
        awakeTo = now + ms;
    }

    @Override
    public void wake(long ms) {
        alarm = ms <= 0 ? 0 : android.os.SystemClock.now + ms;
    }

    /** The phone's alarm goes off: Android starts the app for it when it does not run. */
    public void alarm() {
        alarm = 0;
        Radio.overdue();
    }

    /** what the phone finds when it is asked where it is: how exact, how old. slow: it takes its time, and found() is when it is there */
    public float meters = 8;
    public long old;
    public boolean slow;
    private int stay;

    @Override
    public void whereAmI(int stay) {
        whereAsked++;
        this.stay = stay;
        if (!slow) found();
    }

    public void found() {
        if (Float.isNaN(meters)) Radio.noSpot(stay);
        else Radio.spot(stay, 36.9, -86.4, meters, old);
    }

    /** what the owner sees of the place */
    public String spotted() {
        return !spot() ? "" : (Radio.near ? "near " : "") + Radio.street + "@" + (clock() - Radio.spotAt);
    }

    public void street(String s) {
        Radio.street(36.9, -86.4, s);
    }

    /** "Forget" on Home. */
    public void forgetSpot() {
        Radio.forgetSpot();
    }

    public int noWay;

    @Override
    public void untellPlace() {
        noWay++;
    }

    /** a code was saved before */
    public boolean paired;

    @Override
    public boolean paired() {
        return paired;
    }

    public boolean pairedOnce() {
        return Radio.paired();
    }

    /** Another code is typed in: what Pairing.save does. */
    public void newCode(byte[] key) {
        Server.pairing = null;
        if (server != null) server.dropAll();
        Radio.forgetCar();
        Server.pairing = key;
    }

    public final List<String> stops = new ArrayList<String>();

    @Override
    public void tellStop(String text) {
        stops.add(text == null ? "-" : text);
    }

    public void stopShow() {
        Radio.stopShow();
    }

    /** a message that was on its way when the connection it came over was replaced */
    public void fromBefore(String json) {
        try {
            Radio.heard(new JSONObject(json), Radio.link() - 1);
        } catch (org.json.JSONException e) {
            throw new RuntimeException(e);
        }
    }

    /** nothing gets out, and the app is told so at once */
    public boolean cut;

    @Override
    public void tellOpen(String title, String text) {
        told.add(title + " | " + text);
    }

    @Override
    public void untellOpen() {
        if (!told.isEmpty() && !told.get(told.size() - 1).startsWith("- ")) told.add("- taken away");
    }

    @Override
    public void tellShow(boolean on) {
        told.add(on ? "show" : "- show");
    }

    /** as if the phone hangs: nothing of it gets out */
    public boolean mute;

    @Override
    public boolean send(JSONObject j) {
        return !cut && (mute || server != null && server.toRadio(j.toString()));
    }

    @Override
    public void hangUp() {
        server.dropAll();
    }

    /** as if this had come from the radio */
    public void fromRadio(String json) {
        try {
            Radio.heard(new JSONObject(json), Radio.link());
        } catch (org.json.JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public static String color() {
        return Radio.color();
    }

    // ---------- what the screens do ----------

    public int ask(String name) {
        final List<String> mine = answers = new ArrayList<String>();
        return Radio.ask(name, null, (how, why) -> mine.add(how + (why.isEmpty() ? "" : ": " + why)));
    }

    public void windows(boolean up) {
        final List<String> mine = answers = new ArrayList<String>();
        Radio.windows(up, (how, why) -> mine.add(how + (why.isEmpty() ? "" : ": " + why)));
    }

    public void halt() {
        Radio.halt();
    }

    public boolean moves() {
        return Radio.moves();
    }

    /** Past the app's own lists: anything, straight on the line. */
    public void raw(JSONObject j) {
        server.toRadio(j.toString());
    }

    public String answer() {
        return answers.isEmpty() ? "" : answers.get(answers.size() - 1);
    }

    public boolean here() {
        return Radio.here();
    }

    public boolean old() {
        return Radio.old();
    }

    public boolean live() {
        return Radio.live();
    }

    public boolean known() {
        return Radio.known();
    }

    public String not(String name) {
        return Radio.not(name);
    }

    private static String values(Seen s) {
        return Seen.whole(s.fuel) + " " + s.distance() + s.unit() + " " + Seen.tenth(s.volts) + " " + Seen.whole(s.oil);
    }

    public String now() {
        return values(Radio.now());
    }

    public String how() {
        return Radio.now().how;
    }

    public String last() {
        return values(Radio.last());
    }

    public long lastAt() {
        return Radio.last().at;
    }

    public String state() {
        Seen s = Radio.live() ? Radio.now() : Radio.last();
        String open = Words.open(s.open);
        return open.isEmpty() ? Words.closed(s.named, !Radio.live()) : open;
    }

    public boolean amber(String what) {
        return Radio.now().amber.contains(what);
    }

    public boolean spot() {
        return !Double.isNaN(Radio.lat);
    }

    public long showing() {
        return Radio.showing();
    }

    public String showOver() {
        return Radio.showOver();
    }

    public String codes() {
        return Radio.codes() == null ? null : Radio.codes().text();
    }

    /** The non-critical ones as its page shows them: name, sentence, numbers, how many. */
    public String lines() {
        StringBuilder s = new StringBuilder();
        for (java.util.ArrayList<CodeList.Code> l : CodeList.load(Radio.codes().save()).lines())
            s.append(s.length() == 0 ? "" : " | ").append(l.get(0).line).append(": ").append(l.get(0).quiet).append(' ').append(CodeList.numbers(l)).append(" x").append(l.size());
        return s.toString();
    }

    public boolean codesNow() {
        return Radio.codesNow();
    }

    /** codes that could not be read, or -1: no list came */
    public static int lost(String sent) {
        try {
            return CodeList.load(CodeList.of(new JSONObject(sent), 5).save()).lost;
        } catch (JSONException e) {
            return -9;
        }
    }

    public int answered() {
        return Radio.codes().answered;
    }

    /** the first code that is there now: part / what it means */
    public String first() {
        CodeList.Code c = Radio.codes().engine.get(0);
        return c.part + "/" + c.means;
    }

    /** what was kept, read again after the phone was off */
    public String kept() {
        return CodeList.load(Radio.codes().save()).text();
    }

    /** a list as a radio sends it, as the text that can be copied */
    public static String copied(String sent) {
        try {
            return CodeList.of(new JSONObject(sent), 5).text();
        } catch (JSONException e) {
            return "" + e;
        }
    }

    // ---------- a place ----------

    /** name | address | link, or null when it is no place */
    public static String place(String subject, String text) {
        Place p = Place.of(subject, text);
        return p == null ? null : p.name + " | " + p.address + " | " + p.link;
    }

    /** the same after its link was followed to there */
    public static String led(String subject, String link, String to) {
        Place p = Place.of(subject, link).led(to);
        return p.name + " | " + p.address;
    }

    public void sendPlace(String subject, String text) {
        final List<String> mine = answers = new ArrayList<String>();
        Radio.send(Place.of(subject, text), (how, why) -> mine.add(how + (why.isEmpty() ? "" : ": " + why)));
    }

    public void holdPlace(String subject, String text) {
        Radio.hold(text == null ? null : Place.of(subject, text));
    }

    private Place looked;

    /** Google is asked where the link of the waiting place leads, and its answer comes later. */
    public void lookUp(String to) {
        looked = Radio.place().led(to);
    }

    public void address() {
        Radio.better(looked);
    }

    public static boolean asks(String subject, String text) {
        return Place.of(subject, text).asks();
    }

    public String heldAddress() {
        return Radio.place() == null ? null : Radio.place().address;
    }

    public String heldPlace() {
        return Radio.place() == null ? null : Radio.place().name;
    }

    // ---------- words ----------

    public static String open(int mask) {
        return Words.open(mask);
    }

    public static String closed(int named, boolean past) {
        return Words.closed(named, past);
    }

    public static String picture(int mask) {
        return Words.picture(mask);
    }

    public static String when(long at, long now, boolean h24) {
        Words.hours24 = h24;
        try {
            return Words.when(at, now);
        } finally {
            Words.hours24 = false;
        }
    }

    public static String bare(String s) {
        return Words.bare(s);
    }

    public static String codeText(JSONObject j, long at) {
        return CodeList.of(j, at).text();
    }

    public static String codeSaved(JSONObject j, long at) {
        return CodeList.load(CodeList.of(j, at).save()).text();
    }

    // ---------- the phone app as it was in 2.1.0, on the line only ----------

    /** Takes one connection, greets it like 2.1.0 did, and hands out what it hears. */
    public static Thread old(final java.net.ServerSocket ss, final byte[] key, final List<String> heard) {
        Thread t = new Thread(() -> {
            try (java.net.Socket s = ss.accept()) {
                Wire w = new Wire(new java.io.DataInputStream(s.getInputStream()), new java.io.DataOutputStream(s.getOutputStream()), key, false);
                heard.add(w.read());
                w.write("{\"t\":\"hi\",\"v\":3}");
                w.write("{\"t\":\"n\",\"key\":\"k\",\"pkg\":\"app\",\"title\":\"Hello\"}");
                while (true) heard.add(w.read());
            } catch (Exception e) {
                heard.add("end");
            }
        }, "old-phone");
        t.setDaemon(true);
        t.start();
        return t;
    }
}
