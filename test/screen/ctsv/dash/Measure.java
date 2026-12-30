package ctsv.dash;

import android.view.View;
import android.view.ViewGroup;

import java.util.List;

/** What there is to tap on a page, and whether a finger finds it: at least 72 high and wide, a row that is only for the parked car 54 to 58, never one over the other. */
final class Measure {
    static final float LEAST = 72f;

    private Measure() {
    }

    static Spots of(View v) {
        Spots s = new Spots();
        look(v, s, 0f, 0f);
        // the one in a search box lies in the box, which takes the finger for it
        s.all.removeIf(f -> f.what.equals("field") && s.all.stream().anyMatch(b -> b != f && b.fx <= f.fx + 1f && b.fy <= f.fy + 1f && b.fx + b.fw >= f.fx + f.fw - 1f && b.fy + b.fh >= f.fy + f.fh - 1f));
        return s;
    }

    private static void look(View v, Spots s, float x, float y) {
        if (v.getVisibility() != View.VISIBLE) return;
        s.left = (x - Ui.ox) / Ui.s;
        s.top = (y - Ui.oy) / Ui.s;
        if (v instanceof Spots.Has) ((Spots.Has) v).spots(s);
        else if (v instanceof android.widget.AbsListView) {
            // a row counts as long as more than half of it can be seen
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                View k = ((ViewGroup) v).getChildAt(i);
                if (k.topAt() + k.getHeight() <= v.getHeight()) s.add("row " + i, k.leftAt() / Ui.s, k.topAt() / Ui.s, k.getWidth() / Ui.s, k.getHeight() / Ui.s);
            }
        } else if (v instanceof android.widget.EditText) {
            if (!(v.getParent() instanceof SearchBox)) s.add("field", 0f, 0f, v.getWidth() / Ui.s, v.getHeight() / Ui.s);
        } else if (v.taps() && !(v instanceof ViewGroup)) s.add(v.getClass().getName().replace("ctsv.dash.", ""), 0f, 0f, v.getWidth() / Ui.s, v.getHeight() / Ui.s);
        if (v instanceof ViewGroup && !(v instanceof android.widget.AbsListView)) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View k = ((ViewGroup) v).getChildAt(i);
            look(k, s, x + k.leftAt() + k.movedX(), y + k.topAt() + k.movedY());
        }
    }

    /** The rows of the lists that are only read and tapped while parked: more of them at once matter more there (12/28 and 12/30/2026). */
    private static boolean parked(String where, String what) {
        if (what.startsWith("row ")) return where.startsWith("Service") || where.startsWith("My gauges, Pages") || where.startsWith("My gauges, wideband");
        return where.contains(", Tech2Live: ") && (what.startsWith("Values ") || what.startsWith("Groups ")) || where.contains(", Tech2Start: ") && what.startsWith("Found ");
    }

    /** apart: none of them may lie over another one */
    static void check(String where, List<Spots.Spot> l, boolean apart) {
        check(where, l, apart, LEAST, LEAST);
    }

    /** wide, least: what a finger needs on this page. The settings are made while parked: 12 mm high is enough there (12/30/2026), and more of them can be seen. */
    static void check(String where, List<Spots.Spot> l, boolean apart, float wide, float least) {
        for (int i = 0; i < l.size(); i++) {
            Spots.Spot a = l.get(i);
            // what has rolled out of a list, or half
            if (a.fy < 0f || a.fy + a.fh > 600.5f) continue;
            float high = parked(where, a.what) ? a.what.startsWith("Values ") ? 56f : Spots.LIST : least;
            ScreenTests.check(where + a.what + " takes the finger over " + Math.round(a.fw) + " x " + Math.round(a.fh), a.fw >= wide - 0.6f && a.fh >= high - 0.6f);
            ScreenTests.check(where + a.what + " is drawn inside of that", a.x >= a.fx - 0.6f && a.y >= a.fy - 0.6f && a.x + a.w <= a.fx + a.fw + 0.6f && a.y + a.h <= a.fy + a.fh + 0.6f);
            for (int j = 0; apart && j < i; j++) {
                Spots.Spot b = l.get(j);
                float w = Math.min(a.fx + a.fw, b.fx + b.fw) - Math.max(a.fx, b.fx), h = Math.min(a.fy + a.fh, b.fy + b.fh) - Math.max(a.fy, b.fy);
                if (w > 0.6f && h > 0.6f) ScreenTests.check(where + a.what + " and " + b.what + " lie over each other by " + Math.round(w) + " x " + Math.round(h), false);
            }
        }
    }
}
