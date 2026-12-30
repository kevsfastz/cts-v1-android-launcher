# Questions

## Buying

### Can you sell me one, or a kit, or install it?

No, sorry. Everything you need is on the [install page](INSTALL.md#what-to-buy).

### Do I have to know programming or how to solder?

No. You buy a radio and a cable, plug them in and install an app.

### Can I use a cheap OBD plug instead of the OBDLink EX?

No. Bluetooth and Wi-Fi plugs don't work, and the EX is the only cable I tried.

## Will it work for me?

### Which radio should I buy?

[This one is the one I recommend](https://www.amazon.com/dp/B0DHRNF222), about $240. It has a faster processor and more memory. [The one I have](https://www.amazon.com/dp/B0F6N6BL6R) is about $185. It works
fine, it's just slower. I haven't tried the faster one myself, but another owner has the launcher running on it. [More about both](INSTALL.md#what-to-buy)

### I already have an Android radio. Will this work on it?

If it's the [same radio](#confirmed-radios-and-cars), yes. If it's a similar one, try it. It needs Android 8 or newer and a USB port.

The car's data comes through the cable, so that part should still work. The steering wheel buttons, the backup camera, the moon button and
sleeping with the key may not.

The setup tells you if yours is a different radio. If something doesn't work, [send me a report](HELP.md#send-me-a-report). It shows me what's
different on yours. If you don't like it, you can always uninstall it.

### I cut my factory radio harness. Will it still work?

The car's data doesn't go through the radio harness. It comes from the OBD port, through the cable, into the radio's USB. So cutting the harness
doesn't matter for that part.

The steering wheel buttons do go through the radio's own harness and its Protocol box. I haven't tried them, or the chimes, with a PAC box.

### My radio has no USB port.

Look behind it. On this one the USB ports are cables that hang out the back. Without USB you get the home screen, but nothing about the car.

### Is there a radio with real knobs that works with this?

I don't know of one. Volume and skip work from the steering wheel.

### Will it work in a CTS that isn't a V, an XLR-V or an STS?

I don't know. I have only tried a 2006 CTS-V. A 2003 to 2007 CTS talks the same way, so a lot should work.

### My car isn't in the radio's list. What do I pick?

**Factory Settings** (password 8888), **101 Protocol Settings**, then **LuZheng**, **Cadillac**, **Escalade/GMC/SLS**. Don't pick 2005~2006 CTS, the
steering wheel buttons did nothing with that one.

## Confirmed radios and cars

| Radio | Car | Cable |
|---|---|---|
| EWLSAC 10 inch for the 2003 to 2007 CTS ([this one](https://www.amazon.com/dp/B0F6N6BL6R)) | 2006 CTS-V, LS2, 6-speed, Bose | OBDLink EX |
| ⭐ Toeeklsa 10.1 inch, the one I recommend ([this one](https://www.amazon.com/dp/B0DHRNF222)) | Another owner's 2004 CTS-V | Installed fine, everything that comes over the cable works |
| The eBay version of the same radio | Another owner's 2004 CTS-V, LS6 | OBDLink EX. Works with 3.0, oil life too |
| The eBay version of the same radio | Another owner's 2005 CTS-V, LS6 | OBDLink EX. Works with 3.0, Tech 2 too |

The first one is mine. If it works on yours with another radio or another year, let me know and I'll add it.

## The car

### How do I change the color of the car?

**Settings**, **Vehicle**, and tap the color. The first time it has to download, so the radio needs internet. After that it stays on the radio.

### My engine isn't stock. Can I change the text?

Yes. **Settings**, **Vehicle**, then **Edit** next to **Under the name**. Write whatever you like, up to 40 characters. Leave it empty to get the factory
engine back.

### Does it keep everything from the factory info center?

Yes: fuel, range, trips, economy, oil life, oil pressure, outside temperature and the car's warnings.

### What about the menu for locks, lights and seats?

It's in **Settings**, **Vehicle**, **Locks, lights and seats**. The car itself keeps these settings, so they stay even if you change the radio.

### Do the steering wheel buttons work?

Yes: volume up, volume down, next and previous.

### Can I use it like a Tech 2?

Yes. Live data, codes, tests, brake bleed, key fobs and the car's settings are under **Tech 2** on the home screen. It can't program modules, and it stays away from the airbags and
the theft system. [What works and what doesn't](FEATURES.md#use-it-like-a-tech-2-and-hp-tuners)

### Can it show what HP Tuners shows?

It shows the live data: fuel trims, timing, knock, airflow and a lot more, on gauge pages you build yourself. It can't change the tune.

## Sound

### Does the cable have to stay plugged in?

Yes, all the time, not just for the install. The radio reads the car through it, and it also uses it to talk to the factory Bose amplifier.

Need the OBD2 port for HP Tuners or a scan tool? Unplug it for as long as you need, or use an OBD2 splitter. While you write a tune, always unplug the radio's cable.

### Does it work with the factory Bose amplifier?

Yes, with the amplifier's own bass, mid, treble, balance and fade.

### Mine sounds terrible.

On my car the launcher now does what the factory radio did: it tells the factory amplifier how to play. I can't promise it cures yours.

### I have no sound at all.

Pull down from the top of the screen and turn the **Amplifier** button off and on. If that's not it, see [Help](HELP.md).

## Phone and apps

### Do I need an Android phone?

No. The launcher runs on the radio in your dash, so an iPhone is fine too. There's an [extra app for Android phones](PHONE.md) that shows your messages on the radio, but you don't need it.

### Do CarPlay and Android Auto work?

Yes, with a wire or wireless. [Here's how to get them on your home screen](INTERNET.md#carplay-and-android-auto). I haven't tried a phone on the second USB lead while the OBD
cable is on the first.

### Can I see my messages without Android Auto?

Yes, with the [helper app](PHONE.md) on an Android phone. On an iPhone, use CarPlay.

### How does the radio get internet while you drive?

From my phone's hotspot. It [turns on by itself](INTERNET.md#internet-in-the-car).

### Spotify, SiriusXM, maps?

Install them from Google Play, like on a phone.

## Updates

### Does it update by itself?

It tells you when there's a new version, but it always asks first. You can say **Later** or **Skip this version**, and still get it any time in
**Settings**, **System**.

### Do I lose my settings with an update?

No, they stay.

### I don't like the new version.

You can [go back to the one before](HELP.md#go-back-to-the-version-before).

## Was this made with AI?

Mostly, yes. I used Claude to write the code and Codex to review it, and tested it in my own car.

## What comes next

What I'd like to build next, in no special order:

- **Steering wheel buttons on other radios**
- **Other OBDLink USB cables.** The EX is the only one I've tried so far
- **A page for any phone.** Scan a code on the radio and see your car, no app needed

**Got an idea?** [Send it to me here](https://ctsv1-reports.pages.dev/feedback?from=github), or put it in the comments of my Facebook post.

## Make it your own

Most of this was built with **Claude** and reviewed with **Codex** (both AI). If you want to change something or add your own page, I'd suggest doing it the same way:
give it the link to this page and tell it what you want. The code is all here, and so is what I know about the car's messages.

How the launcher asks the car for all of this is in [DEVELOPERS.md](DEVELOPERS.md).

## Credits

The names of the codes come from GM's service manual for this car. A few general engine codes that are not in it come from
[dtc-database](https://github.com/Wal33D/dtc-database) by Wal33D ([MIT license](../assets/codes-general-LICENSE.txt)).
