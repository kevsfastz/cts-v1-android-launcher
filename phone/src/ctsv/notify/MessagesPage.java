package ctsv.notify;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Which of this phone's notifications show on the radio. What the radio does with them is up to the radio. */
final class MessagesPage extends MainActivity.Page {
    private static final class App {
        String id, name;
    }

    private static final ExecutorService background = Executors.newSingleThreadExecutor();

    private final ArrayList<App> apps = new ArrayList<App>();
    private final LruCache<String, Drawable> icons = new LruCache<String, Drawable>(120);
    private final Set<String> asked = new HashSet<String>();
    private Set<String> off;
    private boolean on;
    private Look.Switch main;

    MessagesPage(MainActivity a) {
        super(a);
    }

    @Override
    View make() {
        off = Messages.off(a);
        on = Messages.on(a);
        ListView l = new ListView(a);
        l.setDivider(null);
        l.setSelector(new android.graphics.drawable.ColorDrawable(0));
        l.setVerticalScrollBarEnabled(false);
        l.setPadding(k.dp(24), 0, k.dp(24), 0);
        l.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        l.addHeaderView(head(), null, false);
        l.setAdapter(rows);
        return l;
    }

    private View head() {
        LinearLayout l = k.column();
        l.addView(k.title("Phone messages"), k.at(Look.FULL, Look.WRAP, 12));
        l.addView(k.text("This phone's notifications, shown on the radio.", 15, 22, 400, k.dim), k.at(Look.FULL, Look.WRAP, 2));
        l.addView(k.line(), k.at(Look.FULL, 1, 18));
        LinearLayout row = k.row();
        LinearLayout words = k.column();
        words.addView(k.text("Show on the radio", 20, 28, 400, k.strong));
        words.addView(k.text("While the phone and the radio are on the same Wi-Fi.", 14, 20, 400, k.dim));
        row.addView(words, k.rest(Look.WRAP));
        main = new Look.Switch(k);
        LinearLayout.LayoutParams p = k.at(50, 28, 0);
        p.leftMargin = k.dp(14);
        row.addView(main, p);
        row.setMinimumHeight(k.dp(82));
        row.setClickable(true);
        row.setOnClickListener(v -> {
            on = !on;
            Messages.on(a, on);
            fill();
            rows.notifyDataSetChanged();
        });
        l.addView(row, k.at(Look.FULL, Look.WRAP, 0));
        l.addView(k.line(), k.at(Look.FULL, 1, 0));
        l.addView(k.text("Apps that may show", 13, 18, 400, k.dim), k.at(Look.FULL, Look.WRAP, 22));
        l.addView(k.line(), k.at(Look.FULL, 1, 6));
        return l;
    }

    @Override
    void shown() {
        // apps may have come and gone since the last time
        background.execute(() -> {
            PackageManager m = a.getPackageManager();
            final ArrayList<App> found = new ArrayList<App>();
            Set<String> seen = new HashSet<String>();
            seen.add(a.getPackageName());
            List<ResolveInfo> all = m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
            for (ResolveInfo r : all) {
                if (!seen.add(r.activityInfo.packageName)) continue;
                App x = new App();
                x.id = r.activityInfo.packageName;
                x.name = r.activityInfo.applicationInfo.loadLabel(m).toString();
                found.add(x);
            }
            // parts of the phone, and apps that only run in the background: they are here once they have sent something, or were switched off
            Set<String> more = Messages.seen(a);
            more.addAll(Messages.off(a));
            for (String id : more) {
                if (!seen.add(id)) continue;
                App x = new App();
                x.id = id;
                try {
                    // the flag: one that is only in the work profile counts too, one that was uninstalled does not
                    x.name = m.getApplicationInfo(id, PackageManager.MATCH_UNINSTALLED_PACKAGES).loadLabel(m).toString();
                } catch (PackageManager.NameNotFoundException e) {
                    continue;
                }
                found.add(x);
            }
            Collator c = Collator.getInstance();
            found.sort((x, y) -> c.compare(x.name, y.name));
            a.h.post(() -> {
                apps.clear();
                apps.addAll(found);
                rows.notifyDataSetChanged();
            });
        });
    }

    @Override
    void fill() {
        main.set(on);
        main.setContentDescription(on ? "On" : "Off");
    }

    private static final class Row extends LinearLayout {
        ImageView icon;
        Look.Text name;
        Look.Switch may;
        LinearLayout in;
        String id;

        Row(android.content.Context c) {
            super(c);
        }
    }

    private Row row() {
        Row r = new Row(a);
        r.setOrientation(LinearLayout.VERTICAL);
        r.in = k.row();
        r.icon = new ImageView(a);
        r.in.addView(r.icon, k.at(36, 36, 0));
        r.name = k.text("", 17, 24, 400, k.text);
        r.name.setSingleLine();
        r.name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams p = k.rest(Look.WRAP);
        p.leftMargin = p.rightMargin = k.dp(14);
        r.in.addView(r.name, p);
        r.may = new Look.Switch(k);
        r.in.addView(r.may);
        r.in.setMinimumHeight(k.dp(55));
        r.addView(r.in, k.at(Look.FULL, Look.WRAP, 0));
        r.addView(k.line(), k.at(Look.FULL, 1, 0));
        r.in.setClickable(true);
        r.in.setOnClickListener(v -> {
            if (!on) return;
            boolean may = off.contains(r.id);
            if (may) off.remove(r.id);
            else off.add(r.id);
            Messages.may(a, r.id, may);
            r.may.set(may);
        });
        return r;
    }

    private void icon(final Row r, final String id) {
        Drawable d = icons.get(id);
        r.icon.setImageDrawable(d);
        if (d != null || !asked.add(id)) return;
        background.execute(() -> {
            Drawable got;
            try {
                got = a.getPackageManager().getApplicationIcon(id);
            } catch (PackageManager.NameNotFoundException e) {
                return;
            }
            a.h.post(() -> {
                asked.remove(id);
                icons.put(id, got);
                if (id.equals(r.id)) r.icon.setImageDrawable(got);
                else rows.notifyDataSetChanged();
            });
        });
    }

    private final BaseAdapter rows = new BaseAdapter() {
        @Override
        public int getCount() {
            return apps.size();
        }

        @Override
        public Object getItem(int i) {
            return apps.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public View getView(int i, View old, ViewGroup parent) {
            Row r = old instanceof Row ? (Row) old : row();
            App x = apps.get(i);
            r.id = x.id;
            r.name.say(x.name);
            r.may.set(!off.contains(x.id));
            r.in.setAlpha(on ? 1f : 0.38f);
            icon(r, x.id);
            return r;
        }
    };
}
