package android.text;

public interface InputFilter {
    class LengthFilter implements InputFilter {
        public final int n;
        public LengthFilter(int n) {
            this.n = n;
        }
    }
}
