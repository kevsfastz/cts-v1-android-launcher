package ctsv.dash;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * After a sleep the radio's sound service is started afresh (see SteadyAudio), and that is a second or two without sound. Nobody notices
 * at the wake. But the launcher may only be started long after it, with music on: then it waits until nothing has played for five
 * seconds. One exception: a player that "plays" into a sound chip that lost its settings in the sleep is not heard at all, and only the
 * fresh start brings it back. That one is known by the sound output itself: it is open, and it does not get on. No Android in here.
 */
final class WakeSound {
    static final int FRESH = 0, LOOK = 1, WAIT = 2;
    static final long QUIET_MS = 5000L;

    private boolean looked, dead;
    private long quietSince = -1;

    /** What to do now. plays: something can be heard, or says so. LOOK comes once at most, and FRESH is the end. */
    int next(boolean plays, long now) {
        if (dead) return FRESH;
        if (!looked) {
            looked = plays;
            return plays ? LOOK : FRESH;
        }
        if (plays) quietSince = -1;
        else if (quietSince < 0) quietSince = now;
        return quietSince >= 0 && now - quietSince >= QUIET_MS ? FRESH : WAIT;
    }

    /** So long until it is worth asking again: music goes on for hours. */
    long again() {
        return quietSince >= 0 ? 1000L : 5000L;
    }

    /** What the looks at the outputs say, null = nobody could look. */
    void looked(String looks) {
        dead = dead(looks);
    }

    /** Every open output three times, a second apart: which one, since when it runs, and how far it is. "pcm0p 7268.171 4096". RootJob reads 200 characters. */
    static final String SCRIPT = "look() { for s in /proc/asound/card0/pcm*p/sub0/status; do T=$(grep trigger_time $s) || continue; T=${T%??????}; H=$(grep hw_ptr $s); P=${s#*card0/}\n"
            + "echo ${P%%/*} ${T##*: } ${H##*: }; done; }\n"
            + "echo look $(look; echo then; sleep 1; look; echo then; sleep 1; look) > $STATE";

    private static final Pattern ONE = Pattern.compile("(pcm\\d+p) (\\S+) (\\d+)");

    /** An output is open, and in no second any of them went on from where it was. One that begins anew all the time does not get on either. */
    static boolean dead(String looks) {
        if (looks == null) return false;
        String[] at = looks.split(" then ");
        if (at.length < 3) return false;
        Set<String> open = new HashSet<String>();
        for (int i = 0; i < at.length; i++) {
            Matcher m = ONE.matcher(at[i]);
            Set<String> now = new HashSet<String>();
            while (m.find()) {
                now.add(m.group(1));
                if (i == 0) continue;
                Matcher was = ONE.matcher(at[i - 1]);
                while (was.find()) if (was.group(1).equals(m.group(1)) && was.group(2).equals(m.group(2)) && !was.group(3).equals(m.group(3))) return false;
            }
            // only what was open all the time says something
            if (i == 0) open.addAll(now);
            else open.retainAll(now);
        }
        return !open.isEmpty();
    }
}
