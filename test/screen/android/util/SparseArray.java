package android.util;

public class SparseArray<E> {
    private final java.util.HashMap<Integer, E> m = new java.util.HashMap<>();

    public E get(int k) {
        return m.get(k);
    }

    public void put(int k, E v) {
        m.put(k, v);
    }
}
