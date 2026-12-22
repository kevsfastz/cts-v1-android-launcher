package ctsv.dash;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

/** One message from the phone. */
final class PhoneNote {
    String key = "", pkg = "", app = "", title = "", text = "", cat = "", conv = "", convName = "", who = "", snd = "", quietWhy = "";
    long when, at;
    int count;
    boolean canReply, canRead, dnd, quiet, fav, unread = true;

    boolean madeUp;
    JSONArray lines = new JSONArray(), links = new JSONArray(), phones = new JSONArray(), acts = new JSONArray();
    Bitmap avatar, pic, icon;
    private String avatarB64;

    static PhoneNote from(JSONObject j, Bitmap icon) {
        PhoneNote n = new PhoneNote();
        n.key = j.optString("key");
        n.pkg = j.optString("pkg");
        n.app = j.optString("app", n.pkg);
        n.title = j.optString("title");
        n.text = j.optString("text");
        n.cat = j.optString("cat");
        n.conv = j.optString("conv", n.pkg + "|" + n.title);
        n.convName = j.optString("convName", n.title);
        n.who = j.optString("who", n.title);
        n.snd = j.optString("snd");
        n.quietWhy = j.optString("quietWhy");
        n.when = j.optLong("when", System.currentTimeMillis());
        n.at = j.optLong("at", System.currentTimeMillis());
        n.count = j.optInt("count", 1);
        n.canReply = j.optBoolean("canReply");
        n.canRead = j.optBoolean("canRead");
        n.dnd = j.optBoolean("dnd");
        n.quiet = j.optBoolean("quiet");
        n.fav = j.optBoolean("fav");
        n.unread = j.optBoolean("unread", true);
        n.madeUp = j.optBoolean("madeUp");
        if (j.optJSONArray("lines") != null) n.lines = j.optJSONArray("lines");
        if (j.optJSONArray("links") != null) n.links = j.optJSONArray("links");
        if (j.optJSONArray("phones") != null) n.phones = j.optJSONArray("phones");
        if (j.optJSONArray("acts") != null) n.acts = j.optJSONArray("acts");
        n.avatarB64 = j.optString("avatar", null);
        n.avatar = decode(n.avatarB64);
        n.pic = decode(j.optString("pic", null));
        n.icon = icon;
        return n;
    }

    static Bitmap decode(String b64) {
        if (b64 == null || b64.isEmpty()) return null;
        try {
            byte[] b = Base64.decode(b64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(b, 0, b.length);
        } catch (Exception e) {
            return null;
        }
    }

    JSONObject save() {
        try {
            JSONObject j = new JSONObject().put("key", key).put("pkg", pkg).put("app", app).put("title", title).put("text", text)
                    .put("cat", cat).put("conv", conv).put("convName", convName).put("who", who).put("snd", snd).put("when", when)
                    .put("at", at).put("count", count).put("canReply", canReply).put("canRead", canRead).put("dnd", dnd)
                    .put("quiet", quiet).put("fav", fav).put("unread", unread).put("madeUp", madeUp).put("lines", lines)
                    .put("links", links).put("phones", phones).put("acts", acts);
            if (avatarB64 != null) j.put("avatar", avatarB64);
            return j;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    boolean group() {
        return !convName.isEmpty() && !who.isEmpty() && !convName.equals(who) && !title.equals(who);
    }

    boolean message() {
        return "msg".equals(cat) || lines.length() > 0;
    }

    String firstLink() {
        return links.length() > 0 ? links.optString(0) : null;
    }

    String firstPhone() {
        return phones.length() > 0 ? phones.optString(0) : null;
    }

    int callAction() {
        for (int i = 0; i < acts.length(); i++) {
            JSONObject a = acts.optJSONObject(i);
            if (a == null) continue;
            String t = a.optString("title").toLowerCase(java.util.Locale.US);
            if (a.optBoolean("call") || t.equals("call back") || t.equals("call")) return a.optInt("i");
        }
        return -1;
    }

    String meetingLink() {
        for (int i = 0; i < links.length(); i++) {
            String u = links.optString(i).toLowerCase(java.util.Locale.US);
            if (u.contains("zoom.us/") || u.contains("teams.microsoft.com") || u.contains("teams.live.com") || u.contains("meet.google.com"))
                return links.optString(i);
        }
        return null;
    }
}
