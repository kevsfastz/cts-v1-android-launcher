"""Tests the part of the launcher that talks to the car, on this computer: no car, no radio, no Android.

    python test.py                    everything that needs no recordings
    python test.py <folder> ...       and also plays recorded drives ("<ms> <frame>" on each line)

Time is simulated, so an hour of driving takes seconds.
"""
import glob
import os
import re
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "build", "test")
REAL = ["Signals", "Night", "News", "CarMenu", "Scrub", "Warnings", "CarState", "Sender", "BusAdapter", "BoxAdapter", "ObdLinkAdapter", "SerialPort", "UsbPort", "ZipSigned"]


def android_jar():
    home = os.path.expanduser("~")
    for sdk in (os.environ.get("ANDROID_HOME"), os.path.join(home, "AppData", "Local", "Android", "Sdk"),
                os.path.join(home, "Library", "Android", "sdk"), os.path.join(home, "Android", "Sdk")):
        jars = glob.glob(os.path.join(sdk or "", "platforms", "android-*", "android.jar"))
        if jars:
            return jars[-1]
    sys.exit("No Android SDK found: set ANDROID_HOME.")


def colors():
    """Every color has a name, a size, a fingerprint and its small picture."""
    def words(name, field):
        text = open(os.path.join(HERE, "src", "ctsv", "dash", name + ".java"), encoding="utf-8").read()
        return [w.strip().strip('"') for w in re.search(field + r" = \{(.*?)\};", text, re.S).group(1).split(",")]
    keys = words("CarLook", "KEY")
    for name, field in (("CarLook", "NAME"), ("CarPacks", "SIZE"), ("CarPacks", "SHA256")):
        if len(words(name, field)) != len(keys):
            sys.exit("%s has %d of %s, there are %d colors" % (name, len(words(name, field)), field, len(keys)))
    for k in keys:
        if not os.path.exists(os.path.join(HERE, "assets", "car", (k or "black") + ".webp")):
            sys.exit("No small picture for " + k)


colors()
shutil.rmtree(OUT, ignore_errors=True)
os.makedirs(OUT)
sources = [os.path.join(HERE, "src", "ctsv", "dash", n + ".java") for n in REAL]
for folder in ("fake", "src"):
    sources += glob.glob(os.path.join(HERE, "test", folder, "**", "*.java"), recursive=True)
jar = android_jar()
if subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", jar, "-d", OUT] + sources).returncode:
    sys.exit(1)
sys.exit(subprocess.run(["java", "-cp", OUT + os.pathsep + jar, "ctsv.dash.Tests"] + sys.argv[1:]).returncode)
