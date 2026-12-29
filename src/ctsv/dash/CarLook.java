package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.graphics.RectF;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Whose car the launcher shows: the color of the pictures and the line under the name. The black pictures are part of
 * the app, every other color is a folder of its own with the same names (CarPack). Only the chosen one is ever read.
 */
final class CarLook {
    private CarLook() {
    }

    /** GM's names. The first six are what the 2004 to 2007 CTS-V came in. Extras: the white of the other CTS models, and a blue. */
    static final String[] NAME = {"Black Raven", "Light Platinum", "Red Line", "Stealth Gray", "Infrared", "Thunder Gray", "White Diamond", "Blue"};
    static final String[] KEY = {"", "platinum", "redline", "stealth", "infrared", "thunder", "white", "blue"};

    static final int FIRST_YEAR = ThisCar.FIRST, LAST_YEAR = ThisCar.LAST;
    static final int LONGEST = 40;

    static int color;
    /** 0 until it was chosen or the car has said it */
    static int year;
    static String line = Config.CAR_LINE;

    /** where the other colors are kept: readable before Android has unlocked the user */
    static File home;

    static File dir(int i) {
        return new File(home, "car-" + KEY[i]);
    }

    /** 0 = not looked yet, 1 = there, 2 = not there: the picker asks with every picture it draws */
    private static final int[] there = new int[KEY.length];

    static boolean have(int i) {
        if (i == 0) return true;
        if (there[i] == 0) there[i] = new File(dir(i), "spin/000.webp").length() > 0 ? 1 : 2;
        return there[i] == 1;
    }

    /** Something was put there or taken away. */
    static void lookAgain(int i) {
        there[i] = 0;
    }

    static void load(Context c) {
        home = c.getApplicationContext().createDeviceProtectedStorageContext().getFilesDir();
        SharedPreferences sp = Prefs.of(c);
        String key = sp.getString("carColor", "");
        color = 0;
        for (int i = 0; i < KEY.length; i++) if (KEY[i].equals(key) && have(i)) color = i;
        final SharedPreferences settings = sp;
        look(settings);
        ThisCar.onChange = new Runnable() {
            @Override
            public void run() {
                look(settings);
                if (onChange != null) onChange.run();
            }
        };
    }

    /** The year is another one, perhaps because the car has just said it: whoever shows it. */
    static Runnable onChange;

    private static void look(SharedPreferences sp) {
        year = ThisCar.year();
        line = sp.getString("carLine", "");
        if (line.isEmpty()) line = year > 0 ? factory(year) : Config.CAR_LINE;
        if (line.length() > LONGEST) line = line.substring(0, LONGEST);
    }

    static void setColor(Context c, int i) {
        color = i;
        Prefs.of(c).edit().putString("carColor", KEY[i]).apply();
    }

    /** The year fills in what the car left the factory with. */
    static void setYear(Context c, int y) {
        Prefs.of(c).edit().putString("carLine", factory(y)).apply();
        ThisCar.choose(y);
    }

    /** The car says its year itself. What stood under the name because of the one he had picked goes with it, his own words don't. */
    static void automatic(Context c) {
        if (year > 0 && line.equals(factory(year))) Prefs.of(c).edit().remove("carLine").apply();
        ThisCar.letCarSay();
    }

    /** Anything the driver likes, for a car that is not stock any more. Nothing = the factory's again. */
    static void setLine(Context c, String s) {
        s = s.trim();
        // nothing is not written down: then the line goes with the year, also when the car says that later
        Prefs.of(c).edit().putString("carLine", s.length() > 0 ? s : null).apply();
        look(Prefs.of(c));
    }

    static String factory(int y) {
        return ThisCar.factory(y);
    }

    /** The file with this name in the chosen color, or null when the app's own black one has to do. */
    static File file(String name) {
        if (color == 0) return null;
        File f = new File(dir(color), name);
        return f.length() > 0 ? f : null;
    }

    /**
     * Where a turning picture goes that has to match the black one to the pixel. Those of the packs named colors-1 were made on a
     * smaller page (1640 x 898, the black ones 1768 x 978), so without this their car is larger and stands somewhere else.
     */
    static void place(RectF r, float x, float y, float w, float h) {
        if (color == 0) r.set(x, y, x + w, y + h);
        else r.set(x + w * 65f / 1768f, y + h / 978f, x + w * 1705f / 1768f, y + h * 899f / 978f);
    }

    static InputStream open(AssetManager am, String name) throws IOException {
        File f = file(name);
        return f == null ? am.open(name) : new FileInputStream(f);
    }
}
