"""Makes the book: what the car can be asked, what can be tested and what can be set, in our own words.

    python tools/book.py <folder>             makes assets/book.txt and src/ctsv/dash/BookSends.java
    python tools/book.py <folder> --list FILE writes every name by computer and group into FILE, to read it through

<folder> has the two lists that were read out of GM's scan tool: cts-v-2006.json and cts-v-2004-2005-engine.json. They are GM's
and stay outside this project. From there come only the questions, the bytes, the formulas and the units, and GM's short
name of a value as its technical name. Every other word is ours, from tools/book/*.txt.

It stops when a value, a test or an option of the lists is neither named nor left out with a reason, or a name has no value.
"""
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
WORDS = os.path.join(HERE, "book")
ALL = [2004, 2005, 2006, 2007]

# Where the lists could not name the bit: the self-tests of the engine are the public OBD number 41, byte and bit
SELF_TESTS = {"HO2S Heater Monitor Enabled This Ignition": (2, 0x40), "HO2S/O2S Monitor Enabled This Ignition": (2, 0x20),
              "EVAP Monitor Enabled This Ignition": (2, 0x04), "Catalyst Monitor Enabled This Ignition": (2, 0x01),
              "HO2S Heater Monitor Complete This Ignition": (3, 0x40), "HO2S/O2S Monitor Complete This Ignition": (3, 0x20),
              "EVAP Monitor Complete This Ignition": (3, 0x04), "Catalyst Monitor Complete This Ignition": (3, 0x01)}
# "curve" in the lists: the routine was run for all 256 bytes, it only looks at these bits
CURVES = {"DSP Selected": 0x3E, "Mirror Motor": 0xFC, "Memory Recall Switches": 0x7C}
# the exact number behind a rounded one
EXACT = {"0.392157": 100 / 255, "0.392": 100 / 255, "0.019608": 5 / 255, "0.0196": 5 / 255, "4.337255": 1106 / 255, "0.388235": 99 / 255,
         "0.249989": 0.25, "0.124987": 0.125, "0.099987": 0.1, "0.007797": 1 / 128, "0.007812": 1 / 128, "0.313725": 80 / 255,
         "0.333333": 1 / 3, "0.086275": 22 / 255, "0.172549": 44 / 255, "0.070588": 18 / 255, "0.368627": 94 / 255, "12.635294": 3222 / 255,
         "3.223529": 822 / 255, "0.0156": 1 / 64, "0.006104": 100 / 16384, "0.488273": 1000 / 2048, "0.588": 150 / 255}
# what the unit of the lists becomes. inHg and inH2O are only for the US: on metric units both are kPa, and that is what the car gives
UNITS = {"°C": "F", "kPa": "psi", "km/h": "mph", "km": "mi", "Liters": "gal", "N-m": "lb-ft", "Volts": "V", "amps": "A", "°/sec": "°/s", "RPM": "rpm",
         "Counts": "", "A/D": "", ": 1": ":1", "Hrs.": "h", "": ""}
KINDS = {"F": "ROUND", "psi": "ROUND", "inHg": "ROUND", "inH2O": "MIDDLE_BAR", "mph": "NUMBER", "V": "NUMBER", "mV": "GRAPH", "A": "NUMBER", "%": "BAR", "ms": "NUMBER", "rpm": "ROUND",
         "°": "MIDDLE_BAR", "°/s": "MIDDLE_BAR", "g": "MIDDLE_BAR", "": "COUNT"}
SCALES = {"%": (0, 100), "V": (0, 5), "mV": (0, 1100), "": (0, 255), "A": (0, 10), "ms": (0, 25), "h": (0, 1000), "time": (0, 3600), "W/m²": (0, 1200),
          "dBuV": (0, 100), "°": (-180, 180), "mA": (0, 255), ":1": (10, 20), "mi": (0, 1000)}
DIGITS = {"V": 2, "A": 1, "g": 2, "g/s": 1, "ms": 1, "gal": 1, "inHg": 1, "inH2O": 1, ":1": 1, "°": 1}
ALL_KINDS = ("SWITCH", "ROUND", "NUMBER", "BAR", "MIDDLE_BAR", "GRAPH", "COUNT", "WORD")

# the pages about the computer itself are the same everywhere
IDS = {"PROM ID": ("id_prom", "Program number"), "PROM ID 1": None, "PROM ID 2": ("id_prom2", "Program number 2"), "PROM ID 3": ("id_prom3", "Program number 3"),
       "ROM ID": None, "Calibration ID": ("id_cal", "Calibration number"), "Hardware ID": ("id_hard", "Hardware number"), "Software Level": ("id_soft", "Program version"),
       "Hardware Level": ("id_hard", "Hardware version"), "Year Module Built": ("id_year", "Year built"), "Julian Date of Build": ("id_day", "Day of the year built"),
       "8 Digit GM Part Number": ("id_part", "GM part number"), "End Model Part Number": None, "Manufacturing Site": ("id_site", "Plant it was built in"),
       "Manufacturing Shift Info.": ("id_shift", "Shift it was built in"), "Build Sequence Number": ("id_seq", "Number in the row it was built"),
       "Component Serial No. 8-11": ("id_serial", "Serial number, first part"), "Component Serial Number": ("id_serial", "Serial number"),
       "Component Serial No. 12": None, "Component Serial No. 13-16": ("id_serial2", "Serial number, second part"), "Component Serial No. 17-18": None,
       "Program Phase": ("id_phase", "Program phase"), "Software Release Level": ("id_soft", "Program version"), "Software": ("id_prom", "Program number"),
       "Drvr. Side Impact Sensor ID": ("id_crash_l", "Side crash sensor number, driver side"), "Psgr. Side Impact Sensor ID": ("id_crash_r", "Side crash sensor number, passenger side")}
