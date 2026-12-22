package ctsv.dash;

final class Car {
    static final int TC_ON = 0, TC_OFF = 1, COMPETITIVE = 2, STABILITY_OFF = 3;
    static boolean moves;

    static boolean moving() {
        return moves;
    }
}
