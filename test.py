"""Tests the part of the launcher that talks to the car, on this computer: no car, no radio, no Android.

    python test.py                    everything that needs no recordings
    python test.py <folder> ...       and also plays recorded drives ("<ms> <frame>" on each line)

Time is simulated, so an hour of driving takes seconds.
"""
import glob
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "build", "test")
REAL = ["Signals", "Night", "Warnings", "CarState", "Sender", "BusAdapter", "BoxAdapter", "ObdLinkAdapter", "SerialPort", "UsbPort", "ZipSigned"]


def android_jar():
    home = os.path.expanduser("~")
    for sdk in (os.environ.get("ANDROID_HOME"), os.path.join(home, "AppData", "Local", "Android", "Sdk"),
                os.path.join(home, "Library", "Android", "sdk"), os.path.join(home, "Android", "Sdk")):
        jars = glob.glob(os.path.join(sdk or "", "platforms", "android-*", "android.jar"))
        if jars:
            return jars[-1]
    sys.exit("No Android SDK found: set ANDROID_HOME.")


shutil.rmtree(OUT, ignore_errors=True)
os.makedirs(OUT)
sources = [os.path.join(HERE, "src", "ctsv", "dash", n + ".java") for n in REAL]
for folder in ("fake", "src"):
    sources += glob.glob(os.path.join(HERE, "test", folder, "**", "*.java"), recursive=True)
jar = android_jar()
if subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", jar, "-d", OUT] + sources).returncode:
    sys.exit(1)
sys.exit(subprocess.run(["java", "-cp", OUT + os.pathsep + jar, "ctsv.dash.Tests"] + sys.argv[1:]).returncode)