NUMBER_ONLY = {"id_part": "dec", "id_prom": "hex", "id_prom2": "hex", "id_prom3": "hex", "id_cal": "hex", "id_hard": "hex", "id_soft": "hex", "id_site": "text",
               "id_shift": "text", "id_seq": "text", "id_serial": "text", "id_serial2": "text", "id_day": "text", "id_phase": "text", "id_crash_l": "text", "id_crash_r": "text"}


def stop(text):
    sys.exit("book: " + text)


def lines(name):
    for n, l in enumerate(open(os.path.join(WORDS, name), encoding="utf-8"), 1):
        l = l.rstrip("\n")
        if l.strip() and not l.startswith("#"):
            yield "%s line %d" % (name, n), l


def low(mask):
    return (mask & -mask).bit_length() - 1


class Raw:
    """One value of the lists: where it is in the answer and what is done with it."""

    def __init__(self, v, addr, ask, byte, years):
        self.gm, self.addr, self.ask, self.byte, self.years = v["name"], addr, ask, byte, years
        self.unit, self.formula, self.used, self.shown = v["unit"], v["formula"], False, v.get("seen")
        self.tried = v["status"].startswith(("answered", "proven", "matched", "checked"))
        self.proven = v["status"].startswith(("proven", "matched", "checked"))
        self.size, self.signed, self.mask, self.k, self.c, self.states = 1, False, 0, 1.0, 0.0, None
        self.read(v["formula"], v["states"])

    def read(self, f, states):
        words = {int(a): b for a, b in (states or {}).items() if a != "else"}
        other = (states or {}).get("else")
        if self.gm in SELF_TESTS:
            self.byte, self.mask = SELF_TESTS[self.gm]
            self.states = {0: words.get(0, other), 1: words.get(1, other)}
            return
        m = re.fullmatch(r"(not )?bit (\d) of A", f)
        if m:
            self.mask = 1 << int(m[2])
            at = lambda b: words.get(1 - b if m[1] else b, other)
            self.states = {0: at(0), 1: at(1)}
            return
        if f.startswith("bit 2 of A + 2 * (bit 3 of B)"):
            self.size, self.mask = 2, 0x0408
            self.states = {0: words[0], 128: words[1], 1: words[2], 129: words[3]}
            return
        m = re.fullmatch(r"\(A & 0x([0-9A-F]+)\) >> (\d)", f)
        if m:
            self.mask = int(m[1], 16)
            self.states = {(a << int(m[2])) >> low(self.mask): b for a, b in words.items() if ((a << int(m[2])) & ~self.mask) == 0}
            return
        m = re.match(r"table on A & 0x([0-9A-F]+):", f)
        if m or self.gm in CURVES and f.startswith("curve"):
            self.mask = int(m[1], 16) if m else CURVES[self.gm]
            self.states = {a >> low(self.mask): b for a, b in words.items() if a & ~self.mask == 0}
            return
        if f.startswith("curve") and self.gm == "Inside Air Temp.":
            # all 256 results of the routine: this line, cut to whole degrees
            self.k, self.c = 0.25, -6.5
            return
        m = re.fullmatch(r"\(A & 0x7F\) \* 7", f)
        if m:
            self.mask, self.k = 0x7F, 7.0
            return
        m = re.fullmatch(r"\(([AB])-128\) \* 0\.78125", f)
        if m:
            self.byte += "AB".index(m[1])
            self.k, self.c = 0.78125, -100.0
            return
        m = re.fullmatch(r"(signed )?(A|B|\(A\*256\+B\)|\(A\*65536\+B\*256\+C\)|\(A\.\.D\))(?: \* (-?[\d.]+))?(?: ?([+-][\d.]+))?", f)
        if m:
            self.size = {"A": 1, "B": 1, "(A*256+B)": 2, "(A*65536+B*256+C)": 3, "(A..D)": 4}[m[2]]
            self.byte += m[2] == "B"
            self.signed = bool(m[1])
            if m[3]:
                k = m[3].lstrip("-")
                self.k = EXACT.get(k, float(k)) * (-1 if m[3].startswith("-") else 1)
            self.c = float(m[4] or 0)
            if m[3] == "0.099987":
                self.c = -40.0
            if words and self.size == 1:
                self.mask, self.states = 0xFF, words
            return
        self.formula = None

    def key(self):
        return self.ask, self.byte, 0 if self.mask == 0xFF else self.mask


def sources(folder):
    raws, tests, options = [], [], []
    j = json.load(open(os.path.join(folder, "cts-v-2006.json"), encoding="utf-8"))
    for v in j["values"]:
        if v["address"] == "7E0":
            raws.append(Raw(v, "10", v["request"].replace(" ", ""), v["byte"], [2006, 2007]))
        else:
            raws.append(Raw(v, v["address"], v["request"][9:].replace(" ", ""), v["byte"] - 5, ALL))
    for t in j["tests"]:
        t["years"], t["addr"] = ([2006, 2007], "10") if t["address"] == "7E0" else (ALL, t["address"])
        tests.append(t)
    options = j["options"]
    j = json.load(open(os.path.join(folder, "cts-v-2004-2005-engine.json"), encoding="utf-8"))
    for v in j["values"]:
        ask = v["request"][9:].replace(" ", "")
        if not ask.endswith("01"):
            stop("no 01 at the end of " + v["request"])
        raws.append(Raw(v, "10", ask[:-2], v["byte"], [2004, 2005]))
    for t in j["tests"]:
        t["years"], t["addr"] = [2004, 2005], "10"
        tests.append(t)
    return raws, tests, options


