package ctsv.dash;

import android.graphics.Canvas;
import android.view.View;
import android.widget.EditText;

/** The name of a page. The keyboard's Done saves it, and so does the way back. */
final class NameSheet extends GaugeSheet {
    private final String id;
    private final EditText field;
    /** as it stood there: a longer one from somewhere is only cut here, and stays as it is when he changes nothing */
    private final String was;

    NameSheet(final GaugePage g, String id) {
        super(g);
        this.id = id;
        View box = new View(a) {
            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                Gauge.pens().bar(c, 0f, 0f, 944f, 72f, 0x17ffffff);
                Gauge.pens().line.setStrokeWidth(1.6f);
                Gauge.pens().line.setColor(Theme.cur.acc);
                c.drawRect(0.8f, 0.8f, 943.2f, 71.2f, Gauge.pens().line);
            }
        };
        addView(box, Ui.at(40f, 104f, 944f, 72f));
        Runnable done = new Runnable() {
            @Override
            public void run() {
                keep();
                g.closeSheet(NameSheet.this);
            }
        };
        GaugeParts.Head.in(this, "Name this page", done);
        field = g.field(this, 64f, 104f, 896f, 72f, 36f, 300, 106, GaugePages.LETTERS, done);
        GaugePages.Page p = g.find(id);
        field.setText(p.name());
        field.setSelection(field.getText().length());
        was = field.getText().toString().trim();
        GaugeParts.text(this, "Up to 12 letters, so it fits in the row of pages.", 21f, 300, 106, GaugeParts.LINE, 40f, 212f, 900f);
    }

    @Override
    void shown() {
        g.look(null);
        g.showKeys(field);
    }

    /** An empty name is no name: the old one stays. */
    private void keep() {
        String t = field.getText().toString().trim();
        GaugePages.Page p = g.find(id);
        if (p == null || t.isEmpty() || t.equals(p.name()) || t.equals(was) && p.name().startsWith(was)) return;
        p.name(t);
        p.touch();
        g.save();
    }

    @Override
    boolean back() {
        keep();
        return false;
    }

    @Override
    void left() {
        // also when he leaves with the home button
        keep();
        g.hideKeys(this);
    }
}
