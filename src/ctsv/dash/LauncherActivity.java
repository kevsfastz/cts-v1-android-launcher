package ctsv.dash;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The launcher: builds all pages, moves between them, and decides what may cover what: a stop-engine warning first, then
 * the reverse camera, car warnings, doors and lamps, and phone messages last.
 *
 * Everything is laid out for 1024 x 600 and scaled by Ui to the screen it runs on.
 */
public class LauncherActivity extends Activity {
    static final class Page {
        final String name;
        final FrameLayout v;
        final List<View> pieces = new ArrayList<View>();

        int dock = -1;

        Page(Context c, String name) {
            this.name = name;
            v = new FrameLayout(c);
            v.setVisibility(View.INVISIBLE);
        }
    }

    static boolean bootPlayed = false;

    static boolean alive;

    static LauncherActivity now;

    private boolean spare;

    final Handler h = new Handler(Looper.getMainLooper());
    final DecelerateInterpolator dec = new DecelerateInterpolator(2.2f);
    FrameLayout root;
    Backdrop back;
    Page home, apps, perf, vehicle, map, sound, settings, buslog, warnings, codes, carMenu, support, cur;
    final List<Page> pages = new ArrayList<Page>();
    Widgets.Dock dock;
    Dark dark;
    Widgets.Status status;

    NowPlaying np;

    Widgets.TapRing ring;
    Widgets.Banner banner;
    Widgets.Stop stop;

    ModeScreen mode;
    Widgets.ModeTag modeTag;
    ValueAnimator stopAnim;

    Startup startup;

    Runnable setup;

    final List<View> parked = new ArrayList<View>();
    BroadcastReceiver unlocked, mapEvents, power, cameraCame;

    static final long WAKE_OFF_MS = 10000L;

    static final long WAKE_OWED_MS = 8000L, WAKE_AGAIN_MS = 20000L;

    private long wakeE = -1, wakeU = -1, screenOffAt = -1;
    private long wokeAt = -1000000L, wakeOwedAt = -1;
    TextView verText;
    boolean built, booting, resumed, started;

    MapPage.Frame mapFrame;
    MapPage.Card mapCard;

    boolean mapUp, mapFull;

    int mapLive;
    long mapAsked;

    Gauges.Arc arcOil, arcCool;
    TextView perfIntake, perfBatt, perfLat, perfLine;

    Widgets.Readings readings;
    TextView demoTagPerf;
    FrameLayout perfRings;
    Widgets.Pill pillDemo;

    static volatile long keyOnAt = -1;
    boolean keyOnSwept = true;

    Controls.Form soundL, soundR, vehForm, sysL, sysR, lookForm, nightForm, drlForm;
    TextView soundSub, logSub;
    FrameLayout setDisplay, setVehicle, setSystem, nameCard;
    Widgets.Pill tabDisplay, tabVehicle, tabOptions, tabSystem, tabLogNew, tabLogAll;
    private FrameLayout setOptions;
    private Controls.Form optL, optR;

    final List<View> setHead = new ArrayList<View>();
    final List<List<View>> setPieces = new ArrayList<List<View>>();
    int setTab;
    Controls.LogView logView;
    String logNote = "";

    Controls.WarnList warnList;
    TextView warnSub;

    FrameLayout demoBox;
    final List<View> demoPills = new ArrayList<View>();
    Widgets.Pill pCaution, pRed, pStop, pList, pTrunk, pDoor, pHot, pDriver;
    final WarnQueue bannerQueue = new WarnQueue();
    boolean bannerBusy;

    Warn.Entry stopEntry;
    Controls.OpenCard openCard;

    Controls.OpenCard lampCard;

    boolean lampShown, lampAcked;
    Controls.DriverCard driverCard;

    int openShown, openAcked, openNewest;
    long shownAt;
    final List<Widgets.ThemeTile> tiles = new ArrayList<Widgets.ThemeTile>();

    static final class App {
        String label;
        Drawable icon;
        ComponentName comp;

        /** what it is called in his own order */
        String name() {
            return comp.flattenToString();
        }
    }

    final List<App> allApps = new ArrayList<App>(), appList = new ArrayList<App>();
    BaseAdapter appAdapter;

    final java.util.HashSet<String> hidden = new java.util.HashSet<String>();
    boolean hideEdit;
    /** the apps are in his own order instead of A to Z */
    private boolean appsMine;
    private AppGrid grid;
    private Choice appsChoice;
    Widgets.Pill pillHide;
    TextView appsSub;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (LastRun.loop()) {
            spare = true;
            startActivity(new Intent(this, SafeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            finish();
            overridePendingTransition(0, 0);
            return;
        }
        MusicGuard.arrives(this);
        Journal.start(this);
        if (now != null && now != this && !now.isFinishing()) {
            Intent in = getIntent();
            if (in == null || !in.hasCategory(Intent.CATEGORY_HOME)) {
                spare = true;
                Journal.debug("a second launcher screen was opened by name: handed to the one on Home");
                Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(getPackageName())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                if (in != null && in.getExtras() != null) i.putExtras(in.getExtras());
                startActivity(i);
                finish();
                overridePendingTransition(0, 0);
                return;
            }
            Journal.debug("Home was opened while an ordinary copy of the launcher was there: that one goes");
            now.finish();
        }
        now = this;
        alive = true;
        CarLink.onKeyOn = new Runnable() {
            @Override
            public void run() {
                keyCameOn();
            }
        };
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));

        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        Room.little = MusicGuard.littleMemory(this);
        Car.load(this);

        Theme.load(this);
        Look.load(this);
        CarLook.load(this);
        CarLook.onChange = new Runnable() {
            @Override
            public void run() {
                if (built) carHost.carChanged(false);
            }
        };
        Sound.load(this);
        loadHidden();
        appsMine = Prefs.of(this).getBoolean(AppOrder.MINE, false);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        setContentView(root);
        immersive();

        if (!bootPlayed) {
            boolean under = Startup.bootAnimationRunning(), first = firstRunSinceBoot();
            if (under || (first && SystemClock.elapsedRealtime() < 120000L)) play(under ? Startup.LIVE : Startup.LATE);

            else if (wakeAtStart()) play(Startup.WAKE);
        }
        if (wakeE < 0) wakeKeep();
        bootPlayed = true;
        setup = new Runnable() {
            @Override
            public void run() {
                if (built) return;
                Ui.init(LauncherActivity.this, root.getWidth(), root.getHeight());
                build();
                built = true;
                Addon.get().start(LauncherActivity.this);
                showHomeNow();
                if (startup != null) {
                    startup.bringToFront();
                    park();
                }
                Addon.get().opened(LauncherActivity.this, getIntent());
                loadApps();
                if (startup == null) {
                    np.start();
                    CarLink.start(LauncherActivity.this);
                    h.postDelayed(mapWarm, 6000);
                    h.postDelayed(afterStart, 3000);
                    // the car may have said something before there was a screen
                    h.post(pendingStop);
                    if (Setup.needed(LauncherActivity.this)) openSetup();
                }
            }
        };

        if (startup == null || !Startup.bootAnimationRunning()) root.post(setup);

