package ctsv.dash;

import android.app.DatePickerDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.DatePicker;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The service log on the screen: the car's oil life and what is due, one thing with what was done, "Done today", how often it is due,
 * and the history. What counts and what is kept is up to ServiceLog.
 */
final class ServicePage {
    private final LauncherActivity a;
    private final LauncherActivity.Page main, item, done, change, history;
    private final List<LauncherActivity.Page> all = new ArrayList<LauncherActivity.Page>();

    ServicePage(LauncherActivity a) {
        this.a = a;
        main = page("Service");
        item = page("Service item");
        done = page("Service entry");
        change = page("Service interval");
        history = page("Service history");
        buildMain();
        buildItem();
        buildDone();
        buildChange();
        buildHistory();
        ServiceLog.onChange = new Runnable() {
            @Override
            public void run() {
                if (has(ServicePage.this.a.cur)) fill(ServicePage.this.a.cur);
            }
        };
    }

    private LauncherActivity.Page page(String name) {
        LauncherActivity.Page p = a.page(name);
        all.add(p);
        return p;
    }

    boolean has(LauncherActivity.Page p) {
        return all.contains(p);
    }

    void open() {
        said = "";
        list.top();
        a.go(main);
    }

    /** One step back, from the title's sign and from the radio's own back button. */
    void back() {
        LauncherActivity.Page p = a.cur;
        if (p == main) a.go(a.vehicle);
        else if (p == item || p == history) a.go(main);
        else if (p == done) a.go(entryFrom);
        else a.go(now == null ? main : item);
    }

    private Parts.Head head(LauncherActivity.Page p, String title) {
        Parts.Head h = new Parts.Head(a, title, new Runnable() {
            @Override
            public void run() {
                back();
            }
        });
        p.v.addView(h, Ui.at(0f, 0f, 1024f, 96f));
        p.pieces.add(h);
        return h;
    }

    private void add(LauncherActivity.Page p, View v, float x, float y, float w, float h) {
        p.v.addView(v, Ui.at(x, y, w, h));
        p.pieces.add(v);
    }

    private void add(LauncherActivity.Page p, Sure v, float x, float y, float w, float h) {
        p.v.addView(v, v.at(x, y, w, h));
        p.pieces.add(v);
    }

    private Widgets.Pill pill(LauncherActivity.Page p, String text, float x, float y, float w, float h, float size, Runnable r) {
        Widgets.Pill v = a.pillIn(p.v, p.pieces, text, x, y, w, h, r);
        v.big(size);
        return v;
    }

    void shown(LauncherActivity.Page p) {
        fill(p);
    }

    void left(LauncherActivity.Page p) {
        if (p == main) reset.over();
        if (p == change) delete.over();
        if (p == done) drop.over();
        for (Parts.Field f : new Parts.Field[]{note, part, cost, miles, name}) if (f.isFocused()) f.done();
    }

    private void fill(LauncherActivity.Page p) {
        if (p == main) {
            rowsMile = Math.round(Miles.last());
            rowsDay = Today.day();
            rows = new ArrayList<Row>();
            for (ServiceLog.Item i : ServiceLog.sorted()) rows.add(new Row(i));
            mainHead.line(ServiceLog.empty() ? "Tap what you have done. The car fills in the date and the miles." : "");
            mainHead.say(reset.isAsking() ? "Tap again to reset the oil life." : said, 724f);
            list.invalidate();
            top.invalidate();
        } else if (p == item) fillItem();
        else if (p == history) {
            entries = ServiceLog.entries();
            words = new String[entries.size()][];
            past.invalidate();
        }
    }

    /** Once a second while one of the pages is in front. */
    void feed() {
        if (a.cur == main && told.over(said)) {
            said = "";
            fill(main);
        }
        if (a.cur == main && Math.round(Car.oilLife) != oil) top.invalidate();
        if (a.cur == main && (Math.round(Miles.last()) != rowsMile || !Today.day().equals(rowsDay))) fill(main);
        if (a.cur != done || entry != null || !day.isEmpty() && hadMiles) return;
        // it was opened before the radio knew the date, or the car had said its miles
        if (day.isEmpty() && Today.known()) {
            day = Today.day();
            fromCar = true;
            doneBack.invalidate();
        }
        if (!hadMiles && Miles.last() >= 0 && miles.said().isEmpty() && !miles.isFocused()) {
            hadMiles = fromCar = true;
            miles.number(Math.round(Units.dist((float) Miles.last())));
            doneBack.invalidate();
        }
    }

