package ctsv.dash;

import java.util.HashMap;

/**
 * Made-up readings for the Tech 2 pages while demo data is on. All of them are of one car at one moment: it stands with its parking
 * brake on, warm, and idles, by day, with the A/C off; and it has the trouble codes the demo shows. Most are close to what a 2006 said
 * at idle on 12/25/2026, see test/data/book-scans.txt. What a gauge shows too says the same in both places, see Car.tick() and
 * GaugeDemo. A number nobody has thought about is "--" and no invention: the tests want one for each. Nothing of it goes to the car.
 */
final class Pretend {
    private Pretend() {
    }

    /** The value, a word behind "=", and by how much it moves while the engine idles; nothing there = it stands still. */
    private static final String[] SAYS = {
            // the engine
            "10.rpm 862", "10.speed 0", "10.coolant 196", "10.oil_press 42", "10.battery 14.1", "10.oil_life 62", "10.fuel 62", "10.intake 104", "10.trans_temp 148", "99.outside 81",
            "10.oil_volts 1.79 .02", "10.coolant_start 151", "10.intake_start 118", "10.cat_1 785 3", "10.cat_2 778 3", "10.idle_want 850", "10.run_time 1284", "10.engine_off_time 2700", "10.key_off_time 2700",
            "10.load_abs 21 .4", "10.torque 12 .4", "10.torque_ask 45 1", "10.torque_tcs 99", "10.map_volts 1.13 .03", "10.vacuum 19.9 .2", "10.baro 29.9", "10.maf_calc 17.4 .4", "10.maf_hz 3710 40",
            "10.throttle_want 12", "10.throttle_motor 17 .6", "10.throttle_1 11", "10.throttle_2 11", "10.throttle_1v 3.94", "10.throttle_2v 1", "10.throttle_1min .59", "10.throttle_2min .55",
            "10.pedal_avg 0", "10.pedal_1 0", "10.pedal_2 0", "10.pedal_3 0", "10.pedal_1v 1", "10.pedal_2v .49", "10.pedal_3v 4.3",
            "10.trim_short_1 3.1 .7", "10.trim_short_2 1.6 .7", "10.trim_long_1 3.1", "10.trim_long_2 1.6", "10.trim_short_1a 3", "10.trim_short_2a 1.5", "10.trim_long_1a 3.1", "10.trim_long_2a 1.6",
            "10.trim_cell 20", "10.inj_1 2.9 .05", "10.inj_2 2.9 .05", "10.afr_want 14.7", "10.tank_size 17.5", "10.fuel_left 10.9", "10.fuel_left_v 1.91", "10.fuel_right_v 1.78", "10.tank_press -.6 .1", "10.tank_volts 1.62 .02",
            "10.o2_1f 742 40", "10.o2_2f 688 40", "10.o2_1r 655 6", "10.o2_2r 641 6", "10.o2p_1f 31 .5", "10.o2p_2f 31 .5", "10.o2p_1r 24 .5", "10.o2p_2r 24 .5", "10.o2a_1f .62", "10.o2a_2f .61", "10.o2a_1r .41", "10.o2a_2r .4",
            "10.knock_total 0", "10.torque_retard 0", "10.fan_ask 0", "10.ac_press 85", "10.ac_volts .93", "10.shaft 0", "10.main_volts 14.1", "10.alt_load 33 1", "10.ref_1 5", "10.ref_2 5", "10.alt_ask 40", "10.purge 14 .6",
            "10.warmups 41", "10.warmups_em 3", "10.warmups_other 41", "10.miles_clear 386", "10.crank_pulses 81", "10.cam_pulses 189", "10.cam_down 94", "10.cam_up 95",
            // it has P0300 now
            "10.misfire 2", "10.miss_4 2", "10.miss_old_4 37", "10.miss_cycles 100", "10.mil =On", "10.mil_code =Yes",
            "10.main_relay =On", "10.key_acc =On", "10.throttle_motor_on =On", "10.loop =Closed loop", "10.trim_learn =On", "10.fuel_pump =On", "10.o2h_1f =On", "10.o2h_2f =On", "10.o2h_1r =On", "10.o2h_2r =On",
            "10.brake_pedal =Released", "10.brake_pedal_far =Released", "10.ready_heat =Yes", "10.ready_o2 =Yes", "10.ready_evap =Yes", "10.ready_cat =Yes", "10.done_heat =Yes", "10.done_o2 =Yes", "10.done_evap =Yes", "10.done_cat =Yes",
            "10.theft_ok =Yes", "10.theft_known =Yes", "10.alt_on =On",
            // the brakes: the last fault is the code from before, C0196
            "28.rough 0", "28.torque_ask 90", "28.torque 12 .4", "28.rotor_lf 162", "28.rotor_rf 159", "28.rotor_lr 128", "28.rotor_rr 131", "28.key_volts 13.9", "28.valve_volts 13.9", "28.pump_volts 0", "28.drp_volts 13.9",
            "28.pump_power 0", "28.ves_ask .8", "28.ves_back .8", "28.pedal_way 0", "28.pedal_volts .61", "28.pedal_home .61", "28.pedal_supply 4.97", "28.side_volts 2.5", "28.side_g 0", "28.yaw_volts 2.5", "28.yaw 0", "28.yaw_error 0",
            "28.long_volts 2.5", "28.press_volts .49", "28.press 0", "28.wheel_a 2.46", "28.wheel_b 2.53", "28.wheel 1.5", "28.wheel_out 0", "28.f1_cycles 14", "28.f1_count 1", "28.f1_speed 41", "28.f1_side .04", "28.f1_yaw 2",
            "28.f1_wheel 6", "28.f1_yaw_off 9", "28.f1_yaw_rate_off 4", "28.f1_wheel_zero .5", "28.f1_tcs_on =Yes", "28.f1_vses_on =Yes",
            "28.vses_on =Yes", "28.relay_ask =On", "28.relay_back =On", "28.center_sws =Yes", "28.center_yaw =Yes", "28.pedal_learned =Yes", "28.wheel_center =Yes",
            // the gauge cluster and the dash
            "60.battery 14", "60.fluid_volts 5", "60.dic_volts 4.9", "60.key_count 28", "60.key_on =On", "60.park_brake =On", "60.abs_in =On",
            "40.dimmer 2.1", "40.dim 0", "40.bat_volts 14.1", "40.bat_temp 108", "40.bat_amps 3 .4", "40.bat_charge 96", "40.bat_charge_start 94", "40.alt_ask 40", "40.key_count 10",
            "40.key =Run", "40.key_in =Yes", "40.key_acc =On", "40.key_run =On", "40.lighter =On",
            // the rear body
            "42.battery 14", "42.key_count 13", "42.key_on =On", "42.manual =Manual", "42.kind =Passenger car", "42.alarm =Key on", "42.rap =On", "42.saver =On",
            // doors and seats
            "a0.window_peak 8.2", "a1.window_peak 8", "a2.window_peak 7.4", "a3.window_peak 7.5", "a0.window_amps 0", "a1.window_amps 0", "a2.window_amps 0", "a3.window_amps 0",
            "a0.mirror_lr 1.57", "a0.mirror_ud 1.31", "a1.mirror_lr 2.14", "a1.mirror_ud 2.41", "a0.battery 14", "a1.battery 14", "a2.battery 14", "a3.battery 14", "a4.battery 14", "a6.battery 14",
            "a0.place =Driver or left rear", "a2.place =Driver or left rear", "a4.driver =Driver 1", "a4.mirror_side =Driver side",
            "a6.amps 0", "a6.pos_front 96", "a6.pos_rear 64", "a6.pos_track 118", "a6.pos_back 122", "a6.pos_lumbar 40",
            // the climate: the A/C is off
            "99.inside 76", "99.evap 74", "99.ac_press 85", "99.blower 35", "99.door_l 2.4", "99.door_l_want 2.4", "99.door_r 2.4", "99.door_r_want 2.4", "99.door_mode 2.49", "99.door_mode_want 2.49",
            "99.sun_l 310", "99.sun_r 290", "99.sun_lv 3.1", "99.sun_rv 3.2", "99.light_v 1.1", "99.evap_v 2.05", "99.inside_v 2.5", "99.outside_v 2.4", "99.lcd 85", "99.led 0", "99.dim 0", "99.key_count 11",
            "99.key_on =On", "99.ac_want =Off", "99.door_in =Outside air", "99.driver =Driver 1",
            // key fobs, tires, theft
            "86.fobs 2", "86.fob =Key fob 1", "86.fob_button =Unlock driver door", "86.mode_lf =Parked", "86.mode_rf =Parked", "86.mode_lr =Parked", "86.mode_rr =Parked",
            "c0.keys 2", "c0.keys_master 1", "c0.learn_time 600", "c0.battery 14", "c0.key_volts 13.9", "c0.key_count 19", "c0.state =Watching the key", "c0.fuel_on =Yes",
            // sound
            "81.battery 14", "81.mic_high 0", "81.mic_low 4", "81.balance 128", "81.fade 128", "81.volume 96", "81.bass 128", "81.mid 128", "81.treble 128", "81.tone 0", "81.mono 114", "81.key_count 8", "81.auto_volume =On",
            "81.in_left =On", "81.in_right =On", "81.sp_sub =On", "81.sp_lf =On", "81.sp_rf =On", "81.sp_lr =On", "81.sp_rr =On", "81.sp_center =On",
            "89.antenna 107", "89.battery 14", "89.key_count 8", "89.status =OK", "89.key =Run"};

