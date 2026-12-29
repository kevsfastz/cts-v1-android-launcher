package ctsv.notify;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import android.util.Log;

/** The pairing code typed from the radio, and the key made from it. Kept in this app's own storage only. */
final class Pairing {
    private Pairing() {
    }

    private static SharedPreferences kept(Context c) {
        return c.getApplicationContext().getSharedPreferences("pairing", Context.MODE_PRIVATE);
    }

    static boolean done(Context c) {
        return kept(c).contains("code");
    }

    static void save(Context c, String code) {
        boolean other = !code.equals(kept(c).getString("code", null));
        kept(c).edit().putString("code", code).remove("key").apply();
        Server.pairing = null;
        Server.wrong = false;
        // a radio with the old code is out at once
        Listener l = Listener.live;
        if (l != null) l.server.dropAll();
        // another car, or another owner of this phone
        if (other) Radio.forgetCar();
        load(c);
    }

    /** Making the key takes a moment, so not on the caller's thread. */
    static void load(final Context c) {
        new Thread(() -> {
            SharedPreferences sp = kept(c);
            String code = sp.getString("code", null), key = sp.getString("key", null);
            if (code == null) return;
            try {
                // the code is kept with its key, so a key can never belong to another code
                byte[] made = key != null && key.startsWith(code + ":") ? Base64.decode(key.substring(code.length() + 1), Base64.NO_WRAP) : Wire.key(code);
                if (!code.equals(sp.getString("code", null))) return;
                sp.edit().putString("key", code + ":" + Base64.encodeToString(made, Base64.NO_WRAP)).apply();
                Server.pairing = made;
            } catch (Exception e) {
                Log.w(Server.TAG, "pairing: " + e);
            }
        }, "pairing").start();
    }
}
