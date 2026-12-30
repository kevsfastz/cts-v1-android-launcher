package ctsv.dash;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Settings, Options, Music button: which app it opens. The ones that play music come first, and any other one can be picked as well. */
final class MusicPage {
    private final LauncherActivity a;
    final LauncherActivity.Page page;
    private final TextView sub;
    private final Choice which;
    private final BaseAdapter cells;
    private final Drawable auto;
    private boolean all;
    /** null = automatic, always the first one */
    private final List<LauncherActivity.App> shown = new ArrayList<LauncherActivity.App>();

    MusicPage(LauncherActivity act) {
        a = act;
        page = a.page("Music button");
        auto = new BitmapDrawable(a.getResources(), Ui.bmp("ic_music.png"));
        Parts.Head head = new Parts.Head(a, "Music button", new Runnable() {
            @Override
            public void run() {
                a.go(a.settings);
            }
        });
        page.v.addView(head, Ui.at(0f, 0f, 560f, 76f));
        page.pieces.add(head);
        sub = Ui.text(a, "Which app should it open?", 18f, 300, 100, Ui.DIM);
        page.v.addView(sub, Ui.at(66f, 55f, 480f, 26f));
        page.pieces.add(sub);
        which = new Choice(a, 1.44f, new Widgets.Tap() {
            @Override
            public void on(int i) {
                all = i == 1;
                fill();
            }
        }, "Music apps", "All apps");
        page.v.addView(which, Ui.at(984f - which.wide(), 44f - Spots.FINGER / 2f, which.wide(), Spots.FINGER));
        page.pieces.add(which);
        AppGrid grid = new AppGrid(a, new AppGrid.Host() {
            @Override
            public boolean mayDrag() {
                return false;
            }

            @Override
            public void lifted() {
            }

            @Override
            public void moved(int from, int to) {
            }

            @Override
            public void dropped(int at) {
            }
        });
        cells = new BaseAdapter() {
            @Override
            public int getCount() {
                return shown.size();
            }

            @Override
            public Object getItem(int i) {
                return shown.get(i);
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int i, View old, ViewGroup parent) {
                Widgets.AppCell cell = old instanceof Widgets.AppCell ? (Widgets.AppCell) old : new Widgets.AppCell(a);
                LauncherActivity.App x = shown.get(i);
                cell.set(x == null ? auto : x.icon, x == null ? MusicButton.AUTO : x.label, false);
                cell.picked(kept().equals(x == null ? "" : x.name()));
                return cell;
            }
        };
        grid.setAdapter(cells);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int i, long id) {
                pick(shown.get(i));
            }
        });
        page.v.addView(grid, Ui.at(40f, 96f, 944f, Spots.BAR - 96f));
        page.pieces.add(grid);
    }

    /** What is picked, as the grid knows it: an app that is gone is not marked, and then it is not automatic either. */
    private String kept() {
        String kept = Prefs.of(a).getString(MusicButton.KEY, "");
        return MusicButton.app(kept).isEmpty() ? "" : kept;
    }

    void open() {
        all = false;
        which.set(0);
        a.loadApps();
        fill();
        a.go(page);
    }

    /** The apps may only be known a moment later, or have changed. */
    void fill() {
        String kept = kept();
        shown.clear();
        shown.add(null);
        for (LauncherActivity.App x : a.allApps) if (all || x.plays || x.name().equals(kept)) shown.add(x);
        cells.notifyDataSetChanged();
    }

    private void pick(LauncherActivity.App x) {
        Prefs.of(a).edit().putString(MusicButton.KEY, x == null ? "" : x.name()).apply();
        MusicGuard.picked();
        cells.notifyDataSetChanged();
        // he sees his choice marked, and then it stands in the settings
        page.v.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (a.cur == page) a.go(a.settings);
            }
        }, 350L);
    }

    /** Who can play music here: whoever offers its music to a car or a watch, calls itself a music app, or is a known one. Not on the main thread. */
    static Set<String> players(PackageManager pm) {
        Set<String> s = new HashSet<String>(java.util.Arrays.asList(MusicButton.order("", Config.MUSIC_APPS)));
        for (ResolveInfo r : pm.queryIntentServices(new Intent("android.media.browse.MediaBrowserService"), 0)) if (r.serviceInfo != null) s.add(r.serviceInfo.packageName);
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC), 0)) s.add(r.activityInfo.packageName);
        // Google's search app has podcasts in it, but nobody means that one
        s.remove("com.google.android.googlequicksearchbox");
        return s;
    }
}
