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
- It sends only what is on a fixed list in [`Sender.java`](../src/ctsv/dash/Sender.java) and the lists it looks at (`AskList`, `TestList`, `JobList`,
  `CarOptions`): those questions, the factory radio's own messages to the amplifier, the values a page shows, and what you touch yourself. No message
  comes from a file, the phone or the internet.
- Locks, lights and seats are the factory radio's own messages, recorded from one. Each setting is read first, only its own bit is changed, and
  it counts as saved when the car says so. See [`CarMenu.java`](../src/ctsv/dash/CarMenu.java).
- It checks first that its own message comes back unchanged. When anything is wrong it stops, tries the check again a few
  times, and otherwise stays quiet until the next key-on. With the key off it takes back what it still holds, and then sends nothing.
- Whatever it holds down or switches on is noted on the radio's storage first, and taken back until the car has heard it, also after a crash or
  a pulled plug. See [`Held.java`](../src/ctsv/dash/Held.java).
- "Sending to the car" in Settings, System turns all of it off.

## Build it yourself

You need Python 3.8 or newer, a JDK (17 or newer) and the Android SDK with one platform and one build-tools. No Gradle.

```
python build.py --public the launcher     build/radio/cts-v1-launcher-3.0.1.apk
python build.py phone    the phone app    build/phone/ctsv-notify-3.0.1.apk
python test.py           the tests, on your computer, without a radio or a car
```

Your own settings go into `config.properties` (copy `config.example.properties`). Git ignores that file. To add things only
you need, without touching this code, see [ADDONS.md](ADDONS.md).

**Write `updates = no` in your `config.properties`.** An update only installs over an app that was signed with the same key, so your own build can't be
updated from here. With `no` it doesn't look for updates either.

What the car says, message by message: [SIGNALS.md](SIGNALS.md).

## The book: what the car can be asked

[`Book.java`](../src/ctsv/dash/Book.java) knows every value the car's computers give, every test and every option, for each of the four years: the question,
how the number is made out of the bytes, a plain name, the group, the kind of gauge, and GM's normal range and limits where GM names them. It only knows, it
never asks or sends. It reads [`book.txt`](../assets/book.txt), one line for each, and of that only the part of the car's year.

- The words are ours and stand in [`tools/book`](../tools/book). GM's own short name stands next to them, so somebody with a service manual finds it too
- `python tools/book.py <folder>` makes the table out of the words and two lists that are not part of this project. It stops when a value has no name
- **What a test or an option sends is not in that file.** It stands in [`BookSends.java`](../src/ctsv/dash/BookSends.java): nothing that goes to the car may come from a file
- An id like `10.oil_press` is in the settings of people. Names can change, ids can't: `test/data/book-ids.txt` has all of them, and a test looks after them
- `tried` = a real car has answered it, `sure` = what it means is certain, `fitted` = this car has the part
- `careful` = a test or an option that can hurt somebody or the car: no page offers it without a warning. `forGm` = nobody else can do anything with it, it stands last
- A word over 20 letters has a short one for lists: `brief(text)`

The air/fuel ratio of an aftermarket wideband gauge comes over the fuel tank pressure input or the A/C pressure input of the engine computer. Its line from volts
to air/fuel is from the maker's manual, with the link next to it in [`Wideband.java`](../src/ctsv/dash/Wideband.java). A gauge without such a page is not in the list.

## The phone app

