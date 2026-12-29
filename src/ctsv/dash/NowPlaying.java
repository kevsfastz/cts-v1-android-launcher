package ctsv.dash;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** The song in the bottom bar, from whichever app is playing. Also sends the wheel's next and previous to that app. */
final class NowPlaying extends View implements Spots.Has {
    interface Host {
        float statusLeft();

        void open(Intent launch);
    }

    static final float X = 430f, Y = 517f, W = 340f, H = 83f;

    private static final float COVER_X = 438f, COVER_Y = 534f, COVER = 46f, ROUND = 5f, TEXT_X = 494f, TITLE_TOP = 535f,
            ARTIST_TOP = 557f, ICON = 24f, ICON_Y = 545f, PAUSE_X = 622f, NEXT_X = 678f, RIGHT = 702f;

    private final class Watch extends MediaController.Callback {
        final MediaController c;
        MediaMetadata meta;
        PlaybackState state;

        Watch(MediaController c) {
            this.c = c;
            meta = c.getMetadata();
            state = c.getPlaybackState();
        }

        @Override
        public void onPlaybackStateChanged(PlaybackState s) {
            state = s;
            choose();
        }

        @Override
        public void onMetadataChanged(MediaMetadata m) {
            meta = m;
            choose();
        }

        @Override
        public void onSessionDestroyed() {
            reread();
        }
    }

    private final Host host;
    private final MediaSessionManager msm;
    private final ComponentName listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Watch> watches = new ArrayList<Watch>();
    private boolean listening, shown, playing, quiet;
    private Watch cur;

    Runnable onChange;
    private Bitmap artBig;
    private String app = "";
    private MediaMetadata drawnMeta;
    private String title = "", artist = "", titleFit = "", artistFit = "";
    private float fitFor = -1f;
    private Bitmap art;
    private int pressed = -1;

