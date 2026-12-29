package ctsv.dash;

/** The amplifier's settings as a driver might have them. */
final class Sound {
    static final String[] SET = {"8A 94 80 16 80 14", "8A 94 80 16 A0 5B", "8A 94 80 17 80 80", "8A 94 80 18 80 80",
            "8A 94 80 19 80 F0 80 80 80", "8A 94 80 A1 80 01 FF", "8A 94 80 24 80 00 FF", "88 96 80 10 FF 00", "8A 94 80 13 80 00"};

    static final String[] FIELDS = {"Normal", "Talk", "Driver", "Rear", "Spacious"};

    static String mute = SET[8];

    static String mute() {
        return mute;
    }

    static String[] all() {
        return SET;
    }

    static void sent() {
    }

    static String[] answer(int item) {
        return item == 0x16 ? new String[]{"8A 94 80 16 80 14"} : null;
    }
}
