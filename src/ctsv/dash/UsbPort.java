package ctsv.dash;

import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;

import java.io.IOException;

/**
 * A serial port on the head unit's USB, through Android's own USB host calls: no library, no root, no driver.
 *
 * Two kinds of adapter are known: CDC-ACM, the standard class (Arduino boards that do USB themselves), and FTDI, the chip
 * in many scan tool cables. Reading and writing belong to one thread, close() may come from any.
 */
final class UsbPort implements SerialPort {
    private static final int WAIT_MS = 200, READ_MS = 100, HURRY_MS = 20;

    // CDC-ACM (USB class definition for communication devices)
    private static final int CDC_SET_LINE_CODING = 0x20, CDC_SET_CONTROL_LINES = 0x22;
    private static final int TO_INTERFACE = UsbConstants.USB_TYPE_CLASS | 0x01;

    // FTDI: vendor requests; every packet from the chip begins with two status bytes
    private static final int FTDI_VENDOR = 0x0403;
    private static final int FTDI_RESET = 0, FTDI_CONTROL_LINES = 1, FTDI_FLOW = 2, FTDI_BAUD = 3, FTDI_DATA = 4, FTDI_LATENCY = 9;
    private static final int TO_FTDI = UsbConstants.USB_TYPE_VENDOR | UsbConstants.USB_DIR_OUT;

    private final UsbDeviceConnection link;
    private final UsbInterface[] claimed;
    private final UsbEndpoint in, out;
    private final int control;
    private final boolean ftdi;
    private final byte[] packet;
    private volatile boolean closed, hurry;

    private UsbPort(UsbDeviceConnection link, UsbInterface[] claimed, UsbEndpoint in, UsbEndpoint out, int control, boolean ftdi) {
        this.link = link;
        this.claimed = claimed;
        this.in = in;
        this.out = out;
        this.control = control;
        this.ftdi = ftdi;
        packet = new byte[Math.max(64, in.getMaxPacketSize())];
    }

    static boolean isFtdi(UsbDevice d) {
        return d.getVendorId() == FTDI_VENDOR;
    }

    /** Opens it, or says why not. */
    static UsbPort open(UsbManager usb, UsbDevice d, int baud) throws IOException {
        boolean ftdi = isFtdi(d);
        UsbInterface data = null, comm = null;
        UsbEndpoint in = null, out = null;
        for (int i = 0; i < d.getInterfaceCount(); i++) {
            UsbInterface f = d.getInterface(i);
            if (f.getInterfaceClass() == UsbConstants.USB_CLASS_COMM) comm = f;
            if (data != null || !(ftdi || f.getInterfaceClass() == UsbConstants.USB_CLASS_CDC_DATA)) continue;
            UsbEndpoint a = null, b = null;
            for (int k = 0; k < f.getEndpointCount(); k++) {
                UsbEndpoint e = f.getEndpoint(k);
                if (e.getType() != UsbConstants.USB_ENDPOINT_XFER_BULK) continue;
                if (e.getDirection() == UsbConstants.USB_DIR_IN) a = e;
                else b = e;
            }
            if (a == null || b == null) continue;
            data = f;
            in = a;
            out = b;
        }
        if (data == null) throw new IOException("it has no serial port");
        UsbDeviceConnection link = usb.openDevice(d);
        if (link == null) throw new IOException("Android did not open it");
        UsbInterface[] mine = ftdi || comm == null ? new UsbInterface[]{data} : new UsbInterface[]{comm, data};
        for (UsbInterface f : mine) {
            if (link.claimInterface(f, true)) continue;
            link.close();
            throw new IOException("something else is using it");
        }
        UsbPort p = new UsbPort(link, mine, in, out, ftdi ? data.getId() + 1 : (comm == null ? data : comm).getId(), ftdi);
        try {
            if (ftdi) p.setUpFtdi(baud);
            else p.setUpCdc(baud);
        } catch (IOException e) {
            p.close();
            throw e;
        }
        return p;
    }

    private void setUpCdc(int baud) throws IOException {
        byte[] line = {(byte) baud, (byte) (baud >> 8), (byte) (baud >> 16), (byte) (baud >> 24), 0, 0, 8};
        ask(TO_INTERFACE, CDC_SET_LINE_CODING, 0, control, line);
        // DTR and RTS on: a board that does its own USB sends nothing before somebody holds the port
        ask(TO_INTERFACE, CDC_SET_CONTROL_LINES, 3, control, null);
    }

    private void setUpFtdi(int baud) throws IOException {
        ask(TO_FTDI, FTDI_RESET, 0, control, null);
        int[] b = ftdiBaud(baud);
        ask(TO_FTDI, FTDI_BAUD, b[0], b[1] << 8 | control, null);
        ask(TO_FTDI, FTDI_DATA, 8, control, null);
        ask(TO_FTDI, FTDI_FLOW, 0, control, null);
        ask(TO_FTDI, FTDI_CONTROL_LINES, 0x0303, control, null);
        ask(TO_FTDI, FTDI_LATENCY, 4, control, null);
    }

    /** The chip divides 3 MHz by a number with eighths: {value, index}. */
    static int[] ftdiBaud(int baud) {
        int eighths = (int) Math.round(24000000.0 / baud);
        int[] code = {0, 3, 2, 4, 1, 5, 6, 7};
        int divisor = eighths >> 3 | code[eighths & 7] << 14;
        if (divisor == 1) divisor = 0;
        return new int[]{divisor & 0xFFFF, divisor >> 16 & 1};
    }

    private void ask(int type, int request, int value, int index, byte[] data) throws IOException {
        if (link.controlTransfer(type, request, value, index, data, data == null ? 0 : data.length, WAIT_MS) < 0)
            throw new IOException("it refused request " + request);
    }

    @Override
    public String read() {
        if (closed) return "";
        long t0 = System.nanoTime();
        int n = link.bulkTransfer(in, packet, packet.length, hurry ? HURRY_MS : READ_MS);
        // an error comes back at once: do not run in circles until somebody notices that the device is gone
        if (n < 0 && System.nanoTime() - t0 < 5000000L) {
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        int from = ftdi ? 2 : 0;
        if (n <= from) return "";
        char[] c = new char[n - from];
        for (int i = from; i < n; i++) c[i - from] = (char) (packet[i] & 0x7F);
        return new String(c);
    }

    @Override
    public void hurry(boolean on) {
        hurry = on;
    }

    @Override
    public boolean write(String text) {
        if (closed) return false;
        byte[] b = new byte[text.length()];
        for (int i = 0; i < b.length; i++) b[i] = (byte) text.charAt(i);
        return link.bulkTransfer(out, b, b.length, WAIT_MS) == b.length;
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        // nobody holds the port any more: a board that does its own USB throws away what it would have sent
        link.controlTransfer(ftdi ? TO_FTDI : TO_INTERFACE, ftdi ? FTDI_CONTROL_LINES : CDC_SET_CONTROL_LINES, ftdi ? 0x0300 : 0, control, null, 0, WAIT_MS);
        for (UsbInterface f : claimed) link.releaseInterface(f);
        link.close();
    }
}
