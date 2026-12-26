package android.graphics;

import java.awt.geom.AffineTransform;

/** Java knows only the plain letters of the launcher's font: the wide and the heavy ones are stretched, so a text is about as wide as on the radio. */
public class Typeface {
    public static final Typeface DEFAULT = new Typeface(400, 100);
    private static java.awt.Font plain;
    private final float wide;

    private Typeface(int wght, int wdth) {
        wide = wdth / 100f * (1f + (wght - 400) * 0.0002f);
    }

    java.awt.Font size(float s) {
        if (plain == null) {
            try {
                plain = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.File(System.getProperty("assets"), "saira.ttf"));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
        return plain.deriveFont(s).deriveFont(AffineTransform.getScaleInstance(wide, 1));
    }

    public static class Builder {
        private int wght = 400, wdth = 100;

        public Builder(android.content.res.AssetManager a, String name) {
        }

        public Builder setFontVariationSettings(String s) {
            String[] n = s.replaceAll("[^0-9,]", "").split(",");
            wght = Integer.parseInt(n[0]);
            wdth = Integer.parseInt(n[1]);
            return this;
        }

        public Typeface build() {
            return new Typeface(wght, wdth);
        }
    }
}
