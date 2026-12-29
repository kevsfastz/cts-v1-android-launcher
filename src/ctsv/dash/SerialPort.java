package ctsv.dash;

/** Text in and out of an adapter. */
interface SerialPort {
    /** What came in, or "" when nothing did for a tenth of a second. */
    String read();

    boolean write(String text);

    /** On: read() waits only a fiftieth of a second, so what is to be sent does not wait for the car to say something first. */
    default void hurry(boolean on) {
    }

    void close();
}
