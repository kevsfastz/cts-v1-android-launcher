# What the car says

Everything the launcher understands on the Class 2 bus of a 2006 CTS-V (LS2, 6-speed manual), checked against recordings of
one car. The code is in
[`Signals.java`](../src/ctsv/dash/Signals.java) (names) and [`CarState.java`](../src/ctsv/dash/CarState.java) (values).

## How a message is built

Class 2 is GM's name for SAE J1850 VPW: one wire, 10,400 bits a second. A message is up to 12 bytes:

```
88 1B 10 10 0D 48 (checksum)
|  |  |  |  |
|  |  |  |  data
|  |  |  item
|  |  sender: 10 = engine computer
|  function: for most of them odd = a report, even = a question
priority: a low digit of 8 or A = a report, 9 = a question
```

Checksum: CRC-8, polynomial 1D, start FF, inverted at the end.

Senders: `10` engine, `28` brakes, `40` dash module, `42` rear module, `58` air bag, `60` cluster, `80` radio, `81` amplifier,
`86` keyless entry, `89` XM, `97` OnStar, `99` climate, `A0` to `A3` doors (LF, RF, LR, RR), `A4` driver switches,
`A6` memory seat, `C0` theft, `F1` scan tool.

## Values

`b` is the first data byte, `w` the first two together. All numbers are hexadecimal in the first column, decimal in the formulas.

| Function, sender, item | What | Formula |
|---|---|---|
| `1B 10 10` | Engine speed | w / 4 rpm |
| `29 10 02` | Speed | w / 128 km/h |
| `49 10 10` | Coolant | b - 40 °C |
| `0B 10 20` | Intake air | b - 40 °C |
| `3B 10 10` | Transmission | b - 40 °C |
| `4B 10 11` | Oil pressure | b x 4 kPa |
| `4B 10 14` | Oil life | b x 100 / 255 % |
| `83 10 12` | Fuel level | b x 100 / 255 % |
| `7B 10 06` | Distance counter | 4,000 counts a mile |
| `83 10 0A` | Fuel counter | 84,000 counts a gallon |
| `73 40 08` | Battery | w / 100 V |
| `83 60 07` | Economy now | 60,215 / w mpg, FFFF = standing |
| `83 60 03` | Average economy | 60,215 / w mpg |
| `EB 60 03` | Average speed | w / 128 km/h |
| `F3 99 10` | Outside, as the cluster shows it | b / 2 - 40 °C |
| `B3 99 20` | Outside, the sensor itself | b - 40 °C |
| `85 28 03` | Side g | b / 100, signed |
| `FF 40 06` | Key position | 07 = run |
| `CF A4 07` | Which driver | 1 or 2 |
| `E9 97 1B` | Satellite time from OnStar | year since 1980, month, day, hour, minute, second in BCD, UTC |

The two counters run over at 65,535. Their size was measured: the distance over 20 miles of driving, the fuel against the
cluster's own economy reading.

## On and off

For lamps, doors and buttons the top bit of the item says on (`81`) or off (`01`).

| Function, sender, item | What |
|---|---|
| `C7 A0..A3` | Doors LF, RF, LR, RR |
| `C7 42` | Trunk |
| `DB 40 01` | Headlamps |
| `DB 40 04` | Parking lamps |
| `DB 40 06` | High beams |
| `DB 40 09` | Fog lamps |
| `DF 40 11` | Dash lights; the data byte is the dimmer wheel |
| `DB 42 08` | Reverse |
| `33 28 22` | Brake pedal |

## Warnings

A module sends `EA`, itself, `A0` (on) or `20` (off), and the number of the warning, several times a second while it is on.
More than one module can send the same number, and they do not always agree: a warning is over when the last of them says so.

| Number | Text | Number | Text |
|---|---|---|---|
| 82 | Change engine oil | B8 | Service stability system |
| 83 | Oil pressure low - stop engine | C2 | Stability system engaged |
| 84 | Check oil level | C6 | Starting disabled - remove key |
| 85 | Engine overheated - stop engine | C7 | Service theft system |
| 8F | Service vehicle soon | C9 | Service steering system |
| 9B | Traction control off | CE | Headlamps suggested |
| 9D | Coolant hot - idle engine | D4 | Stability system ready |
| B3 | Battery saver active | E8 | Competitive driving mode |
| B4 | Engine hot - A/C off | ED | Stability system off |

Only numbers that were really seen on the bus are in this list. The car knows more of them. A number the launcher does not know still
shows, for example as "ENGINE MODULE WARNING 9C", so nothing the car says is lost. If you find out what one means, add it to
[`Warnings.java`](../src/ctsv/dash/Warnings.java).

`94` is the air bag lamp. It lights for a few seconds at every key-on, so it only counts as a warning when it stays.

## Asking

Most values are only sent when they change. To get one right away, ask for it: the function minus one, `F1` as the sender,
the same item, no data. Coolant is reported as `49 10 10`, so the question is `89 48 F1 10`. The questions the launcher asks, and every other message it may send, are in
[`Sender.java`](../src/ctsv/dash/Sender.java).

## Trouble codes and daytime running lights

These are the messages a Tech 2 uses.

| Message | What it does |
|---|---|
| `6C FE F1 19 1A FF 00` | Asks every module for its codes. Each one answers `6C F1`, itself, `59`, two bytes for the code and one for its state. `00 00` means no code |
| `6C 40 F1 14` | Clears the codes of one module, here `40`. It answers `54` when it's done, or `7F` when it refuses |
| `6C 40 F1 3C 80` | Reads the block with the daytime running lights setting. The answer is `6C F1 40 7C 80` and six bytes |
| `6C 40 F1 3B 80` and six bytes | Writes that block back |

The running lights are two bits in the fifth of the six bytes (`30`): `00` off, `10` Domestic, `20` Canadian. **Always read the block first,
change only those two bits, and read it back.** The other bytes hold other settings of the car.

How the launcher does it: [`Codes.java`](../src/ctsv/dash/Codes.java) and [`Drl.java`](../src/ctsv/dash/Drl.java).

## What is kept private

Two kinds of messages carry the car's position and its VIN. The launcher throws them away as they come in: they are never
shown, logged or recorded. If you make a recording with another tool, take them out before you share it: function `E9` from
`97` with items `18` to `1E` and the same with the top bit set, `98` to `9E` (only `1B` and `9B`, the time, may stay), and
function `FB` from `40` with items `02` to `05`. When in doubt, leave it out.
