package android.content.res;

public class AssetManager {
    public static final java.util.concurrent.atomic.AtomicInteger opened = new java.util.concurrent.atomic.AtomicInteger();

    public java.io.InputStream open(String n) throws java.io.IOException {
        opened.incrementAndGet();
        return new java.io.FileInputStream(new java.io.File(System.getProperty("assets"), n));
    }
}
