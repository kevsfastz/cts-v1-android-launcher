package ctsv.dash;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;

/**
 * The steering wheel's volume and skip buttons. The radio's CAN box app has them mixed up for a CTS-V: volume up changes the
 * source, volume down mutes and the skip buttons do nothing. What a button does can be taught to that app, but the part
 * it uses for this car has no list of buttons, so it never looks at what it was taught.
 *
 * Asked to (Settings, System), this puts such a list into the radio's own copy of that part and teaches it the four
 * buttons. The radio's own file stays next to it, and Undo puts it back. Works after a restart of the radio.
 */
final class WheelButtons {
    private WheelButtons() {
    }

    interface Done {
        void on(String state);
    }

    /** the car the radio's CAN box is set to: LuZheng, Cadillac, Escalade/GMC/SLS. Only that one was ever tried. */
    private static final int PROFILE = 4025003;
    private static final String HOST = "com.kyhero.car.myhost", LIST = "assets/car_key.json", ALIAS = "wheel";
    private static final String TAUGHT = "/data/data/" + HOST + "/shared_prefs/key_study_share.xml";

    /** files on the shared storage have to belong to it, or the radio cannot read them */
    private static final String OWNER = "chmod 664 $P* && chown media_rw:media_rw ";

    static final String STOCK = "stock", FIXED = "fixed", OTHER = "other", FAILED = "failed", RESTART = "restart";

    /** The box sends 20, the button, 1 for pressed. 07 and 08 are volume up and down, 03 and 06 skip. */
    private static final String[] BUTTONS = {"20 07 01 ", "20 08 01 ", "20 03 01 ", "20 06 01 "};
    /** the radio's numbers for volume up, volume down, next, previous */
    private static final int[] DOES = {12, 13, 10, 11};

    private static final String KEYS = "{\"keyState\":{\"up\":0,\"down\":1,\"longPress\":2},\"carKeys\":["
            + "{\"key\":12,\"dataType\":\"20\",\"length\":\"2\",\"typeIndex\":0,\"type\":\"7\",\"stateIndex\":1,\"state\":1},"
            + "{\"key\":13,\"dataType\":\"20\",\"length\":\"2\",\"typeIndex\":0,\"type\":\"8\",\"stateIndex\":1,\"state\":1}]}";

    private static final Handler h = new Handler(Looper.getMainLooper());

    /** Where the radio keeps the part for this car, null when it is set to another car or is another radio. */
    private static String part(Context c) {
        android.content.ContentResolver r = c.getContentResolver();
        String name = Settings.System.getString(r, "canbus.car.plugin.name");
        int box = Settings.System.getInt(r, "canbus.can.id", 0), brand = Settings.System.getInt(r, "canbus.car.brand.id", 0);
        if (Settings.System.getInt(r, "Canset_User", 0) != PROFILE || name == null || !name.matches("[A-Za-z0-9_.-]+\\.apk") || box <= 0 || brand <= 0) return null;
        return "/data/media/0/CanBus/plugin/" + box + "/" + brand + "/" + name;
    }

    /** Why the answer is OTHER, in words. */
    static String whyOther(Context c) {
        android.content.ContentResolver r = c.getContentResolver();
        int set = Settings.System.getInt(r, "Canset_User", 0);
        String name = Settings.System.getString(r, "canbus.car.plugin.name");
        if (set == 0) return "this radio has no CAN box setting";
        if (set != PROFILE) return "the radio's CAN box is set to another car (" + set + ")";
        return part(c) == null ? "the radio does not say which part it uses for this car (" + name + ")" : "the radio's part for this car is not where it should be";
    }

    private static String taughtXml() {
        StringBuilder x = new StringBuilder("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <int name=\"key_study_size\" value=\""
                + BUTTONS.length + "\" />\n");
        for (int i = 0; i < BUTTONS.length; i++) {
            x.append("    <string name=\"").append(i).append("\">").append(BUTTONS[i]).append("</string>\n");
            x.append("    <int name=\"").append(BUTTONS[i]).append("\" value=\"").append(DOES[i]).append("\" />\n");
        }
        return x.append("</map>\n").toString();
    }

    /** Looks at the radio's files; the answer is STOCK, FIXED or OTHER. */
    static void look(Context c, Done done) {
        String part = part(c);
        if (part == null) {
            tell(done, OTHER);
            return;
        }
        RootJob.run(c, "wheel", "P=" + part + "\nif [ ! -f $P ]; then S=" + OTHER + "; elif grep -q " + LIST + " $P && grep -q '" + BUTTONS[0] + "' "
                + TAUGHT + "; then S=" + FIXED + "; else S=" + STOCK + "; fi\necho \"wheel $S\" > $STATE", "wheel ", "look", 4000L, answer(done));
    }