def bare(message, addr):
    """What is behind the header of a message."""
    if not message:
        return None
    m = message.replace(" ", "")
    if m.startswith("6C" + addr + "F1"):
        m = m[6:]
    if not re.fullmatch(r"(AE|3B|20)([0-9A-F]{2})*", m):
        stop("not a message: " + message)
    return m


class Words:
    def __init__(self):
        self.sets, self.one = {}, {}
        for where, l in lines("words.txt"):
            if l.startswith(": "):
                name, _, rest = l[2:].partition(" | ")
                self.sets[name.strip()] = {int(a): b.strip().replace(" ~ ", "~") for a, b in (p.split("=", 1) for p in rest.split("; "))}
            else:
                gm, _, ours = l.partition(" = ")
                self.one[gm] = ours.replace(" ~ ", "~")

    def of(self, states, where):
        out = {}
        for a, b in states.items():
            if b is None or b == "N/A" or b == "":
                continue
            if b not in self.one and re.fullmatch(r"[\dA-F.]+", b):
                out[a] = b
            elif b not in self.one and re.match(r"(Fob|Level|Antenna) [\d.]+$", b):
                out[a] = b.replace("Fob", "Key fob")
            elif b not in self.one:
                stop("%s: no word of ours for %r" % (where, b))
            else:
                out[a] = self.one[b]
        return out


COUNTRIES = {"US": "United States", "USA": "United States", "U.K.": "United Kingdom", "UK": "United Kingdom", "Switz.": "Switzerland", "Gulf": "Gulf states", "Gulf States": "Gulf states",
             "Pacific": "Pacific rim", "Pacific Rim": "Pacific rim", "Equador": "Ecuador"}


def more(text):
    """The words at the end of a line: what stands alone, and what has a value."""
    text, _, note = text.partition("note:")
    alone, pairs = [], {}
    for w in text.split():
        if ":" in w:
            a, _, b = w.partition(":")
            pairs[a] = b
        elif w.startswith("="):
            pairs["="] = w[1:]
        else:
            alone.append(w)
    if note:
        pairs["note"] = note.strip()
    return alone, pairs


def spread(cells):
    """% a:word b:word | key key | id# | ... : the same line for several"""
    subs = [(s.split("=")[0], s.split("=")[1] if "=" in s else "") for s in cells[0].split()]
    for i, (s, tail) in enumerate(subs):
        a, _, w = s.partition(":")
        yield i, a, (w or a).replace("_", " "), tail.replace("_", " ")


def first_up(s):
    return s[:1].upper() + s[1:]


def years_of(text):
    return [int(y) for y in text.split(",")]


def number(x):
    s = "%.8g" % x
    return "0" if s == "-0" else s


class Value:
    pass


def values(raws, words):
    index = {}
    for r in raws:
        index.setdefault((r.addr, r.years[0]), {}).setdefault(r.key(), []).append(r)
    out, left = [], []
    for where, l in lines("values.txt"):
        if l.startswith("= "):
            head, _, label = l[2:].partition(" | ")
            head = head.split()
            addrs, years = [h for h in head if len(h) == 2], [int(h) for h in head if len(h) == 4]
            section_off = label.endswith(" nofit")
            labels = dict(zip(addrs, label.replace(" nofit", "").split(", ")))
            continue
        if l.startswith("- "):
            key, _, why = l[2:].partition(" ")
            hit = 0
            for r in raws:
                if r.addr in addrs and r.years[0] == years[0] and not r.used and (matches(r, key)):
                    r.used = True
                    hit += 1
                    left.append((r, why))
            if not hit:
                stop("%s: nothing to leave out" % where)
            continue
        cells = [c.strip() for c in l.lstrip("% ").split(" | ")] if l.startswith("% ") else [c.strip() for c in l.split(" | ")]
        many = []
        if l.startswith("% "):
            keys = cells[1].split()
            for i, a, w, _ in spread(cells):
                many.append([keys[i]] + [c.replace("#", a) for c in cells[2:3]] + [c.replace("#", w) for c in cells[3:]])
        else:
            many.append(cells)
        for one in many:
            one[-1] = one[-1].rstrip(" |")
            while len(one) < 5:
                one.append("")
            key, vid, name, group, rest = one
            alone, pairs = more(rest)
            for addr in addrs:
                if "only" in pairs and addr not in pairs["only"].split(","):
                    continue
                v = Value()
                v.addr, v.id = addr, addr.lower() + "." + vid
                v.name = first_up(name.replace("#", labels[addr])) if len(addrs) > 1 else first_up(name)
                v.group, v.where = group, where
                v.years = years_of(pairs["y"]) if "y" in pairs else years
                found = [r for r in index.get((addr, years[0]), {}).get(split_key(key)[:3], []) if not r.used or r.years[0] == years[0]]
                hint = split_key(key)[3]
                if hint:
                    found = [r for r in found if hinted(r, hint)]
                if "gm" in pairs:
                    if found:
                        stop("%s: %s is in the lists" % (where, key))
                    made = {"name": pairs["gm"].replace("_", " "), "unit": "", "formula": "A", "states": None, "status": "from the card"}
                    a, b, mask, _ = split_key(key)
                    r = Raw(made, addr, a, b, v.years)
                    r.mask = mask
                    r.tried = a == "1A6D"
                    f = pairs["f"]
                    if f.startswith("=") or f in words.sets:
                        r.mask, r.states = mask or 0xFF, {}
                        pairs["="] = f.lstrip("=")
                    elif f == "A*100/255":
                        r.k = 100 / 255
                    else:
                        stop(where + ": formula")
                    found = [r]
                if not found:
                    stop("%s: nothing at %s %s" % (where, addr, key))
                # the same bytes under several names: the one that was seen on the screen of the scan tool, else the first
                r = next((x for x in found if x.proven), found[0])
                for x in found:
                    x.used = True
                finish(v, r, alone, pairs, words, section_off)
                out.append(v)
    ids(raws, out, left)
    for r in raws:
        if not r.used:
            stop("neither named nor left out: %s %s byte %d mask %02X %s [%s]" % (r.addr, r.ask, r.byte, r.mask, r.gm, r.unit))
    return out, left


