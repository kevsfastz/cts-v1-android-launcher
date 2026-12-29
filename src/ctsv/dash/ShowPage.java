package ctsv.dash;

import android.Manifest;
import android.media.AudioManager;
import android.widget.TextView;

/** The page "Light show": the car, the song, and one button. What may go out and when it has to end is up to Sender. */
final class ShowPage {
    private static final long LOOK_MS = 200L;

    private final LauncherActivity a;
    final LauncherActivity.Page page;
    private final AudioManager sound;
    private final TextView sub, song, artist;
    private final ShowCar car;
    private final Widgets.Pill button;
    /** there while a show is on */
    private Hearing ear;
    /** demo data: the car is not there, only the picture plays along */
    private boolean demo;
    /** why the last one ended by itself */
    String over = "";
    private long since;
    /** why Start did nothing just now */
    private String notYet = "";
    private long notYetAt;

    ShowPage(LauncherActivity a) {
        this.a = a;
        sound = (AudioManager) a.getSystemService(android.content.Context.AUDIO_SERVICE);
        page = a.page("Light show");
        a.title(page, "Light show");
        sub = a.sub(page, "");
        car = new ShowCar(a);
        page.v.addView(car, Ui.at(0f, 98f, ShowCar.W, ShowCar.H));
        song = Ui.text(a, "", 25f, 300, 106, 0xfff2f3f4);
        artist = Ui.text(a, "", 16f, 320, 100, 0xff9aa6b4);
        for (TextView t : new TextView[]{song, artist}) {
            t.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        page.v.addView(song, Ui.at(162f, 370f, 700f, 36f));
        page.v.addView(artist, Ui.at(162f, 404f, 700f, 24f));
        java.util.Collections.addAll(page.pieces, car, song, artist);
        button = a.pillIn(page.v, page.pieces, "Start", 372f, 438f, 280f, 68f, new Runnable() {
            @Override
            public void run() {
                if (on()) end("");
                else begin();
            }
        });
        button.big(26f);
    }

    boolean on() {
        return ear != null;
    }

    /** For how many ms it runs, or -1. */
    long runs() {
        return on() && !demo ? android.os.SystemClock.elapsedRealtime() - since : -1;
    }

    /** Start, tapped on the phone. Why not, in words, or null. */
    String fromPhone() {
        if (Car.demoNow()) return PhoneCar.DEMO;
        if (!on()) {
            if (a.cur != page) open();
            begin();
        }
        if (on()) return null;
        String no = not();
        return no != null ? no : notYet.isEmpty() ? "It did not begin. Try again." : notYet;
    }

    void open() {
        over = "";
        a.go(page);
    }

    /** It comes to the front, from wherever. */
    void shown() {
        car.load();
        look.run();
    }

    /** The page is left. */
    void left() {
        end("the page was left");
        a.h.removeCallbacks(look);
        car.drop();
    }

    /** Why it cannot begin, in words, or null. */
    String not() {
        if (!HeadUnit.allowed(a, Manifest.permission.RECORD_AUDIO)) return "The launcher may not listen yet: Settings, System, Set up this radio.";
        if (HeadUnit.reversing()) return "Not while the car is in reverse.";
        return Car.demoNow() ? null : Sender.showNot();
    }

    /** Not every app tells the name of its song, or that there is one: Android knows whether something sounds. */
    private boolean playing() {
        return a.np.playing() || sound.isMusicActive();
    }

    private void begin() {
        over = notYet = "";
        if (not() == null) {
            demo = Car.demoNow();
            if (demo || Sender.showStart()) {
                Journal.note("light show: on" + (demo ? ", demo data, only the picture" : "") + (playing() ? "" : ", nothing is playing"));
                since = android.os.SystemClock.elapsedRealtime();
                final boolean real = !demo;
                ear = new Hearing(new Hearing.Out() {
                    @Override
                    public void lights(int on) {
                        if (real) Sender.show(on);
                        car.set(on);
                    }
                });
                ear.playing = playing();
                ear.start();
            } else {
                // the car is still getting its own lights back from the last one
                notYet = Sender.heldNot();
                notYetAt = android.os.SystemClock.elapsedRealtime();
            }
        }
        look.run();
    }

    /** Main thread. Whatever happens, the car gets its own lights back; Sender sees to it that it hears that. */
    void end(String why) {
        if (ear == null) return;
        ear.end();
        ear = null;
        if (!demo) Sender.showEnd(why);
        car.set(0);
        over = why;
        Said.keep(toldLong);
        Journal.note("light show: off" + (why.isEmpty() ? "" : ", " + why));
        fill();
    }

    private final Runnable toldLong = new Runnable() {
        @Override
        public void run() {
            over = "";
            if (a.cur == page) fill();
        }
    };

    private final Runnable look = new Runnable() {
        @Override
        public void run() {
            a.h.removeCallbacks(this);
            if (a.cur != page) return;
            if (on()) {
                String why = HeadUnit.reversing() ? "the car is in reverse" : a.stopOwed() ? "the car has a warning"
                        : demo ? Car.demoNow() ? null : "the car is connected now" : Sender.showing() ? null : Sender.showOver;
                if (why != null) end(why);
                else ear.playing = playing();
            }
            fill();
            a.h.postDelayed(this, LOOK_MS);
        }
    };

    private void fill() {
        String no = on() ? null : not();
        if (android.os.SystemClock.elapsedRealtime() - notYetAt > 4000L) notYet = "";
        String heard = on() ? ear.trouble : null;
        say(sub, heard != null ? heard
                : on() ? demo ? "Demo data is on: only the picture plays along." : "The lights play along. It stops when the car moves."
                : notYet.length() > 0 ? notYet
                : over.length() > 0 ? "Stopped: " + over + "."
                : no != null ? no : "Play a song, then tap Start. " + Same.PARKED);
        say(song, a.np.has() ? a.np.title() : "Any song, from any app");
        say(artist, a.np.has() ? a.np.artist() : "");
        String word = on() ? "Stop" : "Start";
        if (!word.equals(button.text) || button.on != on()) button.set(word, on());
    }

    private static void say(TextView v, String s) {
        if (!s.contentEquals(v.getText())) v.setText(s);
    }
}
