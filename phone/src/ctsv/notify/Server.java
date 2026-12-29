package ctsv.notify;

import android.os.SystemClock;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Waits for the radio. Only a radio with the same pairing code gets past Wire. */
final class Server {
    static final String TAG = "CtsvNotify";
    static final int TCP = 48211, UDP = 48212;

    /** Whoever does what the radio asks for: reply, mark as read, call. The answer, or null. */
    interface Ear {
        JSONObject command(JSONObject c) throws Exception;
    }

    static final class Client {
        final Socket s;
        final Wire wire;
        final Set<String> iconsSent = new HashSet<String>();
        final String who;
        /** it tells about the car, and takes the names in Radio */
        final boolean car;
        /** its number there */
        int link;

        Client(Socket s, Wire wire, boolean car) {
            this.s = s;
            this.wire = wire;
            this.car = car;
            who = s.getInetAddress().getHostAddress();
        }
    }

    private final ArrayList<Client> clients = new ArrayList<Client>();

    /** A message that came while the radio was gone for a moment. */
    private static final class Late {
        String pkg, json, icon;
        long at;
    }

    /** so long it is kept for it, and so many of them. By the key of the notification */
    static final long LATE_MS = 120000L;
    private static final int LATE_MOST = 20;
    private final LinkedHashMap<String, Late> late = new LinkedHashMap<String, Late>();
    /** everything that happens to a notification has a number: one that failed on its way must not come back after what came later */
    private long numbers;
    private final LinkedHashMap<String, Long> last = new LinkedHashMap<String, Long>();
    private static final int LAST_MOST = 100;
    /** when the radio went, 0 = none was here */
    private long goneAt;

    private final ExecutorService sender = Executors.newSingleThreadExecutor();
    private volatile boolean running;
    /** connections that have not shown yet that they know the code */
    private final java.util.concurrent.atomic.AtomicInteger strangers = new java.util.concurrent.atomic.AtomicInteger();
    private static final int STRANGERS_MOST = 4;
    /** 0 = any that is free: the tests have no fixed one */
    int tcp = TCP, udp = UDP;
    private ServerSocket ss;
    private DatagramSocket ds;

    static volatile String status = "Not started";

    /** made from the pairing code, null until one was typed */
    static volatile byte[] pairing;

    volatile Ear listener;
    static volatile long lastSent;
    /** a radio was here whose code is not the one that was typed in */
    static volatile boolean wrong;

    void start() {
        if (running) return;
        running = true;
        new Thread(new Runnable() {
            public void run() {
                acceptLoop();
            }
        }, "notify-tcp").start();
        new Thread(new Runnable() {
            public void run() {
                udpLoop();
            }
        }, "notify-udp").start();
        new Thread(new Runnable() {
            public void run() {
                pingLoop();
            }
        }, "notify-ping").start();
    }

    void stop() {
        running = false;
        try {
            if (ss != null) ss.close();
        } catch (Exception ignored) {
        }
        try {
            if (ds != null) ds.close();
        } catch (Exception ignored) {
        }
        synchronized (clients) {
            for (Client c : clients) close(c);
            clients.clear();
        }
        status = "Stopped";
        Radio.left(Radio.link());
    }

    /** where it listens, or -1 */
    int port() {
        ServerSocket s = ss;
        return s == null || !s.isBound() || s.isClosed() ? -1 : s.getLocalPort();
    }

    private void acceptLoop() {
        while (running) {
            try {
                ss = new ServerSocket();
                ss.setReuseAddress(true);
                ss.bind(new InetSocketAddress(tcp));
                status = "Waiting for the radio";
                while (running) {
                    final Socket s = ss.accept();
                    if (strangers.incrementAndGet() > STRANGERS_MOST) {
                        strangers.decrementAndGet();
                        s.close();
                        continue;
                    }
                    new Thread(new Runnable() {
                        public void run() {
                            serve(s);
                        }
                    }, "notify-client").start();
                }
            } catch (Exception e) {
                if (running) Log.w(TAG, "tcp: " + e);
                sleep(2000);
            }
        }
    }

