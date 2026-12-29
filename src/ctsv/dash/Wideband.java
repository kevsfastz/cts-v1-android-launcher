package ctsv.dash;

/**
 * The air/fuel ratio from an aftermarket wideband gauge. Its 0 to 5 volt output is wired into an input the engine computer has
 * anyway, the one of the fuel tank pressure sensor or of the A/C pressure sensor, and the engine computer hands that voltage out.
 *
 * The line from volts to air/fuel is different for every maker. Each one here is from the maker's own manual, the link stands
 * above it, and it is the setting the gauge comes with. A gauge without such a page is not in the list; its owner types in two
 * points of his own. No Android in here, so the tests can play it.
 */
final class Wideband {
    private Wideband() {
    }

    static final class Gauge {
        /** id: what is kept in the settings */
        final String id, name;
        /** which output it is, when there are two, or what its owner should know, or "" */
        final String note;
        /** air/fuel = k x volts + c, between lo and hi volts */
        final double k, c, lo, hi;
        /** what it means when the voltage is under lo or over hi */
        final String under, over;

        private Gauge(String id, String name, String note, double k, double c, double lo, double hi, String under, String over) {
            this.id = id;
            this.name = name;
            this.note = note;
            this.k = k;
            this.c = c;
            this.lo = lo;
            this.hi = hi;
            this.under = under;
            this.over = over;
        }

        /**
         * So far it is still a reading: the gauge stands at the top of its scale in plain air, and the engine computer's steps are 0.02 volts.
         * Where the maker says that more is an error, only half a step.
         */
        double top() {
            return hi + (over.equals(ERROR) ? 0.01 : 0.05);
        }

        /** NaN while it is not ready or says that something is wrong. */
        double afr(double volts) {
            return says(volts).isEmpty() ? k * Math.min(volts, hi) + c : Double.NaN;
        }

        /** Why there is no number, or "". The same on every page. */
        String says(double volts) {
            return Double.isNaN(volts) ? "No signal" : volts < lo ? under : volts > top() ? over : "";
        }
    }

    static final String NOT_READY = "Not ready", ERROR = "Sensor error", OUT = "Out of range";

    static final Gauge[] ALL = {
            // documents.aemelectronics.com/techlibrary_30-0300_x-series_wideband_uego_afr_sensor_gauge.pdf, page 10: (2.3750 * volts) + 7.3125,
            // under 0.50 not ready, over 4.50 error. The same table: 30-0310 page 6, 30-0334 page 13, 30-0500 and 30-0534 page 11
            new Gauge("aem", "AEM X-Series", "30-0300, 30-0310, 30-0334, 30-0500, 30-0534", 2.375, 7.3125, 0.5, 4.5, NOT_READY, ERROR),
            // documents.aemelectronics.com/techlibrary_30-4900_wideband_failsafe_gauge.pdf, page 16, and techlibrary_30-4910.pdf, page 13: the same line
            new Gauge("aem_failsafe", "AEM Failsafe", "30-4900, 30-4910, 30-4911", 2.375, 7.3125, 0.5, 4.5, OUT, OUT),
            // documents.aemelectronics.com/techlibrary_30-5130_analog_wideband_uego_gauge_gasoline_afr.pdf, page 5: 0.5 volts 8.5, 4.5 volts 18.0
            new Gauge("aem_needle", "AEM with a needle", "30-5130", 2.375, 7.3125, 0.5, 4.5, OUT, OUT),
            // documents.aemelectronics.com/64fa707c21a65cf90802b55982b08abbdde8ee80.pdf, page 11, table 3, column P0: 0 volts 10.00, 2.5 volts 15.00, 4.25 volts 18.50
            new Gauge("aem_old", "AEM digital, older", "30-4110, with the switch on its back at P0", 2, 10, 0, 5, OUT, OUT),
            // innovatemotorsports.com/wp/content/uploads/2022/05/: MTX-L_Manual.pdf page 9, MTX-L-PLUS.pdf page 9, LC-2_Manual.pdf page 8, DLG-1_Manual.pdf page 5,
            // PSB1_Manual.pdf page 5: 0 volts 7.35, 5 volts 22.39. 0 volts while it warms up and on an error
            new Gauge("innovate", "Innovate MTX-L, LC-2, DLG-1, PSB-1", "The yellow wire", (22.39 - 7.35) / 5, 7.35, 0.05, 5, "Not ready or an error", OUT),
            // innovatemotorsports.com/wp/content/uploads/2022/05/LC-1_Manual.pdf, page 4: here the second output, the brown wire, has that line
            new Gauge("innovate_lc1", "Innovate LC-1", "The brown wire", (22.39 - 7.35) / 5, 7.35, 0, 5, OUT, OUT),
            // plxdevices.com/smafrmanual, page 1: 2 * voltage + 10. Without a warm sensor it gives 2.3 to 2.4 volts
            new Gauge("plx", "PLX SM-AFR", "Also with a DM-6 or DM-100. It shows about 14.7 while it warms up", 2, 10, 0, 5, OUT, OUT),
            // zeitronix.com/installation/Zt-3%20Instructions.pdf, page 1: 0 volts 9.6, 5 volts 19.6. Zt-2 from 2010: Zt-2_Model2010_Instructions.pdf, page 2
            new Gauge("zeitronix", "Zeitronix Zt-3, Zt-2", "Zt-2 from 2010 on, the white wire", 2, 9.6, 0, 5, OUT, OUT),
            // cdn.shopify.com/s/files/1/0189/1312/files/Spartan_Lambda_Controller_2_User_Manual.pdf, page 1, and Spartan_3_v2_User_Manual, page 1: 0 volts 10, 5 volts 20
            new Gauge("spartan", "14Point7 Spartan 2, Spartan 3", "", 2, 10, 0, 5, OUT, OUT),
            // bmotorsports.com/download/products/o2/AFR500v2_Manual.pdf, page 7: 9.00 + volts x 1.400; AFR500v3: the maker's own manual, page 13
            new Gauge("ballenger", "Ballenger AFR500v2, AFR500v3", "With its jumper as it comes, 9 to 16", 1.4, 9, 0, 5, OUT, OUT),
            // autometer.com/media/manual/2650-1465.pdf, page 2: 0 volts 10.0, 4 volts 17.0
            new Gauge("autometer_street", "AutoMeter 4379", "", 1.75, 10, 0, 4.05, OUT, OUT),
            // autometer.com/media/manual/2650-1469.pdf, page 2: 2 (volts) + 10, 0 to 4 volts
            new Gauge("autometer_needle", "AutoMeter 7171, with a needle", "", 2, 10, 0, 4.05, OUT, OUT),
            // glowshift.com/instructions/7-Color-Series/GS-702DL-WideBand-Datalogging-Gauge.pdf, page 3: (volts / 0.5) + 10
            new Gauge("glowshift", "GlowShift", "", 2, 10, 0, 5, OUT, OUT),
            // cdn.shopify.com/s/files/1/0310/8198/8236/files/60EVOWBPREM.pdf, page 3: 0 volts 10, 5 volts 20
            new Gauge("prosport", "Prosport Premium EVO", "", 2, 10, 0, 5, OUT, OUT),
            // dynojet.com/installguide/15-7024, page 10: (volts * 1.6) + 10
            new Gauge("dynojet", "Dynojet Wideband 2", "", 1.6, 10, 0, 5, OUT, OUT),
            // assets.sparkplugs.com/documents/NGK_90067_Manual.pdf, page 10: 0 volts 9.00, 5 volts 16.00
            new Gauge("ngk", "NGK AFRM 90067", "In its mode AF16, as it comes", 1.4, 9, 0, 5, OUT, OUT),
            // daytona-sensors.com/content/DS/Instr/111002-112001-112005-Reference-Guide.pdf, page 14: 2 x (volts + 5), under 0.20 volts while it warms up
            new Gauge("daytona", "Daytona Sensors WEGO", "", 2, 10, 0.2, 5, NOT_READY, OUT),
    };

