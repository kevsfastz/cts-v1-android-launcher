package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/**
 * The Map page. With a map app named in the settings file it shows inside this page, with the music beside it. Without one
 * the Map button opens Google Maps or Waze.
 */
final class MapPage {
    private MapPage() {
    }

    static final String PKG = Config.MAP_PACKAGE, CLS = Config.MAP_ACTIVITY;

    static final String CMD = Config.MAP_COMMAND, EVENT = Config.MAP_EVENT;

    static final String WARM = Config.MAP_WARM;

    /** A map app that can show itself in the page was named in the settings file. Without one the button opens Maps or Waze. */
    static boolean inside() {
        return PKG.length() > 0;
    }

    static final int REQ = 41;

    static final int RESULT_BACK = android.app.Activity.RESULT_FIRST_USER + 1, RESULT_ASKED = android.app.Activity.RESULT_FIRST_USER + 2;

    static final float X = 12f, Y = 12f, W = 612f, W_FULL = 1000f, H = 492f, ROUND = 12f;

    static final float BANNER = 78f;

    static final class Frame extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x21ffffff),
                tp = Ui.paint(15f, 300, 100, 0xff9aa6b4, Paint.Align.CENTER);
        private final RectF r = new RectF();
        private boolean full;
        private String note = "";

        Frame(Context c) {
            super(c);
            fill.setColor(0xff1d2c4d);
        }

        void setFull(boolean f) {
            if (full == f) return;
            full = f;
            invalidate();
        }

        void setNote(String s) {
            note = s;
            invalidate();
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            r.set(0.5f, 0.5f, (full ? W_FULL : W) - 0.5f, H - 0.5f);
            c.drawRoundRect(r, ROUND, ROUND, fill);
            c.drawRoundRect(r, ROUND, ROUND, edge);
            if (note.length() > 0) c.drawText(note, r.centerX(), r.centerY() + 5f, tp);
        }
    }

    static final class Card extends View {
        interface Host {
            void openMusic();
        }

        static final float X = 637f, Y = 12f, W = 375f, H = 492f, COVER = 168f;
        private static final float CX = W / 2f, COVER_TOP = 64f, TITLE_BASE = 268f, ARTIST_BASE = 294f, BTN_Y = 376f, STEP = 96f,
                RING = 31f;
        private final NowPlaying np;
        private final Host host;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x1cffffff),
                label = Ui.paint(11.5f, 400, 100, 0xff9aa6b4, Paint.Align.LEFT), tp = Ui.paint(21f, 300, 104, 0xfff2f3f4, Paint.Align.CENTER),
                ap = Ui.paint(14.5f, 320, 100, 0xff9aa6b4, Paint.Align.CENTER), line = Ui.stroke(1.6f, 0xfff2f3f4),
                ring = Ui.stroke(1.5f, 0xbfffffff), artPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG),
                blank = new Paint(Paint.ANTI_ALIAS_FLAG), note = Ui.stroke(2.2f, 0xff6c7888);
        private final RectF r = new RectF(), cover = new RectF();
        private final Matrix m = new Matrix();
        private final Path tri = new Path();
        private Bitmap shaderOf;
        private int pressed = -1;

        Card(Context c, NowPlaying np, Host host) {
            super(c);
            this.np = np;
            this.host = host;
            fill.setColor(0x0cffffff);
            blank.setColor(0x14ffffff);
            label.setLetterSpacing(0.14f);
            for (Paint p : new Paint[]{line, note}) {
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
            }
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        private static String fit(String s, Paint p, float width) {
            if (s.length() == 0 || p.measureText(s) <= width) return s;
            int n = p.breakText(s, true, Math.max(0f, width - p.measureText("…")), null);
            return n <= 0 ? "" : s.substring(0, n).trim() + "…";
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            r.set(0.5f, 0.5f, W - 0.5f, H - 0.5f);
            c.drawRoundRect(r, ROUND, ROUND, fill);
            c.drawRoundRect(r, ROUND, ROUND, edge);
            boolean has = np.has();
            String app = has ? np.app().toUpperCase(java.util.Locale.US) : "";
            c.drawText(app.length() > 0 ? "NOW PLAYING  ·  " + fit(app, label, 190f) : "NOW PLAYING", 22f, 34f, label);

            cover.set(CX - COVER / 2f, COVER_TOP, CX + COVER / 2f, COVER_TOP + COVER);
            Bitmap art = np.cover();
            if (art != null) {
                if (shaderOf != art) {
                    shaderOf = art;
                    artPaint.setShader(new BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
                }
                m.setScale(COVER / art.getWidth(), COVER / art.getHeight());
                m.postTranslate(cover.left, cover.top);
                artPaint.getShader().setLocalMatrix(m);
                artPaint.setAlpha(pressed == 0 ? 150 : 255);
                c.drawRoundRect(cover, 10f, 10f, artPaint);
            } else {
                c.drawRoundRect(cover, 10f, 10f, blank);
                float k = 2.6f, nx = CX - 12f * k, ny = COVER_TOP + COVER / 2f - 11.5f * k;
                c.drawLine(nx + 9f * k, ny + 17.6f * k, nx + 9f * k, ny + 6.2f * k, note);
                c.drawLine(nx + 9f * k, ny + 6.2f * k, nx + 19f * k, ny + 4f * k, note);
                c.drawLine(nx + 19f * k, ny + 4f * k, nx + 19f * k, ny + 15.4f * k, note);
                c.drawCircle(nx + 6.6f * k, ny + 17.8f * k, 2.4f * k, note);
                c.drawCircle(nx + 16.6f * k, ny + 15.6f * k, 2.4f * k, note);
            }
            tp.setAlpha(has ? (pressed == 0 ? 150 : 255) : 150);
            c.drawText(has ? fit(np.title(), tp, W - 44f) : "Nothing playing", CX, TITLE_BASE, tp);
            if (has) c.drawText(fit(np.artist(), ap, W - 44f), CX, ARTIST_BASE, ap);

            int rest = has ? 255 : 90;
            line.setAlpha(pressed == 3 ? 130 : rest);
            float px = CX - STEP;
            c.drawLine(px - 9f, BTN_Y - 9f, px - 9f, BTN_Y + 9f, line);
            tri.rewind();
            tri.moveTo(px + 9f, BTN_Y - 8.5f);
            tri.lineTo(px + 9f, BTN_Y + 8.5f);
            tri.lineTo(px - 4f, BTN_Y);
            tri.close();
            c.drawPath(tri, line);
            ring.setAlpha(pressed == 1 ? 100 : has ? 191 : 70);
            line.setAlpha(pressed == 1 ? 130 : rest);
            c.drawCircle(CX, BTN_Y, RING, ring);
            if (np.playing()) {
                c.drawLine(CX - 5f, BTN_Y - 10f, CX - 5f, BTN_Y + 10f, line);
                c.drawLine(CX + 5f, BTN_Y - 10f, CX + 5f, BTN_Y + 10f, line);
            } else {
                tri.rewind();
                tri.moveTo(CX - 6f, BTN_Y - 10.5f);
                tri.lineTo(CX - 6f, BTN_Y + 10.5f);
                tri.lineTo(CX + 11f, BTN_Y);
                tri.close();
                c.drawPath(tri, line);
            }
            line.setAlpha(pressed == 2 ? 130 : rest);
            float nx2 = CX + STEP;
            c.drawLine(nx2 + 9f, BTN_Y - 9f, nx2 + 9f, BTN_Y + 9f, line);
            tri.rewind();
            tri.moveTo(nx2 - 9f, BTN_Y - 8.5f);
            tri.lineTo(nx2 - 9f, BTN_Y + 8.5f);
            tri.lineTo(nx2 + 4f, BTN_Y);
            tri.close();
            c.drawPath(tri, line);
        }

        private int zone(float x, float y) {
            if (Math.abs(y - BTN_Y) > 44f) return 0;
            if (Math.abs(x - CX) <= 46f) return 1;
            if (Math.abs(x - (CX + STEP)) <= 46f) return 2;
            if (Math.abs(x - (CX - STEP)) <= 46f) return 3;
            return 0;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX() / Ui.s, y = e.getY() / Ui.s;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = zone(x, y);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    int z = pressed;
                    pressed = -1;
                    invalidate();
                    if (z >= 0 && z == zone(x, y)) {
                        if (np.has()) np.tap(z);
                        else host.openMusic();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    pressed = -1;
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }
    }
}
