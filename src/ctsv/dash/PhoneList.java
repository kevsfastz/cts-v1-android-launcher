package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The Phone page: today's messages. Tap one to open it, swipe it away to clear it on the phone too. */
final class PhoneList extends View implements Spots.Has {
    interface Tap {
        void open(PhoneNote n);

        void clear(PhoneNote n);
    }

    static final float ROW = 76f, GAP = 12f;
    Tap tap;
    private final Paint card = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x1effffff), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint who = NotifyCard.tp(22f, 500, 100, 0xfff2f3f4), whoRead = NotifyCard.tp(22f, 400, 100, 0xffc4c7cb),
            text = NotifyCard.tp(19f, 300, 100, 0xffc4c7cb), textRead = NotifyCard.tp(19f, 300, 100, 0xff9da0a4), meta = NotifyCard.tp(18f, 300, 100, 0xffa0a5ac),
            empty = NotifyCard.tp(20f, 300, 100, 0xff9da0a4);
    private final RectF r = new RectF();
    private float scroll;
    private static final SimpleDateFormat HM = new SimpleDateFormat("h:mm", Locale.US);

    PhoneList(Context c) {
        super(c);
        card.setColor(0x0fffffff);
        dot.setColor(0xff1a73e8);
        meta.setTextAlign(Paint.Align.RIGHT);
    }

    private float maxScroll() {
        float h = getHeight() / Ui.s;
        return Math.max(0f, PhoneNotes.list.size() * (ROW + GAP) - GAP - h);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.scale(Ui.s, Ui.s);
        float w = getWidth() / Ui.s, h = getHeight() / Ui.s;
        if (PhoneNotes.list.isEmpty()) {
            c.drawText(PhoneLink.connected() ? "No phone notifications today" : "No phone notifications today. Phone: " + PhoneLink.status, 0f, 30f, empty);
            return;
        }
        scroll = Math.max(0f, Math.min(scroll, maxScroll()));
        c.save();
        c.clipRect(0f, 0f, w, h);
        float y = -scroll;
        boolean hide = PhoneNotes.hiddenNow();
        for (int i = 0; i < PhoneNotes.list.size(); i++, y += ROW + GAP) {
            if (y + ROW < 0f || y > h) continue;
            PhoneNote n = PhoneNotes.list.get(i);
            float sx = i == swipeRow ? swipeDx : 0f;
            c.save();
            c.translate(sx, 0f);
            r.set(0.5f, y + 0.5f, w - 0.5f, y + ROW - 0.5f);
            card.setColor(i == pressRow ? 0x24ffffff : 0x0fffffff);
            c.drawRoundRect(r, 8f, 8f, card);
            c.drawRoundRect(r, 8f, 8f, edge);
            NotifyCard.PhoneDraw.face(c, n, 16f, y + 12f, 52f);
            String m = n.app + "  \u00b7  " + HM.format(new Date(n.when > 0 ? n.when : n.at));
            float mw = meta.measureText(m);
            c.drawText(NotifyCard.drawable(m, meta), w - 20f, y + 30f, meta);
            String t = !n.title.isEmpty() ? n.title : hide ? n.app : n.text;
            c.drawText(TextUtils.ellipsize(NotifyCard.drawable(t, who), n.unread ? who : whoRead, w - 86f - mw - 40f, TextUtils.TruncateAt.END).toString(),
                    86f, y + 31f, n.unread ? who : whoRead);
            String b = hide ? "Hidden while the car is moving" : n.title.isEmpty() ? "" : n.text.replace('\n', ' ');
            c.drawText(TextUtils.ellipsize(NotifyCard.drawable(b, text), n.unread ? text : textRead, w - 86f - 60f, TextUtils.TruncateAt.END).toString(),
                    86f, y + 59f, n.unread ? text : textRead);
            if (n.unread) c.drawCircle(w - 26f, y + 53f, 5f, dot);
            c.restore();
        }
        c.restore();
    }

    private float x0, y0, s0;
    private int pressRow = -1, swipeRow = -1;

    private PhoneNote pressNote, swipeNote;
    private float swipeDx;
    private int mode;

    @Override
    public void spots(Spots to) {
        for (int i = 0; i < PhoneNotes.list.size(); i++) {
            float y = i * (ROW + GAP) - scroll;
            if (y >= 0f && y + ROW <= getHeight() / Ui.s) to.add("message " + i, 0f, y, getWidth() / Ui.s, ROW);
        }
    }

    private int rowAt(float y) {
        float yy = y + scroll;
        int i = (int) (yy / (ROW + GAP));
        if (i < 0 || i >= PhoneNotes.list.size() || yy - i * (ROW + GAP) > ROW) return -1;
        return i;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() / Ui.s, y = e.getY() / Ui.s;
        float slop = ViewConfiguration.get(getContext()).getScaledTouchSlop() / Ui.s;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x0 = x;
                y0 = y;
                s0 = scroll;
                mode = 0;
                pressRow = rowAt(y);
                pressNote = pressRow >= 0 ? PhoneNotes.list.get(pressRow) : null;
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = x - x0, dy = y - y0;
                if (mode == 0 && Math.hypot(dx, dy) > slop) {
                    mode = Math.abs(dx) > Math.abs(dy) && pressRow >= 0 ? 2 : 1;
                    if (mode == 2) {
                        swipeRow = pressRow;
                        swipeNote = pressNote;
                    }
                    pressRow = -1;
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (mode == 1) scroll = Math.max(0f, Math.min(maxScroll(), s0 - dy));
                if (mode == 2) swipeDx = dx;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (mode == 0 && pressNote != null && PhoneNotes.list.contains(pressNote) && tap != null) tap.open(pressNote);
                if (mode == 2 && swipeNote != null && PhoneNotes.list.contains(swipeNote) && Math.abs(swipeDx) > 140f && tap != null)
                    tap.clear(swipeNote);
                pressNote = swipeNote = null;
                pressRow = swipeRow = -1;
                swipeDx = 0f;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                pressRow = swipeRow = -1;
                swipeDx = 0f;
                invalidate();
                return true;
            default:
                return true;
        }
    }
}
