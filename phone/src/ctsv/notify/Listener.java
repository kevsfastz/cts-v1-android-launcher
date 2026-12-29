package ctsv.notify;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.app.Person;
import android.app.RemoteInput;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.ContactsContract;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Base64;
import android.util.Log;
import android.util.Patterns;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.regex.Matcher;

/**
 * Reads the phone's notifications and hands them to Server. Also does what the radio asks for: reply, mark as read, call,
 * clear, send a sound.
 */
public class Listener extends NotificationListenerService implements Server.Ear {
    static volatile Listener live;
    final Server server = new Server();
    private final HashMap<String, Integer> lastHash = new HashMap<String, Integer>();
    private final HashMap<String, String> iconCache = new HashMap<String, String>();
    private final HashMap<String, String> labelCache = new HashMap<String, String>();

    final HashMap<String, Uri> sounds = new HashMap<String, Uri>();
    private HashSet<String> favorites = new HashSet<String>();
    private long favoritesAt;
    final Speech speech = new Speech(this);

    private final HashMap<String, String> convOf = new HashMap<String, String>();

    @Override
    public void onListenerConnected() {
        live = this;
        Body.start(this);
        Pairing.load(this);
        server.listener = this;
        server.start();
    }

    @Override
    public void onListenerDisconnected() {
        server.stop();
        if (live == this) live = null;
    }