    private void serve(Socket s) {
        Client c = null;
        boolean stranger = true;
        try {
            s.setTcpNoDelay(true);
            s.setSoTimeout(15000);
            byte[] key = pairing;
            if (key == null) throw new Exception("not paired yet");
            Wire wire = new Wire(new DataInputStream(new BufferedInputStream(s.getInputStream())),
                    new DataOutputStream(new BufferedOutputStream(s.getOutputStream())), key, false);
            JSONObject hello = new JSONObject(wire.read());
            if (!"hello".equals(hello.optString("t"))) throw new Exception("no hello");
            stranger = false;
            strangers.decrementAndGet();
            // the greeting goes first: from here on messages may come in between
            // car: this app knows what PhoneCar in the launcher says. A launcher of before does not look at it
            wire.write(new JSONObject().put("t", "hi").put("v", 3).put("car", 1).toString());
            if (key != pairing) throw new Exception("the code was changed");
            c = new Client(s, wire, hello.optInt("car") > 0);
            s.setSoTimeout(0);
            synchronized (clients) {
                // a new code drops everybody under this lock: whoever got here with the old one stays out
                if (key != pairing) throw new Exception("the code was changed");
                // there is one radio: an older connection is one it has forgotten, and would hold up every message
                for (Client old : clients) close(old);
                clients.clear();
                clients.add(c);
                c.link = Radio.joined(c.car);
                long now = SystemClock.elapsedRealtime();
                for (Late l : late.values()) if (now - l.at < LATE_MS) broadcast(l.pkg, l.json, l.icon);
                late.clear();
            }
            wrong = false;
            status = "Connected to the radio";
            Log.i(TAG, "radio connected");

            while (running) {
                JSONObject cmd = new JSONObject(wire.read());
                // it has not heard from us for a while: this phone was asleep
                if ("ping".equals(cmd.optString("t"))) {
                    sendTo(c, PING);
                    continue;
                }
                if (Radio.heard(cmd, c.link)) continue;
                Ear l = listener;
                if (l == null) continue;
                try {
                    JSONObject ans = l.command(cmd);
                    if (ans != null) sendTo(c, ans.toString());
                } catch (Exception e) {
                    Log.w(TAG, "command " + cmd.optString("t") + ": " + e);
                    sendTo(c, new JSONObject().put("t", "res").put("id", cmd.optInt("id")).put("for", cmd.optString("t"))
                            .put("ok", false).put("why", String.valueOf(e)).toString());
                }
            }
        } catch (Wire.WrongCode e) {
            wrong = true;
            status = "The radio has another pairing code";
            Log.i(TAG, "a radio with another pairing code");
        } catch (Exception e) {
            Log.i(TAG, "connection ended: " + e);
        } finally {
            if (stranger) strangers.decrementAndGet();
            if (c != null) {
                synchronized (clients) {
                    if (clients.remove(c)) goneAt = SystemClock.elapsedRealtime();
                    if (clients.isEmpty() && running) status = "Waiting for the radio";
                }
                Radio.left(c.link);
            }
            try {
                s.close();
            } catch (Exception ignored) {
            }
        }
    }

    private void udpLoop() {
        byte[] buf = new byte[64];
        while (running) {
            try {
                ds = new DatagramSocket(null);
                ds.setReuseAddress(true);
                ds.setBroadcast(true);
                ds.bind(new InetSocketAddress(udp));
                while (running) {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    ds.receive(p);
                    String q = new String(p.getData(), 0, p.getLength(), StandardCharsets.US_ASCII);
                    if (q.equals("CTSVNOTIFY?")) {
                        byte[] a = "CTSVNOTIFY!".getBytes(StandardCharsets.US_ASCII);
                        ds.send(new DatagramPacket(a, a.length, p.getAddress(), p.getPort()));
                    }
                }
            } catch (Exception e) {
                if (running) Log.w(TAG, "udp: " + e);
                sleep(2000);
            }
        }
    }

    private static final String PING = "{\"t\":\"ping\"}";

    private void pingLoop() {
        while (running) {
            sleep(20000);
            broadcast(null, PING, null);
        }
    }

