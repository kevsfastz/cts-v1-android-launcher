package android.widget;

public class GridView extends AbsListView {
    public static final int NO_STRETCH = 0;

    public GridView(android.content.Context c) {
        super(c);
    }

    public void setStretchMode(int m) {
    }

    public void setVerticalSpacing(int g) {
        gapY = g;
    }

    public void setHorizontalSpacing(int g) {
        gapX = g;
    }

    public void setNumColumns(int n) {
        cols = n;
    }

    public void setColumnWidth(int w) {
    }
}
