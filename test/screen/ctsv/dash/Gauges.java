package ctsv.dash;

final class Gauges {
    static String num(float v) {
        return Integer.toString(Math.round(v));
    }

    static float ease(float dt, float tau) {
        return dt <= 0f ? 0f : 1f - (float) Math.exp(-dt / tau);
    }
}
