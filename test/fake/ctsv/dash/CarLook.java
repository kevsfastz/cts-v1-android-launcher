package ctsv.dash;

/** The names are those of the real one: test.py compares them. */
final class CarLook {
    static final String[] KEY = {"", "platinum", "redline", "stealth", "infrared", "thunder", "white", "blue"};
    static final String[] NAME = {"Black Raven", "Light Platinum", "Red Line", "Stealth Gray", "Infrared", "Thunder Gray", "White Diamond", "Blue"};
    static final int FIRST_YEAR = ThisCar.FIRST, LAST_YEAR = ThisCar.LAST;
    static int color, year = 2006;
    static String line = "2006, 6.0 L LS2, 6-speed";
    static java.io.File home;

    static boolean have(int i) {
        return i < 3;
    }

    static void setColor(android.content.Context c, int i) {
        color = i;
    }

    static void setYear(android.content.Context c, int y) {
        ThisCar.choose(year = y);
    }

    static void automatic(android.content.Context c) {
        ThisCar.choose(0);
    }
}
