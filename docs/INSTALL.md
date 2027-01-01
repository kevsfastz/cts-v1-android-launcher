# Install it, step by step

**Already have it?** Go to [Update it](#already-have-it-on-your-radio). **New to this?** Start at the top and go down, that's all you have to do.

1. [Read this first](#read-this-first)
2. [What to buy](#what-to-buy)
3. [Put the radio in](#step-1-put-the-radio-in)
4. [Plug in the cable](#step-2-plug-in-the-cable)
5. [Install the launcher](#step-3-install-the-launcher)
6. [Tap Set up](#step-4-tap-set-up)

## Read this first

- **I don't sell kits and I can't build one for you.** Everything you need is on this page.
- I tested it on **one car** (2006 CTS-V, LS2, 6-speed, Bose) and **one radio** (the one below). Other cars and radios may work
  partly or not at all. [What's confirmed so far](FAQ.md#confirmed-radios-and-cars)
- **Do this at your own risk.** Nothing in here should cause any permanent damage to your car. But it's your car, and I can't be
  responsible for it.

## Do I need a new radio or the cable?

- **Already have an Android radio in your CTS?** Try it, you may only need the cable. I've only tested it on the one below, so [tell me if yours works](https://ctsv1-reports.pages.dev/feedback?from=github)
- **No cable yet?** You still get the home screen, music, map and weather. Everything about the car needs the cable

## What to buy

The first three were about $310 with the recommended radio, or $260 with the one I have, when I wrote this.

- ⭐ **1. The radio, recommended:** [Toeeklsa 10.1 inch](https://www.amazon.com/dp/B0DHRNF222), about $240. 8 cores, 4 GB of memory. Pick the size **2003-2007 10.1 Inch**
  - **Or the one I have:** [EWLSAC 10 inch for the 2003 to 2007 CTS](https://www.amazon.com/dp/B0F6N6BL6R), about $185. Cheaper, but slower
- **2. The cable:** [OBDLink EX](https://www.amazon.com/dp/B081VQVD3F). This is how the radio talks to the car
  - *Or an alternative DIY more permanent option:* build your own box. It sits behind the radio and leaves the OBD port free, but you have to solder it. Matt Banks has a [great write-up](https://github.com/banks4004/Cadillac-CTS-DIC)
- **3. The antenna adapter:** [this one](https://www.amazon.com/dp/B07TT4F1TM), so the radio works with the car's antenna
- *Optional:* [a GPS adapter](https://www.amazon.com/dp/B07MCL8R3G), to use the car's own GPS antenna instead of the one that comes with the radio

**Which radio should you buy?** If you can spend about $50 more, get the recommended one. Mine works fine and I have no issues with it, but
it's a cheap unit without much power, so it can get a little laggy with heavy apps like SiriusXM. The recommended one has a faster
processor and more memory.

**Just know this before you order:** mine is the one I built and tested everything on. Another owner has the launcher running on the
recommended one in a 2004, and it installed and works. The steering wheel buttons and the backup camera are up to the radio, and nobody
has told me about those yet, so I can't promise them. If you have it, [tell me how it works](https://ctsv1-reports.pages.dev/feedback?from=github).

Two things that may confuse you: both radios' listings say Android 14. Mine is really Android 8.1, and another owner's faster one is
Android 10. And the cable's listing only talks about Ford. All of that is fine. The cable works on this Cadillac too.

## Step 1: Put the radio in

It has its own page, with the wires and the backup camera: **[Putting the radio in](RADIO.md)**. Already in? Go on with step 2.

<a name="2-the-class-2-box"></a>

## Step 2: Plug in the cable

1. One end goes into the car's **OBD port** under the dash.
2. The other end goes into the radio's **USB lead**.

That's all. Everything about the car comes through this one cable.

<a name="install-it"></a><a name="1-the-launcher-on-the-radio"></a>

## Step 3: Install the launcher

Do this with the key on and the car parked. If you want to take your time, put a charger on the battery.

The radio needs Wi-Fi for this. Your phone's hotspot is fine. If it asks for a language, pick yours.

1. On the radio, open **Chrome** and type in **kevsfastz.github.io**. Tap **Quick start** there and go to step 4
2. Tap **Download for the radio**. Or, when you read this on the radio, tap here: **[cts-v1-launcher-3.0.5.apk](https://github.com/kevsfastz/cts-v1-android-launcher/releases/download/v3.0.5/cts-v1-launcher-3.0.5.apk)**. If Chrome asks whether to keep the file, keep it.
3. Go back to the home screen and open **File Manager**.
4. Tap **Internal shared storage**, then **Download**, then **cts-v1-launcher-3.0.5.apk**.
5. If the radio warns you about unknown apps, tap **CONTINUE**. If it says that isn't allowed, tap **SETTINGS**, switch on
   **Allow from this source** and go back.
6. Tap **INSTALL**.
7. If **Google Play Protect** stops you, tap **More details**, then **Install without scanning**. It does that because it has never
   seen this app.
8. Tap **OPEN**.

## Step 4: Tap Set up

The first time it opens, the launcher sets up the radio for you:

1. Pick your car's **year** and **color**, and say if you use CarPlay or Android Auto. If it asks which app that is, tap yours. Then tap **Next**. Every color but black is a download, so the radio needs internet for it.

![Which car do you have?](pictures/setup-car.jpg)

2. Tap your **time zone**.
3. Tap **Set up** and wait for the check marks.
4. Tap **Restart the radio**. If it says **Done** instead, tap that. Orange lines tell you what to do by hand.

![Set up your radio](pictures/setup.jpg)

That does all of this in one go:

- Gives the launcher the permissions it needs
- Makes it the home screen, so it comes up by itself when you start the car
- Turns off the radio's language question at every start
- Sets the time zone
- Fixes the steering wheel buttons. On a CTS-V this radio has them mixed up: volume up changes the source, volume down mutes, and skip does
  nothing

If the radio asks **Open CTS-V when this USB device is connected?**, check the box and tap **OK**.

**The line "This radio"** tells you if yours is the one this was made on. If it says **A different one**, keep going. The car's data should still
work, and the steering wheel, camera and moon buttons may not.

**Check that it worked:** start the engine and open **Performance**. The numbers fill in within about 15 seconds. If they don't, look at
[Help](HELP.md).

You can open this screen again any time: **Settings**, **System**, **Set up this radio**.

## Did you install it? Tell me how it went

**[Tap here, it takes a minute](https://ctsv1-reports.pages.dev/feedback?from=github)**. What car, which radio, did it work, did anything break, and what you'd like me to add. You don't need an
account, and only I can read it.

---

## Already have it on your radio?

The radio tells you about the new version by itself. Tap **Update**, that's it. All your settings stay.

**No message on your radio?** Then you have version 2.0.1 or older, and those can't update by themselves. Install the new one by hand once, the steps are below. **Don't uninstall the old one,** that way you keep your settings.

### Check for it yourself, with a picture for every tap

Do this with the car parked and the key on. The radio needs internet, your phone's hotspot is fine.

**1.** On the home screen tap **Settings**.

![Tap Settings](pictures/beta-1-home.jpg)

**2.** Tap **System** at the top. Then tap **Check** next to **Launcher**.

![Tap System, then Check](pictures/beta-2-check.jpg)

**3.** The radio shows you what's new. Tap **Update**.

![Tap Update](pictures/beta-4-card.jpg)

**4.** Now wait and leave the key on. The screen goes away for a moment and comes back by itself. **If it stays black, press the home button.**

**5.** You see **What's new in 3.0**. Tap **OK, got it**. That's it, and all your settings are still there.

![Tap OK, got it](pictures/beta-5-new.jpg)

**Does your radio ask you something in between?** Some do. Allow it and tap **INSTALL**. If the launcher doesn't come back after that, press the home button.

### Install it by hand

Only if your radio doesn't tell you about the new version:

1. On the radio, open **Chrome**, come to this page and tap this: **[download version 3.0.5](https://github.com/kevsfastz/cts-v1-android-launcher/releases/download/v3.0.5/cts-v1-launcher-3.0.5.apk)**. If Chrome asks whether to keep the file, keep it.
2. Go back to the home screen. Tap the **four little squares** at the bottom, then **File Manager**.
3. Tap **Internal shared storage**, then **Download**, then **cts-v1-launcher-3.0.5.apk**.
4. Tap **INSTALL**, then **OPEN**. If the radio warns you about unknown apps first, tap **CONTINUE**.

**Don't uninstall the old one.** That way you keep your settings.

### I want my old version back

Tap **Settings**, **System**, then **More** next to **Launcher**. Tap **Go back** next to **Previous version**, then **Tap again**. That works if you did it with the **Check** button, but not every radio allows it.

### When there's a new version

**The radio tells you.** You see what's new and pick **Update**, **Later** or **Skip this version**. Nothing installs without you. To check
yourself: **Settings**, **System**, then **Check** next to **Launcher**. It says **Update** when there is one.

**Still on 2.0.1 or older?** That one can't update by itself yet. Do it by hand this one time:
[here's how](#already-have-it-on-your-radio).

What changed in each version is in the [list of changes](../CHANGELOG.md).

**You're done.** Everything after this is extra. If you have a minute, **[tell me how it went](https://ctsv1-reports.pages.dev/feedback?from=github)**.