    @Override
    public void onDestroy() {
        server.stop();
        if (live == this) live = null;
        super.onDestroy();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn, RankingMap rankings) {
        try {
            if (sbn.isOngoing()) return;
            Notification n = sbn.getNotification();
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            String pkg = sbn.getPackageName();
            if (pkg.equals(getPackageName())) return;
            // also one without an icon of its own is in the list where it can be switched off
            Messages.saw(this, pkg);
            if (!Messages.may(this, pkg)) return;
            Bundle x = n.extras;
            CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence text = x.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (text == null || text.length() == 0) text = x.getCharSequence(Notification.EXTRA_TEXT);
            String t = s(title), b = s(text);
            if (t.isEmpty() && b.isEmpty()) return;
            // what nobody heard is not remembered as said
            if (!server.anyClient()) {
                if (server.soon()) server.keep(pkg, describe(sbn, rankings, t, b).toString(), icon(pkg));
                return;
            }
            int h = (t + "\u0000" + b).hashCode();
            Integer was = lastHash.put(sbn.getKey(), h);
            if (was != null && was == h) return;
            server.broadcast(pkg, describe(sbn, rankings, t, b).toString(), icon(pkg));
        } catch (Exception e) {
            Log.w(Server.TAG, "posted: " + e);
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        lastHash.remove(sbn.getKey());
        server.drop(sbn.getKey());
        try {
            if (server.anyClient()) server.broadcast(null, new JSONObject().put("t", "rm").put("key", sbn.getKey()).toString(), null);
        } catch (Exception ignored) {
        }
    }

    private static String s(CharSequence c) {
        return c == null ? "" : c.toString().trim();
    }

    private JSONObject describe(StatusBarNotification sbn, RankingMap rankings, String t, String b) throws Exception {
        Notification n = sbn.getNotification();
        Bundle x = n.extras;
        String pkg = sbn.getPackageName();
        JSONObject j = new JSONObject().put("t", "n").put("key", sbn.getKey()).put("pkg", pkg).put("app", label(pkg))
                .put("title", t).put("text", b).put("when", sbn.getPostTime());
        if (n.category != null) j.put("cat", n.category);

        String convTitle = s(x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
        String conv = n.getShortcutId() != null ? n.getShortcutId() : !convTitle.isEmpty() ? convTitle : t;
        j.put("conv", pkg + "|" + conv).put("convName", !convTitle.isEmpty() ? convTitle : t);
        synchronized (convOf) {
            // only the app's own number for a chat says for sure which one it is, a name does not
            if (n.getShortcutId() != null) convOf.put(sbn.getKey(), pkg + "|" + conv);
            else convOf.remove(sbn.getKey());
        }

        String who = t;
        Parcelable[] msgs = x.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable.class);
        Bitmap pic = null;
        if (msgs != null && msgs.length > 0) {
            JSONArray lines = new JSONArray();
            for (int i = Math.max(0, msgs.length - 10); i < msgs.length; i++) {
                if (!(msgs[i] instanceof Bundle)) continue;
                Bundle m = (Bundle) msgs[i];
                String mt = s(m.getCharSequence("text"));
                String sender = s(m.getCharSequence("sender"));
                Person p = m.getParcelable("sender_person", Person.class);
                if (p != null && p.getName() != null) sender = p.getName().toString();
                JSONObject l = new JSONObject().put("text", mt).put("when", m.getLong("time")).put("who", sender);
                Uri data = m.getParcelable("uri", Uri.class);
                String type = m.getString("type");
                if (data != null && type != null && type.startsWith("image/")) {
                    l.put("image", true);
                    Bitmap bm = readImage(data);
                    if (bm != null) pic = bm;
                }
                lines.put(l);
                if (i == msgs.length - 1 && !sender.isEmpty()) who = sender;
            }
            j.put("lines", lines).put("count", msgs.length);
        }
        j.put("who", who);

        Icon large = n.getLargeIcon();
        Bitmap av = large == null ? null : toBitmap(large.loadDrawable(this), 96);
        if (av != null) j.put("avatar", png(av));

        if (pic == null) {
            Bitmap bp = x.getParcelable(Notification.EXTRA_PICTURE, Bitmap.class);
            if (bp != null) pic = bp;
            else {
                Icon pi = x.getParcelable(Notification.EXTRA_PICTURE_ICON, Icon.class);
                if (pi != null) pic = toBitmap(pi.loadDrawable(this), 0);
            }
        }
        if (pic != null) j.put("pic", jpeg(pic, 640));

        String all = t + "\n" + b;
        JSONArray links = new JSONArray(), phones = new JSONArray();
        Matcher m = Patterns.WEB_URL.matcher(all);
        while (m.find() && links.length() < 5) {
            String u = m.group();
            if (u.contains("://") || u.startsWith("www.") || u.matches("(?i)[a-z0-9.-]+\\.(com|net|org|io|be|co|tv|me|gl|ly)(/.*)?")) links.put(u);
        }
        Matcher pm = Patterns.PHONE.matcher(all);
        while (pm.find() && phones.length() < 3) {
            String num = pm.group().replaceAll("[^0-9+]", "");
            if (num.length() >= 7 && num.length() <= 15) phones.put(pm.group().trim());
        }
        if (links.length() > 0) j.put("links", links);
        if (phones.length() > 0) j.put("phones", phones);

        JSONArray acts = new JSONArray();
        Notification.Action[] as = n.actions;
        if (as != null) {
            for (int i = 0; i < as.length; i++) {
                Notification.Action a = as[i];
                JSONObject o = new JSONObject().put("i", i).put("title", s(a.title));
                if (a.getRemoteInputs() != null && a.getRemoteInputs().length > 0) o.put("reply", true);
                if (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ) o.put("read", true);
                if (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_CALL) o.put("call", true);
                acts.put(o);
            }
        }
        if (acts.length() > 0) j.put("acts", acts);
        if (findReply(n) != null) j.put("canReply", true);
        if (findRead(n) != null) j.put("canRead", true);

        Ranking r = new Ranking();
        boolean ranked = rankings != null && rankings.getRanking(sbn.getKey(), r);
        boolean dnd = ranked && !r.matchesInterruptionFilter();
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        boolean ringerQuiet = am != null && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL;
        NotificationChannel ch = ranked ? r.getChannel() : null;
        Uri sound = ch != null ? ch.getSound() : n.sound;
        boolean channelQuiet = ch != null && (ch.getImportance() < android.app.NotificationManager.IMPORTANCE_DEFAULT || sound == null);
        j.put("dnd", dnd).put("quiet", dnd || ringerQuiet || channelQuiet);
        if (dnd || ringerQuiet || channelQuiet) j.put("quietWhy", dnd ? "do not disturb" : ringerQuiet ? "phone on silent or vibrate" : "the app's channel makes no sound");
        if (sound != null) {
            String id = Integer.toHexString(sound.toString().hashCode());
            synchronized (sounds) {
                sounds.put(id, sound);
            }
            j.put("snd", id);
        }
        j.put("fav", favorite(who) || favorite(t));
        return j;
    }

    @Override
    public JSONObject command(JSONObject c) throws Exception {
        String t = c.optString("t"), key = c.optString("key");
        JSONObject res = new JSONObject().put("t", "res").put("id", c.optInt("id")).put("for", t);
        switch (t) {
            case "getsnd": {
                Uri u;
                synchronized (sounds) {
                    u = sounds.get(c.optString("snd"));
                }
                if (u == null) return res.put("ok", false).put("why", "unknown sound");
                byte[] data = readAll(actual(u), 1024 * 1024);
                if (data == null) return res.put("ok", false).put("why", "could not read " + u);
                return new JSONObject().put("t", "snd").put("snd", c.optString("snd")).put("data", Base64.encodeToString(data, Base64.NO_WRAP));
            }
            case "reply": {
                StatusBarNotification sbn = find(key);
                if (sbn == null || findReply(sbn.getNotification()) == null) sbn = newestOfChat(key);
                Notification.Action a = sbn == null ? null : findReply(sbn.getNotification());
                if (a == null) return res.put("ok", false).put("why", sbn == null
                        ? "it was cleared on your phone (Android only takes a reply through a notification)" : "this app takes no reply");
                Intent fill = new Intent();
                Bundle answers = new Bundle();
                for (RemoteInput ri : a.getRemoteInputs()) answers.putCharSequence(ri.getResultKey(), c.optString("text"));
                RemoteInput.addResultsToIntent(a.getRemoteInputs(), fill, answers);
                a.actionIntent.send(this, 0, fill);
                return res.put("ok", true);
            }
            case "act": {
                StatusBarNotification sbn = find(key);
                Notification.Action[] as = sbn == null ? null : sbn.getNotification().actions;
                int i = c.optInt("i", -1);
                if (as == null || i < 0 || i >= as.length) return res.put("ok", false).put("why", "no such button");
                send(as[i].actionIntent);
                return res.put("ok", true);
            }
            case "read": {
                StatusBarNotification sbn = find(key);
                Notification.Action a = sbn == null ? null : findRead(sbn.getNotification());
                if (a == null) return res.put("ok", false).put("why", "no mark-as-read button");
                send(a.actionIntent);
                return res.put("ok", true);
            }
            case "dismiss": {
                cancelNotification(key);
                return res.put("ok", true);
            }
            case "open": {
                StatusBarNotification sbn = find(key);
                if (sbn == null || sbn.getNotification().contentIntent == null) return res.put("ok", false).put("why", "gone");
                send(sbn.getNotification().contentIntent);
                return res.put("ok", true);
            }
            case "call": {
                String num = c.optString("number").replaceAll("[^0-9+*#]", "");
                if (num.isEmpty()) return res.put("ok", false).put("why", "no number");
                Intent call = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(call);
                return res.put("ok", true);
            }
            case "sttStart":
                speech.start(c.optInt("id"), c.optInt("rate", 16000));
                return null;
            case "au":
                speech.audio(c.optInt("id"), Base64.decode(c.optString("d"), Base64.DEFAULT));
                return null;
            case "sttEnd":
                speech.end(c.optInt("id"));
                return null;
            case "sttCancel":
                speech.cancel(c.optInt("id"));
                return null;
            default:
                return null;
        }
    }

    private void send(PendingIntent pi) throws Exception {
        android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic();
        o.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
        pi.send(this, 0, null, null, null, null, o.toBundle());
    }

    private StatusBarNotification newestOfChat(String key) {
        String conv;
        synchronized (convOf) {
            conv = convOf.get(key);
        }
        if (conv == null) return null;
        StatusBarNotification best = null;
        try {
            for (StatusBarNotification s : getActiveNotifications()) {
                String c;
                synchronized (convOf) {
                    c = convOf.get(s.getKey());
                }
                if (!conv.equals(c) || findReply(s.getNotification()) == null) continue;
                // two chats that go by the same name: better no answer than one to the wrong person
                if (best != null) return null;
                best = s;
            }
        } catch (Exception ignored) {
        }
        return best;
    }

    private StatusBarNotification find(String key) {
        try {
            StatusBarNotification[] a = getActiveNotifications(new String[]{key});
            return a != null && a.length > 0 ? a[0] : null;
        } catch (Exception e) {
            return null;
        }
    }

    static Notification.Action findReply(Notification n) {
        Notification.Action best = null;
        ArrayList<Notification.Action> all = new ArrayList<Notification.Action>();
        if (n.actions != null) for (Notification.Action a : n.actions) all.add(a);
        all.addAll(new Notification.WearableExtender(n).getActions());
        for (Notification.Action a : all) {
            if (a.getRemoteInputs() == null || a.getRemoteInputs().length == 0) continue;
            boolean free = false;
            for (RemoteInput ri : a.getRemoteInputs()) if (ri.getAllowFreeFormInput()) free = true;
            if (!free) continue;
            if (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_REPLY) return a;
            if (best == null) best = a;
        }
        return best;
    }

    static Notification.Action findRead(Notification n) {
        ArrayList<Notification.Action> all = new ArrayList<Notification.Action>();
        if (n.actions != null) for (Notification.Action a : n.actions) all.add(a);
        all.addAll(new Notification.WearableExtender(n).getActions());
        for (Notification.Action a : all) if (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ) return a;
        for (Notification.Action a : all) {
            String t = s(a.title).toLowerCase(Locale.US);
            if (t.equals("mark as read") || t.equals("mark read")) return a;
        }
        return null;
    }

    private boolean favorite(String name) {
        if (name == null || name.isEmpty()) return false;
        long now = System.currentTimeMillis();
        if (now - favoritesAt > 10 * 60 * 1000L) {
            favoritesAt = now;
            HashSet<String> f = new HashSet<String>();
            Cursor cur = null;
            try {
                cur = getContentResolver().query(ContactsContract.Contacts.CONTENT_URI, new String[]{ContactsContract.Contacts.DISPLAY_NAME},
                        ContactsContract.Contacts.STARRED + "=1", null, null);
                while (cur != null && cur.moveToNext()) {
                    String d = cur.getString(0);
                    if (d != null) f.add(d.trim().toLowerCase(Locale.US));
                }
            } catch (Exception e) {
                Log.w(Server.TAG, "favorites: " + e);
            } finally {
                if (cur != null) cur.close();
            }
            favorites = f;
        }
        return favorites.contains(name.trim().toLowerCase(Locale.US));
    }

    private String label(String pkg) {
        String l = labelCache.get(pkg);
        if (l != null) return l;
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            l = pm.getApplicationLabel(ai).toString();
        } catch (Exception e) {
            l = pkg;
        }
        labelCache.put(pkg, l);
        return l;
    }

