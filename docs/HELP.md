# Help

- [When something does not work](#when-something-does-not-work)
- [Send me a report](#send-me-a-report)
- [Updates](#updates)
- [Go back to the version before](#go-back-to-the-version-before)
- [Save and restore your settings](#save-and-restore-your-settings)
- [Things to know](#things-to-know)
- [Going back to the radio's own screen](#going-back-to-the-radios-own-screen)

## When something does not work

### Connection says "Not connected"

Unplug the cable from the USB and plug it in again. Still nothing? Try the radio's other USB lead. Then switch **USB power** off and on in **Settings**, **System**.

### The radio never finds the cable

In the radio's car settings open **Factory Settings** (the password is 8888), **701 USB Settings**. **USB mode** has to be **Host**.

### Connected, but no numbers

The key has to be on, not in accessory. If that is not it, check that the cable sits tight in the OBD port.

### The wheel buttons say "Not for this radio"

It's a different radio, or its CAN box is set to another car. This one came set to LuZheng, Cadillac, Escalade/GMC/SLS. You see it in the radio's car settings under **Factory Settings** (password 8888), **101 Protocol Settings**. The same page has to say **Protocol is connected**. If it doesn't, the small white 2-wire plug of the Protocol box is not in the radio.

### No sound at all, and no pop from the speakers when you turn the key on

The factory amplifier can get stuck after the battery ran low. Turn the key off, take the battery's negative cable off for 5 minutes, and put it back. That fixed mine.

### The car's plug doesn't click into the harness

Another CTS-V owner had to trim a plastic tab on the harness before the brown plug clicked in.

### The backup camera is black

Not in reverse? Then the camera needs its own key-on power, see [the camera part](../README.md#hook-up-the-backup-camera). In reverse too? Check its power and ground first. Then try another camera format: in the radio's car settings, **Factory Settings** (password 8888), **Camera and Protocol Parameter Settings**, **Reversing camera format**. The camera from the kit works on **AHD/25**.

### SiriusXM asks to change battery settings

Tap **Not now**. There is no setting on this radio that makes it happy, and it plays fine without it.

### The phone can't find the radio in Bluetooth

Open the radio's **Bluetooth** app and leave it open. The radio is called **CarBT**, the PIN is **0000**.

### The radio keeps dropping the phone's hotspot

Switch **Phone link (ZLink)** off in **Settings**, **System**.

### The radio's own home screen comes up now and then

Switch it off in **Settings**, **Display**, **Factory home**. Read [Going back to the radio's own screen](#going-back-to-the-radios-own-screen) first.

### The phone row says "Enter the code on the phone"

The codes are different. Type the one from the radio into the phone app again.

### The phone row says "Looking"

The phone and the radio are not on the same Wi-Fi.

### "App not installed"

There is already an app with the same name inside (`com.xygala.launcher`), built by somebody else. Make sure the radio's own home screen works, remove the old app, then try again.

### A color says "Failed, tap again"

Most of the time the radio has no internet, or it dropped out. Connect it and tap the color again. If it still fails, tap **Report**.

### Locks, lights and seats stays empty

The key has to be on, and **Sending to the car** has to be on in **Settings**, **System**. Then open the page again. It only shows what your car has, so
some rows can be missing. You can only change something while the car is parked.

### No pop-ups over the map or the music

See "Permissions" in [DEVELOPERS.md](DEVELOPERS.md).

## Send me a report

The radio can send me what I need to see to help you. It needs internet for this.

1. Open **Settings**, **System**, then **More** next to **Launcher**.
2. Tap **Report** next to **Something doesn't work**.
3. Write down what doesn't work, and tap **Send**.
4. You get a code with 5 letters or numbers. Take a picture of it and mention it when you ask for help.

**You see all of it before it goes out.** This is what's in it:

- What you wrote
- The launcher's version, and what kind of radio you have: its model, its software and its screen size
- Which car the radio is set to, the year you picked, and whether the cable is connected
- The last steering wheel button signals the radio got
- The last lines of the launcher's own log: the cable, the setup, updates, the camera and things like that

**This is not in it:** your messages, your contacts, your music, or where you've been. The launcher also takes these out of everything it sends, even out of
what you wrote: VIN, phone numbers, email addresses, network addresses, map locations and file names.

It goes into a private list that only I can see.

## Updates

The launcher looks once a day if there's a new version. It only tells you on the home screen, while you're parked. You see what's new and pick:

- **Update:** downloads and installs it. The launcher starts again by itself, and your settings stay
- **Later:** asks you again in two days
- **Skip this version:** stays quiet until the next one

**To check yourself,** or to get one you skipped: **Settings**, **System**, then **Check** next to **Launcher**. It says
**Update** when there is one.

On a different radio, Android itself may ask before it installs. Allow it.

**Want new things early?** Switch on **Get beta versions** in **Settings**, **System**, **Launcher**, **More**. They come out first and are less
tested.

## Go back to the version before

1. Open **Settings**, **System**, then **More** next to **Launcher**.
2. Tap **Go back** next to **Previous version**, then tap **Tap again**.
3. Give it a minute. The launcher starts again by itself.

Your settings stay. If it says **None yet**, there's nothing to go back to. The radio keeps the old version from your first update on.

If it says the radio can't do it or doesn't allow it, nothing has changed: you still have the version you had. Tap **Report** and tell me what's
wrong with the new one, that's the quicker way.

## Save and restore your settings

An update keeps your settings, so you don't need this for updates. It's for when you uninstall the launcher and install it again.

1. Open **Settings**, **System**, then **More** next to **Launcher**.
2. Next to **Copy of your settings** tap **Save**. If the radio asks for permission, allow it.
3. To get them back, tap **Restore** in the same place. The launcher starts again by itself.

The copy is on the radio, in the folder **CTS-V**. It stays there when you uninstall the launcher, but not when you reset the whole radio. After you
install the launcher fresh, connect your phone again and tap your car's color once so it downloads.

## Things to know

- **Sound in reverse.** This radio mutes everything while you back up. **Sound**, **Audio in reverse** lets it play on.
- **Your amplifier.** Bass, treble, balance and fade on the **Sound** page are the factory Bose amplifier's own. They need the cable.
- **Fade.** Use the one on the **Sound** page. In the radio's own sound app leave the fade in the middle. Another CTS-V owner lost all
  sound by moving it to the rear.
- **The battery.** Key on with the engine off drains it fast. Use a charger, or run the engine **outside**. Never run it in a garage, not even with the door open. The exhaust
  can kill you.
- **CarPlay and Android Auto.** The radio's app for them (ZLink) can keep the USB busy, so the cable is not found. If that
  happens, switch it off in **Settings**, **System**, **Phone link (ZLink)**.
- **Don't put a banking app or your main Google account on this radio.** The way it left the factory, any app on it can do anything.
- **The first word of navigation prompts is cut off?** Switch **Sound**, **Keep the first word of prompts** on.

## Going back to the radio's own screen

Want to keep your settings for later? [Save a copy](#save-and-restore-your-settings) first.

Do it in this order. **Without steps 2 and 3 the radio could end up without any home screen.**

1. Put back what you changed: **Sound**, **Keep the first word of prompts** off and **Audio in reverse** on Muted. **Settings**,
   **System**, **Phone link (ZLink)** on, and **Steering wheel buttons**, **Undo**.
2. **Settings**, **Display**: the button has to say **Factory home: on**. If it says off, tap it and wait until it says on.
3. Open the radio's Android settings, **Apps & notifications**, **Default apps**, **Home app**, and pick the radio's own home screen. Press the
   Home button. It has to come up. If it does not, stop here.
4. Open the radio's settings, the list of apps, **CTS-V**, then **Uninstall**.
