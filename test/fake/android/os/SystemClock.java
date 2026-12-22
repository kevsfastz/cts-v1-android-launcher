package android.os;

/** Time stands still unless the test moves it. */
public final class SystemClock {
    public static long now = 1000000;

    public static long elapsedRealtime() {
        return now;
    }

    public static long uptimeMillis() {
        return now;
    }
}
