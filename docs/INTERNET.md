# Internet, CarPlay and your phone

- **You use CarPlay or Android Auto?** [Here's where it is](#carplay-and-android-auto). You're done after that
- **You want the radio to have its own internet?** [Your phone's hotspot can come on by itself](#internet-in-the-car)
- **You have an Android phone?** [Get your texts on the radio, and your car on your phone](#the-helper-app-your-phones-notifications-on-the-radio)

## CarPlay and Android Auto

Both work, with a wire or wireless. Put them on your home screen:

1. On the radio open **Settings**, **Options** and set **Map button** to **CarPlay / Auto**.
2. Go back to the home screen and tap **CarPlay / Auto**.
3. The first time it shows you the steps for your phone. Tap **Open it**, then do them on your phone.

![Connect your phone](pictures/phone-steps.jpg)

You play your music from the phone? Set the **Music button** to it too: **Settings**, **Options**, **Music button**, **Change**, **All apps**, **ZLINK5**. That's the radio's own app for both.

It doesn't come up? [Here's the fix](HELP.md#carplay-or-android-auto-doesnt-come-up-anymore).

## How I use mine: no Android Auto, no CarPlay

Both work fine on this radio as it comes. If you like them, use them and skip this part.

**I personally don't enjoy using either one, because you can't customize anything.** That's why I built it this way: the radio has its own
internet, runs its own apps, and a helper app on my phone sends my notifications to it. The phone stays in my pocket.

## Internet in the car

**Do you use CarPlay? Then skip this part.** Step 4 turns CarPlay off.

The radio gets its internet from my phone's hotspot, so maps, music and everything else on it work while I drive. I never touch the
phone for it. I made a **routine** on my Samsung: when the phone connects to the radio's Bluetooth, it turns the hotspot on, and the
radio joins by itself.

**Do this once:**

1. On the radio open the **Bluetooth** app and leave it open. The phone only finds the radio while that screen is up.
2. On the phone pair with **CarBT**. That's the radio. If it asks for a PIN, it's **0000**.
3. Turn on the phone's hotspot. On the radio open the Wi-Fi settings and connect to it. The radio remembers it from now on.
4. On the radio open the launcher's **Settings**, **System** and switch **CarPlay and Android Auto** off. That's the radio's app for CarPlay and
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
this and leave **CarPlay and Android Auto** on.

## The helper app: your phone's notifications on the radio

It's a small app for your Android phone. It sends your notifications to the radio, so you don't need Android Auto for that:

- Texts, WhatsApp, Teams, missed calls: they pop up on the radio's screen, over the map or the music
- You tap a quick answer, or say one, or call back
- Your car on the phone: what is open, fuel, range, battery, oil life, and where you parked
- Send a place from Google Maps on the phone to the radio's map

| ![Phone message](pictures/message.jpg) | ![Answering](pictures/reply.jpg) |
|---|---|

You install two apps: the launcher on the radio, and **CTS-V** on your phone. The phone needs Android 14 or newer. On an iPhone,
use CarPlay.

**The easy way:** on the radio tap **Settings**, **System**, then **Get the app** in the **Phone** row, and scan the code with your phone. All the steps: **[PHONE.md](PHONE.md)**
