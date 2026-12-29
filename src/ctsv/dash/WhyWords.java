package ctsv.dash;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a warning means, in one or two plain sentences of our own. The facts are from GM's owner's manual of 2006, pages 3-61 to 3-70,
 * and only from there. Where GM has no word about one, that is said, and the codes are the way on. No Android in here.
 */
final class WhyWords {
    private WhyWords() {
    }

    static final class Why {
        final String words;
        /** a computer has found a fault: its codes say which */
        final boolean codes;

        private Why(String words, boolean codes) {
            this.words = words;
            this.codes = codes;
        }
    }

    private static final Map<String, Why> ALL = new LinkedHashMap<String, Why>();
    private static final String SOON = " Have it looked at soon.";

    private static void add(String warning, String words, boolean codes) {
        ALL.put(warning, new Why(words, codes));
    }

    static {
        add("OIL PRESSURE LOW - STOP ENGINE", "The oil pressure is so low that the engine can be ruined. Stop as soon as you can and turn it off. Don't drive until the cause is fixed.", false);
        add("ENGINE OVERHEATED - STOP ENGINE", "The engine is far too hot. Stop and turn it off right away, or it can be ruined.", false);
        add("COOLANT HOT - IDLE ENGINE", "The coolant is too hot. Stop and let the engine idle until it has cooled down. Don't rev it.", false);
        add("ENGINE HOT - A/C OFF", "The coolant is hotter than normal, so the car has switched the A/C off by itself. You can keep driving, and the A/C comes back when it has cooled down. If it keeps happening, have it looked at soon.", false);
        add("ENGINE POWER REDUCED", "The car is holding back power to protect the engine or the transmission.", true);
        add("TRANS HOT - IDLE ENGINE", "The transmission fluid is too hot. Stop and let the engine idle until this goes away.", false);
        for (String s : new String[]{"CHECK COOLANT LEVEL", Warn.COOLANT}) add(s, "The coolant is low. Don't keep driving without it: the engine can catch fire." + SOON, false);
        for (String s : new String[]{"CHECK BRAKE FLUID", Warn.BRAKE_FLUID}) add(s, "The brake fluid is low. Have the brakes looked at as soon as you can.", false);
        for (String s : new String[]{"CHECK WASHER FLUID", Warn.WASHER}) add(s, "The washer fluid is low. Fill it up.", false);
        add("BATTERY NOT CHARGING", "The generator or something else in the charging system has a fault. Have it checked as soon as you can.", true);
        add("BATTERY VOLTAGE LOW", "The battery is drained, or it is charging with less than 10 volts. Right after a start it may recover while you drive. If this stays on, have it checked right away.", true);
        add("BATTERY VOLTAGE HIGH", "The battery is getting too much, over about 16 volts. Turn on the lights, the fan and the rear defogger to bring it down.", true);
        add("BATTERY SAVER ACTIVE", "The battery is running down, so the car is switching some things off. Turn off what you don't need.", false);
        // 12/22/2026, after a weak battery: 78 seconds with the key off and the door open did not help, the battery had to come off
        add(Warn.AMP, Amp.HELPS + " Then run each front window all the way up once and hold the switch a moment.", false);
        // the launcher's own: CarState.LOW_VOLTS for ten seconds
        add(Warn.BATTERY_LOW, "The launcher has read less than 11 volts for ten seconds. Start the engine or use a charger, or the car may not start.", false);
        add("CHANGE ENGINE OIL", "The car has counted the life of the oil down to the end. After the change, reset it on the Service page.", false);
        add("CHANGE TRANS FLUID", "The transmission fluid has reached the end of its life. Only an automatic counts that.", false);
        add("FUEL LEVEL LOW", "The tank is almost empty. Fill up soon.", false);
        add("CHECK GAS CAP", "The gas cap isn't all the way tight. Check that it is on and tighten it.", false);
        add("SERVICE VEHICLE SOON", "The engine or the transmission has a fault that has nothing to do with emissions." + SOON, true);
        add("SERVICE TRANSMISSION", "The car has found a fault in the transmission." + SOON, true);
        add("SERVICE FUEL SYSTEM", "The engine computer has found a fault in the fuel system." + SOON, true);
        add("SERVICE IDLE CONTROL", "Something is wrong with how the engine keeps its idle." + SOON, true);
        add("SERVICE ELECTRICAL SYS", "There is an electrical fault in the engine computer or the ignition switch." + SOON, true);
        add("SERVICE AC SYSTEM", "The sensors for the A/C and the heat don't work any more. Have it looked at if it doesn't cool or heat as it should.", true);
        add("SERVICE STEERING SYS", "The steering help that changes with your speed has a fault. The wheel may feel heavier, but you can still steer." + SOON, true);
        add("SERVICE THEFT SYSTEM", "The theft system has a fault and isn't protecting the car now. It usually starts again, but think about having it looked at before you turn the engine off.", true);
        add(Warn.AIR_BAG, "The airbags have a fault. Have it looked at right away.", true);
        add(Warn.AIR_BAG_LIGHT, "The launcher did not hear whether the airbag light went out after the start. If it is still on, the airbags have a fault.", true);
        add("THEFT ATTEMPTED", "The alarm noticed somebody trying to break in while you were away.", false);
        add("STARTING DISABLED - REMOVE KEY", "The car doesn't accept this key. Take it out and look whether it is damaged, then try again or try another key.", false);
        add("STARTING DISABLED - THROTTLE", "The throttle isn't working right, so the car won't start." + SOON, true);
        add("TOP SPEED FUEL CUT OFF", "You have reached the car's top speed. It is limited to what the tires are made for.", false);
        add("TRACTION ENGAGED", "The car is keeping the wheels from spinning. The road may be slippery.", false);
        add("STABILITY SYS ENGAGED", "The car is helping you to stay on course. The road may be slippery.", false);
        add(Warn.ICE, "It is cold enough outside for ice on the road.", false);
        add("TURN SIGNAL ON", "A turn signal has been on for about a mile.", false);
    }

    private static final Why NONE = new Why("GM's manual has no word about this one. The codes in the car may say more.", true);

    /** Never null: about every warning there is something to say, or the way to the codes. */
    static Why of(String warning) {
        Why w = ALL.get(warning);
        return w == null ? NONE : w;
    }

    static boolean known(String warning) {
        return ALL.containsKey(warning);
    }

    /** "SERVICE VEHICLE SOON" as a title: "Service vehicle soon". */
    static String title(String warning) {
        if (warning.isEmpty()) return warning;
        String s = warning.charAt(0) + warning.substring(1).toLowerCase(java.util.Locale.US);
        return s.replace("a/c", "A/C").replace("ac system", "A/C system").replace("abs", "ABS").replace(" sys", " system").replace("systemtem", "system").replace("trans ", "transmission ").replace(" - ", ", ");
    }
}
