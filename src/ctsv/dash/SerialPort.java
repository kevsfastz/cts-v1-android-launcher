package ctsv.dash;

/** Text in and out of an adapter. */
interface SerialPort {
    /** What came in, or "" when nothing did for a tenth of a second. */
    String read();

    boolean write(String text);

    void close();
}
