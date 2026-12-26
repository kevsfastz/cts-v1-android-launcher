package ctsv.dash;

import android.widget.TextView;

/** Behind "More" on Track: the light waits for a warm engine, how a warning looks, and "Back to normal". */
final class TrackMoreSheet extends GaugeSheet {
    private final GaugeParts.Switch warm;
    private final LookSheet.Pictures looks;
    private final GaugeParts.Sure back;
    private final TextView cold;

    TrackMoreSheet(final GaugePage g) {
        super(g);
        GaugeParts.Head.in(this, "Track: more", close);
        GaugeParts.pill(a, this, "Done", 18f, 868f, 21f, 116f, 46f, close).set("Done", true);
        GaugeParts.label(this, "Wait until the engine is warm", 40f, 144f, 600f);
        cold = GaugeParts.note(this, "", 40f, 176f, 700f);
        warm = new GaugeParts.Switch(a, new Runnable() {
            @Override
            public void run() {
                TrackSet.warm(Prefs.of(a), warm().on);
                look();
            }
        });
        addView(warm, Ui.at(864f, 116f, 120f, 68f));
        GaugeParts.rule(this, 40f, 204f, 944f);
        GaugeParts.label(this, "Warning look", 40f, 276f, 400f);
        GaugeParts.note(this, "When a reading is in trouble", 40f, 308f, 440f);
        looks = new LookSheet.Pictures(this, 498f, 212f, 236f, 136f, 248f, 164f, 96f, 127f, Trouble.LOOKS, new String[]{"trouble_big.png", "trouble_card.png"}, new Widgets.Tap() {
            @Override
            public void on(int i) {
                TrackSet.look(Prefs.of(a), i);
                look();
            }
        });
        GaugeParts.rule(this, 40f, 356f, 944f);
        GaugeParts.label(this, "Back to normal", 40f, 410f, 400f);
        GaugeParts.note(this, "Shift at 6,200, Edges, amber, wait until warm, big gauge.", 40f, 442f, 730f);
        back = GaugeParts.Sure.in(this, "Back to normal", 784f, 388f, 200f, 56f, null, new Runnable() {
            @Override
            public void run() {
                TrackSet.back(Prefs.of(a));
                look();
            }
        });
    }

    private GaugeParts.Switch warm() {
        return warm;
    }

    @Override
    void shown() {
        look();
    }

    private void look() {
        boolean oil = g.values().find(GaugeValue.OIL_TEMP) != null;
        cold.setText("No shift light while the " + (oil ? "oil" : "coolant") + " is under " + Math.round(Units.temp(WarmUp.mark(oil ? WarmUp.OIL : WarmUp.COOLANT))) + Units.tempU() + ".");
        warm.set(ShiftLight.warm);
        looks.set(TrackSet.look);
        GaugeParts.can(back, !TrackSet.normal());
    }
}
