package org.json;

import java.util.ArrayList;

/** Android's own is not in the SDK's jar: as much of it as the two apps use. */
public class JSONArray {
    final ArrayList<Object> l = new ArrayList<Object>();

    public JSONArray() {
    }

    public JSONArray(java.util.Collection<?> c) {
        l.addAll(c);
    }

    public JSONArray(String s) throws JSONException {
        Object o = new JSONObject.Reader(s).all();
        if (!(o instanceof JSONArray)) throw new JSONException("not a list");
        l.addAll(((JSONArray) o).l);
    }

    public JSONArray put(Object o) {
        l.add(o);
        return this;
    }

    public JSONArray put(int v) {
        return put((Object) v);
    }

    public int length() {
        return l.size();
    }

    public Object opt(int i) {
        return i < 0 || i >= l.size() ? null : l.get(i);
    }

    public String optString(int i) {
        Object o = opt(i);
        return o == null ? "" : o.toString();
    }

    public JSONObject optJSONObject(int i) {
        Object o = opt(i);
        return o instanceof JSONObject ? (JSONObject) o : null;
    }

    public JSONObject getJSONObject(int i) throws JSONException {
        JSONObject o = optJSONObject(i);
        if (o == null) throw new JSONException("no object at " + i);
        return o;
    }

    public String getString(int i) throws JSONException {
        Object o = opt(i);
        if (o == null) throw new JSONException("nothing at " + i);
        return o.toString();
    }

    @Override
    public String toString() {
        StringBuilder b = new StringBuilder("[");
        for (Object o : l) b.append(b.length() > 1 ? "," : "").append(JSONObject.text(o));
        return b.append("]").toString();
    }
}
