# Everything it can do

**👉 [See it in action](https://kevsfastz.github.io/cts-v1-android-launcher/)** or [get started](../README.md#quick-start)

Every feature, with a picture and where to find it on the radio. Tap a part to jump there:

- **[Home screen](#home-screen)**
- **[Vehicle](#vehicle):** trips, tires, service log, windows, locks and trunk, engine fans, traction, light show
- **[My gauges](#my-gauges):** six pages ready to use, or build your own
- **[Track](#track):** a big RPM and a shift light
- **[Tech 2](#tech-2):** live data, codes, tests, brake bleed, key fobs and the car's settings
- **[Warnings](#warnings):** the car's messages, low fluids and what every code means
- **[Map and weather](#map-and-weather):** Google Maps or Waze, radar and storm alerts
- **[Radio and sound](#radio-and-sound):** the factory Bose amp and your music apps
- **[Camera and screen](#camera-and-screen):** colors, backgrounds, night brightness and the start-up show
- **[Your phone](#your-phone):** messages on the radio, and your car on your phone
- **[Settings, updates and help](#settings-updates-and-help)**
- **[If you like to tinker](#if-you-like-to-tinker)**

## What this is

The goal of this project was to replace the factory head unit with a modern setup that still has that factory GM feel, like the
car came this way.

This is a full replacement, not just a screen that plays music. It plugs into the factory wiring and talks to the car the same
way the original radio did, so you keep what the car had and get a lot on top.

**No soldering and no circuit boards.** You buy a radio and one cable, plug them in and install an app. I wanted to share this with
the community, so everything is here for you to do it yourself.

---

## Home screen

![Home screen](pictures/home.jpg)

Everything about the car is on top, everything else is under it. The bar at the bottom stays on every page: home, all your apps, music, map, phone, and the moon that turns the screen off. On the right you have the bell for warnings and messages, the outside temperature and the clock, which sets itself.

---

<a name="the-car"></a>

## Vehicle

Fuel, range, two trips, gas mileage, oil life, oil pressure, battery and the outside temperature, next to your own car. You can turn the car with your finger.

![Vehicle page](pictures/vehicle.jpg)

**Where:** Vehicle on the home screen. The buttons on top take you to your tires, the service log and the rest of this part.

**Trips:** hold **Trip A**, **Trip B** or **Fuel used** with your finger, and it starts over at zero.

### Tires

All four pressures around your own car, in its color. If one is low, that corner turns yellow and it tells you which one.

![The left rear tire is low](pictures/tires-low.jpg)

**Where:** Vehicle → Tires

<table>
<tr>
<td width="50%" valign="top">

**All four are fine**

![All four tires are fine](pictures/tires-ok.jpg)

What it looks like on a good day.

</td>
<td width="50%" valign="top">

**Tire setup**

![Tire setup](pictures/tires-setup.jpg)

For a rotation, new sensors, or wheels without sensors. Your old sensor numbers are saved first, and you can put them back.

**Where:** Vehicle → Tires → Setup

</td>
</tr>
<tr>
<td width="50%" valign="top">

**You rotated your tires?**

![I rotated my tires](pictures/tires-rotated.jpg)

Pick which way they went, and the car knows which tire is where again.

**Where:** Vehicle → Tires → Setup → I rotated my tires

</td>
<td width="50%" valign="top">

**New sensors?**

![Teach new sensors](pictures/tires-teach.jpg)

It walks you through it, one wheel at a time.

**Where:** Vehicle → Tires → Setup → Teach new sensors

</td>
</tr>
</table>

Nobody has tried the setup part on a car yet, so tell me how it went.

### Service log

What you did, when, at how many miles, and how much is left until it's due again. Tap what you did, and the date and the miles fill in by themselves. The oil life comes right from the car, with the reset next to it.

![Service log](pictures/service.jpg)

**Where:** Vehicle → Service

<table>
<tr>
<td width="50%" valign="top">

**Your own items**

![Add your own item](pictures/service-add.jpg)

Add anything you want to keep track of. It's due by miles, by months, both or never.

**Where:** Vehicle → Service → Add

</td>
<td width="50%" valign="top">

**History**

![Service history](pictures/service-history.jpg)

Everything you did, with room for a note, the part number and what it cost. **Save a copy** puts the list in the radio's Download folder.

**Where:** Vehicle → Service → History

</td>
</tr>
</table>

### Car controls and engine fans

<table>
<tr>
<td width="50%" valign="top">

**Windows, locks and trunk**

![Car controls](pictures/carcontrols.jpg)

All windows down or up with one tap, lock, unlock, or open the trunk. Only while you're parked.

</td>
<td width="50%" valign="top">

**Engine fans**

![Engine fans](pictures/fans.jpg)

Run the engine fans on low or high for 1 to 30 minutes, 4 at most on a 2004 or 2005. They stop by themselves.

</td>
</tr>
</table>

**Where:** Vehicle → Car controls

All of it works on my 2006, I tried it in the car. Watch your fingers when the windows go up.

### Traction

<table>
<tr>
<td width="50%" valign="top">

**Pick a mode**

![Traction page](pictures/traction-page.jpg)

Traction off, Competitive or everything off with one tap. You can also pick how the car starts every time. If you drive off before it's done, it leaves the car alone.

</td>
<td width="50%" valign="top">

**See it on the screen**

![Competitive driving](pictures/comp.gif)

Each mode has its own picture, also when you use the button on the steering wheel. A small tag stays on the screen until everything is back on.

</td>
</tr>
</table>

**Where:** Vehicle → Traction. All four modes work on my 2006, and **When the car starts** too.

### Light show

Play any song and tap **Start**. The high beams, fog lights, turn signals, parking and tail lights follow the music. It only works while you're parked, and it stops when the car moves.

![Light show](pictures/lightshow.gif)

**Where:** Vehicle → Light show. You can also start and stop it from [your phone](#the-car-on-your-phone), so you can film it. It works on my 2006.

### Doors and trunk

Leave something open and a picture of the car shows you what it is.

![Trunk open](pictures/trunk.jpg)

**Where:** it comes up by itself

### Locks, lights and seats

<table>
<tr>
<td width="50%" valign="top">

**The factory radio's menu**

![Locks, lights and seats](pictures/locks-lights.jpg)

Delayed locking, which doors unlock at key off, lights and horn when you lock, how long the headlights stay on, seat memory, and the mirror that tilts in reverse. You only see the ones your car has.

**Where:** Settings → Vehicle → Locks, lights and seats

</td>
<td width="50%" valign="top">

**Daytime running lights**

![Settings, Vehicle](pictures/settings.jpg)

As in the United States, as in Canada, or off.

**Where:** Settings → Vehicle → Daytime lights

</td>
</tr>
</table>

---

## My gauges

Six pages are ready to use. Swipe to go from one to the next.

![Six gauge pages](pictures/six-pages.jpg)

**Where:** Performance → My gauges

<table>
<tr>
<td width="50%" valign="top">

**Main**

![Main](pictures/page-main.jpg)

Oil pressure in the middle, with coolant, intake air, battery, side g and fuel around it.

</td>
<td width="50%" valign="top">

**Daily**

![Daily](pictures/page-daily.jpg)

Coolant, oil pressure, battery, fuel and the outside temperature.

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Sport**

![Sport](pictures/page-sport.jpg)

RPM with a needle, oil pressure, oil temperature and side g.

</td>
<td width="50%" valign="top">

**Track**

![Track](pictures/page-track.jpg)

A big RPM and your shift light. [More about it](#track)

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Warm-up**

![Warm-up](pictures/page-warmup.jpg)

Tells you when the oil, the coolant and the transmission are warm. You can set how warm that is.

</td>
<td width="50%" valign="top">

**Tuning**

![Tuning](pictures/page-tuning.jpg)

Oxygen sensors, fuel trims, knock, timing and airflow, and your wideband if you have one.

</td>
</tr>
</table>

The engine in a 2004 or 2005 doesn't know its oil temperature, so you won't see that one there.

### Tap a gauge

Tap one to see it big, with the lowest and the highest since you started the engine, and a graph of the last 1, 5 or 15 minutes.

![One gauge big](pictures/gauge-big.jpg)

**Where:** tap any gauge on My gauges

### Change a gauge or build your own page

Tap **Edit**, then tap a gauge. Pick how it looks and what it shows.

<table>
<tr>
<td width="50%" valign="top">

**Eight gauge styles**

![Pick a style](pictures/gauge-styles.jpg)

Round, needle, number, bar, center bar, graph, light or rev bar. Under **Shows** you pick from everything the car knows.

**Where:** My gauges → Edit, then tap a gauge

</td>
<td width="50%" valign="top">

**Yellow and red**

![Yellow and red](pictures/gauge-limits.jpg)

They come from GM's own numbers. You can type in your own, or switch them off.

**Where:** My gauges → Edit, tap a gauge, then More

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Six looks**

![Six backgrounds](pictures/gauge-looks.jpg)

Each page can have any of the six backgrounds.

**Where:** My gauges → Edit → More

</td>
<td width="50%" valign="top">

**How many gauges**

![1, 2, 4, 6 or 8 gauges](pictures/gauge-sizes.jpg)

Your own page can have 1, 2, 4, 6 or 8 of them.

**Where:** My gauges → Edit → More, on a page you made

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Your pages**

![Your pages](pictures/gauge-pages.jpg)

Start with an empty page or with a copy of one of the six. You can name, move and delete them, and **Back to normal** undoes everything.

**Where:** My gauges → Edit → Pages

</td>
<td width="50%" valign="top">

**What yours could look like**

![Your own page](pictures/gauge-own.jpg)

This one is called Road trip and has eight gauges in different styles.

</td>
</tr>
</table>

### Wideband

Pick yours from 17, or type in your own. It shows up on the Tuning page then. The car has no air / fuel gauge of its own, so your wideband has to be wired into it. [How that works](HELP.md#my-wideband-doesnt-show-up)

![Wideband setup](pictures/wideband.jpg)

**Where:** My gauges → Tuning → I have a wideband

### Performance page

The quick one: oil pressure, coolant, intake air, battery and side g. GM's minimum oil pressure is marked on the gauge, and the chime rings if yours drops under it. The factory gauge only warns you much lower.

![Performance page](pictures/performance.jpg)

**Where:** Performance on the home screen

---

## Track

A big RPM, and a shift light that grows while you get closer to your shift point. There are three styles, all below.

![Shift light](pictures/shift.gif)

**Where:** Track on the home screen

<table>
<tr>
<td width="50%" valign="top">

**Edges**

![Shift light, edges](pictures/shift-edges.jpg)

Both sides of the screen light up.

</td>
<td width="50%" valign="top">

**Bar**

![Shift light, bar](pictures/shift-bar.jpg)

The light closes in from both sides on top.

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Ring**

![Shift light, ring](pictures/shift-ring.jpg)

A round RPM gauge with the light around it.

</td>
<td width="50%" valign="top">

**Set it up**

![Shift light setup](pictures/track-setup.jpg)

Set the RPM, pick a style and one of seven colors, then tap **Try it**. The light waits until the engine is warm, and you can switch that off under **More**.

**Where:** Track → Edit

</td>
</tr>
<tr>
<td width="50%" valign="top">

**When something is wrong**

![Oil pressure low on the Track page](pictures/track-red.jpg)

If the oil pressure drops or something gets too hot, it takes over the whole screen. If you'd rather have a small card, pick that under **More**.

</td>
<td width="50%" valign="top">

**After the run**

![Your last run](pictures/track-summary.jpg)

The highest and lowest of everything. **New run** starts over.

</td>
</tr>
</table>

---

## Tech 2

A Tech 2 is the scan tool GM dealers use. This does the things people buy or borrow one for, right on your radio. Pick a part of the car, and you see its live data, codes, tests and setup.

![Tech 2](pictures/tech2.jpg)

**Where:** Tech 2 on the home screen

A 2006 has over 700 readings, 163 tests and 36 settings in there. A 2004 has 632 readings and 141 tests. 703 codes are explained in plain words.

<table>
<tr>
<td width="50%" valign="top">

**Search**

![Search](pictures/tech2-search.jpg)

Type a word like "fan" and it finds every reading, code, test and setting with it.

**Where:** the line on top of the Tech 2 page

</td>
<td width="50%" valign="top">

**Live data**

![Live data](pictures/tech2-live.jpg)

Watch any reading while the car runs. Mark up to four, tap **Watch**, and you see them big with a graph. **Record** writes them down.

**Where:** Tech 2 → Engine → Live data

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Trouble codes**

![Engine codes](pictures/tech2-codes.jpg)

Every code in plain words, and if it's happening now or old. You can clear them.

**Where:** Tech 2 → Engine → Codes

</td>
<td width="50%" valign="top">

**One code**

![One code explained](pictures/tech2-code.jpg)

Tap a code to read what it means and what to look at.

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Tests**

![List of tests](pictures/tech2-tests.jpg)

Turn a single part on to see if it works, like the engine fans, the fuel pump or the A/C.

**Where:** Tech 2 → Engine → Tests

</td>
<td width="50%" valign="top">

**A test running**

![A test running](pictures/tech2-test.jpg)

You see what the car reports while it runs. It stops by itself, or when you leave the page. If something is still on after that, it says so and gives you a button to switch it off.

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Lights and horn**

![Tests for the lights](pictures/tech2-lights.jpg)

The horn and the lights, one at a time.

**Where:** Tech 2 → Dash → Tests

</td>
<td width="50%" valign="top">

**Brakes and ABS**

![Brake live data](pictures/tech2-abs.jpg)

How fast each wheel turns, the pressures and the sensors. Under **Tests** you find the ABS pump and each of its valves.

**Where:** Tech 2 → Brakes

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Seats**

![Seat live data](pictures/tech2-seats.jpg)

Every switch and the motor. Under **Tests** you can move the driver seat and try the memory.

**Where:** Tech 2 → Seats

</td>
<td width="50%" valign="top">

**The car's settings**

![Setup](pictures/tech2-setup.jpg)

Change what the factory set, like the fog lights, the automatic headlights or what the key fob does. Your old setting is saved first.

**Where:** Tech 2 → Dash → Setup

</td>
</tr>
</table>

The other parts work the same way: each door with its window, lock and mirror, the climate, the amplifier and its speakers, the trunk and the gauge cluster.

### Step by step

The bigger jobs. It tells you what to get ready and what to do, one step at a time.

<table>
<tr>
<td width="50%" valign="top">

**All the jobs in a list**

![Step by step](pictures/tech2-steps.jpg)

**Where:** Tech 2 → Step by step

</td>
<td width="50%" valign="top">

**Brake bleed**

![Brake bleed](pictures/tech2-bleed.jpg)

It bleeds the ABS unit too, one wheel after the other.

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Key fobs**

![Program key fobs](pictures/tech2-fobs.jpg)

Up to four. Bring every fob you have, the car forgets the ones you leave out.

</td>
<td width="50%" valign="top">

**Crank relearn**

![Crank relearn](pictures/tech2-crank.jpg)

After a new crank sensor, crank or engine computer.

</td>
</tr>
</table>

And these:

- **Brake pedal position:** after a new pedal sensor
- **Steering sensor check:** shows what the sensor says from one end to the other
- **Oil life reset:** back to 100% after an oil change
- **Teach new tire sensors** and **I rotated my tires,** the same as on the [Tires](#tires) page
- **Traction control test:** runs the ABS pump and the traction valves for 25 seconds
- **ABS self test:** the brake computer tries its pump and its valves
- **Hold the engine speed:** 700 to 1,900 rpm, for up to 30 seconds
- **Take out timing:** the spark comes 1 to 10 degrees later, for a minute at most. 2006 and 2007 only

**What I tried:** live data, codes and the car's settings read right on my 2006. Most of the tests and the step by step jobs haven't been done in a car with the launcher yet, and the page tells you when that's the case. If you do one, [tell me how it went](https://ctsv1-reports.pages.dev/feedback?from=github).

**What it can't do:** airbag tests, theft system setup, a new VIN, or loading software into a new module. It does read the airbag and theft system codes.

### Use it like a Tech 2 and HP Tuners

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

Things that can do harm tell you so and need a second tap. I only have a 2006, and most of the tests and jobs haven't been done in a car with the launcher yet. The page tells you when that's the case, so [tell me how it goes on yours](https://ctsv1-reports.pages.dev/feedback?from=github).

---

## Warnings

Only what's really wrong with the car: oil pressure, overheating, brakes, charging, the airbag and so on. They also come up over the map or your music app. An oil change, washer fluid or the gas cap doesn't count as a warning. Those are in their own group, **Non-critical**, and don't bother you.

![A warning](pictures/warning.jpg)

**Where:** they come up by themselves

<table>
<tr>
<td width="50%" valign="top">

**The serious ones**

![Oil pressure low, stop engine](pictures/stop.jpg)

They take over the screen, so you can't miss them.

</td>
<td width="50%" valign="top">

**All of them in one list**

![List of warnings](pictures/warnings-list.jpg)

What's on right now, and what went away again. Non-critical stays folded until you tap it.

**Where:** Warnings on the home screen

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Low fluids and more**

![Low coolant](pictures/low-coolant.jpg)

Low coolant, low brake fluid, a low battery and the ABS light come up too. If the Bose amp gets stuck and there's no sound, a card tells you how to fix it.

</td>
<td width="50%" valign="top">

**What does it mean?**

![What low coolant means](pictures/low-coolant-why.jpg)

Tap a warning in the list and it tells you what it means and what to do.

**Where:** Warnings, then tap one

</td>
</tr>
</table>

### Troubleshooting

Every trouble code in the car in plain words. **Engine** is always on top. Then what's happening now, old codes, and the ones that don't matter, like seats or satellite radio. Old and non-critical codes stay folded until you tap them. **Clear all** clears every computer in one go. A code that comes right back is really there. It also shows how far the battery dropped while starting.

![Troubleshooting](pictures/troubleshooting.jpg)

**Where:** Warnings → Troubleshooting

---

## Map and weather

![Weather with radar](pictures/weather.jpg)

Weather for where you are right now: the next hours, the rain and a moving radar. This is the real radar.

**Where:** tap the temperature next to the clock

<table>
<tr>
<td width="50%" valign="top">

**Big radar**

![Big radar](pictures/weather-radar.jpg)

Tap the radar and it fills the screen, with the roads under it. Plus and minus zoom in three steps, 430, 200 and 100 miles wide. Pause keeps the newest picture, and the time next to it says how old it is.

**Where:** Weather, then tap the map

</td>
<td width="50%" valign="top">

**Storm alerts**

![Storm alert](pictures/storm-alert.jpg)

Storm warnings come up by themselves and stay until you tap OK. You pick all of them, only the serious ones, or none.

**Where:** Settings → Options → Storm alerts

</td>
</tr>
</table>

The weather comes from the National Weather Service, so it only works in the United States, and the radio needs internet. The car's own "ice possible" warning works everywhere.

### Google Maps, Waze or CarPlay / Auto

Pick what the Map button opens.

![Map button opens](pictures/map-choice.jpg)

**Where:** Settings → Options → Map button

**CarPlay / Auto** is one button for both. It opens whatever phone is connected.

The **CarPlay, Phone and Radio** buttons work on any radio. If a button can't find your app, it asks which one to open. You pick it once.

**To change it:** Settings → Options → CarPlay / Auto, Phone button or Radio button → Change

### Music button

Pick the app the Music button opens. Any app on your radio works, like Apple Music.

![Music button](pictures/music-button.jpg)

**Where:** Settings → Options → Music button → Change

---

<a name="sound"></a><a name="the-radio"></a>

## Radio and sound

The factory Bose amp keeps its own bass, mid, treble, balance, fade and sound field.

![Sound page](pictures/sound.jpg)

**Where:** Sound on the home screen

- **Three presets,** each with its own bass, mid and treble
- **Automatic volume:** the amp's own, on or off
- **Separate volume** for the navigation voice, and normal or louder chimes
- **Audio in reverse:** music can play on while you back up
- **Keep the first word of prompts,** so the navigation voice isn't cut off at the start

### Your apps

<table>
<tr>
<td width="50%" valign="top">

**Any app you like**

![All apps](pictures/apps.jpg)

Install Spotify, SiriusXM or any other app from Google Play. The song that's playing is in the bottom bar, with pause and next.

**Where:** the four little squares in the bottom bar

</td>
<td width="50%" valign="top">

**Your own app order**

![Your own app order](pictures/apps-order.jpg)

Hold an app and drag it, or hide the ones you don't want to see.

**Where:** All Apps → My order

</td>
</tr>
</table>

- **FM radio:** the Radio button opens the radio's own FM app
- **Steering wheel buttons** for volume and next or previous
- **CarPlay and Android Auto,** if you want them. The radio brings its own app for that
- **Your music plays on** when you go back to the home screen. If Android closes your music app anyway, the radio tells you what to change

---

## Camera and screen

Five colors for the screens and gauges: Platinum, V Red, Ice Blue, Violet and Bronze.

![Screen colors](pictures/themes.jpg)

**Where:** Settings → Display

<table>
<tr>
<td width="50%" valign="top">

**Background**

![Backgrounds](pictures/backgrounds.jpg)

Make the background stronger or weaker, or turn it off. This one is Ice Blue.

**Where:** Settings → Display → Background

</td>
<td width="50%" valign="top">

**Night brightness**

![Night brightness](pictures/display.jpg)

The screen dims with your headlights and follows the car's own dimmer wheel. You pick how dark it gets.

**Where:** Settings → Display → Night brightness

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Start-up show**

![Start-up show](pictures/startup-show.jpg)

This is what you see when the radio starts up. You can play it any time.

**Where:** Settings → Display → Start-up show

</td>
<td width="50%" valign="top">

**Needle sweep**

![Options](pictures/options.jpg)

The needles in your dash sweep once when you start the car, if you want.

**Where:** Settings → Options → Gauge needles sweep at start

</td>
</tr>
</table>

- **Camera button:** look at the backup camera without shifting into reverse. It closes when you drive faster than 10 mph, or after three minutes. The camera needs its own power for that, [here's how](RADIO.md#hook-up-the-backup-camera). *Camera on the home screen*
- **On and off with the key:** the screen comes on when you turn the key and goes off when you leave
- **Moon button:** turns the screen off while the music plays on. Touch it to bring it back. *The moon in the bottom bar*

---

<a name="your-phone-without-android-auto"></a>

## Your phone

Messages and calls from your Android phone show up on the radio, and you can answer them. No Android Auto needed. It goes straight from the phone to the radio, and it's encrypted.

![Phone message](pictures/message.jpg)

**How to get it:** Settings → System → Phone → **Get the app**, and scan the code with your phone. Android only. [Every step with pictures](PHONE.md)

### Messages on the radio

<table>
<tr>
<td width="50%" valign="top">

**Answer**

![Answering](pictures/reply.jpg)

With one tap, or say it and check the words before they go out. You can also call back, open a link on the radio or join a meeting.

</td>
<td width="50%" valign="top">

**Today's notifications**

![Today's notifications](pictures/notifications.jpg)

All of them in one list, and you can still answer from there.

**Where:** the bell next to the temperature

</td>
</tr>
</table>

### You decide what shows up

Favorites only, mute an app, block words, hide the text while you drive, and how long a message stays up.

![Phone options](pictures/phone-page.jpg)

**Where:** Settings → System → Phone → Options

### The car on your phone

<table>
<tr>
<td width="33%" valign="top">

**See your car**

![Your car on the phone](pictures/phone-car.jpg)

What's open, fuel, range, battery and oil life. Lock it, unlock it or open the trunk from here.

</td>
<td width="33%" valign="top">

**Windows**

![Windows on the phone](pictures/phone-controls.jpg)

All down or all up with one tap. Tap again to stop.

</td>
<td width="33%" valign="top">

**Light show**

![Light show on the phone](pictures/phone-lights.jpg)

Start it from outside the car, and stop it while you film.

</td>
</tr>
<tr>
<td width="33%" valign="top">

**Where you parked**

![Where you parked](pictures/phone-parked.jpg)

**Directions** walks you back. When the car is off you see the last values.

</td>
<td width="33%" valign="top">

**Trouble codes**

![Codes on the phone](pictures/phone-codes.jpg)

The codes and what they mean, to copy or send to somebody.

</td>
<td width="33%" valign="top">

**Send an address**

![Send a place to the radio](pictures/phone-send.jpg)

Share a place from Google Maps, and it opens in the radio's map.

</td>
</tr>
<tr>
<td width="33%" valign="top">

**Pick your apps**

![Phone messages](pictures/phone-notify.jpg)

You decide which apps may show on the radio.

</td>
<td width="33%" valign="top">

**One code**

![Code from the radio](pictures/phone-pair.jpg)

You type it in one time. After that the phone and the radio find each other.

</td>
<td width="33%" valign="top">

**Four steps to set it up**

![Set up](pictures/phone-setup.jpg)

It says what each permission is for. [How to set it up](PHONE.md#set-it-up)

</td>
</tr>
</table>

- **Left something open?** A minute after you turn the car off, your phone tells you
- It works while the radio is on. With the key off, nothing on the phone reaches the car
- The windows, locks and trunk work from the radio. I haven't tried the buttons on the phone yet

---

<a name="updates-and-help"></a><a name="on-the-roadmap"></a>

## Settings, updates and help

### Your car, your color

8 colors, your year and your own engine. It knows your year by itself, and you can still pick it by hand.

![Your car in eight colors](pictures/colors.gif)

Tap one of them here:

![Car colors](pictures/colors.jpg)

**Where:** Settings → Vehicle

### Updates

They come up by themselves and always ask first. You see what's new, and all your settings stay.

![A new version is out](pictures/update-card.jpg)

**Where:** it comes up by itself. To check yourself: Settings → System → Launcher → Check

<table>
<tr>
<td width="50%" valign="top">

**Go back, or try new things early**

![Launcher page](pictures/launcher-page.jpg)

Go back to the version you had, get beta versions, or save your settings and bring them back.

**Where:** Settings → System → Launcher → More

</td>
<td width="50%" valign="top">

**Two drivers**

![Welcome, Driver 2](pictures/drivers.jpg)

The car says which one it is, and the screen welcomes them. Give each of them a name. Everybody keeps their own screen color.

**Where:** Settings → System → Drivers

</td>
</tr>
<tr>
<td width="50%" valign="top">

**Something doesn't work?**

![Report a problem](pictures/report.jpg)

It sends me what I need to help you, and you see all of it before it goes out. [What's in a report](HELP.md#send-me-a-report)

**Where:** Settings → Options → Report

</td>
<td width="50%" valign="top">

**How's it going?**

![How's it going](pictures/hows-it-going.jpg)

One question, and room for your idea. It's easier on your phone: scan the code.

**Where:** Settings → Options → Tell me

</td>
</tr>
<tr>
<td width="50%" valign="top">

**The first time**

![Which car do you have?](pictures/setup-car.jpg)

Pick your year and your color, and say if you use CarPlay or Android Auto. If the launcher can't find the app for it, it asks which one it is.

</td>
<td width="50%" valign="top">

**One tap sets up the radio**

![Set up your radio](pictures/setup-done.jpg)

It also fixes the steering wheel buttons, and tells you if yours is the radio this was made on.

**Where:** Settings → System → Set up this radio

</td>
</tr>
</table>

- **Miles and °F, or kilometers and °C.** *Settings → System → Units*
- **What's new:** read again what came with this version. *Settings → Options → What's new*
- **No data from the car?** It tells you what to check. *Settings → Options → No data from the car?*

---

## If you like to tinker

**Bus log:** a live log of everything the car says, and a recorder for it.

![Bus log](pictures/buslog.jpg)

**Where:** Settings → System → Car messages → Bus log

- **Demo data:** see every page without a car, with made up numbers. *Settings → Display → Demo data*
- [What each message means](SIGNALS.md), as far as I know it
- [Add your own parts](ADDONS.md) without touching this code
- [How it works, and how to build it](DEVELOPERS.md)
