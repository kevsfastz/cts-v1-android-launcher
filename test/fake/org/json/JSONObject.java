package org.json;

import java.util.Iterator;
import java.util.LinkedHashMap;

/** Android's own is not in the SDK's jar: as much of it as the two apps use, with its rules (no NaN, a wrong type is no value). */
public class JSONObject {
    /** Android's word for "null" in the text: it is there, it is no value, and as a text it reads "null". */
    public static final Object NULL = new Object() {
        @Override
        public String toString() {
            return "null";
        }
    };
    private final LinkedHashMap<String, Object> m = new LinkedHashMap<String, Object>();

    public JSONObject() {
    }

    public JSONObject(String s) throws JSONException {
        Object o = new Reader(s).all();
        if (!(o instanceof JSONObject)) throw new JSONException("not an object");
        m.putAll(((JSONObject) o).m);
    }

    public JSONObject put(String k, Object v) throws JSONException {
        if (v instanceof Double && (((Double) v).isNaN() || ((Double) v).isInfinite())) throw new JSONException("not a number");
        if (v == null) m.remove(k);
        else m.put(k, v);
        return this;
    }

    public JSONObject put(String k, int v) throws JSONException {
        return put(k, (Object) v);
    }

    public JSONObject put(String k, long v) throws JSONException {
        return put(k, (Object) v);
    }

    public JSONObject put(String k, double v) throws JSONException {
        return put(k, (Object) v);
    }

    public JSONObject put(String k, boolean v) throws JSONException {
        return put(k, (Object) v);
    }

    public Object opt(String k) {
        return m.get(k);
    }

    public boolean has(String k) {
        return m.containsKey(k);
    }

    public Object remove(String k) {
        return m.remove(k);
    }

    public int length() {
        return m.size();
    }

    public boolean isNull(String k) {
        return m.get(k) == null || m.get(k) == NULL;
    }

    public Iterator<String> keys() {
        return m.keySet().iterator();
    }

    public String optString(String k) {
        return optString(k, "");
    }

    public String optString(String k, String d) {
        Object o = m.get(k);
        return o == null ? d : o.toString();
    }

    public String getString(String k) throws JSONException {
        if (!has(k)) throw new JSONException("no " + k);
        return optString(k);
    }

    private Double number(String k) {
        Object o = m.get(k);
        if (o instanceof Number) return ((Number) o).doubleValue();
        try {
            return o instanceof String ? Double.valueOf((String) o) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public double optDouble(String k) {
        return optDouble(k, Double.NaN);
    }

    public double optDouble(String k, double d) {
        Double n = number(k);
        return n == null ? d : n;
    }

    public int optInt(String k) {
        return optInt(k, 0);
    }

    public int optInt(String k, int d) {
        Double n = number(k);
        return n == null ? d : n.intValue();
    }

    public long optLong(String k) {
        return optLong(k, 0);
    }

    public long optLong(String k, long d) {
        Object o = m.get(k);
        if (o instanceof Long) return (Long) o;
        Double n = number(k);
        return n == null ? d : n.longValue();
    }

    public boolean optBoolean(String k) {
        return optBoolean(k, false);
    }

    public boolean optBoolean(String k, boolean d) {
        Object o = m.get(k);
        return o instanceof Boolean ? (Boolean) o : o instanceof String ? "true".equalsIgnoreCase((String) o) : d;
    }

    public JSONObject optJSONObject(String k) {
        Object o = m.get(k);
        return o instanceof JSONObject ? (JSONObject) o : null;
    }

    public JSONArray optJSONArray(String k) {
        Object o = m.get(k);
        return o instanceof JSONArray ? (JSONArray) o : null;
    }

    @Override
    public String toString() {
        StringBuilder b = new StringBuilder("{");
        for (String k : m.keySet()) b.append(b.length() > 1 ? "," : "").append(text(k)).append(":").append(text(m.get(k)));
        return b.append("}").toString();
    }

    static String text(Object o) {
        if (o instanceof Double && ((Double) o) == Math.rint((Double) o) && Math.abs((Double) o) < 1e15) return Long.toString(((Double) o).longValue());
        if (!(o instanceof String)) return o.toString();
        StringBuilder b = new StringBuilder("\"");
        for (char c : ((String) o).toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append("\"").toString();
    }

    static final class Reader {
        private final String s;
        private int i;

        Reader(String s) throws JSONException {
            if (s == null) throw new JSONException("nothing to read");
            this.s = s;
        }

        Object all() throws JSONException {
            return value();
        }

        private char next() throws JSONException {
            while (i < s.length() && s.charAt(i) <= ' ') i++;
            if (i >= s.length()) throw new JSONException("it ends too early");
            return s.charAt(i);
        }

        private Object value() throws JSONException {
            char c = next();
            if (c == '{') {
                i++;
                JSONObject o = new JSONObject();
                while (next() != '}') {
                    if (s.charAt(i) == ',') i++;
                    if (next() != '"') throw new JSONException("no name at " + i);
                    String k = string();
                    if (next() != ':') throw new JSONException("no : at " + i);
                    i++;
                    o.m.put(k, value());
                }
                i++;
                return o;
            }
            if (c == '[') {
                i++;
                JSONArray a = new JSONArray();
                while (next() != ']') {
                    if (s.charAt(i) == ',') i++;
                    a.l.add(value());
                }
                i++;
                return a;
            }
            if (c == '"') return string();
            int from = i;
            while (i < s.length() && ",]} \n\t\r".indexOf(s.charAt(i)) < 0) i++;
            String w = s.substring(from, i);
            if (w.equals("true") || w.equals("false")) return Boolean.valueOf(w);
            if (w.equals("null")) return NULL;
            try {
                if (w.matches("-?\\d+")) {
                    long l = Long.parseLong(w);
                    return l == (int) l ? (Object) (int) l : (Object) l;
                }
                return Double.valueOf(w);
            } catch (NumberFormatException e) {
                throw new JSONException("what is " + w);
            }
        }

        private String string() throws JSONException {
            StringBuilder b = new StringBuilder();
            for (i++; ; i++) {
                if (i >= s.length()) throw new JSONException("a text without an end");
                char c = s.charAt(i);
                if (c == '"') {
                    i++;
                    return b.toString();
                }
                if (c != '\\') {
                    b.append(c);
                    continue;
                }
                c = s.charAt(++i);
                if (c == 'u') {
                    b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                    i += 4;
                } else b.append(c == 'n' ? '\n' : c == 't' ? '\t' : c == 'r' ? '\r' : c);
            }
        }
    }
}
