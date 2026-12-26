package ctsv.dash;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The encrypted line between the phone and the radio. phone/src/ctsv/notify/Wire.java is the same file in the other app.
 *
 * Both sides know the pairing code: the radio shows it, the driver types it into the phone once. A slow hash (PBKDF2)
 * makes the pairing key from it. For every connection each side sends 16 random bytes, and the key for that connection
 * is made from the pairing key and both. Every message is AES-256-GCM with a number that counts up, so a message that was
 * recorded cannot be sent again, on this connection or a later one.
 */
final class Wire {
    static final int CODE_LETTERS = 12;
    /** no I, O, 0 or 1: they are read wrong */
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int ROUNDS = 100000, MOST = 2 * 1024 * 1024, FIRST_MOST = 256, TAG = 16;
    private static final byte[] SALT = "ctsv-dash phone link 3".getBytes(StandardCharsets.UTF_8);
    private static final SecureRandom RANDOM = new SecureRandom();

    /** The other side has a different pairing code. */
    static final class WrongCode extends IOException {
        WrongCode() {
            super("the pairing code is not the same");
        }
    }

    static String newCode() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < CODE_LETTERS; i++) s.append(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        return s.toString();
    }

    static boolean letter(char c) {
        return LETTERS.indexOf(c) >= 0;
    }

    /** What was typed, without dashes and spaces and in capitals; null when it cannot be a code. */
    static String clean(String typed) {
        StringBuilder s = new StringBuilder();
        for (char c : typed.toUpperCase(java.util.Locale.US).toCharArray()) if (letter(c)) s.append(c);
        return s.length() == CODE_LETTERS ? s.toString() : null;
    }

    /** "ABCD-EFGH-JKLM" */
    static String shown(String code) {
        return code.substring(0, 4) + "-" + code.substring(4, 8) + "-" + code.substring(8);
    }

    /** Takes a second or two on the radio: once for each code, never on the main thread. */
    static byte[] key(String code) throws Exception {
        return SecretKeyFactory.getInstance("PBKDF2withHmacSHA256").generateSecret(new PBEKeySpec(code.toCharArray(), SALT, ROUNDS, 256)).getEncoded();
    }

    private final DataInputStream in;
    private final DataOutputStream out;
    private final SecretKeySpec key;
    private final int me, other;
    private long sent, received;

    /** Greets the other side. The radio is side 1, the phone side 2. */
    Wire(DataInputStream in, DataOutputStream out, byte[] pairing, boolean radio) throws Exception {
        this.in = in;
        this.out = out;
        me = radio ? 1 : 2;
        other = 3 - me;
        byte[] mine = new byte[16], theirs = new byte[16];
        RANDOM.nextBytes(mine);
        out.write(mine);
        out.flush();
        in.readFully(theirs);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(pairing, "HmacSHA256"));
        mac.update(radio ? mine : theirs);
        mac.update(radio ? theirs : mine);
        key = new SecretKeySpec(mac.doFinal(), "AES");
    }

    private Cipher cipher(int mode, int side, long number) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, key, new GCMParameterSpec(TAG * 8, ByteBuffer.allocate(12).putInt(side).putLong(number).array()));
        return c;
    }

    synchronized void write(String text) throws Exception {
        byte[] b = cipher(Cipher.ENCRYPT_MODE, me, sent++).doFinal(text.getBytes(StandardCharsets.UTF_8));
        out.writeInt(b.length);
        out.write(b);
        out.flush();
    }

    /** One thread only. */
    String read() throws Exception {
        int n = in.readInt();
        // the greeting is short: nobody gets memory from us before we know who it is
        if (n < TAG || n > (received == 0 ? FIRST_MOST : MOST)) throw received == 0 ? new WrongCode() : new IOException("bad length " + n);
        byte[] b = new byte[n];
        in.readFully(b);
        try {
            return new String(cipher(Cipher.DECRYPT_MODE, other, received++).doFinal(b), StandardCharsets.UTF_8);
        } catch (javax.crypto.AEADBadTagException e) {
            throw received == 1 ? new WrongCode() : new IOException("a message was changed on the way");
        }
    }
}
