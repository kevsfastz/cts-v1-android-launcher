package ctsv.dash;

import java.util.HashMap;
import java.util.HashSet;

/**
 * Every question the launcher may ask one of the car's computers for a value, and how it goes over the wire. A question is one
 * string: computer, service and number, "10 22000C" or "28 2A0121" or "40 3C82". The engine computer is always 10, whatever wire
 * it is on. What is not in here is never asked, wherever it comes from.
 *
 * Where the numbers come from: the Tech 2's own tables for this car. The engine numbers of 2006 were asked in the car on
 * 12/25/2026 (all 182 that were tried answered), and 75 of the 77 packets of the body computers. The ones only a 2007 has, and
 * all of the 5.7 engine of 2004 and 2005, were never asked by us.
 *
 * Never on this list: the VIN, serial numbers, and the airbag computer, which is only asked for its trouble codes.
 */
final class AskList {
    private AskList() {
    }

    /** the engine of 2006 and 2007, by how many bytes the answer has */
    private static final String ONE = "0004 0005 0006 0007 0008 0009 000A 000B 000D 000E 000F 0011 002E 002F 0030 0033 0045 0046 0047 0049 004A 004C "
            + "0052 1121 1122 1123 1124 1125 1126 1127 1128 1129 1130 1131 1133 1134 1141 1144 1145 1146 1148 1149 114D 114E "
            + "1154 1155 1157 1158 115C 115D 115E 115F 116F 1175 1190 119C 11A6 11C9 11EA 11EB 11EC 11ED 1200 1205 1206 1207 "
            + "1208 122A 1232 1233 12AB 12B0 12B4 12B5 12B7 12B8 12B9 12BA 12BC 12BD 12D9 12EE 12F0 1310 1311 1312 1315 1316 "
            + "1317 1318 1319 131A 131B 131C 1338 135F 1360 1367 1369 136B 136C 136D 13AF 13B1 13B2 13C6 13C7 13C8 13E1 13EA "
            + "1400 1401 1402 1403 1404 1405 1406 1407 1408 1409 140A 140B 140C 140D 140E 140F 1410 1412 1413 1414 141D 141E "
            + "146A 146B 146C 146D 1470 1478 1479 147F 1480 148C 148D 1503 150C 150D 150E 150F 1510 1511 151F 1520 1521 1522 "
            + "1539 153A 153B 153C 153E 1551 1552 1553 1554 1555 1556 1557 1558 1559 155A 155B 155C 155D 1564 1565 1566 1567 "
            + "1568 1569 156C 1570 1571 1572 1573 1574 1575 1641 166B 1676 1677 168E 1692 1696 1940 2000 2001 2002 2003 2004 "
            + "2005 2006 2007 200B 200C 200D 201B 201C 201E 201F 2022 2024 2026 2027 2029 204D 2066 206C 206D 206E 2070 20D2 "
            + "20D3 20D4";
    private static final String TWO = "000C 0010 0014 0015 0018 0019 001F 0032 003C 003D 0042 0043 0044 11A1 11AC 11F8 11F9 11FA 11FB 1201 1202 1203 "
            + "1204 1234 12B1 12C3 12C4 12DA 131D 131E 131F 132A 1354 1355 13B5 1420 1421 1481 1482 1484 1485 156A 157A 1582 "
            + "1652 1942 1A2D 200E 200F 2010 2013 2014 2015 2016 2017 2018 2019 201A 2020 2023 2025 204C";
    private static final String FOUR = "0041";
    /** only a 2007 has these, and how long their answers are is not known */
    private static final String ONLY_2007 = "0001 0051 12FF 1300 1502 152C 162B 163F 169B 195D 2011 2012 201D 2049 2050 2810 2856 2857";
    /** the 5.7 engine of 2004 and 2005 */
    private static final String LS6 = "0004 0005 0006 0007 0008 0009 000B 000C 000D 000E 000F 0010 1100 1101 1102 1103 1104 1105 1106 1113 1115 1116 "
            + "1118 1141 1142 1144 1145 1146 1148 1149 114D 114E 1155 115C 116F 1170 1190 1192 119D 119E 119F 11A1 11A6 11EA "
            + "11EB 11EC 11ED 11F8 11F9 11FA 11FB 1201 1202 1203 1204 1205 1206 1207 1208 120A 120B 120C 122A 1232 1233 1234 "
            + "123A 1250 125A 125B 12B0 12B1 12B4 12B5 12B6 12B7 12B8 12B9 12BA 12BB 12BC 12BD 12E3 12EE 1315 1316 1317 1318 "
            + "1319 131A 131B 131C 131D 131E 131F 132A 132B 132C 1336 1337 1338 1481 1482 1484 1485 1922 1940";

