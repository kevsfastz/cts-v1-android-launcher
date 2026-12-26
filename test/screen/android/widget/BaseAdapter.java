package android.widget;

public abstract class BaseAdapter {
    AbsListView of;
    public abstract int getCount();
    public abstract Object getItem(int i);
    public abstract long getItemId(int i);
    public abstract android.view.View getView(int i, android.view.View old, android.view.ViewGroup p);

    public void notifyDataSetChanged() {
        if (of != null) of.fill();
    }
}