def split_key(key):
    key, _, hint = key.partition("~")
    key, _, mask = key.partition(":")
    ask, _, byte = key.partition(".")
    return ask, int(byte or 0), int(mask or "0", 16), hint


def hinted(r, hint):
    if hint == "raw":
        return r.states is None
    if hint in ("AM", "FM"):
        return r.gm.startswith(hint)
    return hint == r.unit or hint.replace("_", " ") in r.gm or (r.formula or "").endswith(hint) or ("0." + hint) in (r.formula or "")


def matches(r, key):
    ask, byte, mask, hint = split_key(key)
    if r.ask != ask or (hint and not hinted(r, hint)):
        return False
    # without a byte: everything that is left of this question
    return "." not in key and ":" not in key and not hint or (r.byte == byte and (not mask or r.mask == mask))


def finish(v, r, alone, pairs, words, section_off):
    v.raw, v.ask, v.gm = r, r.ask, re.sub(r"^\* | \(If Equipped\)$", "", r.gm)
    v.tried, v.sure = r.tried, "unsure" not in alone
    v.fitted = not section_off and "nofit" not in alone
    v.forgm = "forgm" in alone
    v.most, v.face, v.note = "most" in alone, pairs.get("face", "").replace("_", " "), pairs.get("note", "")
    v.bad, v.ff, v.early = pairs.get("bad", ""), "ff" in alone, pairs.get("early", "")
    v.shape, v.states = "", None
    k, c = r.k, r.c
    unit = UNITS.get(r.unit, r.unit)
    if "f" in pairs and "gm" not in pairs:
        f = pairs["f"]
        if f == "A/255":
            k, c = 1 / 255, 0
        elif f == "A*0.25-6.5":
            k, c = 0.25, -6.5
        elif f == "(A&3F)*-10+600":
            r.mask, r.states, k, c = 0x3F, None, -10, 600
        else:
            stop(v.where + ": formula")
    if "u" in pairs:
        unit = pairs["u"]
    if r.gm in ("Engine Run Time", "Engine Off Time"):
        unit = "time"
    if r.gm == "Ignition Off Time":
        unit, k = "time", 60
    if r.unit == "psi":
        # the car gives psi, the book counts pressures of the car in kPa like all others
        k *= 6.894757
    if r.unit == "mmHg":
        if unit != "inH2O":
            stop(v.where + ": mmHg is for nobody")
        k, c = k * 0.1333224, c * 0.1333224
    if unit in ("inHg", "inH2O") and r.unit not in ("kPa", "mmHg"):
        stop(v.where + ": no pressure")
    if r.states is not None:
        # of a set of ours only the words that GM's list has for this value
        v.states = {a: b for a, b in words.sets[pairs["="]].items() if a in r.states or not r.states} if "=" in pairs else words.of({a: COUNTRIES.get(b, b) for a, b in r.states.items()}, v.where) if group_words(r) else r.states
        if not group_words(r):
            v.states = {a: COUNTRIES.get(b, b) for a, b in r.states.items()}
        if not v.states:
            stop(v.where + ": no words")
        lit = sum(is_lit(s) for s in v.states.values())
        for s in v.states.values():
            if len(plain(s)) > 20 and not (0 < len(brief(s)) <= 20):
                stop("%s: %r needs a short word" % (v.where, plain(s)))
        v.kind = "SWITCH" if len(set(v.states.values())) == 2 and lit else "WORD"
        unit, k, c = "", 1, 0
    else:
        if "=" in pairs:
            stop(v.where + ": words for a number")
        if unit not in KINDS and unit not in SCALES and unit not in ("g/s", "Hz", "gal", "lb-ft"):
            stop("%s: unit %r" % (v.where, unit))
        v.kind = KINDS.get(unit, "NUMBER")
        if unit == "" and v.group in ("sound", "seat"):
            v.kind = "BAR"
    named = [a for a in alone if a in ALL_KINDS]
    if named:
        v.kind = named[0]
    for a in alone:
        if a not in ALL_KINDS + ("most", "nofit", "unsure", "ff", "forgm"):
            stop("%s: what is %r" % (v.where, a))
    v.unit, v.k, v.c = unit, k, c
    v.scale = tuple(float(x) for x in pairs["scale"].split(":")) if "scale" in pairs else SCALES.get(unit)
    if v.states is None and v.scale is None:
        stop("%s: no scale for %s" % (v.where, unit))
    v.normal = pairs["normal"].split(":") if "normal" in pairs else None
    v.digits = int(pairs.get("digits", 0 if v.states else 1 if v.id.split(".")[1].startswith("trim_") else
                             1 if unit == "V" and v.scale[1] > 5 else DIGITS.get(unit, 0)))
    if v.states is None and v.id.split(".")[1].startswith("o2a_"):
        v.digits = 2