    /** the packets of the body computers (service 2A, sent once). Their packets 04 and 05 hold serial numbers and are not asked */
    private static final String[] PACKETS = {"28 20 21 30 31 32 34 40 41 42 51 52 53 54 60", "40 01 02 03 06 10 11 13 1A 1D 1E", "42 01 02 03 06 10 13 14", "60 06 10 11 14",
            "80 01 02 03 06 11 12 13 14 15 17 19 20 22 23 24", "81 01 02 03 06 10 11 12 14", "86 01 02 06 10 18 19 1A", "87 01 02 03 06 10 12 13 14", "89 FD FE", "97 11 13",
            "99 01 02 03 06 10 11 12 13 14 15 16 18 19", "A0 01 03 06 10 11 13 14", "A1 01 03 06 10 11 13 14", "A2 01 03 06 10 11 13 14", "A3 01 03 06 10 11 13 14", "A4 01 02 03 06 10",
            "A6 01 06 10 11 13 14 15 16 18 1A", "C0 01 02 03 06 10 11 12 13 14"};
    /** the blocks with the car's options (service 3C), and the tire sensors' (86). Blocks 01 to 03 of 40 are the VIN: never */
    private static final String[] BLOCKS = {"40 80 82 83", "42 80 8A 8B", "80 80 81 83 93 95 96 AE", "86 80 9C 9D", "97 56 5B", "A0 80", "A1 80"};

    /** how long the answer is, by number; 0 = not known */
    private static final HashMap<String, Integer> CAN = new HashMap<String, Integer>();
    private static final HashSet<String> BODY = new HashSet<String>(), OLD = new HashSet<String>();

    static {
        for (String n : ONE.split(" ")) CAN.put(n, 1);
        for (String n : TWO.split(" ")) CAN.put(n, 2);
        CAN.put(FOUR, 4);
        for (String n : ONLY_2007.split(" ")) CAN.put(n, 0);
        for (String n : LS6.split(" ")) OLD.add(n);
        for (int k = 0; k < 2; k++) for (String l : k == 0 ? PACKETS : BLOCKS) {
            String[] w = l.split(" ");
            for (int i = 1; i < w.length; i++) BODY.add(w[0] + (k == 0 ? " 2A01" : " 3C") + w[i]);
        }
    }

    static final String OIL = "10 1A6D", OIL_LS6 = "10 3C6D";

    static final String NEVER = "The launcher does not ask this.", BAG = "The airbag computer is only asked for its trouble codes.",
            NOT_THIS = "This engine does not have this value.", NOT_HERE = "The car does not have this.";

    /** The reason of one that will not come on this connection, however long somebody waits. */
    static boolean never(String why) {
        return NOT_THIS.equals(why) || NOT_HERE.equals(why);
    }

    static boolean ofEngine(String ask) {
        return ask != null && ask.startsWith("10 ");
    }

    /** Why this is never asked, in words, or null when it is on the list. */
    static String not(String ask) {
        if (ask == null) return NEVER;
        if (BODY.contains(ask) || can(ask) || old(ask)) return null;
        return ask.startsWith("58 ") ? BAG : NEVER;
    }

