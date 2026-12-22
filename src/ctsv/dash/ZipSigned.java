package ctsv.dash;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.Certificate;
import java.util.zip.CRC32;

/**
 * Puts one more file into an Android package and signs it again (APK Signature Scheme v2), all in memory. Nothing that was
 * in the package is changed or moved: the new file goes behind the others.
 */
final class ZipSigned {
    private ZipSigned() {
    }

    private static final int LOCAL = 0x04034b50, CENTRAL = 0x02014b50, END = 0x06054b50, V2 = 0x7109871a, RSA_SHA256 = 0x0103;
    private static final int CHUNK = 1 << 20;

    /** where the list of files begins and ends, and how many there are */
    private static final class Dir {
        int end, at, size, count;
    }

    private static Dir dir(ByteBuffer z) throws IOException {
        for (int i = z.capacity() - 22; i >= 0 && i >= z.capacity() - 22 - 0xFFFF; i--) {
            if (z.getInt(i) != END || i + 22 + (z.getShort(i + 20) & 0xFFFF) != z.capacity()) continue;
            Dir d = new Dir();
            d.end = i;
            d.count = z.getShort(i + 10) & 0xFFFF;
            d.size = z.getInt(i + 12);
            d.at = z.getInt(i + 16);
            if (d.at < 0 || d.size < 0 || d.at + (long) d.size != i) break;
            return d;
        }
        throw new IOException("not a package this can change");
    }

    static boolean has(byte[] zip, String name) throws IOException {
        ByteBuffer z = ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN);
        Dir d = dir(z);
        for (int i = 0, p = d.at; i < d.count; i++) {
            if (p + 46 > d.end || z.getInt(p) != CENTRAL) throw new IOException("its list of files is damaged");
            int n = z.getShort(p + 28) & 0xFFFF;
            if (p + 46 + n > d.end) throw new IOException("its list of files is damaged");
            if (new String(zip, p + 46, n, "UTF-8").equals(name)) return true;
            p += 46 + n + (z.getShort(p + 30) & 0xFFFF) + (z.getShort(p + 32) & 0xFFFF);
        }
        return false;
    }

    static byte[] add(byte[] zip, String name, byte[] data, PrivateKey key, Certificate cert) throws IOException, GeneralSecurityException {
        if (has(zip, name)) throw new IOException(name + " is already in it");
        ByteBuffer z = ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN);
        Dir d = dir(z);
        // an earlier signature block stands right before the list of files: it is left out
        int files = d.at;
        if (files >= 32 && new String(zip, files - 16, 16, "US-ASCII").equals("APK Sig Block 42")) {
            long size = z.getLong(files - 24);
            if (size < 24 || size + 8 > files) throw new IOException("its signature is damaged");
            files -= (int) size + 8;
        }
        byte[] n = name.getBytes("UTF-8");
        CRC32 crc = new CRC32();
        crc.update(data);

        ByteBuffer local = le(30 + n.length + data.length);
        local.putInt(LOCAL).putShort((short) 10).putShort((short) 0).putShort((short) 0).putShort((short) 0).putShort((short) 0x21)
                .putInt((int) crc.getValue()).putInt(data.length).putInt(data.length).putShort((short) n.length).putShort((short) 0).put(n).put(data);
        ByteBuffer entry = le(46 + n.length);
        entry.putInt(CENTRAL).putShort((short) 10).putShort((short) 10).putShort((short) 0).putShort((short) 0).putShort((short) 0).putShort((short) 0x21)
                .putInt((int) crc.getValue()).putInt(data.length).putInt(data.length).putShort((short) n.length).putShort((short) 0).putShort((short) 0)
                .putShort((short) 0).putShort((short) 0).putInt(0).putInt(files).put(n);

        byte[] body = join(slice(zip, 0, files), local.array());
        byte[] list = join(slice(zip, d.at, d.size), entry.array());
        ByteBuffer end = le(22);
        end.putInt(END).putInt(0).putShort((short) (d.count + 1)).putShort((short) (d.count + 1)).putInt(list.length).putInt(body.length).putShort((short) 0);
        byte[] block = block(body, list, end.array(), key, cert);
        byte[] last = end.array().clone();
        ByteBuffer.wrap(last).order(ByteOrder.LITTLE_ENDIAN).putInt(16, body.length + block.length);
        return join(body, block, list, last);
    }

    // ---------- the signature ----------

    private static byte[] block(byte[] body, byte[] list, byte[] end, PrivateKey key, Certificate cert) throws GeneralSecurityException {
        byte[] digest = part(join(num(RSA_SHA256), part(digest(body, list, end))));
        byte[] signed = join(part(digest), part(part(cert.getEncoded())), part(new byte[0]));
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(key);
        s.update(signed);
        byte[] signature = part(join(num(RSA_SHA256), part(s.sign())));
        byte[] signer = join(part(signed), part(signature), part(cert.getPublicKey().getEncoded()));
        byte[] value = part(part(signer));
        long size = 8 + 4 + value.length + 8 + 16;
        ByteBuffer b = le((int) size + 8);
        b.putLong(size).putLong(4 + value.length).putInt(V2).put(value).putLong(size);
        for (char c : "APK Sig Block 42".toCharArray()) b.put((byte) c);
        return b.array();
    }

    private static byte[] digest(byte[]... sections) throws GeneralSecurityException {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        int count = 0;
        for (byte[] section : sections) {
            for (int at = 0; at < section.length; at += CHUNK, count++) {
                int len = Math.min(CHUNK, section.length - at);
                sha.update((byte) 0xA5);
                sha.update(num(len));
                sha.update(section, at, len);
                byte[] one = sha.digest();
                all.write(one, 0, one.length);
            }
        }
        sha.update((byte) 0x5A);
        sha.update(num(count));
        return sha.digest(all.toByteArray());
    }

    // ---------- bytes ----------

    private static ByteBuffer le(int size) {
        return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static byte[] num(int v) {
        return le(4).putInt(v).array();
    }

    /** with its length in front */
    private static byte[] part(byte[] b) {
        return join(num(b.length), b);
    }

    private static byte[] slice(byte[] b, int at, int size) {
        byte[] r = new byte[size];
        System.arraycopy(b, at, r, 0, size);
        return r;
    }

    private static byte[] join(byte[]... parts) {
        int n = 0;
        for (byte[] p : parts) n += p.length;
        byte[] r = new byte[n];
        n = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, r, n, p.length);
            n += p.length;
        }
        return r;
    }
}
