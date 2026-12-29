package ctsv.dash;

/**
 * Which engine is there, and over which wire it talks: 2006 and 2007 on the engine's own network (CAN, in the OBD port), 2004 and
 * 2005 as computer 10 on the body network. The year only says who is asked first; what the car answers counts.
 *
 * It is asked for its speed, which every engine computer has. The 2006 one also hears that on the body network, and says there that
 * it does not know such questions: recorded on 12/15/2026. So with a box alone the launcher knows that it needs the cable.
 *
 * Any thread. No Android in here.
 */
final class Engine {
    private Engine() {
    }

    static final int UNKNOWN = 0, CAN = 1, BODY = 2;
    static final String ASK = "10 22000C", ON_CAN = "7E0 22 00 0C", ON_BODY = "6C 10 F1 22 00 0C 01";
    static final String SILENT = "The engine computer does not answer. Is the key on?",
            CABLE = "The engine of this car is read over the OBD port. That needs the OBDLink cable.", ASKING = "Asking which engine this is.";

    /** as often as this it is asked on one network, and so long it is left alone after nobody answered */
    private static final int TRIES = 2;
    private static final long REST_MS = 5000L, LONG_MS = 60000L;

    /** the car's year as the VIN or the owner says it, 0 = not known */
    static volatile int year;
    private static int way, last, stage, tries;
    /** something can go over to the engine's own network: the cable, alone or next to a box */
    private static boolean reach;
    /** the engine computer was heard on the body network, and has nothing to say there */
    private static boolean refused;
    private static long restUntil;
    private static String why = "";

    /** A connection begins. reach: an adapter for the engine's own network is there. */
    static synchronized void fresh(boolean can) {
        reach = can;
        way = UNKNOWN;
        begin(0);
    }

    /** The second adapter came or went, next to one that hears the body. */
    static synchronized void reach(boolean can) {
        if (can == reach) return;
        reach = can;
        if (way != BODY) way = UNKNOWN;
        begin(0);
    }

    private static void begin(long rest) {
        stage = tries = 0;
        restUntil = rest;
        refused = false;
        if (rest == 0) why = "";
    }

    static synchronized int way() {
        return way;
    }

    static synchronized boolean reaches() {
        return reach;
    }

    private static volatile long wantedUntil;

    /** Somebody needs to know it for something else than a value, for the next few seconds. */
    static void want(long until) {
        wantedUntil = until;
    }

    static boolean wanted(long now) {
        return now < wantedUntil;
    }

    /** Why nothing can be asked of it, in words, or null. */
    static synchronized String not() {
        return way != UNKNOWN ? null : why.isEmpty() ? ASKING : why;
    }

    /** That is still being found out. */
    static synchronized boolean asking() {
        return way == UNKNOWN && why.isEmpty();
    }

    private static int order(int stage) {
        if (!reach) return stage == 0 ? BODY : UNKNOWN;
        int first = last != UNKNOWN ? last : year > 0 && year < 2006 ? BODY : CAN;
        return stage == 0 ? first : stage == 1 ? CAN + BODY - first : UNKNOWN;
    }

    /** What to ask now to find out, over an adapter that reaches the body network, the engine's own, or both; null = nothing. */
    static synchronized String probe(boolean body, boolean can, long now) {
        if (way != UNKNOWN || now < restUntil) return null;
        int o = order(stage);
        return o == CAN && can ? ON_CAN : o == BODY && body ? ON_BODY : null;
    }

    /** What came of it. */
    static synchronized void heard(boolean onCan, boolean answered, boolean no, long now) {
        int from = onCan ? CAN : BODY;
        // on its own network any answer is one: it is there
        if (answered || (no && onCan)) {
            if (way == from) return;
            way = last = from;
            why = "";
            Journal.note("engine: " + (onCan ? "on its own network (2006, 2007)" : "on the body network (2004, 2005)"));
            return;
        }
        if (way != UNKNOWN || order(stage) != from) return;
        refused |= no;
        if (!no && ++tries < TRIES) return;
        tries = 0;
        stage++;
        if (order(stage) != UNKNOWN) return;
        why = refused && !reach ? CABLE : SILENT;
        Journal.debug("engine: " + why);
        boolean was = refused;
        // it has said itself that it is another one: only a cable changes that
        begin(now + (refused && !reach ? LONG_MS : REST_MS));
        refused = was;
    }

    /** It has said nothing for a while although it is known: perhaps another adapter, or the key is off. Found out again. */
    static synchronized void doubt() {
        if (way == UNKNOWN) return;
        way = UNKNOWN;
        why = SILENT;
        begin(1);
    }
}