def is_lit(s):
    return s.split("~")[0].endswith("*")


def plain(s):
    return s.split("~")[0].rstrip("*")


def brief(s):
    return s.split("~")[1] if "~" in s else plain(s)


def group_words(r):
    """countries and the like are names, not words we would say in another way"""
    return not re.search(r"Point of Sale|Region Code|Signal Strength", r.gm)


def ids(raws, out, left):
    """Part numbers and the like: the same for every computer."""
    names = {}
    for v in out:
        names[v.addr] = 1
    label = dict((a, b) for a, b in ((l.split(" | ")[0].split()[0], l.split(" | ")[1]) for _, l in lines("computers.txt") if re.match(r"[0-9A-F]{2} ", l)))
    have = set()
    for r in raws:
        if r.used or r.gm not in IDS:
            continue
        r.used = True
        if r.addr == "58" and r.ask in ("2A0101", "2A0102") and r.gm in ("PROM ID", "Calibration ID", "Psgr. Side Impact Sensor ID", "Drvr. Side Impact Sensor ID") and not (r.ask == "2A0101" and r.byte == 4):
            if not (r.ask == "2A0101" and "Impact" in r.gm):
                left.append((r, "is on no page of this car's airbag computer"))
                continue
        if IDS[r.gm] is None or r.gm.startswith("Component Serial No. 8-11") and r.addr == "58" or (r.addr, r.gm, IDS[r.gm][0]) in have or r.addr == "80" and r.ask == "2A0105" or r.addr == "80" and r.ask == "2A0104" and r.gm in ("Year Module Built", "Julian Date of Build") \
                or r.addr == "A6" and r.gm == "Calibration ID":
            left.append((r, "the same bytes under a second name, or the end of the number before it"))
            continue
        have.add((r.addr, r.gm, IDS[r.gm][0]))
        v = Value()
        v.addr, v.id, v.name = r.addr, r.addr.lower() + "." + IDS[r.gm][0], IDS[r.gm][1] + ", " + label[r.addr].lower().replace("onstar", "OnStar")
        v.group, v.where, v.years, v.raw, v.ask, v.gm = "id", "ids", ALL, r, r.ask, r.gm
        # the numbers of the crash sensors are on no page of this car's airbag computer
        v.tried, v.sure, v.fitted = r.tried, True, r.addr not in ("80", "87") and not IDS[r.gm][0].startswith("id_crash")
        v.early = ""
        v.most, v.face, v.note, v.bad, v.ff, v.normal, v.scale, v.digits, v.unit, v.k, v.c = False, "", "", "", False, None, None, 0, "", 1, 0
        v.kind, v.states = "WORD", None
        # with the part number, the serial number and the date somebody can order or compare a computer
        v.forgm = IDS[r.gm][0] not in ("id_part", "id_serial", "id_serial2", "id_year", "id_day")
        if IDS[r.gm][0] == "id_year":
            # a digit. GM's words begin at 1995, this car's computers are all from 2000 or later
            v.states = {i: str(2000 + i) for i in range(2, 10)}
            r.mask, v.shape = 0x0F, ""
        else:
            v.shape = NUMBER_ONLY[IDS[r.gm][0]]
            r.signed = False
            # GM cuts the serial number into pieces of four letters: 8 to 12 are in one answer, 13 to 18 in the next
            v.len = {"id_serial": 5 if r.addr != "58" else 4, "id_serial2": 6}.get(IDS[r.gm][0], r.size)
        out.append(v)


