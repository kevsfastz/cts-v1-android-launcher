package ctsv.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The phone's alarm a minute after the drive: it also comes when Android has stopped the app meanwhile. */
public class Later extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Body.start(c);
        Radio.overdue();
    }
}