    static final String OWN = "own";

    static Gauge find(String id) {
        for (Gauge g : ALL) if (g.id.equals(id)) return g;
        return null;
    }

    /** Two points from the manual of any other gauge. null when they make no line, or none that can be true. */
    static Gauge own(double volts1, double afr1, double volts2, double afr2) {
        double[] v = {volts1, volts2}, a = {afr1, afr2};
        for (int i = 0; i < 2; i++) if (!(v[i] >= 0 && v[i] <= 5 && a[i] >= 5 && a[i] <= 30)) return null;
        if (Math.abs(volts1 - volts2) < 0.5 || Math.abs(afr1 - afr2) < 0.5) return null;
        double k = (afr2 - afr1) / (volts2 - volts1);
        return new Gauge(OWN, "My own two points", "", k, afr1 - k * volts1, 0, 5, OUT, OUT);
    }

    /** What is asked for the voltage. ac: it is wired to the A/C pressure input, otherwise to the one of the fuel tank pressure. */
    static String ask(int year, boolean ac) {
        return ac ? "10 221144" : year >= 2006 ? FINE : "10 22114E";
    }

    /** The fuel tank pressure of the 2006 and 2007 engine: the same input as 22 114E, 100 times finer. */
    private static final String FINE = "10 220032";

    /** The volts in an answer, NaN when there are none. */
    static double volts(String ask, int[] data) {
        if (data == null) return Double.NaN;
        if (!ask.equals(FINE)) return data.length < 1 ? Double.NaN : (data[0] & 0xFF) * 5 / 255.0;
        if (data.length < 2) return Double.NaN;
        // The engine computer makes a pressure out of the volts: 13.995 mmHg at 0 volts, 0.18315 less for each of the 255 steps to 5 volts
        // (that is the formula of the 5.7 liter engine for the same sensor), and gives it in quarters of a pascal, as the public OBD
        // standard says. Checked on a 2006 with an AEM gauge: 4.49 volts by the coarse number, 4.494 by this one; and 0.22 against 0.227
        double raw = (short) ((data[0] & 0xFF) << 8 | data[1] & 0xFF), mmHg = raw * 0.25 * 0.00750062;
        return Math.max(0, Math.min(5, (13.995 - mmHg) / (0.18315 * 255 / 5)));
    }
}
