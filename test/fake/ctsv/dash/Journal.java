package ctsv.dash;

final class Journal {
    /** a test that wants to read them puts a list here */
    static java.util.List<String> notes;

    static void note(String s) {
        if (notes != null) notes.add(s);
    }

    static void warn(String s) {
    }

    static void warn(String s, Throwable t) {
    }

    static void debug(String s) {
    }
}
