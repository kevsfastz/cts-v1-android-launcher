package ctsv.dash;

import android.app.Notification;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Android only shows an app what is playing if it is allowed to read notifications, so this service has to exist. It does not
 * read them, except to press Exit on Google Maps when the map page asks for it.
 */
public class NowPlayingService extends NotificationListenerService {
    static Runnable onReady;

    private static NowPlayingService live;

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            CarLink.nudge(getApplicationContext());
        } catch (RuntimeException e) {
            Journal.warn("c2: " + e);
        }
    }

    @Override
    public void onListenerConnected() {
        live = this;
        final Runnable r = onReady;
        if (r != null) new Handler(Looper.getMainLooper()).post(r);
    }

    @Override
    public void onListenerDisconnected() {
        live = null;
    }

    static boolean exitGoogleNav() {
        NowPlayingService svc = live;
        if (svc == null) return false;
        try {
            for (StatusBarNotification sbn : svc.getActiveNotifications()) {
                if (!"com.google.android.apps.maps".equals(sbn.getPackageName())) continue;
                Notification.Action[] actions = sbn.getNotification().actions;
                if (actions == null) continue;
                for (Notification.Action a : actions) {
                    if (a.title != null && a.title.toString().toLowerCase(java.util.Locale.US).contains("exit") && a.actionIntent != null) {
                        a.actionIntent.send();
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            Journal.warn("exit google nav: " + e);
        }
        return false;
    }
}