    void broadcast(final String pkg, final String json, final String iconPng) {
        broadcast(pkg, json, iconPng, pkg == null ? 0 : number(key(json)));
    }

    private void broadcast(final String pkg, final String json, final String iconPng, final long number) {
        sender.execute(new Runnable() {
            public void run() {
                send(pkg, json, iconPng, number);
            }
        });
    }

    private static String key(String json) {
        try {
            return new JSONObject(json).optString("key");
        } catch (org.json.JSONException e) {
            return "";
        }
    }

    /** The number of what happens to it now: it was posted, changed or taken away. */
    private long number(String key) {
        synchronized (clients) {
            last.remove(key);
            last.put(key, ++numbers);
            if (last.size() > LAST_MOST) last.remove(last.keySet().iterator().next());
            return numbers;
        }
    }

    private void send(String pkg, String json, String iconPng, long number) {
        ArrayList<Client> copy;
        synchronized (clients) {
            copy = new ArrayList<Client>(clients);
        }
        // it waited for its turn, and the radio went meanwhile
        if (copy.isEmpty() && pkg != null && soon()) keep(pkg, json, iconPng, number);
        for (Client c : copy) {
            try {
                String j = json;
                if (pkg != null && iconPng != null && !c.iconsSent.contains(pkg)) {
                    j = new JSONObject(json).put("icon", iconPng).toString();
                    c.iconsSent.add(pkg);
                }
                c.wire.write(j);
                if (pkg != null) lastSent = System.currentTimeMillis();
            } catch (Exception e) {
                Log.w(TAG, "send to " + c.who + ": " + e);
                close(c);
                synchronized (clients) {
                    if (clients.remove(c)) goneAt = SystemClock.elapsedRealtime();
                }
                if (pkg != null) keep(pkg, json, iconPng, number);
            }
        }
    }

    /** The radio was here a moment ago and will be back in some seconds, or it is back just now: then keep() sends it. */
    boolean soon() {
        synchronized (clients) {
            return !clients.isEmpty() || goneAt != 0 && SystemClock.elapsedRealtime() - goneAt < LATE_MS;
        }
    }

    /** For the radio when it is back. A newer one of the same notification takes the place of the older one. */
    void keep(String pkg, String json, String iconPng) {
        keep(pkg, json, iconPng, number(key(json)));
    }

    private void keep(String pkg, String json, String iconPng, long number) {
        Late l = new Late();
        l.pkg = pkg;
        l.json = json;
        l.icon = iconPng;
        l.at = SystemClock.elapsedRealtime();
        String key = key(json);
        synchronized (clients) {
            // read, cleared or changed on the phone while this one was on its way
            Long since = last.get(key);
            if (since != null && since > number) return;
            // it came back in this very moment
            if (!clients.isEmpty()) {
                broadcast(pkg, json, iconPng, number);
                return;
            }
            late.remove(key);
            late.put(key, l);
            if (late.size() > LATE_MOST) late.remove(late.keySet().iterator().next());
        }
    }

    /** It was read or cleared on the phone. */
    void drop(String key) {
        synchronized (clients) {
            late.remove(key);
            number(key);
        }
    }

    void sendTo(final Client c, final String json) {
        sender.execute(new Runnable() {
            public void run() {
                try {
                    c.wire.write(json);
                } catch (Exception e) {
                    Log.w(TAG, "send to " + c.who + ": " + e);
                    close(c);
                }
            }
        });
    }

    /** To a radio that knows about the car. */
    boolean toRadio(String json) {
        Client to = null;
        synchronized (clients) {
            for (Client c : clients) if (c.car) to = c;
        }
        if (to != null) sendTo(to, json);
        return to != null;
    }

    void dropAll() {
        synchronized (clients) {
            for (Client c : clients) close(c);
            clients.clear();
        }
    }

    boolean anyClient() {
        synchronized (clients) {
            return !clients.isEmpty();
        }
    }

    private static void close(Client c) {
        try {
            c.s.close();
        } catch (Exception ignored) {
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }
}
