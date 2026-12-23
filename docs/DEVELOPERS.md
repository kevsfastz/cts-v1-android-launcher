# How it works, and how to build it

## Permissions

On the radio in the [README](../README.md) the launcher gives itself the rights it needs, once, through a helper that is built into that radio. What
you take away again afterwards stays away. On any other radio you have to switch them on once by hand, in Android's settings under Apps, Special access:

- display over other apps (warnings and messages over the map or music)
- modify system settings (dimming)
- notification access (Android's name for "may see which song is playing")
- location and microphone, under the app's own permissions

**You should know this about the radio:** its built-in helper lets *any* app on it do *anything*. That is how it left the
factory. Don't put a banking app or your main Google account on it.

## What it does on the car's network

- It mostly listens. It asks a few harmless questions after a start (temperatures, fuel, oil life), so no screen is empty.
- It sends only what is on a fixed list in [`Sender.java`](../src/ctsv/dash/Sender.java): those questions, the factory radio's own
  messages to the amplifier, and what you touch yourself (codes, daytime running lights, oil life reset).
- It checks first that its own message comes back unchanged. When anything is wrong it stops, tries the check again a few
  times, and otherwise stays quiet until the next key-on. With the key off it sends nothing.
- "Sending to the car" in Settings, System turns all of it off.

## Build it yourself

You need Python 3.8 or newer, a JDK (17 or newer) and the Android SDK with one platform and one build-tools. No Gradle.

```
python build.py --public the launcher     build/radio/cts-v1-launcher-2.0.1.apk
python build.py phone    the phone app    build/phone/ctsv-notify-2.0.1.apk
python test.py           the tests, on your computer, without a radio or a car
```

Your own settings go into `config.properties` (copy `config.example.properties`). Git ignores that file. To add things only
you need, without touching this code, see [ADDONS.md](ADDONS.md).

What the car says, message by message: [SIGNALS.md](SIGNALS.md).

## The cable, and the box

The launcher knows two adapters on the radio's USB. With both plugged in it uses the box.

- **OBDLink EX** in the OBD port. It listens with `STMA` and sends with `STPX` (raw J1850 VPW, protocol 12). While it sends one
  message it does not listen for about a fifth of a second.
- **A homemade Class 2 box** with an Arduino Nano R4. [Matt Banks](https://github.com/banks4004/Cadillac-CTS-DIC) has a great
  write-up for one.

## On the roadmap: engine data

The OBD port also has the engine computer's own network (CAN). The OBDLink EX can switch to it: protocol 6, 500 kbit/s, 11 bit.
On a 2006 CTS-V these standard requests were answered: `0106` to `0109` (fuel trims), `010C` (rpm), `0105` (coolant), `010E`
(timing) and `0110` (airflow). The cable hears only one network at a time, so this would be a page you open, not something that
runs all the time.

## Fonts and names

The font is [Saira](https://github.com/Omnibus-Type/Saira) (SIL Open Font License, `assets/saira-OFL.txt`). Cadillac, CTS-V and the V
badge belong to General Motors. This project has nothing to do with GM.
