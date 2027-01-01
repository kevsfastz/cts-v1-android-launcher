package ctsv.dash;

import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Which app does a button open? One tap picks it. The likely ones come first, and any other one can be picked as well. It stands on a page of its own, and in the setup. */
final class AppPicker extends FrameLayout {
    interface Host {
        void back();

        /** x: null = automatic. It is kept already. */
        void picked(AppButton b);
    }

    private final LauncherActivity a;
    private final Host host;
    /** what comes in with the page */
    final List<View> pieces = new ArrayList<View>();
    private final Parts.Head head;
    private final TextView sub;
    private final BaseAdapter cells;
    private Choice which;
    private Drawable auto;
    private AppButton button = AppButton.MUSIC;
    private boolean all;
    /** null = automatic, always the first one */
    private final List<LauncherActivity.App> shown = new ArrayList<LauncherActivity.App>();

    AppPicker(LauncherActivity act, Host h, float bottom) {
        super(act);
        a = act;
        host = h;
        head = new Parts.Head(a, "", new Runnable() {
            @Override
            public void run() {
                host.back();
            }
        });
        addView(head, Ui.at(0f, 0f, 740f, 76f));
        pieces.add(head);
        sub = Ui.text(a, "", 18f, 300, 100, Ui.DIM);
        addView(sub, Ui.at(66f, 55f, 660f, 26f));
        pieces.add(sub);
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
        addView(grid, Ui.at(40f, 96f, 944f, bottom - 96f));
        pieces.add(grid);
    }

    /** What is picked, as the grid knows it: an app that is gone is not marked, and then it is not automatic either. */
    private String kept() {
        String kept = Prefs.of(a).getString(button.key, "");
        return MusicButton.app(kept).isEmpty() ? "" : kept;
    }

    void ask(AppButton b) {
        button = b;
        all = false;
        auto = new BitmapDrawable(a.getResources(), Ui.bmp(b.icon));
        head.title(b.title);
        sub.setText(b.line);
        if (which != null) {
            removeView(which);
            pieces.remove(which);
        }
        which = new Choice(a, 1.44f, new Widgets.Tap() {
            @Override
            public void on(int i) {
                all = i == 1;
                fill();
            }
        }, b.some, "All apps");
        addView(which, Ui.at(984f - which.wide(), 44f - Spots.FINGER / 2f, which.wide(), Spots.FINGER));
        pieces.add(which);
        fill();
    }

    private boolean likely(LauncherActivity.App x) {
        return button == AppButton.MUSIC ? x.plays : button.likely(x.label, x.comp.getPackageName());
    }

    /** The apps may only be known a moment later, or have changed. */
    void fill() {
        if (which == null) return;
        String kept = kept();
        boolean some = button == AppButton.MUSIC;
        for (LauncherActivity.App x : a.allApps) some |= likely(x);
        // nothing looks like it: then all of them are there at once, and there is nothing to choose between
        which.setVisibility(some ? VISIBLE : INVISIBLE);
        shown.clear();
        if (button == AppButton.MUSIC || !a.opens(button, "").isEmpty()) shown.add(null);
        for (LauncherActivity.App x : a.allApps) if (all || !some || likely(x) || x.name().equals(kept)) shown.add(x);
        cells.notifyDataSetChanged();
    }

    private void pick(LauncherActivity.App x) {
        final AppButton b = button;
        Prefs.of(a).edit().putString(b.key, x == null ? "" : x.name()).apply();
        if (b == AppButton.MUSIC) MusicGuard.picked();
        cells.notifyDataSetChanged();
        // he sees his choice marked first
        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (button == b) host.picked(b);
            }
        }, 350L);
    }
}
