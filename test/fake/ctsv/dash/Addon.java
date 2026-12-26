package ctsv.dash;

class Addon {
    static Addon get() {
        return new Addon();
    }

    void warnings() {
    }

    /** Two of its own, as the private folder has them. */
    String switches() {
        return "mineA mineB";
    }
}
