package ctsv.dash;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Phone messages over whatever is on the screen: the queue, the drop-down card, the large card with reply, voice and mute.
 * They wait while a car warning or the reverse camera needs the screen.
 */
final class NotifyOver {
    interface Gate {
        String blocked();

        float top();

        boolean urgent();

        /** CarPlay or Android Auto is on the glass: the phone shows its messages there itself */
        boolean phoneScreen();
    }

    private static final String PHONE_SCREEN = "the phone's own screen is on";
    private static final float X = 162f;
    private static final long MAX_WAIT = 24000;

    private static final long HOLD_BUSY = 5000;

    private long hold() {
        return queue.isEmpty() ? PhoneNotes.holdMs() : Math.min(PhoneNotes.holdMs(), HOLD_BUSY);
    }

    private final WindowManager wm;
    private final Context c;
    private final Gate gate;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ArrayList<PhoneNote> queue = new ArrayList<PhoneNote>();
    private final HashMap<PhoneNote, Long> queuedAt = new HashMap<PhoneNote, Long>();
    final PhoneSound sound;
    final Voice voice;
    private FrameLayout win, sheetWin;
    private NotifyCard card;
    private PhoneSheet sheet;
    private PhoneNote showing;
    private int token, cmdId = 1, sttId = 100;
    private float off, popTop;

    private final HashMap<Integer, String> pending = new HashMap<Integer, String>();

    NotifyOver(Context c, Gate gate) {
        this.c = c;
        this.gate = gate;
        wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        sound = new PhoneSound(c);
        voice = new Voice(c);
        PhoneNotes.onForget = new PhoneNotes.Forget() {
            @Override
            public void gone(PhoneNote n) {
                forget(n);
            }
        };
    }

    void forget(PhoneNote n) {
        for (int i = queue.size() - 1; i >= 0; i--) {
            if (queue.get(i).key.equals(n.key)) queuedAt.remove(queue.remove(i));
        }
        if (showing != null && showing.key.equals(n.key) && sheetWin == null) gone();
    }

