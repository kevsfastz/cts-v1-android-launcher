package ctsv.dash;

import android.view.View;
import android.widget.TextView;

/** "More" for one gauge: its yellow and red, "Back to normal", and "Remove this gauge". */
final class LimitSheet extends GaugeSheet {
    private final String id;
    private final int at;
    private final GaugeValue v;
    private final OwnLimits own;
    /** the gauge has come with limits of its own: what he changes here is only for it, all the time this page is open */
    private final boolean here;
    private final boolean gm;
    private final TextView says, yellow, red;
    private final GaugeParts.Stepper yellowAt, redAt;
    private final Widgets.Pill back;
    private final TextView normal;

    LimitSheet(final GaugePage g, final String id, final int at) {
        super(g);
        this.id = id;
        this.at = at;
        final GaugePages.Place x = g.find(id).places.get(at);
        v = StyleSheet.value(g, x);
        here = x.limits() != null;
        own = new OwnLimits(v, x.limits());
        gm = OwnLimits.gm(v) != null;
        GaugeParts.Head.in(this, v.label + ": more", close);
        GaugeParts.pill(a, this, "Done", 18f, 868f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                g.toEdit();
            }
        }).set("Done", true);
        GaugeParts.label(this, "Yellow and red", 40f, 144f, 400f);
        says = GaugeParts.note(this, "", 40f, 176f, 940f);
        final int[] order = gm ? new int[]{OwnLimits.GM, OwnLimits.OWN, OwnLimits.OFF} : new int[]{OwnLimits.OFF, OwnLimits.OWN};
        Seg s = GaugeParts.seg(this, 984f, 136f, 420f, new Seg.Pick() {
            @Override
            public void on(int i) {
                own.choose(order[i]);
                keep();
            }
        }, gm ? new String[]{"GM's numbers", "My own", "Off"} : new String[]{"Off", "My own"});
        for (int i = 0; i < order.length; i++) if (order[i] == own.choice) s.set(i);
        s.setVisibility(v.scale() ? VISIBLE : INVISIBLE);
        GaugeParts.rule(this, 40f, 204f, 944f);
        yellow = words(40f, 156f);
        red = words(540f, 132f);
        OnClickListener turn = new OnClickListener() {
            @Override
            public void onClick(View view) {
                if (own.choice != OwnLimits.OWN) return;
                own.side(!own.low);
                keep();
            }
        };
        yellow.setOnClickListener(turn);
        red.setOnClickListener(turn);
        // the longest number of the Book stands between the two buttons: 20,000 kPa
        yellowAt = GaugeParts.Stepper.in(this, 202f, 254f, 304f, 56f, 30f, 300, 0f, new GaugeParts.Steps() {
            @Override
            public void by(int n) {
                own.step(false, n);
                keep();
            }
        });
        redAt = GaugeParts.Stepper.in(this, 680f, 254f, 304f, 56f, 30f, 300, 0f, new GaugeParts.Steps() {
            @Override
            public void by(int n) {
                own.step(true, n);
                keep();
            }
        });
        GaugeParts.rule(this, 40f, 300f, 944f);
        GaugeParts.label(this, "Back to normal", 40f, 356f, 400f);
        normal = GaugeParts.note(this, "", 40f, 388f, 700f);
        back = GaugeParts.pill(a, this, "Back to normal", 20f, 784f, 334f, 200f, 56f, new Runnable() {
            @Override
            public void run() {
                GaugePages.Page p = g.find(id);
                GaugePages.Place place = p.places.get(at);
                // what he sees and changes here is this gauge's own, or that of the value
                if (place.limits() == null) Limits.own(Prefs.of(a), v.limits, null);
                GaugePages.Page ready = GaugeFace.ready(p.id(), Tech2.year());
                // the wideband of the Tuning page has its graph also while none is set up
                boolean came = ready != null && at < ready.places.size() && ready.places.get(at).value().equals(place.value());
                place.style(came ? ready.places.get(at).style() : usual(p, at).key);
                place.limits(null);
                g.save();
                g.reopen(LimitSheet.this, new LimitSheet(g, id, at));
            }
        });
        GaugeParts.rule(this, 40f, 412f, 944f);
        GaugeParts.label(this, "Remove this gauge", 40f, 468f, 400f);
        GaugeParts.pill(a, this, "Remove", 20f, 784f, 432f, 200f, 56f, new Runnable() {
            @Override
            public void run() {
                GaugePages.Page p = g.find(id);
                p.places.get(at).value("");
                p.touch();
                g.save();
                g.toEdit();
            }
        });
        words();
    }

    /** Words that can be tapped: over the whole height of their row. */
    private TextView words(float x, float w) {
        TextView v = GaugeParts.label(this, "", x, 262f, w);
        v.setGravity(android.view.Gravity.CENTER_VERTICAL);
        v.setLayoutParams(Ui.at(x, 254f - Spots.FINGER / 2f, w, Spots.FINGER));
        return v;
    }

    /** The style this place comes with: the page's own when it still shows what it came with. */
    private GaugeStyle usual(GaugePages.Page p, int at) {
        GaugePages.Page ready = GaugeFace.ready(p.id(), Tech2.year());
        if (ready != null && at < ready.places.size() && ready.places.get(at).value().equals(p.places.get(at).value())) return GaugeStyle.of(ready.places.get(at).style(), v);
        return GaugeFace.set(p).equals(GaugeFace.EQUAL) && GaugeStyle.fits(GaugeStyle.ROUND, v) ? GaugeStyle.ROUND : GaugeStyle.byItself(v);
    }

    /** The limits of the value count wherever it is shown. A gauge that came with limits of its own keeps them for itself. */
    private void keep() {
        GaugePages.Place place = g.find(id).places.get(at);
        if (here) {
            // GM's numbers are written down for it when the value itself has others
            place.limits(own.choice == OwnLimits.GM && Limits.own(v.limits) != null ? own.gmOnly() : own.range());
            g.find(id).touch();
            g.save();
        } else {
            Limits.own(Prefs.of(a), v.limits, own.range());
            g.forget();
        }
        words();
    }

    private void words() {
        boolean mine = own.choice == OwnLimits.OWN;
        says.setText(mine ? "Your own numbers. Tap the words to switch between under and over." : own.choice == OwnLimits.OFF && gm ? "No yellow, no red. " + OwnLimits.says(v) : OwnLimits.says(v));
        yellow.setText(own.low ? "Yellow under" : "Yellow over");
        red.setText(own.low ? "Red under" : "Red over");
        for (View w : new View[]{yellow, red}) w.setAlpha(mine ? 1f : 0.32f);
        // on and off, or a word: there is no over and under
        for (View w : new View[]{yellow, red, yellowAt, redAt}) w.setVisibility(v.scale() ? VISIBLE : INVISIBLE);
        if (!v.scale()) says.setText("This one has no numbers, so no yellow and no red.");
        yellowAt.can(mine);
        redAt.can(mine);
        yellowAt.set(v.text(own.yellow()), Double.isNaN(own.yellow()) ? "" : v.unit());
        redAt.set(v.text(own.red()), Double.isNaN(own.red()) ? "" : v.unit());
        GaugePages.Page p = g.find(id);
        GaugeStyle s = usual(p, at);
        normal.setText(s.name + (gm ? ", with GM's numbers." : ", without yellow and red."));
        GaugeParts.can(back, own.choice != (gm ? OwnLimits.GM : OwnLimits.OFF) || p.places.get(at).limits() != null || GaugeFace.style(p, p.places.get(at), v) != s);
    }
}
