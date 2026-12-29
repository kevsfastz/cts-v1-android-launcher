package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.TreeMap;

/** The phone message that drops down from the top, and the list of apps that may do so. */
final class NotifyCard extends View implements Spots.Has {
    interface Tap {
        void on(String what);

        void swiped();
    }

    static final float W = 700f, H = 176f;
    /** where its buttons stand, and how high they are; the cross takes the finger from there on to the corner */
    private static final float BY = 112f, BH = 48f, CROSS = W - 4f - Spots.FINGER;
    PhoneNote note;

    boolean hide;
    Tap tap;
    final ArrayList<String[]> buttons = new ArrayList<String[]>();
    private final float[] bx0 = new float[3], bx1 = new float[3];
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x3cffffff), pill = new Paint(Paint.ANTI_ALIAS_FLAG),
            pillEdge = Ui.stroke(1.2f, 0x80ffffff), xp = Ui.stroke(2f, 0xffc8cbcf);
    private final TextPaint ap = tp(18f, 400, 104, 0xffa0a5ac), wp = tp(18f, 300, 100, 0xffa0a5ac), tt = tp(24f, 500, 100, 0xfff2f3f4),
            bp = tp(20f, 300, 100, 0xffc4c7cb), lp = tp(18f, 400, 100, 0xffeceef0);
    private final RectF r = new RectF(4f, 4f, 696f, H - 4f), tmp = new RectF();

    NotifyCard(Context c) {
        super(c);
        bg.setColor(0xf60c0d0e);
        ap.setLetterSpacing(0.06f);
        lp.setTextAlign(Paint.Align.CENTER);
        xp.setStrokeCap(Paint.Cap.ROUND);
    }

    static TextPaint tp(float size, int w, int wd, int color) {
        return new TextPaint(Ui.paint(size, w, wd, color, Paint.Align.LEFT));
    }

    private static final long NEW_MS = 120000L;

    void setNote(PhoneNote n) {
        note = n;
        buttons.clear();
        if (n.canReply) buttons.add(new String[]{"reply", "Reply"});
        buttons.add(new String[]{"mute", "Mute"});
        if (n.meetingLink() != null) buttons.add(new String[]{"link", "Join"});
        else if (n.firstLink() != null) buttons.add(new String[]{"link", "Open link"});
        else if (n.callAction() >= 0) buttons.add(new String[]{"call", "Call back"});
        else if (n.firstPhone() != null) buttons.add(new String[]{"call", "Call"});
        else if (n.canRead) buttons.add(new String[]{"read", "Mark as read"});
        while (buttons.size() > 3) buttons.remove(buttons.size() - 1);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (note == null) return;
        c.scale(Ui.s, Ui.s);
        c.drawRoundRect(r, 10f, 10f, bg);
        c.drawRoundRect(r, 10f, 10f, edge);
        PhoneDraw.face(c, note, 20f, 20f, 60f);
        float x = 96f, right = note.pic != null ? 548f : CROSS, w = right - x;
        String a = drawable(note.app, ap).toUpperCase(java.util.Locale.US);
        c.drawText(a, x, 34f, ap);
        // the radio may have slept with it on the glass
        String when = (System.currentTimeMillis() - note.at < NEW_MS ? "now" : new java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(new java.util.Date(note.when))) + (note.count > 1 ? "  \u00b7  " + note.count + " new" : "");
        c.drawText(when, x + ap.measureText(a) + 12f, 34f, wp);

        String head = note.title.isEmpty() ? (hide ? note.app : note.text) : note.title;
        c.drawText(TextUtils.ellipsize(drawable(head, tt), tt, w, TextUtils.TruncateAt.END).toString(), x, 64f, tt);
        String body = hide ? (note.message() ? "New message" : "New notification") : note.title.isEmpty() ? "" : note.text;
        c.drawText(TextUtils.ellipsize(drawable(body.replace('\n', ' '), bp), bp, w, TextUtils.TruncateAt.END).toString(), x, 93f, bp);
        if (note.pic != null && !hide) PhoneDraw.picture(c, note.pic, 560f, 20f, 64f, 64f, 10f);

        c.drawLine(658f, 24f, 674f, 40f, xp);
        c.drawLine(674f, 24f, 658f, 40f, xp);

        float bxx = 96f;
        for (int i = 0; i < buttons.size(); i++) {
            String t = buttons.get(i)[1];
            float bw = Math.max(110f, lp.measureText(t) + 48f);
            tmp.set(bxx, BY, bxx + bw, BY + BH);
            pill.setColor(pressed == i ? 0xff3a3d42 : 0xff1a1c1f);
            c.drawRoundRect(tmp, BH / 2f, BH / 2f, pill);
            c.drawRoundRect(tmp, BH / 2f, BH / 2f, pillEdge);
            c.drawText(t, bxx + bw / 2f, BY + BH / 2f + 6.2f, lp);
            bx0[i] = bxx;
            bx1[i] = bxx + bw;
            bxx += bw + 12f;
        }
    }

    private float dx0, dy0;
    private boolean moved;

    boolean touching;

    float buttonLeft(String id) {
        for (int i = 0; i < buttons.size(); i++) if (buttons.get(i)[0].equals(id)) return bx0[i];
        return -1f;
    }
    private int pressed = -1;

    @Override
    public void spots(Spots to) {
        for (int i = 0; i < buttons.size(); i++) to.add(buttons.get(i)[1], bx0[i], BY, bx1[i] - bx0[i], BH, bx0[i] - 6f, H - Spots.FINGER, bx1[i] - bx0[i] + 12f, Spots.FINGER);
        to.add("cross", 658f, 24f, 16f, 16f, CROSS, 0f, W - CROSS, Spots.FINGER + 4f);
    }

    private int buttonAt(float x, float y) {
        if (y < H - Spots.FINGER) return -1;
        for (int i = 0; i < buttons.size(); i++) if (x >= bx0[i] - 6f && x <= bx1[i] + 6f) return i;
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getRawX(), y = e.getRawY();
        float lx = e.getX() / Ui.s, ly = e.getY() / Ui.s;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching = true;
                dx0 = x;
                dy0 = y;
                moved = false;
                pressed = buttonAt(lx, ly);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = x - dx0, dy = y - dy0;
                if (!moved && Math.hypot(dx, dy) > 14f * Ui.s) {
                    moved = true;
                    pressed = -1;
                    invalidate();
                }
                if (moved) {
                    if (Math.abs(dx) > Math.abs(dy)) {
                        setTranslationX(dx);
                        setTranslationY(0f);
                    } else {
                        setTranslationX(0f);
                        setTranslationY(Math.min(0f, dy));
                    }
                    setAlpha(1f - Math.min(0.7f, Math.max(Math.abs(getTranslationX()), Math.abs(getTranslationY())) / (W * Ui.s)));
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                touching = false;
                int was = pressed;
                pressed = -1;
                invalidate();
                if (moved) {
                    if (Math.abs(getTranslationX()) > 110f * Ui.s || getTranslationY() < -45f * Ui.s) {
                        if (tap != null) tap.swiped();
                    } else {
                        animate().translationX(0f).translationY(0f).alpha(1f).setDuration(Ui.d(150));
                    }
                    return true;
                }
                if (tap == null) return true;
                if (lx > CROSS && ly < Spots.FINGER + 4f) tap.on("x");
                else if (was >= 0 && was == buttonAt(lx, ly)) tap.on(buttons.get(was)[0]);
                else if (was < 0) tap.on("open");
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                pressed = -1;
                animate().translationX(0f).translationY(0f).alpha(1f).setDuration(Ui.d(150));
                invalidate();
                return true;
            default:
                return true;
        }
    }

    static String drawable(String s, Paint p) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            String one = new String(Character.toChars(cp));
            if (cp == 0x200D || cp == 0xFE0F || cp == 0xFE0E || Character.isWhitespace(cp) || p.hasGlyph(one)) b.append(one);
            i += Character.charCount(cp);
        }
        return b.toString().replaceAll("[ \\t]{2,}", " ").trim();
    }

    static boolean allowed(Context c, String pkg, String app) {
        SharedPreferences sp = Prefs.of(c);
        try {
            JSONObject seen = new JSONObject(sp.getString("notifyApps", "{}"));
            if (!app.equals(seen.optString(pkg, null))) {
                seen.put(pkg, app);
                sp.edit().putString("notifyApps", seen.toString()).apply();
            }
            return !off(c, pkg);
        } catch (Exception e) {
            return true;
        }
    }

    static TreeMap<String, String> seen(Context c) {
        TreeMap<String, String> out = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        try {
            JSONObject seen = new JSONObject(Prefs.of(c).getString("notifyApps", "{}"));
            Iterator<String> k = seen.keys();
            while (k.hasNext()) {
                String pkg = k.next();
                out.put(seen.optString(pkg, pkg) + " " + pkg, pkg);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    static boolean off(Context c, String pkg) {
        try {
            return new JSONObject(Prefs.of(c).getString("notifyOff", "{}")).optBoolean(pkg, false);
        } catch (Exception e) {
            return false;
        }
    }

    static void setOff(Context c, String pkg, boolean isOff) {
        try {
            SharedPreferences sp = Prefs.of(c);
            JSONObject off = new JSONObject(sp.getString("notifyOff", "{}"));
            if (isOff) off.put(pkg, true);
            else off.remove(pkg);
            sp.edit().putString("notifyOff", off.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    static boolean enabled(Context c) {
        return Prefs.of(c).getBoolean("phoneNotify", true);
    }

    static final class PhoneDraw {
        private PhoneDraw() {
        }

        private static final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private static final RectF rr = new RectF();
        private static final Paint letter = Ui.paint(24f, 500, 100, 0xffffffff, Paint.Align.CENTER);
        static final int[] TINTS = {0xff9c62de, 0xffd97757, 0xff3f8f5a, 0xff3b6fd1, 0xffc2453d, 0xff2f8f9d, 0xff8a6d3b};

        static void face(Canvas c, PhoneNote n, float x, float y, float sz) {
            boolean person = n.avatar != null || n.message();
            if (!person && n.icon != null) {
                roundBitmap(c, n.icon, x, y, sz, sz, sz * 0.23f);
                return;
            }
            if (n.avatar != null) {
                circleBitmap(c, n.avatar, x + sz / 2f, y + sz / 2f, sz / 2f);
            } else {
                String nm = n.who.isEmpty() ? n.title : n.who;
                fill.setColor(TINTS[(n.conv.hashCode() & 0x7fffffff) % TINTS.length]);
                c.drawCircle(x + sz / 2f, y + sz / 2f, sz / 2f, fill);
                String l = nm.isEmpty() ? "?" : nm.substring(0, Math.min(nm.length(), Character.charCount(nm.codePointAt(0)))).toUpperCase();
                letter.setTextSize(sz * 0.42f);
                c.drawText(l, x + sz / 2f, y + sz / 2f + sz * 0.15f, letter);
            }
            if (n.icon != null) {
                float bs = sz * 0.38f, bx = x + sz - bs + sz * 0.06f, by = y + sz - bs + sz * 0.06f;
                fill.setColor(0xff0c0d0e);
                rr.set(bx - 2.5f, by - 2.5f, bx + bs + 2.5f, by + bs + 2.5f);
                c.drawRoundRect(rr, bs * 0.3f, bs * 0.3f, fill);
                roundBitmap(c, n.icon, bx, by, bs, bs, bs * 0.24f);
            }
        }

        static void circleBitmap(Canvas c, Bitmap b, float cx, float cy, float rad) {
            BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            float k = 2f * rad / Math.min(b.getWidth(), b.getHeight());
            m.setScale(k, k);
            m.postTranslate(cx - b.getWidth() * k / 2f, cy - b.getHeight() * k / 2f);
            sh.setLocalMatrix(m);
            img.setShader(sh);
            c.drawCircle(cx, cy, rad, img);
            img.setShader(null);
        }

        static void roundBitmap(Canvas c, Bitmap b, float x, float y, float w, float h, float rad) {
            BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setRectToRect(new RectF(0, 0, b.getWidth(), b.getHeight()), new RectF(x, y, x + w, y + h), Matrix.ScaleToFit.FILL);
            sh.setLocalMatrix(m);
            img.setShader(sh);
            rr.set(x, y, x + w, y + h);
            c.drawRoundRect(rr, rad, rad, img);
            img.setShader(null);
        }

        static void picture(Canvas c, Bitmap b, float x, float y, float w, float h, float rad) {
            BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            float k = Math.max(w / b.getWidth(), h / b.getHeight());
            m.setScale(k, k);
            m.postTranslate(x + (w - b.getWidth() * k) / 2f, y + (h - b.getHeight() * k) / 2f);
            sh.setLocalMatrix(m);
            img.setShader(sh);
            rr.set(x, y, x + w, y + h);
            c.drawRoundRect(rr, rad, rad, img);
            img.setShader(null);
        }
    }
}
