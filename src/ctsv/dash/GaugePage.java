package ctsv.dash;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;

/**
 * My gauges: the pages, going from one to the next, and everything that opens from there. Only the page on the glass is fed, and only
 * for it the car is asked.
 */
final class GaugePage {
    final LauncherActivity a;
    final LauncherActivity.Page page;
    private final GaugeGround ground;
    private final Area area;
    private final FrameLayout sheets;
    /** what stands over every page: the title, the names and the button */
    private final FrameLayout bar;
    private final GaugeStrip strip;
    private final TextView title;
    private final Widgets.Pill edit;
    /** why there is nothing to see */
    private final TextView why;
    private final GaugeWhy reason = new GaugeWhy();
    final GaugeFeed feed = new GaugeFeed();
    private GaugePages pages;
    private GaugeValues values = GaugeValues.soon(Tech2.year());
    private int year = -1;
    private boolean reading;

    /** the pages that have been on the glass; a page that is changed is made again */
    private final HashMap<String, GaugeContent> made = new HashMap<String, GaugeContent>();
    private GaugeContent now;
    private String at;
    private final ArrayList<GaugeSheet> open = new ArrayList<GaugeSheet>();
    private boolean asks, wasDemo;
    private long dotsAt;

    GaugePage(LauncherActivity a) {
        this.a = a;
        SharedPreferences sp = Prefs.of(a);
        TrackSet.load(sp);
        WarmUp.load(sp);
        page = a.page("My gauges");
        from = a.perf;
        ground = new GaugeGround(a, a.back, GaugeFace.MAIN);
        ground.setVisibility(View.INVISIBLE);
        page.v.addView(ground, Ui.full());
        area = new Area(a);
        page.v.addView(area, Ui.full());
        bar = new Quiet(a);
        page.v.addView(bar, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, Math.round(Ui.oy + 76f * Ui.s)));
        title = GaugeParts.text(bar, "My gauges", 24f, 250, 118, 0xfff2f3f4, 40f, 48.3f, 180f);
        strip = new GaugeStrip(a, new Widgets.Tap() {
            @Override
            public void on(int i) {
                to(pages.pages().get(i).id(), true);
            }
        });
        bar.addView(strip, Ui.at(GaugeStrip.X, 0f, GaugeStrip.W, GaugeStrip.H));
        edit = GaugeParts.pill(a, bar, "Edit", 18f, 868f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                edit();
            }
        });
        // it stands over the page or under it, so it has a layer of its own
        why = GaugeParts.text(page.v, "", 18f, 300, 106, GaugeParts.LINE, 112f, 81f, 800f);
        why.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        sheets = new Quiet(a);
        sheets.setVisibility(View.INVISIBLE);
        page.v.addView(sheets, Ui.full());
        feed.fast = new GaugeFeed.Fast() {
            @Override
            public void came(GaugeValue v, double x, long at) {
                if (!v.id.equals(GaugeValue.RPM) || !open.isEmpty() || now == null || Double.isNaN(x) && !now.fast()) return;
                if (!still()) now.rpm(x, at);
                else if (other == null) now.heard(x, at);
            }
        };
        a.back.onChange = new Runnable() {
            @Override
            public void run() {
                for (GaugeContent c : made.values()) c.ground();
                ground.invalidate();
            }
        };
        load();
    }

    // ---------- the pages and the values ----------

    /** The pages as they are in the settings, with the ones this version brings. */
    void load() {
        year = Tech2.year();
        if (!values.read()) values = GaugeValues.soon(year);
        pages = new GaugePages(Prefs.of(a).getString(GaugePages.KEY, ""));
        pages.readyMade(GaugeFace.ready(year));
        // a file from somewhere can hide all of them: Main is always there
        if (pages.pages().isEmpty()) pages.back(GaugeFace.ready(GaugeFace.MAIN.key, year));
        if (at == null || find(at) == null) at = pages.pages().isEmpty() ? null : pages.pages().get(0).id();
        forget();
    }

    GaugePages pages() {
        return pages;
    }

    GaugeValues values() {
        return values;
    }

    /** One of those that show, or null. */
    GaugePages.Page find(String id) {
        for (GaugePages.Page p : pages.pages()) if (p.id().equals(id)) return p;
        return null;
    }

    boolean onTrack() {
        return GaugeFace.TRACK_SET.equals(GaugeFace.set(here()));
    }

    /** The page the gauges are at. */
    GaugePages.Page here() {
        GaugePages.Page p = find(at);
        return p != null ? p : pages.pages().get(0);
    }

    /** Something about the pages was changed: it is written down, and they are made anew. */
    void save() {
        SharedPreferences sp = Prefs.of(a);
        AllSettings.into(sp.edit(), pages.changes(sp.getAll())).apply();
        forget();
    }

    /** All of them are made anew when they are needed. */
    void forget() {
        endSlide(false);
        for (GaugeContent c : made.values()) area.removeView(c);
        made.clear();
        now = null;
        // with something open over them they are made when that is closed
        if (page.v.getVisibility() == View.VISIBLE && open.isEmpty()) show(still(), false);
    }

    /** The gauges are at this page when everything is closed. */
    void stay(String id) {
        at = id;
    }

    /** What was in the places a page has no more, until Edit is left. */
    private final java.util.IdentityHashMap<GaugePages.Page, List<GaugePages.Place>> spare = new java.util.IdentityHashMap<GaugePages.Page, List<GaugePages.Place>>();

    /** A page the owner made gets so many places. The first ones stay; the others are there again when he changes his mind. */
    void places(GaugePages.Page p, int n) {
        List<GaugePages.Place> rest = spare.get(p);
        if (rest == null) spare.put(p, rest = new ArrayList<GaugePages.Place>());
        while (p.places.size() > n) rest.add(0, p.places.remove(p.places.size() - 1));
        while (p.places.size() < n) p.places.add(rest.isEmpty() ? new GaugePages.Place("") : rest.remove(0));
        // six of the same size is how 2.2.0 had it; from here on the first one is the large one
        p.set("");
        if (p.look().isEmpty()) p.look(GaugeFace.MAIN.key);
        p.touch();
        save();
    }

    /** The launcher's own pages the way they came, in front, and GM's numbers everywhere. What the owner has made himself stays. */
    void allBack() {
        SharedPreferences sp = Prefs.of(a);
        List<GaugePages.Page> ready = GaugeFace.ready(Tech2.year());
        for (int i = 0; i < ready.size(); i++) {
            pages.back(ready.get(i));
            pages.move(pages.find(ready.get(i).id()), i);
        }
        Limits.clear(sp);
        TrackSet.back(sp);
        WarmUp.back(sp);
    }

    GaugeValue wide(Wideband.Gauge w, boolean ac) {
        return values.wide(w, ac);
    }

    /** Whoever shows values of the Book needs it: it is read when it is not there yet, or is the one of another year. */
    void book() {
        // the page looks once a second: one that is being read is not begun again for that, a slow radio would never come to its end
        if (!reading && (!values.read() || Tech2.year() != of)) read();
    }

    /** the year of the Book in values */
    private int of = -1;
    /** the setup was changed while it was read; another year is seen at the end */
    private boolean again;

    /** The Book has about 900 values and takes a moment: it is read beside the screen, and not before My gauges or the Tech 2 is opened. */
    void read() {
        if (reading) {
            again = true;
            return;
        }
        reading = true;
        again = false;
        // the same Book the Tech 2 pages have
        final int y = Tech2.year();
        final Object[] wide = WidebandSet.gauge(Prefs.of(a));
        new Thread(new Runnable() {
            @Override
            public void run() {
                long t = SystemClock.elapsedRealtime();
                final Book b = Book.of(y);
                b.wideband((Wideband.Gauge) wide[0], (Boolean) wide[1]);
                final GaugeValues v = new GaugeValues(b);
                // its list for the search is made with the first word: here, and not under his first letter
                v.search("a");
                Journal.debug("gauges: the book of " + y + " in " + (SystemClock.elapsedRealtime() - t) + " ms");
                a.h.post(new Runnable() {
                    @Override
                    public void run() {
                        reading = false;
                        if (again || y != Tech2.year()) {
                            read();
                            return;
                        }
                        // the launcher has not said yet where its files are: once more in a second
                        if (b.values().isEmpty()) return;
                        // the made-up lines fit the values there were before
                        if (Car.demoNow()) GaugePast.forget();
                        values = v;
                        of = y;
                        if (y != year) load();
                        else forget();
                        if (!open.isEmpty()) top().book();
                        lookAgain();
                    }
                });
            }
        }, "gauges").start();
    }

    // ---------- on the glass ----------

    /** Another page of the launcher opens this one. id: null = the first page of the row, "track" = Track. */
    void open(String id) {
        closeAll();
        if (a.cur != page) from = a.cur == a.home ? a.home : a.perf;
        // whoever has deleted Track and taps on its icon wants it back
        if (GaugeFace.TRACK_SET.equals(id) && !there(id)) {
            pages.from(GaugeFace.ready(id, Tech2.year()));
            save();
        }
        List<GaugePages.Page> l = pages.pages();
        String want = l.isEmpty() ? null : l.get(0).id();
        for (GaugePages.Page p : l) if (id != null && (p.id().equals(id) || find(id) == null && GaugeFace.set(p).equals(id))) {
            want = p.id();
            break;
        }
        at = want;
        if (a.cur == page) show(true, false);
        else a.go(page);
    }

    /** One of the pages is of this kind. */
    private boolean there(String set) {
        for (GaugePages.Page p : pages.pages()) if (GaugeFace.set(p).equals(set)) return true;
        return false;
    }

    /** where Back goes: the page it was opened from */
    LauncherActivity.Page from;

    void shown() {
        a.h.removeCallbacks(gone);
        if (Tech2.year() != year) load();
        book();
        arrange();
        show(true, false);
        look();
        // the launcher's background stays until this page covers it
        a.back.setVisibility(View.VISIBLE);
        if (now == null || now.busy()) arrange();
        else change(new View[0], new View[]{area, bar, why}, null);
    }

    /** The launcher goes to another page. */
    void left() {
        endSlide(false);
        endTry();
        settled();
        boolean sheet = !open.isEmpty();
        while (!open.isEmpty()) drop();
        // what was on the glass fades away as it is
        if (!sheet) arrange();
        feed.stop();
        asks = false;
        if (now != null) {
            now.hold(true);
            now.hidden();
        }
        a.back.setVisibility(View.VISIBLE);
        a.h.removeCallbacks(ahead);
        // the old page is still fading away
        a.h.postDelayed(gone, 1000);
    }

    /** Nobody looks at it: the pictures of the pages take no memory. */
    private final Runnable gone = new Runnable() {
        @Override
        public void run() {
            if (a.cur != page) bare();
        }
    };

    private boolean bare = true;

    private void bare() {
        bare = true;
        near(false);
        GaugeGround.only(a, new ArrayList<GaugeFace>());
    }

    /** The radio is short of memory. What is not seen now is made again when it is. */
    void trim() {
        if (a.cur != page || !a.resumed) {
            bare();
            return;
        }
        a.h.removeCallbacks(ahead);
        for (GaugeContent c : made.values()) if (c != now && c != other) c.keep(false);
        ArrayList<GaugeFace> only = new ArrayList<GaugeFace>();
        only.add(GaugeFace.of(here().look()));
        if (other != null) only.add(GaugeFace.of(other.p.look()));
        GaugeGround.only(a, only);
    }

    /** Track shows a reading beyond its red limit now: nothing may cover that. */
    boolean trouble() {
        return a.cur == page && open.isEmpty() && now != null && now.trouble();
    }

    /** The gauges of one page, made when they are needed first. */
    private GaugeContent content(GaugePages.Page p) {
        GaugeContent c = made.get(p.id());
        if (c != null) return c;
        String set = GaugeFace.set(p);
        c = set.equals(GaugeFace.TRACK_SET) ? new TrackPage(a, this, p) : set.equals(GaugeFace.WARM_SET) ? new WarmPage(a, this, p) : new GaugePlaces(a, this, p);
        made.put(p.id(), c);
        c.setVisibility(View.INVISIBLE);
        area.addView(c, Ui.full());
        return c;
    }

    /** The page the row is at is on the glass, without anything moving there. */
    private void show(boolean grow, boolean slides) {
        List<GaugePages.Page> l = pages.pages();
        if (l.isEmpty()) return;
        endSlide(false);
        GaugePages.Page p = here();
        at = p.id();
        GaugeContent c = content(p);
        if (now != c) {
            if (now != null) {
                now.hidden();
                now.setVisibility(View.INVISIBLE);
            }
            now = c;
            asks = false;
        }
        c.setVisibility(View.VISIBLE);
        c.hold(false);
        // for the log, should it end here. Not the name: that may be the owner's own words
        LastRun.page(page.name + (GaugeFace.set(p).isEmpty() ? "" : ", " + GaugeFace.set(p)));
        look(p);
        made(c.values());
        strip.set(l, l.indexOf(p), GaugeFace.of(p.look()).accent(), slides);
        c.shown(grow);
        long t = SystemClock.elapsedRealtime();
        c.feed(feed, feed.now(values.find(GaugeValue.RPM), t), t);
        why(t);
        near(true);
        a.h.removeCallbacks(ahead);
        a.h.postDelayed(ahead, 700);
    }

    /** A page that is neither on the glass nor beside it, or any while something else is open, needs no picture of what never moves on it. */
    private void near(boolean row) {
        List<GaugePages.Page> l = pages.pages();
        int i = now == null ? -1 : l.indexOf(now.p), n = l.size();
        for (GaugeContent c : made.values()) if (c != now && c != other) {
            int k = l.indexOf(c.p);
            if (!row || Room.little || i < 0 || k < 0 || k != (i + 1) % n && k != (i + n - 1) % n) c.keep(false);
        }
        if (now != null && !row) now.keep(false);
    }

    /** The pages beside this one are made while nothing moves, one after the other, so a swipe does not have to wait for them. */
    private final Runnable ahead = new Runnable() {
        @Override
        public void run() {
            if (a.cur != page || !open.isEmpty() || still() || Room.little) return;
            List<GaugePages.Page> l = pages.pages();
            int i = l.indexOf(here());
            for (int k : new int[]{1, l.size() - 1}) {
                GaugePages.Page p = l.get((i + k) % l.size());
                GaugeContent c = made.get(p.id());
                if (c == null) content(p);
                else if (c == now || c.still().getLayerType() == View.LAYER_TYPE_HARDWARE) continue;
                else c.ready();
                a.h.postDelayed(this, 150);
                return;
            }
        }
    };

    // ---------- from one page to the next ----------

    /** the page that comes in while this one goes, from which side (1 = from the right), and how far they have gone */
    private GaugeContent other;
    private int side;
    private float way;
    private ValueAnimator slide;

    /** Nothing on a page is drawn anew now: it is moved, or it is coming up. */
    private boolean still() {
        return other != null || SystemClock.uptimeMillis() < upUntil;
    }

    /** To this page: it slides in from the side it is on. With the shift light on, or with a warning, it is there at once. */
    void to(String id, boolean slides) {
        if (id.equals(at) && other == null) return;
        endSlide(true);
        List<GaugePages.Page> l = pages.pages();
        int from = l.indexOf(here()), to = l.indexOf(find(id));
        if (to < 0 || to == from) return;
        if (!slides || !begin(l.get(to), to > from ? 1 : -1)) {
            at = id;
            show(false, true);
            look();
            return;
        }
        run(true);
    }

    /** Both pages stay as they are and are only moved. No picture of a whole page is made for that: it would cost a moment just when the finger begins. False: one of them may not. */
    private boolean begin(GaugePages.Page p, int from) {
        settled();
        if (!open.isEmpty() || now == null || now.busy() || page.v.getWidth() == 0) return false;
        GaugeContent c = content(p);
        if (c == now) return false;
        other = c;
        side = from;
        way = 0f;
        long t = SystemClock.elapsedRealtime();
        double rpm = feed.now(values.find(GaugeValue.RPM), t);
        made(c.values());
        c.feed(feed, rpm, t);
        if (c.busy()) {
            // a warning would be on it: that one comes straight
            other = null;
            return false;
        }
        // it is made once, for the way and for when it stands
        c.keep(true);
        now.hold(true);
        c.hold(true);
        move(0f);
        c.setVisibility(View.VISIBLE);
        lookAgain();
        return true;
    }

    /** px: how far to the side, on the screen; to the left is less than 0. */
    private void move(float px) {
        float w = page.v.getWidth();
        way = px;
        now.setTranslationX(px);
        other.setTranslationX(px + side * w);
        strip.between(pages.pages().indexOf(other.p), Math.min(1f, Math.abs(px) / w));
    }

    /** The rest of the way by itself: over, or back. */
    private void run(final boolean over) {
        final float from = way, to = over ? -side * page.v.getWidth() : 0f;
        slide = ValueAnimator.ofFloat(0f, 1f);
        // the last bit does not need as long as the whole way
        slide.setDuration(Ui.d(Math.max(90, Math.round(220 * Math.min(1f, 0.35f + 0.65f * Math.abs(to - from) / page.v.getWidth())))));
        slide.setInterpolator(a.dec);
        slide.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                if (other != null) move(from + (to - from) * va.getAnimatedFraction());
            }
        });
        slide.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator x) {
                if (slide != x) return;
                slide = null;
                settle(over);
            }
        });
        slide.start();
    }

    /** Whatever is still moving stands at once. over: it goes where it was going. */
    private void endSlide(boolean over) {
        if (other == null) return;
        ValueAnimator s = slide;
        slide = null;
        if (s != null) s.cancel();
        settle(over && s != null);
    }

    private void settle(boolean over) {
        GaugeContent c = other, was = now;
        other = null;
        was.setTranslationX(0f);
        c.setTranslationX(0f);
        GaugeContent stays = over ? c : was, goes = over ? was : c;
        goes.setVisibility(View.INVISIBLE);
        goes.hold(false);
        if (over) {
            goes.hidden();
            now = c;
            at = c.p.id();
            c.shown(false);
            look(c.p);
        }
        near(true);
        stays.hold(false);
        List<GaugePages.Page> l = pages.pages();
        strip.set(l, l.indexOf(now.p), GaugeFace.of(now.p.look()).accent(), true);
        lookAgain();
        feedNow();
        a.h.removeCallbacks(ahead);
        a.h.postDelayed(ahead, 300);
    }

    /** Whether the car is asked now: only while somebody can see it. */
    void look() {
        source();
        boolean on = a.resumed && a.cur == page && (a.dark == null || !a.dark.up());
        if (on == asks && Car.demoNow() == wasDemo) return;
        asks = on;
        wasDemo = Car.demoNow();
        if (on && bare) {
            // the launcher was behind something else, and the radio wanted its memory
            bare = false;
            if (now != null) {
                now.keep(open.isEmpty());
                look(here());
            }
        }
        if (!on) {
            feed.stop();
            return;
        }
        Collection<GaugeValue> l = open.isEmpty() ? now == null ? new ArrayList<GaugeValue>() : now.values() : top().values();
        ArrayList<GaugeValue> all = new ArrayList<GaugeValue>(l);
        // while one page goes and the next one comes both are asked for, so the new one has its numbers when it stands
        if (other != null && open.isEmpty()) all.addAll(other.values());
        shows = all;
        feed.show(all, open.isEmpty() && now != null && now.fast());
    }

    private float whyAt;
    private List<GaugeValue> shows = new ArrayList<GaugeValue>();

    /** One line over the gauges when there is nothing to show, and why. Track has a place of its own for it. */
    private void why(long t) {
        if (now == null || !open.isEmpty() && trying == null) return;
        boolean empty = !now.p.places.isEmpty() && GaugeFace.what(now.p).equals("Empty");
        String s = empty ? "Nothing here yet. Tap Edit to add a gauge." : reason.look(shows, t);
        if (now.why(s)) s = null;
        if (s == null) s = "";
        float y = empty ? 300f : now.whyAt();
        if (s.contentEquals(why.getText()) && whyAt == y) return;
        whyAt = y;
        why.setText(s);
        why.setLayoutParams(Ui.at(112f, whyAt - 1.135f * 18f, 800f, 1.6f * 18f));
    }

    /** With demo data the graphs have something to show. */
    private void made(Collection<GaugeValue> l) {
        if (Car.demoNow()) for (GaugeValue v : l) if (v != null && GaugePast.of(v.id).empty()) GaugeDemo.past(v, SystemClock.elapsedRealtime());
    }

    /** Something else has to be asked now. */
    void lookAgain() {
        asks = false;
        look();
    }

    /** Another page is on the glass: what the car says by itself goes into the last minutes and into the lowest and highest all the same. */
    void keep() {
        source();
        // the Tech 2 pages have the same Book: once it has been read it goes along with the year
        if (values.read()) book();
        if (Car.demoNow()) return;
        long t = SystemClock.elapsedRealtime();
        GaugePast.engine(Car.rpm, CarLink.engineOff(), t);
        alone(t);
    }

    /** Made-up readings and real ones have nothing to do with each other: the graphs begin again. */
    private void source() {
        if (Car.demoNow() == pretends) return;
        pretends = !pretends;
        GaugePast.forget();
    }

    private boolean pretends;

    /** What the car says by itself is heard whatever page is on the glass: lowest and highest are those of the whole drive. */
    private void alone(long t) {
        if (Car.demoNow()) return;
        List<GaugeValue> l = values.alone();
        for (int i = 0; i < l.size(); i++) GaugePast.of(l.get(i).id).heard(GaugeFeed.car(l.get(i).id), t);
    }

    /** Ten times a second while the page is on the glass. */
    void feed() {
        look();
        feedNow();
    }

    private void feedNow() {
        long t = SystemClock.elapsedRealtime();
        double rpm = feed.now(values.find(GaugeValue.RPM), t);
        GaugePast.engine(rpm, CarLink.engineOff(), t);
        // a finger holds the page aside, and now it has to say something
        if (other != null && slide == null && now.alarm(feed, rpm, t)) endSlide(false);
        // it is only coming up, and already has something to say
        if (still() && other == null && open.isEmpty() && now != null && now.alarm(feed, rpm, t)) {
            settled();
            return;
        }
        if (still()) return;
        if (trying != null) trying.feed(feed, rpm, t);
        else if (!open.isEmpty()) top().feed(feed, rpm, t);
        else if (now != null) now.feed(feed, rpm, t);
        if (t - dotsAt < 1000 && dotsAt != 0) return;
        dotsAt = t;
        book();
        feed.unsaid();
        alone(t);
        why(t);
        List<GaugePages.Page> l = pages.pages();
        for (int i = 0; i < l.size(); i++) strip.red(i, red(l.get(i), rpm, t));
    }

    /** A value on this page is over its limit, as far as it is known without asking. */
    private boolean red(GaugePages.Page p, double rpm, long t) {
        if (now != null && now.p == p) return now.level() == 2;
        for (GaugePages.Place x : p.places) {
            GaugeValue v = values.find(x.value());
            if (v != null && GaugeFeed.alone(v) && GaugeScale.level(v, x.limits(), feed.now(v, t), rpm) == 2) return true;
        }
        return false;
    }

    // ---------- what opens from here ----------

    private GaugeSheet top() {
        return open.get(open.size() - 1);
    }

    /** a page comes up in this time, in ms */
    static final int UP = 380;
    /** until then what has just been opened is moved, and stays as it is */
    private long upUntil;

    /** What is on the glass: the uppermost of what is open, or the gauges. */
    private void arrange() {
        boolean none = open.isEmpty();
        // every page has its background in its own picture: the launcher's need not be drawn under it
        if (a.cur == page) a.back.setVisibility(View.INVISIBLE);
        sheets.setVisibility(none ? View.INVISIBLE : View.VISIBLE);
        ground.setVisibility(none ? View.INVISIBLE : View.VISIBLE);
        for (View v : new View[]{area, bar, why}) {
            v.animate().cancel();
            plain(v);
            v.setVisibility(none ? View.VISIBLE : View.INVISIBLE);
        }
        for (int i = 0; i < sheets.getChildCount(); i++) {
            View v = sheets.getChildAt(i);
            v.animate().cancel();
            plain(v);
            v.setVisibility(!none && v == top() ? View.VISIBLE : View.INVISIBLE);
        }
        for (int i = sheets.getChildCount() - 1; i >= 0; i--) if (!open.contains(sheets.getChildAt(i))) sheets.removeViewAt(i);
    }

    private static void plain(View v) {
        v.setAlpha(1f);
        v.setTranslationY(0f);
        v.setScaleX(1f);
        v.setScaleY(1f);
    }

    /** The launcher's usual way from one page to another: the old one fades and grows a little, the new one comes up from below. */
    private void change(View[] old, View[] fresh, final Runnable then) {
        for (final View v : old) {
            v.setVisibility(View.VISIBLE);
            v.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setStartDelay(0).setDuration(Ui.d(200)).withLayer();
        }
        for (int i = 0; i < fresh.length; i++) {
            View v = fresh[i];
            v.setAlpha(0f);
            v.setTranslationY(14f * Ui.s);
            v.animate().alpha(1f).translationY(0f).setStartDelay(Ui.d(60)).setDuration(Ui.d(UP - 60)).setInterpolator(a.dec).withLayer();
        }
        upUntil = SystemClock.uptimeMillis() + Ui.d(UP + 20);
        a.h.removeCallbacks(up);
        up = new Runnable() {
            @Override
            public void run() {
                upUntil = 0;
                arrange();
                if (then != null) then.run();
                feedNow();
            }
        };
        a.h.postDelayed(up, Ui.d(UP + 20));
    }

    private Runnable up;

    /** Whatever is still coming up stands at once. */
    private void settled() {
        if (upUntil == 0 || up == null) return;
        a.h.removeCallbacks(up);
        up.run();
    }

    void openSheet(GaugeSheet s) {
        endSlide(true);
        settled();
        final boolean first = open.isEmpty();
        View[] old = first ? new View[]{area, bar, why} : new View[]{top()};
        // a warning or the shift light does not fade away
        boolean straight = first && now != null && now.busy() || a.cur != page;
        if (first && now != null) now.hold(true);
        open.add(s);
        sheets.addView(s, Ui.full());
        LastRun.page(page.name + ", " + s.getClass().getSimpleName());
        s.shown();
        made(s.values());
        upUntil = 0;
        long t = SystemClock.elapsedRealtime();
        s.feed(feed, feed.now(values.find(GaugeValue.RPM), t), t);
        lookAgain();
        Runnable then = new Runnable() {
            @Override
            public void run() {
                if (!first || now == null) return;
                now.hold(false);
                if (open.isEmpty()) return;
                now.hidden();
                near(false);
            }
        };
        arrange();
        if (straight) then.run();
        else change(old, new View[]{s}, then);
    }

    /** The uppermost one is not open any more; it may still be seen for a moment. */
    private GaugeSheet drop() {
        GaugeSheet x = open.remove(open.size() - 1);
        x.left();
        return x;
    }

    /** This one goes, and everything that was opened from it. */
    void closeSheet(GaugeSheet s) {
        if (!open.contains(s)) return;
        settled();
        GaugeSheet seen = top();
        while (open.contains(s)) drop();
        // the one that is seen stays in the picture until it has faded
        if (open.isEmpty()) show(false, false);
        else top().shown();
        lookAgain();
        long t = SystemClock.elapsedRealtime();
        if (!open.isEmpty()) top().feed(feed, feed.now(values.find(GaugeValue.RPM), t), t);
        boolean none = open.isEmpty();
        sheets.setVisibility(View.VISIBLE);
        for (int i = 0; i < sheets.getChildCount(); i++) if (sheets.getChildAt(i) != seen) sheets.getChildAt(i).setVisibility(!none && sheets.getChildAt(i) == top() ? View.VISIBLE : View.INVISIBLE);
        if (none) for (View v : new View[]{area, bar, why}) v.setVisibility(View.VISIBLE);
        if (a.cur != page || none && now != null && now.busy()) arrange();
        else change(new View[]{seen}, none ? new View[]{area, bar, why} : new View[]{top()}, null);
    }

    void closeAll() {
        endTry();
        endSlide(true);
        settled();
        if (!open.isEmpty()) closeSheet(open.get(0));
    }

    /** Back closes what is open first. */
    boolean back() {
        if (trying != null) {
            endTry();
            return true;
        }
        if (open.isEmpty()) return false;
        if (!top().back()) closeSheet(top());
        return true;
    }

    /** The background of this page's look; null = the one of the theme. */
    void look(GaugePages.Page p) {
        ground.set(p == null ? GaugeFace.MAIN : GaugeFace.of(p.look()));
        if (a.cur != page) return;
        // the pictures of the pages beside it are read already, so a swipe finds them; not where memory is short
        List<GaugePages.Page> l = pages.pages();
        int i = l.indexOf(here());
        ArrayList<GaugeFace> near = new ArrayList<GaugeFace>();
        if (p != null) near.add(GaugeFace.of(p.look()));
        if (i >= 0) for (int k : Room.little ? new int[]{0} : new int[]{0, 1, l.size() - 1}) near.add(GaugeFace.of(l.get((i + k) % l.size()).look()));
        GaugeGround.only(a, near);
    }

    private void edit() {
        if (instead != null) {
            instead.run();
            return;
        }
        // the page he sees coming, not the one that goes
        endSlide(true);
        GaugePages.Page p = here();
        spare.clear();
        openSheet(editor(p));
    }

    private GaugeSheet editor(GaugePages.Page p) {
        String set = GaugeFace.set(p);
        return set.equals(GaugeFace.TRACK_SET) ? new TrackSheet(this, p.id()) : set.equals(GaugeFace.WARM_SET) ? new WarmSheet(this, p.id()) : new EditSheet(this, p);
    }

    /** From the list of pages back to Edit, and that is Edit of the page he has just made or changed there, not of the one he came from. */
    void toEdit(PagesSheet s) {
        settled();
        int i = open.indexOf(s) - 1;
        if (i >= 0 && !open.get(i).edits(here().id())) {
            GaugeSheet old = open.get(i), e = editor(here());
            open.set(i, e);
            sheets.addView(e, sheets.indexOfChild(old), Ui.full());
            e.setVisibility(View.INVISIBLE);
            old.left();
        }
        closeSheet(s);
    }

    /** Something is open over the pages, Edit most of the time. */
    boolean covered() {
        return !open.isEmpty();
    }

    /** The traction tag stands in the place of the title, or it does not. */
    void tag(boolean there) {
        title.setVisibility(there ? View.INVISIBLE : View.VISIBLE);
    }

    private Runnable instead;

    /** The button in the corner does something else for a while; null = "Edit" again. */
    void button(GaugeContent who, String word, Runnable tap) {
        if (who != now && who != trying) return;
        instead = word == null ? null : tap;
        edit.set(word == null ? "Edit" : word, false);
    }

    /** The card of a warning lies over everything: the row on top steps back too. */
    void dim(GaugeContent who, boolean on) {
        if (who != now && who != trying) return;
        bar.setAlpha(on ? 0.28f : 1f);
        why.setAlpha(on ? 0f : 1f);
    }

    /** Everything that lies over the page being edited is closed. */
    void toEdit() {
        for (int i = 1; i < open.size(); i++) if (open.get(i - 1) instanceof EditSheet) {
            closeSheet(open.get(i));
            return;
        }
        closeAll();
    }

    /** The same one made anew. */
    void reopen(GaugeSheet old, GaugeSheet s) {
        int i = open.indexOf(old);
        if (i < 0) return;
        settled();
        old.left();
        open.set(i, s);
        sheets.addView(s, Ui.full());
        s.shown();
        lookAgain();
        // nothing but its words changes: no page that fades and comes
        arrange();
        feedNow();
    }

    /** A value was picked for a place: next is how it looks. */
    void picked(PickSheet s, String id, int place) {
        closeSheet(s);
        if (!open.isEmpty() && top() instanceof EditSheet) openSheet(new StyleSheet(this, id, place));
    }

    void big(GaugePlaces c, int place) {
        int n = c.p.places.size();
        GaugeValue[] v = new GaugeValue[n];
        Limits.Range[] own = new Limits.Range[n];
        for (int i = 0; i < n; i++) {
            v[i] = i < c.spots.length ? c.value(i) : null;
            own[i] = c.p.places.get(i).limits();
        }
        if (v[place] != null) openSheet(new BigSheet(this, c.p.name(), v, own, place));
    }

    void big(GaugePages.Page p, GaugeValue[] v, int place) {
        if (v[place] != null) openSheet(new BigSheet(this, p.name(), v, new Limits.Range[v.length], place));
    }

    /** The shift light once on the real page, then back to where it was tried from. */
    void tryIt(final GaugeSheet from) {
        settled();
        made.remove(at);
        for (int i = area.getChildCount() - 1; i >= 0; i--) if (area.getChildAt(i) instanceof TrackPage) area.removeViewAt(i);
        final TrackPage t = new TrackPage(a, this, here());
        area.addView(t, Ui.full());
        sheets.setVisibility(View.INVISIBLE);
        for (View v : new View[]{area, bar, why}) v.setVisibility(View.VISIBLE);
        edit.setVisibility(View.INVISIBLE);
        if (now != null) now.setVisibility(View.INVISIBLE);
        strip.set(pages.pages(), pages.pages().indexOf(here()), GaugeFace.TRACK.accent(), false);
        trying = t;
        t.shown(false);
        t.play(new Runnable() {
            @Override
            public void run() {
                endTry();
            }
        });
    }

    private TrackPage trying;

    private void endTry() {
        if (trying == null) return;
        TrackPage t = trying;
        t.hidden();
        trying = null;
        area.removeView(t);
        if (open.isEmpty()) return;
        edit.setVisibility(View.VISIBLE);
        arrange();
    }

    // ---------- typing ----------

    /** A field without a look of its own: that is drawn behind it. */
    android.widget.EditText field(FrameLayout to, float x, float y, float w, float h, float size, int wght, int wdth, int longest, final Runnable done) {
        android.widget.EditText e = new android.widget.EditText(a);
        e.setSingleLine(true);
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * Ui.s);
        e.setTextColor(Ui.WHITE);
        e.setBackgroundColor(Color.TRANSPARENT);
        e.setPadding(0, 0, 0, 0);
        e.setIncludeFontPadding(false);
        e.setGravity(android.view.Gravity.CENTER_VERTICAL);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(longest)});
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setTypeface(Ui.face(wght, wdth));
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        e.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int action, android.view.KeyEvent ev) {
                done.run();
                return true;
            }
        });
        to.addView(e, Ui.at(x, y, w, h));
        return e;
    }

    void showKeys(final android.widget.EditText e) {
        e.requestFocus();
        a.h.postDelayed(new Runnable() {
            int tries;

            @Override
            public void run() {
                android.view.inputmethod.InputMethodManager m = (android.view.inputmethod.InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (m == null || !e.isAttachedToWindow()) return;
                e.requestFocus();
                if (!m.showSoftInput(e, 0) && ++tries < 8) a.h.postDelayed(this, 250);
            }
        }, 150);
    }

    void hideKeys(View v) {
        android.view.inputmethod.InputMethodManager m = (android.view.inputmethod.InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (m != null) m.hideSoftInputFromWindow(page.v.getWindowToken(), 0);
        v.requestFocus();
        a.immersive();
    }

    // ---------- touches ----------

    /** The second tap of a double tap must not land on what is only coming up: "Done" stands where "Edit" was. */
    private class Quiet extends FrameLayout {
        private boolean dead;

        Quiet(Context c) {
            super(c);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent e) {
            // while the light is tried nothing on the page can be touched: Back ends it
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) dead = trying != null || SystemClock.uptimeMillis() < upUntil;
            return dead || super.dispatchTouchEvent(e);
        }
    }

    /** To the side: the next page comes along with the finger. A tap: what is under it. */
    private final class Area extends Quiet {
        private float x, y;
        private long at;
        /** it goes to the side, and the pages with it */
        private boolean side, drags;
        /** on this side the next page may not come along: 1 or -1, 0 = nobody has asked yet */
        private int not;

        Area(Context c) {
            super(c);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) down(e);
            else sideways(e);
            return side;
        }

        private void down(MotionEvent e) {
            // a finger on a page that still moves: it stands where it was going
            if (slide != null) endSlide(true);
            x = e.getX();
            y = e.getY();
            at = e.getEventTime();
            side = drags = false;
            not = 0;
        }

        private void sideways(MotionEvent e) {
            if (!side && Math.abs(e.getX() - x) > 24f * Ui.s && Math.abs(e.getX() - x) > 1.3f * Math.abs(e.getY() - y)) side = true;
        }

        private void drag(float dx) {
            List<GaugePages.Page> l = pages.pages();
            if (l.size() < 2 || dx == 0f) return;
            int from = dx < 0f ? 1 : -1;
            if (other != null && from != GaugePage.this.side) endSlide(false);
            if (other == null && not != from) {
                drags = begin(l.get((l.indexOf(here()) + from + l.size()) % l.size()), from);
                not = drags ? 0 : from;
            }
            // the first 24 are not made up for, or it would jump
            if (other != null) move(dx - 24f * Ui.s * Math.signum(dx));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float px = (e.getX() - Ui.ox) / Ui.s, py = (e.getY() - Ui.oy) / Ui.s, dx = e.getX() - x;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    down(e);
                    return py >= 76f && py < 517f;
                case MotionEvent.ACTION_MOVE:
                    sideways(e);
                    if (side && Math.abs(dx) > 24f * Ui.s) drag(dx);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (other != null) GaugePage.this.run(false);
                    return true;
                case MotionEvent.ACTION_UP:
                    // far enough, or short and quick
                    boolean far = Math.abs(dx) >= 80f * Ui.s || side && Math.abs(dx) > 40f * Ui.s && e.getEventTime() - at < 180;
                    if (other != null) GaugePage.this.run(far);
                    else if (side && far && !drags) straight(dx < 0f ? 1 : -1);
                    else if (!side && Math.abs(dx) < 20f * Ui.s && Math.abs(e.getY() - y) < 20f * Ui.s && now != null) now.tap(px, py);
                    return true;
                default:
                    return true;
            }
        }
    }

    /** The next page, there at once: with the shift light on nothing is moved. After the last one comes the first. */
    private void straight(int by) {
        List<GaugePages.Page> l = pages.pages();
        if (l.size() > 1) to(l.get((l.indexOf(here()) + by + l.size()) % l.size()).id(), false);
    }
}
