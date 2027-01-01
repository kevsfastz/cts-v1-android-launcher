# Changes

## 3.0.5

- **The CarPlay, Phone and Radio buttons work on any radio now.** If a button can't find your app, it asks which one to open. You pick it once. To change it: Settings, Options.

## 3.0.4

- **CarPlay and Android Auto on your home screen.** Settings, Options, Map button. The first time it shows you how to connect your phone.
- **Pick what your Music button opens,** like Apple Music. Settings, Options, Music button.
- **Settings fit on one page again.** No more scrolling up and down.
- **Phone messages don't pop up over CarPlay or Android Auto anymore.** Car warnings still do.
- **Feedback is easier.** Scan the code and type on your phone. Settings, Options, How's it going?

**Fixed**

- A crash when you opened an app right after the launcher started.
- CarPlay with a wire could cut out while the OBD cable was unplugged.
- The shift light ring cut off the last number, like on 4,000.

## 3.0.3

- **Get the phone app with a QR code.** Settings, System, Phone. Point your phone's camera at the radio, and it shows you what to tap at every warning your phone comes up with. Android only.
- **Phone app: stuck at "Restricted setting"?** Then your messages never made it to the radio. The app now shows you how to get past it.

## 3.0.2

**This is the finished 3.0, no beta anymore.** I drove my own car with the beta, wrote down everything that bugged me, and fixed it.

**Coming from 2.1.0?** This is the big one: Tech 2 on your radio, gauge pages you build yourself, Track with a shift light, tires, a service log, weather with radar and storm alerts, windows, locks and trunk, a light show and a new phone app. It's all explained further down.

**New since the beta**

- **Trouble codes are cleaned up.** Engine is always on top. Then what's happening now, old codes, and the ones that don't matter, like seats or satellite radio. Those stay folded until you tap them. The phone app shows it the same way. Warnings, Troubleshooting.
- **Clear all.** One tap clears every computer in the car. What comes right back is really there.
- **Warnings** are only what's wrong with the car now. An oil change, washer fluid, the gas cap and things like that have their own group, Non-critical, and the bell stays quiet for them. "Headlights suggested" still pops up, but it's not in the list anymore.
- **Settings are easier to hit.** One list with big rows instead of tiny buttons, and small buttons on the other pages got bigger too.
- **The radar map** has zoom, play and pause, and shows the time of each picture. It should be there faster. Once you've opened it, it stays fresh until you turn the key off. If there's no rain near you, the map says so. Weather, then tap the map.
- **Your car's miles** always show on the Service page now, also before you've logged anything. Vehicle, Service.
- **Less work for a slow radio.** The gauge pages use about half the processor they did. They look the same.

**Fixed**

- **SERVICE AIR BAG** could come up by mistake when you only use the OBDLink cable. It did that in my own car too. A real one still comes up.
- **No sound after you turn the key:** if the Bose amp stays off, the launcher now tells it to turn on, up to three times. If the amp still won't, a card tells you what to do: take the negative cable off the battery for a minute. That's what fixes it on my car.
- **Opening the Radio** closed Spotify or your other music app completely. Now it only pauses, and your music picks up again when you go back.
- **"The car sleeps" with the key on:** the launcher gave up on the cable too early. It keeps trying by itself now.
- **Everything off when the car starts** works now when you turn the key off and right back on. The red tag at the top shows what the car really has on, also when you use the button on the dash.
- **When the radio loses power** right after you changed something, the old setting could come back. Not anymore. Trips lose ten seconds at most.
- **Warnings that are still on** no longer disappear from the list when the cable reconnects, and the Performance page no longer says "All systems normal" while one is on.
- **Door open** no longer stays up after you close the door.
- **Low oil pressure** no longer comes up just because you switched the engine off, and the oil gauge isn't red for a moment at every start.
- **Wideband:** a good one could say "Sensor error" with the engine off.
- **Track:** your last run is only your last drive now, and the cable coming loose doesn't start a new one. On a 2004 and 2005 the engine speed should update faster.
- **Storm alerts** tell you when they can't come, like without internet, and one that's still on stays until it's over.
- **Phone app:** the connection to the radio dropped about once a minute. Messages that came in between show up now.
- **The screen** gets dark at night even if the car's word about the headlights was missed.
- **After an update** the launcher comes back by itself. If your radio still needs the Home button, it tells you before.
- **Setup** stays open until you're done with it. On Android 9 and newer it could end too early, with permissions still missing. It also remembers when the radio still needs a restart.
- **Reading the codes twice in a row** no longer misses a computer.
- **Tests, windows and the light show** notice sooner that the car rolls, and tests stop when you shift into reverse, even if the car's answer gets lost. If a test leaves a light on, the page tells you and has a button to switch it off.
- **Traction:** if the car's answer got lost and you tapped **Everything on** again, it could switch it off. Now it checks with the car first.
- **Windows** only say they're done when that window's own door says yes.
- **Old messages** like "Turn the key on" or "Try again in a moment" no longer stay on the page after they're not true anymore.

