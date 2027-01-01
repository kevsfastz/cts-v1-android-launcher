# The phone app: your car on your phone, and your messages on the radio

A small app for your Android phone. It talks to the launcher on the radio over Wi-Fi, in the car usually your phone's hotspot. **You don't
need Android Auto, an account or a subscription.**

It needs Android 14 or newer. There is no iPhone version.

<table>
<tr>
<td width="33%" valign="top">

**Your car**

![Your car on the phone](pictures/phone-car.jpg)

</td>
<td width="33%" valign="top">

**Where you parked**

![Where you parked](pictures/phone-parked.jpg)

</td>
<td width="33%" valign="top">

**Light show**

![Light show on the phone](pictures/phone-lights.jpg)

</td>
</tr>
</table>

## What it does

- **Your messages on the radio.** Notifications pop up on the radio's screen, and you answer there. You pick which apps may show
- **The car on your phone,** in the color you picked on the radio. What is open, fuel, range, battery and oil life. When the car is off you see the last values and their time
- **After you leave.** A door or the trunk was still open when the car switched off? A minute later your phone tells you. It also remembers
  where you parked, and **Directions** walks you back. The little x next to it forgets the place
- **Lock, unlock, trunk and windows** from the phone
- **Light show.** Start it and stop it from outside the car, also from the notification while you film
- **Send a place to the radio.** In Google Maps on the phone tap **Share**, then **Send to the radio**. It opens in the radio's map. When the
  car is off, the phone keeps one place for up to 24 hours and sends it the next time
- **Trouble codes** and what they mean, to copy or send to somebody. Your VIN is never in it

<table>
<tr>
<td width="33%" valign="top">

**Windows**

![Windows on the phone](pictures/phone-controls.jpg)

</td>
<td width="33%" valign="top">

**Trouble codes**

![Codes on the phone](pictures/phone-codes.jpg)

</td>
<td width="33%" valign="top">

**Send a place**

![Send a place to the radio](pictures/phone-send.jpg)

</td>
</tr>
</table>

This is what a message looks like on the radio:

<table>
<tr>
<td width="50%" valign="top">

![Phone message](pictures/message.jpg)

</td>
<td width="50%" valign="top">

![Answering](pictures/reply.jpg)

</td>
</tr>
</table>

**Good to know:**

- It works while the radio is on. With the key off the radio sleeps, and nothing on the phone reaches the car
- **Lock** works whenever the car stands still. **Unlock, trunk and windows** only when it has stood for ten seconds, and
  you hold the button for half a second, so a touch in your pocket does nothing
- **Windows** opens two buttons: one tap goes all the way down or up. Tap again and they stop. They also stop when you leave the page, when the
  car moves, or when the phone loses the radio. The two buttons close by themselves after 20 seconds
- **Windows, locks and trunk were tried on a car from the radio, not from the phone yet.** Keep hands out of the way when the windows go up
- The car doesn't say whether a window is open, so the app can't tell you that

<a name="3-your-phone-android-14-or-newer"></a><a name="the-helper-app-your-phones-notifications-on-the-radio"></a>

## Set it up

**Your phone will warn you a few times. That's normal.** Android does that with every app that isn't from the Play Store. Here's every
warning, and what to tap.

### 1. Get the app

On the radio tap **Settings**, **System**, then **Get the app** in the **Phone** row. Point your phone's camera at the code and tap the link.

![The QR code, the steps and your code on the radio](pictures/phone-get.jpg)