    /** the same thing, said by another computer */
    private static final String[][] TOO = {{"40.battery", "10.battery"}, {"99.coolant", "10.coolant"}, {"10.outside", "99.outside"}, {"10.rpm_cam", "10.rpm"}, {"10.rpm_crank", "10.rpm"}, {"60.rpm", "10.rpm"},
            {"99.speed", "10.speed"}, {"28.speed", "10.speed"}, {"28.wheel_lf", "10.speed"}, {"28.wheel_rf", "10.speed"}, {"28.wheel_lr", "10.speed"}, {"28.wheel_rr", "10.speed"}};

    private static final HashMap<String, String> say = new HashMap<String, String>();

    static {
        for (String s : SAYS) say.put(s.substring(0, s.indexOf(' ')), s.substring(s.indexOf(' ') + 1));
        for (int i = 1; i <= 8; i++) {
            say.put("10.wire_coil_" + i, "=OK");
            say.put("10.wire_inj_" + i, "=OK");
            say.put("10.cruise_why_" + i, "=None");
        }
        for (String w : new String[]{"mil", "rpm", "speed", "tcs", "starter", "pump", "ac", "purge", "vent", "rev", "skip", "fan_1", "fan_23", "main", "alt"}) say.put("10.wire_" + w, "=OK");
    }