`phone/` is the app for the phone, `ctsv.notify`. The phone waits on TCP port 48211 and the radio connects to it: at the Wi-Fi's gateway
(the phone's hotspot), at the last address, or wherever something answers its call on UDP port 48212. Everything is encrypted with a key made
from the pairing code, see [`Wire.java`](../src/ctsv/dash/Wire.java), which is the same file in both apps. A message is one line of JSON, and
`t` says what it is. **Whoever does not know a `t` leaves it alone**, so an old app and a new one get along. `"car":1` in the greeting says
that a side knows the messages below; without it the other side sends none of them.

**The phone never sends a message for the car.** It asks for one of eleven names, and
[`PhoneCar.java`](../src/ctsv/dash/PhoneCar.java) decides with the rules of the radio's own buttons:

| From | Message | What it is |
|---|---|---|
| radio | `car` | What it knows, when it changes and every two seconds. What it does not know is not in it. `at` is the radio's own clock, `off` says the key is off, `no` why something is not possible now, `color` which car to show (the names of `CarLook.KEY`, black is `black`) |
| phone | `do` | `what`: `lock`, `unlock`, `trunk`, `down`, `up`, `show`, `end`, `codes`, `map`, and for a finger on a window button `hold` and `still`. `id` is its number, `at` the radio's clock as the phone knows it: what took longer than 2 seconds is not done, and a `hold` that took longer than one does not count. A number is done once: the same again only gets the same answer |
| radio | `did` | The answer to `id`: `how` is `sent` (it is on the wire), `yes` (the car answered), `silent` (it did not) or `no`, with `why` |
| radio | `codes` | The trouble codes as they were read last. For each one: `c` the code, `m` the computer, `now`, `d` GM's name, `p` the part and `x` what it means. A code nobody has words for comes without the last three. `from` is how many computers answered, `silent` the names of those that did not: nobody knows anything about them. When none answered there is no list, only a `no` |

`unlock`, `trunk`, `down` and `up` need ten seconds of standing still, and the engine computer has to be heard all that time, or the engine is off. The engine may run, as on the radio's own page; no message for the parking
brake is known. `down` and `up` go all the way with one request. While they move the phone says `hold` four times a second: after a
second without it, or with `still`, they stop, on the thread that talks to the adapter, so that also works when the radio's screen hangs.
On 12/26/2026 they went the right way in a 2006, down and up. A phone app still says that up and down may be swapped when a radio with 3.0.0 or older says `untried`.

While a job of the Tech 2 goes on, or an update is being put on, nothing may open on the radio's screen: `show` and `map` are in `no` then. From
Android 10 on `map` is also in it while another app is in front and the launcher may not draw over other apps: Android would block it and
say nothing. An address that waits on the phone goes out when `map` is not in `no` any more.

On the phone every connection has a number: a new one ends what the last one had going on, and what still comes in from the last one is
dropped. Only a `car` message keeps the car's values alive, for five seconds. The car counts as parked when `off` says so, or when the engine was
off and the radio is gone; with the engine running it may be Wi-Fi alone that is gone. `map` has a `place`, the number of the address: the
same one can come twice when the answer to the first got lost.

The car pictures in `phone/assets/car`, a folder for each color, are made by [`phone_pictures.py`](../tools/phone_pictures.py) from the full-size renders. The logic of
both apps runs in `test.py`, with a real connection between them.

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
**How's it going?** goes the same way. When somebody put his name in, the first line of the text is `From: ` and the name, in both.

A crash on any thread is written down by [`Falls.java`](../src/ctsv/dash/Falls.java) before Android ends the app, and the next start says in the log how the last
run ended ([`LastRun.java`](../src/ctsv/dash/LastRun.java)): by a crash, by the key, by an update, or closed by the radio. Three crashes within a minute of the
start, one after the other, open [`SafeActivity.java`](../src/ctsv/dash/SafeActivity.java), which uses nothing of the launcher.

[`Scrub.java`](../src/ctsv/dash/Scrub.java) decides which lines of the log may go out and takes the personal parts out of them.

## Car colors

Black is inside the app. The other colors are zip files in a release named `colors-1`, one for each color: `car-platinum.zip`, `car-redline.zip` and so on.
Each has the car in 72 positions, the pictures of the open doors and trunk, the one with the headlights on, and the three traction clips. Their sizes and
SHA-256 are in [`CarPacks.java`](../src/ctsv/dash/CarPacks.java), and the names are in [`CarLook.java`](../src/ctsv/dash/CarLook.java). A file with
another fingerprint is not used.

One more color takes a minute, without rendering: [`recolor.py`](../tools/recolor.py) works it out from the packs that are there. Its own check, Red Line
made from the other six against the rendered one, is 2 of 255 off on average. A very bright spot, like the lamp on the open trunk, comes out a little lighter.

## The cable, and the box

The launcher knows two adapters on the radio's USB. With both plugged in the box has the body network and the cable the engine's.

- **OBDLink EX** in the OBD port. It listens with `STMA` and sends with `STPX` (raw J1850 VPW, protocol 12). While it sends one
  message it does not listen for about a fifth of a second, for a question with one answer about 40 ms. The engine's own network (CAN, 11 bit, 500 kbit/s)
  is protocol 33.
- **A homemade Class 2 box** with an Arduino Nano R4. [Matt Banks](https://github.com/banks4004/Cadillac-CTS-DIC) has a great
  write-up for one.

## Asking the car for values

All questions of all pages go through [`Asks`](../src/ctsv/dash/Asks.java). A question is one string: computer, service and number,
`10 22000C` (engine, rpm), `28 2A0121` (brakes, a packet), `40 3C82` (dash module, a block of settings). The engine computer is always
`10`, whatever wire it is on. The answer is the data alone.

```java
Asks.Sub s = Asks.watch(new String[]{"10 22000C", "28 2A0120"}, 500, new Asks.Heard() {
    public void answer(String ask, int[] data, long at) { }
    public void no(String ask, String why) { }      // a whole sentence for the page, once each time it begins not to come
});
s.stop();                                           // nobody looks any more: it is not asked any more
```

- `every` is how often it is wanted in ms, 0 is "as fast as it goes". Two pages that want the same get one question.
- What may be asked is in [`AskList`](../src/ctsv/dash/AskList.java) and nowhere else. The VIN, serial numbers and the airbag computer are not.
- First comes what is held and what has to be given back, then the driver's own buttons, then what a job needs, then the pages: the one that
  has waited longest for its turn.
- After a refusal ("does not have this") it is not asked again on this connection. After silence it is asked more and more seldom.

**The cable alone** hears one network at a time. So it goes over to the engine's own, asks one or two questions, and comes back within about
50 ms. Then the body network is heard for 150 ms, or for 75 while a page wants something as fast as it goes. Played over 26 recorded drives, of
everything the car says only once this loses:

| Visits of 26 ms | A second | Body network not heard | News never heard |
|---|---|---|---|
| every 350 ms of listening | 2.7 | 7 % | 3 % |
| **every 150 ms** | 5.7 | 15 % | 5 % |
| every 100 ms | 7.9 | 21 % | 8 % |
| **every 75 ms** | 9.9 | 26 % | 10 % |
| every 50 ms | 13 | 34 % | 13 % |
| every 30 ms | 18 | 46 % | 20 % |

So there are moments without visits: 0.3 s after the button on the wheel was heard (the brake computer answers it once), 1.7 s after a start (its
traction mode), and while the cluster tries its lamps: 3 s after the key, and until the airbag computer and the ABS have said "off". A longer absence is
only for the engine's trouble codes, about a quarter of a second, and for clearing them.

What gets lost all the same is asked for again, by [`Again`](../src/ctsv/dash/Again.java), with the Tech 2's own questions and only while there are visits: the key
when the engine computer is not heard any more, the wheels when nothing was said about the speed for 1.5 s, the doors and the trunk every 3.5 s below 5 mph, and
the headlamps, stability control and the battery while a warning about them is up. On the road that costs nothing; standing it takes one to two of the ten rpm
values a second. `CarState` also takes the second word where the car has one: the cluster repeats what it did with a lamp, the headlamp suggestion ends with the headlamps and with the
key, and a car whose engine computer talks but has said no speed for 4.8 s stands (on the road it was never silent for longer than 3.7).

The 26 drives once more, message by message, with rpm ten times a second and the cable alone (`DriveTests`, twelve times with the first question at
another moment):

| | before | now |
|---|---|---|
| "Service airbag" while the lamp is off | up to 313 s | never |
| any other warning after it ended | up to 1,967 s | 1.8 s at most |
| key turned off (70 times), never heard | 2 | 0 |
| the car stands and the launcher says it moves | 11 of 88 stops, 2,712 s in all | 1.7 s at most, 20 s in all |
| a door or the trunk wrong | 3 of 63 never seen | 3.6 s at most |
| a warning said once, by both computers in the same moment, and not heard | traction control off, once | the same |

**The shift light with the cable alone** needs more than nine values a second: in first gear the engine gains 360 rpm between two of them. A page that has one calls `Fast.shift(6200)` with its shift
point and `Fast.shift(0)` when it goes, nothing else; the values come through `Asks` as always. From 2,200 rpm before that point on, while the rpm rises by more than 350 a second or the gas pedal is
over 60 %, the cable then stays with the engine and takes packets, 40 a second: [`Lane`](../src/ctsv/dash/Lane.java). It goes home when the rpm falls away, when it stays the same for half a second, and after
four seconds at the latest; there it hears the body network for as long as between two visits, and may come back. A second packet has the oil pressure and the coolant, which the warnings need. The
driver's buttons, whatever is given back, "we are here", a light show and the moments without visits above end it at once: a button is on the wire after 26 ms at worst. When it is over the headlamps
and the dash lights are asked for once more, and what `Again` looks after is as before. The reverse camera does not come over this wire at all, but from the radio's own input.

Played on the rig, from 4,000 to 6,200 rpm. **Not proven on a car**: the packets were tried there, this coming and going was not.

| The engine gains | rpm values a second | the longest wait | that is |
|---|---|---|---|
| 3,000 rpm a second, first gear | 38 (before: 9) | 26 ms (120) | 78 rpm (360) |
| 1,560, second gear | 38 (9) | 26 ms (120) | 41 rpm (187) |
| 870, third gear | 38 (9) | 26 ms (120) | 23 rpm (104) |
| 490, fourth gear, longer than four seconds | 37 (9) | 126 ms, once, at home (120) | 61 rpm (59) |

Over the recorded drives with a shift point of 6,200 the engine was near it and pulled for 23 s: 35 values a second instead of 9, the longest wait 232 ms instead of 394 (one other question came in between), and the cable was
away 35 times for 37 s in all. In those seconds nothing of the car's own messages is heard. What was still wrong afterwards: no airbag, brake or stability warning, no key turned off that was missed, doors 3.3 s
at most, speed 1.7 s; the headlamp suggestion went 1.7 s late once. Even with a shift point of 4,500 (153 s away) that stays the same but for one thing: a warning that both computers say once in the same
moment, as when somebody switches traction control off at full throttle, is not heard, and there is no question for it. The launcher then knows that it does not know the mode.

**A box on the body network and the cable on the engine's** both run at once, on two threads, without visits: `EngineLine` in
[`CarLink.java`](../src/ctsv/dash/CarLink.java). What is wanted as fast as it goes, up to four values, then comes in packets the engine
computer sends by itself, see [`Fast`](../src/ctsv/dash/Fast.java): two orders `2C FE` / `2C FD`, `AA 04 FE FD` starts them, `3E` every two seconds keeps them going, `AA 00` ends
them. They also end by themselves 4.9 s after the last `3E`.

**2004 and 2005** have the engine on the body network, a wire of 10,400 bits a second. One question for the rpm and its answer take 14 ms of it. The
car itself fills it to 15 % on the road, in busy seconds to over 30. So it is asked ten times a second at most (14 % more; one in a hundred of the car's own
messages then waits longer than 63 ms, with 20 a second it would be 330), and less when the network is fuller than 60 %. With the cable the visits' rule counts too.

What that gives, played with the times that were measured in the car (`python test.py` prints them):

| | rpm a second | next to it |
|---|---|---|
| 2006 / 2007, cable alone, rpm only | 9.8 | |
| cable alone, near the shift point of a page with a shift light | 38 | oil pressure and coolant |
| cable alone, rpm and four others twice a second | 8.7 | 8.8 |
| cable alone, four values as fast as they go | 4.4 each | |
| cable alone, a page with nothing fast | about 10 answers a second for all values together | |
| box and cable | 37 (40 when nothing else is asked) | 4 single ones |
| 2004 / 2005, box | 10 | |
| 2004 / 2005, cable alone | 9.5 | |

Which engine it is, is asked: [`Engine`](../src/ctsv/dash/Engine.java). The year only says where it is tried first. A 2006 with a box alone says on
the body network that it does not know such questions, so the page can say that it needs the cable.

## The gauge pages

- **What a gauge can show** is one list, [`GaugeValues.java`](../src/ctsv/dash/GaugeValues.java): what the car says by itself, and everything its computers can be asked, out of
the book. The book is read when My gauges or the Tech 2 is opened the first time, beside the screen. The names under which the first eleven values are kept are in people's settings
- **How it looks** is [`Gauge.java`](../src/ctsv/dash/Gauge.java): eight styles, and each draws any value that makes sense in it ([`GaugeStyle.java`](../src/ctsv/dash/GaugeStyle.java)).
Where the gauges of a page stand is in [`GaugeFace.java`](../src/ctsv/dash/GaugeFace.java) and [`GaugeSpot.java`](../src/ctsv/dash/GaugeSpot.java)
- **Yellow and red** come from [`Limits.java`](../src/ctsv/dash/Limits.java), so from GM or from the owner, and from nowhere else
- **Pages are kept** as one line of JSON each ([`GaugePages.java`](../src/ctsv/dash/GaugePages.java)). What a newer version has written into a line stays in it. The pages of 2.2.0 come over by themselves
- **The car is asked** only for what is on the screen, and only while it is ([`GaugeFeed.java`](../src/ctsv/dash/GaugeFeed.java)). When nothing comes, [`GaugeWhy.java`](../src/ctsv/dash/GaugeWhy.java) says why in one line
- **What the car says by itself is not always said.** The temperature of the transmission comes about a second after the key is turned on, and then only when it has changed by 3 °C: minutes later,
and with the engine off maybe never. Coolant, intake air, fuel and oil life are much the same. A launcher that starts with the key already on has missed it. So whatever is on the screen and has
not been said is asked for once a second, until the car says it (`GaugeFeed.unsaid()`).
The older Performance and Vehicle pages do the same for coolant, intake air and oil life ([`SaidOnce.java`](../src/ctsv/dash/SaidOnce.java))

- **The shift light looks ahead** ([`Climb.java`](../src/ctsv/dash/Climb.java)). A reading is old when its picture stands on the glass, and at full throttle the engine has gained a few
hundred rpm by then. So while it climbs steadily the light goes by what the engine speed is now, the number on the page stays the reading. How careful it is was tried on recorded drives;
how long a reading takes in a real car, and when the picture is really seen, is not measured yet
- **The pages have tests of their own**: `test/screen` has a screen that is only a picture, and [`ScreenTests.java`](../test/screen/ctsv/dash/ScreenTests.java) opens the real pages, taps, swipes,
and reads what they show. `python test.py pages` runs only those, in a few seconds

These radios are slow, so there are rules for whoever draws something here:

- What never moves is drawn once and kept as a picture. What moves has a small view of its own, and only the one that has changed is drawn again. A number changes ten times a second at most, a needle follows the engine speed
- **Nothing is made while something is drawn**: no `new`, no text put together. `test.py` stops when it finds that. Texts are made when the reading changes
- No picture of a whole page (`LAYER_TYPE_HARDWARE`) on anything that is drawn again with every frame: on this graphics chip that costs a whole frame
- Nothing is blurred. The light of the Track page is a few small pictures, made beside the screen when the page opens and let go with it
- Pages that slide are only moved, they are not drawn anew. With the shift light on, or a warning on the screen, the next page is there at once
- What goes on with every frame asks `isShown()`, or it goes on after the page was left
- The backgrounds are 2.3 MB each. Those of the page and the two beside it are kept, and none when My gauges is left or the radio is short of memory

## Tests, the fan timer, and jobs

- [`Trial`](../src/ctsv/dash/Trial.java) switches one of a Tech 2's tests on and gives it back. [`TestList`](../src/ctsv/dash/TestList.java) has every one of them byte
  for byte, how long it may stay on at most, and whether it was ever switched in a car.
- [`Fans`](../src/ctsv/dash/Fans.java) runs the cooling fans for 1 to 30 minutes, low or high. It ends with the time, the key, a low battery with the engine off
  (GM's own limit, under 11 V, twice in a row), or by hand. On a 2004 the Tech 2 itself ends them after four minutes, so there and on a 2005 `Fans.most()` is 4.
- A [`Job`](../src/ctsv/dash/Job.java) has steps: `todo` is what to do now, `next` what comes after it, `left()` the time, `choices` the buttons, `said` how it went or why it
  stopped. `Job.begin(new BleedJob())`, `job.choose(0)`, `job.stop("")`. What they send is on [`JobList`](../src/ctsv/dash/JobList.java).

Everything that is switched on is noted on the radio's storage first and given back whatever ends it, by [`Held`](../src/ctsv/dash/Held.java). There are two of those, one for the
body and one for the engine computer, so the fans go on while a door is locked. "We are here" goes out every two seconds; without it the engine computer lets go by itself after
about five (seen in the car; for the others that is a guess). One that did not get through goes out again after 0.3 s. 4.5 s after the last one that did, the launcher takes it that
the car has control back, ends what it holds and says why, so no page counts down for nothing. Nothing keeps it back for longer than 3 s, not a light show and not the reading of all trouble codes.

"On" is what the computer has said yes to, also for the fans and the crankshaft relearn of 2004 and 2005 (`Fans.runs()`).

A give-back of a test or a job counts when the computer has answered it, not when it is on the wire. Until then it goes out again every 0.3 s, after six times without a word every 5 s while everything
else goes on (every 1.5 s when that computer has said yes to what is on), and it stays noted. "Busy" (`7F .. 21`) is no answer: the computers 40 and 99 said it 11 of 159 times
to a Tech 2, so it is told again until it says yes, or no for good. `Sender.given()` says how far that is: GIVING, GIVEN, UNSAID. After a real fault of the adapter the launcher normally keeps still for ten seconds or more; with something still on in the car it tries again after 0.3 s,
which gets it off about a second after the fault.

**Two motors rest** ([`Rest`](../src/ctsv/dash/Rest.java)): the brake pump runs 5 s at most and then not for 10, the starter 2 s and not for 10. The Tech 2's program has no such times, these are ours.
The rounds of the brake bleed are the Tech 2's own, with its own pauses.

Settings (car options, tire sensors, oil life) are read first, only the picked bits are changed, the whole block is written and read again, and what it was before the first
change is kept for "put it back", see [`Kept`](../src/ctsv/dash/Kept.java). The tire sensors go in two halves, front and rear. When the second one is refused, or somebody stops in between, the
first is written back; when that fails too the job says which number each wheel has now, and the next rotation goes out from the four of before, not from the half (`TireIds.CHANGE`). "Put back" is a
change like any other: what it writes over is kept. A block is only written within 15 s of the car saying it, and only with one option's bits different:
`CarOptions.mayWrite()` compares every byte right before it goes out.

**Only while the car stands still:** the brake bleed and the valves and pump of the brakes. Its speed, the GPS and the four wheels are looked at before and all the time,
and the reader's thread gives everything back the moment one of them moves. It also ends when nobody says any more how fast the wheels turn. One wheel alone may turn, that is somebody's
hand.

**What could hurt somebody or the car** is refused in `Trial` itself, whatever a page does. The book marks it, `TestList` has the same marks, `HarmTests` compares them:

- *engine off*: the starter (on a running engine it grinds), the main relay (stalls it), EVAP purge and vent together (pull a vacuum on the tank), the fuel pump, the throttle blade, the heaters of the oxygen sensors, the seat motors,
  and the valves and pump of the brakes. Only after the engine computer has just said 0 rpm; it is asked, and without an answer nothing is done. Ends when the engine is started. The starter ends over 400 rpm or after 2 s.
- *standing*: everything that lets a window, a lock, a light, the horn, the trunk or a part of the engine do something the driver would not expect. Only after the car has said that its speed is 0, or has said nothing about a speed for
  4.8 s while its engine computer talks. Ends when the car moves.

Everything else is told by the page and up to whoever sits in the car.

The last jobs, with what was thought about harm:

| Job | What it does, as the Tech 2 | Years | What keeps it safe |
|---|---|---|---|
| `TractionJob` | the four traction valves and the pump for 25 s, said again every 3 s | all | presses the brakes of the wheels that drive: they have to be off the ground, no hands there. Standing, engine off, relay on, no code before and after |
| `SelfTestJob` | takes control with nothing on, gives it back, waits for a free pedal, says "1,000 rpm" in the engine computer's place, 7 s, trouble codes | all | the brake computer's own test of every start, it decides itself how long. Never with the engine running. The other computers hear the 1,000 rpm too, so the engine computer is asked for the real speed afterwards |
| `LevelJob.speed()` | the engine computer holds 700 to 1,900 rpm, in steps of 100 | all | the Tech 2 goes from 500 to 1,950 (2004, 2005: 350 to 1,975). Out of gear, standing, from idle. Ends after 29 s, before the engine computer's own 30, then not for a minute; at once when the car moves or the engine is faster than told, dies or says nothing |
| `LevelJob.spark()` | the spark 1 to 10 degrees later | 2006, 2007 | only at idle; ends over 2,000 rpm, when the car moves, and after a minute (ours) |

The scales of the last two are the Tech 2's own: the routines of its card were run with their numbers. The speed is an eighth of the rpm. The spark is 284 for a hundred degrees, which is the 0.3515 degrees a step that the engine computer uses
for its own spark values.

### Not tried on a car yet

What was seen in a 2006 on 12/25/2026: reading (182 engine numbers, 75 packets), the packets, the way over and back, fan relay 1, all fans, the A/C relay, skip shift and the
fuel pump, on and given back, and that the engine computer lets go by itself. The outputs of the body computers were recorded from a Tech 2. Everything else is from the
Tech 2's own tables, and `tried` is false there:

- all jobs, and the engine's trouble codes over CAN;
- everything about the 5.7 engine, and the numbers only a 2007 has;
- the box and the cable at the same time.

### Left out, and what is missing

- **Steering sensor calibration**: a Tech 2 has none for this car, only a test. `SteerJob` shows the two voltages; when it counts as passed is not known.
- **What the brake pedal calibration thinks of itself**: newer cars say it over CAN, this one has no message for it. The job says that both steps were taken.
- **How the engine says that it has learned the crankshaft**: not known. The job says to look whether code P0315 stays away.
- **How to wake a new tire sensor, and in which order** is not in the Tech 2's program. `LearnJob` has it from GM's owner's manual of the 2006 CTS-V, which starts the same with the key fob: left
  front, right front, right rear, left rear, air pressure up or down for five seconds, one chirp of the horn for each, two minutes for the first and five for all. That the learning mode of the Tech 2
  is the same one is not proven. The chirp is not known as a message, so a sensor the car knew already has to be confirmed by hand (`next()`).
- **EVAP service bay test**: the engine computer runs it and watches the tank itself, over an idling engine, a drive and a while with the key off. But the conditions under which it may be started are not on the card ("refer to
  service manual"), and what its seven status values mean is only partly known. A test that pulls a vacuum on the tank and whose end nobody knows is not built.
- **Injector balance**: puts fuel into cylinders that do not fire. The card says "once per ignition cycle" for each injector, but only as a text; nothing on it says how long an injector opens or that the engine has to be off, that is
  up to the engine computer. It also needs a pressure gauge on the fuel rail: this car has no sensor there.
- **Idle spark** (2006 and 2007): all the card has for it is an "On", and its "Off" is the same message as giving it back. Nowhere stands what it does to the spark.
- **What the traction control test finds**: the brake computer has no word for it. The Tech 2 says "passed" when nothing was refused.
- Airbag computer except its codes, theft module, new VIN, module programming: on purpose.

## The Tech 2 and tire pages

Pages that open one out of the other are one page of the launcher with a stack in it: [`Deck`](../src/ctsv/dash/Deck.java). Each of them is a
`Deck.Screen`: `build()` puts its buttons and lists on it, `draw()` everything else, `look()` runs a few times a second, and `left(why)` is called
whenever it is not in front any more, for whatever reason. **What it has switched on in the car is given back there.** Only the one in front exists on
the screen. They come and go with the launcher's own fade and slide; what ends something is a straight cut (`runs()` says that something would end), and so is
what a job shows while it runs. `Sheet` is a view that draws itself and draws again only when what it shows is something else, `Sheet.Roll` is a long list, and `Ink` has the
texts, tiles, rows and bars.

What has just come under the finger takes no tap for 400 ms, see [`Taps`](../src/ctsv/dash/Taps.java): the second half of a double tap would start what nobody has read. It counts for the
place that has changed, so "Stop" in its corner always works, and a finger that is down when something else comes under it does nothing any more. [`World`](../src/ctsv/dash/World.java) says
whether it is still the same car: what was asked, confirmed or shown in the demo or for another connection counts for nothing with the one that is there now.
[`Tech2ScreenTests`](../test/screen/ctsv/dash/Tech2ScreenTests.java) opens these pages and touches them, on the same pictured screen as the gauge pages. `away(why)` is
called instead of `left(why)` when the launcher goes somewhere else by itself: many radios ask for the home page at every key off, and the brake pedal job waits for exactly that key. Its page
comes back by itself (`JobRun.wantsBack()`).

What they do with the car is in classes without Android, so the tests can play it:

| Class | What it is |
|---|---|
| [`Tech2`](../src/ctsv/dash/Tech2.java) | the sixteen tiles, the codes in a few words, what stands under Tests, Step by step and Setup, the search |
| [`Reads`](../src/ctsv/dash/Reads.java) | the readings one page looks at: only the ones that can be seen are asked for |
| [`TestRun`](../src/ctsv/dash/TestRun.java) | one test: before it, while it runs, why it ended. It is over only when the car has it back |
| [`JobRun`](../src/ctsv/dash/JobRun.java) | a step-by-step job in the page's own large words |
| [`Care`](../src/ctsv/dash/Care.java) | every warning, in one place. `of()` is a yellow line and takes a second tap, `note()` is one plain line |
| [`Given`](../src/ctsv/dash/Given.java) | "Switching off" until the car has said that it has something back, for six seconds at most; then the page says that it does not know |
| [`OptionSet`](../src/ctsv/dash/OptionSet.java) | one option: read, changed, read again, put back. Its first state is on the radio's storage before anything is written. After a change that did not work it is read once more, and only then the page says what the car has |
| [`Tires`](../src/ctsv/dash/Tires.java), [`TireSwap`](../src/ctsv/dash/TireSwap.java), [`FanPick`](../src/ctsv/dash/FanPick.java) | the tires, their sensor numbers in other places, and the fans on Car controls |
| [`Kept`](../src/ctsv/dash/Kept.java) | what the car had before a job changed it. Sensor numbers out of a saved file go to no job before somebody has said that they are from this car |
| [`Pretend`](../src/ctsv/dash/Pretend.java) | made-up readings while demo data is on. Every page works then, and nothing of it reaches the car |

Everybody decides himself what he does with his car: one line says what a test does. The few that can hurt somebody or the car have a warning and take a second tap, and what `Trial` refuses is
in "What could hurt somebody or the car" above.
What nobody has done in a car with the launcher yet says so on its page. There is nothing for the airbags but their trouble codes, nothing that changes the
theft system or the VIN, and nothing that loads software into a computer.

The car from above is in `assets/top`, one small picture for each color, made by [`top_pictures.py`](../tools/top_pictures.py) from the full-size renders.
The icon in Android's own lists is the badge of the home screen on a black tile, made by [`icon.py`](../tools/icon.py).
A recording from the watch page is a table in the radio's `Download/Tech 2` with one line for each second.

## Memory

Many of these radios have 1 GB, and Android ends the music when a launcher takes too much of it, most of all in the moment home is pressed.

- **Coming back is no reason to read anything.** Android says "visible" to every view of the window then, also to those of pages that are not open. A view that reads pictures asks `isShown()`; `test.py` looks after it.
- What is large is let go when its page is left, when the launcher is left, and when Android asks. Pictures are `HARDWARE` where possible and recycled by hand: the others wait for Java to tidy up.
- **Freed is not given back.** On Android 8 and 9 freed native memory stays with an app that is idle. [`Room`](../src/ctsv/dash/Room.java) hands it back once something large was let go. `Room.little` is a radio with 1 GB or so: nothing is prepared there before somebody asks for it.
- The font lies in the APK unpacked (`-0 ttf`). Packed, every weight that is used costs half a megabyte.
- How to look: `adb shell dumpsys meminfo` (private dirty, native heap, and the list of assets at its end). On a virtual radio pictures of the kind `HARDWARE` lie on the PC and are in none of its numbers.

## Fonts and names

The font is [Saira](https://github.com/Omnibus-Type/Saira) (SIL Open Font License, `assets/saira-OFL.txt`). Cadillac, CTS-V and the V
badge belong to General Motors. This project has nothing to do with GM.
