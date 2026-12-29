# CTS-V1 Android Launcher

## Quick answers

**Do I need an Android phone?** No. It all runs on the radio in your dash, so it doesn't matter if you have an iPhone or an Android phone.

**What do I need to buy?**

1. **The radio.** Both of these are made for our dash and come with a harness and a backup camera:
   - ⭐ **[Recommended: the better, faster radio](https://www.amazon.com/dp/B0DHRNF222)**, about $240. If you're buying one today, get this one. Pick the size **2003-2007 10.1 Inch**
   - **[The one I have](https://www.amazon.com/dp/B0F6N6BL6R)**, about $185. It works fine and costs less, it's just slower

   I haven't tried the launcher on the faster one myself yet. Already have an Android radio in your CTS? Try it on that one first
2. **The cable.** [OBDLink EX](https://www.amazon.com/dp/B081VQVD3F). It plugs into the port under your dash, and that's how the radio talks to the car
3. **The antenna adapter.** [This one](https://www.amazon.com/dp/B07TT4F1TM), so the radio works with the car's antenna
4. **Optional: the GPS adapter.** [This one](https://www.amazon.com/dp/B07MCL8R3G), if you want to use the car's own GPS antenna. My radio came with a separate one too, so you may not need it

The first three were about $310 with the recommended radio, or $260 with the one I have, when I wrote this. The software is free.

**How do I install or update it?** You do it on the radio itself, not on your phone or a computer. **[Here are the steps, with a picture for every tap](https://github.com/kevsfastz/cts-v1-android-launcher/releases/tag/v3.0.3)**

**Which Android version does the radio need?** Android 8 or newer, and a USB port for the cable.

**Which cars?** The 2004 to 2007 CTS-V. I have a 2006, and other owners have it running on a 2004 and a 2005.

It's all free, so please don't feel obligated. But if you insist, you can [buy me a beer](https://ko-fi.com/kevsfastz) 🍺

## New version: 3.0

This is the biggest update so far. **Your radio can now do what a Tech 2 does** (that's the scan tool GM dealers use), and you get gauge pages you can build yourself.

![My gauges](docs/pictures/six-pages.jpg)

Tap one to see what it looks like and where it is on the radio:

- **[Tech 2](docs/FEATURES.md#tech-2).** Live data, codes, tests, brake bleed, key fobs and the car's settings
- **[My gauges](docs/FEATURES.md#my-gauges).** Six pages that are ready to use, or build your own
- **[Track](docs/FEATURES.md#track).** A big RPM and a shift light
- **[Tires](docs/FEATURES.md#tires).** Pressures, new sensors, and "I rotated my tires"
- **[Service log](docs/FEATURES.md#service-log).** Fills in the date and the miles by itself
- **[Weather](docs/FEATURES.md#map-and-weather).** Radar and storm alerts for where you are
- **[Car controls](docs/FEATURES.md#car-controls-and-engine-fans).** Windows, locks, trunk and the engine fans
- **[Traction buttons](docs/FEATURES.md#traction).** Competitive or everything off with one tap

**[See all of it, with pictures](docs/FEATURES.md)**

### Already have it on your radio?

The radio tells you about the new version by itself. Tap **Update**, that's it. All your settings stay.

**No message on your radio?** Then you have version 2.0.1 or older, and those can't update by themselves. Install the new one by hand once, the steps are below. **Don't uninstall the old one,** that way you keep your settings.

### Install it by hand

Only if your radio doesn't tell you about the new version:

1. On the radio, open **Chrome**, come to this page and tap this: **[download version 3.0.3](https://github.com/kevsfastz/cts-v1-android-launcher/releases/download/v3.0.3/cts-v1-launcher-3.0.3.apk)**. If Chrome asks whether to keep the file, keep it.
2. Go back to the home screen. Tap the **four little squares** at the bottom, then **File Manager**.
3. Tap **Internal shared storage**, then **Download**, then **cts-v1-launcher-3.0.3.apk**.
4. Tap **INSTALL**, then **OPEN**. If the radio warns you about unknown apps first, tap **CONTINUE**.

**Don't uninstall the old one.** That way you keep your settings.

### Did you install it? Tell me how it went

**[Tap here, it takes a minute](https://ctsv1-reports.pages.dev/feedback)**. What car, which radio, did it work, did anything break, and what you'd like me to add. You don't need an
account, and only I can read it.

### New to this?

Keep reading. The steps start at [Read this first](#read-this-first), and they go from what to buy to how to install it.

---

## What this is

The goal of this project was to replace the factory head unit with a modern setup that still has that factory GM feel, like the
car came this way.

This is a full replacement, not just a screen that plays music. It plugs into the factory wiring and talks to the car the same
way the original radio did, so you keep what the car had and get a lot on top.

**These are only the highlights:**

- **Traction control status:** traction off, Competitive Driving and stability off show up on the screen
- **The factory Bose amp,** with bass, treble, balance and fade
- **Steering wheel buttons**
- **The car's warnings,** plus door and trunk alerts
- **Your own car on the screen,** in its color, with its year and engine
- **Fuel, range, trips, oil life** and outside temperature
- **A Tech 2 on your radio.** Live data, codes in plain words, tests, brake bleed, key fobs and the car's settings.
  [More about that below](#use-it-like-a-tech-2-and-hp-tuners)
- **Gauge pages you build yourself,** with fuel trims, timing, knock, airflow and hundreds more, and your wideband
- **A Track page** with a shift light
- **Tires, a service log and the weather** with storm alerts
- **Your phone's notifications on the radio, without Android Auto.** There's a helper app for your Android phone.
  [More about that below](#the-helper-app-your-phones-notifications-on-the-radio)
- **Internet while you drive.** The phone's hotspot comes on by itself when you start the car. [How I set that up](#internet-in-the-car)
- **Live gauges, your own apps,** CarPlay and Android Auto

**There's a lot more than this.** The full list is here: **[everything it can do](docs/FEATURES.md)**

**No soldering and no circuit boards.** You buy a radio and one cable, plug them in and install an app. I wanted to share this with
the community, so everything is here for you to do it yourself.

![Home screen](docs/pictures/home.jpg)

| | |
|---|---|
| ![Vehicle page](docs/pictures/vehicle.jpg) | ![Performance page](docs/pictures/performance.jpg) |
| Fuel, range, trips, oil life, battery | Live gauges |
| ![Trunk open](docs/pictures/trunk.jpg) | ![Warning](docs/pictures/warning.jpg) |
| Doors and trunk, with a picture of the car | The car's own warnings |
| ![Traction modes](docs/pictures/traction.jpg) | ![Phone message](docs/pictures/message.jpg) |
| A show for the traction modes | Phone messages you can answer |

**Your car in your color.** Pick it on the radio, black is built in and the others download when you tap them.

![Car colors](docs/pictures/colors.jpg)

## Read this first

- **I don't sell kits and I can't build one for you.** Everything you need is on this page.
- I tested it on **one car** (2006 CTS-V, LS2, 6-speed, Bose) and **one radio** (the one below). Other cars and radios may work
  partly or not at all. [What's confirmed so far](#confirmed-radios-and-cars)
- **Do this at your own risk.** Nothing in here should cause any permanent damage to your car. But it's your car, and I can't be
  responsible for it.

## Do I need a new radio or the cable?

- **Already have an Android radio in your CTS?** Try it, you may only need the cable. I've only tested it on the one below, so [tell me if yours works](https://ctsv1-reports.pages.dev/feedback)
- **No cable yet?** You still get the home screen, music, map and weather. Everything about the car needs the cable

## What to buy

The first three were about $310 with the recommended radio, or $260 with the one I have, when I wrote this.

| What | Link |
|---|---|
| ⭐ **1. The radio, recommended.** Toeeklsa 10.1 inch, 8 cores, 4 GB of memory. Pick the size **2003-2007 10.1 Inch** | <https://www.amazon.com/dp/B0DHRNF222> |
| **Or the one I have.** EWLSAC 10 inch for the 2003 to 2007 CTS. Cheaper, but slower | <https://www.amazon.com/dp/B0F6N6BL6R> |
| **2. The cable.** OBDLink EX. This is how the radio talks to the car <ul><li><em>Or an alternative DIY more permanent option:</em> build your own box. It sits behind the radio and leaves the OBD port free, but you have to solder it. Matt Banks has a <a href="https://github.com/banks4004/Cadillac-CTS-DIC">great write-up</a></li></ul> | <https://www.amazon.com/dp/B081VQVD3F> |
| **3. The antenna adapter,** so the radio works with the car's antenna | <https://www.amazon.com/dp/B07TT4F1TM> |
| *Optional:* a GPS adapter, to use the car's own GPS antenna instead of the one that comes with the radio | <https://www.amazon.com/dp/B07MCL8R3G> |

**Which radio should you buy?** If you can spend about $50 more, get the recommended one. Mine works fine and I have no issues with it, but
it's a cheap unit without much power, so it can get a little laggy with heavy apps like SiriusXM. The recommended one has a faster
processor and more memory.

**Just know this before you order:** mine is the one I built and tested everything on. I haven't tried the launcher on the recommended one
myself yet. The car's data comes through the cable, so that should work the same. The steering wheel buttons and the backup camera are up
to the radio, and I can't promise those. If you have it, [tell me how it works](https://ctsv1-reports.pages.dev/feedback).

Two things that may confuse you: both radios' listings say Android 14. Mine is really Android 8.1, and another owner's faster one is
Android 10. And the cable's listing only talks about Ford. All of that is fine. The cable works on this Cadillac too.

## Step 1: Put the radio in

**These steps are from my radio, the EWLSAC.** The recommended one comes with its own harness, so the blocks and wire colors can be
different. With that one, go by the wiring diagram that comes with it, and check each wire with a test light first.

**The kit comes with more harnesses and wires than you need.** That's normal, so don't worry about what's left over. Go by how they
look:

| Harness | What to do with it |
|---|---|
| The one with the **black** block | **This is the one for your car.** The car's plugs go into it, and it goes into the radio |
| The one with the **blue** block | Not for this car. Leave it in the box |
| The one with the **microphone** plug | **Plug this one in too.** It also has the plug for the small fan that comes in the box |

1. Take the factory radio out. It's held by four bolts, behind the air vents and the climate controls.
2. Plug the car's plugs into the harness with the black block, and the harness into the radio.
3. Find the small box called **Protocol**. Mine came plugged into the blue harness. **Unplug it there and plug it into the black
   one.** Then plug its small white 2-wire plug into the radio. The steering wheel buttons need it.
4. Plug the car's antenna into the antenna adapter, and the adapter into the radio.
5. Plug in the GPS antenna: the one from the kit, or the car's own with the GPS adapter.
6. Plug in the microphone and run it to where you want it. You need it for calls and for answering messages by voice.
7. Plug the **small fan** into its plug on the microphone harness. It keeps the radio cool, and you don't have to cut or splice
   anything for it. If it doesn't spin, open the **CPU Fan** app on the radio's own home screen and switch it on.
8. **Pull both of the radio's USB leads to where you can reach them** before you close the dash. They hang out of the back of the
   radio.
   - **One is for the OBD cable.** That's how the radio talks to the car.
   - **The other one is free.** You can use it for CarPlay or Android Auto with a wire, or to plug in something else.
9. Turn the key on and check that you have a picture and sound before you put the dash back together.

**Wires I left unconnected:** the ones marked **AMP**, **AUTO ANT** and **KEY1**. The factory amplifier, the FM radio and the steering
wheel buttons work without them.

### Hook up the backup camera

The camera and its cables come in the box with the radio. I ran everything along the **driver's side**, from the trunk to the dash.

**First decide when you want to see the picture:**

| | Only in reverse | Any time |
|---|---|---|
| **What you see** | The picture comes up when you shift into reverse | The same, plus the **Camera** button on the screen shows it any time. It closes when you drive faster than 10 mph |
| **Where the camera gets its power** | From the reverse light, so it's off the rest of the time | From its own wire that has power whenever the key is on |
| **What you need** | Only what's in the box | One extra wire from the dash to the trunk |

**The video cable has a thin red wire built into it.** That wire carries the reverse signal, so you don't have to run a separate one.
It sticks out at both ends of the cable.

**Both ways start the same:**

1. Plug the video cable into the camera, run it to the dash, and plug it into the radio's camera input.
2. **In the trunk:** tap the **video cable's red wire** into the **light green** wire at the left reverse light in the trunk lid.
3. **At the dash:** connect the other end of the **video cable's red wire** to the **brown** wire in the radio's big plug. This tells the
   radio you're in reverse.
4. Connect the **camera's black** wire to bare metal in the trunk.

**Then the camera's own red wire, its power. This is the only difference:**

- **Only in reverse:** connect it to the same **light green** wire at the reverse light. You're done.
- **Any time:** run one extra wire from it to the **red** wire in the radio's big plug. That one has 12 volts whenever the key is on.
  **Don't connect it to the reverse light as well,** or you'd be sending power into your reverse lights.

**Never cut the car's factory wiring.** The light green wire is the only factory wire you touch, and you only tap it. Everything else
goes on the new radio's harness, so you can unplug it if you ever put the old radio back.

Wire colors can be different in your kit, so check each one with a test light before you connect it.

## Step 2: Plug in the cable

1. One end goes into the car's **OBD port** under the dash.
2. The other end goes into the radio's **USB lead**.

That's all. Everything about the car comes through this one cable.

## Step 3: Install the launcher

Do this with the key on and the car parked. If you want to take your time, put a charger on the battery.

The radio needs Wi-Fi for this. Your phone's hotspot is fine. If it asks for a language, pick yours.

1. On the radio, open **Chrome** and go to this page: **github.com/kevsfastz/cts-v1-android-launcher**
2. Tap here to download it: **[cts-v1-launcher-3.0.3.apk](https://github.com/kevsfastz/cts-v1-android-launcher/releases/download/v3.0.3/cts-v1-launcher-3.0.3.apk)**. If Chrome asks whether to keep the file, keep it.
3. Go back to the home screen and open **File Manager**.
4. Tap **Internal shared storage**, then **Download**, then **cts-v1-launcher-3.0.3.apk**.
5. If the radio warns you about unknown apps, tap **CONTINUE**. If it says that isn't allowed, tap **SETTINGS**, switch on
   **Allow from this source** and go back.
6. Tap **INSTALL**.
7. If **Google Play Protect** stops you, tap **More details**, then **Install without scanning**. It does that because it has never
   seen this app.
8. Tap **OPEN**.

## Step 4: Tap Set up

The first time it opens, the launcher sets up the radio for you:

1. Pick your car's **year** and **color**, then tap **Next**. Every color but black is a download, so the radio needs internet for it.

![Which car do you have?](docs/pictures/setup-car.jpg)

2. Tap your **time zone**.
3. Tap **Set up** and wait for the check marks.
4. Tap **Restart the radio**. If it says **Done** instead, tap that. Orange lines tell you what to do by hand.

![Set up your radio](docs/pictures/setup.jpg)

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
[Help](docs/HELP.md).

You can open this screen again any time: **Settings**, **System**, **Set up this radio**.

### When there's a new version

**The radio tells you.** You see what's new and pick **Update**, **Later** or **Skip this version**. Nothing installs without you. To check
yourself: **Settings**, **System**, then **Check** next to **Launcher**. It says **Update** when there is one.

**Still on 2.0.1 or older?** That one can't update by itself yet. Do it by hand this one time:
[here's how](#already-have-it-on-your-radio).

What changed in each version is in the [list of changes](CHANGELOG.md).

**You're done.** Everything after this is extra. If you have a minute, **[tell me how it went](https://ctsv1-reports.pages.dev/feedback)**.

## How I use mine: no Android Auto, no CarPlay

Both work fine on this radio as it comes. If you like them, use them and skip this part.

**I personally don't enjoy using either one, because you can't customize anything.** That's why I built it this way: the radio has its own
internet, runs its own apps, and a helper app on my phone sends my notifications to it. The phone stays in my pocket.

### Internet in the car

The radio gets its internet from my phone's hotspot, so maps, music and everything else on it work while I drive. I never touch the
phone for it. I made a **routine** on my Samsung: when the phone connects to the radio's Bluetooth, it turns the hotspot on, and the
radio joins by itself.

**Do this once:**

1. On the radio open the **Bluetooth** app and leave it open. The phone only finds the radio while that screen is up.
2. On the phone pair with **CarBT**. That's the radio. If it asks for a PIN, it's **0000**.
3. Turn on the phone's hotspot. On the radio open the Wi-Fi settings and connect to it. The radio remembers it from now on.
4. On the radio open the launcher's **Settings**, **System** and switch **Phone link (ZLink)** off. That's the radio's app for CarPlay and
   Android Auto. If it stays on, it can start Android Auto by itself and push the radio off your hotspot. You can switch it back on any
   time.

**Then make the routine on the phone:**

1. Open **Settings**, **Modes and Routines**, **Routines**, and add a new one.
2. **If:** Bluetooth device, and pick the radio.
3. **Then:** Mobile Hotspot, On.
4. Save it.

**That's it.** You start the car, Bluetooth connects, the hotspot comes on, and the radio is online. When you leave, the hotspot goes off
again. It uses your phone's data, so keep an eye on your plan. Other Android phones may have something similar. If yours doesn't,
switch the hotspot on by hand.

**On an iPhone:** the **Shortcuts** app that's already on it can do the same.

> **Not verified yet.** I'm on Android, so I couldn't test this. The steps come from iPhone owners who use it in other cars, so it should
> work here too. If you try it, let me know.

1. In the iPhone's **Settings**, **Personal Hotspot**, switch on **Allow Others to Join**. Then do the four steps under "Do this once" above.
2. Open **Shortcuts** and tap **+**. Search for **hotspot**, tap **Set Personal Hotspot**, and check that it says **Turn Personal Hotspot On**.
   Save it.
3. Go to the **Automation** tab and tap **+**. Search for **Bluetooth** and tap it.
4. Under **Device** choose the radio, **CarBT**. Leave it on **Is Connected** and tap **Run Immediately**.
5. On the next screen pick the shortcut you just made. That's it.

If the radio doesn't see the hotspot, switch on **Maximize Compatibility** on the Personal Hotspot page. If you use CarPlay instead, skip all of
this and leave **Phone link (ZLink)** on.

### The helper app: your phone's notifications on the radio

It's a small app for your Android phone. It sends your notifications to the radio, so you don't need Android Auto for that:

- Texts, WhatsApp, Teams, missed calls: they pop up on the radio's screen, over the map or the music
- You tap a quick answer, or say one, or call back
- Your car on the phone: what is open, fuel, range, battery, oil life, and where you parked
- Send a place from Google Maps on the phone to the radio's map

| ![Phone message](docs/pictures/message.jpg) | ![Answering](docs/pictures/reply.jpg) |
|---|---|

You install two apps: the launcher on the radio, and **CTS-V** on your phone. The phone needs Android 14 or newer. On an iPhone,
use CarPlay.

**The easy way:** on the radio tap **Settings**, **System**, then **Get the app** in the **Phone** row, and scan the code with your phone. All the steps: **[docs/PHONE.md](docs/PHONE.md)**

## Use it like a Tech 2 and HP Tuners

A Tech 2 is the scan tool GM dealers use. This is what the launcher does with nothing but the cable:

| What | Does it work? |
|---|---|
| **Trouble codes:** read them, clear them, and see in plain words what they mean | **Yes** |
| **Live data:** over 700 readings, from fuel trims and knock to the seats | **Yes** |
| **Tests:** turn single parts on, like a fan, a light or the fuel pump | **Yes** |
| **Step by step:** brake bleed with the ABS pump, key fobs, crank relearn, brake pedal position, tire sensors, ABS and traction control tests | **Yes** |
| **The car's settings,** like the door locks and the lights | **Yes.** Your old setting is saved first |
| **Change the tune** | No. You still need HP Tuners for that |
| **Airbags, theft system setup, a new VIN,** or loading software into a new module | No |

Things that can do harm tell you so and need a second tap. I only have a 2006, and most of the tests and jobs haven't been done in a car with the launcher yet. The page tells you when that's the case, so [tell me how it goes on yours](https://ctsv1-reports.pages.dev/feedback).

## Roadmap

What I'd like to build next, in no special order:

- **Steering wheel buttons on other radios**
- **Other OBDLink USB cables.** The EX is the only one I've tried so far
- **A page for any phone.** Scan a code on the radio and see your car, no app needed

**Got an idea?** [Send it to me here](https://ctsv1-reports.pages.dev/feedback), or put it in the comments of my Facebook post.

## Confirmed radios and cars

| Radio | Car | Cable |
|---|---|---|
| EWLSAC 10 inch for the 2003 to 2007 CTS ([this one](https://www.amazon.com/dp/B0F6N6BL6R)) | 2006 CTS-V, LS2, 6-speed, Bose | OBDLink EX |
| The eBay version of the same radio | Another owner's 2004 CTS-V, LS6 | OBDLink EX. Works with 3.0, oil life too |
| The eBay version of the same radio | Another owner's 2005 CTS-V, LS6 | OBDLink EX. Works with 3.0, Tech 2 too |

The first one is mine. If it works on yours with another radio or another year, let me know and I'll add it.

## Make it your own

Most of this was built with **Claude** and reviewed with **Codex** (both AI). If you want to change something or add your own page, I'd suggest doing it the same way:
give it the link to this page and tell it what you want. The code is all here, and so is what I know about the car's messages.

How the launcher asks the car for all of this is in [docs/DEVELOPERS.md](docs/DEVELOPERS.md).

## Help

- Everything it can do: **[docs/FEATURES.md](docs/FEATURES.md)**
- Something doesn't work, you want to send me a report, or go back to the radio's own screen: **[docs/HELP.md](docs/HELP.md)**
- The questions I get the most: **[docs/FAQ.md](docs/FAQ.md)**
- How it works, and how to build it yourself: **[docs/DEVELOPERS.md](docs/DEVELOPERS.md)**

## Credits

The names of the codes come from GM's service manual for this car. A few general engine codes that are not in it come from
[dtc-database](https://github.com/Wal33D/dtc-database) by Wal33D ([MIT license](assets/codes-general-LICENSE.txt)).
