package ctsv.dash;

import android.content.Context;

/** The five colors. */
final class Theme {
    final String key, name;

    final int acc, glow, deep;

    final int panelTop, panelBottom;

    private Theme(String key, String name, int acc, int glow, int deep, int panelTop, int panelBottom) {
        this.key = key;
        this.name = name;
        this.acc = acc;
        this.glow = glow;
        this.deep = deep;
        this.panelTop = panelTop;
        this.panelBottom = panelBottom;
    }

    static final Theme[] ALL = {
            new Theme("silver", "Platinum", 0xfff4f5f6, 0xffc3c8ce, 0xff555a61, 0xff767c84, 0xff42464c),
            new Theme("red", "V Red", 0xffff3b46, 0xffff2a36, 0xffb80f1c, 0xff961820, 0xff620810),
            new Theme("blue", "Ice Blue", 0xff45d2ff, 0xff1f6dff, 0xff0a2f9c, 0xff0a7a98, 0xff023c70),
            new Theme("violet", "Violet", 0xffcaa5ff, 0xff8b3dff, 0xff3c1796, 0xff683ec4, 0xff361a7e),
            new Theme("bronze", "Bronze", 0xffffbe73, 0xfff08a24, 0xff7c3c06, 0xffb06822, 0xff6e380a),
    };

    static Theme cur = ALL[0];

    static float panelK = 0.70f, ringK = 0.55f;

    static void load(Context c) {
        android.content.SharedPreferences sp = Prefs.of(c);
        String first = sp.getString("theme1", sp.getString("theme", "silver"));
        String k = sp.getString("theme" + Car.driver, first);
        cur = ALL[0];
        for (Theme t : ALL) if (t.key.equals(k)) cur = t;
    }

    static void set(Context c, Theme t) {
        cur = t;
        Prefs.of(c).edit().putString("theme" + Car.driver, t.key).apply();
    }
}
