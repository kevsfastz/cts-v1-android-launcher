package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/** The large card: the message, quick replies, the microphone, the check before sending, and what to mute. */
final class PhoneSheet extends View implements Spots.Has {
    static final int MESSAGE = 0, REPLY = 1, LISTEN = 2, CONFIRM = 3, MUTE = 4, DONE = 5;

    interface Act {
        void on(String what);
    }

    int mode;
    PhoneNote note;

    /** the car moves: who wrote is shown, what they wrote is not */
    boolean hide;
    Act act;

    String words = "";

    float level;

    float muteX = 390f, muteY = 160f;

    private final Paint dim = new Paint(), card = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x38ffffff), fill = new Paint(Paint.ANTI_ALIAS_FLAG),
            pillEdge = Ui.stroke(1.2f, 0x80ffffff), xp = Ui.stroke(2f, 0xffc8cbcf), rule = new Paint();
    private final TextPaint title = NotifyCard.tp(24f, 500, 100, 0xfff2f3f4), sub = NotifyCard.tp(18f, 300, 100, 0xffa0a5ac),
            body = NotifyCard.tp(20f, 300, 100, 0xfff2f3f4), who = NotifyCard.tp(18f, 500, 100, 0xff9aa0a8), time = NotifyCard.tp(18f, 300, 100, 0xffa0a5ac),
            pl = NotifyCard.tp(18f, 400, 100, 0xffeceef0), big = NotifyCard.tp(26f, 400, 100, 0xfff2f3f4), item = NotifyCard.tp(20f, 400, 100, 0xfff2f3f4),
            hint = NotifyCard.tp(18f, 400, 100, 0xffa0a5ac);
    private final RectF r = new RectF();

    private final ArrayList<RectF> hits = new ArrayList<RectF>();
    private final ArrayList<String> hitWhat = new ArrayList<String>();
    private RectF cardRect = new RectF();

    PhoneSheet(Context c) {
        super(c);
        dim.setColor(0xb8000000);
        card.setColor(0xff0a0b0c);
        pl.setTextAlign(Paint.Align.CENTER);
        hint.setTextAlign(Paint.Align.CENTER);
        xp.setStrokeCap(Paint.Cap.ROUND);
        rule.setColor(0x1affffff);
    }

    /** drawn there, and so far around it for the finger */
    private void hit(float l, float t, float rgt, float b, float x, float y, String what) {
        hits.add(new RectF(l - x, t - y, rgt + x, b + y));
        hitWhat.add(what);
        drawn.add(new RectF(l, t, rgt, b));
    }

    private final ArrayList<RectF> drawn = new ArrayList<RectF>();

    @Override
    public void spots(Spots to) {
        for (int i = 0; i < hits.size(); i++) {
            RectF d = drawn.get(i), f = hits.get(i);
            to.add(hitWhat.get(i), d.left, d.top, d.width(), d.height(), f.left, f.top, f.width(), f.height());
        }
    }

    private void pill(Canvas c, float x, float y, float w, float h, String t, String what, boolean accent) {
        r.set(x, y, x + w, y + h);
        fill.setColor(accent ? Theme.cur.acc : down == hits.size() ? 0xff3a3d42 : 0xff1a1c1f);
        c.drawRoundRect(r, h / 2f, h / 2f, fill);
        if (!accent) c.drawRoundRect(r, h / 2f, h / 2f, pillEdge);
        c.drawText(NotifyCard.drawable(t, pl), x + w / 2f, y + h / 2f + 6.2f, pl);
        hit(x, y, x + w, y + h, 4f, (Spots.FINGER - h) / 2f, what);
    }

    private void close(Canvas c, float x, float y) {
        c.drawLine(x, y, x + 16f, y + 16f, xp);
        c.drawLine(x + 16f, y, x, y + 16f, xp);
        hit(x, y, x + 16f, y + 16f, 28f, 28f, "close");
    }

    private void cardAt(Canvas c, float x, float y, float w, float h) {
        cardRect = new RectF(x, y, x + w, y + h);
        c.drawRoundRect(cardRect, 8f, 8f, card);
        c.drawRoundRect(cardRect, 8f, 8f, edge);
    }

    static ArrayList<String> wrap(String text, Paint p, float w, int max) {
        ArrayList<String> out = new ArrayList<String>();
        for (String para : text.split("\n")) {
            String line = "";
            for (String word : para.split(" ")) {
                String t = line.isEmpty() ? word : line + " " + word;
                if (p.measureText(t) > w && !line.isEmpty()) {
                    out.add(line);
                    line = word;
                } else line = t;
                while (p.measureText(line) > w && line.length() > 1) {
                    int k = p.breakText(line, true, w, null);
                    out.add(line.substring(0, Math.max(1, k)));
                    line = line.substring(Math.max(1, k));
                }
            }
            out.add(line);
        }
        if (out.size() > max) {
            ArrayList<String> cut = new ArrayList<String>(out.subList(0, max));
            cut.set(max - 1, cut.get(max - 1) + "...");
            return cut;
        }
        return out;
    }

    private static final SimpleDateFormat HM = new SimpleDateFormat("h:mm", Locale.US), HMA = new SimpleDateFormat("h:mm a", Locale.US);

    @Override
    protected void onDraw(Canvas c) {
        hits.clear();
        drawn.clear();
        hitWhat.clear();
        c.translate(Ui.ox, Ui.oy);
        c.scale(Ui.s, Ui.s);
        if (note == null) return;
        if (mode != MUTE) c.drawRect(-Ui.ox / Ui.s, -Ui.oy / Ui.s, 1024f + Ui.ox / Ui.s, 600f + Ui.oy / Ui.s, dim);
        switch (mode) {
            case MESSAGE:
                drawMessage(c);
                break;
            case REPLY:
            case LISTEN:
                drawReply(c);
                break;
            case CONFIRM:
                drawConfirm(c);
                break;
            case MUTE:
                drawMute(c);
                break;
            default:
                cardAt(c, 352f, 240f, 320f, 110f);
                c.drawText(NotifyCard.drawable(words, item), 512f - item.measureText(words) / 2f, 302f, item);
        }
    }

    private void drawMessage(Canvas c) {
        float X = 152f, Y = 50f, W = 720f, H = 490f;
        cardAt(c, X, Y, W, H);
        NotifyCard.PhoneDraw.face(c, note, X + 28f, Y + 24f, 64f);
        float tw = W - 110f - 70f;
        String head = note.title.isEmpty() ? note.app : note.title;
        c.drawText(TextUtils.ellipsize(NotifyCard.drawable(head, title), title, tw, TextUtils.TruncateAt.END).toString(), X + 110f, Y + 52f, title);
        String s = note.app + "  \u00b7  " + HMA.format(new Date(note.when)) + (note.count > 1 ? "  \u00b7  " + note.count + " messages" : "");
        c.drawText(NotifyCard.drawable(s, sub), X + 110f, Y + 80f, sub);
        close(c, X + W - 48f, Y + 30f);

        float top = Y + 108f, bottom = Y + H - 84f - (note.pic != null ? 136f : 0f), lw = W - 56f - 70f;
        ArrayList<String[]> rows = new ArrayList<String[]>();
        if (hide) {
            rows.add(new String[]{"", "Hidden while the car is moving.", ""});
        } else if (note.lines.length() > 0) {
            String last = null;
            for (int i = 0; i < note.lines.length(); i++) {
                JSONObject l = note.lines.optJSONObject(i);
                if (l == null) continue;
                String w = l.optString("who"), t = l.optString("text");
                if (w.isEmpty()) w = "You";
                if (t.isEmpty() && l.optBoolean("image")) t = "Photo";
                if (note.group() && !w.equals(last)) rows.add(new String[]{w, null, null});
                last = w;
                ArrayList<String> wl = wrap(NotifyCard.drawable(t, body), body, lw, 8);
                for (int k = 0; k < wl.size(); k++)
                    rows.add(new String[]{"", wl.get(k), k == wl.size() - 1 && l.optLong("when") > 0 ? HM.format(new Date(l.optLong("when"))) : ""});
            }
        } else {
            for (String l : wrap(NotifyCard.drawable(note.text, body), body, lw, 14)) rows.add(new String[]{"", l, ""});
        }

        float need = 0f;
        int from = rows.size();
        while (from > 0) {
            float hgt = rows.get(from - 1)[1] == null ? 26f : 28f;
            if (need + hgt > bottom - top) break;
            need += hgt;
            from--;
        }
        float y = top;
        for (int i = from; i < rows.size(); i++) {
            String[] row = rows.get(i);
            if (row[1] == null) {
                c.drawText(NotifyCard.drawable(row[0], who), X + 28f, y + 18f, who);
                y += 26f;
            } else {
                c.drawText(row[1], X + 28f, y + 20f, body);
                if (!row[2].isEmpty()) c.drawText(row[2], X + W - 28f - time.measureText(row[2]), y + 20f, time);
                y += 28f;
            }
        }
        if (note.pic != null && !hide) NotifyCard.PhoneDraw.picture(c, note.pic, X + 28f, Y + H - 84f - 128f, 210f, 120f, 10f);

        ArrayList<String[]> b = new ArrayList<String[]>();
        if (note.canReply) b.add(new String[]{"Reply", "reply"});
        if (note.callAction() >= 0) b.add(new String[]{"Call back", "call"});
        else if (note.firstPhone() != null) b.add(new String[]{"Call", "call"});
        b.add(new String[]{"Mute", "mute"});
        if (note.meetingLink() != null) b.add(new String[]{"Join", "link"});
        else if (note.firstLink() != null) b.add(new String[]{"Open link", "link"});
        if (note.canRead) b.add(new String[]{"Mark as read", "read"});
        float bx = X + 28f, by = Y + H - 68f;
        for (String[] one : b) {
            float bw = Math.max(104f, pl.measureText(one[0]) + 36f);
            if (bx + bw > X + W - 28f) break;
            pill(c, bx, by, bw, 48f, one[0], one[1], false);
            bx += bw + 12f;
        }
    }

    private void drawReply(Canvas c) {
        float X = 152f, Y = 50f, W = 720f, H = 490f;
        cardAt(c, X, Y, W, H);
        String to = note.group() ? note.convName : note.who.isEmpty() ? note.title : note.who;
        c.drawText(TextUtils.ellipsize("Reply to " + NotifyCard.drawable(to, title), title, W - 120f, TextUtils.TruncateAt.END).toString(), X + 28f, Y + 48f, title);
        c.drawText(NotifyCard.drawable(note.app, sub), X + 28f, Y + 74f, sub);
        close(c, X + W - 48f, Y + 30f);
        float cx = X + W / 2f, cy = Y + 374f;
        if (mode == REPLY) {
            for (int i = 0; i < PhoneNotes.QUICK.length; i++) {
                int col = i % 2, row = i / 2;
                pill(c, X + 28f + col * 344f, Y + 100f + row * Spots.FINGER, 320f, 48f, PhoneNotes.QUICK[i], "quick:" + PhoneNotes.QUICK[i], false);
            }
        } else {
            c.drawText("Listening...", cx, Y + 118f, hint);
            ArrayList<String> wl = wrap(words.isEmpty() ? "" : "\u201c" + words + "\u201d", big, W - 80f, 3);
            float ty = Y + 160f;
            for (String l : wl) {
                c.drawText(l, cx - big.measureText(l) / 2f, ty, big);
                ty += 34f;
            }
        }

        if (mode == LISTEN) {
            fill.setColor(Ui.alpha(0xff1a73e8, 0.25f));
            c.drawCircle(cx, cy, 40f + 22f * Math.min(1f, level), fill);
        }
        fill.setColor(0xff1a73e8);
        c.drawCircle(cx, cy, 40f, fill);
        fill.setColor(0xffffffff);
        r.set(cx - 9f, cy - 22f, cx + 9f, cy + 6f);
        c.drawRoundRect(r, 9f, 9f, fill);
        Paint arc = Ui.stroke(3f, 0xffffffff);
        r.set(cx - 16f, cy - 12f, cx + 16f, cy + 14f);
        c.drawArc(r, 0f, 180f, false, arc);
        c.drawLine(cx, cy + 14f, cx, cy + 22f, arc);
        hit(cx - 40f, cy - 40f, cx + 40f, cy + 40f, 12f, 12f, "mic");
        c.drawText(mode == LISTEN ? "Tap to stop" : "Tap the mic and speak", cx, cy + 66f, hint);
    }

    private void drawConfirm(Canvas c) {
        float X = 152f, Y = 80f, W = 720f, H = 420f;
        cardAt(c, X, Y, W, H);
        String to = note.group() ? note.convName : note.who.isEmpty() ? note.title : note.who;
        c.drawText(TextUtils.ellipsize("Reply to " + NotifyCard.drawable(to, title), title, W - 120f, TextUtils.TruncateAt.END).toString(), X + 28f, Y + 48f, title);
        c.drawText(NotifyCard.drawable(note.app, sub), X + 28f, Y + 74f, sub);
        close(c, X + W - 48f, Y + 30f);
        c.drawText("You said:", X + 28f, Y + 120f, sub);
        float ty = Y + 160f;
        for (String l : wrap("\u201c" + words + "\u201d", big, W - 56f, 5)) {
            c.drawText(l, X + 28f, ty, big);
            ty += 36f;
        }
        pill(c, X + W / 2f - 170f, Y + H - 84f, 160f, 50f, "Send", "send", true);
        pill(c, X + W / 2f + 10f, Y + H - 84f, 160f, 50f, "Cancel", "close", false);
    }

    private void drawMute(Canvas c) {
        ArrayList<String[]> items = new ArrayList<String[]>();
        items.add(new String[]{"30 minutes", "mute:30m"});
        items.add(new String[]{"1 hour", "mute:1h"});
        items.add(new String[]{"Until key off", "mute:key"});
        if (note.message()) items.add(new String[]{note.group() ? note.convName : note.who.isEmpty() ? note.title : note.who, "mute:chat"});
        items.add(new String[]{"All " + note.app, "mute:app"});
        float W = 300f, H = items.size() * Spots.FINGER + 16f;
        // it opens under the button that was tapped: a long one moves up, so that all of it can be seen
        float muteY = Math.min(this.muteY, 600f - 8f - H);
        cardAt(c, muteX, muteY, W, H);
        for (int i = 0; i < items.size(); i++) {
            float y = muteY + 8f + i * Spots.FINGER;
            if (down == hits.size()) {
                fill.setColor(0x24ffffff);
                c.drawRect(muteX + 1f, y, muteX + W - 1f, y + Spots.FINGER, fill);
            }
            c.drawText(TextUtils.ellipsize(NotifyCard.drawable(items.get(i)[0], item), item, W - 48f, TextUtils.TruncateAt.END).toString(), muteX + 24f, y + 43f, item);
            if (i < items.size() - 1) c.drawRect(muteX + 16f, y + Spots.FINGER - 1f, muteX + W - 16f, y + Spots.FINGER, rule);
            hit(muteX, y, muteX + W, y + Spots.FINGER, 0f, 0f, items.get(i)[1]);
        }
    }

    private int down = -1;

    private int at(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).contains(x, y)) return i;
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = (e.getX() - Ui.ox) / Ui.s, y = (e.getY() - Ui.oy) / Ui.s;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = at(x, y);
                invalidate();
                return true;
            case MotionEvent.ACTION_UP: {
                int was = down;
                down = -1;
                invalidate();
                if (act == null) return true;
                int now = at(x, y);
                if (was >= 0 && now == was) act.on(hitWhat.get(was));
                else if (was < 0 && !cardRect.contains(x, y) && mode != LISTEN) act.on("close");
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                down = -1;
                invalidate();
                return true;
            default:
                return true;
        }
    }
}