    private final Paint tp = Ui.paint(16.5f, 300, 104, 0xfff2f3f4, Paint.Align.LEFT),
            ap = Ui.paint(13f, 320, 100, 0xff9aa6b4, Paint.Align.LEFT), line = Ui.stroke(1.5f, 0xfff2f3f4),
            artPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), blank = new Paint(Paint.ANTI_ALIAS_FLAG),
            note = Ui.stroke(1.4f, 0xffb9c0c8);
    private final RectF cover = new RectF();
    private final Matrix m = new Matrix();
    private final Path tri = new Path();

    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = new MediaSessionManager.OnActiveSessionsChangedListener() {
        @Override
        public void onActiveSessionsChanged(List<MediaController> list) {
            watch(list);
        }
    };

    NowPlaying(Context c, Host host) {
        super(c);
        this.host = host;
        msm = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
        listener = new ComponentName(c, NowPlayingService.class);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        note.setStrokeCap(Paint.Cap.ROUND);
        note.setStrokeJoin(Paint.Join.ROUND);
        blank.setColor(0x14ffffff);
        setAlpha(0f);
        setVisibility(INVISIBLE);
    }

    void start() {
        if (listening || msm == null) return;
        try {
            msm.addOnActiveSessionsChangedListener(sessions, listener, main);
            listening = true;
            watch(msm.getActiveSessions(listener));
        } catch (SecurityException e) {
            Journal.debug("now playing: Android has not switched our listener on yet (cmd notification allow_listener)");
        } catch (RuntimeException e) {
            Journal.warn("now playing: start", e);
        }
    }

    void stop() {
        if (!listening) return;
        listening = false;
        try {
            msm.removeOnActiveSessionsChangedListener(sessions);
        } catch (RuntimeException ignored) {
        }
        watch(null);
    }

    private void reread() {
        if (!listening) return;
        try {
            watch(msm.getActiveSessions(listener));
        } catch (RuntimeException e) {
            watch(null);
        }
    }

    private void watch(List<MediaController> list) {
        String was = playingApp();
        for (Watch w : watches) {
            try {
                w.c.unregisterCallback(w);
            } catch (RuntimeException ignored) {
            }
        }
        watches.clear();
        if (list != null) {
            for (MediaController c : list) {
                try {
                    Watch w = new Watch(c);
                    c.registerCallback(w, main);
                    watches.add(w);
                    MusicGuard.met(c.getPackageName());
                } catch (RuntimeException e) {
                    Journal.warn("now playing: session " + c.getPackageName(), e);
                }
            }
        }
        if (was != null && list != null && playerOf(was) == MusicStays.GONE) MusicGuard.vanished(was);
        choose();
    }

    private static String text(MediaMetadata md, String... keys) {
        if (md == null) return "";
        for (String k : keys) {
            CharSequence s = md.getText(k);
            if (s != null && s.toString().trim().length() > 0) return s.toString().trim();
        }
        return "";
    }

    private static int state(Watch w) {
        return w.state == null ? PlaybackState.STATE_NONE : w.state.getState();
    }

    private static boolean isPlaying(int s) {
        return s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING || s == PlaybackState.STATE_FAST_FORWARDING
                || s == PlaybackState.STATE_REWINDING || s == PlaybackState.STATE_SKIPPING_TO_NEXT
                || s == PlaybackState.STATE_SKIPPING_TO_PREVIOUS || s == PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM
                || s == PlaybackState.STATE_CONNECTING;
    }

    private void choose() {
        Watch pick = null;
        for (Watch w : watches) {
            if (text(w.meta, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE).length() == 0) continue;
            int s = state(w);
            if (isPlaying(s)) {
                pick = w;
                break;
            }
            if (s == PlaybackState.STATE_PAUSED && pick == null) pick = w;
        }
        // the song that is on the glass already, only another copy of it
        if (pick != null && cur != null && pick.c.getPackageName().equals(cur.c.getPackageName()) && same(pick.meta, drawnMeta)) drawnMeta = pick.meta;
        boolean other = pick != cur || pick != null && pick.meta != drawnMeta, played = playing, there = shown || quiet;
        cur = pick;
        if (pick == null) {
            hide();
            if (onChange != null) onChange.run();
            return;
        }
        boolean was = playing;
        playing = isPlaying(state(pick));
        if (playing != was) Amp.music(playing);
        if (playing != was) Journal.note("audio: music " + (playing ? "on" : "off"));
        if (pick.meta != drawnMeta) {
            drawnMeta = pick.meta;
            title = text(pick.meta, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE);
            artist = text(pick.meta, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST,
                    MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_ALBUM);
            fitFor = -1f;
            Bitmap b = pick.meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (b == null) b = pick.meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (b == null) b = pick.meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            art = b == null ? null : small(b, Math.max(8, Math.round(COVER * Ui.s)));
            artPaint.setShader(art == null ? null : new BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            artBig = b == null ? null : small(b, Math.max(8, Math.round(MapPage.Card.COVER * Ui.s)));
            app = appName(pick.c.getPackageName());
        }
        show();
        // many players tell every second how far they are: nothing of that is on the glass
        if (!other && there && playing == played) return;
        invalidate();
        if (onChange != null) onChange.run();
    }

    /** Players say the same song again and again, and every new look at a player brings another copy of it: its cover is not made smaller anew each time. */
    private static boolean same(MediaMetadata a, MediaMetadata b) {
        if (a == null || b == null) return false;
        for (String k : WORDS) if (!text(a, k).equals(text(b, k))) return false;
        for (String k : COVERS) {
            Bitmap x = a.getBitmap(k), y = b.getBitmap(k);
            if (x != y && (x == null || y == null || !x.sameAs(y))) return false;
        }
        return true;
    }

    private static final String[] WORDS = {MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_ARTIST,
            MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_ALBUM},
            COVERS = {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON};

    private String appName(String pkg) {
        try {
            android.content.pm.PackageManager pm = getContext().getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Exception e) {
            return "";
        }
    }

    /** Android lets the launcher see players at all. */
    boolean sees() {
        return listening;
    }

    /** The app that plays right now, or null. */
    String playingApp() {
        for (Watch w : watches) if (isPlaying(state(w))) return w.c.getPackageName();
        return null;
    }

    /** What is left of this one: MusicStays.PLAYS, SILENT or GONE. */
    int playerOf(String pkg) {
        int best = MusicStays.GONE;
        for (Watch w : watches) if (w.c.getPackageName().equals(pkg)) best = Math.min(best, isPlaying(state(w)) ? MusicStays.PLAYS : MusicStays.SILENT);
        return best;
    }

    void play(String pkg) {
        for (Watch w : watches) if (w.c.getPackageName().equals(pkg)) {
            w.c.getTransportControls().play();
            return;
        }
    }

    boolean has() {
        return cur != null;
    }

    boolean playing() {
        return cur != null && playing;
    }

    String title() {
        return title;
    }

    String artist() {
        return artist;
    }

    String app() {
        return app;
    }

    Bitmap cover() {
        return cur == null ? null : artBig;
    }

    void tap(int what) {
        if (cur != null) act(what, cur.c);
    }

    void setQuiet(boolean q) {
        if (quiet == q) return;
        quiet = q;
        if (q) hide();
        else if (cur != null) show();
    }

    private static Bitmap small(Bitmap b, int side) {
        try {
            int w = b.getWidth(), h = b.getHeight(), sq = Math.min(w, h);
            Bitmap cur = Bitmap.createBitmap(b, (w - sq) / 2, (h - sq) / 2, sq, sq);
            while (cur.getWidth() >= side * 2) {
                Bitmap half = Bitmap.createScaledBitmap(cur, cur.getWidth() / 2, cur.getWidth() / 2, true);
                if (cur != b) cur.recycle();
                cur = half;
            }
            Bitmap out = Bitmap.createScaledBitmap(cur, side, side, true);
            if (cur != out && cur != b) cur.recycle();
            return out;
        } catch (RuntimeException e) {
            Journal.warn("now playing: cover", e);
            return null;
        }
    }

    private void show() {
        if (shown || quiet) return;
        shown = true;
        animate().cancel();
        setVisibility(VISIBLE);
        animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(260));
    }

    private void hide() {
        if (!shown) return;
        shown = false;
        pressed = -1;
        animate().cancel();
        animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(200)).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (!shown) setVisibility(INVISIBLE);
            }
        });
    }

    private float right() {
        return Math.min(RIGHT, host.statusLeft() - 12f);
    }

    private static String fit(String s, Paint p, float width) {
        if (s.length() == 0 || p.measureText(s) <= width) return s;
        int n = p.breakText(s, true, Math.max(0f, width - p.measureText("…")), null);
        return n <= 0 ? "" : s.substring(0, n).trim() + "…";
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (cur == null) return;
        c.scale(Ui.s, Ui.s);
        c.translate(-X, -Y);
        float shift = RIGHT - right(), pauseX = PAUSE_X - shift, nextX = NEXT_X - shift;

        cover.set(COVER_X, COVER_Y, COVER_X + COVER, COVER_Y + COVER);
        int dimmed = pressed == 0 ? 150 : 255;
        if (art != null) {
            m.setScale(1f / Ui.s, 1f / Ui.s);
            m.postTranslate(COVER_X, COVER_Y);
            artPaint.getShader().setLocalMatrix(m);
            artPaint.setAlpha(dimmed);
            c.drawRoundRect(cover, ROUND, ROUND, artPaint);
        } else {
            c.drawRoundRect(cover, ROUND, ROUND, blank);
            float nx = COVER_X + 11f, ny = COVER_Y + 11f;
            c.drawLine(nx + 9f, ny + 17.6f, nx + 9f, ny + 6.2f, note);
            c.drawLine(nx + 9f, ny + 6.2f, nx + 19f, ny + 4f, note);
            c.drawLine(nx + 19f, ny + 4f, nx + 19f, ny + 15.4f, note);
            c.drawCircle(nx + 6.6f, ny + 17.8f, 2.4f, note);
            c.drawCircle(nx + 16.6f, ny + 15.6f, 2.4f, note);
        }
        float room = pauseX - 10f - TEXT_X;
        if (room >= 40f) {
            if (fitFor != room) {
                fitFor = room;
                titleFit = fit(title, tp, room);
                artistFit = fit(artist, ap, room);
            }
            tp.setAlpha(dimmed);
            ap.setAlpha(dimmed);
            boolean two = artistFit.length() > 0;
            c.drawText(titleFit, TEXT_X, Ui.base(tp, two ? TITLE_TOP : TITLE_TOP + 9f, 0f), tp);
            if (two) c.drawText(artistFit, TEXT_X, Ui.base(ap, ARTIST_TOP, 0f), ap);
        }

        line.setAlpha(pressed == 1 ? 150 : 255);
        if (playing) {
            c.drawLine(pauseX + 9f, ICON_Y + 6f, pauseX + 9f, ICON_Y + 18f, line);
            c.drawLine(pauseX + 15f, ICON_Y + 6f, pauseX + 15f, ICON_Y + 18f, line);
        } else {
            tri.rewind();
            tri.moveTo(pauseX + 8f, ICON_Y + 5.5f);
            tri.lineTo(pauseX + 8f, ICON_Y + 18.5f);
            tri.lineTo(pauseX + 19f, ICON_Y + 12f);
            tri.close();
            c.drawPath(tri, line);
        }
        line.setAlpha(pressed == 2 ? 150 : 255);
        c.drawLine(nextX + 17f, ICON_Y + 6f, nextX + 17f, ICON_Y + 18f, line);
        tri.rewind();
        tri.moveTo(nextX + 6f, ICON_Y + 6.5f);
        tri.lineTo(nextX + 6f, ICON_Y + 17.5f);
        tri.lineTo(nextX + 14.5f, ICON_Y + 12f);
        tri.close();
        c.drawPath(tri, line);
    }

    /** 72 for each of the two buttons: they meet in the middle between their signs. The end of the title belongs to the first one. */
    private int zone(float x) {
        float mid = middle();
        if (x < mid - Spots.FINGER) return 0;
        return x < mid ? 1 : 2;
    }

    private float middle() {
        return (PAUSE_X + NEXT_X + ICON) / 2f - RIGHT + right();
    }

    @Override
    public void spots(Spots to) {
        if (!shown || cur == null) return;
        float mid = middle(), shift = RIGHT - right();
        to.add("song", COVER_X - X, COVER_Y - Y, mid - Spots.FINGER - COVER_X, COVER, COVER_X - 6f - X, 0f, mid - Spots.FINGER - COVER_X + 6f, H);
        to.add("play", PAUSE_X - shift - X, ICON_Y - Y, ICON, ICON, mid - Spots.FINGER - X, 0f, Spots.FINGER, H);
        to.add("next", NEXT_X - shift - X, ICON_Y - Y, ICON, ICON, mid - X, 0f, Spots.FINGER, H);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() / Ui.s + X;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:

                if (!shown || cur == null || x < COVER_X - 6f || x > middle() + Spots.FINGER) return false;
                pressed = zone(x);
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                int z = pressed;
                pressed = -1;
                invalidate();
                if (z >= 0 && z == zone(x) && cur != null) act(z, cur.c);
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressed = -1;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    String wheel(int key) {
        if (cur == null) return "nothing is playing";
        String pkg = cur.c.getPackageName();

        for (String own : UNIT_PLAYERS) if (pkg.startsWith(own)) return "left to the unit's own player " + pkg;
        if (key == WHEEL_NEXT) act(2, cur.c);
        else if (key == WHEEL_PREV) act(3, cur.c);
        else return "not ours";
        return (key == WHEEL_NEXT ? "next" : "previous") + " to " + cur.c.getPackageName();
    }

    static final int WHEEL_NEXT = 10, WHEEL_PREV = 11;

    static final String[] UNIT_PLAYERS = {"com.acloud.", "com.xyauto.", "com.xygala.", "com.autochips.", "com.xy."};

    private void act(int z, MediaController c) {
        try {
            if (z == 1) {
                MusicGuard.touched(null);
                if (playing) c.getTransportControls().pause();
                else {
                    MusicGuard.spare(c.getPackageName());
                    c.getTransportControls().play();
                }
            } else if (z == 2) {
                c.getTransportControls().skipToNext();
            } else if (z == 3) {
                c.getTransportControls().skipToPrevious();
            } else {
                PendingIntent pi = c.getSessionActivity();
                if (pi != null) {
                    pi.send();
                } else {
                    Intent i = getContext().getPackageManager().getLaunchIntentForPackage(c.getPackageName());
                    if (i != null) host.open(i);
                }
            }
        } catch (Exception ex) {
            Journal.warn("now playing: tap " + z, ex);
        }
    }
}
