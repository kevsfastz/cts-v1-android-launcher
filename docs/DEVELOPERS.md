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
  messages to the amplifier, and what you touch yourself (codes, daytime running lights, oil life reset, locks, lights and seats).
- Locks, lights and seats are the factory radio's own messages, recorded from one. Each setting is read first, only its own bit is changed, and
  it counts as saved when the car says so. See [`CarMenu.java`](../src/ctsv/dash/CarMenu.java).
- It checks first that its own message comes back unchanged. When anything is wrong it stops, tries the check again a few
  times, and otherwise stays quiet until the next key-on. With the key off it sends nothing.
- "Sending to the car" in Settings, System turns all of it off.

## Build it yourself

You need Python 3.8 or newer, a JDK (17 or newer) and the Android SDK with one platform and one build-tools. No Gradle.

```
python build.py --public the launcher     build/radio/cts-v1-launcher-2.1.0.apk
python build.py phone    the phone app    build/phone/ctsv-notify-2.1.0.apk
python test.py           the tests, on your computer, without a radio or a car
```

Your own settings go into `config.properties` (copy `config.example.properties`). Git ignores that file. To add things only
you need, without touching this code, see [ADDONS.md](ADDONS.md).

**Write `updates = no` in your `config.properties`.** An update only installs over an app that was signed with the same key, so your own build can't be
updated from here. With `no` it doesn't look for updates either.

What the car says, message by message: [SIGNALS.md](SIGNALS.md).

## Updates and betas

Once a day the launcher reads [CHANGELOG.md](../CHANGELOG.md) on the `main` branch of the project in `repo`. When it has a newer number than the one
installed, the driver sees everything that was written since then, and the file comes from the release `vX.Y.Z`, named
`cts-v1-launcher-X.Y.Z.apk`. Before it installs, it checks the app's name, the version and the signature. So:

- What's in CHANGELOG.md is what people read on the radio. Every point has to be on one line
- Push it to `main` only when the release is up

**Betas** work the same way from a branch named `beta`: its own CHANGELOG.md, and a release marked as pre-release. Only radios with **Get beta versions**
switched on look there. When the beta is good, its text goes to `main` and everybody gets it. A beta that needs a fix gets the next number, because nobody
is offered the number they already have.

## Problem reports

`reports` in `config.properties` is the address of a small web service that takes the text. The launcher sends it with `POST`, as `text/plain`, with the
5-character code in the header `X-Report-Code`. `200` means it arrived, `429` means too many right now. Leave it empty and there is no **Report** button.

[`Scrub.java`](../src/ctsv/dash/Scrub.java) decides which lines of the log may go out and takes the personal parts out of them.

## Car colors

Black is inside the app. The other colors are zip files in a release named `colors-1`, one for each color: `car-platinum.zip`, `car-redline.zip` and so on.
Each has the car in 72 positions, the pictures of the open doors and trunk, the one with the headlights on, and the three traction clips. Their sizes and
SHA-256 are in [`CarPacks.java`](../src/ctsv/dash/CarPacks.java), and the names are in [`CarLook.java`](../src/ctsv/dash/CarLook.java). A file with
another fingerprint is not used.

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