def sends(tests, vals):
    known = {(v.id, y) for v in vals for y in v.years}
    out, left, used = [], [], set()
    years = addrs = labels = None
    for where, l in lines("tests.txt"):
        if l.startswith("= "):
            head, _, label = l[2:].partition(" | ")
            head = head.split()
            addrs, years = [h for h in head if len(h) == 2], [int(h) for h in head if len(h) == 4]
            labels = dict(zip(addrs, label.split(", "))) if label else {}
            continue
        if l.startswith("- "):
            name, _, why = l[2:].partition(": ")
            hit = [i for i, t in enumerate(tests) if t["name"] == name]
            if not hit:
                stop(where + ": no such test")
            used.update(hit)
            left.append((name, why, len(hit)))
            continue
        cells = [c.strip() for c in (l[2:] if l.startswith("% ") else l).split(" | ")]
        cells[-1] = cells[-1].rstrip(" |")
        many = []
        if l.startswith("% "):
            for i, a, w, tail in spread(cells):
                many.append([cells[1].replace("#", w).replace("$", tail), cells[2].replace("#", a)] + [c.replace("#", w) for c in cells[3:6]]
                            + [cells[6].replace("#", a), cells[7].replace("$", tail) if len(cells) > 7 else ""])
        else:
            many.append(cells)
        for one in many:
            one[-1] = one[-1].rstrip(" |")
            while len(one) < 7:
                one.append("")
            gm, tid, name, does, most, watch, rest = one
            alone, pairs = more(rest)
            gm, _, way = gm.partition(" >")
            for addr in addrs:
                if "only" in pairs and addr not in pairs["only"].split(","):
                    continue
                ys = years_of(pairs["y"]) if "y" in pairs else years
                t = Value()
                t.addr, t.id, t.years, t.where = addr, addr.lower() + ".do." + tid, ys, where
                t.gm = pairs.get("gm", gm).replace("_", " ")
                t.name = first_up(name.replace("#", labels.get(addr, "")))
                t.does, t.most, t.flags = does, int(most), alone
                hit = [i for i, x in enumerate(tests) if x["name"] == gm and x["addr"] == addr and set(x["years"]) & set(ys)]
                src = tests[hit[0]] if hit else None
                used.update(hit)
                if "raw" in pairs:
                    on, off, back = pairs["raw"].split("/")
                    t.on, t.off, t.back = bare(on, addr), bare(off, addr), [bare(back, addr)] if back else []
                elif src:
                    on, off, back = bare(src["on"].replace("xx", "EF"), addr), bare(src["off"], addr), bare(src["give_back"], addr)
                    if way == "off":
                        on, off = off, None
                    elif way == "on":
                        off = None
                    if off in (on, back):
                        off = None
                    t.on, t.off, t.back = on, off, [back] if back else [off] if off else []
                    if off and not back:
                        t.off = None
                else:
                    stop("%s: no test %r on %s" % (where, gm, addr))
                if "EF" in re.findall("..", t.on):
                    # EF only holds the place of a level
                    if "level" not in pairs:
                        stop(where + ": which level")
                    b = re.findall("..", t.on)
                    b[b.index("EF")] = pairs["level"]
                    t.on = "".join(b)
                # what was taken in one packet is given back in the same one, and then the way GM does it
                if t.back and t.on.startswith("AE") and t.back[0].startswith("AE") and t.back[0][:4] != t.on[:4] and "once" not in alone:
                    t.back.insert(0, t.on[:4] + "0" * (len(t.back[0]) - 4))
                if not t.back and "once" not in alone:
                    stop(where + ": nothing takes it back")
                t.watch = [addr.lower() + "." + w for w in watch.split()]
                for w in t.watch:
                    for y in ys:
                        if (w, y) not in known:
                            stop("%s: %s is not a value of %d" % (where, w, y))
                t.fitted = "nofit" not in alone
                t.tried = bool(src) and src["status"].startswith("proven")
                for a in alone:
                    if a not in ("engineOff", "run", "standing", "once", "steps", "careful", "nofit", "forgm"):
                        stop("%s: what is %r" % (where, a))
                out.append(t)
    for i, t in enumerate(tests):
        if i not in used:
            stop("test neither named nor left out: %s %s" % (t["addr"], t["name"]))
    return out, left


def settings(options):
    out, left, used = [], [], set()
    leaf = lambda o: o["menu"]
    addrs = years = None
    for where, l in lines("options.txt"):
        if l.startswith("= "):
            head = l[2:].split()
            addrs, years = [h for h in head if len(h) == 2], [int(h) for h in head if len(h) == 4]
            continue
        if l.startswith("- "):
            name, _, why = l[2:].partition(": ")
            hit = [i for i, o in enumerate(options) if leaf(o).endswith(name)]
            if not hit:
                stop(where + ": no such option")
            for i in hit:
                used.update((i, c["name"]) for c in options[i]["choices"])
            left.append((name, why, len(hit)))
            continue
        cells = [c.strip() for c in l.split(" | ")]
        cells[-1] = cells[-1].rstrip(" |")
        while len(cells) < 6:
            cells.append("")
        menu, oid, name, does, choices, rest = cells
        alone, pairs = more(rest)
        menu, _, own = menu.partition(" / ")
        hit = [i for i, o in enumerate(options) if leaf(o).endswith(menu) and o["module"] == addrs[0]]
        if len(hit) != 1:
            stop("%s: %d options are called %r" % (where, len(hit), menu))
        src = options[hit[0]]
        o = Value()
        o.addr, o.id, o.gm, o.name, o.does = addrs[0], addrs[0].lower() + ".set." + oid, src["menu"].split(" > ")[-1] + (", " + own if own else ""), name, does
        o.years = years_of(pairs["y"]) if "y" in pairs else years
        if len(src["read"]) != 1 or len(src["write"]) != 1:
            stop(where + ": more than one block")
        o.ask, o.write = src["read"][0][9:].replace(" ", ""), src["write"][0][9:].replace(" ", "")
        if not (re.fullmatch("3C..", o.ask) and o.write == "3B" + o.ask[2:]):
            stop(where + ": blocks")
        o.mask, o.choices = [0] * 6, []
        for c in src["choices"]:
            if own and c["name"] != own:
                continue
            used.add((hit[0], c["name"]))
            bits = [0] * 6
            for n, mask, value in re.findall(r"byte (\d) mask ([0-9A-F]+) value ([0-9A-F]+)", c["bits"]):
                o.mask[int(n) - 1] |= int(mask, 16)
                bits[int(n) - 1] = int(value, 16)
            o.choices.append((c["name"], bits))
        if "=" in choices:
            ours = [p.split("=", 1) for p in choices.split("; ")]
            by = dict(o.choices)
            if sorted(a for a, _ in ours) != sorted(by):
                stop("%s: the choices are %s" % (where, sorted(by)))
            o.choices = [(b, by[a]) for a, b in ours]
        else:
            if len(o.choices) != 1:
                stop(where + ": not a switch")
            on, off = choices.split("/")
            bits = o.choices[0][1]
            o.choices = [(on, bits), (off, [m & ~b for m, b in zip(o.mask, bits)] if any(bits) is False else [0] * 6)]
        if len({tuple(b) for _, b in o.choices}) != len(o.choices):
            stop(where + ": two choices are the same")
        o.flags = alone
        for a in alone:
            if a not in ("careful", "nofit", "unsure"):
                stop("%s: what is %r" % (where, a))
        out.append(o)
    for i, o in enumerate(options):
        for c in o["choices"]:
            if (i, c["name"]) not in used:
                stop("option neither named nor left out: %s / %s" % (o["menu"], c["name"]))
    return out, left


