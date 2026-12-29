package ctsv.dash;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/** The launcher crashes, hangs and is closed: here it really does, on threads of its own. */
final class FallTests {
    private FallTests() {
    }

    private static void check(String what, boolean ok) {
        Tests.check(what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same(what, want, got);
    }

    static void all() throws Exception {
        Thread.UncaughtExceptionHandler was = Thread.getDefaultUncaughtExceptionHandler();
        try {
            words();
            nothingPrivate();
            below();
            onAnyThread();
            nothingStopsIt();
            twoAtOnce();
            noMemory();
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(was);
        }
        howItEnded();
        afterAnUpdate();
        notTooOften();
        threeInARow();
        damaged();
        hangs();
        lines();
        inTheReport();
    }

    // ---------- a crash below Java ----------

    /** As Android 9 wrote it on 12/25/2026, when the second tester had the demo on a virtual radio. It was cut off there. */
    private static final String GL = "12-25 22:02:23.506  4388  4413 F libc    : Fatal signal 6 (SIGABRT), code -6 (SI_TKILL) in tid 4413 (RenderThread), pid 4388 (xygala.launcher)\n"
            + "12-25 22:02:23.539  4633  4633 F DEBUG   : *** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***\n"
            + "12-25 22:02:23.539  4633  4633 F DEBUG   : Build fingerprint: 'Android/sdk_phone_x86/generic_x86:9/PSR1.180720.012/4923214:userdebug/test-keys'\n"
            + "12-25 22:02:23.539  4633  4633 F DEBUG   : Revision: '0'\n"
            + "12-25 22:02:23.539  4633  4633 F DEBUG   : ABI: 'x86'\n"
            + "12-25 22:02:23.539  4633  4633 F DEBUG   : pid: 4388, tid: 4413, name: RenderThread  >>> com.xygala.launcher <<<\n"
            + "12-25 22:02:23.539  4633  4633 F DEBUG   : signal 6 (SIGABRT), code -6 (SI_TKILL), fault addr --------\n"
            + "12-25 22:02:23.539  4633  4633 F DEBUG   : Abort message: 'glCopyTexSubImage2D error! GL_INVALID_VALUE (0x501)'\n"
            + "12-25 22:02:23.539  4633  4633 F DEBUG   :     eax 00000000  ebx 00\n";
    /** And Android 8.1, whole: the launcher was ended with that signal from outside. */
    private static final String ABORT = "12-25 22:17:07.307  1856  1856 F libc    : Fatal signal 6 (SIGABRT), code 0 in tid 1856 (xygala.launcher), pid 1856 (xygala.launcher)\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   : *** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   : Build fingerprint: 'Android/sdk_phone_x86/generic_x86:8.1.0/OSM1.180201.023/4931629:userdebug/test-keys'\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   : Revision: '0'\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   : ABI: 'x86'\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   : pid: 1856, tid: 1856, name: xygala.launcher  >>> com.xygala.launcher <<<\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   : signal 6 (SIGABRT), code 0 (SI_USER), fault addr --------\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   :     eax fffffffc  ebx 0000001e  ecx fff8c348  edx 00000010\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   :     esi 000003d3  edi 00000000\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   :     xcs 00000023  xds 0000002b  xes 0000002b  xfs 0000006b  xss 0000002b\n"
            + "12-25 22:17:07.350  2580  2580 F DEBUG   :     eip ec148ae5  ebp fff8c348  esp fff8c228  flags 00200286\n"
            + "12-25 22:17:07.581  2580  2580 F DEBUG   :\n"
            + "12-25 22:17:07.581  2580  2580 F DEBUG   : backtrace:\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #00 pc 00000ae5  [vdso:ec148000] (__kernel_vsyscall+5)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #01 pc 00073d4b  /system/lib/libc.so (__epoll_pwait+43)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #02 pc 0002101e  /system/lib/libc.so (epoll_pwait+94)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #03 pc 0002106b  /system/lib/libc.so (epoll_wait+43)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #04 pc 00015617  /system/lib/libutils.so (android::Looper::pollInner(int)+183)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #05 pc 000154d6  /system/lib/libutils.so (android::Looper::pollOnce(int, int*, int*, void**)+118)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #06 pc 000e262b  /system/lib/libandroid_runtime.so (android::android_os_MessageQueue_nativePollOnce(_JNIEnv*, _jobject*, long long, int)+59)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #07 pc 007d5428  /system/framework/x86/boot-framework.oat (offset 0x606000) (android.app.NativeActivity.onWindowFocusChangedNative [DEDUPED]+136)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #08 pc 00f1d10a  /system/framework/x86/boot-framework.oat (offset 0x606000) (android.os.MessageQueue.next+218)\n"
            + "12-25 22:17:07.582  2580  2580 F DEBUG   :     #09 pc 00f16d17  /system/framework/x86/boot-framework.oat (offset 0x606000) (android.os.Looper.loop+487)\n";

    private static List<String> deep(String log, int pid) {
        Deep.Found f = Deep.of(log, "com.xygala.launcher", pid, T);
        return f == null ? new ArrayList<String>() : f.lines;
    }

    private static String last(Runs r) {
        String s = r.report(T, "", Collections.<String>emptyList()).get(0);
        return s.substring(s.indexOf("M, ") + 3);
    }

    private static void below() throws Exception {
        same("the tester's", "crash: on RenderThread, in Android's own code, signal 6 (SIGABRT), code -6 (SI_TKILL)\ncrash:   it says: glCopyTexSubImage2D error! GL_INVALID_VALUE (0x501)", join(deep(GL, 4388)));
        same("one with its places", "crash: on main, in Android's own code, signal 6 (SIGABRT), code 0 (SI_USER)\ncrash:   at vdso, __kernel_vsyscall+5\ncrash:   at libc.so, __epoll_pwait+43\ncrash:   at libc.so, epoll_pwait+94\n"
                + "crash:   at libc.so, epoll_wait+43\ncrash:   at libutils.so, android::Looper::pollInner(int)+183\ncrash:   at libutils.so, android::Looper::pollOnce(int, int*, int*, void**)+118", join(deep(ABORT, 1856)));
        same("its time", "2026-12-25 22:02:23.539", Deep.of(GL, "com.xygala.launcher", 4388, T).time);
        same("on New Year's Day it was last year", "2026-12-25 22:02:23.539", Deep.of(GL, "com.xygala.launcher", 4388, 1798761600000L + 20 * 3600000L).time);
        check("another run, another app, no text", deep(GL, 4389).isEmpty() && deep(GL.replace(">>> com.xygala.launcher", ">>> com.x.player").replace("(xygala.launcher)", "(com.x.player)"), 4388).isEmpty() && deep("", 1).isEmpty()
                && deep("logcat: unknown buffer crash", 1).isEmpty() && deep("Unable to open log device '/dev/log/crash': Permission denied", 1).isEmpty());
        same("several after each other: each its own", "2 7", deep(ABORT + GL, 4388).size() + " " + deep(GL + ABORT, 1856).size());
        same("only the first word is there", "crash: on RenderThread, in Android's own code, signal 6 (SIGABRT), code -6 (SI_TKILL)", join(deep(GL.substring(0, GL.indexOf('\n')), 4388)));
        String null11 = GL.replace("signal 6 (SIGABRT), code -6 (SI_TKILL), fault addr --------", "signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x18");
        check("where in the memory", deep(null11, 4388).get(0).endsWith("signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), address 0x18"));
        // longer names, as Android 10 and later write them
        String later = ABORT.replace("/system/lib/libc.so (epoll_wait+43)", "/apex/com.android.runtime/lib64/bionic/libc.so (epoll_wait+43) (BuildId: 5812256023147338b8a9538321d4c456)");
        same("the same place", "crash:   at libc.so, epoll_wait+43", deep(later, 1856).get(4));
        same("a file of the launcher", "crash:   at base.apk", deep(ABORT.replace("[vdso:ec148000] (__kernel_vsyscall+5)", "/data/app/com.xygala.launcher-xY1/base.apk (offset 0x5000)"), 1856).get(1));

        // a message can have anything in it
        String[][] says = {{"glCopyTexSubImage2D error! GL_INVALID_VALUE (0x501)", null}, {"Failed to create EGL surface: EGL_BAD_ALLOC", null}, {"invalid address or address of corrupt block 0x7b passed to dlfree", "invalid address or address of corrupt block 0x7b passed to ..."},
                {"JNI DETECTED ERROR IN APPLICATION: input is not valid Modified UTF-8: illegal start byte 0xf0 string: 'dinner with Alice at eight' input: '0xf0'", "JNI DETECTED ERROR IN APPLICATION: input is not valid ...8: illegal start byte 0xf0 string: ... input: ..."},
                {"JNI DETECTED ERROR IN APPLICATION: java_object == null in call to GetObjectClass", "JNI DETECTED ERROR IN APPLICATION: java_object == null in call to ..."}, {"message from Alice: call 202-555-0123", "message from ... call ..."},
                {"/storage/emulated/0/Music/Alice.mp3", "..."}, {"Alice", "..."}, {"", ""}};
        for (String[] x : says) {
            same("of the message: " + x[0], x[1] == null ? x[0] : x[1], Scrub.abort(x[0]));
            String s = join(deep(GL.replace("glCopyTexSubImage2D error! GL_INVALID_VALUE (0x501)", x[0]), 4388));
            check("nobody's name: " + s, !s.contains("Alice") && !s.contains("eight") && !s.contains("555"));
        }
        for (String log : new String[]{GL, ABORT, later, null11}) for (int pid : new int[]{4388, 1856}) for (String s : deep(log, pid)) {
            String line = "2026-12-25 22:02:23.539  " + s;
            check("every line may go out as it is: " + s, Scrub.may(line) && line.equals(Scrub.line(line)));
        }
        check("never more than twelve", deep(ABORT.replace("F DEBUG   : backtrace:", "F DEBUG   : Abort message: 'abort'"), 1856).size() + 1 == 9);
        same("only Android's list has it", "[crash: on a thread, in Android's own code, signal 11]", Deep.only(11, T).lines.toString());

        // it counts as a crash
        Runs r = new Runs();
        r.begin(null, -1, new Runs.Now(T, 1000, "1", "v", 100));
        r.page = "Track";
        r.front = true;
        Runs n = again(r);
        Runs.End e = n.begin(r.note(T, 400000), -1, new Runs.Now(T, 500000, "1", "v", 101));
        same("first nobody knows", "the radio closed it, after 6 min, page Track, in front / 100", e.words() + " / " + n.open().get(0).pid);
        same("nor after another start", 100, again(n).open().get(0).pid);
        n.found(e, Runs.CRASH);
        n.looked();
        same("then it was a crash", "by a crash in Android's own code, after 6 min, page Track, in front", e.words());
        same("counted as one", "In the last 7 days: closed by the radio 0 times, by a crash 1 time, started 2 times", again(n).counts(T));
        same("and said like that in the report", "Last time it closed by itself: " + Runs.date(T) + ", by a crash in Android's own code, after 6 min, page Track, in front", again(n).report(T, "", Collections.<String>emptyList()).get(0));
        same("what it was doing", "page Track, in front, after 6 min", Runs.state(e));
        check("asked once", n.open().isEmpty() && again(n).open().isEmpty() && n.newest(e));
        // the memory
        n = again(r);
        e = n.begin(r.note(T, 400000), -1, new Runs.Now(T, 500000, "1", "v", 101));
        n.found(e, Runs.MEMORY);
        n.looked();
        same("its own word", "Android closed it because the memory was full, after 6 min, page Track, in front / In the last 7 days: closed by the radio 0 times, by a crash 0 times, because the memory was full 1 time, started 2 times", last(again(n)) + " / " + again(n).counts(T));

        // three in a row, each in the first minute: nobody has looked at any of them yet, because it was gone again too fast
        Runs a = new Runs();
        a.begin(null, -1, new Runs.Now(T, 1000, "1", "v", 100));
        for (int i = 0; i < 3; i++) {
            check("not yet", !a.row() && !a.loop());
            Runs b = again(a);
            b.begin(a.note(T, 2000 + 10000 * i), -1, new Runs.Now(T, 9000 + 10000 * i, "1", "v", 101 + i));
            a = b;
        }
        check("now the start waits for the word", a.row() && !a.loop() && a.open().size() == 3);
        Runs radio = again(a);
        for (Runs.End x : a.open()) a.found(x, Runs.CRASH);
        a.looked();
        check("they were crashes: the page for it", a.loop() && !a.row() && again(a).loop());
        radio.looked();
        check("the radio closed it three times: no page, and nobody waits again", !radio.loop() && !radio.row());
        // two known ones and an open one, and one that is mixed with the key
        Runs two = again(a);
        two.fresh();
        check("he wants to try again", !two.loop() && !two.row());
        // the radio was off: the numbers begin again
        Runs off = again(r);
        off.begin(r.note(T, 400000), -1, new Runs.Now(T, 500, "2", "v", 100));
        check("after a restart of the radio there is nothing to look for", off.open().isEmpty());
        off = new Runs();
        off.read("{\"end\":\"r\",\"ran\":0,\"pid\":55}");
        off.begin("{\"up\":1000,\"last\":2000,\"boot\":\"1\",\"version\":\"v\",\"pid\":56}", -1, new Runs.Now(T, 500, "2", "v", 57));
        check("nor for the ones before", off.open().isEmpty());
        // the note of a version that did not write its number
        Runs old = again(r);
        old.begin("{\"up\":1000,\"last\":2000,\"boot\":\"1\",\"version\":\"v\"}", -1, new Runs.Now(T, 9000, "1", "v", 57));
        check("no number, nothing to look for", old.open().isEmpty() && !old.row());
    }

    // ---------- what is said about a crash ----------

    private static StackTraceElement at(String where, int line) {
        int dot = where.lastIndexOf('.');
        return new StackTraceElement(where.substring(0, dot), where.substring(dot + 1), "X.java", line);
    }

    private static Throwable stack(Throwable t, StackTraceElement... s) {
        t.setStackTrace(s);
        return t;
    }

    private static void words() {
        Throwable cause = stack(new IllegalStateException("closed"), at("java.io.Reader.read", 5), at("ctsv.dash.UsbPort.read", 77), at("java.lang.Thread.run", 9));
        Throwable e = stack(new RuntimeException("no answer", cause), at("ctsv.dash.CarLink$3.run", 512), at("android.os.Handler.handleCallback", 790), at("ctsv.dash.LauncherActivity.feed", 20));
        Thread t = new Thread("car-link");
        same("the whole of it", "crash: on car-link, RuntimeException: no answer\ncrash:   page Home, in front, after 5 s\ncrash:   at CarLink$3.run, line 512\ncrash:   at LauncherActivity.feed, line 20\n"
                + "crash: because of IllegalStateException: closed\ncrash:   at java.io.Reader.read, line 5\ncrash:   at UsbPort.read, line 77", join(Crash.words(t, e, "page Home, in front, after 5 s")));
        StackTraceElement[] many = new StackTraceElement[1000];
        for (int i = 0; i < many.length; i++) many[i] = at("ctsv.dash.Deep.again", i + 1);
        List<String> l = Crash.words(t, stack(new StackOverflowError(), many), "");
        same("of a thousand lines the first twelve", 13, l.size());
        check("and they are the first", l.get(0).equals("crash: on car-link, StackOverflowError") && l.get(12).endsWith("Deep.again, line 12"));
        for (int i = 0; i < many.length; i++) many[i] = at("android.view.View.draw", i + 1);
        same("never in our own code: then Android's", 13, Crash.words(t, stack(new RuntimeException(), many), "").size());
        same("Android's own around one of ours: only two of its lines", "crash: on car-link, RuntimeException\ncrash:   at android.view.View.draw, line 1\ncrash:   at android.view.View.draw, line 2\n"
                + "crash: because of IllegalStateException: closed", join(Crash.words(t, stack(new RuntimeException(null, cause), many), "").subList(0, 4)));
        // a cause that leads back to itself
        final Throwable[] ring = new Throwable[2];
        for (int i = 0; i < 2; i++) {
            final int k = i;
            ring[i] = new RuntimeException("r" + i) {
                @Override
                public synchronized Throwable getCause() {
                    return ring[1 - k];
                }
            };
            ring[i].setStackTrace(new StackTraceElement[0]);
        }
        same("no ring without an end", 2, Crash.words(t, ring[0], "").size());
        Throwable deep = new RuntimeException("d0");
        for (int i = 1; i < 50; i++) deep = new RuntimeException("d" + i, deep);
        int causes = 0;
        for (String s : Crash.words(t, deep, "")) if (s.startsWith("crash: because of")) causes++;
        same("nor more than a few causes", 4, causes);
        for (String s : Crash.words(t, e, "x")) {
            String line = "2026-12-25 14:03:05.123  " + s;
            check("every line may go out: " + s, Scrub.may(line) && line.equals(Scrub.line(line)));
        }
        check("no exception at all", join(Crash.words(null, null, "")).startsWith("crash: on a thread, nothing is known"));
    }

    private static String join(List<String> l) {
        return Lines.write(l);
    }

    /** What an exception says can be anything: a file, an address, a place, a name, half a message. */
    private static void nothingPrivate() {
        String[][] all = {
                {"/storage/emulated/0/Music/John Smith.mp3: open failed: ENOENT (No such file or directory)", "...: open failed: ENOENT (No such file or directory)"},
                {"/storage/emulated/0/John Smith (Live).mp3 (Permission denied)", "... (Permission denied)"},
                {"/data/data/com.x/files/Mom.txt", "..."},
                {"C:\\Users\\sam\\notes.txt (Access is denied)", "... (Access is denied)"},
                {"https://api.weather.gov/points/12.34,-98.76: timeout", "..."},
                {"Unable to resolve host \"sams-phone.local\": No address associated with hostname", "Unable to resolve host ...: No address associated with hostname"},
                {"failed to connect to 192.168.43.1 (port 8080) after 5000ms", "failed to connect to ... (port 8080) after 5000ms"},
                {"For input string: \"Mom called\"", "For input string: ..."},
                {"Value Mom called at text of type java.lang.String cannot be converted to int", "Value ... of type java.lang.String cannot be converted to int"},
                {"Unterminated string at character 17 of {\"from\":\"Mom\",\"text\":\"where are", "Unterminated string at character 17 of ..."},
                {"no picture of John Smith in the list", "no picture of ... in the list"},
                {"John Smith is not there", "... is not there"},
                {"no picture of Zo\u00eb D\u00edaz-L\u00f3pez", "no picture of ..."},
                {"sam@example.com wrote", "... wrote"},
                {"call 202-555-0123 failed", "call ... failed"},
                {"key 1G6XX00X000000000 not found", "key ... not found"},
                {"at 12.34567, -98.76543", "at ..."},
                {"No Activity found to handle Intent { act=android.intent.action.CALL dat=tel:2025550123 }", "No Activity found to handle Intent {...}"},
                {"first line\nsecond line with a message", "first line"},
                // and what helps stays
                {"Attempt to invoke virtual method 'int java.lang.String.length()' on a null object reference", null},
                {"Attempt to read from field 'java.lang.String ctsv.dash.Warn$Entry.text' on a null object reference", null},
                {"length=6; index=6", null},
                {"Index: 3, Size: 3", null},
                {"ctsv.dash.Theme cannot be cast to ctsv.dash.Look", null},
                {"Can't create handler inside thread that has not called Looper.prepare()", null},
                {"Can't toast on a thread that hasn't called Looper.prepare()", null},
                {"Only the original thread that created a view hierarchy can touch its views.", null},
                {"Failed to allocate a 24883212 byte allocation with 4194304 free bytes and 7MB until OOM", null},
                {"Canvas: trying to use a recycled bitmap android.graphics.Bitmap@a1b2c3d", "Canvas: trying to use a recycled bitmap android.graphics.Bitmap"},
                {"No value for places", null}};
        for (String[] x : all) {
            same("what may be said of: " + x[0], x[1] == null ? x[0] : x[1], Scrub.error(x[0]));
            // thrown by somebody else: nobody knows what is in it
            String s = join(Crash.words(new Thread("t"), theirs(new RuntimeException(x[0], theirs(new IOException(x[0])))), ""));
            check("in a crash too, and in what led to it", x[1] == null || !s.contains(x[0]) && !s.contains("John") && !s.contains("Mom") && !s.contains("sam"));
        }
        check("never long", Scrub.error(new String(new char[100000]).replace('\0', 'x')).length() <= 300);
        same("a thread with a number of its own", "crash: on a thread, RuntimeException", Crash.words(new Thread("call 202-555-0123"), stack(new RuntimeException()), "").get(0));
        same("or with a name", "crash: on a thread, RuntimeException", Crash.words(new Thread("download Alice"), stack(new RuntimeException()), "").get(0));
        for (String n : new String[]{"main", "car-link", "still there", "crash", "Thread-12", "Binder:1234_5", "AsyncTask #3", "pool-2-thread-1", "RenderThread", "FinalizerWatchdogDaemon"}) same("one everybody has", n, Scrub.thread(n));

        // what helps comes through, whoever has thrown it
        String[][] known = {
                {"Attempt to invoke virtual method 'int java.lang.String.length()' on a null object reference", null}, {"Attempt to get length of null array", null}, {"Attempt to read from null array", null},
                {"Attempt to read from field 'java.lang.String ctsv.dash.Warn$Entry.text' on a null object reference", null}, {"length=6; index=6", null}, {"length=12; regionStart=10; regionLength=5", null}, {"Index: 3, Size: 3", null},
                {"String index out of range: -1", null}, {"begin 0, end -1, length 3", null}, {"divide by zero", null}, {"ctsv.dash.Theme cannot be cast to ctsv.dash.Look", null},
                {"Can't create handler inside thread that has not called Looper.prepare()", null}, {"Can't toast on a thread that hasn't called Looper.prepare()", null},
                {"Only the original thread that created a view hierarchy can touch its views.", null}, {"Failed to allocate a 24883212 byte allocation with 4194304 free bytes and 7MB until OOM", null},
                {"Failed to allocate a 24883212 byte allocation with 4194304 free bytes and 7MB until OOM, max allowed footprint 268435456, growth limit 268435456", "Failed to allocate a 24883212 byte allocation with 4194304 free bytes and 7MB until OOM"},
                {"pthread_create (1040KB stack) failed: Try again", null}, {"Canvas: trying to use a recycled bitmap android.graphics.Bitmap@a1b2c3d", "Canvas: trying to use a recycled bitmap android.graphics.Bitmap"},
                {"Canvas: trying to draw too large(116640000bytes) bitmap.", "Canvas: trying to draw too large(116640000bytes) bitmap"}, {"No value for places", null},
                {"Unable to start activity ComponentInfo{ctsv.dash/ctsv.dash.LauncherActivity}: java.lang.IllegalStateException: Cannot display message from Alice", "Unable to start activity ComponentInfo{...}"},
                {"Unable to add window -- token android.os.BinderProxy@6cd2c5f is not valid; is your activity running?", "Unable to add window -- token android.os.BinderProxy is not valid; is your activity running?"},
                {"Unable to resolve host \"sams-phone.local\": No address associated with hostname", "Unable to resolve host ...: No address associated with hostname"},
                {"failed to connect to 192.168.43.1 (port 8080) after 5000ms", "failed to connect to ... (port 8080) after 5000ms"},
                {"failed to connect to sams-phone/192.168.43.1 (port 80) from /192.168.43.7 (port 41000) after 5000ms: isConnected failed: ECONNREFUSED (Connection refused)", "failed to connect to ...: isConnected failed: ECONNREFUSED (Connection refused)"},
                {"/storage/emulated/0/Music/Alice.mp3: open failed: ENOENT (No such file or directory)", "...: open failed: ENOENT (No such file or directory)"}, {"write failed: ENOSPC (No space left on device)", null},
                {"/storage/emulated/0/Alice.mp3 (Permission denied)", "... (Permission denied)"},
                {"Permission Denial: starting Intent { act=x dat=tel:1 } from ProcessRecord{1 2:x/u0} (pid=5, uid=6) requires android.permission.CALL_PHONE", "Permission Denial: starting Intent {...} (pid=5, uid=6) requires android.permission.CALL_PHONE"},
                {"No Activity found to handle Intent { act=android.intent.action.CALL dat=tel:2025550123 }", "No Activity found to handle Intent {...}"},
                {"Not allowed to start service Intent { cmp=a/b }: app is in background uid null", "Not allowed to start service Intent {...}: app is in background"},
                {"Value Mom called at text of type java.lang.String cannot be converted to int", "Value ... of type java.lang.String cannot be converted to int"},
                {"Unterminated string at character 17 of {\"from\":\"Mom\",\"text\":\"where are", "Unterminated string at character 17 of"}, {"For input string: \"Mom called\"", "For input string: ..."},
                {"timeout", null}, {"connect timed out", null}, {"Read timed out", null}, {"Connection reset by peer", null}, {"Socket closed", null},
                {"SharedPreferences in credential encrypted storage are not available until after user is unlocked", "... in credential encrypted storage are not available until after user is unlocked"},
                // and what nobody knows does not
                {"Cannot display message from Alice", ""}, {"Alice", ""}, {"alice is not there", ""}, {"message=where are you", ""}, {"No value for where are you", ""}, {"Mom cannot be cast to Dad", ""}, {"5 messages from alice", ""},
                {"/storage/emulated/0/Song (Message from Alice)", ""}, {"content of the notification: dinner at eight", ""}, {"index of alice", ""}, {"", ""}};
        for (String[] x : known) {
            same("said by somebody else: " + x[0], x[1] == null ? x[0] : x[1], Scrub.known(x[0]));
            same("looked at twice", Scrub.known(x[0]), Scrub.known(Scrub.known(x[0])));
        }
        Throwable alice = theirs(new IllegalStateException("Cannot display message from Alice"));
        String s = join(Crash.words(new Thread("main"), stack(new RuntimeException(alice), at("ctsv.dash.PhoneNotes.show", 5)), ""));
        check("also not in the words of ours that only repeat it: " + s, !s.contains("Alice") && s.startsWith("crash: on main, RuntimeException\n") && s.contains("because of IllegalStateException\n"));
        same("ours is ours", "it refused request 5", Crash.said(stack(new IOException("it refused request 5"), at("ctsv.dash.UsbPort.open", 5))));
        same("nothing said, nowhere", "", Crash.said(stack(new IOException("x"))) + Crash.said(stack(new IOException())));
    }

    private static <T extends Throwable> T theirs(T t) {
        t.setStackTrace(new StackTraceElement[]{at("android.app.Notification.show", 5), at("ctsv.dash.PhoneNotes.show", 5)});
        return t;
    }

    // ---------- the crash itself ----------

    private static File folder() throws IOException {
        File d = Files.createTempDirectory("falls").toFile();
        d.deleteOnExit();
        return d;
    }

    /** Whoever heard of crashes before: Android. */
    private static final class Before implements Thread.UncaughtExceptionHandler {
        final List<String> got = Collections.synchronizedList(new ArrayList<String>());
        volatile File look;
        volatile boolean there;

        @Override
        public void uncaughtException(Thread t, Throwable e) {
            if (look != null) there = new File(look, Falls.TOLD).exists();
            got.add(t.getName() + " " + e.getClass().getSimpleName());
        }
    }

    private static class Host implements Falls.Host {
        final List<String> log = Collections.synchronizedList(new ArrayList<String>());

        @Override
        public String state() {
            return "page Home, in front, after 5 s";
        }

        @Override
        public long ran() {
            return 5000;
        }

        @Override
        public void log(List<String> lines, Runnable written) {
            log.addAll(lines);
            written.run();
        }

        @Override
        public long meanwhile() {
            return 60000;
        }
    }

    private static final class Mine extends RuntimeException {
        Mine() {
            super("a test");
        }
    }

    private static Falls listen(File dir, Before b, Host h, long most) {
        Thread.setDefaultUncaughtExceptionHandler(b);
        Falls f = new Falls(dir, Thread.getDefaultUncaughtExceptionHandler(), h, most);
        f.listen();
        return f;
    }

    /** Lets a thread die, the way it does: nobody calls the handler but Java itself. */
    private static long die(String name, final Throwable e, final boolean interrupted) throws Exception {
        Thread t = new Thread(name) {
            @Override
            public void run() {
                if (interrupted) Thread.currentThread().interrupt();
                FallTests.<RuntimeException>raise(e);
            }
        };
        long at = System.nanoTime();
        t.start();
        t.join(20000);
        check(name + ": it came to its end", !t.isAlive());
        return (System.nanoTime() - at) / 1000000;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> void raise(Throwable e) throws T {
        throw (T) e;
    }

    private static void onAnyThread() throws Exception {
        for (boolean interrupted : new boolean[]{false, true}) {
            File d = folder();
            Before b = new Before();
            b.look = d;
            Host h = new Host();
            listen(d, b, h, 5000);
            check("no crash, nothing there", Falls.left(d) == null && Falls.last(d) == null);
            long ms = die("report", new Mine(), interrupted);
            check("at once: " + ms, ms < 2000);
            same("Android hears of it as before", "[report Mine]", b.got.toString());
            check("and everything was written before that", b.there);
            check("in the log: " + h.log, h.log.get(0).matches("\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3}  PROBLEM crash: on report, ctsv\\.dash\\.FallTests\\$Mine: a test") && h.log.get(1).endsWith("  crash:   page Home, in front, after 5 s")
                    && h.log.get(2).contains("  crash:   at FallTests.onAnyThread, line "));
            Falls.Left l = Falls.left(d);
            same("the next start knows", h.log + " 5000 false", l.lines + " " + l.ran + " " + l.untold);
            check("once", Falls.left(d) == null);
            same("and the report still later", h.log, Falls.last(d).lines);
        }
    }

    private static void nothingStopsIt() throws Exception {
        // everything about the exception itself goes wrong
        Throwable bad = new RuntimeException() {
            @Override
            public String getMessage() {
                throw new IllegalStateException("in the middle of it");
            }

            @Override
            public StackTraceElement[] getStackTrace() {
                throw new StackOverflowError();
            }

            @Override
            public synchronized Throwable getCause() {
                throw new OutOfMemoryError();
            }

            @Override
            public String toString() {
                throw new RuntimeException();
            }
        };
        File d = folder();
        Before b = new Before();
        listen(d, b, new Host() {
            @Override
            public String state() {
                throw new OutOfMemoryError();
            }

            @Override
            public long ran() {
                throw new RuntimeException();
            }
        }, 5000);
        die("worker", bad, false);
        same("a crash inside the handler: it still hands on", 1, b.got.size());
        Falls.Left l = Falls.left(d);
        check("and what can be said is said: " + l.lines, l.lines.get(0).contains("crash: on a thread, ctsv.dash.FallTests$") && l.lines.get(1).contains("can't be read"));

        // the log can't be written
        d = folder();
        b = new Before();
        listen(d, b, new Host() {
            @Override
            public void log(List<String> lines, Runnable written) {
                throw new IllegalStateException("no storage");
            }
        }, 5000);
        check("the log throws: at once", die("worker", new Mine(), false) < 4900 && b.got.size() == 1);
        check("the next start puts it into the log", Falls.left(d).untold);

        // the storage hangs
        d = folder();
        b = new Before();
        final CountDownLatch never = new CountDownLatch(1);
        listen(d, b, new Host() {
            @Override
            public void log(List<String> lines, Runnable written) {
                try {
                    never.await();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
        }, 2000);
        long ms = die("worker", new Mine(), false);
        check("the log hangs: it goes on after the time it has, " + ms, ms >= 1980 && ms < 15000 && b.got.size() == 1);
        l = Falls.left(d);
        check("and the next start has it", l.untold && l.lines.get(0).contains("a test"));
        never.countDown();

        // the folder is not there
        b = new Before();
        Host h = new Host();
        listen(new File(folder(), "gone"), b, h, 5000);
        die("worker", new Mine(), false);
        check("no folder: the log has it, and Android", h.log.size() > 2 && b.got.size() == 1);

        // the thread that waits has trouble of its own between the crashes
        d = folder();
        b = new Before();
        listen(d, b, new Host() {
            @Override
            public long meanwhile() {
                throw new RuntimeException("meanwhile");
            }
        }, 5000);
        Thread.sleep(100);
        die("worker", new Mine(), false);
        check("it was still waiting for the crash", Falls.left(d) != null && b.got.size() == 1);

        // or hangs there for good, because the storage does
        d = folder();
        b = new Before();
        final CountDownLatch stuck = new CountDownLatch(1), out = new CountDownLatch(1);
        listen(d, b, new Host() {
            @Override
            public long meanwhile() {
                stuck.countDown();
                try {
                    out.await();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
                return 1;
            }
        }, 5000);
        stuck.await();
        ms = die("worker", new Mine(), false);
        check("a crash does not wait for that: " + ms, ms < 4900 && Falls.left(d) != null && b.got.size() == 1);
        out.countDown();

        // what it was doing can't be said, and that takes for ever
        d = folder();
        b = new Before();
        final CountDownLatch never2 = new CountDownLatch(1);
        listen(d, b, new Host() {
            @Override
            public String state() {
                try {
                    never2.await();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
                return "";
            }
        }, 2000);
        ms = die("worker", new Mine(), false);
        check("the time counts from the crash on: " + ms, ms < 15000 && b.got.size() == 1);
        never2.countDown();

        // nobody was there before
        d = folder();
        Falls f = new Falls(d, null, new Host(), 5000);
        f.listen();
        f.uncaughtException(Thread.currentThread(), new Mine());
        check("nobody to hand on to", Falls.left(d) != null);
        // the thread that waits was never started
        d = folder();
        f = new Falls(d, null, new Host(), 5000);
        f.uncaughtException(Thread.currentThread(), new Mine());
        check("then it gets another one", Falls.left(d) != null);
        // and the storage hangs as well
        d = folder();
        final CountDownLatch never3 = new CountDownLatch(1);
        f = new Falls(d, null, new Host() {
            @Override
            public void log(List<String> lines, Runnable written) {
                try {
                    never3.await();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
        }, 2000);
        long from = System.nanoTime();
        f.uncaughtException(Thread.currentThread(), new Mine());
        check("then it goes on all the same", System.nanoTime() - from < 15000000000L);
        never3.countDown();
    }

    private static void twoAtOnce() throws Exception {
        File d = folder();
        final Before b = new Before();
        final CountDownLatch in = new CountDownLatch(1), go = new CountDownLatch(1);
        Host h = new Host() {
            @Override
            public void log(List<String> lines, Runnable written) {
                in.countDown();
                try {
                    go.await();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
                super.log(lines, written);
            }
        };
        listen(d, b, h, 10000);
        Thread[] t = new Thread[2];
        for (int i = 0; i < 2; i++) {
            t[i] = new Thread(i == 0 ? "journal" : "book") {
                @Override
                public void run() {
                    throw new Mine();
                }
            };
        }
        t[0].start();
        in.await();
        t[1].start();
        Thread.sleep(200);
        same("the second one waits, or the launcher would be gone before the first is written", 0, b.got.size());
        go.countDown();
        for (Thread x : t) x.join(10000);
        same("then both are handed on", 2, b.got.size());
        int crashes = 0;
        for (String s : h.log) if (s.contains("PROBLEM crash: on ")) crashes++;
        same("one crash is written", 1, crashes);
        check("and the first one it is", Falls.left(d).lines.get(0).contains("on journal"));
    }

    /** In a Java of its own with little memory, all of it in use when it crashes. */
    private static void noMemory() throws Exception {
        File d = folder();
        Process p = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-Xmx24m", "-XX:+UseSerialGC", "-cp", System.getProperty("java.class.path"), "ctsv.dash.FallTests$Full", d.getPath())
                .redirectErrorStream(true).start();
        p.getOutputStream().close();
        byte[] b = new byte[65536];
        int n = 0;
        for (int k; n < b.length && (k = p.getInputStream().read(b, n, b.length - n)) > 0; ) n += k;
        p.waitFor();
        String said = new String(b, 0, n, "UTF-8");
        Falls.Left l = Falls.left(d);
        check("without memory: written, and handed on: " + said, l != null && l.lines.get(0).contains("crash: on report, OutOfMemoryError") && l.lines.get(1).contains("page Home") && said.contains("handed on") && !said.contains("Exception"));
        if (l != null) for (String x : l.lines) if (x.contains("can't be")) check("with all of it: " + x, false);
    }

    static final class Full {
        static Object[] keep = new Object[100000];

        public static void main(String[] a) throws Exception {
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override
                public void uncaughtException(Thread t, Throwable e) {
                    keep = null;
                    System.out.println("handed on");
                }
            });
            Falls f = new Falls(new File(a[0]), Thread.getDefaultUncaughtExceptionHandler(), new Host(), 5000);
            f.listen();
            // a busy computer takes its time
            for (int i = 0; i < 200 && !f.warmed; i++) Thread.sleep(50);
            Thread t = new Thread("report") {
                @Override
                public void run() {
                    int n = 0;
                    for (int size = 1 << 20; size >= 16; ) {
                        try {
                            while (true) keep[n++] = new byte[size];
                        } catch (OutOfMemoryError e) {
                            size /= 2;
                            if (size < 16) throw e;
                        }
                    }
                }
            };
            t.start();
            t.join();
        }
    }

    // ---------- how it ended ----------

    private static final long DAY = 24 * 3600000L, T = 1798200000000L;

    private static Runs.Now now(long wall, long up, String boot, String version) {
        return new Runs.Now(wall, up, boot, version);
    }

    private static Runs again(Runs old) {
        Runs r = new Runs();
        r.read(old.write());
        return r;
    }

    private static void howItEnded() {
        Runs r = new Runs();
        check("the very first start", r.begin(null, -1, now(T, 20000, "5", "30000/1")) == null);
        r.page = "Vehicle";
        r.front = true;
        String note = r.note(T + 3600000, 20000 + 3600000);
        same("the radio closed it", "the radio closed it, after 1 h 0 min, page Vehicle, in front", again(r).begin(note, -1, now(T + 3700000, 3800000, "5", "30000/1")).words());
        same("a crash", "by a crash, after 47 s", again(r).begin(note, 47000, now(T + 3700000, 3800000, "5", "30000/1")).words());
        same("the radio was started", Runs.KEY, again(r).begin(note, -1, now(T + 3700000, 30000, "6", "30000/1")).kind);
        same("a radio that doesn't count its starts", Runs.KEY, again(r).begin(note, -1, now(T + 3700000, 30000, "5", "30000/1")).kind);
        same("a crash, and then the key", Runs.CRASH, again(r).begin(note, 47000, now(T + 3700000, 30000, "6", "30000/1")).kind);
        same("an update", Runs.UPDATE, again(r).begin(note, -1, now(T + 3700000, 3800000, "5", "30001/2")).kind);
        same("the same version put on again", Runs.UPDATE, again(r).begin(note, -1, now(T + 3700000, 3800000, "5", "30000/2")).kind);
        same("closed before the second note", "the radio closed it, in its first minute, page Vehicle, in front", again(r).begin(r.note(T, 20000), -1, now(T, 30000, "5", "30000/1")).words());
        r.keyOff = true;
        same("the key went off, and the radio ended its apps", Runs.KEY, again(r).begin(r.note(T, 3000000), -1, now(T, 3800000, "5", "30000/1")).kind);
        r.keyOff = false;
        r.front = false;
        r.hung = true;
        same("it hung", "the radio closed it after the page had stopped answering, after 49 min, page Vehicle, behind something else", again(r).begin(r.note(T, 3000000), -1, now(T, 3800000, "5", "30000/1")).words());
        r.hung = false;
        r.planned = true;
        same("it wanted to", Runs.ITSELF, again(r).begin(r.note(T, 3000000), -1, now(T, 3800000, "5", "30000/1")).kind);
        same("what it was doing", "page Vehicle, behind something else, after 2 h 14 min", r.state(20000 + 8040000));

        // a week of it
        Runs w = new Runs();
        w.begin(null, -1, now(T - 9 * DAY, 1000, "1", "v"));
        w.seen = true;
        for (int i = 0; i < 5; i++) {
            // the first two are older than a week
            Runs n = again(w);
            n.begin(w.note(T - (8 - i * 2) * DAY - 3600000, 100000), i % 2 == 0 ? 90000 : -1, now(T - (8 - i * 2) * DAY, 200000, "1", "v"));
            n.seen = true;
            w = n;
        }
        same("counted", "In the last 7 days: closed by the radio 2 times, by a crash 2 times, started 5 times", w.counts(T));
        same("without the date everything there is", "Lately (the radio does not know the date): closed by the radio 2 times, by a crash 3 times, started 6 times", w.counts(0));
        // it did not know the date then, and does later
        Runs u = new Runs();
        u.begin(null, -1, now(0, 1000, "1", "v"));
        Runs v = again(u);
        v.begin(u.note(0, 5000), 4000, now(0, 9000, "1", "v"));
        same("no date yet", "Last time it closed by itself: by a crash, after 4 s", v.report(0, "", Collections.<String>emptyList()).get(0));
        Runs x = again(v);
        x.begin(v.note(T, 20000), -1, now(T, 30000, "2", "v"));
        same("later it gets one", "In the last 7 days: closed by the radio 0 times, by a crash 1 time, started 3 times", x.counts(T));
        for (int i = 0; i < 500; i++) {
            Runs n = again(x);
            n.begin(x.note(T, 40000), 1000, now(T, 50000, "2", "v"));
            x = n;
        }
        check("never endless: " + x.write().length(), x.write().split("\n").length == 200);
    }

    /** From a version that left no note, as 2.1.0: Android starts the new one for the service that hears of the music, ends it once more, and then it is there. */
    private static void afterAnUpdate() {
        final String v3 = "30001/7", none = "In the last 7 days: closed by the radio 0 times, by a crash 0 times, started 1 time";
        Runs service = new Runs();
        check("nobody knows how 2.1.0 ended: nothing is said", service.begin(null, -1, new Runs.Now(T, 20000, "5", v3, 100)) == null);
        String note = service.note(T, 20100);
        Runs home = again(service);
        Runs.End e = home.begin(note, -1, new Runs.Now(T + 2000, 22000, "5", v3, 101));
        check("the one Android had only started for its service is no end either", Runs.nothing(e) && home.open().size() == 1);
        same("not in the counts, also before anybody has looked", none, again(home).counts(T + 2000));
        same("nor in the report", "It has not closed by itself so far", again(home).report(T, "", Collections.<String>emptyList()).get(0));
        Runs crashed = again(home);
        home.looked();
        check("Android has nothing about it: it is forgotten", home.open().isEmpty() && home.write().isEmpty());
        // but when it was a crash, that is not hidden
        Runs.End c = crashed.open().get(0);
        crashed.found(c, Runs.CRASH);
        crashed.looked();
        same("a crash of it is one", "by a crash in Android's own code, in its first minute / In the last 7 days: closed by the radio 0 times, by a crash 1 time, started 2 times", c.words() + " / " + again(crashed).counts(T + 2000));
        for (int i = 0; i < 2; i++) {
            Runs n = again(crashed);
            n.begin(note, i == 0 ? 500 : -1, new Runs.Now(T + 3000 + i, 23000, "5", v3, 102 + i));
            if (i == 1) for (Runs.End x : n.open()) n.found(x, Runs.CRASH);
            n.looked();
            crashed = n;
        }
        check("three in a row are three in a row", crashed.loop());

        // the home screen never came, because the launcher stood still while it was built: that is told, seen or not
        Runs stuck = new Runs();
        stuck.begin(null, -1, new Runs.Now(T, 20000, "5", v3, 100));
        stuck.hung = true;
        Runs next = again(stuck);
        e = next.begin(stuck.note(T, 26000), -1, new Runs.Now(T + 9000, 29000, "5", v3, 101));
        next.looked();
        same("one that stood still is no quiet end", "the radio closed it after the page had stopped answering, in its first minute / In the last 7 days: closed by the radio 1 time, by a crash 0 times, started 2 times",
                e.words() + " / " + again(next).counts(T + 9000));

        // he had it in front: then the radio did close it
        Runs seen = new Runs();
        seen.begin(null, -1, new Runs.Now(T, 20000, "5", v3, 100));
        seen.page = "Home";
        seen.front = seen.seen = true;
        e = again(seen).begin(seen.note(T, 21500), -1, new Runs.Now(T + 50000, 70000, "5", v3, 101));
        same("and no time nobody has measured", "the radio closed it, in its first minute, page Home, in front", e.words());
        same("another version since then", "by an update, in its first minute, page Home, in front", again(seen).begin(seen.note(T, 21500), -1, new Runs.Now(T + 50000, 70000, "5", "30002/9", 101)).words());
        same("measured", "by an update, after 6 min, page Home, in front", again(seen).begin(seen.note(T, 380000), -1, new Runs.Now(T + 400000, 420000, "5", "30002/9", 101)).words());
        // a note of 3.0.0, which did not say whether anybody had seen it
        Runs old = new Runs();
        same("one of 3.0.0 counts as before", "the radio closed it, in its first minute", old.begin("{\"up\":1000,\"last\":1100,\"boot\":\"5\",\"version\":\"v\",\"pid\":7}", -1, new Runs.Now(T, 9000, "5", "v", 8)).words());
    }

    /** The note goes to the storage once after the first minute and then every five. */
    private static void notTooOften() {
        Runs r = new Runs();
        long t = 5000000L, at = t;
        r.begin(null, -1, new Runs.Now(0, t, "1", "a"));
        List<Long> wrote = new ArrayList<Long>();
        for (long up = t; up <= t + 3600000L; up += 1000) if (r.due(up, at)) {
            at = up;
            wrote.add((up - t) / 60000);
        }
        same("in an hour", "[1, 6, 11, 16, 21, 26, 31, 36, 41, 46, 51, 56]", wrote.toString());
    }

    private static void threeInARow() {
        long[][] all = {{5000, 5000, 5000, 1}, {5000, 59999, 100, 1}, {5000, 5000, -1, 0}, {5000, 60000, 5000, 0}, {-1, 5000, 5000, 0}};
        for (long[] a : all) {
            Runs r = new Runs();
            r.begin(null, -1, now(T, 1000, "1", "v"));
            check("not yet", !r.loop());
            for (int i = 0; i < 3; i++) {
                Runs n = again(r);
                n.begin(r.note(T, 70000), a[i], now(T, 80000 + i, "1", "v"));
                check("not before the third", i == 2 || !n.loop());
                r = n;
            }
            same("three crashes right after the start: " + Arrays.toString(a), a[3] == 1, r.loop());
            if (a[3] == 0) continue;
            check("also when the note itself is gone", loopAfter(r, null, "v"));
            check("still, after the radio was off", again(r).begin(r.note(T, 90000), -1, now(T, 500, "2", "v")) != null);
            check("another version starts as ever", !loopAfter(r, r.note(T, 90000), "w"));
            r.fresh();
            check("he wants to try again", !r.loop() && !again(r).loop());
            check("and one more crash is only one", !loopAfter(r, r.note(T, 90000), "v"));
        }
    }

    /** It crashes once more after a second. */
    private static boolean loopAfter(Runs r, String note, String version) {
        Runs n = again(r);
        n.begin(note, 1000, now(T, 95000, "1", version));
        return n.loop();
    }

    private static void damaged() throws Exception {
        String[] junk = {"", "x", "{", "[]", "{}", "5", "\u0000\u0000\u0000", "{\"up\":\"a\",\"last\":-5,\"boot\":7,\"page\":[]}", "{\"last\":1e99,\"up\":1e300}"};
        for (String j : junk) {
            Runs r = new Runs();
            r.read(j + "\n" + j);
            Runs.End e = r.begin(j, -1, now(T, 5000, "1", "v"));
            check("a damaged note is no trouble: " + j, (e == null || e.ran >= 0) && !r.loop() && r.report(T, "", Collections.<String>emptyList()).size() == 2);
            File d = folder();
            Falls.put(new File(d, Falls.NEW), j, false);
            Falls.Left l = Falls.left(d);
            check("nor a damaged crash", l.ran >= 0 && l.untold);
        }
        Runs r = new Runs();
        r.read("{\"end\":\"c\",\"ran\":5,\"wall\":" + T + "}\nhalf a li\n{\"end\":\"z\"}\n{\"end\":\"r\",\"wall\":" + T + "}");
        same("a damaged line costs only itself", "In the last 7 days: closed by the radio 1 time, by a crash 1 time, started 3 times", r.counts(T));
    }

    // ---------- a page that hangs ----------

    private static void hangs() {
        StillThere s = new StillThere();
        long t = 1000;
        for (int i = 0; i < 100; i++) {
            same("all is well", StillThere.ASK, s.look(t));
            s.answer();
            t += s.pause();
        }
        s.look(t);
        long from = t;
        int what = 0;
        for (int i = 0; i < 20 && what == 0; i++) what = s.look(t += s.pause());
        check("it hangs: after " + (t - from), what == StillThere.HANGS && t - from >= 5000 && t - from <= 6000 && s.hangs());
        for (int i = 0; i < 30; i++) same("said once", StillThere.NOTHING, s.look(t += s.pause()));
        s.answer();
        same("it answers again", StillThere.ANSWERS_AGAIN, s.look(t += s.pause()));
        check("how long it was: " + s.was(), s.was() == t - from && !s.hangs());
        s.answer();
        same("and all is well", StillThere.ASK, s.look(t += 2000));
        // the whole launcher stood still, with nobody asking: that is no page that hangs
        same("everything slept", StillThere.NOTHING, s.look(t += 60000));
        same("the screen gets its time", StillThere.NOTHING, s.look(t += 1000));
        s.answer();
        same("and is there", StillThere.ASK, s.look(t += 1000));
    }

    // ---------- the lines of the log ----------

    private static void lines() {
        ReportLines r = new ReportLines();
        String first = null;
        for (int c = 0; c < 40; c++) {
            // the same one 39 times, and in the middle another
            String at = String.format("2026-12-25 10:%02d:05.123  ", c), what = c == 20 ? "IllegalStateException" : "NullPointerException";
            r.add(at + "PROBLEM crash: on main, " + what);
            r.add(at + "crash:   page Home, in front, after " + c + " s");
            for (int i = 0; i < 12; i++) r.add(at + "crash:   at CarLook.load, line " + i);
            for (int i = 0; i < 50; i++) r.add(at + "car: message " + c + " " + i + " " + new String(new char[200]).replace('\0', 'x'));
        }
        List<String> l = r.pick();
        String all = join(l);
        int same = 0, letters = 0;
        for (String s : l) {
            if (s.contains("crash: the same as at 10:00:05, page Home, in front, after ")) same++;
            letters += s.length() + 1;
        }
        same("one that comes again and again is said with its time", 38, same);
        check("the first of each is whole", all.contains("10:00:05.123  crash:   at CarLook.load, line 11") && all.contains("10:20:05.123  crash:   at CarLook.load, line 11") && all.contains("IllegalStateException"));
        check("no longer than it may be: " + letters, letters <= ReportLines.LETTERS);
        check("the newest line is there, behind the crash before it", l.get(l.size() - 1).contains("message 39 49"));
        String[] sorted = l.toArray(new String[0]);
        Arrays.sort(sorted, new java.util.Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return a.substring(0, 23).compareTo(b.substring(0, 23));
            }
        });
        check("in their order", Arrays.asList(sorted).equals(l));
        // twenty different ones: none is dropped, whatever else there is
        r = new ReportLines();
        for (int c = 0; c < 20; c++) for (int i = 0; i < 14; i++) r.add(String.format("2026-12-25 10:%02d:05.123  crash: a%d b%d", c, c, i));
        for (int i = 0; i < 5000; i++) r.add("2026-12-25 11:00:00.000  " + (i % 2 == 0 ? "box: " : "setup: ") + i);
        int crash = 0;
        for (String s : r.pick()) if (s.contains("  crash: ")) crash++;
        same("a long log drops none of them", 280, crash);
        r = new ReportLines();
        r.add("2026-12-25 10:00:00.000  launcher: the last run ended: the radio closed it, after 5 min");
        for (int i = 0; i < 5000; i++) r.add("2026-12-25 11:00:00.000  car: " + i);
        check("nor how it ended", r.pick().get(0).contains("the last run ended"));
        same("its time in words", "Dec 25, 2:03 PM", ReportLines.when("2026-12-25 14:03:05.123  PROBLEM crash: x"));
        same("without one", "", ReportLines.when("nothing"));
    }

    private static void inTheReport() {
        Runs r = new Runs();
        r.begin(null, -1, now(T, 1000, "1", "v"));
        same("nothing yet", "[It has not closed by itself so far, In the last 7 days: closed by the radio 0 times, by a crash 0 times, started 1 time]", r.report(T, "", Collections.<String>emptyList()).toString());
        r.page = "Map";
        Runs n = again(r);
        n.begin(r.note(T, 61000), 60000, now(T, 65000, "1", "v"));
        List<String> l = n.report(T, "Dec 25, 2:03 PM", Crash.words(new Thread("car-link"), stack(new Mine(), at("ctsv.dash.CarLink.open", 5)), "page Map, in front, after 1 min"));
        same("near the top", "Last time it closed by itself: " + Runs.date(T) + ", by a crash, after 1 min\nIn the last 7 days: closed by the radio 0 times, by a crash 1 time, started 2 times\n"
                + "The last crash, Dec 25, 2:03 PM:\n  on car-link, ctsv.dash.FallTests$Mine: a test\n    page Map, in front, after 1 min\n    at CarLink.open, line 5", join(l));
        same("and nothing of it is taken out", join(l), Scrub.text(join(l)));
    }
}