        unlocked = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (built) loadApps();
                PhoneNotes.unlocked();
                if (built && startup == null) np.start();
            }
        };
        registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_UNLOCKED));

        mapEvents = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (!built) return;
                String ev = i.getStringExtra("event");
                if ("full".equals(ev)) setMapFull(i.getBooleanExtra("full", false));
                else if ("endnav".equals(ev)) mapTell("navended", NowPlayingService.exitGoogleNav() ? 1 : 0);
                else if ("shown".equals(ev)) Journal.debug("map: on the glass " + (SystemClock.uptimeMillis() - mapAsked)
                        + " ms after we asked, " + i.getStringExtra("note"));
            }
        };
        if (MapPage.inside()) registerReceiver(mapEvents, new IntentFilter(MapPage.EVENT));

        power = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                String a = i.getAction();
                long now = SystemClock.elapsedRealtime();
                if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                    counted(false);
                    screenOffAt = now;
                    MusicGuard.keyOff();
                    LastRun.key(false);
                    wakeKeep();
                } else if (Intent.ACTION_SCREEN_ON.equals(a)) {
                    long dark = screenOffAt >= 0 ? now - screenOffAt : 0;
                    screenOffAt = -1;
                    LastRun.key(true);
                    wakeLook("the screen came on", dark);
                    if (CarLink.parked) CarLink.power(c, true, "the screen came on");
                } else if (HeadUnit.KEY_OFF.equals(a)) {
                    counted(false);
                    displayOn("key off");
                    MusicGuard.keyOff();
                    LastRun.key(false);
                    if (built && startup == null) Keep.second(c);
                    CarLink.power(c, false, "key off");
                    PhoneCar.soon();
                } else {
                    displayOn("key on");
                    LastRun.key(true);
                    Dim.again(c);
                    wakeLook("the unit's key-on message", 0);
                    PhoneNotes.muteKeyOff = false;
                    CarLink.power(c, true, "key on");
                }
            }
        };

        IntentFilter pf = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        pf.addAction(Intent.ACTION_SCREEN_ON);
        pf.addAction(HeadUnit.KEY_ON);
        pf.addAction(HeadUnit.KEY_OFF);
        registerReceiver(power, pf);

        cameraCame = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                displayOn("the reverse camera");
                if (show != null) show.end("the car is in reverse");
                if (startup != null && startup.wake()) {
                    Journal.debug("wake: the reverse camera is coming up (" + i.getAction() + "), the show is gone");
                    startup.end();
                }
            }
        };
        registerReceiver(cameraCame, HeadUnit.cameraUp());

        registerReceiver(wheelKeys, new IntentFilter(HeadUnit.WHEEL));

        NowPlayingService.onReady = new Runnable() {
            @Override
            public void run() {
                if (built && startup == null) np.start();
            }
        };
    }

    @Override
    protected void onDestroy() {
        if (spare) {
            super.onDestroy();
            return;
        }
        Addon.get().stop(this);
        if (show != null) show.end("the launcher was closed");
        letGo("the launcher was closed");
        for (BroadcastReceiver r : new BroadcastReceiver[]{unlocked, mapEvents, power, cameraCame, wheelKeys}) {
            try {
                unregisterReceiver(r);
            } catch (Exception ignored) {
            }
        }
        if (now == this) {
            now = null;
            alive = false;
            NowPlayingService.onReady = null;
            CarLink.onKeyOn = null;
            Codes.onChange = null;
            Drl.onChange = null;
            CarMenu.onChange = null;
            CarPack.onChange = null;
            CarLook.onChange = null;
            PhoneNotes.onForget = null;
            Car.onTraction = null;
            AtStart.host = null;
            Car.onOpen = null;
            Car.onDriver = null;
            Warn.listener = null;
            Weather.listen(null);
            ServiceLog.onChange = null;
            BusLog.onChange = null;
            PhoneNotes.onChange = null;
            PhoneLink.listener = null;
            PhoneLink.onStatus = null;
            PhoneCar.host = null;
            MusicGuard.card = null;
        }
        if (dark != null) dark.close();
        if (over != null) over.close();
        if (notify != null) notify.close();
        removeOverApps();
        if (openCard != null) openCard.drop();
        if (lampCard != null) lampCard.drop();
        if (mode != null) mode.cancel();
        if (np != null) np.stop();
        if (stopAnim != null) stopAnim.cancel();
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    boolean firstRunSinceBoot() {
        int boots = android.provider.Settings.Global.getInt(getContentResolver(), "boot_count", -1);
        android.content.SharedPreferences sp = Prefs.of(this);
        if (boots < 0) {
            boots = (int) ((System.currentTimeMillis() - SystemClock.elapsedRealtime()) / 120000L);
        }
        if (sp.getInt("bootSeen", Integer.MIN_VALUE) == boots) return false;
        sp.edit().putInt("bootSeen", boots).apply();
        return true;
    }

    void immersive() {
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has) immersive();
    }

    @Override
    protected void onStart() {
        super.onStart();
        // back from another app, and not the first time it shows
        if (built && startup == null && !started) MusicGuard.home();
        if (built) weather.front(true);
        started = true;
    }

    @Override
    protected void onStop() {
        started = false;
        if (built) weather.front(false);
        h.removeCallbacks(tick);
        wakeKeep();
        if (built) {
            mine.trim();
            light();
        }
        super.onStop();
    }

    /** What nobody sees now and what is read again quickly goes, and the radio has it back for whoever is in front. */
    private void light() {
        Ui.trim();
        Look.trim();
        if (Room.little && cur != vehicle) turntable.free();
        Room.back();
    }

    /** Home again, and it stays: what the page before has needed goes too, when that one has faded away. */
    private final Runnable lightAtHome = new Runnable() {
        @Override
        public void run() {
            if (cur == home) light();
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        LastRun.front(true);
        wakeLook("the launcher is in front again", 0);
        tick.run();
        if (tractionPage != null) tractionPage.look();
        if (controls != null) controls.look();
        if (carTest != null) carTest.look();
        if (deck(cur) != null) deck(cur).look();
        jobBack();
        if (built) h.post(pendingStop);
    }

    /** Another app came to the front, or the radio runs out of memory: what nobody sees is given back, so the music may stay. */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_LOW && carSpin != null) carSpin.giveBack();
        if (level >= TRIM_MEMORY_RUNNING_LOW && mine != null) mine.trim();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        return dark != null && dark.touch(e) || super.dispatchTouchEvent(e);
    }

    void displayOff() {
        if (booting || startup != null || HeadUnit.reversing() || stopOwed()) return;
        dark.off();
    }

    void displayOn(String why) {
        if (dark != null) dark.on(why);
    }

    final Runnable pendingStop = new Runnable() {
        @Override
        public void run() {
            if (!resumed || booting || stop.getVisibility() == View.VISIBLE) return;
            alertLook();
            for (Warn.Entry e : Warn.active) {
                if (e.kind == Warn.STOP && !e.shown) {
                    showStopFor(e);
                    return;
                }
            }
            for (int i = Warn.active.size() - 1; i >= 0; i--) {
                Warn.Entry e = Warn.active.get(i);
                if (!e.shown && (e.kind == Warn.RED || e.kind == Warn.AMBER)) warnCame(e);
            }
            waiting.run();
        }
    };

    @Override
    protected void onPause() {
        resumed = false;
        // the map of another app lies in the launcher's own page
        LastRun.front(mapUp);
        if (show != null) show.end("something else came to the front");
        letGo("something else came to the front");
        displayOn("something else came to the front");

        if (!mapUp) h.removeCallbacks(tick);
        // nobody sees the gauges any more: the car is not asked for them
        if (built) {
            mine.look();
            missedLook();
        }

        h.post(new Runnable() {
            @Override
            public void run() {
                if (!resumed && mode != null && mode.active()) {
                    mode.cancel();
                    showTag(false);
                }
            }
        });
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        mapUp = false;
        mapLive = 0;
        h.removeCallbacks(mapOpener);
        if (built && Addon.get().opened(this, intent)) {
            mapSoon();
            return;
        }
        if (built && !booting && stop.getVisibility() != View.VISIBLE) go(home);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != MapPage.REQ) return;
        mapLive = Math.max(0, mapLive - 1);
        h.removeCallbacks(mapKill);
        if (!built) return;
        if (result == MapPage.RESULT_BACK) {
            mapUp = false;
            if (cur == map && !booting && stop.getVisibility() != View.VISIBLE) go(home);
        } else if (mapUp && mapLive == 0 && result != MapPage.RESULT_ASKED) {
            mapUp = false;
            mapFrame.setNote("The map stopped. Touch here to open it again.");
        }
    }

    @Override
    public void onBackPressed() {
        if (!built || booting || stop.getVisibility() == View.VISIBLE) return;
        if (wordsCard != null) closeWords();
        else if (infoCard != null) infoCard.close();
        else if (firstStart != null) {
            if (!firstStart.busy()) firstStart.close();
        } else if (reportCard != null) reportCard.close();
        else if (musicCard != null) musicCard.close();
        else if (updateCard != null) {
            if (!Update.installing) updateCard.close();
        } else if (nameCard != null) closeName(0, null);
        else if (appsCard != null) closePhoneOptions();
        else if (openShown != 0) okOpen();
        else if (hideEdit) setHideEdit(false);
        else if (service.has(cur)) service.back();
        else if (weather.has(cur)) weather.back();
        else if (cur == feedback.page) feedback.back();
        else if (cur == codes) go(trouble.from != null ? trouble.from : settings);
        else if (cur == buslog || cur == carMenu || cur == support || (carTest != null && cur == carTest.page)) go(settings);
        else if (show != null && (cur == show.page || cur == tractionPage.page || cur == controls.page)) go(vehicle);
        else if (deck(cur) != null) deck(cur).back();
        else if (cur == mine.page) {
            if (!mine.back()) go(mine.from);
        } else if (cur != home) go(home);
    }

    void build() {
        back = new Backdrop(this);
        root.addView(back, Ui.full());

        np = new NowPlaying(this, new NowPlaying.Host() {
            @Override
            public float statusLeft() {
                return 998f - Widgets.Status.W + status.left();
            }

            @Override
            public void open(Intent launch) {
                start(launch);
            }
        });

        buildHome();
        buildApps();
        buildPerf();
        CarTest.on = Config.CAR_TEST.equals("yes");
        buildVehicle();
        buildMap();
        buildSound();
        AtStart.host = new AtStart.Host() {
            @Override
            public boolean free() {
                return (resumed || started || mapUp) && !booting && startup == null && !HeadUnit.reversing() && !stopOwed();
            }
        };
        if (CarTest.on) carTest = new CarTestPage(this);
        buildSettings();
        buildBusLog();
        buildWarnings();
        buildPhone();
        weather = new WeatherPage(this);
        feedback = new FeedbackPage(this);

        dock = new Widgets.Dock(this);
        dock.tap = new Widgets.Tap() {
            @Override
            public void on(int i) {
                if (booting) return;
                if (i == 0) go(home);
                else if (i == 1) go(apps);
                else if (i == 2) openMusic();
                else if (i == 3) openMaps();
                else if (i == 4) launch("com.autochips.bluetooth");
                else displayOff();
            }
        };
        root.addView(dock, Ui.at(0f, Widgets.Dock.TOP, 440f, 600f - Widgets.Dock.TOP));
        root.addView(np, Ui.at(NowPlaying.X, NowPlaying.Y, NowPlaying.W, NowPlaying.H));
        status = new Widgets.Status(this);
        status.tap = new Widgets.Tap() {
            @Override
            public void on(int i) {
                if (booting) return;
                if (i == 1) {
                    weatherHint(true);
                    weather.open();
                }
                else go(Warn.worst() >= 0 || PhoneNotes.list.isEmpty() ? warnings : phonePage);
            }
        };
        root.addView(status, Ui.at(998f - Widgets.Status.W, 557f - Widgets.Status.MID, Widgets.Status.W, 2f * Widgets.Status.MID));
        dock.setAlpha(0f);
        status.setAlpha(0f);
        modeTag = new Widgets.ModeTag(this);
        modeTag.setAlpha(0f);
        root.addView(modeTag, Ui.at(Widgets.ModeTag.X - 1f, Widgets.ModeTag.Y - 1f, Widgets.ModeTag.W + 2f, Widgets.ModeTag.H + 2f));

        ring = new Widgets.TapRing(this);
        ring.setAlpha(0f);
        root.addView(ring, Ui.at(0f, 0f, 112f, 112f));

        mode = new ModeScreen(this, new ModeScreen.Host() {
            @Override
            public void covered(int state) {
                modeTag.animate().cancel();
                modeTag.setAlpha(0f);
                modeTag.set(tagFor = Traction.shown());
            }

            @Override
            public void tag(int state) {
                showTag(true);
            }

            @Override
            public void ended() {
                showTag(true);
                mapSoon();
            }
        });
        root.addView(mode, Ui.full());
        Car.onTraction = new Car.TractionListener() {
            @Override
            public void changed(int from, int to) {
                traction(to);
            }
        };
        modeTag.set(tagFor = Traction.shown());
        if (tagFor != Car.TC_ON) modeTag.setAlpha(1f);

        openCard = new Controls.OpenCard(this);
        openCard.setVisibility(View.INVISIBLE);
        openCard.onOk = new Runnable() {
            @Override
            public void run() {
                okOpen();
            }
        };
        root.addView(openCard, Ui.full());
        lampCard = new Controls.OpenCard(this);
        lampCard.setVisibility(View.INVISIBLE);
        lampCard.onOk = new Runnable() {
            @Override
            public void run() {
                lampAcked = true;
                checkLamp();
            }
        };
        root.addView(lampCard, Ui.full());
        driverCard = new Controls.DriverCard(this);
        driverCard.setVisibility(View.INVISIBLE);
        root.addView(driverCard, Ui.full());
        Car.onOpen = new Car.OpenListener() {
            @Override
            public void changed(int was, int now) {
                checkOpen();
            }
        };
        Car.onDriver = new Car.DriverListener() {
            @Override
            public void changed(int driver) {
                driverChanged(driver);
            }
        };

        notify = new NotifyOver(this, new NotifyOver.Gate() {
            @Override
            public String blocked() {
                return notifyBlocked();
            }

            @Override
            public float top() {
                return resumed || mapUp ? 12f : 46f;
            }

            @Override
            public boolean urgent() {
                return HeadUnit.reversing() || stop.getVisibility() == View.VISIBLE || (over != null && over.stopOn != null);
            }
        });
        PhoneLink.listener = new PhoneLink.Listener() {
            @Override
            public void came(org.json.JSONObject n, android.graphics.Bitmap icon) {
                String pkg = n.optString("pkg");
                if (!NotifyCard.enabled(LauncherActivity.this) || !NotifyCard.allowed(LauncherActivity.this, pkg, n.optString("app", pkg))) return;
                notify.came(n, icon);
            }

            @Override
            public void removed(String key) {
                notify.removed(key);
            }

            @Override
            public void said(org.json.JSONObject j) {
                notify.said(j);
            }
        };
        PhoneNotes.onChange = new Runnable() {
            @Override
            public void run() {
                phoneChanged();
            }
        };
        phoneChanged();
        PhoneLink.onStatus = new Runnable() {
            @Override
            public void run() {
                if (cur == settings && setTab == 2) fillSystem();
            }
        };
        PhoneCar.host = new PhoneHost(this);
        MusicGuard.card = new MusicGuard.Card() {
            @Override
            public void show(String pkg, String name) {
                musicEnded(pkg, name);
            }
        };
        if (NotifyCard.enabled(this)) PhoneLink.start(this);
        Warn.listener = new Warn.Listener() {
            @Override
            public void came(Warn.Entry e) {
                warnCame(e);
            }

            @Override
            public void changed() {
                warnChanged();
            }
        };
        BusLog.onChange = new Runnable() {
            @Override
            public void run() {
                refreshLog();
                refreshNotes();
                if (cur == settings && setTab == 2) fillSystem();
            }
        };
        status.setWho(initial());
        status.setDot(Warn.worst());
        applyUnits();

        banner = new Widgets.Banner(this);
        banner.setVisibility(View.INVISIBLE);
        final float[] touched = new float[1];
        final int[] held = new int[1];
        final String[] on = {""};
        banner.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                touched[0] = e.getX() / Ui.s;
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    held[0] = bannerToken;
                    on[0] = bannerAlert == null ? "" : bannerAlert.key;
                }
                return false;
            }
        });
        banner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                WeatherAlerts.Alert x = bannerAlert;
                // another one has come under his finger: that one he has not read
                if (held[0] != bannerToken || !on[0].equals(x == null ? "" : x.key)) return;
                int does = booting ? Front.NOTHING : Front.tap(jobOn(), x != null, touched[0] >= Widgets.Banner.OK, bannerOpens);
                if (does == Front.NOTHING) return;
                if (x != null) {
                    if (does == Front.CLOSES) weather.ok(x);
                    else weather.open(x);
                    return;
                }
                bannerToken++;
                banner.setVisibility(View.INVISIBLE);
                if (does == Front.OPENS) trouble.open(cur);
                nextBanner();
            }
        });
        root.addView(banner, Ui.at(162f, 12f, 700f, 66f));
        stop = new Widgets.Stop(this);
        stop.setVisibility(View.INVISIBLE);
        stop.onAck = new Runnable() {
            @Override
            public void run() {
                hideStop();
            }
        };
        root.addView(stop, Ui.full());
        dark = new Dark(this, root, h);
        dark.lit = waiting;
    }

    /** What came while the display was off. */
    private final Runnable waiting = new Runnable() {
        @Override
        public void run() {
            if (built && !booting && (resumed || mapUp) && !bannerBusy && stop.getVisibility() != View.VISIBLE) nextBanner();
        }
    };

    Page page(String name) {
        Page p = new Page(this, name);
        root.addView(p.v, Ui.full());
        pages.add(p);
        return p;
    }

    TextView sub(Page p, String t) {
        TextView v = Ui.text(this, t, 21f, 300, 106, 0xffc9d0d8);
        p.v.addView(v, Ui.at(40f, 62f, 940f, 32f));
        p.pieces.add(v);
        return v;
    }

    Widgets.Pill tab(Page p, String text, float x, float w, final Runnable action) {
        Widgets.Pill v = new Widgets.Pill(this, text);
        v.setClickable(true);
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                action.run();
            }
        });
        p.v.addView(v, Ui.at(x, 24f, w, 34f));
        p.pieces.add(v);
        return v;
    }

    static String initial() {
        String n = Car.driverName().trim();
        return n.length() == 0 ? Integer.toString(Car.driver) : n.substring(0, 1).toUpperCase(Locale.US);
    }

    void openCodes(Page from) {
        trouble.open(from);
    }

    private void buildCodes() {
        trouble = new TroublePage(this);
        codes = trouble.page;
        Codes.onChange = new Runnable() {
            @Override
            public void run() {
                trouble.changed();
            }
        };
    }

    TextView title(Page p, String t) {
        TextView v = Ui.text(this, t, 24f, 250, 118, 0xfff2f3f4);
        p.v.addView(v, Ui.at(40f, 21f, 500f, 40f));
        p.pieces.add(v);
        return v;
    }

    void buildHome() {
        home = page("Home");
        home.dock = 0;

        ImageView v = new ImageView(this);
        v.setImageBitmap(Ui.bmp("wordmark.png"));
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        home.v.addView(v, Ui.at(30f, 20f, 200f, 30f));
        home.pieces.add(v);
        for (int i = 0; i < ICONS.length; i++) {
            final int k = i;
            // the car on top, everything else under it
            final float cx = 134.4f + i % 5 * 188.8f, cy = i < 5 ? 172f : 360f;
            final Widgets.IconCell cell = new Widgets.IconCell(this, ICONS[i][0], ICONS[i][1]);
            cell.setClickable(true);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    tapIcon(cx, cy, k);
                }
            });
            home.v.addView(cell, Ui.at(cx - Widgets.IconCell.W / 2f, cy - 38f, Widgets.IconCell.W, 150f));
            home.pieces.add(cell);
        }
    }

    private static final String[][] ICONS = {{"status", "Vehicle"}, {"perf", "Performance"}, {"track", "Track"}, {"tech2", "Tech 2"}, {"warn", "Warnings"},
            {"map", "Map"}, {"radio", "Radio"}, {"sound", "Sound"}, {"cam", "Camera"}, {"set", "Settings"}};

    void openIcon(int k) {
        switch (k) {
            case 0:
                go(vehicle);
                break;
            case 1:
                go(perf);
                break;
            case 2:
                openTrack();
                break;
            case 3:
                openTech2();
                break;
            case 4:
                go(warnings);
                break;
            case 5:
                if (MapPage.inside()) go(map);
                else openMaps();
                break;
            case 6:
                launch("com.android.fmradio", "com.acloud.stub.extradio");
                break;
            case 7:
                go(sound);
                break;
            case 8:
                CameraView.open(this);
                break;
            default:
                go(settings);
        }
    }

    /** My gauges, at its page Track. */
    void openTrack() {
        mine.open("track");
    }

    void openTech2() {
        if (JobRun.wantsBack()) tech2.open(home, new Tech2Start(), new Tech2Job(JobRun.Kind.PEDAL));
        else tech2.open(home, new Tech2Start());
        // its pages show the wideband too
        mine.book();
    }

    /** A job that needs the key off and on goes on without its page. When the key is on again its page comes back by itself. */
    private void jobBack() {
        if (built && resumed && !booting && startup == null && cur == home && JobRun.wantsBack() && !HeadUnit.reversing() && !stopOwed()) openTech2();
    }

    void openTires() {
        tires.open(vehicle, new TirePages());
    }

    void tapIcon(float cx, float cy, final int k) {
        if (booting) return;
        ring.setX(Ui.ox + (cx - 56f) * Ui.s);
        ring.setY(Ui.oy + (cy - 56f) * Ui.s);
        ring.setScaleX(1f);
        ring.setScaleY(1f);
        ring.setAlpha(0.95f);
        ring.animate().alpha(0f).scaleX(1.2f).scaleY(1.2f).setStartDelay(0).setDuration(Ui.d(300)).setInterpolator(dec);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                openIcon(k);
            }
        }, 110);
    }

    void buildApps() {
        apps = page("All Apps");
        apps.dock = 1;
        title(apps, "All Apps");
        appsSub = Ui.text(this, "", 13f, 400, 100, Ui.DIM);
        apps.v.addView(appsSub, Ui.at(40f, 57f, 600f, 20f));
        appsChoice = new Choice(this, 1.2f, new Widgets.Tap() {
            @Override
            public void on(int i) {
                setAppsMine(i == 0);
            }
        }, "My order", "A to Z");
        apps.v.addView(appsChoice, Ui.at(856f - appsChoice.wide(), 14f, appsChoice.wide(), 54f));
        apps.pieces.add(appsChoice);
        pillHide = tab(apps, "Hide apps", 868f, 116f, new Runnable() {
            @Override
            public void run() {
                setHideEdit(!hideEdit);
            }
        });
        grid = new AppGrid(this, new AppGrid.Host() {
            @Override
            public boolean mayDrag() {
                return appsMine && !hideEdit;
            }

            @Override
            public void lifted() {
                appsPills();
            }

            @Override
            public void moved(int from, int to) {
                appList.add(to, appList.remove(from));
                appAdapter.notifyDataSetChanged();
            }

            @Override
            public void dropped(int at) {
                appsPills();
                List<String> shown = new ArrayList<String>();
                for (App a : appList) shown.add(a.name());
                android.content.SharedPreferences sp = Prefs.of(LauncherActivity.this);
                sp.edit().putString(AppOrder.LIST, AppOrder.dropped(appNames(), sp.getString(AppOrder.LIST, ""), shown, shown.get(at))).apply();
            }
        });
        appAdapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return appList.size();
            }

            @Override
            public Object getItem(int i) {
                return appList.get(i);
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int i, View old, ViewGroup parent) {
                Widgets.AppCell cell = old instanceof Widgets.AppCell ? (Widgets.AppCell) old : new Widgets.AppCell(LauncherActivity.this);
                App a = appList.get(i);
                cell.set(a.icon, a.label, hideEdit && hidden.contains(a.comp.getPackageName()));
                cell.setPressed(false);
                cell.animate().cancel();
                cell.setTranslationX(0f);
                cell.setTranslationY(0f);
                cell.setAlpha(grid.empty(i) ? 0f : grid.dragging() ? AppGrid.BACK : 1f);
                return cell;
            }
        };
        grid.setAdapter(appAdapter);
        grid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> p, View v, int i, long id) {
                if (hideEdit) {
                    String pkg = appList.get(i).comp.getPackageName();
                    if (!hidden.remove(pkg)) hidden.add(pkg);
                    saveHidden();
                    appAdapter.notifyDataSetChanged();
                    return;
                }
                start(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(appList.get(i).comp));
            }
        });
        apps.v.addView(grid, Ui.at(40f, 78f, 944f, 444f));
        apps.pieces.add(grid);
        appsPills();
    }

    /** Looks which apps there are. Their names and pictures are only read again when one came or went. */
    void loadApps() {
        final List<String> had = appNames();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<App> found = new ArrayList<App>();
                PackageManager pm = getPackageManager();
                Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> all = pm.queryIntentActivities(q, 0);
                List<String> now = new ArrayList<String>();
                for (ResolveInfo ri : all) {
                    if (!ri.activityInfo.packageName.equals(getPackageName())) now.add(new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name).flattenToString());
                }
                if (now.size() == had.size() && had.containsAll(now)) return;
                for (ResolveInfo ri : all) {
                    if (ri.activityInfo.packageName.equals(getPackageName())) continue;
                    App a = new App();
                    a.label = String.valueOf(ri.loadLabel(pm));
                    a.icon = ri.loadIcon(pm);
                    a.comp = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name);
                    found.add(a);
                }
                Collections.sort(found, new Comparator<App>() {
                    @Override
                    public int compare(App x, App y) {
                        return x.label.compareToIgnoreCase(y.label);
                    }
                });
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        // not under his finger
                        if (grid.dragging()) {
                            h.postDelayed(this, 1000);
                            return;
                        }
                        allApps.clear();
                        allApps.addAll(found);
                        filterApps();
                    }
                });
            }
        }, "apps").start();
    }

    /** A to Z */
    private List<String> appNames() {
        List<String> l = new ArrayList<String>();
        for (App a : allApps) l.add(a.name());
        return l;
    }

    private void setAppsMine(boolean mine) {
        if (hideEdit) setHideEdit(false);
        appsMine = mine;
        Prefs.of(this).edit().putBoolean(AppOrder.MINE, mine).apply();
        appsPills();
        filterApps();
    }

    private void appsPills() {
        appsChoice.set(appsMine ? 0 : 1);
        appsSub.setText(hideEdit ? "Touch an app to hide it, or to show it again." : grid.dragging() ? "Let go to drop it here."
                : appsMine ? "Hold an app and drag it to a new place." : "");
    }

    void loadHidden() {
        hidden.clear();
        String saved = Prefs.of(this).getString("hidden", null);
        if (saved == null) {
            hidden.add("com.example.amplifierfan");
        } else {
            for (String pkg : saved.split("\n")) if (pkg.length() > 0) hidden.add(pkg);
        }
    }

    void saveHidden() {
        StringBuilder b = new StringBuilder();
        for (String pkg : hidden) b.append(pkg).append('\n');
        Prefs.of(this).edit().putString("hidden", b.toString()).apply();
    }

    void filterApps() {
        appList.clear();
        List<App> all = new ArrayList<App>(allApps);
        if (appsMine) {
            java.util.Map<String, App> byName = new java.util.HashMap<String, App>();
            for (App x : all) byName.put(x.name(), x);
            List<App> mine = new ArrayList<App>();
            for (String n : AppOrder.sort(appNames(), Prefs.of(this).getString(AppOrder.LIST, ""))) {
                App x = byName.remove(n);
                if (x != null) mine.add(x);
            }
            mine.addAll(byName.values());
            all = mine;
        }
        for (App a : all) if (hideEdit || !hidden.contains(a.comp.getPackageName())) appList.add(a);
        appAdapter.notifyDataSetChanged();
    }

    void setHideEdit(boolean on) {
        hideEdit = on;
        pillHide.set(on ? "Done" : "Hide apps", on);
        appsPills();
        filterApps();
    }

    void buildPerf() {
        perf = page("Performance");

        demoTagPerf = Ui.text(this, "", 13f, 400, 100, Ui.DIM);
        perf.v.addView(demoTagPerf, Ui.at(40f, 60f, 520f, 22f));
        perf.pieces.add(demoTagPerf);

        perfRings = new FrameLayout(this);
        perf.v.addView(perfRings, Ui.full());
        arcOil = new Gauges.Arc(this, "OIL PRESSURE", "PSI", 0f, 80f, 0, 20, 40, 60, 80);
        arcCool = new Gauges.Arc(this, "COOLANT", "°F", 100f, 260f, 100, 140, 180, 220, 260);
        arcOil.what = Car.OIL;
        arcCool.what = Car.COOLANT;
        arcCool.zones(Limits.arcs(Limits.COOLANT, 260f));
        perfRings.addView(arcOil, Ui.at(40f, 70f, 420f, 420f));
        perfRings.addView(arcCool, Ui.at(564f, 70f, 420f, 420f));
        String[] lab = {"INTAKE AIR", "BATTERY", "SIDE G"};
        TextView[] val = new TextView[3];
        for (int i = 0; i < 3; i++) {
            TextView l = Ui.text(this, lab[i], 15f, 400, 100, 0xff7f8892);
            l.setLetterSpacing(0.3f);
            l.setGravity(Gravity.CENTER_HORIZONTAL);
            perfRings.addView(l, Ui.at(432f, 130f + i * 112f, 160f, 22f));
            val[i] = Ui.text(this, "--", 44f, 250, 118, 0xffffffff);
            val[i].setGravity(Gravity.CENTER_HORIZONTAL);
            perfRings.addView(val[i], Ui.at(432f, 154f + i * 112f, 160f, 56f));
        }
        perfIntake = val[0];
        perfBatt = val[1];
        perfLat = val[2];
        perfLine = Ui.text(this, "", 16f, 400, 100, 0xff8d96a0);
        perfLine.setLetterSpacing(0.3f);
        perfLine.setGravity(Gravity.CENTER_HORIZONTAL);
        perfRings.addView(perfLine, Ui.at(40f, 470f, 944f, 26f));
        mine = new GaugePage(this);
        pillIn(perf.v, perf.pieces, "My gauges", 836f, 21f, 148f, 46f, new Runnable() {
            @Override
            public void run() {
                mine.open(null);
            }
        }).big(18f);
    }

    void growRings() {
        final Gauges.Arc[] rs = {arcOil, arcCool};
        for (int i = 0; i < rs.length; i++) {
            final Gauges.Arc r = rs[i];
            r.setGrow(0f);
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setStartDelay(Ui.d(170 + i * 160));
            a.setDuration(Ui.d(560));
            a.setInterpolator(dec);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator va) {
                    r.setGrow((Float) va.getAnimatedValue());
                }
            });
            a.start();
        }
    }

    final BroadcastReceiver wheelKeys = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            byte[] v = i.getByteArrayExtra("canbus_key");
            Report.button(v);
            if (v == null || v.length < 2) return;
            int key = v[0] & 255, status = v[1] & 255;
            if (key != NowPlaying.WHEEL_NEXT && key != NowPlaying.WHEEL_PREV) return;
            if (status == 0) boxSendsRelease = true;

            if (key == NowPlaying.WHEEL_NEXT && (nextDownAt > 0 || (status == 1 && notify != null && notify.popupUp()))) {
                Journal.debug("wheel next " + status + " (phone pop-up up)");
                if (status == 1 && nextDownAt == 0) {
                    nextDownAt = SystemClock.uptimeMillis();
                    h.postDelayed(nextHeld, 1300);
                    return;
                }
                if (status == 2 || status == 0) {
                    long held = SystemClock.uptimeMillis() - nextDownAt;
                    h.removeCallbacks(nextHeld);
                    nextDownAt = 0;
                    if (status == 2 || held >= 600) notify.gone();
                    else Journal.debug("wheel: " + (np == null ? "no card yet" : np.wheel(NowPlaying.WHEEL_NEXT)));
                    return;
                }
                return;
            }
            if (status != 1) return;
            Journal.debug("wheel: " + (np == null ? "no card yet" : np.wheel(key)));
        }
    };

    long nextDownAt;

    boolean boxSendsRelease;

    final Runnable nextHeld = new Runnable() {
        @Override
        public void run() {
            if (nextDownAt == 0) return;
            nextDownAt = 0;
            if (boxSendsRelease) {
                if (notify != null) notify.gone();
            } else {
                Journal.debug("wheel: the box sent no release, so Next counts as a press: "
                        + (np == null ? "no card yet" : np.wheel(NowPlaying.WHEEL_NEXT)));
            }
        }
    };

    void sweepArcs() {
        keyOnSwept = true;
        arcOil.sweep(250);
        arcCool.sweep(400);
    }

    long restartArmedAt;

    void restartLabel(String t) {
        Controls.Form.Item it = sysR.find("restart");
        if (it == null) return;
        it.buttons = new String[]{t};
        sysR.invalidate();
    }

    /** what was last seen of the steering wheel's buttons, one of WheelButtons' words, "" while it works on them */
    private String wheel;

    private final WheelButtons.Done wheelSaid = new WheelButtons.Done() {
        @Override
        public void on(String state) {
            wheel = state;
            wheelLabel();
        }
    };

    private void wheelLabel() {
        Controls.Form.Item it = sysR.find("wheel");
        if (it == null) return;
        String w = wheel == null ? "" : wheel;
        it.buttons = w.isEmpty() || w.equals(WheelButtons.OTHER) ? null : new String[]{w.equals(WheelButtons.RESTART) ? "Restart" : w.equals(WheelButtons.FIXED) ? "Undo" : "Fix"};
        sysR.text("wheel", w.equals(WheelButtons.FIXED) ? "Fixed" : w.equals(WheelButtons.OTHER) ? "Not for this radio" : w.equals(WheelButtons.FAILED) ? "Did not work"
                : w.equals(WheelButtons.RESTART) ? "Done" : w.equals(WheelButtons.STOCK) ? "As delivered" : "One moment");
        sysR.invalidate();
    }

    private void wheelAsked() {
        String w = wheel == null ? "" : wheel;
        if (w.isEmpty() || w.equals(WheelButtons.OTHER)) return;
        if (w.equals(WheelButtons.RESTART)) {
            restartNow();
            return;
        }
        wheel = "";
        wheelLabel();
        if (w.equals(WheelButtons.FIXED)) WheelButtons.undo(this, wheelSaid);
        else WheelButtons.fix(this, wheelSaid);
    }

    void restartAsked() {
        long now = SystemClock.elapsedRealtime();
        if (now - restartArmedAt > 4000L) {
            restartArmedAt = now;
            restartLabel("Tap again");
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (SystemClock.elapsedRealtime() - restartArmedAt >= 4000L) restartLabel("Restart");
                }
            }, 4100);
            return;
        }
        restartNow();
    }

    private void restartNow() {
        restartArmedAt = 0;
        restartLabel("Restarting");
        Journal.note("head unit: restart asked in Settings");
        RootJob.run(this, "reboot", "sync\necho rebooting > $STATE\nsleep 1\nreboot", "rebooting", "Settings restart");
    }

    void keyCameOn() {
        PhoneNotes.muteKeyOff = false;
        keyOnAt = SystemClock.elapsedRealtime();
        keyOnSwept = false;
        if (cur == perf && built) sweepArcs();
    }

    TextView textAt(String t, float size, int wght, int wdth, int color, float x, float baseline, float w) {
        TextView v = Ui.text(this, t, size, wght, wdth, color);
        android.graphics.Paint.FontMetrics fm = Ui.paint(size, wght, wdth, color, android.graphics.Paint.Align.LEFT).getFontMetrics();
        v.setLayoutParams(Ui.at(x, baseline + fm.ascent, w, fm.descent - fm.ascent + 4f));
        return v;
    }

    CarSpin carSpin;
    ShowPage show;
    TractionPage tractionPage;
    CarControlsPage controls;
    ServicePage service;
    WeatherPage weather;
    FeedbackPage feedback;
    private Widgets.Turntable turntable;
    /** only in a build that has it switched on */
    CarTestPage carTest;

    /** Whatever a page holds down in the car right now is let go. */
    private void letGo(String why) {
        if (controls != null) controls.left(why);
        if (tractionPage != null) tractionPage.left(why);
        if (carTest != null) carTest.left(why);
        if (tech2 != null) tech2.left(why);
        if (tires != null) tires.left(why);
    }

    /** the Tech 2 with all its pages, and the tires with theirs */
    Deck tech2, tires;

    /** One of the two, when it is in front. */
    private Deck deck(Page p) {
        return tech2 != null && p == tech2.page ? tech2 : tires != null && p == tires.page ? tires : null;
    }

    /** Something is on in the car from the page in front, or a job of it goes on: another page would end it. */
    boolean jobOn() {
        return deck(cur) != null && deck(cur).ends();
    }

    private void buildDecks() {
        tech2 = new Deck(this, "Tech 2");
        tires = new Deck(this, "Tires");
    }

    GaugePage mine;
    TroublePage trouble;
    TextView carLine;
    CarPicker carPicker;

    final CarPicker.Host carHost = new CarPicker.Host() {
        @Override
        public void carChanged(boolean color) {
            if (color) carSpin.reload();
            carLine.setText(CarLook.line);
            carPicker.fill();
            // not his own text: this line may go out with a report
            Journal.note("car: " + CarLook.NAME[CarLook.color] + ", " + (CarLook.year == 0 ? "no year" : CarLook.year));
        }

        @Override
        public void editLine() {
            editName(CAR_LINE);
        }
    };

    void buildVehicle() {
        vehicle = page("Vehicle");
        turntable = new Widgets.Turntable(this);
        vehicle.v.addView(turntable, Ui.at(Widgets.Turntable.X, Widgets.Turntable.Y, Widgets.Turntable.W, Widgets.Turntable.H));
        carSpin = new CarSpin(this);
        vehicle.v.addView(carSpin, Ui.at(404f, 146f, 612f, 339f));
        ImageView v = new ImageView(this);
        if (Config.CAR_BADGE.length() > 0) v.setImageBitmap(Ui.bmp(Config.CAR_BADGE));
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        vehicle.v.addView(v, Ui.at(30f, 20f, 200f, 30f));
        TextView name = textAt(Config.CAR_NAME, 34f, 250, 118, 0xfff2f3f4, 36f, 96f, 300f);
        vehicle.v.addView(name);
        carLine = textAt(CarLook.line, 15f, 300, 100, 0xffb9bcc0, 36f, 126f, 340f);
        vehicle.v.addView(carLine);
        readings = new Widgets.Readings(this,
                new String[]{"Fuel level", "Trip A", "Range", "Trip B", "Average economy", "Oil life", "Instant economy", "Oil pressure",
                        "Fuel used", "Battery", "Average speed", "Outside"},
                new String[]{"%", "mi", "mi", "mi", "mpg", "%", "mpg", "psi", "gal", "V", "mph", "°F"});

        readings.holdable(1, 3, 8);
        readings.held = new Widgets.Readings.Held() {
            @Override
            public void on(int i) {
                int which = i == 1 ? Trip.A : i == 3 ? Trip.B : Trip.FUEL;
                boolean made = Car.demoNow();
                if (made) Car.demoZero[which] = true;
                else {
                    CarLink.settleTrip();
                    Trip.reset(which);
                }
                Journal.debug("trip: " + (which == Trip.A ? "Trip A" : which == Trip.B ? "Trip B" : "Fuel used") + " set to zero"
                        + (made ? " (demo number)" : ""));
                Car.tick(0f);
                tick.run();
            }
        };
        vehicle.v.addView(readings, Ui.at(Widgets.Readings.X, Widgets.Readings.Y, Widgets.Readings.W, Widgets.Readings.H));
        Collections.addAll(vehicle.pieces, v, name, carLine, readings, turntable, carSpin);
        show = new ShowPage(this);
        String[] word = {"Tires", "Light show", "Service", "Traction", "Car controls"};
        float[][] at = {{648f, 21f}, {824f, 21f}, {472f, 82f}, {648f, 82f}, {824f, 82f}};
        for (int i = 0; i < word.length; i++) {
            final int k = i;
            pillIn(vehicle.v, vehicle.pieces, word[i], at[i][0], at[i][1], 160f, 46f, new Runnable() {
                @Override
                public void run() {
                    if (k == 0) openTires();
                    else if (k == 1) show.open();
                    else if (k == 2) service.open();
                    else if (k == 3) tractionPage.open();
                    else controls.open();
                }
            });
        }
        service = new ServicePage(this);
        tractionPage = new TractionPage(this);
        controls = new CarControlsPage(this);
        buildDecks();
    }

    /** The turning car has 72 pictures: there is one of it, and the page that comes up takes it along. */
    private void carTo(Page p) {
        if (carSpin.getParent() == p.v) return;
        for (View v : new View[]{carSpin, turntable}) {
            v.animate().cancel();
            ((ViewGroup) v.getParent()).removeView(v);
            p.v.addView(v, 0);
            v.setAlpha(1f);
            v.setTranslationY(0f);
            v.setVisibility(View.VISIBLE);
        }
        carThere = true;
    }

    private boolean carThere = true;

    /** Something else stands in its place, or it is back. soft: it comes and goes like a page. */
    void carShown(boolean is, boolean soft) {
        if (is == carThere) return;
        carThere = is;
        List<View> car = java.util.Arrays.<View>asList(turntable, carSpin);
        for (final View v : car) {
            v.animate().cancel();
            v.setAlpha(1f);
            v.setTranslationY(0f);
            v.setVisibility(is || soft ? View.VISIBLE : View.INVISIBLE);
            if (!is && soft) v.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(200)).withLayer().withEndAction(new Runnable() {
                @Override
                public void run() {
                    v.setVisibility(View.INVISIBLE);
                }
            });
        }
        if (is && soft) settleViews(car, 120);
    }

    /** The mode tag is not on the map, not where the page itself says the mode, and not over a gauge page that is being edited. */
    private boolean tagless(Page p) {
        return p == map || (tractionPage != null && p == tractionPage.page) || deck(p) != null || p == mine.page && mine.covered();
    }

    /** Google Maps or Waze, whichever was picked in Settings. */
    void openMaps() {
        launch(MapButton.order(Prefs.of(this).getInt(MapButton.KEY, 0)));
    }

    private boolean there(String pkg) {
        return getPackageManager().getLaunchIntentForPackage(pkg) != null;
    }

    void openMusic() {
        launch(Config.MUSIC_APPS.split(" "));
    }

    void buildMap() {
        map = page("Map");
        mapFrame = new MapPage.Frame(this);
        mapFrame.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!mapUp) openMap();
            }
        });
        map.v.addView(mapFrame, Ui.at(MapPage.X, MapPage.Y, MapPage.W_FULL, MapPage.H));
        mapCard = new MapPage.Card(this, np, new MapPage.Card.Host() {
            @Override
            public void openMusic() {
                LauncherActivity.this.openMusic();
            }
        });
        map.v.addView(mapCard, Ui.at(MapPage.Card.X, MapPage.Card.Y, MapPage.Card.W, MapPage.Card.H));
        map.pieces.add(mapCard);
        np.onChange = new Runnable() {
            @Override
            public void run() {
                mapCard.invalidate();
            }
        };
    }

    boolean mapWanted() {
        return built && started && cur == map && !booting && stop.getVisibility() != View.VISIBLE && !mode.active()
                && openShown == 0 && !lampShown && driverCard.getVisibility() != View.VISIBLE && nameCard == null;
    }

    final Runnable mapOpener = new Runnable() {
        @Override
        public void run() {
            if (mapWanted() && !mapUp) openMap();
        }
    };

    final Runnable mapKill = new Runnable() {
        @Override
        public void run() {
            if (!mapUp) finishActivity(MapPage.REQ);
        }
    };

    /** Work that can wait until the screen is up. Most of it goes through the radio's root helper, one job after another. */
    final Runnable afterStart = new Runnable() {
        @Override
        public void run() {
            LauncherActivity a = LauncherActivity.this;
            // the first-start screen does that itself
            if (firstStart == null && !Setup.skipped(a)) HeadUnit.allow(a, new RootJob.Done() {
                @Override
                public void on(String state) {
                    h.post(setupLook);
                }
            });
            // where the helper gives the rights nobody has to be asked: it has its time, and little of it on a radio that may have none
            h.postDelayed(setupLook, RadioKind.same(a) ? 20000L : 3000L);
            Gps.start(a);
            HomeGuard.afterStart(a);
            ZLink.afterStart(a);
            Clock.check(a, "start");
            // the radio may have been switched off before the trips were written into the settings
            Counters.toSettings(false);
            SteadyAudio.apply(a);
            MusicGuard.start(a, np);
            if (a.feedback != null) h.postDelayed(a.feedback.owed, 60000L);
            Addon.get().afterStart(a);
            Update.settle(a);
            if (newsDue()) h.postDelayed(newsLook, 5000L);
            else Prefs.of(a).edit().putString(NEWS, NEWS_OF).apply();
            weatherHint(false);
            Keep.well(a);
            h.postDelayed(updateLook, 45000);
            // what the start has needed and nobody needs any more
            h.postDelayed(lightAtHome, 12000);
            // the right to use the GPS may only have come with allow()
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    Gps.start(LauncherActivity.this);
                }
            }, 20000);
        }
    };

    /** The word "Weather" over the temperature: at the first ten starts, and until he has tapped it once. */
    private static final String HINTS = "_weatherHint";

    private void weatherHint(boolean tapped) {
        int n = Prefs.of(this).getInt(HINTS, 0);
        if (n < 10) Prefs.of(this).edit().putInt(HINTS, tapped ? 10 : n + 1).apply();
        status.hint(!tapped && n < 10);
    }

    final Runnable mapWarm = new Runnable() {
        @Override
        public void run() {
            if (!resumed || booting || cur == map) return;
            try {
                if (MapPage.inside()) sendBroadcast(new Intent(MapPage.WARM).setPackage(MapPage.PKG).addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES));
            } catch (Exception e) {
                Journal.warn("map warm: " + e);
            }
            // another player beside the one that plays may be too much for 1 GB
            if (!Room.little) Warm.media(LauncherActivity.this);
        }
    };

    void mapSoon() {
        h.removeCallbacks(mapOpener);
        h.postDelayed(mapOpener, 60);
    }

    void openMap() {
        h.removeCallbacks(mapOpener);
        h.removeCallbacks(mapKill);
        if (mapUp || !mapWanted()) return;
        Intent i = new Intent().setComponent(new ComponentName(MapPage.PKG, MapPage.CLS));
        i.putExtra("x", Math.round(Ui.ox + MapPage.X * Ui.s)).putExtra("y", Math.round(Ui.oy + MapPage.Y * Ui.s))
                .putExtra("w", Ui.px(MapPage.W)).putExtra("wFull", Ui.px(MapPage.W_FULL)).putExtra("h", Ui.px(MapPage.H))
                .putExtra("round", MapPage.ROUND * Ui.s).putExtra("scale", Ui.s).putExtra("ox", Ui.ox).putExtra("oy", Ui.oy)
                .putExtra("full", mapFull).putExtra("scheme", Theme.cur.key).putExtra("accent", Theme.cur.acc)
                .putExtra("inset", banner.getVisibility() == View.VISIBLE ? Ui.px(MapPage.BANNER) : 0);
        try {
            startActivityForResult(i, MapPage.REQ);
            overridePendingTransition(android.R.anim.fade_in, 0);
            mapUp = true;
            mapLive++;
            mapAsked = SystemClock.uptimeMillis();
            mapFrame.setNote("");
        } catch (Exception e) {
            Journal.warn("map: " + e);
            mapFrame.setNote("The map app is not on this radio.");
        }
    }

    void closeMap() {
        h.removeCallbacks(mapOpener);
        if (!mapUp) return;
        mapUp = false;
        mapTell("close", 0);
        h.removeCallbacks(mapKill);
        h.postDelayed(mapKill, 700);
    }

    void mapTell(String cmd, int px) {
        sendBroadcast(new Intent(MapPage.CMD).setPackage(MapPage.PKG).putExtra("cmd", cmd).putExtra("px", px));
    }

    void setMapFull(boolean full) {
        mapFull = full;
        h.removeCallbacks(mapCovered);
        mapCard.animate().cancel();
        mapCard.setTranslationY(0f);
        if (full) {
            h.postDelayed(mapCovered, 260);
        } else {
            mapFrame.setFull(false);
            mapCard.setAlpha(1f);
            mapCard.setVisibility(View.VISIBLE);
        }
        np.setQuiet(cur == map && !full);
    }

    final Runnable mapCovered = new Runnable() {
        @Override
        public void run() {
            if (!mapFull) return;
            mapFrame.setFull(true);
            mapCard.setVisibility(View.INVISIBLE);
        }
    };

    void buildSound() {
        sound = page("Sound");
        title(sound, "Sound");
        soundSub = sub(sound, "");
        soundL = new Controls.Form(this);
        soundR = new Controls.Form(this);
        Controls.Form.Fmt signed = new Controls.Form.Fmt() {
            @Override
            public String of(int v) {
                return Sound.signed(v);
            }
        };
        soundL.group("Tone");
        soundL.slider("bass", "Bass", -6, 6, signed);
        soundL.slider("mid", "Mid", -6, 6, signed);
        soundL.slider("treble", "Treble", -6, 6, signed);
        soundL.seg("preset", "Preset", "1", "2", "3");
        soundL.group("Surround");
        soundL.seg("field", "Sound field", Sound.FIELDS);
        soundL.sw("auto", "Automatic volume");
        soundR.group("Position");
        soundR.slider("balance", "Balance", -15, 15, new Controls.Form.Fmt() {
            @Override
            public String of(int v) {
                return Sound.side(v, "Left", "Right");
            }
        });
        soundR.slider("fade", "Fade", -15, 15, new Controls.Form.Fmt() {
            @Override
            public String of(int v) {
                return Sound.side(v, "Rear", "Front");
            }
        });
        soundR.group("Levels");
        soundR.slider("volume", "Amplifier volume", 0, 28, null);
        soundR.slider("nav", "Navigation voice", 0, 28, null);
        soundR.seg("chimes", "Chimes", "Normal", "Louder");

        soundR.seg("reverse", "Audio in reverse", "Muted", "Uninterrupted");
        soundR.sw("awake", "Keep the first word of prompts");
        Controls.Form.Change ch = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                if (it.id.equals("preset")) {
                    Sound.preset = it.value;
                    Sound.changed(LauncherActivity.this);
                    Sender.radio(Sound.frames(it.id, Sound.volume));
                    fillSound();
                    return;
                }
                int volumeFrom = Sound.volume;
                int[] tone = Sound.tone[Sound.preset];
                if (it.id.equals("bass")) tone[0] = it.value;
                else if (it.id.equals("mid")) tone[1] = it.value;
                else if (it.id.equals("treble")) tone[2] = it.value;
                else if (it.id.equals("field")) Sound.field = it.value;
                else if (it.id.equals("auto")) Sound.auto = it.value != 0;
                else if (it.id.equals("balance")) Sound.balance = it.value;
                else if (it.id.equals("fade")) Sound.fade = it.value;
                else if (it.id.equals("volume")) Sound.volume = it.value;
                else if (it.id.equals("nav")) Sound.nav = it.value;
                else if (it.id.equals("chimes")) Sound.chimesLoud = it.value != 0;
                else if (it.id.equals("reverse")) {
                    HeadUnit.soundInReverse(LauncherActivity.this, it.value != 0);
                    return;
                } else if (it.id.equals("awake")) {
                    SteadyAudio.want(LauncherActivity.this, it.value != 0);
                    return;
                }
                Sound.changed(LauncherActivity.this);
                if (it.id.equals("chimes") && !CarLink.talking()) Sound.chimesChanged();
                Sender.radio(Sound.frames(it.id, volumeFrom));
            }
        };
        soundL.change = ch;
        soundR.change = ch;
        sound.v.addView(soundL, Ui.at(40f, 104f, 452f, 280f));
        sound.v.addView(soundR, Ui.at(532f, 104f, 452f, 330f));
        sound.pieces.add(soundL);
        sound.pieces.add(soundR);
        fillSound();
    }

    void fillSound() {
        soundSub.setText("");
        int[] tone = Sound.tone[Sound.preset];
        soundL.set("bass", tone[0]);
        soundL.set("mid", tone[1]);
        soundL.set("treble", tone[2]);
        soundL.set("preset", Sound.preset);
        soundL.set("field", Sound.field);
        soundL.set("auto", Sound.auto);
        soundR.set("balance", Sound.balance);
        soundR.set("fade", Sound.fade);
        soundR.set("volume", Sound.volume);
        soundR.set("nav", Sound.nav);
        soundR.set("chimes", Sound.chimesLoud);
        soundR.set("awake", SteadyAudio.wanted(this));
        soundR.set("reverse", HeadUnit.soundInReverse(this));
    }

    void buildSettings() {
        settings = page("Settings");
        title(settings, "Settings");
        // four of them end where the mode tag in the middle begins
        tabDisplay = tab(settings, "Display", 616f, 86f, new Runnable() {
            @Override
            public void run() {
                settingsTab(0, true);
            }
        });
        tabVehicle = tab(settings, "Vehicle", 710f, 86f, new Runnable() {
            @Override
            public void run() {
                settingsTab(1, true);
            }
        });
        tabOptions = tab(settings, "Options", 804f, 86f, new Runnable() {
            @Override
            public void run() {
                settingsTab(3, true);
            }
        });
        tabSystem = tab(settings, "System", 898f, 86f, new Runnable() {
            @Override
            public void run() {
                settingsTab(2, true);
            }
        });
        setHead.addAll(settings.pieces);
        for (int i = 0; i < 4; i++) setPieces.add(new ArrayList<View>());

        setDisplay = new FrameLayout(this);
        settings.v.addView(setDisplay, Ui.full());
        List<View> dp = setPieces.get(0);
        TextView lead = Ui.text(this, "Pick a color for the screens and gauges.", 15f, 300, 100,
                0xffb9bcc0);
        setDisplay.addView(lead, Ui.at(40f, 64f, 620f, 26f));
        dp.add(lead);
        for (int i = 0; i < Theme.ALL.length; i++) {
            final Theme th = Theme.ALL[i];
            Widgets.ThemeTile t = new Widgets.ThemeTile(this, th);
            t.setClickable(true);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setTheme(th);
                }
            });
            setDisplay.addView(t, Ui.at(40f + i * 191f, 104f, 180f, 230f));
            dp.add(t);
            tiles.add(t);
        }

        lookForm = new Controls.Form(this);
        Controls.Form.Item bgRow = lookForm.slider("bg", "Background", 0, Look.MAX, new Controls.Form.Fmt() {
            @Override
            public String of(int v) {
                return v == 0 ? "Off" : "";
            }
        });
        bgRow.marks = true;
        bgRow.value = Look.step;
        lookForm.change = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                setLook(it.value);
            }
        };
        setDisplay.addView(lookForm, Ui.at(40f, 346f, 452f, 38f));
        dp.add(lookForm);

        Dim.load(this);
        nightForm = new Controls.Form(this);
        Controls.Form.Item nightRow = nightForm.slider("night", "Night brightness", 5, 100, new Controls.Form.Fmt() {
            @Override
            public String of(int v) {
                return v + "%";
            }
        });
        nightRow.value = Dim.pct;
        nightForm.change = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                Dim.setPct(LauncherActivity.this, it.value);
            }
        };
        setDisplay.addView(nightForm, Ui.at(512f, 346f, 452f, 38f));
        dp.add(nightForm);
        pillDemo = pillIn(setDisplay, dp, "", 40f, 400f, 224f, 46f, new Runnable() {
            @Override
            public void run() {
                Car.setDemo(LauncherActivity.this, !Car.demo);
                if (!Car.demo) {
                    Car.demoHot = 0;
                    Car.demoSpeed = 0f;
                    clearWarnings();
                }
                refreshDemo();
            }
        });

        pillIn(setDisplay, dp, "Play start-up show", 280f, 400f, 224f, 46f, new Runnable() {
            @Override
            public void run() {
                startBoot(Startup.WAKE);
            }
        });
        pillIn(setDisplay, dp, "Android settings", 520f, 400f, 224f, 46f, new Runnable() {
            @Override
            public void run() {
                Intent i = new Intent(android.provider.Settings.ACTION_SETTINGS);
                if (i.resolveActivity(getPackageManager()) != null) start(i);
                else launch("com.xyauto.Settings");
            }
        });
        pillHome = pillIn(setDisplay, dp, "", 760f, 400f, 224f, 46f, new Runnable() {
            @Override
            public void run() {
                // without a working home screen of ours the radio would be left with none
                if (HomeGuard.factoryOn(LauncherActivity.this) && !Setup.isHome(LauncherActivity.this)) {
                    verText.setText("First make CTS-V the home screen: Settings, System, Set up this radio.");
                    return;
                }
                HomeGuard.set(LauncherActivity.this, !HomeGuard.factoryOn(LauncherActivity.this));
                pillHome.set("One moment", false);
                // the label follows what Android says afterwards
                for (int s = 3; s <= 15; s += 3) h.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        homeLabel();
                    }
                }, s * 1000L);
            }
        });
        homeLabel();
        verText = Ui.text(this, "CTS-V launcher " + versionName() + ". "
                + Prefs.of(this).getString("lastBoot", ""), 13f, 400, 100, Ui.FAINT);
        verText.setMaxLines(2);
        setDisplay.addView(verText, Ui.at(512f, 462f, 472f, 40f));
        dp.add(verText);

        setVehicle = new FrameLayout(this);
        setVehicle.setVisibility(View.INVISIBLE);
        settings.v.addView(setVehicle, Ui.full());
        vehForm = new Controls.Form(this);
        vehForm.group("The car");
        vehForm.value("oilReset", "Oil life", "Reset");
        vehForm.value("carMenu", "Locks, lights and seats", "Open");
        vehForm.change = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                if (it.id.equals("carMenu")) openCarMenu();
                else oilResetTap(it);
            }
        };
        setVehicle.addView(vehForm, Ui.at(40f, 82f, 944f, 92f));
        setPieces.get(1).add(vehForm);

        drlForm = new Controls.Form(this);
        drlForm.group("");
        drlForm.seg("drl", "Daytime running lights", Drl.LABELS);
        drlForm.find("drl").value = -1;
        drlForm.change = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                if (it.value >= 0 && it.value < Drl.ORDER.length) Drl.choose(Drl.ORDER[it.value]);
                fillDrl();
            }
        };
        Drl.onChange = new Runnable() {
            @Override
            public void run() {
                fillDrl();
            }
        };
        setVehicle.addView(drlForm, Ui.at(40f, 184f, 944f, 66f));
        setPieces.get(1).add(drlForm);
        carPicker = new CarPicker(this, carHost, true);
        setVehicle.addView(carPicker, Ui.at(40f, 262f, CarPicker.W, CarPicker.H));
        setPieces.get(1).add(carPicker);

        setSystem = new FrameLayout(this);
        setSystem.setVisibility(View.INVISIBLE);
        settings.v.addView(setSystem, Ui.full());
        sysL = new Controls.Form(this);
        sysR = new Controls.Form(this);
        sysL.group("Units");
        sysL.seg("units", "Units", "Miles, °F", "Kilometers, °C");
        sysL.group("Drivers");
        sysL.value("name1", "Driver 1", "Edit");
        sysL.value("name2", "Driver 2", "Edit");

        sysL.group("Phone");
        Addon.get().rows(sysL);
        sysL.sw("phoneNotify", "Phone notifications");
        sysL.value("phone", "Phone", "Options");
        sysL.group("First start");
        sysL.value("setup", "Set up this radio", "Open");
        sysR.group("The car");
        // no row of its own: the page is full
        sysR.value("conn", "Connection", "Help");
        sysR.sw("sending", "Sending to the car");
        sysR.sw("boxPower", "USB power");
        sysR.value("unknown", "Car messages", "Bus log");
        sysR.value("codes", "Troubleshooting", "Open");

        sysR.group("Radio");
        sysR.value("wheel", "Steering wheel buttons", "Fix");
        sysR.sw("zlink", "Phone link (ZLink)");
        sysR.value("version", "Launcher");
        sysR.find("version").buttons = Update.on() ? new String[]{"Check", "More"} : new String[]{"More"};

        sysR.value("restart", "This radio", "Restart");
        Controls.Form.Change sch = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                if (Addon.get().touched(LauncherActivity.this, it)) return;
                if (it.id.equals("units")) setUnits(it.value != 0);
                else if (it.id.equals("name1")) editName(1);
                else if (it.id.equals("name2")) editName(2);
                else if (it.id.equals("unknown")) go(buslog);
                else if (it.id.equals("restart")) restartAsked();
                else if (it.id.equals("setup")) openSetup();
                else if (it.id.equals("version")) {
                    if (Update.on() && button == 0) updateAsked();
                    else openSupport();
                }
                else if (it.id.equals("wheel")) wheelAsked();
                else if (it.id.equals("codes")) openCodes(settings);
                else if (it.id.equals("conn")) {
                    if (it.buttons[button].equals("Help")) noData();
                    else carTest.open();
                }
                else if (it.id.equals("zlink")) ZLink.set(LauncherActivity.this, it.value != 0);
                else if (it.id.equals("phoneNotify")) {
                    Prefs.of(LauncherActivity.this).edit().putBoolean("phoneNotify", it.value != 0).apply();
                    if (it.value != 0) PhoneLink.start(LauncherActivity.this);
                    else {
                        PhoneLink.stop();
                        if (notify != null) notify.close();
                    }
                    fillSystem();
                } else if (it.id.equals("phone")) openPhoneOptions();
                else if (it.id.equals("boxPower")) CarLink.switchPower(LauncherActivity.this, it.value != 0);
                else if (it.id.equals("sending")) {
                    Prefs.of(LauncherActivity.this).edit().putBoolean("sending", it.value != 0).apply();
                    Sender.allow(it.value != 0);
                }
            }
        };
        sysL.change = sch;
        sysR.change = sch;

        setSystem.addView(sysL, Ui.at(40f, 104f, 452f, 400f));
        setSystem.addView(sysR, Ui.at(532f, 104f, 452f, 400f));
        setPieces.get(2).add(sysL);
        setPieces.get(2).add(sysR);
        buildOptions();
        settingsTab(0, false);
    }

    /** Settings, Options: what happens by itself. */
    private void buildOptions() {
        setOptions = new FrameLayout(this);
        setOptions.setVisibility(View.INVISIBLE);
        settings.v.addView(setOptions, Ui.full());
        optL = new Controls.Form(this);
        optR = new Controls.Form(this);
        optL.group("Start");
        optL.sw("sweep", "Gauge needles sweep at start");
        optL.group("Buttons");
        optL.seg("mapApp", "Map button opens", MapButton.NAMES);
        if (StayOn.here()) {
            optR.group("Key off. Not tried on the car yet, it may not hold");
            String[] t = new String[StayOn.MINUTES.length];
            for (int i = 0; i < t.length; i++) t[i] = i == 0 ? "Off" : StayOn.MINUTES[i] + " min";
            optR.seg("stayOn", "Radio stays on after key off", t);
        }
        optR.group("Weather");
        optR.seg("stormAlerts", "Storm alerts", "All", "Serious only", "Off");
        optR.group("Help");
        if (Report.on()) {
            optR.value("report", "Something doesn't work", "Report");
            optR.value("going", "How's it going?", "Tell me");
        }
        optR.value("nodata", "No data from the car?", "Help");
        optR.value("news", "What's new", "Show");
        Controls.Form.Change change = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                if (it.id.equals("stormAlerts")) Weather.choice(WeatherPage.CHOICE[it.value]);
                else if (it.id.equals("report")) openReport();
                else if (it.id.equals("going")) feedback.open();
                else if (it.id.equals("nodata")) noData();
                else if (it.id.equals("news")) whatsNew();
                else if (it.id.equals("mapApp")) {
                    Prefs.of(LauncherActivity.this).edit().putInt(MapButton.KEY, it.value).apply();
                    fillMapButton();
                } else if (it.id.equals("sweep")) {
                    AtStart.sweep = it.value != 0;
                    Prefs.of(LauncherActivity.this).edit().putBoolean("startSweep", AtStart.sweep).apply();
                } else if (it.id.equals("stayOn")) {
                    StayOn.minutes = StayOn.MINUTES[it.value];
                    Prefs.of(LauncherActivity.this).edit().putInt("stayOnMin", StayOn.minutes).apply();
                    // "Off" also ends one that is running
                    if (it.value == 0) StayOn.end("you switched it off");
                }
            }
        };
        optL.change = change;
        optR.change = change;
        setOptions.addView(optL, Ui.at(40f, 104f, 452f, 400f));
        setOptions.addView(optR, Ui.at(532f, 104f, 452f, 400f));
        // under the last row on the left
        mapNote = Ui.text(this, "", 12.5f, 400, 100, Ui.AMBER);
        setOptions.addView(mapNote, Ui.at(40f, 236f, 452f, 20f));
        setPieces.get(3).add(mapNote);
        setPieces.get(3).add(optL);
        setPieces.get(3).add(optR);
    }

    private void fillOptions() {
        // an app may have come or gone since the last look
        fillMapButton();
        optL.set("sweep", AtStart.sweep);
        for (int i = 0; i < WeatherPage.CHOICE.length; i++) if (WeatherPage.CHOICE[i] == Weather.choice()) optR.set("stormAlerts", i);
        for (int i = 0; i < StayOn.MINUTES.length; i++) if (StayOn.MINUTES[i] == StayOn.minutes) optR.set("stayOn", i);
    }

    Widgets.Pill pillHome;

    /** The radio's own home screen can be switched off, and on again. */
    void homeLabel() {
        boolean on = HomeGuard.factoryOn(this);
        pillHome.set(on ? "Radio's own home screen: on" : "Radio's own home screen: off", on);
    }

    void settingsTab(int tab, boolean animate) {
        setTab = tab;
        tabDisplay.set("Display", tab == 0);
        tabVehicle.set("Vehicle", tab == 1);
        tabSystem.set("System", tab == 2);
        tabOptions.set("Options", tab == 3);
        View[] boxes = {setDisplay, setVehicle, setSystem, setOptions};
        for (int i = 0; i < boxes.length; i++) boxes[i].setVisibility(i == tab ? View.VISIBLE : View.INVISIBLE);
        settings.pieces.clear();
        settings.pieces.addAll(setHead);
        settings.pieces.addAll(setPieces.get(tab));
        if (tab == 1) {
            fillVehicle();
            Drl.read();
        }
        if (tab == 3) fillOptions();
        if (tab == 2) {
            fillSystem();
            wheelLabel();
            // what is being changed right now, or waits for a restart, is not looked at
            if (wheel == null || !(wheel.isEmpty() || wheel.equals(WheelButtons.RESTART))) WheelButtons.look(this, wheelSaid);
        }
        if (animate) settleViews(setPieces.get(tab), 40);
    }

    private long oilResetArmedAt;
    private final Runnable oilResetDisarm = new Runnable() {
        @Override
        public void run() {
            oilResetArmedAt = 0;
            Controls.Form.Item it = vehForm.find("oilReset");
            if (it != null) it.buttons = new String[]{"Reset"};
            vehForm.invalidate();
        }
    };

    private void oilResetTap(Controls.Form.Item it) {
        long now = android.os.SystemClock.elapsedRealtime();
        h.removeCallbacks(oilResetDisarm);
        if (oilResetArmedAt == 0 || now - oilResetArmedAt > 4000L) {
            oilResetArmedAt = now;
            it.buttons = new String[]{"Tap again"};
            vehForm.invalidate();
            h.postDelayed(oilResetDisarm, 4000L);
            return;
        }
        oilResetArmedAt = 0;
        it.buttons = new String[]{"Reset"};
        boolean moving = Car.moving(), sent = !moving && Sender.oilLifeReset();
        if (sent) ServiceLog.oilReset();
        Journal.note("oil life reset " + (sent ? "sent" : "not sent: the car is moving, is not connected, or the launcher may not send now"));
        vehForm.text("oilReset", sent ? "Reset sent" : moving ? "Only while you're parked" : "The car isn't connected");
        vehForm.invalidate();
    }

    void fillDrl() {
        if (drlForm == null) return;
        int now = Drl.current(), at = -1;
        for (int i = 0; i < Drl.ORDER.length; i++) if (Drl.ORDER[i] == now) at = i;
        drlForm.find("drl").value = at;
        Controls.Form.Item g = drlForm.items.get(0);
        g.label = Drl.status;
        drlForm.invalidate();
    }

    void fillVehicle() {
        Car.tick(0f);
        vehForm.text("oilReset", Float.isNaN(Car.oilLife) ? "--" : Math.round(Car.oilLife) + "%");
        vehForm.invalidate();
        fillDrl();
    }

    private TextView mapNote;

    private void fillMapButton() {
        int pick = Prefs.of(this).getInt(MapButton.KEY, 0) == 1 ? 1 : 0;
        optL.set("mapApp", pick);
        mapNote.setText(MapButton.note(pick, there(MapButton.APPS[0]), there(MapButton.APPS[1])));
    }

    void fillSystem() {
        sysL.set("units", Units.metric ? 1 : 0);
        sysL.text("name1", Car.name[0]);
        sysL.text("name2", Car.name[1]);
        Addon.get().fill(sysL);
        sysL.set("phoneNotify", NotifyCard.enabled(this));
        sysL.text("phone", PhoneLink.status);
        sysR.text("conn", CarLink.open() ? CarLink.adapter() : "Not connected");
        String[] can = CarLink.open() ? CarTest.on ? new String[]{"Car test"} : new String[0] : CarTest.on ? new String[]{"Help", "Car test"} : new String[]{"Help"};
        Controls.Form.Item conn = sysR.find("conn");
        if (!java.util.Arrays.equals(can, conn.buttons)) {
            conn.buttons = can;
            conn.x0 = null;
            sysR.invalidate();
        }
        sysR.set("sending", Prefs.of(this).getBoolean("sending", true));
        sysR.set("boxPower", Prefs.of(this).getBoolean("boxPower", true));
        sysR.set("zlink", ZLink.on(this) ? 1 : 0);
        sysR.text("unknown", String.format(Locale.US, "%,d, %,d unknown", BusLog.heard, BusLog.unknown()));
        String said = !Update.said.isEmpty() ? ", " + Update.said.substring(0, 1).toLowerCase(Locale.US) + Update.said.substring(1) : "";
        sysR.text("version", versionName() + said);
        if (Update.on()) sysR.find("version").buttons[0] = Update.news.isEmpty() ? "Check" : "Update";
        if (supL != null && cur == support) fillSupport();
    }

    void setUnits(boolean metric) {
        Units.metric = metric;
        Prefs.of(this).edit().putBoolean("metric", metric).apply();
        applyUnits();
    }

    void applyUnits() {
        for (int i : new int[]{1, 2, 3}) readings.unit(i, Units.distU());
        readings.unit(4, Units.econU());
        readings.unit(6, Units.econU());
        readings.unit(7, Units.pressU());
        readings.unit(8, Units.volU());
        readings.unit(10, Units.speedU());
        readings.unit(11, Units.tempU());
        invalidateAll(perf.v);
        mine.forget();
        sysL.set("units", Units.metric ? 1 : 0);
        feed();
    }

    private Controls.Form supL, supR;
    private TextView supSub;
    private String supSaid = "";
    private long backArmedAt;

    /** Everything about the launcher itself: its version, a copy of the settings, and help. */
    private void buildSupport() {
        support = page("Launcher");
        title(support, "Launcher");
        supSub = sub(support, "");
        supL = new Controls.Form(this);
        supR = new Controls.Form(this);
        supL.group("Version");
        supL.value("now", "This version", Update.on() ? new String[]{"Check"} : new String[0]);
        if (Update.on()) {
            supL.sw("beta", "Get beta versions");
            supL.value("before", "Previous version", "Go back");
        }
        supR.group("Settings");
        supR.value("save", "Copy of your settings", "Save", "Restore");
        supR.group("Help");
        supR.value("radio", "This radio");
        if (Report.on()) {
            supR.value("report", "Something doesn't work", "Report");
            supR.value("going", "How's it going?", "Tell me");
        }
        Controls.Form.Change ch = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                supSaid = "";
                if (it.id.equals("now")) updateAsked();
                else if (it.id.equals("beta")) {
                    Update.beta(LauncherActivity.this, it.value != 0);
                    if (it.value != 0) supSaid = "Beta versions come first and are less tested. You can go back.";
                    fillSystem();
                } else if (it.id.equals("before")) goBackAsked();
                else if (it.id.equals("report")) openReport();
                else if (it.id.equals("going")) feedback.open();
                else if (it.id.equals("save")) copyAsked(button == 1);
                fillSupport();
            }
        };
        supL.change = ch;
        supR.change = ch;
        support.v.addView(supL, Ui.at(40f, 116f, 452f, 380f));
        support.v.addView(supR, Ui.at(532f, 116f, 452f, 380f));
        support.pieces.add(supL);
        support.pieces.add(supR);
    }

    void openSupport() {
        supSaid = "";
        go(support);
        fillSupport();
    }

    void fillSupport() {
        String said = Update.said.isEmpty() ? "" : ", " + Update.said.substring(0, 1).toLowerCase(Locale.US) + Update.said.substring(1);
        supL.text("now", versionName() + said);
        if (Update.on()) {
            supL.find("now").buttons[0] = Update.news.isEmpty() ? "Check" : "Update";
            supL.set("beta", Update.beta(this));
            String b = Update.previous(this);
            Controls.Form.Item it = supL.find("before");
            it.buttons = b.isEmpty() ? new String[0] : new String[]{backArmedAt > 0 ? "Tap again" : "Go back"};
            it.x0 = null;
            supL.text("before", b.isEmpty() ? "None yet" : b);
        }
        String w = Keep.when(this);
        supR.text("save", w.isEmpty() ? "None yet" : w);
        supR.text("radio", RadioKind.same(this) ? "The one this was made on" : "A different one");
        supSub.setText(supSaid);
        supL.invalidate();
        supR.invalidate();
    }

    private void goBackAsked() {
        long t = SystemClock.elapsedRealtime();
        if (Update.previous(this).isEmpty()) return;
        if (backArmedAt == 0 || t - backArmedAt > 4000L) {
            backArmedAt = t;
            supSaid = "Your settings stay. Tap again to go back to " + Update.previous(this) + ".";
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    backArmedAt = 0;
                    fillSupport();
                }
            }, 4000L);
            return;
        }
        backArmedAt = 0;
        if (!counted(true)) {
            supSaid = FULL;
            fillSupport();
            return;
        }
        Update.goBack(this, new Update.Host() {
            @Override
            public void at(String words, int percent) {
                supSaid = words;
                fillSupport();
            }

            @Override
            public void failed(String words) {
                supSaid = words;
                fillSupport();
            }
        });
    }

    private Runnable whenAllowed;
    /** the first-start screen's own line for what copyAsked has to say */
    private TextView copySaid;

    /** The trips and the odometer go into the settings: see Counters. surely: it waits until they are there, and says whether they are. */
    private static boolean counted(boolean surely) {
        CarLink.settle();
        return Counters.toSettings(surely);
    }

    private static final String FULL = "The radio could not save it. Its storage may be full.";

    private void copySays(String s) {
        supSaid = s;
        fillSupport();
        if (copySaid != null) copySaid.setText(s);
    }

    void restoreInSetup(TextView words) {
        copySaid = words;
        copyAsked(true);
    }

    /** Save or restore the copy of the settings; the right to the storage is asked for when it is needed. */
    private void copyAsked(final boolean restore) {
        storage(new Runnable() {
            @Override
            public void run() {
                String wrong = !counted(true) ? FULL : restore ? Keep.when(LauncherActivity.this).isEmpty() ? "There is no copy yet." : Keep.restore(LauncherActivity.this) : Keep.save(LauncherActivity.this);
                copySays(wrong != null ? wrong : restore ? "Your settings are back. One moment..." : "Saved on the radio, in the folder CTS-V.");
                if (wrong == null && restore) h.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        // everything is read at the start
                        LastRun.planned();
                        startActivity(new Intent(LauncherActivity.this, LauncherActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                        android.os.Process.killProcess(android.os.Process.myPid());
                    }
                }, 1200);
            }
        }, new Say() {
            @Override
            public void say(String s) {
                copySays(s);
            }
        });
    }

    interface Say {
        void say(String s);
    }

    private Say storageSays;

    /** Does something that needs the radio's shared storage, as soon as the launcher may use it. */
    void storage(final Runnable act, final Say said) {
        if (Keep.allowed(this)) {
            act.run();
            return;
        }
        storageSays = said;
        if (!RadioKind.same(this)) {
            // no helper to wait for: Android asks the driver
            whenAllowed = act;
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE, android.Manifest.permission.READ_EXTERNAL_STORAGE}, 41);
            return;
        }
        said.say("One moment...");
        String me = getPackageName();
        RootJob.run(this, "storage", "for p in WRITE READ; do pm grant " + me + " android.permission.${p}_EXTERNAL_STORAGE; done\necho granted > $STATE", "granted", "a file on the storage",
                4000L, 1, new RootJob.Done() {
            @Override
            public void on(String state) {
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        if (Keep.allowed(LauncherActivity.this)) act.run();
                        else {
                            whenAllowed = act;
                            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE, android.Manifest.permission.READ_EXTERNAL_STORAGE}, 41);
                        }
                    }
                });
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] names, int[] results) {
        super.onRequestPermissionsResult(request, names, results);
        if (request == WeatherPage.PLACE && weather != null) weather.allowed();
        if (request != 41 || whenAllowed == null) return;
        Runnable act = whenAllowed;
        whenAllowed = null;
        if (Keep.allowed(this)) act.run();
        else {
            if (storageSays != null) storageSays.say("Android has to allow the storage for this. Tap it again and allow it.");
        }
    }

    private ReportCard reportCard;

    private void openReport() {
        if (nameCard != null || booting) return;
        if (Car.moving()) {
            supSaid = Same.PARKED;
            if (cur != support) info("Report a problem", supSaid, "OK, got it", null);
            return;
        }
        reportCard = new ReportCard(this, new Runnable() {
            @Override
            public void run() {
                if (reportCard == null) return;
                root.removeView(reportCard);
                reportCard = null;
                nameCard = null;
                immersive();
            }
        });
        nameCard = reportCard;
        root.addView(reportCard, Ui.full());
    }

    private UpdateCard updateCard;

    /** The button in the settings: look now, or show what was found. */
    void updateAsked() {
        if (!Update.news.isEmpty()) {
            showUpdate();
            return;
        }
        Update.check(this, true, new Runnable() {
            @Override
            public void run() {
                fillSystem();
                if (!Update.news.isEmpty() && resumed && (cur == settings || cur == support)) showUpdate();
            }
        });
        fillSystem();
    }

    /** Once a day, when nobody is busy with anything: parked, the home screen in front, nothing else up. */
    final Runnable updateLook = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (!Update.on() || now != LauncherActivity.this) return;
            if (Update.wanted(LauncherActivity.this)) {
                if (idle()) showUpdate();
                else h.postDelayed(this, 20000);
                return;
            }
            Update.check(LauncherActivity.this, false, new Runnable() {
                @Override
                public void run() {
                    fillSystem();
                    if (Update.wanted(LauncherActivity.this)) updateLook.run();
                }
            });
            h.postDelayed(this, 1800000L);
        }
    };

    /** Nobody is busy with anything: the home screen is in front, the car stands, and nothing lies over the page. Then a card may come by itself. */
    private boolean idle() {
        return resumed && built && !booting && startup == null && cur == home && nameCard == null && appsCard == null && openShown == 0 && !lampShown && !driverUp()
                && !bannerBusy && !dark.up() && !mapUp && !stopOwed() && !HeadUnit.reversing() && !Car.moving();
    }

    private MusicCard musicCard;

    /** The music ended when he went home: said when nobody is busy with anything, and not while driving. */
    private void musicEnded(final String pkg, final String name) {
        if (now != this || !MusicGuard.stillOwed(pkg)) return;
        if (!idle()) {
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    musicEnded(pkg, name);
                }
            }, 20000L);
            return;
        }
        musicCard = new MusicCard(this, pkg, name, new Runnable() {
            @Override
            public void run() {
                if (musicCard == null) return;
                root.removeView(musicCard);
                musicCard = null;
                nameCard = null;
                immersive();
                mapSoon();
            }
        });
        nameCard = musicCard;
        root.addView(musicCard, Ui.full());
        MusicGuard.told(pkg);
    }

    void showUpdate() {
        if (nameCard != null || booting || Update.news.isEmpty()) return;
        updateCard = new UpdateCard(this, new Runnable() {
            @Override
            public void run() {
                if (updateCard == null) return;
                root.removeView(updateCard);
                updateCard = null;
                nameCard = null;
                immersive();
                mapSoon();
                h.removeCallbacks(updateLook);
                h.postDelayed(updateLook, 1800000L);
            }
        });
        nameCard = updateCard;
        root.addView(updateCard, Ui.full());
    }

    /** the first-start screen while it is up; it is the nameCard too, so pop-ups wait for it and a stop warning does not */
    private Setup firstStart;

    void openSetup() {
        if (nameCard != null || booting || !built) return;
        closeMap();
        firstStart = new Setup(this, new Setup.Host() {
            @Override
            public void restart() {
                restartNow();
            }

            @Override
            public void closed() {
                if (firstStart == null) return;
                root.removeView(firstStart);
                wheel = firstStart.wantsRestart() ? WheelButtons.RESTART : null;
                firstStart = null;
                nameCard = null;
                fillSystem();
                wheelLabel();
                Gps.start(LauncherActivity.this);
            }
        });
        nameCard = firstStart;
        root.addView(firstStart, Ui.full());
    }

    /** Who has picked CTS-V in Android's own question has never seen it: then it comes here, once, when nobody is busy with anything, and after "What's new". */
    private final Runnable setupLook = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (now != LauncherActivity.this || firstStart != null || !Setup.neededLater(LauncherActivity.this)) return;
            if (idle() && !jobOn() && bannerAlert == null && !newsDue()) openSetup();
            else h.postDelayed(this, 3000L);
        }
    };

    /** editName: not a driver but the line under the car's name */
    static final int CAR_LINE = 3;

    void editName(final int d) {
        final boolean car = d == CAR_LINE;
        if (nameCard != null || booting) return;
        closeMap();
        nameCard = new FrameLayout(this);
        nameCard.setBackgroundColor(0xb8000000);
        nameCard.setClickable(true);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xff0a0b0c);
        bg.setStroke(Math.max(1, Ui.px(1f)), 0x38ffffff);
        bg.setCornerRadius(6f * Ui.s);
        View card = new View(this);
        card.setBackground(bg);
        nameCard.addView(card, Ui.at(312f, 30f, 400f, 190f));
        TextView head = Ui.text(this, car ? "Under the car's name" : "Driver " + d, 15f, 300, 106, 0xffb9bcc0);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setLetterSpacing(0.04f);
        nameCard.addView(head, Ui.at(312f, 54f, 400f, 22f));
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setText(car ? CarLook.line : Car.name[d - 1]);
        et.setSelection(et.getText().length());
        et.setSingleLine(true);
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (car ? 18f : 30f) * Ui.s);
        et.setTypeface(Ui.face(300, 106));
        et.setTextColor(0xffeceef0);
        et.setGravity(Gravity.CENTER);
        et.setBackgroundColor(Color.TRANSPARENT);
        et.setPadding(0, 0, 0, 0);
        et.setIncludeFontPadding(false);
        et.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(car ? CarLook.LONGEST : 14)});

        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        et.setTypeface(Ui.face(300, 106));
        et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        nameCard.addView(et, Ui.at(332f, 84f, 360f, 46f));
        View line = new View(this);
        line.setBackgroundColor(0x4dffffff);
        nameCard.addView(line, Ui.at(362f, 132f, 300f, 1f));
        List<View> none = new ArrayList<View>();
        pillIn(nameCard, none, "Save", 402f, 160f, 104f, 34f, new Runnable() {
            @Override
            public void run() {
                closeName(d, et.getText().toString());
            }
        });
        pillIn(nameCard, none, "Cancel", 518f, 160f, 104f, 34f, new Runnable() {
            @Override
            public void run() {
                closeName(0, null);
            }
        });
        et.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int action, android.view.KeyEvent ev) {
                closeName(d, et.getText().toString());
                return true;
            }
        });
        root.addView(nameCard, Ui.full());
        nameCard.setAlpha(0f);
        nameCard.animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(200));
        et.requestFocus();

        final View mine = nameCard;
        h.postDelayed(new Runnable() {
            int tries;

            @Override
            public void run() {
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm == null || nameCard != mine) return;
                et.requestFocus();
                if (!imm.showSoftInput(et, 0) && ++tries < 8) h.postDelayed(this, 250);
            }
        }, 200);
    }

    void closeName(int d, String name) {
        if (nameCard == null) return;
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(nameCard.getWindowToken(), 0);
        if (name != null && d >= 1 && d <= 2) {
            Car.setName(this, d, name);
            status.setWho(initial());
            fillSystem();
        }
        if (name != null && d == CAR_LINE) {
            CarLook.setLine(this, name);
            carHost.carChanged(false);
        }
        final View gone = nameCard;
        nameCard = null;
        gone.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(180)).withEndAction(new Runnable() {
            @Override
            public void run() {
                root.removeView(gone);
                immersive();
                mapSoon();
            }
        });
    }

    FrameLayout appsCard;

    void openPhoneOptions() {
        if (appsCard != null || nameCard != null || booting) return;
        closeMap();
        appsCard = new FrameLayout(this);
        appsCard.setBackgroundColor(0xb8000000);
        appsCard.setClickable(true);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xff0a0b0c);
        bg.setStroke(Math.max(1, Ui.px(1f)), 0x38ffffff);
        bg.setCornerRadius(6f * Ui.s);
        View card = new View(this);
        card.setBackground(bg);
        appsCard.addView(card, Ui.at(40f, 24f, 944f, 480f));
        TextView head = Ui.text(this, "Phone notifications", 21f, 300, 106, 0xffe6e8ea);
        appsCard.addView(head, Ui.at(64f, 40f, 600f, 30f));
        final Controls.Form opts = new Controls.Form(this);
        opts.group("Pop-ups");
        opts.step("secs", "Pop-up time", PhoneNotes.SECS_TEXT).value = PhoneNotes.secsIndex();
        opts.sw("notifyHideDriving", "Hide text while driving").value = PhoneNotes.hideDriving() ? 1 : 0;
        opts.sw("notifyFavOnly", "Favorites only (messages)").value = PhoneNotes.favOnly() ? 1 : 0;
        opts.group("Sound");
        opts.sw("notifySound", "App sounds in the car").value = PhoneNotes.sounds() ? 1 : 0;
        opts.sw("notifyFollowSilent", "Quiet when phone is silent").value = PhoneNotes.followSilent() ? 1 : 0;
        opts.group("Pairing");
        opts.value("pair", "Code for the phone app", "New").text = Wire.shown(PhoneLink.code(this));
        opts.group("Muted and blocked");
        opts.value("muted", "Muted", "Unmute").text = PhoneNotes.muteText();
        java.util.ArrayList<String> bw = PhoneNotes.blockWords();
        opts.value("block", "Blocked words", "Edit").text = bw.isEmpty() ? "None" : bw.size() + (bw.size() == 1 ? " word" : " words");
        opts.change = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                if (it.id.equals("secs")) PhoneNotes.setSecsIndex(it.value);
                else if (it.id.equals("muted")) {
                    PhoneNotes.unmuteAll();
                    opts.text("muted", PhoneNotes.muteText());
                } else if (it.id.equals("pair")) {
                    PhoneLink.newCode(LauncherActivity.this);
                    PhoneNotes.forgetAll();
                    opts.text("pair", Wire.shown(PhoneLink.code(LauncherActivity.this)));
                } else if (it.id.equals("block")) editBlockWords(opts);
                else PhoneNotes.setBool(it.id, it.value != 0);
            }
        };
        appsCard.addView(opts, Ui.at(64f, 84f, 420f, 400f));
        TextView apps = Ui.text(this, "Apps", 12.5f, 300, 106, 0xff8f9296);
        apps.setLetterSpacing(0.04f);
        appsCard.addView(apps, Ui.at(540f, 84f, 400f, 18f));
        java.util.TreeMap<String, String> seen = NotifyCard.seen(this);
        if (seen.isEmpty()) {
            TextView none = Ui.text(this, "Each app shows up here after its first notification.", 15f, 300, 106, 0xff8f9296);
            appsCard.addView(none, Ui.at(540f, 110f, 400f, 60f));
        } else {
            final Controls.Form list = new Controls.Form(this);
            for (java.util.Map.Entry<String, String> e : seen.entrySet()) {
                String pkg = e.getValue(), name = e.getKey().substring(0, e.getKey().length() - pkg.length() - 1);
                list.sw(pkg, name).value = NotifyCard.off(this, pkg) ? 0 : 1;
            }
            list.change = new Controls.Form.Change() {
                @Override
                public void on(Controls.Form.Item it, int button) {
                    NotifyCard.setOff(LauncherActivity.this, it.id, it.value == 0);
                }
            };
            android.widget.ScrollView sv = new android.widget.ScrollView(this);
            sv.setVerticalScrollBarEnabled(true);
            sv.setOverScrollMode(View.OVER_SCROLL_NEVER);

            list.setMinimumHeight(Ui.px(seen.size() * 38f));
            sv.addView(list, new FrameLayout.LayoutParams(Ui.px(400f), Ui.px(seen.size() * 38f)));
            appsCard.addView(sv, Ui.at(540f, 104f, 400f, 330f));
        }
        pillIn(appsCard, new ArrayList<View>(), "Done", 820f, 446f, 140f, 40f, new Runnable() {
            @Override
            public void run() {
                closePhoneOptions();
            }
        });
        root.addView(appsCard, Ui.full());
        appsCard.setAlpha(0f);
        appsCard.animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(200));
    }

    void closePhoneOptions() {
        if (appsCard == null) return;
        final View gone = appsCard;
        appsCard = null;
        gone.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(180)).withEndAction(new Runnable() {
            @Override
            public void run() {
                root.removeView(gone);
                immersive();
                mapSoon();
                if (cur == settings && setTab == 2) fillSystem();
            }
        });
    }

    private FrameLayout wordsCard;

    void closeWords() {
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(wordsCard.getWindowToken(), 0);
        root.removeView(wordsCard);
        wordsCard = null;
        immersive();
    }

    void editBlockWords(final Controls.Form opts) {
        if (wordsCard != null) return;
        final FrameLayout box = new FrameLayout(this);
        wordsCard = box;
        box.setBackgroundColor(0xd0000000);
        box.setClickable(true);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xff0a0b0c);
        bg.setStroke(Math.max(1, Ui.px(1f)), 0x38ffffff);
        bg.setCornerRadius(6f * Ui.s);
        View card = new View(this);
        card.setBackground(bg);
        box.addView(card, Ui.at(212f, 30f, 600f, 200f));
        TextView head = Ui.text(this, "Blocked words, between commas", 15f, 300, 106, 0xffb9bcc0);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        box.addView(head, Ui.at(212f, 50f, 600f, 22f));
        final android.widget.EditText et = new android.widget.EditText(this);
        java.util.ArrayList<String> cur = PhoneNotes.blockWords();
        StringBuilder b = new StringBuilder();
        for (String w : cur) b.append(b.length() == 0 ? "" : ", ").append(w);
        et.setText(b.toString());
        et.setSelection(et.getText().length());
        et.setSingleLine(true);
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 24f * Ui.s);
        et.setTypeface(Ui.face(300, 106));
        et.setTextColor(0xffeceef0);
        et.setHint("code, promo, sale");
        et.setHintTextColor(0xff5a5f66);
        et.setBackgroundColor(Color.TRANSPARENT);
        et.setPadding(0, 0, 0, 0);
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        box.addView(et, Ui.at(242f, 86f, 540f, 40f));
        View line = new View(this);
        line.setBackgroundColor(0x4dffffff);
        box.addView(line, Ui.at(242f, 128f, 540f, 1f));
        final Runnable save = new Runnable() {
            @Override
            public void run() {
                StringBuilder lines = new StringBuilder();
                for (String w : et.getText().toString().split(",")) if (w.trim().length() > 0) lines.append(w.trim()).append('\n');
                PhoneNotes.setBlockWords(lines.toString());
                java.util.ArrayList<String> now = PhoneNotes.blockWords();
                opts.text("block", now.isEmpty() ? "None" : now.size() + (now.size() == 1 ? " word" : " words"));
                if (wordsCard != null) closeWords();
            }
        };
        pillIn(box, new ArrayList<View>(), "Save", 452f, 168f, 120f, 36f, save);
        et.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int action, android.view.KeyEvent ev) {
                save.run();
                return true;
            }
        });
        root.addView(box, Ui.full());
        et.requestFocus();
        h.postDelayed(new Runnable() {
            int tries;

            @Override
            public void run() {
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm == null || box.getParent() == null) return;
                et.requestFocus();
                if (!imm.showSoftInput(et, 0) && ++tries < 8) h.postDelayed(this, 250);
            }
        }, 200);
    }

    Page phonePage;
    PhoneList phoneList;
    TextView phoneSub;
    Widgets.Pill phoneTab;

    void buildPhone() {
        PhoneNotes.init(this);
        phonePage = page("Phone");
        title(phonePage, "Phone");
        phoneSub = sub(phonePage, "");
        tab(phonePage, "Car warnings", 588f, 156f, new Runnable() {
            @Override
            public void run() {
                go(warnings);
            }
        });
        tab(phonePage, "Options", 756f, 110f, new Runnable() {
            @Override
            public void run() {
                openPhoneOptions();
            }
        });
        tab(phonePage, "Clear all", 878f, 106f, new Runnable() {
            @Override
            public void run() {
                PhoneNotes.clearAll();
            }
        });
        phoneList = new PhoneList(this);
        phoneList.tap = new PhoneList.Tap() {
            @Override
            public void open(PhoneNote n) {
                notify.openMessage(n);
            }

            @Override
            public void clear(PhoneNote n) {
                PhoneNotes.clear(n);
            }
        };
        phonePage.v.addView(phoneList, Ui.at(40f, 104f, 944f, 400f));
        phonePage.pieces.add(phoneList);
    }

    void phoneChanged() {
        int u = PhoneNotes.unread(), all = PhoneNotes.list.size();
        if (status != null) status.setPhone(u);
        if (phoneTab != null) phoneTab.set(u > 0 ? "Phone  " + u : "Phone", false);
        if (phoneList != null) phoneList.invalidate();
        if (phoneSub != null)
            phoneSub.setText(all == 0 ? "Nothing today" : all + (all == 1 ? " today" : " today") + (u > 0 ? ", " + u + " unread" : "")
                    + (PhoneNotes.muteAllNow() ? ". Muted: " + PhoneNotes.muteText() : ""));
    }

    String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    Widgets.Pill pill(Page p, String text, float x, float y, float w, final Runnable action) {
        return pillIn(p.v, p.pieces, text, x, y, w, 46f, action);
    }

    Widgets.Pill pillIn(ViewGroup parent, List<View> pieces, String text, float x, float y, float w, float hh, final Runnable action) {
        Widgets.Pill v = new Widgets.Pill(this, text);
        v.setClickable(true);
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                action.run();
            }
        });
        parent.addView(v, Ui.at(x, y, w, hh));
        pieces.add(v);
        return v;
    }

    private Controls.Form menuL, menuR;
    private TextView menuSub;

    /** The factory radio's menu for locks, lights and seats. Only what this car has answered to is shown. */
    private void buildCarMenu() {
        carMenu = page("Locks, lights and seats");
        title(carMenu, "Locks, lights and seats");
        menuSub = sub(carMenu, "");
        menuL = new Controls.Form(this);
        menuR = new Controls.Form(this);
        Controls.Form.Change change = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                boolean on = it.value != 0;
                String k = it.id;
                if (k.equals("delayed")) CarMenu.set(CarMenu.DELAYED, it.value);
                else if (k.equals("doors")) CarMenu.set(CarMenu.DOORS, new int[]{CarMenu.DOORS_NONE, CarMenu.DOORS_DRIVER, CarMenu.DOORS_ALL}[it.value]);
                else if (k.equals("window")) CarMenu.set(CarMenu.WINDOW, it.value);
                else if (k.equals("flashLock")) CarMenu.bit(CarMenu.LIGHTS, CarMenu.FLASH_LOCK, on);
                else if (k.equals("flashUnlock")) CarMenu.bit(CarMenu.LIGHTS, CarMenu.FLASH_UNLOCK, on);
                else if (k.equals("lightsUnlock")) CarMenu.bit(CarMenu.LIGHTS, CarMenu.LIGHTS_UNLOCK, on);
                else if (k.equals("horn")) CarMenu.set(CarMenu.HORN, it.value);
                else if (k.equals("recall")) CarMenu.set(CarMenu.SEAT, (CarMenu.has[CarMenu.SEAT] & ~CarMenu.RECALLS)
                        | new int[]{0, CarMenu.RECALL_UNLOCK, CarMenu.RECALL_EXIT, CarMenu.RECALL_KEY}[it.value]);
                else if (k.equals("autoExit")) CarMenu.bit(CarMenu.SEAT, CarMenu.AUTO_EXIT, on);
                else if (k.equals("twilight")) CarMenu.set(CarMenu.TWILIGHT, CarMenu.SECONDS[Math.max(0, Math.min(CarMenu.SECONDS.length - 1, it.value))]);
                else if (k.equals("mirror")) CarMenu.set(CarMenu.MIRROR, it.value);
                // until the car has confirmed it, the page shows what the car has
                fillCarMenu();
            }
        };
        menuL.change = change;
        menuR.change = change;
        carMenu.v.addView(menuL, Ui.at(40f, 108f, 452f, 390f));
        carMenu.v.addView(menuR, Ui.at(532f, 108f, 452f, 390f));
        carMenu.pieces.add(menuL);
        carMenu.pieces.add(menuR);
        CarMenu.onChange = new Runnable() {
            @Override
            public void run() {
                fillCarMenu();
            }
        };
    }

    void openCarMenu() {
        go(carMenu);
        fillCarMenu();
        CarMenu.read();
    }

    void fillCarMenu() {
        int[] c = CarMenu.has;
        menuSub.setText(CarMenu.status.isEmpty() && CarMenu.any() ? "Saved in the car itself. " + Same.PARKED : CarMenu.status);
        menuL.clear();
        menuR.clear();
        if (c[CarMenu.DELAYED] >= 0 || c[CarMenu.DOORS] >= 0 || c[CarMenu.WINDOW] >= 0) menuL.group("Locks");
        if (c[CarMenu.DELAYED] >= 0) menuL.sw("delayed", "Delayed locking").value = c[CarMenu.DELAYED];
        if (c[CarMenu.DOORS] >= 0) menuL.seg("doors", "Unlock at key off", "None", "Driver door", "All doors").value = c[CarMenu.DOORS] == CarMenu.DOORS_ALL ? 2
                : c[CarMenu.DOORS] == CarMenu.DOORS_DRIVER ? 1 : 0;
        if (c[CarMenu.WINDOW] >= 0) menuL.sw("window", "Lock passenger window").value = c[CarMenu.WINDOW];
        int li = c[CarMenu.LIGHTS];
        if (li >= 0 || c[CarMenu.HORN] >= 0) menuL.group("Key fob");
        if (li >= 0) menuL.sw("flashLock", "Lights flash at lock").value = li & CarMenu.FLASH_LOCK;
        // GM: the horn only goes with the lights
        if (c[CarMenu.HORN] >= 0 && (li < 0 || (li & CarMenu.FLASH_LOCK) != 0)) menuL.sw("horn", "Horn sounds at lock").value = c[CarMenu.HORN];
        if (li >= 0) {
            menuL.sw("flashUnlock", "Lights flash at unlock").value = li & CarMenu.FLASH_UNLOCK;
            menuL.sw("lightsUnlock", "Exterior lights at unlock").value = li & CarMenu.LIGHTS_UNLOCK;
        }
        int seat = c[CarMenu.SEAT];
        if (seat >= 0) {
            menuR.group("Seat memory");
            int r = seat & CarMenu.RECALLS;
            menuR.seg("recall", "Recall", "Off", "At unlock", "At exit", "Key in").value = r == 0 ? 0 : r == CarMenu.RECALL_UNLOCK ? 1 : r == CarMenu.RECALL_EXIT ? 2
                    : r == CarMenu.RECALL_KEY ? 3 : -1;
            menuR.sw("autoExit", "Seat moves back to get out").value = seat & CarMenu.AUTO_EXIT;
        }
        if (c[CarMenu.TWILIGHT] >= 0 || c[CarMenu.MIRROR] >= 0) menuR.group("Lights and mirrors");
        if (c[CarMenu.TWILIGHT] >= 0) {
            int at = 0;
            for (int i = 0; i < CarMenu.SECONDS.length; i++) if (CarMenu.SECONDS[i] <= c[CarMenu.TWILIGHT]) at = i;
            menuR.step("twilight", "Headlights stay on", "Off", "0:15", "0:30", "1:00", "1:30", "2:00", "2:30", "3:00").value = at;
        }
        if (c[CarMenu.MIRROR] >= 0) menuR.sw("mirror", "Mirror tilts in reverse").value = c[CarMenu.MIRROR];
        menuL.setAlpha(CarMenu.saving() ? 0.5f : 1f);
        menuR.setAlpha(CarMenu.saving() ? 0.5f : 1f);
    }

    void buildBusLog() {
        buildCodes();
        buildCarMenu();
        buildSupport();
        buslog = page("Bus log");
        title(buslog, "Bus log");
        logSub = sub(buslog, "");
        tabLogNew = tab(buslog, "Not recognized", 738f, 140f, new Runnable() {
            @Override
            public void run() {
                logTab(false);
            }
        });
        tabLogAll = tab(buslog, "Everything", 888f, 96f, new Runnable() {
            @Override
            public void run() {
                logTab(true);
            }
        });
        logView = new Controls.LogView(this);
        buslog.v.addView(logView, Ui.at(40f, 100f, 944f, 352f));
        buslog.pieces.add(logView);
        pillIn(buslog.v, buslog.pieces, "Save to a file", 40f, 470f, 132f, 31f, new Runnable() {
            @Override
            public void run() {
                String where = BusLog.lines.isEmpty() ? null : BusLog.save(LauncherActivity.this);
                logNote = BusLog.lines.isEmpty() ? "Nothing to save." : where == null ? "Could not write the file." : "Saved: " + where;
                refreshLog();
            }
        });
        pillIn(buslog.v, buslog.pieces, "Clear", 184f, 470f, 82f, 31f, new Runnable() {
            @Override
            public void run() {
                logNote = "";
                BusLog.clear();
            }
        });
        pillRecord = pillIn(buslog.v, buslog.pieces, "", 278f, 470f, 170f, 31f, new Runnable() {
            @Override
            public void run() {
                logNote = BusLog.record(LauncherActivity.this, !BusLog.recording);
                refreshLog();
            }
        });
        logTab(false);
    }

    Widgets.Pill pillRecord;

    void logTab(boolean everything) {
        logView.everything = everything;
        tabLogNew.set("Not recognized", !everything);
        tabLogAll.set("Everything", everything);
        logView.invalidate();
    }

    void refreshLog() {
        if (logView == null) return;
        logView.invalidate();
        pillRecord.set(BusLog.recording ? "Stop recording" : "Record everything", BusLog.recording);
        logSub.setText(logNote.length() > 0 ? logNote
                : BusLog.connected ? String.format(Locale.US, "%,d heard, %,d not recognized", BusLog.heard, BusLog.unknown())
                : "Nothing heard yet. " + Same.NO_CAR);
    }

    void buildWarnings() {
        warnings = page("Warnings");
        title(warnings, "Warnings");
        warnSub = sub(warnings, "");

        tab(warnings, "Troubleshooting", 828f, 156f, new Runnable() {
            @Override
            public void run() {
                openCodes(warnings);
            }
        });

        phoneTab = tab(warnings, "Phone", 656f, 156f, new Runnable() {
            @Override
            public void run() {
                go(phonePage);
            }
        });
        warnList = new Controls.WarnList(this);
        warnList.why = new Runnable() {
            @Override
            public void run() {
                trouble.open(warnings);
            }
        };
        warnList.tap = new Controls.WarnList.Tap() {
            @Override
            public void on(Warn.Entry e, boolean button) {
                if (e.alert != null) weather.open(e.alert);
                else if (!button || !Fluids.one(e.text)) explain(e.text);
                // what the demo shows must not keep a real one quiet
                else if (Car.demoNow()) Warn.set(e.text, false, "");
                else Fluids.dismiss(e.text);
            }
        };
        warnings.v.addView(warnList, Ui.at(40f, 104f, 944f, 276f));
        warnings.pieces.add(warnList);
        demoBox = new FrameLayout(this);
        warnings.v.addView(demoBox, Ui.full());
        warnings.pieces.add(demoBox);
        TextView demoHint = Ui.text(this, "Demo buttons, here while demo data is on. Each one brings its warning on; touch it again to take it out.",
                12.5f, 300, 106, 0xff8f9296);
        demoBox.addView(demoHint, Ui.at(40f, 392f, 900f, 18f));
        pCaution = demo(0, "Caution", new Runnable() {
            @Override
            public void run() {
                toggleWarn(Warn.COOLANT, "Check the level");
            }
        });
        pRed = demo(1, "Red banner", new Runnable() {
            @Override
            public void run() {
                toggleWarn("BATTERY NOT CHARGING", "11.8 V");
            }
        });
        pStop = demo(2, "Stop engine", new Runnable() {
            @Override
            public void run() {
                toggleWarn("OIL PRESSURE LOW - STOP ENGINE", "6 psi");
            }
        });
        demo(3, "Light banner", new Runnable() {
            @Override
            public void run() {
                Warn.set("TRACTION ENGAGED", true, "");
            }
        });
        pList = demo(4, "List only", new Runnable() {
            @Override
            public void run() {
                toggleWarn("CHECK WASHER FLUID", "");
            }
        });
        pTrunk = demo(5, "Trunk", new Runnable() {
            @Override
            public void run() {
                Car.setOpen(Car.TRUNK, (Car.open & Car.TRUNK) == 0);
                refreshDemoPills();
            }
        });
        pDoor = demo(6, "Door", new Runnable() {
            @Override
            public void run() {
                boolean open = (Car.open & Car.DOOR_LF) == 0;
                Car.demoSpeed = open ? 30f : 0f;
                feed();
                Car.setOpen(Car.DOOR_LF, open);
                refreshDemoPills();
            }
        });
        final String[] names = {"Traction off", "Competitive", "Everything off", "Everything on"};
        final int[] states = {Car.TC_OFF, Car.COMPETITIVE, Car.STABILITY_OFF, Car.TC_ON};
        for (int i = 0; i < names.length; i++) {
            final int st = states[i];
            demo(7 + i, names[i], new Runnable() {
                @Override
                public void run() {
                    Car.setTraction(st);
                }
            });
        }
        pHot = demo(11, "Hot gauges", new Runnable() {
            @Override
            public void run() {
                Car.demoHot = (Car.demoHot + 1) % 4;
                feed();
                refreshDemoPills();
            }
        });
        pDriver = demo(12, "", new Runnable() {
            @Override
            public void run() {
                Car.setDriver(LauncherActivity.this, 3 - Car.driver);
            }
        });
        demo(13, "Clear all", new Runnable() {
            @Override
            public void run() {
                Car.demoHot = 0;
                Car.demoSpeed = 0f;
                Car.setOpen(Car.DOORS | Car.TRUNK, false);
                clearWarnings();
                feed();
            }
        });
    }

    /** "Why?" next to a warning: what GM says it means, and the way to the codes when a computer has found something. */
    private void explain(String warning) {
        final WhyWords.Why w = WhyWords.of(warning);
        Runnable read = new Runnable() {
            @Override
            public void run() {
                openCodes(warnings);
            }
        };
        if (w.codes) info(WhyWords.title(warning), w.words, "Read the codes", read, "Close", null);
        else info(WhyWords.title(warning), w.words, "OK, got it", null);
    }

    // ---------- a few sentences over the page ----------

    private InfoCard infoCard;

    /** buttons: a word and what it does (null = only close), and so on. False: something else is up right now. */
    boolean info(String title, String text, Object... buttons) {
        // over the first-start page too: its lines have something to say
        final FrameLayout under = nameCard;
        if (under != null && under != firstStart || booting) return false;
        infoCard = new InfoCard(this, title, text, new Runnable() {
            @Override
            public void run() {
                if (infoCard == null) return;
                root.removeView(infoCard);
                infoCard = null;
                nameCard = under;
                immersive();
            }
        }, buttons);
        nameCard = infoCard;
        root.addView(infoCard, Ui.full());
        if (bannerBusy) banner.bringToFront();
        return true;
    }

    /** "No data from the car?": the same three steps as in the help on GitHub. */
    private void noData() {
        final Runnable usb = new Runnable() {
            @Override
            public void run() {
                if (cur != settings) go(settings);
                settingsTab(2, false);
            }
        };
        if (CarLink.open()) info("No data from the car?", "The cable is connected. The key has to be on, not only in accessory.\n\nStill nothing? Check that the cable sits tight in the plug under the dash.", "OK, got it", null);
        else {
            boolean here = cur == settings && setTab == 2;
            String steps = "1.  Pull the cable out of the radio's USB and plug it in again.\n2.  Still nothing? Try the radio's other USB lead.\n3.  Switch USB power off and on" + (here ? "" : ". It is in Settings, System")
                    + ".\n\nAnd the key has to be on, not only in accessory.";
            if (here) info("No data from the car?", steps, "OK, got it", null);
            else info("No data from the car?", steps, "Settings, System", usb, "Close", null);
        }
    }

    /** What came with this version, and where it is. */
    private static final String NEWS_OF = "3.0", NEWS = "_newsSeen";

    private boolean newsDue() {
        boolean updated = false;
        try {
            android.content.pm.PackageInfo i = getPackageManager().getPackageInfo(getPackageName(), 0);
            updated = i.lastUpdateTime != i.firstInstallTime;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            Journal.debug("news: " + e.getClass().getSimpleName());
        }
        return SetupWhen.news(Prefs.of(this), NEWS, NEWS_OF, updated);
    }

    private boolean whatsNew() {
        return info("What's new in " + NEWS_OF, "My gauges has pages now: Performance, My gauges, then swipe.\nTrack, with a shift light: the flag on the home screen.\n"
                + "Tech 2, for codes, live data and tests: the plug next to it.\nTires and Service: on the Vehicle page.\n"
                + "Weather and storm alerts: tap the temperature by the clock.\n\nYou find this again in Settings, Options.", "OK, got it", null);
    }

    /** The one that came by itself. */
    private InfoCard news;

    /**
     * Once after the update, on the home screen, when nobody is busy with anything. When another page comes or he drives off it goes, and
     * comes again another time: he has seen it when he has closed it. Who has just put the launcher on has nothing to compare it with.
     */
    private final Runnable newsLook = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (now != LauncherActivity.this || NEWS_OF.equals(Prefs.of(LauncherActivity.this).getString(NEWS, ""))) return;
            if (news != null && news != infoCard) {
                Prefs.of(LauncherActivity.this).edit().putString(NEWS, NEWS_OF).apply();
                return;
            }
            if (news != null && (cur != home || Car.moving())) {
                news.close();
                news = null;
            } else if (news == null && idle() && firstStart == null && bannerAlert == null && whatsNew()) news = infoCard;
            h.postDelayed(this, news != null ? 500L : 15000L);
        }
    };

    Widgets.Pill demo(int n, String text, Runnable action) {
        return pillIn(demoBox, demoPills, text, 40f + (n % 7) * 136.33f, n < 7 ? 414f : 462f, 126f, 40f, action);
    }

    static boolean isOn(String text) {
        for (Warn.Entry e : Warn.active) if (e.text.equals(text)) return true;
        return false;
    }

    void toggleWarn(String text, String detail) {
        Warn.set(text, !isOn(text), detail);
    }

    void clearWarnings() {
        Warn.clearAll();
        Warn.cleared.clear();
        warnChanged();
        CarLink.again();
    }

    /** The car is there: whatever the demo showed is gone, so it cannot stand in for a real warning. */
    static void endDemo() {
        LauncherActivity a = now;
        if (!Car.demo || a == null) return;
        Car.setDemo(a, false);
        a.clearWarnings();
        if (a.built) a.refreshDemo();
    }

    void refreshDemoPills() {
        if (pCaution == null) return;
        pCaution.set("Caution", isOn(Warn.COOLANT));
        pRed.set("Red banner", isOn("BATTERY NOT CHARGING"));
        pStop.set("Stop engine", isOn("OIL PRESSURE LOW - STOP ENGINE"));
        pList.set("List only", isOn("CHECK WASHER FLUID"));
        pTrunk.set("Trunk", (Car.open & Car.TRUNK) != 0);
        pDoor.set("Door", (Car.open & Car.DOOR_LF) != 0);
        pHot.set(Car.demoHot == 1 ? "Hot: trans" : Car.demoHot == 2 ? "Hot: amber" : Car.demoHot == 3 ? "Hot: red" : "Hot gauges", Car.demoHot != 0);
        pDriver.set("Driver " + (3 - Car.driver), false);
    }

    private final Runnable readBrakes = new Runnable() {
        @Override
        public void run() {
            if (!Codes.reading) trouble.read();
        }
    };

    void warnCame(Warn.Entry e) {
        if (!built || e.kind == Warn.LIST) return;
        // the codes tell most while the fault is there
        if (Warn.brakes(e.text) && !Car.demoNow()) {
            h.removeCallbacks(readBrakes);
            h.postDelayed(readBrakes, 2000L);
        }
        if (booting) return;
        boolean front = resumed || mapUp;
        if (!front) {
            if (over == null) over = new WarnOver(this);
            if (e.kind == Warn.STOP) stopOver(e);
            else if (over.stopOn == null) over.banner(e);
            return;
        }
        if (e.text.equals(Warn.HEADLAMPS)) {
            e.shown = true;
            checkLamp();
            return;
        }
        if (e.kind == Warn.STOP) {
            showStopFor(e);
            return;
        }
        if (stop.getVisibility() == View.VISIBLE) return;
        if (Front.lights(e.kind)) displayOn("a red warning");
        e.shown = true;
        bannerQueue.add(e);
        if (!bannerBusy) nextBanner();
    }

    WarnOver over;

    NotifyOver notify;

    String notifyBlocked() {
        if (!built || booting) return "the start-up show";
        if (stop.getVisibility() == View.VISIBLE || (over != null && over.stopOn != null)) return "a stop-engine warning";
        if (HeadUnit.reversing()) return "the reverse camera";
        if (bannerBusy || (over != null && over.busy())) return "a car warning";
        if (resumed && mine != null && mine.trouble()) return "a gauge in the red";
        String extra = Addon.get().showing();
        if (extra != null) return extra;
        if (mode != null && mode.active()) return "a show";
        return null;
    }

    void stopOver(final Warn.Entry e) {
        if (e.shown || !Warn.active.contains(e)) return;
        if (resumed || mapUp) {
            h.post(pendingStop);
            return;
        }
        if (HeadUnit.reversing()) {
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    stopOver(e);
                }
            }, 1000);
            return;
        }
        Addon.get().hide();
        String[] w = stopWords(e);
        over.stop(e, w[0], w[1], w[2], w[3], w[4]);
    }

    void warnChanged() {
        if (!built) return;
        status.setDot(Warn.worst());
        warnList.invalidate();
        int n = Warn.active.size();
        warnSub.setText(n == 0 ? "No warnings right now. Check engine light on? Tap Troubleshooting." : n + " on now");
        refreshDemoPills();
        if (stopEntry != null && !Warn.active.contains(stopEntry)) hideStop();
        if (over != null && over.stopOn != null && !Warn.active.contains(over.stopOn)) over.endStop();
        checkLamp();
    }

    void showStopFor(Warn.Entry e) {
        Addon.get().hide();
        // two at once: the one this pushes aside comes back when this one is dismissed
        if (stopEntry != null && stopEntry != e) stopEntry.shown = false;
        e.shown = true;
        String[] w = stopWords(e);
        showStop(w[0], w[1], w[2], w[3], w[4]);
        stopEntry = e;
    }

    static String[] stopWords(Warn.Entry e) {
        String l1 = e.text, l2 = "";
        int cut = e.text.indexOf(" - ");
        if (cut > 0) {
            l1 = e.text.substring(0, cut);
            l2 = e.text.substring(cut + 3);
        }
        String value = e.detail, unit = "";
        int sp = e.detail.indexOf(' ');
        if (sp > 0) {
            value = e.detail.substring(0, sp);
            unit = e.detail.substring(sp + 1);
        }
        return new String[]{l1, l2, value, unit, value.length() == 0 ? "" : e.text.startsWith("OIL") ? "Oil pressure" : "Coolant"};
    }

    void nextBanner() {
        Warn.Entry e = bannerQueue.next(Warn.active, dark != null && dark.up());
        if (e != null) {
            // the moon may have been tapped while this one waited
            if (Front.lights(e.kind)) displayOn("a red warning");
            bannerOpens = Warn.brakes(e.text);
            showBanner(e.kind == Warn.RED ? Widgets.Banner.RED : e.kind == Warn.LIGHT ? Widgets.Banner.LIGHT : Widgets.Banner.AMBER,
                    e.text, bannerOpens ? "Tap to see why" : e.detail, bannerOpens ? 7000 : e.kind == Warn.LIGHT ? 4000 : 3000);
            return;
        }
        bannerBusy = false;
        alertLook();
        if (bannerAlert == null && mapUp) mapTell("inset", 0);
    }

    /** the warning of the weather service that lies over the page: it stays until it is touched, or until it is over */
    private WeatherAlerts.Alert bannerAlert;

    /** One of them came. Over another app it is shown like the car's own warnings; here it stays. */
    void alertCame(Warn.Entry e) {
        if (!built || booting) return;
        if (resumed || mapUp) {
            if (Front.lights(e.kind)) displayOn("a storm alert");
            alertLook();
            return;
        }
        if (over == null) over = new WarnOver(this);
        if (over.stopOn == null) over.banner(e);
    }

    /** Puts the most serious one there, or takes it away. A warning of the car goes first, and this one comes back after it. */
    void alertLook() {
        if (!built || bannerBusy || weather == null) return;
        WeatherAlerts.Alert w = booting || startup != null ? null : weather.top();
        if (w == null) {
            if (bannerAlert == null) return;
            bannerAlert = null;
            bannerToken++;
            banner.animate().cancel();
            banner.setVisibility(View.INVISIBLE);
            if (mapUp) mapTell("inset", 0);
            return;
        }
        boolean up = bannerAlert == null;
        bannerAlert = w;
        banner.kind = w.serious() ? Widgets.Banner.RED : Widgets.Banner.AMBER;
        banner.title = w.event.toUpperCase(Locale.US);
        banner.detail = w.until == 0 ? "" : "until " + WeatherPage.until(w);
        banner.ok = true;
        banner.invalidate();
        if (!up) return;
        // one that waited for a warning of the car
        if (w.serious()) displayOn("a storm alert");
        bannerToken++;
        if (mapUp) mapTell("inset", Ui.px(MapPage.BANNER));
        banner.animate().cancel();
        banner.setVisibility(View.VISIBLE);
        banner.setTranslationY(bannerAway());
        banner.setAlpha(1f);
        banner.animate().translationY(0f).setStartDelay(0).setDuration(Ui.d(400)).setInterpolator(dec).withLayer();
    }

    static final String[] PART = {"lf", "rf", "lr", "rr", "trunk"}, DOOR = {"Driver", "Passenger", "Left rear", "Right rear"};

    void checkOpen() {
        if (!built) return;
        int open = Car.open;
        openAcked &= open;
        boolean moving = Car.speedNow() >= 5f;
        boolean front = Front.turn(Front.DOOR, cardFree(), openShown != 0, lampShown, driverUp());
        int want = !front ? 0 : (openShown & open) | (((open & Car.TRUNK) | (moving ? open & Car.DOORS : 0)) & ~openAcked);
        if (want == openShown) return;
        int came = want & ~openShown;
        if (came != 0) openNewest = Integer.highestOneBit(came);
        if ((openNewest & want) == 0) openNewest = Integer.highestOneBit(want);
        boolean was = openShown != 0;
        openShown = want;
        if (want == 0) {
            hideOpen();
            return;
        }
        int doors = want & Car.DOORS, n = Integer.bitCount(doors);
        boolean trunk = (want & Car.TRUNK) != 0;
        StringBuilder who = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if ((doors & (1 << i)) != 0) who.append(who.length() > 0 ? ", " : "").append(DOOR[i]);
        }
        if (trunk && n > 0) who.append(", and the trunk");

        boolean one = Integer.bitCount(want) == 1;
        String pic = one ? PART[Integer.numberOfTrailingZeros(want)] : String.format(Locale.US, "m%02d", want);
        openCard.set(this, pic, n == 0 ? "Trunk open" : n == 1 ? "Door open" : "Doors open", who.toString(), 0f, 0f);
        if (!was) {
            closeMap();
            openCard.animate().cancel();
            openCard.setAlpha(0f);
            openCard.setVisibility(View.VISIBLE);
            openCard.animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(250)).withLayer();
            // that one waits now
            if (lampShown) checkLamp();
        }
    }

    private boolean driverUp() {
        return driverCard.getVisibility() == View.VISIBLE;
    }

    private boolean cardFree() {
        return Front.card(resumed || mapUp, booting, stop.getVisibility() == View.VISIBLE, nameCard != null, jobOn());
    }

    void okOpen() {
        openAcked |= openShown;
        openShown = 0;
        hideOpen();
    }

    void hideOpen() {
        openCard.animate().cancel();
        openCard.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(220)).withLayer().withEndAction(new Runnable() {
            @Override
            public void run() {
                if (openShown != 0) return;
                openCard.setVisibility(View.INVISIBLE);
                openCard.drop();
                mapSoon();
            }
        });
    }

    void checkLamp() {
        if (!built) return;
        boolean on = Warn.on(Warn.HEADLAMPS);
        if (!on) lampAcked = false;
        boolean front = Front.turn(Front.LAMP, cardFree(), openShown != 0, lampShown, driverUp());
        boolean want = on && !lampAcked && front;
        if (want == lampShown) return;
        lampShown = want;
        lampCard.animate().cancel();
        if (want) {
            lampCard.set(this, "headlamps", "Headlights suggested", "Turn on your headlights", 0f, 0f);
            closeMap();
            lampCard.setAlpha(0f);
            lampCard.setVisibility(View.VISIBLE);
            lampCard.animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(250)).withLayer();
            return;
        }
        lampCard.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(220)).withLayer().withEndAction(new Runnable() {
            @Override
            public void run() {
                if (lampShown) return;
                lampCard.setVisibility(View.INVISIBLE);
                lampCard.drop();
                mapSoon();
            }
        });
    }

    void driverChanged(int d) {
        Sender.radio(Sound.all());
        Theme.load(this);
        if (!built) return;
        invalidateAll(root);
        status.setWho(initial());
        fillSound();
        fillVehicle();
        fillSystem();
        refreshDemoPills();
        boolean front = cardFree(), turn = Front.turn(Front.DRIVER, front, openShown != 0, lampShown, false);
        driverOwed = jobOn() || front && !turn;
        if (!front) {
            if (mapUp) {
                closeMap();
                mapSoon();
            }
            return;
        }
        if (turn) driverShow();
    }

    /** the car has said another driver while a job was going on or another card was up: the card comes after it */
    private boolean driverOwed;

    private void driverShow() {
        driverOwed = false;
        closeMap();
        driverCard.who = "Driver " + Car.driver;
        driverCard.name = Car.driverName();
        driverCard.invalidate();
        driverCard.animate().cancel();
        if (driverCard.getVisibility() != View.VISIBLE) driverCard.setAlpha(0f);
        driverCard.setVisibility(View.VISIBLE);
        driverCard.animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(250)).withLayer();

        final int token = ++driverToken;
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (token != driverToken) return;
                driverCard.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(350)).withLayer();
            }
        }, 250 + 3000);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (token != driverToken) return;
                driverCard.setVisibility(View.INVISIBLE);
                mapSoon();
            }
        }, 250 + 3000 + 400);
    }

    int driverToken;

    void refreshDemo() {
        refreshNotes();
        pillDemo.set(Car.demo ? "Demo data: on" : "Demo data: off", Car.demo);
        warnChanged();
        refreshLog();
        fillSystem();
        feed();
    }

    void refreshNotes() {
        boolean box = CarLink.open();
        // made-up warnings must never mix with the car's own
        demoBox.setVisibility(Car.demoNow() ? View.VISIBLE : View.INVISIBLE);
        String tag = box ? "" : (Car.demo ? "Demo data. " : "No data. ") + Same.NO_CAR;
        if (!tag.contentEquals(demoTagPerf.getText())) demoTagPerf.setText(tag);
        readings.setNote(box ? "" : Car.demo ? "Demo data" : "No data yet");
    }

    void setLook(int step) {
        if (!Look.set(this, step)) return;
        lookForm.set("bg", Look.step);
        invalidateAll(root);
    }

    void setTheme(Theme th) {
        Theme.set(this, th);
        invalidateAll(root);
        if (mapUp) {
            closeMap();
            mapSoon();
        }
    }

    void invalidateAll(View v) {
        v.invalidate();
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) invalidateAll(g.getChildAt(i));
        }
    }

    final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!resumed && !(mapUp && started)) return;
            wakeLook("the clocks", 0);
            if (built) feed();
            h.removeCallbacks(this);
            boolean lively = (cur == perf || cur == mine.page) && !booting;
            h.postDelayed(this, lively ? 100 : 1000);
        }
    };

    static String deg(float v) {
        return Float.isNaN(v) ? "--" : Math.round(Units.temp(v)) + "°";
    }

    static String g(float v) {
        return v > 0.004f ? String.format(Locale.US, "%.2f g", v) : "--";
    }

    private long clockAt;
    private String clockSays = "";

    /** Performance and Vehicle: what the car has said when nobody was listening. */
    private final SaidOnce missed = new SaidOnce();

    private void missedLook() {
        // feed() runs once while the pages are being built, before there is a display-off page
        boolean on = built && resumed && !booting && !dark.up() && !Car.demoNow() && CarLink.open();
        if (missed.look(!on ? null : cur == perf ? SaidOnce.PERFORMANCE : cur == vehicle ? SaidOnce.VEHICLE : null, mine.values(), SystemClock.elapsedRealtime())) mine.book();
    }

    void feed() {
        Car.tick((SystemClock.uptimeMillis() - shownAt) / 1000f);

        checkOpen();
        checkLamp();
        if (driverOwed && Front.turn(Front.DRIVER, cardFree(), openShown != 0, lampShown, false)) driverShow();
        // the car has not said its mode since something was missed, or says it again
        if ((tagFor != Traction.shown() || tagOff != tagless(cur)) && !mode.active() && !booting) showTag(true);
        if (cur == phonePage) phoneList.invalidate();
        // ten times a second on the gauges: the clock is only looked at when there is another second
        long second = System.currentTimeMillis() / 1000L;
        if (second != clockAt) {
            clockAt = second;
            clockSays = new SimpleDateFormat("h:mm", Locale.US).format(new Date());
        }

        if (status.set(clockSays, Car.demoNow() || Float.isNaN(Car.outsideF) ? "--°" : deg(Car.outsideF))) np.invalidate();
        missedLook();
        long up = SystemClock.elapsedRealtime();
        if (cur == perf) {
            float cool = missed.now("cool", up), intake = missed.now("intake", up), life = missed.now("life", up);
            arcOil.set(Car.oilPsi);
            arcCool.set(cool);

            arcOil.mark(OilWatch.shown(Car.rpm));
            int hotBatt = Car.tone(Car.level(Car.BATTERY, Car.batteryV), 0);
            perfIntake.setText(deg(intake));
            perfBatt.setText(Float.isNaN(Car.batteryV) ? "--" : String.format(Locale.US, "%.1f V", Car.batteryV));
            perfBatt.setTextColor(hotBatt != 0 ? hotBatt : 0xffffffff);
            perfLat.setText(Float.isNaN(Car.lateralG) ? "--" : String.format(Locale.US, "%.2f g", Math.abs(Car.lateralG)));
            int worst = Math.max(Car.level(Car.OIL, Car.oilPsi), Math.max(Car.level(Car.COOLANT, cool), Car.level(Car.BATTERY, Car.batteryV)));
            boolean known = !Float.isNaN(Car.oilPsi) && !Float.isNaN(cool) && !Float.isNaN(Car.batteryV);
            String st = worst == 2 ? "CHECK GAUGES" : worst == 1 ? "WATCH GAUGES" : known ? "ALL SYSTEMS NORMAL" : "WAITING FOR THE ENGINE";
            perfLine.setText(st + "   ·   OUTSIDE " + (Float.isNaN(Car.outsideF) ? "--" : deg(Car.outsideF)) + "   ·   OIL LIFE "
                    + (Float.isNaN(life) ? "--" : Math.round(life) + "%"));
            perfLine.setTextColor(worst == 2 ? Car.HOT_RED : worst == 1 ? Car.HOT_AMBER : 0xff8d96a0);
        }
        if (cur == mine.page) mine.feed();
        else mine.keep();
        ServiceLog.look();
        if (service.has(cur)) service.feed();
        if (cur == vehicle) {
            readings.set(0, num(Car.fuelPct, "%.0f"));
            readings.set(1, num(Units.dist(Car.tripAMi), "%,.1f"));
            readings.set(2, num(Units.dist(Car.rangeMi), "%.0f"));
            readings.set(3, num(Units.dist(Car.tripBMi), "%,.1f"));
            readings.set(4, num(Units.econ(Car.mpgAvg), "%.1f"));
            readings.set(5, num(missed.now("life", up), "%.0f"));
            readings.set(6, num(Units.econ(Car.mpgInst), "%.1f"));
            readings.set(7, num(Units.press(Car.oilPsi), "%.0f"));
            readings.color(7, Car.tone(Car.level(Car.OIL, Car.oilPsi), 0));
            readings.set(8, num(Units.vol(Car.fuelUsedGal), "%.1f"));
            readings.set(9, num(Car.batteryV, "%.1f"));
            readings.color(9, Car.tone(Car.level(Car.BATTERY, Car.batteryV), 0));
            readings.set(10, num(Units.speed(Car.avgSpeedMph), "%.0f"));
            readings.set(11, num(Units.temp(Car.outsideF), "%.0f"));
        }
    }

    static String num(float v, String format) {
        return Float.isNaN(v) ? "--" : String.format(Locale.US, format, v);
    }

    void go(final Page p) {
        if (p == cur || booting) return;
        final Page old = cur;
        cur = p;
        if (news != null) newsLook.run();
        LastRun.page(p.name);
        shownAt = SystemClock.uptimeMillis();
        if (old == map) closeMap();
        if (old == show.page) show.left();
        if (old == mine.page) mine.left();
        // what ends something is a straight cut
        boolean ends = deck(old) != null && deck(old).ends();
        service.left(old);
        weather.left(old, p);
        feedback.left(old);
        letGo("the page was left");
        if (controls != null && (p == vehicle || p == controls.page)) carTo(p);
        if (tagOff != tagless(p) || p == mine.page || old == mine.page) showTag(!tagless(p));
        if (old == apps && hideEdit) setHideEdit(false);
        // one may have been installed or taken off since the last look
        if (p == apps) loadApps();
        if (p == settings) settingsTab(setTab, false);
        if (p == sound) fillSound();
        if (p == warnings) warnList.rows.home();
        if (p == buslog) {
            logNote = "";
            refreshLog();
        }
        h.removeCallbacks(lightAtHome);
        if (p == home) {
            h.postDelayed(lightAtHome, 1200);
            h.removeCallbacks(mapWarm);
            h.postDelayed(mapWarm, 1500);
        }

        np.setQuiet(p == map && !mapFull);
        if (p == map) {
            mapFrame.setFull(mapFull);
            mapCard.setVisibility(mapFull ? View.INVISIBLE : View.VISIBLE);

            h.removeCallbacks(mapOpener);
            h.postDelayed(mapOpener, 30);
        }
        if (ends) {
            old.v.animate().cancel();
            old.v.setVisibility(View.INVISIBLE);
        } else if (old != null) {
            old.v.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setStartDelay(0).setDuration(Ui.d(200)).withLayer()
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            if (cur != old) old.v.setVisibility(View.INVISIBLE);
                            old.v.setScaleX(1f);
                            old.v.setScaleY(1f);
                        }
                    });
        }
        feed();
        p.v.animate().cancel();
        p.v.setAlpha(1f);
        p.v.setScaleX(1f);
        p.v.setScaleY(1f);
        p.v.setVisibility(View.VISIBLE);
        settle(p, 120);
        dock.setActive(p.dock);
        if (p == perf) {
            if (!keyOnSwept && SystemClock.elapsedRealtime() - keyOnAt < 90000L) sweepArcs();
            else growRings();
        }
        // what a page needs while it is in front, whichever way it came there: also back from Troubleshooting
        if (p == mine.page) mine.shown();
        // his own limits are set on My gauges, and count here as well
        else if (p == perf) arcCool.zones(Limits.arcs(Limits.COOLANT, 260f));
        else if (p == show.page) show.shown();
        else if (p == tractionPage.page) tractionPage.shown();
        else if (p == controls.page) controls.look();
        else if (p == trouble.page) trouble.shown();
        else if (deck(p) != null) deck(p).look();
        else if (service.has(p)) service.shown(p);
        else if (weather.has(p)) weather.shown(p);
        else if (carTest != null && p == carTest.page) carTest.look();
        alertLook();
        tick.run();
    }

    void settle(Page p, int firstDelay) {
        settleViews(p.pieces, firstDelay);
    }

    void settleViews(List<View> pieces, int firstDelay) {
        for (int i = 0; i < pieces.size(); i++) {
            View v = pieces.get(i);
            v.animate().cancel();
            v.setAlpha(0f);
            v.setTranslationY(14f * Ui.s);
            v.animate().alpha(1f).translationY(0f).setStartDelay(Ui.d(firstDelay + Math.min(i, 9) * 45)).setDuration(Ui.d(420))
                    .setInterpolator(dec).withLayer();
        }
    }

    void launch(String... pkgs) {
        Intent i = null;
        for (int k = 0; k < pkgs.length && i == null; k++) i = getPackageManager().getLaunchIntentForPackage(pkgs[k]);
        if (i == null) {
            Toast.makeText(this, "That app is not on this radio", Toast.LENGTH_SHORT).show();
            return;
        }
        start(i);
    }

    static final String[] UNIT_REMEMBERS = {"com.acloud.stub.cdplay", "com.acloud.stub.localmusic", "com.acloud.stub.localradio",
            "com.acloud.stub.extradio", "com.android.fmradio", "com.acloud.stub.newonlinemusic", "com.autochips.avin"};

    static boolean unitRemembers(android.content.ComponentName cn) {
        if (cn == null) return false;
        String s = cn.flattenToShortString();
        for (String p : UNIT_REMEMBERS) if (s.contains(p)) return true;
        return false;
    }

    void start(Intent i) {
        MusicGuard.touched(i.getComponent() != null ? i.getComponent().getPackageName() : i.getPackage());
        try {
            if (unitRemembers(i.getComponent())) i = new Intent(Intent.ACTION_MAIN).setComponent(i.getComponent());
            else i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Exception e) {
            Journal.warn("start " + i, e);
            Toast.makeText(this, "Could not open that app", Toast.LENGTH_SHORT).show();
        }
    }

    void showHomeNow() {
        cur = home;
        LastRun.page(home.name);
        home.v.setVisibility(View.VISIBLE);
        home.v.setAlpha(1f);
        dock.setAlpha(1f);
        status.setAlpha(1f);
        dock.setActive(0);
        refreshDemo();
    }

    void wakeLook(String why, long dark) {
        long e = SystemClock.elapsedRealtime(), u = SystemClock.uptimeMillis();
        long asleep = wakeE >= 0 ? (e - wakeE) - (u - wakeU) : 0;
        wakeE = e;
        wakeU = u;
        if (asleep >= 1000L && asleep < WAKE_OFF_MS) wakeKeep();
        long off = Math.max(asleep, dark);
        if (off >= WAKE_OFF_MS && e - wokeAt >= WAKE_AGAIN_MS) {
            wokeAt = e;
            wakeKeep();
            // only after a real sleep: a screen that was just dark may have music playing
            if (asleep >= WAKE_OFF_MS) {
                SteadyAudio.woke(this);
                PhoneLink.woke();
                Sender.newKey();
                PhoneNotes.muteKeyOff = false;
            }
            Clock.check(this, "wake");
            CarLink.power(this, true, "wake");
            Journal.debug("wake: the unit was off " + off / 1000 + " s (asleep " + asleep / 1000 + " s, screen dark " + dark / 1000
                    + " s; seen by: " + why + "), launcher " + (resumed ? "in front" : "not in front"));
            if (resumed && built) wakeShow(why);
            else wakeOwedAt = e;
        } else if (wakeOwedAt >= 0 && resumed && built) {
            long owed = wakeOwedAt;
            wakeOwedAt = -1;
            if (e - owed <= WAKE_OWED_MS) wakeShow(why);
            else Journal.debug("wake: no start-up show, the launcher came to the front " + (e - owed) / 1000 + " s after the wake");
        }
    }

    void wakeKeep() {
        wakeE = SystemClock.elapsedRealtime();
        wakeU = SystemClock.uptimeMillis();
        Prefs.of(this).edit().putLong("wakeE", wakeE).putLong("wakeU", wakeU).putLong("wakeSlept", wakeE - wakeU)
                .putInt("wakeBoot", boots()).apply();
    }

    private int boots() {
        int boots = android.provider.Settings.Global.getInt(getContentResolver(), "boot_count", -1);
        return boots >= 0 ? boots : (int) ((System.currentTimeMillis() - SystemClock.elapsedRealtime()) / 120000L);
    }

    private boolean wakeAtStart() {
        android.content.SharedPreferences sp = Prefs.of(this);
        long e = SystemClock.elapsedRealtime(), u = SystemClock.uptimeMillis();
        long se = sp.getLong("wakeE", -1), su = sp.getLong("wakeU", -1), seen = sp.getLong("wakeSlept", -1);
        long total = e - u;
        wakeKeep();
        if (se < 0 || su < 0 || seen < 0 || se > e || su > u || seen > total) return false;
        long asleep = total - seen;
        if (asleep < WAKE_OFF_MS) return false;
        wokeAt = e;
        SteadyAudio.woke(this);
        String no = wakeNo();
        Journal.debug("wake: the launcher was started, the unit had been asleep " + asleep / 1000 + " s since it was last on the glass"
                + (no == null ? ": the start-up show" : ": no start-up show, " + no));
        if (no == null) h.postDelayed(wakeWatch, 100);
        return no == null;
    }

    private String wakeNo() {
        if (!Prefs.of(this).getBoolean("wakeshow", false)) return "it is switched off (wakeshow, off unless switched on)";
        if (startup != null || booting) return "a start-up is playing already";
        if (HeadUnit.reversing()) return "the reverse camera has the screen";
        if (stopOwed()) return "a stop warning has the screen";
        return null;
    }

    boolean stopOwed() {
        if (!built) return false;
        if (stop.getVisibility() == View.VISIBLE) return true;
        for (Warn.Entry en : Warn.active) if (en.kind == Warn.STOP && !en.shown) return true;
        return false;
    }

    void wakeShow(String why) {
        String no = wakeNo();
        if (no != null) {
            Journal.debug("wake: no start-up show, " + no);
            return;
        }
        Journal.debug("wake: the start-up show (" + why + ")");
        startBoot(Startup.WAKE);
        h.removeCallbacks(wakeWatch);
        h.postDelayed(wakeWatch, 100);
    }

    final Runnable wakeWatch = new Runnable() {
        @Override
        public void run() {
            if (startup == null || !startup.wake()) return;
            boolean camera = HeadUnit.reversing();
            if (camera || stopOwed()) {
                Journal.debug("wake: " + (camera ? "the reverse camera came up" : "a stop warning came on") + ", the show is gone");
                startup.end();
                if (built) h.post(pendingStop);
                return;
            }
            h.postDelayed(this, 100);
        }
    };

    void startBoot(int how) {
        if (startup != null) return;
        if (mode.active()) {
            mode.cancel();
            showTag(false);
        }
        closeMap();
        show.left();
        letGo("the start-up show");
        np.setQuiet(false);
        play(how);
        h.removeCallbacks(wakeWatch);
        h.postDelayed(wakeWatch, 100);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                for (Page p : pages) {
                    if (p == home) continue;
                    p.v.animate().cancel();
                    p.v.setVisibility(View.INVISIBLE);
                }
                showHomeNow();
                park();
            }
        }, 450);
    }

    void park() {
        if (startup == null) return;
        for (int i = 0; i < root.getChildCount(); i++) {
            View v = root.getChildAt(i);
            if (v != startup && v.getVisibility() == View.VISIBLE) {
                parked.add(v);
                v.setVisibility(View.INVISIBLE);
            }
        }
    }

    void play(int mode) {
        booting = true;
        startup = new Startup(this, mode, new Startup.Events() {
            @Override
            public void asked() {
                if (setup != null) setup.run();
            }

            @Override
            public void gone() {
                if (setup != null) setup.run();
            }

            @Override
            public void home() {
                if (!built) return;
                for (View v : parked) v.setVisibility(View.VISIBLE);
                parked.clear();
                settle(home, 0);
                dock.setActive(0);
            }

            @Override
            public void done(String note) {
                root.removeView(startup);
                startup = null;
                for (View v : parked) v.setVisibility(View.VISIBLE);
                parked.clear();
                booting = false;
                shownAt = SystemClock.uptimeMillis();
                if (built) np.start();
                if (built) h.post(pendingStop);

                CarLink.start(LauncherActivity.this);
                h.postDelayed(mapWarm, 6000);
                h.postDelayed(afterStart, 3000);
                if (Setup.needed(LauncherActivity.this)) openSetup();
                else jobBack();
                if (note.length() > 0) {
                    String line = "Last start-up: " + note + ".";
                    Prefs.of(LauncherActivity.this).edit().putString("lastBoot", line).apply();
                    if (verText != null) verText.setText("CTS-V launcher " + versionName() + ". " + line);
                }
                tick.run();
            }
        });
        root.addView(startup, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    void traction(int to) {
        if (!built) return;

        if (to != Car.TC_ON && jobOn()) {
            // this one is as large as the page too, and a brake job may bring it on itself
            showTag(false);
            return;
        }
        boolean free = (resumed || mapUp) && !booting && stop.getVisibility() != View.VISIBLE;
        if (to != Car.TC_ON && free) {
            closeMap();
            mode.show(to);
            return;
        }

        if (to != Car.TC_ON && !booting && stop.getVisibility() != View.VISIBLE) {
            if (!HeadUnit.reversing() && (over == null || over.stopOn == null)) tractionOverApps(to);
            showTag(false);
            return;
        }
        if (overMode != null && overMode.active() && to == Car.TC_ON) {
            overMode.leave();
            showTag(true);
            return;
        }
        if (mode.active() && to == Car.TC_ON) {
            mode.leave();
            return;
        }
        if (mode.active()) mode.cancel();
        showTag(true);
    }

    ModeScreen overMode;
    FrameLayout overWin;

    void tractionOverApps(int to) {
        try {
            if (overMode != null && overMode.active() && overWin != null && overWin.getParent() != null) {
                overMode.show(to);
                Journal.debug("mode screen over another app: " + to + " (swap)");
                return;
            }

            removeOverApps();
            final FrameLayout win = new FrameLayout(this) {
                @Override
                public boolean onTouchEvent(android.view.MotionEvent e) {
                    return true;
                }
            };
            final ModeScreen ms = new ModeScreen(this, new ModeScreen.Host() {
                @Override
                public void covered(int state) {
                }

                @Override
                public void tag(int state) {
                }

                @Override
                public void ended() {
                    removeOverApps(win);
                }
            });
            win.addView(ms, Ui.full());
            overWin = win;
            overMode = ms;

            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (ms.active()) ms.cancel();
                    removeOverApps(win);
                }
            }, 20000);
            if (overWin.getParent() == null) {
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_FULLSCREEN
                                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                        android.graphics.PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.START;
                lp.windowAnimations = 0;
                lp.setTitle("CTS-V traction mode");
                overWin.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
                ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(overWin, lp);
            }
            overMode.show(to);
            Journal.debug("mode screen over another app: " + to);
        } catch (Throwable t) {
            Journal.warn("mode screen over another app: " + t);
            removeOverApps();
        }
    }

    void removeOverApps() {
        removeOverApps(overWin);
    }

    void removeOverApps(FrameLayout w) {
        try {
            if (w != null && w.getParent() != null) ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(w);
        } catch (Throwable t) {
            Journal.warn("mode screen window: " + t);
        }
    }

    /** what the tag shows, or is on its way to */
    private int tagFor;
    /** the page it was looked at for has no tag */
    private boolean tagOff;

    void showTag(boolean fade) {
        final int st = tagFor = Traction.shown();
        modeTag.animate().cancel();
        tagOff = tagless(cur);
        // it comes at its new place, it does not jump there
        if (modeTag.place(cur == mine.page)) modeTag.setAlpha(0f);
        mine.tag(st != Car.TC_ON);
        if (tagOff) {
            modeTag.setAlpha(0f);
            modeTag.set(st);
            return;
        }
        if (st == Car.TC_ON) {
            if (!fade || modeTag.getAlpha() == 0f) {
                modeTag.setAlpha(0f);
                modeTag.set(st);
                return;
            }
            modeTag.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(250)).withEndAction(new Runnable() {
                @Override
                public void run() {
                    modeTag.set(Traction.shown());
                }
            });
            return;
        }
        if (modeTag.state != st) {
            if (fade && modeTag.getAlpha() > 0f && modeTag.state != Car.TC_ON) {
                modeTag.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(150)).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        modeTag.set(Traction.shown());
                        if (Traction.shown() != Car.TC_ON) modeTag.animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(350));
                    }
                });
                return;
            }
            modeTag.setAlpha(0f);
            modeTag.set(st);
        }
        if (fade) modeTag.animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(500));
        else modeTag.setAlpha(1f);
    }

    void showBanner(int kind, String title, String detail, final int holdMs) {
        bannerBusy = true;
        bannerAlert = null;
        banner.ok = false;

        if (mapUp) mapTell("inset", Ui.px(MapPage.BANNER));
        banner.kind = kind;
        banner.title = title;
        banner.detail = detail == null ? "" : detail;
        banner.invalidate();
        banner.animate().cancel();
        banner.setVisibility(View.VISIBLE);
        // over a card that was opened after it was made
        banner.bringToFront();
        banner.setTranslationY(bannerAway());
        banner.setAlpha(1f);
        banner.animate().translationY(0f).setStartDelay(0).setDuration(Ui.d(400)).setInterpolator(dec).withLayer();

        final int token = ++bannerToken;
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (token != bannerToken) return;
                banner.animate().translationY(bannerAway()).setStartDelay(0).setDuration(Ui.d(400)).withLayer();
            }
        }, 400 + holdMs);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (token != bannerToken) return;
                banner.setVisibility(View.INVISIBLE);
                nextBanner();
            }
        }, 900 + holdMs);
    }

    /** Above the edge of the glass, also when the screen is higher than the page. */
    private static float bannerAway() {
        return -92f * Ui.s - Ui.oy;
    }

    int bannerToken;
    /** the warning that is shown has more to say when it is tapped */
    private boolean bannerOpens;

    void showStop(String l1, String l2, String value, String unit, String name) {
        displayOn("a stop warning");
        show.end("the car has a warning");
        // whatever is held down or on the way: the warning comes first
        CarDo.stop("the car has a warning");
        CarTest.stop("the car has a warning");
        Traction.stop("the car has a warning");
        Job.yield("the car has a warning");
        AtStart.yield("the car has a warning");
        Addon.get().hide();
        closeMap();
        if (mode.active()) {
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (mode.active() && stop.getVisibility() == View.VISIBLE) {
                        mode.cancel();
                        showTag(false);
                    }
                }
            }, 520);
        }
        stopEntry = null;
        bannerQueue.clear();
        stop.line1 = l1;
        stop.line2 = l2;
        stop.value = value;
        stop.unit = unit;
        stop.name = name;
        // over whatever was opened after it: the name, the phone options, the blocked words
        stop.bringToFront();
        stop.animate().cancel();
        stop.setAlpha(0f);
        stop.setVisibility(View.VISIBLE);
        stop.animate().alpha(1f).setStartDelay(0).setDuration(Ui.d(500)).withLayer();
        if (stopAnim != null) stopAnim.cancel();
        final long t0 = SystemClock.uptimeMillis();
        stopAnim = ValueAnimator.ofFloat(0f, 1f);
        stopAnim.setDuration(Ui.d(1000));
        stopAnim.setRepeatCount(ValueAnimator.INFINITE);
        stopAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float t = (SystemClock.uptimeMillis() - t0) / 1000f;
                stop.setPulse(0.5f + 0.5f * (float) Math.sin(t * 5.2f));
            }
        });
        stopAnim.start();
    }

    void hideStop() {
        stopEntry = null;
        if (stopAnim != null) stopAnim.cancel();
        stop.animate().alpha(0f).setStartDelay(0).setDuration(Ui.d(350)).withLayer().withEndAction(new Runnable() {
            @Override
            public void run() {
                stop.setVisibility(View.INVISIBLE);
                mapSoon();
                // another one may have come while this one had the screen
                pendingStop.run();
            }
        });
    }
}
