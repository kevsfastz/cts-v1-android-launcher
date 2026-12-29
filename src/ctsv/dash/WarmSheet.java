package ctsv.dash;

import android.view.View;

/** Edit on Warm-up: from where each of the three counts as warm. */
final class WarmSheet extends GaugeSheet {
    private final String id;
    private final GaugeParts.Stepper[] at = new GaugeParts.Stepper[3];
    private final Widgets.Pill back;

    WarmSheet(final GaugePage g, final String id) {
        super(g);
        this.id = id;
        GaugeParts.text(this, "My gauges", 24f, 250, 118, 0xfff2f3f4, 40f, 48.3f, 300f);
        GaugeParts.pill(a, this, "Pages", 18f, 740f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                g.openSheet(new PagesSheet(g, id));
            }
        });
        GaugeParts.pill(a, this, "Done", 18f, 868f, 21f, 116f, 46f, close).set("Done", true);
        int row = 0;
        for (int i = 0; i < 3; i++) {
            if (g.values().find(WarmUp.VALUE[i]) == null) continue;
            final int k = i;
            float top = 104f + 92f * row++;
            GaugeParts.label(this, WarmUp.NAME[i], 40f, top + 56f, 400f);
            at[i] = GaugeParts.Stepper.in(this, 624f, top + 48f, 360f, 72f, 60f, 250, 0f, new GaugeParts.Steps() {
                @Override
                public void by(int n) {
                    WarmUp.step(Prefs.of(a), k, n);
                    look();
                }
            });
            GaugeParts.rule(this, 40f, top + 91f, 944f);
        }
        GaugeParts.text(this, "Warm-up: the car is ready when " + (row == 3 ? "all three are" : "both are") + " this warm.", 21f, 300, 106, GaugeParts.LINE, 40f, 85.8f, 690f);
        GaugeParts.label(this, "Back to normal", 40f, 430f, 400f);
        String t = "";
        for (int i = 0; i < 3; i++) if (at[i] != null) t += (t.isEmpty() ? WarmUp.NAME[i] : ", " + WarmUp.NAME[i].toLowerCase(java.util.Locale.US)) + " " + Math.round(Units.temp(WarmUp.NORMAL[i]));
        GaugeParts.note(this, t + " " + Units.tempU() + ".", 40f, 462f, 700f);
        back = GaugeParts.pill(a, this, "Back to normal", 20f, 784f, 408f, 200f, 56f, new Runnable() {
            @Override
            public void run() {
                WarmUp.back(Prefs.of(a));
                look();
            }
        });
    }

    @Override
    boolean edits(String id) {
        return id.equals(this.id);
    }

    @Override
    void shown() {
        g.look(g.find(id));
        look();
    }

    @Override
    void left() {
        g.forget();
    }

    private void look() {
        for (int i = 0; i < 3; i++) if (at[i] != null) at[i].set(String.valueOf(Math.round(Units.temp(WarmUp.mark(i)))), Units.tempU());
        GaugeParts.can(back, !WarmUp.normal());
    }
}