    /** What the demo car is not set to its first choice in: a CTS-V for the United States has its steering wheel on the left, a manual, and nothing more for its alarm. */
    private static final java.util.List<String> SECOND = java.util.Arrays.asList("40.set.rhd", "40.set.siren", "40.set.tilt", "40.set.motion", "42.set.tap", "42.set.siren", "42.set.tilt", "42.set.motion",
            "80.set.export", "80.set.long_wave", "80.set.traffic");

    static Book.Choice set(Book.Option o) {
        return o.choices.get(SECOND.contains(o.id) ? 1 : 0);
    }

    /** by turns: all fine, one low, one silent and one with an empty battery, none at all */
    static int tires = -1;
    private static final double[][] PSI = {{32, 33, 31, 32}, {32, 33, 21, 32}, {32, Double.NaN, 31, 32}, {Double.NaN, Double.NaN, Double.NaN, Double.NaN}};
    /** the switches a test that is played has turned on */
    static final java.util.HashSet<String> on = new java.util.HashSet<String>();

    /** The word this value has now, "" = the first of its words, null = it is a number. */
    private static String word(Book.Value v) {
        if (v.id.endsWith(".id_year")) return String.valueOf(Tech2.year());
        if (v.id.equals("86.mode_rr") && Math.max(0, tires) % PSI.length == 2) return "Battery low";
        String s = say.get(v.id);
        return s != null && s.startsWith("=") ? s.substring(1) : v.kind == Book.Kind.WORD || v.kind == Book.Kind.SWITCH ? "" : null;
    }

    static double number(Book.Value v) {
        // the computers that do not answer in the demo do not say anything here either
        if (Tech2.codes(v.computer.id) == null) return Double.NaN;
        if (v.kind == Book.Kind.SWITCH && on.contains(v.id)) return 1;
        if (v.id.startsWith("86.tire_") || v.id.startsWith("86.sensor_")) {
            double psi = PSI[Math.max(0, tires) % PSI.length][java.util.Arrays.asList(Tires.ID).indexOf(v.id.substring(v.id.length() - 2))];
            return v.id.startsWith("86.tire_") ? psi : Double.isNaN(psi) ? 1 : 0;
        }
        String word = word(v);
        if (word != null) {
            if (word.isEmpty()) {
                if (v.kind == Book.Kind.SWITCH) return 0;
                // the number of a part, or the day it was built: nobody knows it
                if (v.says().isEmpty()) return Double.NaN;
                word = v.says().get(0);
            }
            // the number of a word, as the car would say it
            for (int i = 0; i < 256; i++) if (v.show(i, false).equals(word)) return i;
            return Double.NaN;
        }
        String id = v.id;
        for (String[] t : TOO) if (t[0].equals(id)) id = t[1];
        String own = GaugeValues.own(id);
        double n = own == null ? Double.NaN : GaugeFeed.car(own);
        if (!Double.isNaN(n)) return n;
        String[] s = say.containsKey(id) ? say.get(id).split(" ") : null;
        Double gauge = GaugeDemo.VALUE.get(id);
        if (gauge == null && s == null) return v.kind == Book.Kind.COUNT ? 0 : Double.NaN;
        n = gauge != null ? gauge : Double.parseDouble(s[0]);
        // what a gauge shows too moves a little, and nothing that is 0 does
        double wave = s != null ? s.length > 1 ? Double.parseDouble(s[1]) : 0 : Math.min((v.hi - v.lo) * 0.012, Math.abs(n) * 0.03);
        double t = android.os.SystemClock.elapsedRealtime() / 1000.0, seed = (v.id.hashCode() & 0xFF) / 40.0;
        return n + wave * (Math.sin(t / 3 + seed) + 0.5 * Math.sin(t / 1.1 + 2 * seed)) / 1.5;
    }

    static String text(Book.Value v) {
        double n = number(v);
        if (Double.isNaN(n)) return Book.NONE;
        String w = v.kind == Book.Kind.WORD ? word(v) : null;
        if (w == null) return Reads.signed(v, v.show(n, Units.metric), n);
        java.util.List<String> l = v.says();
        return l.contains(w) ? w : l.isEmpty() ? Book.NONE : l.get(0);
    }
}