def computers():
    comps, groups, limits = [], [], []
    for where, l in lines("computers.txt"):
        cells = [c.strip() for c in l.split("|")]
        if l.startswith("@ "):
            groups.append((cells[0][2:], cells[1]))
        elif l.startswith("! "):
            limits.append((cells[0][2:].split(), cells[1:5], cells[5]))
        else:
            head = cells[0].split()
            comps.append((head[0], [int(y) for y in head[1:]] or ALL, cells[1], cells[2], cells[3], "nofit" not in cells[4:]))
    return comps, groups, limits


def digits(years, of=ALL):
    return "" if years == of else "".join(str(y % 10) for y in years)


def write(vals, tests, opts, asset):
    comps, groups, limits = computers()
    o = ["# What the car can be asked, tested and set. Made by tools/book.py, the words are in tools/book.",
         "# G group  S words of a value  C computer and years, then its V values, T tests, O options"]
    o += ["G\t%s\t%s" % g for g in groups]
    codes = {g: 1 for g, _ in groups}
    sets = {}
    body = []
    by_limit = {i: (n, src) for ids_, n, src in limits for i in ids_}
    seen = set()
    for addr, years, name, gm, does, fitted in comps:
        body.append("\t".join(("C", "".join(str(y % 10) for y in years), addr, name, gm, does, "" if fitted else "n")))
        for v in sorted(vals, key=lambda v: v.forgm):
            if v.addr != addr or not set(v.years) & set(years):
                continue
            if v.group not in codes:
                stop("%s: no group %r" % (v.where, v.group))
            r = v.raw
            at = "%d" % r.byte
            if v.shape:
                at += {"dec": "d", "hex": "h", "text": "x"}[v.shape] + str(v.len)
            else:
                at += {1: "", 2: "w", 3: "t", 4: "q"}[r.size] + ("s" if r.signed else "") + ("&%X" % r.mask if r.mask else "")
            if v.states:
                text = "\t".join("%d=%s" % (a, b) for a, b in sorted(v.states.items()))
                how = "#%d" % sets.setdefault(text, len(sets))
            elif v.shape:
                how = ""
            else:
                how = number(v.k) + (("+" if v.c >= 0 else "") + number(v.c) if v.c else "")
            flags = ("m" if v.most else "") + ("" if v.fitted else "n") + ("" if v.sure else "u") + ("t" if v.tried else "") + ("f" if v.ff else "") + ("g" if v.forgm else "")
            x = []
            if v.face:
                x.append("f=" + v.face)
            if v.scale:
                x.append("s=%s:%s" % tuple(number(s) for s in v.scale))
            if v.digits:
                x.append("d=%d" % v.digits)
            if v.normal:
                x.append("r=" + ":".join(v.normal))
            if v.bad:
                x.append("b=" + v.bad)
            if v.early:
                x.append("e=" + v.early)
            if v.id in by_limit:
                n, src = by_limit[v.id]
                x.append("l=" + "|".join(n) + "|" + src)
                seen.add(v.id)
            if v.note:
                x.append("n=" + v.note)
            body.append("\t".join(["V", digits(v.years, years), v.id.split(".", 1)[1], v.ask, at, how, v.unit, v.name, "" if v.gm == v.name else v.gm, v.group, v.kind, flags] + x))
        for t in sorted(tests, key=lambda t: "forgm" in t.flags):
            if t.addr == addr and set(t.years) & set(years):
                flags = "".join({"engineOff": "e", "run": "r", "standing": "s", "once": "o", "steps": "p", "careful": "c", "nofit": "n", "forgm": "g"}[f] for f in t.flags) + ("t" if t.tried else "")
                body.append("\t".join(("T", digits(t.years, years), t.id.split(".do.")[1], t.name, t.gm, t.does, str(t.most), " ".join(w.split(".")[1] for w in t.watch), flags)))
        for p in opts:
            if p.addr == addr and set(p.years) & set(years):
                flags = "".join({"careful": "c", "nofit": "n", "unsure": "u"}[f] for f in p.flags)
                body.append("\t".join(("O", digits(p.years, years), p.id.split(".set.")[1], p.ask, p.name, p.gm, p.does, flags, "|".join(c for c, _ in p.choices))))
    for i in by_limit:
        if i not in seen:
            stop("limits for a value that is not there: " + i)
    o += ["S\t%d\t%s" % (n, t) for t, n in sets.items()]
    text = "\n".join(o + body) + "\n"
    with open(asset, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    return len(text.encode("utf-8"))


def java(tests, opts, path):
    o = ["package ctsv.dash;", "", "/**",
         " * Everything a test or an option of the book sends to the car: the only place it may come from. The words for it are in the asset,",
         " * the bytes are here, because nothing that is sent may come from a file. Made by tools/book.py out of GM's own messages.",
         " */", "final class BookSends {", "    private BookSends() {", "    }", "",
         "    /** years, computer, test, on, off or \"\", and what gives it back, in this order. Service first, then its bytes. */", "    static final String[][] TESTS = {"]
    q = lambda *a: "{" + ", ".join('"%s"' % x for x in a) + "}"
    o += ["            " + q("".join(str(y % 10) for y in t.years), t.addr, t.id.split(".do.")[1], t.on, t.off or "", *t.back) + "," for t in tests]
    o += ["    };", "", "    /** computer, option, the block that is written, which bits of its six bytes belong to the option, and the bits of each choice. */",
          "    static final String[][] OPTIONS = {"]
    h = lambda b: "".join("%02X" % x for x in b)
    o += ["            " + q(p.addr, p.id.split(".set.")[1], p.write, h(p.mask), *[h(b) for _, b in p.choices]) + "," for p in opts]
    o += ["    };", "}", ""]
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(o))