    // ---------- what is due ----------

    private Parts.Head mainHead;
    private View top;
    private Sure reset;
    private Parts.Roll list;
    private List<Row> rows = new ArrayList<Row>();
    /** worked out for these */
    private long rowsMile;
    private String rowsDay = "";
    private String said = "";
    private final Said.Watch told = new Said.Watch();
    private int oil = -1;

    /** One thing as it stands there: worked out once, and not for every picture while the list moves. */
    private static final class Row {
        final ServiceLog.Item item;
        final int status;
        final String when, left;

        Row(ServiceLog.Item i) {
            item = i;
            status = ServiceLog.status(i);
            left = ServiceLog.left(i);
            ServiceLog.Entry e = ServiceLog.last(i.id);
            when = e == null ? "No entry yet" : at(e, "MMM yyyy", "Done, date not known");
        }
    }

    /** Parts.Sure, and whoever asks knows whether it waits. */
    private static final class Sure extends FrameLayout {
        private boolean asking;
        private final Parts.Sure in;

        Sure(LauncherActivity a, String text, float size, final Parts.Sure.Host host) {
            super(a);
            in = new Parts.Sure(a, text, size, new Parts.Sure.Host() {
                @Override
                public void asks(boolean on) {
                    asking = on;
                    host.asks(on);
                }

                @Override
                public void sure() {
                    host.sure();
                }
            });
            addView(in, Ui.full());
        }

        /** Drawn there; what takes the finger is as high as it needs. */
        FrameLayout.LayoutParams at(float x, float y, float w, float h) {
            return in.at(x, y, w, h);
        }

        boolean isAsking() {
            return asking;
        }

        void over() {
            in.over();
        }
    }

    static final String NO_MILES = "No miles yet";

