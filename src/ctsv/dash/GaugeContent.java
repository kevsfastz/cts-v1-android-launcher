package ctsv.dash;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import java.util.Collection;

/** What one page of My gauges shows under the row of names. */
abstract class GaugeContent extends FrameLayout {
    final GaugePages.Page p;

    GaugeContent(Context c, GaugePages.Page p) {
        super(c);
        this.p = p;
    }

    /** What has to be known while it is on the glass. */
    abstract Collection<GaugeValue> values();

    /** The engine speed as fast as it goes. */
    boolean fast() {
        return false;
    }

    /** Ten times a second. now: elapsedRealtime */
    abstract void feed(GaugeFeed f, double rpm, long now);

    /** The engine speed by itself, for what can't wait for the next feed(). */
    void rpm(double rpm, long now) {
    }

    /** The same while the page itself is still coming up and nothing on it is drawn. */
    void heard(double rpm, long at) {
    }

    /** grow: the page has just been opened, its needles come up. */
    void shown(boolean grow) {
    }

    void hidden() {
    }

    /** What never moves on it is kept by the graphics chip as one picture: that takes memory, so only a page that is seen has one. */
    void keep(boolean on) {
        View s = still();
        int was = s.getLayerType(), is = on ? LAYER_TYPE_HARDWARE : LAYER_TYPE_NONE;
        if (was != is) s.setLayerType(is, null);
    }

    /** The view with what never moves. */
    abstract View still();

    /** That picture is made now, while nobody touches anything, and not at the beginning of a swipe. False: its background is not there yet. */
    boolean ready() {
        View s = still();
        if (s.getLayerType() == LAYER_TYPE_HARDWARE) return true;
        if (!GaugeGround.here(GaugeFace.of(p.look()))) return false;
        if (s.getWidth() == 0 || !s.isAttachedToWindow()) return false;
        keep(true);
        s.buildLayer();
        return true;
    }

    /** It is moved to the side now: everything on it stays as it is until it stands again. */
    void hold(boolean on) {
    }

    /** The background of the theme has changed. */
    void ground() {
    }

    /** Something has come that may not wait until the finger lets go of it. */
    boolean alarm(GaugeFeed f, double rpm, long now) {
        return false;
    }

    /** Something on it may not be moved away, the shift light or a warning: then the next page is there at once. */
    boolean busy() {
        return false;
    }

    /** One of its readings is beyond the red limit and it says so in large letters. */
    boolean trouble() {
        return false;
    }

    /** Why there are no readings, or null. False: it has no place for that, so it goes over the page. */
    boolean why(String s) {
        return false;
    }

    /** The line that says so stands here: between the names and the gauges. */
    float whyAt() {
        return 81f;
    }

    /** A tap that hit no button. */
    void tap(float x, float y) {
    }

    /** The worst level of what it shows, 2 = red. */
    int level() {
        return 0;
    }
}