## 3.0.1

I took 3.0.0 to my own car, a 2006, and this is what it showed.

- **Light show.** It no longer stops by itself. The reverse lights aren't part of it anymore, because the radio took them for reverse gear. Vehicle, Light show.
- **Lock, Unlock and Traction** say what the car really did. They said "No answer" even when the car had done it. Vehicle.
- **Tech 2 right after the start.** Your codes are read first now, before anything else the launcher asks the car. Every computer is asked twice, so it should no longer miss a code.
- **Tests look before and after.** If something is still on after a test, the page says so and gives you a button to switch it off.
- **The test for the reverse lights** should run now. It used to stop itself.
- **Transmission temperature** should show up on the gauge pages now. The same goes for other numbers that stayed at "--" on My gauges, Performance and Vehicle.
- **Setup in Tech 2** tells you when your car doesn't have a tap shift, siren or tilt sensor. It said "Something else" before.
- **Outside temperature in Tech 2's engine data** waits until the engine runs. The engine computer doesn't know it before that.
- **Trips and miles** are saved every ten seconds. If the radio loses power, you should lose a few seconds and not up to a minute.
- **After an update** it should no longer say that the radio closed the launcher.
- **Windows, locks, trunk and engine fans** work on my 2006, tried in the car. The windows go the right way, so the note about up and down is gone.

## 3.0.0

- **Tech 2 on your radio.** Live data, codes in plain words, tests, brake bleed with the ABS pump, key fobs and the car's own settings. It tells you what each one does before you tap it. Tech 2 on the home screen.
- **My gauges.** Six pages that are ready to use, and as many of your own as you want. Pick how each gauge looks, there are 8 styles. Yellow and red come from GM's numbers, or type in your own. Performance, My gauges.
- **Track page with a shift light.** Set your RPM and the light grows until it's time to shift. Three styles, seven colors. Track on the home screen.
- **Tires.** All four pressures, and what you need after a tire rotation or new sensors. Vehicle, Tires.
- **Service log.** Tap what you did. The date and the miles fill in by themselves. Vehicle, Service.
- **Weather.** Radar and storm alerts for where you are. United States only, and the radio needs internet. Tap the temperature next to the clock.
- **Traction buttons.** Traction off, Competitive or everything off. Pick how the car starts every time. Vehicle, Traction.
- **Windows, locks and trunk.** One tap, only while you're parked. Nobody has tried these on a car yet, so watch your fingers. Vehicle, Car controls.
- **Engine fans.** Low or high, 1 to 30 minutes, 4 at most on a 2004 or 2005. Vehicle, Car controls.
- **Codes explained.** Every trouble code in plain words, and which brake or stability sensor to look at first. Warnings, Troubleshooting.
- **Wideband.** Pick yours from 17, or type in your own. My gauges, Tuning.
- **Low fluids.** Coolant and washer fluid, a low battery and the ABS light. Warnings.
- **Google Maps or Waze.** Pick what the Map button opens. Settings, Options.
- **Your own app order.** Hold an app and drag it. All Apps, My order.
- **Gauge needles sweep when you start the car,** if you want. Settings, Options.
- **GM's minimum oil pressure** is marked on the gauge. Performance.
- **Light show.** Your lights follow the music, only while you're parked. Vehicle, Light show.
- **Tell me how it's going.** One question, and room for your idea. Settings, Options, Help.
- **New phone app.** See your car, lock it, open the trunk, read codes, send an address to the radio. Android only. [How to set it up](docs/PHONE.md)
- **Music that stopped when you went back to the home screen.** The radio lets your music app keep running now. If yours closes it anyway, it tells you what to change. This should help, but I couldn't test it on every radio.
- **After a crash** the launcher writes down what happened, so your report tells me more.
- **What I haven't tried yet.** I only have a 2006, and most of the Tech 2 tests and jobs haven't been done in a car with the launcher yet. The page tells you when that's the case. Tell me how it goes on yours.

## 2.1.0

- **Car colors.** The car on the screen can match yours, 8 colors to pick from. Settings, Vehicle.
- **Year and engine.** Pick your year, or type in your own engine. Settings, Vehicle.
- **Easy updates.** The radio tells you when there's a new version and always asks first.
- **Locks, lights and seats.** The factory radio's menu for them is back. Settings, Vehicle.
- **Report button.** Something doesn't work? It sends me what I need to help you. Settings, System, More.
- **Go back a version,** from your next update on. Settings, System, More.
- **Save and restore your settings.** Settings, System, More.
- **Beta versions,** if you want to try new things early. Settings, System, More.
- **Radio check.** The setup tells you if yours is the radio this was made on.

## 2.0.1

- Fixed: the screen went back to its day brightness 90 seconds after the headlights came on. It stays dimmed until they go off.
- The night brightness is a share of your day brightness now, so night is never brighter than day.
- New: the moon button in the bottom bar turns the display completely off while the music plays on. Touch the screen to bring it back. It comes back by itself for the reverse camera and for a stop engine warning.

## 2.0.0

The first public version.
