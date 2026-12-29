package ctsv.dash;

/** What is said on many pages, in one way everywhere. The phone app knows these words too (its Words.java), and those of older versions. */
final class Same {
    private Same() {
    }

    static final String PARKED = "Only while you're parked.", NO_CAR = "The car isn't connected. Check the cable and turn the key on.",
            /** the same where only a few words fit: in the row of a list */
            NO_CAR_SHORT = "Car not connected", NOT_ALLOWED = "This radio does not allow it.",
            NO_ANSWER = "No answer. Turn the key on and try again.", NO_ANSWER_ON = "No answer. Try again.", CLOCK = "The radio's clock is wrong.";

    /** The car is awake and can be asked: then it is not the key. */
    static String noAnswer() {
        return Sender.sendNot() == null ? NO_ANSWER_ON : NO_ANSWER;
    }

    static boolean isNoAnswer(String s) {
        return s.equals(NO_ANSWER) || s.equals(NO_ANSWER_ON);
    }

    /** Why nothing comes from the internet. With a date years back every server is refused: its papers are not valid yet. */
    static String noNet() {
        return Today.known() ? "Check the radio's internet and try again." : CLOCK + " Set it and try again.";
    }
}