    private String icon(String pkg) {
        if (iconCache.containsKey(pkg)) return iconCache.get(pkg);
        String out = null;
        try {
            Bitmap bm = toBitmap(getPackageManager().getApplicationIcon(pkg), 96);
            if (bm != null) out = png(bm);
        } catch (Exception e) {
            Log.w(Server.TAG, "icon " + pkg + ": " + e);
        }
        iconCache.put(pkg, out);
        return out;
    }

    private static Bitmap toBitmap(Drawable d, int size) {
        if (d == null) return null;
        if (d instanceof BitmapDrawable && size == 0) return ((BitmapDrawable) d).getBitmap();
        int w = size > 0 ? size : Math.max(1, Math.min(1280, d.getIntrinsicWidth()));
        int h = size > 0 ? size : Math.max(1, Math.min(1280, d.getIntrinsicHeight()));
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        d.setBounds(0, 0, w, h);
        d.draw(c);
        return bm;
    }

    private static String png(Bitmap bm) {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        bm.compress(Bitmap.CompressFormat.PNG, 100, bo);
        return Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
    }

    private static String jpeg(Bitmap bm, int max) {
        float k = Math.min(1f, max / (float) Math.max(bm.getWidth(), bm.getHeight()));
        Bitmap s = k < 1f ? Bitmap.createScaledBitmap(bm, Math.round(bm.getWidth() * k), Math.round(bm.getHeight() * k), true) : bm;
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        s.compress(Bitmap.CompressFormat.JPEG, 80, bo);
        return Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
    }

    private Uri actual(Uri u) {
        if (!"settings".equals(u.getAuthority())) return u;
        String key = u.getLastPathSegment();
        if (!"notification_sound".equals(key) && !"ringtone".equals(key) && !"alarm_alert".equals(key)) return u;
        String v = key == null ? null : android.provider.Settings.System.getString(getContentResolver(), key);
        return v == null || v.isEmpty() ? u : Uri.parse(v);
    }

    private Bitmap readImage(Uri u) {
        try {
            byte[] b = readAll(u, 8 * 1024 * 1024);
            if (b == null) return null;
            // measured first: a picture straight from a camera would take a hundred megabytes
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o);
            o.inJustDecodeBounds = false;
            o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 1280);
            return android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o);
        } catch (Exception e) {
            Log.i(Server.TAG, "image " + u + ": " + e);
            return null;
        }
    }

    private byte[] readAll(Uri u, int max) {
        try (InputStream in = getContentResolver().openInputStream(u)) {
            if (in == null) return null;
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > max) return null;
            }
            return bo.toByteArray();
        } catch (Exception e) {
            Log.i(Server.TAG, "read " + u + ": " + e);
            return null;
        }
    }
}