No camera at hand? Download it here on your phone: **[ctsv-notify-3.0.5.apk](https://github.com/kevsfastz/cts-v1-android-launcher/releases/download/v3.0.5/ctsv-notify-3.0.5.apk)**

### 2. Install it

These are the screens on a phone with Android 14 and Chrome. Yours may look a little different, but the words are about the same.

<table>
<tr>
<td width="33%" valign="top">

**"File might be harmful"**<br>Tap **Download anyway**

![File might be harmful: Download anyway](pictures/phone-get-harmful.jpg)

</td>
<td width="33%" valign="top">

**"File downloaded"**<br>Tap **Open**

![File downloaded: Open](pictures/phone-get-open.jpg)

</td>
<td width="33%" valign="top">

**"Your phone isn't allowed to install unknown apps"**<br>Tap **Settings**

![Not allowed to install unknown apps: Settings](pictures/phone-get-unknown.jpg)

</td>
</tr>
<tr>
<td width="33%" valign="top">

**"Install unknown apps"**<br>Turn on **Allow from this source**

![Allow from this source](pictures/phone-get-source.jpg)

</td>
<td width="33%" valign="top">

**"Do you want to install this app?"**<br>Tap **Install**

![Do you want to install this app: Install](pictures/phone-get-install.jpg)

</td>
<td width="33%" valign="top">

**"App installed"**<br>Tap **Open**

![App installed: Open](pictures/phone-get-installed.jpg)

</td>
</tr>
</table>

**Stuck?**

- **"Open" is gone?** It only stays for a few seconds. In Chrome tap the three dots at the top right, then **Downloads**, then the file
- **Play Protect stops it?** Tap **More details**, then **Install anyway** or **Install without scanning**
- **Samsung blocks it?** That's Auto Blocker. On the phone open **Settings**, **Security and privacy**, **Auto Blocker** and turn it off. Install the app, then turn it back on

### 3. Set it up

Open **CTS-V** on your phone, tap **Set up** and go through the four steps: the code, notification access, permissions, keep it running.
The code with 12 letters and numbers is on the radio, right under the QR code. Everybody has a different one.

### 4. If it says "Restricted setting"

This one comes up at **Notification access**, and it looks like a dead end, because all you can do is tap OK. It isn't. Android just wants you to
allow it in one more place:

<table>
<tr>
<td width="33%" valign="top">

**"Restricted setting"**<br>Tap **OK** and go back to the app

![Restricted setting: OK](pictures/phone-get-restricted.jpg)

</td>
<td width="33%" valign="top">

**Back in the app**<br>Tap **App info**

![The app says what to do: App info](pictures/phone-get-blocked.jpg)

</td>
<td width="33%" valign="top">

**App info**<br>Tap the three dots at the top right, then **Allow restricted settings**

![Three dots, Allow restricted settings](pictures/phone-get-menu.jpg)

</td>
</tr>
</table>

Then go back to the app, tap **Turn on**, turn on the switch and tap **Allow**. Done. The three dots are only there after your phone has said
"Restricted setting" once.

Your app doesn't have the **App info** button? Then it's an older version. Get the new one, or open **Settings**, **Apps**, **CTS-V** on your
phone. It's the same page.

### 5. Same Wi-Fi

Phone and radio have to be on the same Wi-Fi. In the car that is usually the phone's hotspot.

This is what the app looks like while you set it up:

<table>
<tr>
<td width="33%" valign="top">

**Type in the code**

![Code from the radio](pictures/phone-pair.jpg)

</td>
<td width="33%" valign="top">

**All four steps done**

![Set up](pictures/phone-setup.jpg)

</td>
<td width="33%" valign="top">

**Pick your apps**

![Phone messages](pictures/phone-notify.jpg)

</td>
</tr>
</table>

The code is there so that nobody else on the same Wi-Fi can read your messages or open your car. You enter it once. When you enter another
one, for another car or before you give the phone away, the app forgets everything about the last car.

**Location** and **Notifications** are up to you. Without location the app doesn't know where you parked. Without notifications it can't
tell you what you left open. For the parked spot choose **Allow all the time**: when the car switches off, the app isn't open on your screen.

If the app says **The radio needs the new version**, update the launcher on the radio. Messages work with the old one too.

## What leaves your phone

Messages and requests go straight from the phone to the radio, encrypted, and nowhere else. Where you parked is kept on the phone only. Two
things go online, and only when you do something:

- You open the app and it shows where you parked: it asks your phone's own address lookup for the name of the street. On most phones that is Google
- You tap **Send** on a place from Google Maps that came as a short link: it asks Google where the link leads

## Let the hotspot turn on by itself

So you never have to think about it: [how I set that up](INTERNET.md#internet-in-the-car).
