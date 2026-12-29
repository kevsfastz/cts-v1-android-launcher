package ctsv.dash;

final class PhoneLink {
    static volatile String status = "Looking";
    static volatile android.content.Context appCtx;

    static boolean connected() {
        return false;
    }

    static boolean send(org.json.JSONObject o) {
        return false;
    }

    static android.graphics.Bitmap icon(String pkg) {
        return null;
    }
}
