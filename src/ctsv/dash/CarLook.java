package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;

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

    static final int FIRST_YEAR = 2004, LAST_YEAR = 2007;
    static final int LONGEST = 40;

    static int color;
    /** 0 until it was chosen */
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
        if (there[i] == 0) there[i] = new File(dir(i), "spin/000.webp").exists() ? 1 : 2;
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
        year = sp.getInt("carYear", 0);
        if (year < FIRST_YEAR || year > LAST_YEAR) year = 0;
        line = sp.getString("carLine", Config.CAR_LINE);
        if (line.length() > LONGEST) line = line.substring(0, LONGEST);
    }

    static void setColor(Context c, int i) {
        color = i;
        Prefs.of(c).edit().putString("carColor", KEY[i]).apply();
    }

    /** The year fills in what the car left the factory with. */
    static void setYear(Context c, int y) {
        year = y;
        line = factory(y);
        Prefs.of(c).edit().putInt("carYear", y).putString("carLine", line).apply();
    }

    /** Anything the driver likes, for a car that is not stock any more. Nothing = the factory's again. */
    static void setLine(Context c, String s) {
        s = s.trim();
        line = s.length() > 0 ? s : year > 0 ? factory(year) : Config.CAR_LINE;
        Prefs.of(c).edit().putString("carLine", line).apply();
    }

    static String factory(int y) {
        return y + (y < 2006 ? ", 5.7 L LS6, 6-speed" : ", 6.0 L LS2, 6-speed");
    }

    /** The file with this name in the chosen color, or null when the app's own black one has to do. */
    static File file(String name) {
        if (color == 0) return null;
        File f = new File(dir(color), name);
        return f.exists() ? f : null;
    }

    static InputStream open(AssetManager am, String name) throws IOException {
        File f = file(name);
        return f == null ? am.open(name) : new FileInputStream(f);
    }
}