def reading_list(vals, tests, opts, left, path):
    comps, groups, _ = computers()
    title = dict(groups)
    order = [g for g, _ in groups]
    o = ["# The book, to read through (made by tools/book.py --list)", ""]
    for addr, years, name, gm, does, fitted in comps:
        o += ["## %s %s (%s)%s" % (name, "" if years == ALL else " and ".join(str(y) for y in years), gm, "" if fitted else ", not in this car"), does + ".", ""]
        mine = [v for v in vals if v.addr == addr and set(v.years) & set(years)]
        for g in order:
            l = sorted((v for v in mine if v.group == g), key=lambda v: v.forgm)
            if not l:
                continue
            o.append("**%s**" % title[g])
            for v in l:
                words = " / ".join(dict.fromkeys(plain(s) for s in v.states.values())) if v.states else v.unit.replace("F", "°F") if v.unit == "F" else v.unit
                tags = [t for t, on in (("most used", v.most), ("not fitted", not v.fitted), ("not certain", not v.sure), ("for GM", v.forgm), ("not asked on a car yet", not v.tried),
                                        ("only " + ", ".join(map(str, v.years)), v.years != years)) if on]
                o.append("- %s [%s] %s%s, %s, GM: %s%s" % (v.name, words[:160], v.kind.lower(), (" " + " ".join(["(" + "; ".join(tags) + ")"])) if tags else "", v.ask, v.gm, ". " + v.note if v.note else ""))
            o.append("")
        l = [t for t in tests if t.addr == addr and set(t.years) & set(years)]
        if l:
            o.append("**Tests**")
            o += ["- %s: %s (%d s%s%s) GM: %s" % (t.name, t.does, t.most, "".join(", " + f for f in t.flags), "" if t.tried else ", not tried yet", t.gm) for t in l] + [""]
        l = [p for p in opts if p.addr == addr and set(p.years) & set(years)]
        if l:
            o.append("**Options**")
            o += ["- %s: %s %s%s GM: %s" % (p.name, p.does, " / ".join(c for c, _ in p.choices), "".join(", " + f for f in p.flags), p.gm) for p in l] + [""]
    o += ["## Left out", ""]
    why = {}
    for r, w in left[0]:
        why.setdefault(w, []).append("%s %s" % (r.addr, r.gm))
    o += ["- %s: %s" % (w, ", ".join(dict.fromkeys(l))) for w, l in why.items()]
    o += ["- Test %s: %s" % (n, w) for n, w, _ in left[1]] + ["- Option %s: %s" % (n, w) for n, w, _ in left[2]]
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(o) + "\n")


def main(a):
    if not a:
        sys.exit(__doc__)
    raws, tests, options = sources(a[0])
    vals, left_v = values(raws, Words())
    does, left_t = sends(tests, vals)
    opts, left_o = settings(options)
    for y in ALL:
        for what, l in (("id", vals), ("id", does), ("id", opts), ("name", vals)):
            seen = {}
            for v in l:
                if y in v.years:
                    x = getattr(v, what)
                    if x in seen:
                        stop("%d: %r twice, %s and %s" % (y, x, seen[x], getattr(v, "where", "")))
                    seen[x] = getattr(v, "where", "")
    root = os.path.dirname(HERE)
    size = write(vals, does, opts, os.path.join(root, "assets", "book.txt"))
    java(does, opts, os.path.join(root, "src", "ctsv", "dash", "BookSends.java"))
    for y in ALL:
        n = [v for v in vals if y in v.years]
        print("%d: %d values, %d fitted, %d most used, %d tests, %d options" % (y, len(n), sum(v.fitted for v in n), sum(v.most for v in n), sum(y in t.years for t in does), sum(y in p.years for p in opts)))
    print("left out: %d values, %d tests, %d options; %d bytes" % (len(left_v), sum(n for _, _, n in left_t), sum(n for _, _, n in left_o), size))
    if "--list" in a:
        reading_list(vals, does, opts, (left_v, left_t, left_o), a[a.index("--list") + 1])


if __name__ == "__main__":
    main(sys.argv[1:])