    static void fix(final Context c, final Done done) {
        final String part = part(c);
        if (part == null) {
            tell(done, OTHER);
            return;
        }
        final File in = new File(RootJob.path(c, "wheel.in")), out = new File(RootJob.path(c, "wheel.out")), xml = new File(RootJob.path(c, "wheel.xml"));
        // always from the radio's own file, also when it was changed before
        RootJob.run(c, "wheel", "P=" + part + "\nS=$P; [ -f $P.orig ] && S=$P.orig\ncp $S " + in + " && chmod 644 " + in + " && echo \"wheel copied\" > $STATE",
                "wheel copied", "fix", 4000L, new RootJob.Done() {
                    @Override
                    public void on(String state) {
                        String why = state == null ? "could not read the radio's file" : null;
                        if (why == null) {
                            try {
                                byte[] file = read(in);
                                write(out, ZipSigned.has(file, LIST) ? file : ZipSigned.add(file, LIST, KEYS.getBytes("UTF-8"), key(), store().getCertificate(ALIAS)));
                                write(xml, taughtXml().getBytes("UTF-8"));
                            } catch (Exception e) {
                                why = e.toString();
                            }
                        }
                        in.delete();
                        if (why != null) {
                            Journal.warn("wheel buttons: " + why);
                            tell(done, FAILED);
                            return;
                        }
                        RootJob.run(c, "wheel", "P=" + part + "\nT=" + TAUGHT + "\nD=${T%/*}\n"
                                // the copy gets its name when it is complete: the power can go at any moment
                                + "[ -f $P.orig ] || { cp $P $P.tmp && cmp -s $P $P.tmp && " + OWNER + "$P.tmp && sync && mv $P.tmp $P.orig; } || exit\n"
                                // on a new radio that app may not have saved anything yet
                                + "O=$(stat -c %u:%g ${D%/*}) || exit\n[ -d $D ] || { mkdir $D && chown $O $D && chmod 771 $D && restorecon $D; }\n[ -d $D ] || exit\nif [ -f $T ] && [ ! -f $T.orig ] && ! cmp -s " + xml + " $T; then cp -p $T $T.tmp && cmp -s $T $T.tmp && mv $T.tmp $T.orig || exit; fi\n"
                                + "cp " + out + " $P.new && " + OWNER + "$P.new && mv $P.new $P && cp " + xml + " $T.new && chown $(stat -c %u:%g $D) $T.new && chmod 660 $T.new && sync && mv $T.new $T && restorecon $T\n"
                                + "sync\ncmp -s " + out + " $P && cmp -s " + xml + " $T && echo \"wheel " + RESTART + "\" > $STATE\nrm -f " + out + " " + xml,
                                "wheel ", "fix", 12000L, 1, answer(done));
                    }
                });
    }

    static void undo(Context c, Done done) {
        String part = part(c);
        if (part == null) {
            tell(done, OTHER);
            return;
        }
        RootJob.run(c, "wheel", "P=" + part + "\nT=" + TAUGHT + "\n[ -f $P.orig ] || exit\ncp $P.orig $P.new && " + OWNER + "$P.new && mv $P.new $P || exit\n"
                + "if [ -f $T.orig ]; then cp -p $T.orig $T.new && mv $T.new $T && cmp -s $T.orig $T || exit; else rm -f $T; [ ! -e $T ] || exit; fi\nsync\ncmp -s $P.orig $P && echo \"wheel " + RESTART + "\" > $STATE",
                "wheel ", "undo", 8000L, answer(done));
    }

    private static RootJob.Done answer(final Done done) {
        return new RootJob.Done() {
            @Override
            public void on(String state) {
                tell(done, state == null ? FAILED : state.substring("wheel ".length()));
            }
        };
    }

    private static void tell(final Done done, final String state) {
        h.post(new Runnable() {
            @Override
            public void run() {
                done.on(state);
            }
        });
    }

    // ---------- the key the changed file is signed with: made on this radio, it never leaves it ----------

    private static KeyStore store() throws Exception {
        KeyStore s = KeyStore.getInstance("AndroidKeyStore");
        s.load(null);
        return s;
    }

    private static PrivateKey key() throws Exception {
        if (!store().containsAlias(ALIAS)) {
            KeyPairGenerator g = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore");
            g.initialize(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN).setKeySize(2048)
                    .setDigests(KeyProperties.DIGEST_SHA256).setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1).build());
            g.generateKeyPair();
        }
        return (PrivateKey) store().getKey(ALIAS, null);
    }

    private static byte[] read(File f) throws IOException {
        if (f.length() <= 0 || f.length() > 20000000L) throw new IOException("its size is not possible: " + f.length());
        byte[] b = new byte[(int) f.length()];
        FileInputStream in = new FileInputStream(f);
        try {
            for (int n = 0; n < b.length; ) {
                int k = in.read(b, n, b.length - n);
                if (k < 0) throw new IOException("the file ended early");
                n += k;
            }
        } finally {
            in.close();
        }
        return b;
    }

    private static void write(File f, byte[] b) throws IOException {
        FileOutputStream out = new FileOutputStream(f);
        try {
            out.write(b);
            out.getFD().sync();
        } finally {
            out.close();
        }
        f.setReadable(true, false);
    }
}
