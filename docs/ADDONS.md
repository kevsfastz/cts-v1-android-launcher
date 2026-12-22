# Your own additions

Things only you need do not have to go into this code, and they do not have to be public. Put them in a folder of your own.

```
cts-v1-android-launcher/   this repository
ctsv-dash-private/     yours (its place is "private.dir" in config.properties)
    src/ctsv/dash/     Java files, compiled together with the launcher's
    assets/            pictures; one with the same name replaces the launcher's
```

`python build.py` takes the folder in when it exists. `python build.py --public` leaves it out, so you can see what everybody
else gets.

## A small example

The launcher looks for a class `ctsv.dash.PrivateAddon`. What it can do is in [`Addon.java`](../src/ctsv/dash/Addon.java).

```java
package ctsv.dash;

class PrivateAddon extends Addon {
    // a warning number of your car that is not in the list yet
    @Override
    void warnings() {
        Warnings.add(0x9F, "FUEL LEVEL LOW");
    }

    // a switch of your own in Settings, System
    @Override
    void rows(Controls.Form f) {
        f.sw("hello", "Say hello");
    }

    @Override
    boolean touched(LauncherActivity a, Controls.Form.Item row) {
        if (!row.id.equals("hello")) return false;
        a.showBanner(Widgets.Banner.AMBER, "HELLO", "", 3000);
        return true;
    }
}
```

## Your name, your car, your colors

`config.properties` has the car's name and engine line, a badge picture, the app's signing key and an optional map app. Start
with a copy of `config.example.properties`; every setting is explained there.
