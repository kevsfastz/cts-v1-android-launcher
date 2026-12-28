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

**How do I install or update it?** You do it on the radio itself, not on your phone or a computer. **[Here are the steps, with a picture for every tap](https://github.com/kevsfastz/cts-v1-android-launcher/releases/tag/v3.0.1)**

**Which Android version does the radio need?** Android 8 or newer, and a USB port for the cable.

**Which cars?** The 2004 to 2007 CTS-V. I have a 2006, and other owners have it running on a 2004 and a 2005.

It's all free, so please don't feel obligated. But if you insist, you can [buy me a beer](https://ko-fi.com/kevsfastz) 🍺

## Try the new 3.0 beta

It's the biggest update so far. **Your radio can now do what a Tech 2 does** (that's the scan tool GM dealers use), and you get gauge pages you can build yourself, a Track page with a shift light, a light show and a lot more.

![Gauge pages](https://raw.githubusercontent.com/kevsfastz/cts-v1-android-launcher/beta/docs/pictures/six-pages.jpg)

### [Tap here to see everything in it, and how to get it step by step](https://github.com/kevsfastz/cts-v1-android-launcher/releases/tag/v3.0.1)

**What's a beta?** It's the new version before it's finished. It works, but you may find something that doesn't, and then I'd like to know. If you already have my launcher, your radio asks you if you want it. **Don't want to test? Tap Skip this version.** Your radio tells you when the finished one is out. Everything below this line is about the finished version, 2.1.0.

---

## The finished version: 2.1.0

| What's new | | Where it is on the radio |
|---|---|---|
| **Car colors** | The car on the screen can match yours. 8 colors to pick from | Settings → Vehicle |
| **Year and engine** | Pick your year, or type in your own engine | Settings → Vehicle |
| **Easy updates** | The radio tells you when there's a new version. Tap **Update** and it does the rest | It comes up by itself |
| **Locks, lights and seats** | The factory radio's menu for them is back | Settings → Vehicle → Locks, lights and seats |
| **Report button** | Something doesn't work? It sends me what I need to help you | Settings → System → More |

**[Everything that's new in this version](https://github.com/kevsfastz/cts-v1-android-launcher/releases/latest)**

### Already have it on your radio?

You only have to do this by hand one more time. After that the radio tells you about new versions, and you just tap **Update**.

1. On the radio, open **Chrome**, come to this page and tap this: **[download version 2.1.0](https://github.com/kevsfastz/cts-v1-android-launcher/releases/download/v2.1.0/cts-v1-launcher-2.1.0.apk)**. If Chrome asks whether to keep the file, keep it.
2. Go back to the home screen. Tap the **four little squares** at the bottom, then **File Manager**.
3. Tap **Internal shared storage**, then **Download**, then **cts-v1-launcher-2.1.0.apk**.
4. Tap **INSTALL**, then **OPEN**. If the radio warns you about unknown apps first, tap **CONTINUE**.
5. Pick your color: **Settings**, then **Vehicle**.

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
- **Trouble codes, like a Tech 2.** Read and clear the codes of the whole car: engine, ABS, airbag, doors, climate and more. If you
  don't have a Tech 2, you can use this for your codes instead
- **Engine data, like HP Tuners.** The same cable can read fuel trims, timing and airflow from the engine computer. A page
  for it in the launcher is on the roadmap. [More about that below](#use-it-like-a-tech-2-and-hp-tuners)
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
| **What you see** | The picture comes up when you shift into reverse | The same, plus the **Camera** button on the screen works while you drive forward |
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
2. Tap here to download it: **[cts-v1-launcher-2.1.0.apk](https://github.com/kevsfastz/cts-v1-android-launcher/releases/download/v2.1.0/cts-v1-launcher-2.1.0.apk)**. If Chrome asks whether to keep the file, keep it.
3. Go back to the home screen and open **File Manager**.
4. Tap **Internal shared storage**, then **Download**, then **cts-v1-launcher-2.1.0.apk**.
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

| ![Phone message](docs/pictures/message.jpg) | ![Answering](docs/pictures/reply.jpg) |
|---|---|

You install two apps: the launcher on the radio, and **CTS-V Notify** on your phone. The phone needs Android 14 or newer. On an iPhone,
use CarPlay.

**How to set it up: [docs/PHONE.md](docs/PHONE.md)**

## Use it like a Tech 2 and HP Tuners

The OBDLink EX can do a lot more than fill the gauges.

| What | Does it work? |
|---|---|
| **Read and clear trouble codes** in 18 of the car's computers: engine, ABS, airbag, cluster, climate, doors, seats, amplifier and more | **Yes, it's in the launcher.** Settings, System, Trouble codes |
| **Live engine data:** fuel trims, timing, airflow, rpm, coolant | **The cable reads it.** I tested it on my car. A page for it in the launcher is on the roadmap |
| **Knock retard** and other GM-only numbers | Should be possible, not tested yet. Also on the roadmap |
| **Change the tune** | No. You still need HP Tuners for that |
| **Program modules,** and the other special jobs of a real Tech 2 | No |

## Roadmap

What I'd like to build next, in no special order:

- **Live engine data.** Everything a scan tool can read, through the same cable. You pick what you want to see
- **Steering wheel buttons on other radios**
- **Other OBDLink USB cables.** The EX is the only one I've tried so far
- **Maybe a shift light,** if the car's data turns out to be fast enough for it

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

Want the engine data before I get to it? What I know so far is in
[docs/DEVELOPERS.md](docs/DEVELOPERS.md#on-the-roadmap-engine-data).

## Help

- Everything it can do: **[docs/FEATURES.md](docs/FEATURES.md)**
- Something doesn't work, you want to send me a report, or go back to the radio's own screen: **[docs/HELP.md](docs/HELP.md)**
- The questions I get the most: **[docs/FAQ.md](docs/FAQ.md)**
- How it works, and how to build it yourself: **[docs/DEVELOPERS.md](docs/DEVELOPERS.md)**
