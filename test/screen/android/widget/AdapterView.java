package android.widget;

public abstract class AdapterView<T> extends android.view.ViewGroup {
    public interface OnItemClickListener {
        void onItemClick(AdapterView<?> p, android.view.View v, int i, long id);
    }
    protected OnItemClickListener item;

    public AdapterView(android.content.Context c) {
        super(c);
    }

    public void setOnItemClickListener(OnItemClickListener l) {
        item = l;
    }
}
