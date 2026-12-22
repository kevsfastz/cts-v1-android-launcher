package ctsv.dash;

import java.util.Locale;

/** Miles or kilometers. Everything is kept in miles, gallons, psi and Fahrenheit, and only changed for the screen. */
final class Units {
    private Units() {
    }

    static boolean metric;

    static float temp(float f) {
        return metric ? (f - 32f) * 5f / 9f : f;
    }

    static float dist(float mi) {
        return metric ? mi * 1.609344f : mi;
    }

    static float speed(float mph) {
        return metric ? mph * 1.609344f : mph;
    }

    static float econ(float mpg) {
        return metric ? (mpg > 0.05f ? 235.215f / mpg : Float.NaN) : mpg;
    }

    static float press(float psi) {
        return metric ? psi * 6.89476f : psi;
    }

    static float vol(float gal) {
        return metric ? gal * 3.78541f : gal;
    }

    static String tempU() {
        return metric ? "°C" : "°F";
    }

    static String distU() {
        return metric ? "km" : "mi";
    }

    static String speedU() {
        return metric ? "km/h" : "mph";
    }

    static String econU() {
        return metric ? "L/100 km" : "mpg";
    }

    static String pressU() {
        return metric ? "kPa" : "psi";
    }

    static String volU() {
        return metric ? "L" : "gal";
    }

    static String fmt(float v, String format) {
        return Float.isNaN(v) ? "--" : String.format(Locale.US, format, v);
    }
}
