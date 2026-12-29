package ctsv.dash;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * A setting that holds several things of one kind: one JSON object on each line. A line that can't be read costs only itself,
 * and it stays where it is: a newer version may have written it. The same goes for what a newer version has put into an object:
 * whoever changes one changes only what he knows. No Android in here.
 */
final class Lines {
    private Lines() {
    }

    /** Each one is a JSONObject, or the String of a line that is none. */
    static ArrayList<Object> read(String all) {
        ArrayList<Object> out = new ArrayList<Object>();
        if (all == null) return out;
        for (String l : all.split("\n")) {
            if (l.trim().isEmpty()) continue;
            try {
                out.add(object(l));
            } catch (JSONException e) {
                out.add(l);
            } catch (RuntimeException e) {
                out.add(l);
            }
        }
        return out;
    }

    private static final int DEEPEST = 40;

    /**
     * One object out of a file or from the internet. Android reads what is inside of something else by calling itself: a few thousand
     * brackets in a row would end the launcher, and at every start again when they are in a setting.
     */
    static JSONObject object(String text) throws JSONException {
        int deep = 0;
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '\\') i++;
                else if (c == '"') quoted = false;
            } else if (c == '"') quoted = true;
            else if (c == '{' || c == '[') {
                if (++deep > DEEPEST) throw new JSONException("too deep");
            } else if (c == '}' || c == ']') deep--;
            // Android also takes other quotes and remarks: brackets could hide behind those, and nobody honest writes them
            else if (c == '\'' || c == '#' || c == '/') throw new JSONException("not plain");
        }
        return new JSONObject(text);
    }

    static String write(List<?> all) {
        StringBuilder b = new StringBuilder();
        for (Object o : all) b.append(b.length() == 0 ? "" : "\n").append(o.toString().replace('\n', ' '));
        return b.toString();
    }

    /** Null, "" and "not a number" take it out: what nobody knows is not in there. */
    static void put(JSONObject o, String name, Object v) {
        if (v == null || "".equals(v) || (v instanceof Double && (((Double) v).isNaN() || ((Double) v).isInfinite()))) {
            o.remove(name);
            return;
        }
        try {
            o.put(name, v);
        } catch (JSONException e) {
            o.remove(name);
        }
    }

    /** A text out of a file somebody else may have written: no longer than that, and on one line. */
    static String text(JSONObject o, String name, int longest) {
        Object v = o.opt(name);
        String s = v instanceof String ? ((String) v).replace('\n', ' ').replace('\r', ' ').trim() : "";
        return s.length() > longest ? s.substring(0, longest) : s;
    }

    /** NaN when it is not there or no number. */
    static double number(JSONObject o, String name) {
        Object v = o.opt(name);
        double d = v instanceof Number ? ((Number) v).doubleValue() : Double.NaN;
        return Double.isInfinite(d) ? Double.NaN : d;
    }
}
