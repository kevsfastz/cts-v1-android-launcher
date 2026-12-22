package ctsv.dash;

import android.app.Activity;
import android.os.Bundle;

/**
 * Android starts this when the box is plugged in. It has no screen; it only wakes the reader. Being started this way is also
 * what gives the app the right to use the box without asking.
 */
public class UsbAttachActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        try {
            CarLink.nudge(getApplicationContext());
        } catch (RuntimeException ignored) {
        }
        finish();
    }
}
