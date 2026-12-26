package ctsv.dash;

/** The words of the radio's helper, and of the commands it runs for us. No Android in here. */
final class HelperSays {
    private HelperSays() {
    }

    /**
     * What a command complained about, as it may stand in the journal: the first line of it, and only its words. A path, a number, a
     * setting's value or a name in quotes could be anybody's.
     */
    static String plain(String err) {
        String s = err.trim();
        int end = s.indexOf('\n');
        if (end >= 0) s = s.substring(0, end);
        StringBuilder b = new StringBuilder();
        // an apostrophe in a word opens nothing
        for (String w : s.replaceAll("\"[^\"]*\"?|(?<![A-Za-z])'[^']*'?|=\\s*\\S*", " ... ").split("\\s+")) {
            boolean word = w.matches("[A-Za-z][A-Za-z'-]{0,23}[.,:;]?");
            if (w.isEmpty() || !word && b.toString().endsWith("... ")) continue;
            b.append(word ? w : "...").append(' ');
            if (b.length() > 90) break;
        }
        return b.toString().trim();
    }

    /** What the helper has written down for this question and no other: "<question>-<user>", or "". */
    static String echo(String got, int question) {
        String own = question + "-";
        return got.startsWith(own) ? got.substring(own.length()).trim() : "";
    }
}
