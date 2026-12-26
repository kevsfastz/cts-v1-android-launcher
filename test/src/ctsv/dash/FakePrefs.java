package ctsv.dash;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** A settings file as Android has it: a wrong kind is an error there, and is one here. */
final class FakePrefs implements SharedPreferences {
    final HashMap<String, Object> m = new HashMap<String, Object>();
    /** how often something was written: it goes to the radio's storage each time */
    int writes;
    /** the radio's storage is full: nothing that is written now is there after the next start */
    boolean full;
    private final HashMap<String, Object> before = new HashMap<String, Object>();

    /** What a new start finds. */
    FakePrefs afterStart() {
        FakePrefs p = new FakePrefs(m);
        for (Map.Entry<String, Object> e : before.entrySet()) {
            if (e.getValue() == null) p.m.remove(e.getKey());
            else p.m.put(e.getKey(), e.getValue());
        }
        return p;
    }

    FakePrefs() {
    }

    FakePrefs(Map<String, ?> all) {
        m.putAll(all);
    }

    @Override
    public Map<String, ?> getAll() {
        return new HashMap<String, Object>(m);
    }

    private Object get(String k, Object d, Class<?> kind) {
        Object v = m.get(k);
        return v == null ? d : kind.cast(v);
    }

    @Override
    public String getString(String k, String d) {
        return (String) get(k, d, String.class);
    }

    @Override
    public Set<String> getStringSet(String k, Set<String> d) {
        throw new IllegalStateException("the launcher has none of these");
    }

    @Override
    public int getInt(String k, int d) {
        return (Integer) get(k, d, Integer.class);
    }

    @Override
    public long getLong(String k, long d) {
        return (Long) get(k, d, Long.class);
    }

    @Override
    public float getFloat(String k, float d) {
        return (Float) get(k, d, Float.class);
    }

    @Override
    public boolean getBoolean(String k, boolean d) {
        return (Boolean) get(k, d, Boolean.class);
    }

    @Override
    public boolean contains(String k) {
        return m.containsKey(k);
    }

    @Override
    public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
    }

    @Override
    public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
    }

    @Override
    public Editor edit() {
        final HashMap<String, Object> to = new HashMap<String, Object>();
        return new Editor() {
            private Editor put(String k, Object v) {
                to.put(k, v);
                return this;
            }

            @Override
            public Editor putString(String k, String v) {
                return put(k, v);
            }

            @Override
            public Editor putStringSet(String k, Set<String> v) {
                throw new IllegalStateException("the launcher has none of these");
            }

            @Override
            public Editor putInt(String k, int v) {
                return put(k, v);
            }

            @Override
            public Editor putLong(String k, long v) {
                return put(k, v);
            }

            @Override
            public Editor putFloat(String k, float v) {
                return put(k, v);
            }

            @Override
            public Editor putBoolean(String k, boolean v) {
                return put(k, v);
            }

            @Override
            public Editor remove(String k) {
                return put(k, null);
            }

            @Override
            public Editor clear() {
                throw new IllegalStateException("nobody may do that");
            }

            @Override
            public boolean commit() {
                writes++;
                for (Map.Entry<String, Object> e : to.entrySet()) {
                    if (full && !before.containsKey(e.getKey())) before.put(e.getKey(), m.get(e.getKey()));
                    if (e.getValue() == null) m.remove(e.getKey());
                    else m.put(e.getKey(), e.getValue());
                }
                // Android writes all of it each time
                if (!full) before.clear();
                return !full;
            }

            @Override
            public void apply() {
                commit();
            }
        };
    }
}
