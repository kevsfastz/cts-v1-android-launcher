package ctsv.notify;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** The app's only screen: four steps to set it up, each with a tick once it is done, and how the link is doing. */
public class MainActivity extends Activity {
    private static final String[] ASK = {Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.CALL_PHONE};

    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView state, step1, step2, step3, step4;
    private EditText code;
    private LinearLayout page;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int side = dp(20);
        page.setPadding(side, dp(48), side, side);
        text("CTS-V Notify", 26, 0);
        text("Shows this phone's notifications on the car's radio while both are on the same Wi-Fi, usually this phone's hotspot. "
                + "The messages go straight to the radio, encrypted, and nowhere else. The radio keeps today's.", 15, 8);
        state = text("", 17, 20);

        step1 = text("", 18, 24);
        text("On the radio: Settings, System, Phone, Options. Type the code you see there.", 14, 2);
        code = new EditText(this);
        code.setHint("ABCD-EFGH-JKLM");
        code.setSingleLine();
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        page.addView(code);
        button("Save the code", v -> pair());

        step2 = text("", 18, 24);
        text("Turn on CTS-V Notify in the list that opens.", 14, 2);
        button("Notification access", v -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        step3 = text("", 18, 24);
        text("Microphone turns what you say in the car into words. Contacts finds your favorites. Audio lets the radio play each app's own sound. "
                + "Phone lets you call back from the radio.", 14, 2);
        button("Permissions", v -> requestPermissions(ASK, 1));

        step4 = text("", 18, 24);
        text("Otherwise the phone may stop this app while it is in your pocket.", 14, 2);
        button("Let it run", v -> open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String t, int size, int above) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setPadding(0, dp(above), 0, dp(4));
        page.addView(v);
        return v;
    }

    private void button(String t, android.view.View.OnClickListener tap) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(tap);
        page.addView(b);
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            Toast.makeText(this, "This phone has no such page. Look in its settings.", Toast.LENGTH_LONG).show();
        }
    }

    private void pair() {
        String clean = Wire.clean(code.getText().toString());
        if (clean == null) {
            Toast.makeText(this, "The code has 12 letters and numbers. There is no O, I, 0 or 1 in it.", Toast.LENGTH_LONG).show();
            return;
        }
        Pairing.save(this, clean);
        code.setText("");
        code.clearFocus();
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(code.getWindowToken(), 0);
        Toast.makeText(this, "Saved. The radio connects within a few seconds.", Toast.LENGTH_LONG).show();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        h.post(tick);
    }

    @Override
    protected void onPause() {
        h.removeCallbacks(tick);
        super.onPause();
    }

    private static void step(TextView v, String what, boolean done) {
        v.setText((done ? "\u2713  " : "\u25CB  ") + what);
    }

    private void refresh() {
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean access = on != null && on.contains(new ComponentName(this, Listener.class).flattenToString()), all = true;
        for (String p : ASK) all &= checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
        step(step1, "1. Pairing code", Pairing.done(this));
        step(step2, "2. Notification access", access);
        step(step3, "3. Permissions", all);
        step(step4, "4. Keep it running", ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName()));
        state.setText(!access ? "Not running: do step 2" : !Pairing.done(this) ? "Not paired: do step 1" : Listener.live == null ? "Not running" : Server.status);
    }
}
