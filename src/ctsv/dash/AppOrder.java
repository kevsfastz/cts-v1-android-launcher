package ctsv.dash;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The driver's own order of the apps. It is kept as a list of names ("package/class"), one per line. An app that is gone
 * keeps its place in the list, so it is back where it was after an update or when it is installed again; a new app goes to
 * the end. No Android in here, so the tests can play it.
 */
final class AppOrder {
    private AppOrder() {
    }

    /** the settings */
    static final String MINE = "appsMine", LIST = "appsOrder";
    /** letters in all. A copy of the settings takes no longer text back, and the list must not grow forever */
    private static final int MOST = 18000;

    private static String pkg(String name) {
        int cut = name.indexOf('/');
        return cut < 0 ? name : name.substring(0, cut);
    }

    /** Whatever is in the settings: a file from somewhere else can hold more than this page ever wrote. The end of it is cut off. */
    private static List<String> saved(String list) {
        String t = list == null ? "" : list;
        if (t.length() > MOST) t = t.substring(0, t.lastIndexOf('\n', MOST) + 1);
        LinkedHashSet<String> l = new LinkedHashSet<String>();
        for (String s : t.split("\n")) if (s.length() > 0) l.add(s);
        return new ArrayList<String>(l);
    }

    /**
     * The whole list for the apps that are there now, gone ones included. here comes in A to Z.
     * An app whose start screen got another name with an update is known by its package.
     */
    private static List<String> whole(List<String> here, String list) {
        List<String> all = saved(list);
        Set<String> there = new HashSet<String>(here), left = new LinkedHashSet<String>(here);
        left.removeAll(new HashSet<String>(all));
        // the new ones by their package, in the order they came in
        Map<String, ArrayDeque<String>> of = new HashMap<String, ArrayDeque<String>>();
        for (String n : left) {
            ArrayDeque<String> l = of.get(pkg(n));
            if (l == null) of.put(pkg(n), l = new ArrayDeque<String>());
            l.add(n);
        }
        for (int i = 0; i < all.size(); i++) {
            if (there.contains(all.get(i))) continue;
            ArrayDeque<String> l = of.get(pkg(all.get(i)));
            if (l == null || l.isEmpty()) continue;
            all.set(i, l.peek());
            left.remove(l.poll());
        }
        all.addAll(left);
        return all;
    }

    /** The apps that are there, in his order. */
    static List<String> sort(List<String> here, String list) {
        List<String> all = whole(here, list);
        all.retainAll(new HashSet<String>(here));
        return all;
    }

    /**
     * He let go of an app. shown is the page as it looks now, hidden apps left out: the app goes in front of the one that
     * follows it there, or behind the one before it when it is the last. Returns the list to keep.
     */
    static String dropped(List<String> here, String list, List<String> shown, String app) {
        List<String> all = whole(here, list);
        int at = shown.indexOf(app);
        if (at >= 0 && all.remove(app)) {
            String next = at + 1 < shown.size() ? shown.get(at + 1) : null, before = at > 0 ? shown.get(at - 1) : null;
            int to = next != null && all.contains(next) ? all.indexOf(next) : before != null && all.contains(before) ? all.indexOf(before) + 1 : all.size();
            all.add(to, app);
        }
        // the oldest of those that are gone make room
        Set<String> there = new HashSet<String>(here);
        int letters = 0;
        for (String s : all) letters += s.length() + 1;
        StringBuilder b = new StringBuilder();
        for (String s : all) {
            if (letters > MOST && !there.contains(s)) letters -= s.length() + 1;
            else b.append(s).append('\n');
        }
        return b.toString();
    }

    static List<String> list(String... names) {
        return new ArrayList<String>(Arrays.asList(names));
    }
}
