package android.widget;

public class ListView extends AbsListView {
    public ListView(android.content.Context c) {
        super(c);
    }

    public void setDivider(Object o) {
    }

    public void setDividerHeight(int h) {
        gapY = h;
    }
}