    /** The engine of 2006 and 2007 has it. */
    private static boolean can(String ask) {
        return ask.equals(OIL) || (ask.length() == 9 && ask.startsWith("10 22") && CAN.containsKey(ask.substring(5)));
    }

    private static boolean old(String ask) {
        return ask.equals(OIL_LS6) || (ask.length() == 9 && ask.startsWith("10 22") && OLD.contains(ask.substring(5)));
    }

    /** As it goes out, or null when this car's engine does not have it. The engine: Engine.CAN or Engine.BODY. */
    static String frame(String ask, int way) {
        if (not(ask) != null) return null;
        String data = Signals.spaced(ask.substring(3));
        if (!ofEngine(ask)) return "6C " + ask.substring(0, 2) + " F1 " + data;
        if (way == Engine.CAN) return can(ask) ? "7E0 " + data : null;
        // the 01 asks for one answer
        return old(ask) ? "6C 10 F1 " + data + (ask.equals(OIL_LS6) ? "" : " 01") : null;
    }

    /** How many bytes the answer of the 2006 engine has, 0 = not known. */
    static int length(String ask) {
        Integer n = ask != null && ask.length() == 9 && ask.startsWith("10 22") ? CAN.get(ask.substring(5)) : null;
        return n == null ? 0 : n;
    }

    /** One of these, and nothing near it: the last look before it goes out. */
    static boolean isQuestion(String frame) {
        if (frame == null) return false;
        boolean can = Sender.onCan(frame);
        if (!can && !(frame.startsWith("6C ") && frame.length() >= 14 && frame.startsWith(" F1 ", 5))) return false;
        String data = frame.substring(can ? 4 : 9).replace(" ", ""), who = can ? "10" : frame.substring(3, 5);
        if (!can && who.equals("10") && data.startsWith("22")) data = data.endsWith("01") ? data.substring(0, data.length() - 2) : "";
        return frame.equals(frame(who + " " + data, can ? Engine.CAN : Engine.BODY));
    }

    /**
     * What a message says to this question: the data alone, null = it is about something else. An answer has the service plus 40
     * and the number again.
     */
    static int[] data(String ask, int[] f, int from) {
        int service = Integer.parseInt(ask.substring(3, 5), 16), at = from + 1;
        if (f.length <= from || f[from] != service + 0x40) return null;
        // a packet is asked with "once" in front of its number, and the answer does not repeat that
        for (int i = service == 0x2A ? 7 : 5; i < ask.length(); i += 2, at++)
            if (at >= f.length || f[at] != Integer.parseInt(ask.substring(i, i + 2), 16)) return null;
        return java.util.Arrays.copyOfRange(f, at, f.length);
    }

    /** It says no to this question: the reason's number, or -1. */
    static int refused(String ask, int[] f, int from) {
        if (f.length < from + 3 || f[from] != 0x7F || f[from + 1] != Integer.parseInt(ask.substring(3, 5), 16)) return -1;
        // on the body network the question comes back in front of the reason
        for (int i = 5, at = from + 2; f.length > from + 3 && i < ask.length() && at < f.length - 1; i += 2, at++)
            if (f[at] != Integer.parseInt(ask.substring(i, i + 2), 16)) return -1;
        return f[f.length - 1];
    }

    /** Why a computer says no, in words. */
    static String why(int code) {
        switch (code) {
            case 0x11:
            case 0x12:
            case 0x31:
                return NOT_HERE;
            case 0x21:
            case 0x23:
            case 0x78:
                return "The computer is busy.";
            case 0x22:
                return "Not possible right now, the computer says.";
            case 0x33:
            case 0x35:
            case 0x36:
                return "The computer is locked.";
            default:
                return "The car refused it (" + Signals.hex(code) + ").";
        }
    }

    /** It will say the same again. */
    static boolean forGood(int code) {
        return code == 0x11 || code == 0x12 || code == 0x31;
    }
}