    void came(JSONObject j, Bitmap icon) {
        PhoneNote n = PhoneNote.from(j, icon);
        StringBuilder why = new StringBuilder();
        int what = PhoneNotes.decide(n, why);
        if (what == PhoneNotes.DROP) return;
        PhoneNotes.add(n);
        if (what == PhoneNotes.POP && gate.phoneScreen()) {
            what = PhoneNotes.LIST;
            why.append(PHONE_SCREEN);
        }
        if (what == PhoneNotes.LIST) {
            Journal.debug("phone notification to the list only (" + why + "): " + n.app);
            return;
        }
        if (showing != null && showing.conv.equals(n.conv) && card != null && sheetWin == null) {
            n.count = Math.max(n.count, showing.count + 1);
            showing = n;
            card.setNote(n);
            card.hide = PhoneNotes.hiddenNow();
            card.animate().translationX(0f).translationY(0f).alpha(1f).setStartDelay(0).setDuration(Ui.d(200));
            hold(++token, hold());
            if (PhoneNotes.sound(n)) sound.play(n.snd);
            return;
        }
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).conv.equals(n.conv)) {
                queuedAt.put(n, queuedAt.remove(queue.get(i)));
                queue.set(i, n);
                return;
            }
        }
        queue.add(n);
        queuedAt.put(n, SystemClock.uptimeMillis());
        if (showing == null) next();
        else if (sheetWin == null && card != null && !card.touching) hold(++token, HOLD_BUSY);
    }

    /** The radio has slept: what is on the glass says how old it is. */
    void woke() {
        if (card != null) card.invalidate();
    }

    void removed(String key) {
        PhoneNotes.removedOnPhone(key);
    }

    void madeUp(String pkg, String app, String title, String text, boolean reply, String link) {
        try {
            JSONObject j = new JSONObject().put("key", "test|" + SystemClock.uptimeMillis()).put("pkg", pkg).put("app", app).put("title", title)
                    .put("text", text).put("who", title).put("conv", pkg + "|" + title).put("convName", title).put("madeUp", true)
                    .put("canReply", reply).put("cat", "msg");
            if (link != null) j.put("links", new org.json.JSONArray().put(link));
            came(j, PhoneLink.icon(pkg));
        } catch (Exception ignored) {
        }
    }

    private final Runnable retry = new Runnable() {
        @Override
        public void run() {
            next();
        }
    };

    private void next() {
        h.removeCallbacks(retry);
        if (showing != null) return;
        long now = SystemClock.uptimeMillis();
        while (!queue.isEmpty()) {
            Long t = queuedAt.get(queue.get(0));
            if (t == null || now - t <= MAX_WAIT) break;
            Journal.debug("phone notification waited 24 s, list only: " + queue.get(0).app);
            queuedAt.remove(queue.remove(0));
        }
        // the phone's screen has come up meanwhile: they are on it, and in the list
        if (gate.phoneScreen()) {
            queue.clear();
            queuedAt.clear();
        }
        if (queue.isEmpty()) return;
        if (sheetWin != null || gate.blocked() != null) {
            h.postDelayed(retry, 1000);
            return;
        }
        PhoneNote n = queue.remove(0);
        queuedAt.remove(n);
        for (PhoneNote w : queue) queuedAt.put(w, now);
        try {
            show(n);
        } catch (RuntimeException x) {
            Journal.warn("phone notification window: " + x);
            removeWin();
            showing = null;
            h.postDelayed(retry, 1000);
        }
    }

    private void show(PhoneNote n) {
        showing = n;
        popTop = gate.top();
        card = new NotifyCard(c);
        card.setNote(n);
        card.hide = PhoneNotes.hiddenNow();
        card.tap = new NotifyCard.Tap() {
            @Override
            public void on(String what) {
                popTap(what);
            }

            @Override
            public void swiped() {
                gone();
            }
        };
        win = new FrameLayout(c);
        win.addView(card, new FrameLayout.LayoutParams(Ui.px(NotifyCard.W), Ui.px(NotifyCard.H)));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(Ui.px(NotifyCard.W), Ui.px(NotifyCard.H),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.x = Ui.px(X) + Math.round(Ui.ox);
        p.y = Ui.px(popTop) + Math.round(Ui.oy);
        p.windowAnimations = 0;
        p.setTitle("CTS-V phone notification");
        off = -(popTop + NotifyCard.H) * Ui.s;
        card.setTranslationY(off);
        wm.addView(win, p);
        Journal.debug("phone notification: " + n.app);
        card.animate().translationY(0f).setStartDelay(0).setDuration(Ui.d(400)).setInterpolator(new DecelerateInterpolator());
        hold(++token, hold());
        h.removeCallbacks(watch);
        h.postDelayed(watch, 500);
        if (PhoneNotes.sound(n)) sound.play(n.snd);
    }

    private void hold(final int t, long ms) {
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (t != token || showing == null) return;
                if (card != null && card.touching) {
                    hold(t, 1000);
                    return;
                }
                leave(t);
            }
        }, 400 + ms);
    }

    private final Runnable watch = new Runnable() {
        @Override
        public void run() {
            if (showing == null) return;
            String why = gate.phoneScreen() ? PHONE_SCREEN : gate.blocked();
            if (why != null) {
                Journal.debug("phone notification taken away: " + why);
                now();
                h.postDelayed(retry, 1000);
                return;
            }
            boolean hide = PhoneNotes.hiddenNow();
            if (card != null && card.hide != hide) {
                card.hide = hide;
                card.invalidate();
            }
            h.postDelayed(this, 500);
        }
    };

    private void leave(final int t) {
        if (t != token || showing == null) return;
        token++;
        final NotifyCard k = card;
        if (k != null) k.animate().translationY(off).setStartDelay(0).setDuration(Ui.d(400));
        final int mine = token;
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (mine != token) return;
                removeWin();
                showing = null;
                next();
            }
        }, 500);
    }

    void gone() {
        if (showing == null) return;
        token++;
        h.removeCallbacks(watch);
        removeWin();
        showing = null;
        h.postDelayed(retry, 300);
    }

    boolean popupUp() {
        return showing != null;
    }

    void now() {
        token++;
        h.removeCallbacks(watch);
        removeWin();
        showing = null;
    }

    private void removeWin() {
        try {
            if (win != null && win.getParent() != null) wm.removeView(win);
        } catch (RuntimeException e) {
            Journal.warn("phone notification window: " + e);
        }
        win = null;
        card = null;
    }

    private void popTap(String what) {
        PhoneNote n = showing;
        if (n == null) return;
        switch (what) {
            case "x":
                gone();
                return;
            case "mute": {
                token++;
                float bx = card != null ? card.buttonLeft("mute") : -1f;
                openSheet(n, PhoneSheet.MUTE);
                if (sheet == null) return;
                sheet.muteX = X + (bx >= 0f ? bx : 96f);
                sheet.muteY = popTop + NotifyCard.H + 4f;
                sheet.invalidate();
                return;
            }
            default:
                gone();
                sheetAct(n, what.equals("open") ? "message" : what);
        }
    }

    void openMessage(PhoneNote n) {
        sheetAct(n, "message");
    }

    private void openSheet(PhoneNote n, int mode) {
        if (sheetWin == null) {
            sheet = new PhoneSheet(c);
            sheet.act = new PhoneSheet.Act() {
                @Override
                public void on(String what) {
                    PhoneNote cur = sheet == null ? null : sheet.note;
                    if (cur != null) sheetAct(cur, what);
                }
            };
            sheetWin = new FrameLayout(c);
            sheetWin.addView(sheet, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_FULLSCREEN
                            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.TOP | Gravity.START;
            p.windowAnimations = 0;
            p.setTitle("CTS-V phone card");
            try {
                wm.addView(sheetWin, p);
            } catch (RuntimeException e) {
                Journal.warn("phone card window: " + e);
                sheetWin = null;
                sheet = null;
                return;
            }
        }
        sheet.note = n;
        sheet.mode = mode;
        sheet.hide = PhoneNotes.hiddenNow();
        sheet.words = "";
        sheet.muteX = 362f;
        sheet.muteY = 170f;
        sheet.invalidate();
        h.removeCallbacks(sheetWatch);
        h.postDelayed(sheetWatch, 500);
    }

    private final Runnable sheetWatch = new Runnable() {
        @Override
        public void run() {
            if (sheetWin == null) return;
            if (gate.urgent()) {
                Journal.debug("phone card closed: the camera or a stop warning needs the screen");
                closeSheet();
                return;
            }
            boolean hide = PhoneNotes.hiddenNow();
            if (sheet != null && sheet.hide != hide) {
                sheet.hide = hide;
                sheet.invalidate();
            }
            h.postDelayed(this, 500);
        }
    };

    void closeSheet() {
        voice.cancel();
        h.removeCallbacks(closeLater);
        try {
            if (sheetWin != null && sheetWin.getParent() != null) wm.removeView(sheetWin);
        } catch (RuntimeException e) {
            Journal.warn("phone card window: " + e);
        }
        sheetWin = null;
        sheet = null;
        if (showing != null) hold(++token, 3000);
        h.postDelayed(retry, 500);
    }

    private final Runnable closeLater = new Runnable() {
        @Override
        public void run() {
            closeSheet();
        }
    };

    private void done(PhoneNote n, String word) {
        openSheet(n, PhoneSheet.DONE);
        if (sheet == null) return;
        sheet.words = word;
        sheet.invalidate();
        h.removeCallbacks(closeLater);
        h.postDelayed(closeLater, 1400);
    }

    private boolean command(PhoneNote n, JSONObject j, String okWord) {
        int id = cmdId++;
        try {
            j.put("id", id).put("key", n.key);
        } catch (Exception ignored) {
        }
        if (n.madeUp) {
            done(n, "Test only, nothing sent");
            return false;
        }
        if (!PhoneLink.send(j)) {
            done(n, "Phone not connected");
            return false;
        }
        pending.put(id, okWord);
        return true;
    }

    private final Runnable noAnswer = new Runnable() {
        @Override
        public void run() {
            pending.clear();
            if (sheet != null && sheet.mode == PhoneSheet.DONE) {
                sheet.words = "No answer from the phone. It may not be sent.";
                sheet.invalidate();
                h.removeCallbacks(closeLater);
                h.postDelayed(closeLater, 2500);
            }
        }
    };

    void sheetAct(PhoneNote n, String what) {
        if (what.equals("message")) {
            PhoneNotes.read(n);
            openSheet(n, PhoneSheet.MESSAGE);
        } else if (what.equals("close")) {
            closeSheet();
        } else if (what.equals("reply")) {
            openSheet(n, PhoneSheet.REPLY);
        } else if (what.startsWith("quick:")) {
            sendReply(n, what.substring(6));
        } else if (what.equals("send")) {
            if (sheet != null && !sheet.words.isEmpty()) sendReply(n, sheet.words);
        } else if (what.equals("mic")) {
            mic(n);
        } else if (what.equals("mute")) {
            openSheet(n, PhoneSheet.MUTE);
        } else if (what.startsWith("mute:")) {
            mute(n, what.substring(5));
        } else if (what.equals("link")) {
            String u = n.meetingLink() != null ? n.meetingLink() : n.firstLink();
            if (u != null) openLink(u);
            PhoneNotes.read(n);
            closeSheet();
        } else if (what.equals("call")) {
            int a = n.callAction();
            boolean sent = a >= 0 ? command(n, new PhoneNotes.JSONObjectB().p("t", "act").p("i", a).j, "Calling")
                    : n.firstPhone() != null && command(n, new PhoneNotes.JSONObjectB().p("t", "call").p("number", n.firstPhone()).j, "Calling");
            if (sent) {
                PhoneNotes.read(n);
                waiting(n, "Calling...");
            }
        } else if (what.equals("read")) {
            if (command(n, new PhoneNotes.JSONObjectB().p("t", "read").j, "Marked as read")) {
                PhoneNotes.read(n);
                waiting(n, "Marking as read...");
            }
        }
    }

    private void sendReply(PhoneNote n, String text) {
        if (command(n, new PhoneNotes.JSONObjectB().p("t", "reply").p("text", text).j, "Sent")) {
            PhoneNotes.read(n);
            waiting(n, "Sending...");
        }
    }

    private void waiting(PhoneNote n, String word) {
        openSheet(n, PhoneSheet.DONE);
        if (sheet != null) {
            sheet.words = word;
            sheet.invalidate();
        }
        h.removeCallbacks(closeLater);
        h.removeCallbacks(noAnswer);
        h.postDelayed(noAnswer, 6000);
    }

    private void mic(final PhoneNote n) {
        if (voice.listening()) {
            voice.stop();
            return;
        }
        if (!PhoneLink.connected()) {
            done(n, "Phone not connected");
            return;
        }
        final int id = ++sttId;
        if (!voice.start(id, new Voice.Heard() {
            @Override
            public void level(float l) {
                if (sheet != null && sheet.mode == PhoneSheet.LISTEN) {
                    sheet.level = l;
                    sheet.invalidate();
                }
            }

            @Override
            public void stopped(String why) {
                // nobody hears him any more, and what he has said so far is on its way back to nobody
                if (why.equals(Voice.NO_PHONE) && sheet != null && sheet.mode == PhoneSheet.LISTEN && sttId == id && sheet.words.isEmpty()) {
                    done(n, "Phone not connected");
                    return;
                }
                h.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (sheet != null && sheet.mode == PhoneSheet.LISTEN && sttId == id) {
                            if (sheet.words.isEmpty()) openSheet(n, PhoneSheet.REPLY);
                            else {
                                sheet.mode = PhoneSheet.CONFIRM;
                                sheet.invalidate();
                            }
                        }
                    }
                }, 5000);
            }
        })) {
            done(n, "The microphone would not open");
            return;
        }
        openSheet(n, PhoneSheet.LISTEN);
    }

    private void mute(PhoneNote n, String how) {
        String word;
        switch (how) {
            case "30m":
                PhoneNotes.muteFor(30 * 60 * 1000L);
                word = "Muted for 30 minutes";
                break;
            case "1h":
                PhoneNotes.muteFor(60 * 60 * 1000L);
                word = "Muted for 1 hour";
                break;
            case "key":
                PhoneNotes.muteKeyOff = true;
                word = "Muted until key off";
                break;
            case "chat":
                PhoneNotes.mute("muteConvs", n.conv, n.group() ? n.convName : n.who, true);
                word = "Chat muted";
                break;
            default:
                PhoneNotes.mute("muteApps", n.pkg, n.app, true);
                word = n.app + " muted";
        }
        Journal.debug("phone notifications: " + word);
        if (showing != null && (how.equals("30m") || how.equals("1h") || how.equals("key") || showing.conv.equals(n.conv)
                || (how.equals("app") && showing.pkg.equals(n.pkg)))) gone();
        for (int i = queue.size() - 1; i >= 0; i--) {
            PhoneNote q = queue.get(i);
            boolean covered = how.equals("chat") ? q.conv.equals(n.conv) : how.equals("app") ? q.pkg.equals(n.pkg) : true;
            if (covered) queuedAt.remove(queue.remove(i));
        }
        done(n, word);
    }

    void openLink(String u) {
        if (!u.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) u = "https://" + u;
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String low = u.toLowerCase(java.util.Locale.US);
        if (low.contains("youtube.com/") || low.contains("youtu.be/")) {
            for (String p : Config.YOUTUBE_APPS.split(" ")) {
                if (p.length() > 0 && c.getPackageManager().getLaunchIntentForPackage(p) != null) {
                    i.setPackage(p);
                    break;
                }
            }
        }
        try {
            c.startActivity(i);
            Journal.debug("phone link opened" + (i.getPackage() != null ? " in " + i.getPackage() : ""));
        } catch (Exception e) {
            Journal.warn("phone link: " + e);
            try {
                c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
            }
        }
    }

    void said(JSONObject j) {
        String t = j.optString("t");
        if (t.equals("snd")) {
            sound.arrived(j.optString("snd"));
        } else if (t.equals("res")) {
            String ok = pending.remove(j.optInt("id"));
            if (ok == null || sheet == null) return;
            h.removeCallbacks(noAnswer);
            if (sheet.mode == PhoneSheet.DONE) {
                sheet.words = j.optBoolean("ok") ? ok : "Not sent: " + j.optString("why");
                sheet.invalidate();
                h.removeCallbacks(closeLater);
                h.postDelayed(closeLater, 1400);
            }
            Journal.debug("phone: " + j.optString("for") + " " + (j.optBoolean("ok") ? "ok" : "failed: " + j.optString("why")));
        } else if (t.equals("stt")) {
            if (sheet == null || j.optInt("id") != sttId) return;
            String words = j.optString("text");
            if (sheet.mode == PhoneSheet.LISTEN && !words.isEmpty()) {
                sheet.words = words;
                sheet.invalidate();
            }
            if (j.optBoolean("final") && (sheet.mode == PhoneSheet.LISTEN)) {
                voice.stop();
                if (sheet.words.isEmpty()) {
                    PhoneNote n = sheet.note;
                    done(n, "Didn't catch that");
                    final PhoneNote back = n;
                    h.removeCallbacks(closeLater);
                    h.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (sheet != null && sheet.mode == PhoneSheet.DONE) openSheet(back, PhoneSheet.REPLY);
                        }
                    }, 1400);
                } else {
                    sheet.mode = PhoneSheet.CONFIRM;
                    sheet.invalidate();
                }
            }
        }
    }

    void close() {
        queue.clear();
        queuedAt.clear();
        h.removeCallbacksAndMessages(null);
        removeWin();
        showing = null;
        if (sheetWin != null) closeSheet();
        sound.stop();
    }

    boolean sheetOpen() {
        return sheetWin != null;
    }
}
