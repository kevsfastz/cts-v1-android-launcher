package ctsv.dash;

/** What was written for the owner, by name. */
final class Keep {
    static final java.util.LinkedHashMap<String, String> files = new java.util.LinkedHashMap<String, String>();

    static final String LOG = "CTS-V-service.csv";

    static String saveLog() {
        return null;
    }

    static String table(String name, String all) {
        files.put(name, all);
        return null;
    }

    static String tableName(String wanted) {
        return wanted + ".csv";
    }

    /** the last part of a recording that went to the storage while it was running */
    static String soFar = "";

    static void soFar(String name, java.util.List<String> rows) {
        soFar = name + "\n" + Tape.text(rows);
    }
}