    private void buildMain() {
        top = new View(a) {
            private final Paint label = Parts.label(Paint.Align.LEFT), big = Ui.paint(64f, 250, 118, Ui.WHITE, Paint.Align.LEFT), hint = Ui.paint(18f, 300, 100, 0xff9da0a4, Paint.Align.LEFT),
                    odometer = Ui.paint(25f, 300, 106, 0xffd5d7da, Paint.Align.LEFT), none = Ui.paint(20f, 300, 100, 0xff9da0a4, Paint.Align.LEFT), fill = new Paint();

            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                boolean known = !Float.isNaN(Car.oilLife);
                oil = Math.round(Car.oilLife);
                Parts.label(c, "OIL LIFE, FROM THE CAR", 40f, 116f, label);
                String n = known ? String.valueOf(oil) : "--";
                c.drawText(n, 38f, 178f, big);
                if (known) Parts.label(c, "%", 38f + big.measureText(n) + 10f, 178f, label);
                // beside the title, left of the tag of the traction mode. What every entry gets: it stands here also while there is none yet
                double mi = Miles.last();
                boolean heard = !Double.isNaN(mi);
                c.drawText(heard ? miles(mi) : NO_MILES, 178f, 48f, heard ? odometer : none);
                fill.setColor(0xff1a1e24);
                c.drawRect(190f, 150f, 790f, 162f, fill);
                if (known) {
                    float to = 190f + 600f * Ui.clamp(Car.oilLife / 100f, 0f, 1f);
                    fill.setColor(0xffffffff);
                    c.drawRect(190f, 150f, to, 162f, fill);
                    c.drawRect(to - 1.5f, 145f, to + 1.5f, 167f, fill);
                }
                c.drawText("Changed your oil? Tap Reset.", 190f, 187f, hint);
                fill.setColor(0x24ffffff);
                c.drawRect(40f, 200f, 984f, 201f, fill);
            }
        };
        add(main, top, 0f, 0f, 1024f, 208f);
        mainHead = head(main, "Service");
        pill(main, "History", 740f, 21f, 116f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                past.top();
                histHead.say("", 788f);
                a.go(history);
            }
        });
        pill(main, "Add", 868f, 21f, 116f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                openChange(null);
            }
        });
        reset = new Sure(a, "Reset", 20f, new Parts.Sure.Host() {
            @Override
            public void asks(boolean on) {
                if (on) said = "";
                fill(main);
            }

            @Override
            public void sure() {
                resetOil();
            }
        });
        add(main, reset, 828f, 128f, 156f, 56f);
        list = new Parts.Roll(a, Spots.FINGER) {
            private final Paint name = Ui.paint(24f, 300, 106, 0xffdfe1e4, Paint.Align.LEFT), when = Ui.paint(20f, 300, 100, 0xff9da0a4, Paint.Align.LEFT), left = Ui.paint(24f, 300, 106, Ui.WHITE, Paint.Align.RIGHT),
                    leftOn = Ui.paint(24f, 400, 106, 0, Paint.Align.RIGHT), fill = new Paint(Paint.ANTI_ALIAS_FLAG), way = Parts.more();

            @Override
            int count() {
                return rows.size();
            }

            @Override
            void row(Canvas c, int i, boolean pressed) {
                Row r = rows.get(i);
                int s = r.status, color = s == ServiceLog.DUE ? Car.HOT_RED : Car.HOT_AMBER;
                if (pressed) {
                    fill.setColor(0x0fffffff);
                    c.drawRect(40f, 0f, 984f, row - 1f, fill);
                }
                if (s > ServiceLog.FINE) {
                    fill.setColor(color);
                    c.drawCircle(52f, 35f, 6f, fill);
                }
                c.drawText(Parts.fit(r.item.name, name, 316f), 74f, 43f, name);
                c.drawText(r.when, 400f, 42f, when);
                Paint p = s > ServiceLog.FINE ? leftOn : left;
                if (s > ServiceLog.FINE) p.setColor(color);
                c.drawText(r.left, 940f, 43f, p);
                Parts.more(c, 966f, 35f, way);
                fill.setColor(0x1affffff);
                c.drawRect(40f, row - 1f, 984f, row, fill);
            }

            @Override
            void tapped(int i) {
                openItem(rows.get(i).item);
            }
        };
        add(main, list, 0f, 208f, 1024f, 304f);
    }

    /** "Feb 2025 at 76,480 mi": as much of it as is known. */
    private static String at(ServiceLog.Entry e, String form, String none) {
        String day = Today.words(e.day(), form), mi = Double.isNaN(e.miles()) ? "" : form.startsWith("MMMM") ? miles(e.miles()) : ServiceLog.distance(e.miles());
        return day.isEmpty() && mi.isEmpty() ? none : day.isEmpty() ? "At " + mi : mi.isEmpty() ? day : day + " at " + mi;
    }

    private static String miles(double mi) {
        return String.format(Locale.US, "%,d %s", Math.round(Units.dist((float) mi)), Units.metric ? "km" : "miles");
    }

    private void resetOil() {
        if (Car.demoNow()) said = "Demo data is on: nothing goes to the car.";
        else if (Car.moving()) said = Same.PARKED;
        else if (!Sender.oilLifeReset()) said = Sender.why();
        // the log hears of it when it is on the wire
        else said = "Reset requested. It shows in the history once the car confirms it.";
        Journal.note("oil life reset from the service page: " + said);
        fill(main);
    }

    // ---------- one thing ----------

    private ServiceLog.Item now;
    private Parts.Head itemHead;
    private View card;
    private ServiceLog.Entry last, before;

    private void openItem(ServiceLog.Item i) {
        now = i;
        a.go(item);
    }

    private void fillItem() {
        now = ServiceLog.item(now.id);
        if (now == null) {
            a.go(main);
            return;
        }
        List<ServiceLog.Entry> l = ServiceLog.entries(now.id);
        last = l.isEmpty() ? null : l.get(0);
        before = l.size() < 2 ? null : l.get(1);
        itemHead.title(now.name);
        itemHead.line(ServiceLog.every(now.miles, now.months));
        card.invalidate();
    }

    private void buildItem() {
        card = new View(a) {
            private final Paint big = Ui.paint(60f, 250, 118, Ui.WHITE, Paint.Align.LEFT), label = Parts.label(Paint.Align.LEFT), when = Ui.paint(26f, 300, 106, 0xffdfe1e4, Paint.Align.LEFT),
                    more = Ui.paint(20f, 300, 100, 0xff9da0a4, Paint.Align.LEFT), past = Ui.paint(22f, 300, 106, 0xffc9cbce, Paint.Align.LEFT), fill = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(Canvas c) {
                if (now == null) return;
                c.scale(Ui.s, Ui.s);
                int s = ServiceLog.status(now);
                boolean dot = s > ServiceLog.FINE;
                if (dot) {
                    fill.setColor(s == ServiceLog.DUE ? Car.HOT_RED : Car.HOT_AMBER);
                    c.drawCircle(53f, 150f, 11f, fill);
                }
                String t = ServiceLog.left(now);
                c.drawText(!t.isEmpty() ? t : last == null ? "No entry yet" : now.miles + now.months == 0 ? "Never due" : "Not known", dot ? 78f : 38f, 172f, big);
                if (last == null) return;
                Parts.label(c, "LAST DONE", 40f, 232f, label);
                c.drawText(at(last, "MMMM d, yyyy", "Date not known"), 40f, 272f, when);
                c.drawText(Parts.fit(ServiceLog.more(last), more, 944f), 40f, 304f, more);
                if (before == null) return;
                fill.setColor(0x24ffffff);
                c.drawRect(40f, 330f, 984f, 331f, fill);
                Parts.label(c, "BEFORE THAT", 40f, 368f, label);
                c.drawText(at(before, "MMMM d, yyyy", "Date not known"), 40f, 404f, past);
            }
        };
        add(item, card, 0f, 0f, 1024f, 430f);
        // what was entered can be put right
        View lastTap = new View(a), beforeTap = new View(a);
        lastTap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (last != null) openEntry(last, item);
            }
        });
        beforeTap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (before != null) openEntry(before, item);
            }
        });
        item.v.addView(lastTap, Ui.at(40f, 212f, 944f, 112f));
        item.v.addView(beforeTap, Ui.at(40f, 346f, 944f, 74f));
        itemHead = head(item, "");
        pill(item, "How often", 828f, 21f, 156f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                openChange(now);
            }
        });
        Widgets.Pill p = pill(item, "Done", 40f, 436f, 300f, 64f, 22f, new Runnable() {
            @Override
            public void run() {
                openEntry(null, item);
            }
        });
        p.set("Done", true);
        p.heavy(400);
    }

    // ---------- "Done today", and putting an entry right ----------

    private Parts.Head doneHead;
    private Parts.Field note, part, cost, miles;
    private View doneBack;
    private Sure drop;
    /** null = a new one */
    private ServiceLog.Entry entry;
    private LauncherActivity.Page entryFrom;
    /** as the page was opened: what he has not touched since stays what it is */
    private String day = "", dayWas = "", milesWas = "";
    private boolean fromCar, hadMiles;

    private void openEntry(ServiceLog.Entry e, LauncherActivity.Page from) {
        entry = e;
        entryFrom = from;
        day = e == null ? Today.day() : e.day();
        double mi = e == null ? Miles.last() : e.miles();
        hadMiles = !Double.isNaN(mi);
        fromCar = e == null && !(day.isEmpty() && Double.isNaN(mi));
        miles.number(Double.isNaN(mi) ? -1 : Math.round(Units.dist((float) mi)));
        dayWas = day;
        milesWas = miles.said();
        note.setText(e == null ? "" : e.note());
        part.setText(e == null ? "" : e.part());
        cost.setText(e == null ? "" : e.cost());
        doneHead.title(e == null ? now.name + ", done today" : ServiceLog.title(e));
        doneHead.say("", 852f);
        drop.setVisibility(e == null ? View.INVISIBLE : View.VISIBLE);
        doneBack.invalidate();
        a.go(done);
    }

    private void buildDone() {
        // everything under the title moves while the keyboard is up
        final FrameLayout sheet = Parts.sheet(a, done);
        doneBack = new View(a) {
            private final Paint label = Parts.label(Paint.Align.LEFT), large = Ui.paint(34f, 300, 106, Ui.WHITE, Paint.Align.LEFT), text = Ui.paint(21f, 300, 106, 0xffc9d0d8, Paint.Align.LEFT),
                    end = Ui.paint(20f, 300, 100, 0xff9da0a4, Paint.Align.LEFT), tap = Ui.paint(18f, 300, 100, 0xff9da0a4, Paint.Align.RIGHT), fill = new Paint();

            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                Parts.label(c, fromCar ? "FILLED IN BY THE CAR" : "WHEN", 40f, 116f, label);
                c.drawText(day.isEmpty() ? "Date not known" : Today.words(day, "MMMM d, yyyy"), 40f, 164f, large);
                // the number itself is a field that lies here
                c.drawText(Units.metric ? "km" : "miles", 420f + Math.max(30f, large.measureText(miles.getText().toString())) + 12f, 164f, large);
                fill.setColor(0x24ffffff);
                c.drawRect(40f, 190f, 984f, 191f, fill);
                c.drawText("If you like, add:", 40f, 226f, text);
                Parts.label(c, "NOTE", 40f, 262f, label);
                Parts.label(c, "PART NUMBER", 40f, 356f, label);
                Parts.label(c, "COST", 522f, 356f, label);
                c.drawText("You can leave all of this empty.", 40f, 478f, end);
                c.drawText("Tap the date or the miles to change them.", 984f, 116f, tap);
            }
        };
        sheet.addView(doneBack, Ui.at(0f, 0f, 1024f, 600f));
        View date = new View(a);
        date.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDay();
            }
        });
        sheet.addView(date, Ui.at(40f, 114f, 360f, Spots.FINGER));
        miles = new Parts.Field(a, sheet, 180f, "--", 9, true);
        miles.plain();
        miles.setPadding(0, Ui.px(5f), 0, 0);
        miles.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 34f * Ui.s);
        miles.setTypeface(Ui.face(300, 106));
        miles.onChange = new Runnable() {
            @Override
            public void run() {
                doneBack.invalidate();
            }
        };
        sheet.addView(miles, miles.at(420f, 118f, 200f, 64f));
        note = new Parts.Field(a, sheet, 330f, "What was done, by whom", ServiceLog.NOTE, false);
        sheet.addView(note, note.at(40f, 274f, 944f, 56f));
        part = new Parts.Field(a, sheet, 424f, "For next time", ServiceLog.PART, false);
        sheet.addView(part, part.at(40f, 368f, 462f, 56f));
        cost = new Parts.Field(a, sheet, 424f, "$", ServiceLog.COST, false);
        sheet.addView(cost, cost.at(522f, 368f, 462f, 56f));
        doneHead = head(done, "");
        Widgets.Pill save = pill(done, "Save", 868f, 21f, 116f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                save();
            }
        });
        save.set("Save", true);
        save.heavy(500);
        drop = new Sure(a, "Delete", 18f, new Parts.Sure.Host() {
            @Override
            public void asks(boolean on) {
                doneHead.say(on ? "Tap again to delete this entry." : "", 724f);
            }

            @Override
            public void sure() {
                if (ServiceLog.remove(entry)) back();
                else doneHead.say(ServiceLog.wrong(), 724f);
            }
        });
        add(done, drop, 740f, 21f, 116f, 46f);
    }

    private void pickDay() {
        String d = day.isEmpty() ? Today.day() : day;
        if (d.isEmpty()) d = "2026-12-25";
        DatePickerDialog p = new DatePickerDialog(a, android.R.style.Theme_Material_Dialog_Alert, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker v, int y, int m, int dd) {
                day = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, dd);
                doneBack.invalidate();
            }
        }, Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(5, 7)) - 1, Integer.parseInt(d.substring(8, 10)));
        p.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface x) {
                a.immersive();
            }
        });
        p.show();
    }

    private double milesSaid() {
        String s = miles.said();
        return s.isEmpty() ? Double.NaN : Long.parseLong(s) / (Units.metric ? 1.609344 : 1.0);
    }

    private void save() {
        double mi = milesSaid(), was = Miles.last();
        if (entry == null) {
            // the radio or the car has learned it while the page was open; what he has emptied himself stays empty
            if (day.isEmpty()) day = Today.day();
            if (Double.isNaN(mi) && !hadMiles) mi = was;
        }
        // not touched: the car's own, to the tenth
        if (Math.abs(mi - was) < 1) mi = was;
        boolean ok;
        if (entry != null) ok = ServiceLog.change(entry, day.equals(dayWas) ? null : day, miles.said().equals(milesWas) ? null : (Double) milesSaid(), note.said(), part.said(), cost.said());
        else if (day.equals(Today.day()) && (mi == was || Double.isNaN(mi) && Double.isNaN(was))) ok = ServiceLog.today(now, note.said(), part.said(), cost.said()) != null;
        else ok = ServiceLog.done(now, day, mi, note.said(), part.said(), cost.said()) != null;
        if (ok) back();
        else doneHead.say(ServiceLog.wrong(), entry == null ? 852f : 724f);
    }

    // ---------- how often it is due ----------

    private static final int BY_MILES = 0, BY_MONTHS = 1, BOTH = 2, NEVER = 3;
    private Parts.Head changeHead;
    private Parts.Field name;
    private View changeBack, own;
    private Seg due;
    private Sure delete;
    private Widgets.Pill put, normal;
    private final Parts.Round[] step = new Parts.Round[4];
    private int wantMiles, wantMonths;
    private FrameLayout moves;

    /** Null = a new one. */
    private void openChange(ServiceLog.Item i) {
        now = i;
        boolean mine = i == null || i.own;
        wantMiles = i == null ? 10000 : i.miles;
        wantMonths = i == null ? 0 : i.months;
        due.set(wantMiles > 0 ? wantMonths > 0 ? BOTH : BY_MILES : wantMonths > 0 ? BY_MONTHS : NEVER);
        name.setText(i == null ? "" : i.name);
        name.setVisibility(mine ? View.VISIBLE : View.INVISIBLE);
        changeHead.title(i == null ? "New item" : i.name);
        changeHead.line(mine ? "" : "How often it is due");
        // one with a name to write stands a hundred lower
        moves.setTranslationY(mine ? 100f * Ui.s : 0f);
        delete.setVisibility(i != null && i.own ? View.VISIBLE : View.INVISIBLE);
        normal.setVisibility(mine ? View.INVISIBLE : View.VISIBLE);
        fillChange();
        a.go(change);
    }

    private boolean mine() {
        return now == null || now.own;
    }

    private void fillChange() {
        int d = due.value;
        for (int i = 0; i < 4; i++) {
            boolean months = i >= 2, on = d == BOTH || (months ? d == BY_MONTHS : d == BY_MILES);
            // one alone always stands on the right
            step[i].setVisibility(on || (d == NEVER && !months) ? View.VISIBLE : View.INVISIBLE);
            step[i].setAlpha(d == NEVER ? 0.32f : 1f);
            step[i].setEnabled(on);
            if (!months) step[i].setTranslationX(d == BOTH ? -(i == 0 ? 416f : 404f) * Ui.s : 0f);
        }
        boolean named = now != null && !now.own || !name.said().isEmpty();
        put.set(now == null ? "Add" : "Done", named);
        boolean same = now != null && !now.own && !now.changed && wantMiles == now.miles && wantMonths == now.months;
        normal.setAlpha(same ? 0.32f : 1f);
        normal.setEnabled(!same);
        changeBack.invalidate();
    }

    private void picked(int d) {
        int m = now != null && now.gm != null ? now.gm.miles : 0, t = now != null && now.gm != null ? now.gm.months : 0;
        wantMiles = d == BY_MILES || d == BOTH ? wantMiles > 0 ? wantMiles : m > 0 ? m : 10000 : 0;
        wantMonths = d == BY_MONTHS || d == BOTH ? wantMonths > 0 ? wantMonths : t > 0 ? t : 12 : 0;
        fillChange();
    }

    private void step(int i) {
        int way = i % 2 == 0 ? -1 : 1;
        if (i >= 2) wantMonths = Math.max(1, Math.min(ServiceLog.MOST_MONTHS, wantMonths + way));
        else {
            // a thousand of what stands there
            double k = Units.metric ? 1.609344 : 1.0;
            long n = Math.max(1, Math.round(wantMiles * k / 1000.0) + way);
            wantMiles = (int) Math.min(ServiceLog.MOST_MILES, Math.round(n * 1000 / k));
        }
        fillChange();
    }

    private void buildChange() {
        final FrameLayout sheet = Parts.sheet(a, change);
        own = new View(a) {
            private final Paint label = Parts.label(Paint.Align.LEFT);

            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                if (mine()) Parts.label(c, "NAME", 40f, 116f, label);
            }
        };
        sheet.addView(own, Ui.at(0f, 0f, 1024f, 124f));
        name = new Parts.Field(a, sheet, 184f, "What is it?", ServiceLog.NAME, false);
        name.onChange = new Runnable() {
            @Override
            public void run() {
                if (put != null) fillChange();
            }
        };
        sheet.addView(name, name.at(40f, 128f, 944f, 56f));
        moves = new FrameLayout(a);
        sheet.addView(moves, Ui.full());
        changeBack = new View(a) {
            private final Paint word = Ui.paint(24f, 300, 106, 0xffd5d7da, Paint.Align.LEFT), big = Ui.paint(40f, 300, 118, Ui.WHITE, Paint.Align.LEFT), label = Parts.label(Paint.Align.LEFT),
                    end = Ui.paint(20f, 300, 100, 0xff9da0a4, Paint.Align.LEFT), fill = new Paint();

            private void value(Canvas c, String n, String unit, float mid) {
                float w = big.measureText(n) + 8f + label.measureText(unit) - 4f;
                c.drawText(n, mid - w / 2f, 256f, big);
                Parts.label(c, unit, mid - w / 2f + big.measureText(n) + 8f, 256f, label);
            }

            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                c.drawText("Due", 40f, 150f, word);
                fill.setColor(0x1affffff);
                c.drawRect(40f, 180f, 984f, 181f, fill);
                int save = due.value == NEVER ? c.saveLayerAlpha(0f, 200f, 1024f, 290f, 82) : c.save();
                c.drawText("Every", 40f, 246f, word);
                String mi = String.format(Locale.US, "%,d", ServiceLog.interval(wantMiles == 0 ? 10000 : wantMiles)), u = Units.metric ? "KM" : "MI";
                if (due.value == BOTH) {
                    value(c, mi, u, 380f);
                    value(c, String.valueOf(wantMonths), wantMonths == 1 ? "MONTH" : "MONTHS", 790f);
                } else if (due.value == BY_MONTHS) value(c, String.valueOf(wantMonths), wantMonths == 1 ? "MONTH" : "MONTHS", 790f);
                else value(c, mi, u, 790f);
                c.restoreToCount(save);
                c.drawRect(40f, 292f, 984f, 293f, fill);
                if (now == null) c.drawText("It counts from today and from the miles the car has now.", 40f, 340f, end);
                else if (now.own) c.drawText("Delete this item", 40f, 358f, word);
                else {
                    c.drawText("Back to normal", 40f, 358f, word);
                    c.drawText(now.gm == null ? "GM doesn't say how often." : now.gm.words, 40f, 390f, end);
                }
            }
        };
        moves.addView(changeBack, Ui.at(0f, 0f, 1024f, 412f));
        due = Seg.head(a, "By miles", "By months", "Both", "Never");
        due.pick = new Seg.Pick() {
            @Override
            public void on(int i) {
                picked(i);
            }
        };
        moves.addView(due, Ui.at(300f, 104f, 684f, Spots.FINGER));
        for (int i = 0; i < 4; i++) {
            final int k = i;
            step[i] = new Parts.Round(a, i % 2 == 1, new Runnable() {
                @Override
                public void run() {
                    step(k);
                }
            });
            moves.addView(step[i], Ui.at(i % 2 == 0 ? 592f : 916f, 206f, Spots.FINGER, Spots.FINGER));
        }
        normal = new Widgets.Pill(a, "Back to normal");
        normal.big(20f);
        normal.setClickable(true);
        normal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (ServiceLog.back(now)) back();
                else changeHead.say(ServiceLog.wrong(), 852f);
            }
        });
        normal.at(784f, 336f, 200f, 56f);
        moves.addView(normal);
        delete = new Sure(a, "Delete", 20f, new Parts.Sure.Host() {
            @Override
            public void asks(boolean on) {
                changeHead.say(on ? "Tap again to delete it. What was done stays in the history." : "", 852f);
            }

            @Override
            public void sure() {
                ServiceLog.Item gone = now;
                now = null;
                if (ServiceLog.remove(gone)) {
                    a.go(main);
                    return;
                }
                now = gone;
                changeHead.say(ServiceLog.wrong(), 852f);
            }
        });
        moves.addView(delete, delete.at(784f, 322f, 200f, 56f));
        changeHead = head(change, "");
        put = pill(change, "Add", 868f, 21f, 116f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                put();
            }
        });
        put.heavy(500);
    }

    private void put() {
        if (now == null) {
            if (name.said().isEmpty()) {
                changeHead.say("It needs a name.", 852f);
                return;
            }
            if (ServiceLog.add(name.said(), wantMiles, wantMonths) == null) {
                changeHead.say(ServiceLog.wrong(), 852f);
                return;
            }
            a.go(main);
            return;
        }
        if (now.own && !name.said().isEmpty() && !name.said().equals(now.name) && !ServiceLog.name(now, name.said())
                || (wantMiles != now.miles || wantMonths != now.months) && !ServiceLog.every(now, wantMiles, wantMonths)) {
            changeHead.say(ServiceLog.wrong(), 852f);
            return;
        }
        back();
    }

    // ---------- the history ----------

    private Parts.Head histHead;
    private Parts.Roll past;
    private List<ServiceLog.Entry> entries = new ArrayList<ServiceLog.Entry>();
    /** the four texts of each entry, once it was on the glass */
    private String[][] words = new String[0][];

    /** What he has written himself, and a reset of the oil life: he may have changed the oil last week. */
    private static boolean opens(ServiceLog.Entry e) {
        return e.kind().equals(ServiceLog.Entry.DONE) || e.kind().equals(ServiceLog.Entry.OIL);
    }

    private void buildHistory() {
        past = new Parts.Roll(a, Spots.FINGER) {
            private final Paint day = Ui.paint(20f, 300, 100, 0xffc9cbce, Paint.Align.LEFT), small = Ui.paint(18f, 300, 100, 0xff9da0a4, Paint.Align.LEFT), what = Ui.paint(24f, 300, 106, Ui.WHITE, Paint.Align.LEFT),
                    fill = new Paint(Paint.ANTI_ALIAS_FLAG), ring = Ui.stroke(2f, 0xff9aa3ad), way = Parts.more();

            @Override
            int count() {
                return entries.size();
            }

            @Override
            void row(Canvas c, int i, boolean pressed) {
                ServiceLog.Entry e = entries.get(i);
                if (pressed && opens(e)) {
                    fill.setColor(0x0fffffff);
                    c.drawRect(40f, 0f, 984f, row - 1f, fill);
                }
                String[] w = words[i];
                if (w == null) w = words[i] = new String[]{e.day().isEmpty() ? "Date not known" : Today.words(e.day()), Double.isNaN(e.miles()) ? "" : ServiceLog.distance(e.miles()),
                        Parts.fit(ServiceLog.title(e), what, 690f), Parts.fit(ServiceLog.more(e), small, 690f)};
                c.drawText(w[0], 40f, 31f, day);
                c.drawText(w[1], 40f, 57f, small);
                boolean cleared = e.kind().equals(ServiceLog.Entry.CLEAR);
                if (e.kind().equals(ServiceLog.Entry.CODE)) {
                    fill.setColor(Car.HOT_AMBER);
                    c.drawCircle(232f, 22f, 6.5f, fill);
                } else if (cleared) c.drawCircle(232f, 22f, 5.5f, ring);
                what.setColor(cleared ? 0xffc9cbce : Ui.WHITE);
                c.drawText(w[2], 250f, 31f, what);
                c.drawText(w[3], 250f, 57f, small);
                if (opens(e)) Parts.more(c, 966f, 36f, way);
                fill.setColor(0x1affffff);
                c.drawRect(40f, row - 1f, 984f, row, fill);
            }

            @Override
            boolean taps(int i) {
                return opens(entries.get(i));
            }

            @Override
            void tapped(int i) {
                if (opens(entries.get(i))) openEntry(entries.get(i), history);
            }

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                if (entries.isEmpty()) c.drawText("Nothing here yet. It fills up by itself.", 40f, 30f, day);
            }
        };
        add(history, past, 0f, 96f, 1024f, 416f);
        histHead = head(history, "History");
        pill(history, "Save a copy", 804f, 21f, 180f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                a.storage(new Runnable() {
                    @Override
                    public void run() {
                        String wrong = Keep.saveLog();
                        histHead.say(wrong != null ? wrong : "Saved in Download as " + Keep.LOG, 788f);
                    }
                }, new LauncherActivity.Say() {
                    @Override
                    public void say(String s) {
                        histHead.say(s, 788f);
                    }
                });
            }
        });
    }
}
