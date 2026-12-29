package ctsv.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** "Stop" in the notification of the light show, so it can be stopped with the camera open. */
public class Stop extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Body.start(c);
        Radio.stopShow();
    }
}
