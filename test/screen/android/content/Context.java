package android.content;

public class Context {
    public static final String INPUT_METHOD_SERVICE = "input_method";
    private final android.content.res.AssetManager am = new android.content.res.AssetManager();

    public android.content.res.AssetManager getAssets() {
        return am;
    }

    public Context getApplicationContext() {
        return this;
    }

    public Object getSystemService(String n) {
        return n.equals(INPUT_METHOD_SERVICE) ? new android.view.inputmethod.InputMethodManager() : null;
    }
}
