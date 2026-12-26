package ctsv.dash;

/** What was written for the owner, by name. */
final class Keep {
    static final java.util.LinkedHashMap<String, String> files = new java.util.LinkedHashMap<String, String>();

    static String table(String name, String all) {
        files.put(name, all);
        return null;
    }
}
