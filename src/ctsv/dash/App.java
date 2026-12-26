package ctsv.dash;

import android.app.Application;
import android.content.Context;
import android.util.Log;

/** The first thing of ours that runs, whatever Android starts the launcher for. */
public class App extends Application {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        try {
            LastRun.start(this);
        } catch (Throwable t) {
            Log.w(Ui.TAG, "last run", t);
        }
    }
}
