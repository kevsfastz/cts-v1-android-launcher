"""Builds both apps with nothing but the Android SDK and a JDK: no Gradle, no downloads.

    python build.py             the launcher for the radio     build/radio/cts-v1-launcher-VERSION.apk
                                (ctsv-dash-private.apk when your private folder is in it)
    python build.py --public    the same without your private folder and settings: the one for others
    python build.py phone       the app for the phone          build/phone/ctsv-notify-VERSION.apk

Needs: Python 3.8+, JDK 17+, and from the Android SDK one build-tools and one platform (any recent version).
"""
import glob
import os
import re
import shutil
import subprocess
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "build")
MIN_SDK, TARGET_SDK = "26", "27"    # the radio runs Android 8.1; a newer target would forbid what a launcher needs


def settings():
    """The example's values, with your own on top. --public leaves your own out, except for the signing key and the SDK."""
    values = {}
    for name in ("config.example.properties", "config.properties"):
        path = os.path.join(HERE, name)
        if not os.path.exists(path):
            continue
        for line in open(path, encoding="utf-8"):
            line = line.strip()
            if line and not line.startswith("#"):
                key, _, value = line.partition("=")
                if name == "config.properties" and "--public" in sys.argv and not key.startswith(("key.", "sdk.")):
                    continue
                values[key.strip()] = value.strip()
    return values


CONFIG = settings()


def newest(folder, pattern):
    found = glob.glob(os.path.join(folder, pattern))
    # by number, so 36 comes after 9
    return max(found, key=lambda p: [int(n) if n.isdigit() else 0 for n in os.path.basename(p).replace("android-", "").split(".")], default=None)


def sdk():
    home = os.path.expanduser("~")
    for path in (CONFIG.get("sdk.dir"), os.environ.get("ANDROID_HOME"), os.path.join(home, "AppData", "Local", "Android", "Sdk"),
                 os.path.join(home, "Library", "Android", "sdk"), os.path.join(home, "Android", "Sdk")):
        if path and os.path.isdir(path):
            return path
    sys.exit("No Android SDK found. Put its folder in config.properties as sdk.dir.")


SDK = sdk()
TOOLS = newest(os.path.join(SDK, "build-tools"), "*") or sys.exit("The SDK has no build-tools.")
ANDROID_JAR = os.path.join(newest(os.path.join(SDK, "platforms"), "android-*") or sys.exit("The SDK has no platform."), "android.jar")


def tool(name):
    for ext in (".exe", ""):
        path = os.path.join(TOOLS, name + ext)
        if os.path.exists(path):
            return path
    sys.exit("missing in the SDK: " + name)


def run(what, args):
    print("  " + what)
    done = subprocess.run(args, capture_output=True, text=True)
    if done.returncode:
        print(done.stdout + done.stderr)
        sys.exit(what + " failed")


def java(jar, main):
    return ["java", "-cp", os.path.join(TOOLS, "lib", jar), main]


def folders():
    """This folder, and the private one on top of it."""
    private = CONFIG.get("private.dir")
    if private and "--public" not in sys.argv:
        private = os.path.normpath(os.path.join(HERE, private))
        if os.path.isdir(private):
            print("  with the private folder " + private)
            return [HERE, private]
    return [HERE]


def assets(where):
    """All assets in one folder; a private file replaces the public one of the same name."""
    merged = os.path.join(OUT, "assets")
    for folder in where:
        if os.path.isdir(os.path.join(folder, "assets")):
            shutil.copytree(os.path.join(folder, "assets"), merged, dirs_exist_ok=True)
    return merged


def config_class():
    actions = (CONFIG.get("map.actions") or "").split()
    fields = {"MAP_PACKAGE": CONFIG.get("map.package"), "MAP_ACTIVITY": CONFIG.get("map.activity"), "CAR_NAME": CONFIG.get("car.name"),
              "CAR_LINE": CONFIG.get("car.line"), "CAR_BADGE": CONFIG.get("car.badge"), "MUSIC_APPS": CONFIG.get("music.apps"), "REPO": CONFIG.get("repo"),
              "UPDATES": CONFIG.get("updates"), "CAR_TEST": CONFIG.get("car.test"), "WINDOWS_UNTRIED": CONFIG.get("windows.untried"),
              "REPORTS": CONFIG.get("reports"),
              "YOUTUBE_APPS": CONFIG.get("youtube.apps")}
    for i, name in enumerate(("MAP_COMMAND", "MAP_EVENT", "MAP_WARM")):
        fields[name] = actions[i] if i < len(actions) else ""
    folder = os.path.join(OUT, "gen", "ctsv", "dash")
    os.makedirs(folder)
    with open(os.path.join(folder, "Config.java"), "w", encoding="utf-8") as f:
        f.write("package ctsv.dash;\n\n/** Made by build.py from config.properties. */\nfinal class Config {\n")
        for name, value in fields.items():
            f.write('    static final String %s = "%s";\n' % (name, (value or "").replace("\\", "\\\\").replace('"', '\\"')))
        f.write("}\n")


def signing():
    store = CONFIG.get("key.store")
    if store and "--debug-key" not in sys.argv:
        store = os.path.normpath(os.path.join(HERE, os.path.expanduser(store)))
        return ["--ks", store, "--ks-pass", "pass:" + CONFIG["key.password"], "--ks-key-alias", CONFIG["key.alias"]]
    store = os.path.join(os.path.expanduser("~"), ".android", "debug.keystore")
    if not os.path.exists(store):
        os.makedirs(os.path.dirname(store), exist_ok=True)
        run("debug key", ["keytool", "-genkeypair", "-keystore", store, "-storepass", "android", "-keypass", "android", "-alias",
                          "androiddebugkey", "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000", "-dname", "CN=Android Debug,O=Android,C=US"])
    return ["--ks", store, "--ks-pass", "pass:android", "--ks-key-alias", "androiddebugkey"]


def compile_and_pack(sources, raw, apk, java_level, min_sdk):
    """Java to dex, into the package that aapt2 made, aligned and signed."""
    classes, dex, jar, aligned = (os.path.join(OUT, n) for n in ("classes", "dex", "classes.jar", "aligned.apk"))
    # in a file: Windows takes no command longer than 32,767 letters, and in a deep folder these are more
    names = os.path.join(OUT, "sources.txt")
    with open(names, "w", encoding="utf-8") as f:
        f.writelines('"%s"\n' % s.replace("\\", "/") for s in sources)
    run("java, %d files" % len(sources), ["javac", "--release", java_level, "-encoding", "UTF-8", "-nowarn", "-Xlint:-options",
                                          "-classpath", ANDROID_JAR, "-d", classes, "@" + names])
    with zipfile.ZipFile(jar, "w") as z:
        for path in glob.glob(os.path.join(classes, "**", "*.class"), recursive=True):
            z.write(path, os.path.relpath(path, classes).replace(os.sep, "/"))
    run("dex", java("d8.jar", "com.android.tools.r8.D8") + ["--release", "--lib", ANDROID_JAR, "--min-api", min_sdk, "--output", dex, jar])
    with zipfile.ZipFile(raw, "a", zipfile.ZIP_DEFLATED) as z:
        # without the time of the build, like everything else in there
        entry = zipfile.ZipInfo("classes.dex", (1980, 1, 1, 0, 0, 0))
        entry.compress_type = zipfile.ZIP_DEFLATED
        with open(os.path.join(dex, "classes.dex"), "rb") as f:
            z.writestr(entry, f.read())
    run("align", [tool("zipalign"), "-f", "-p", "4", raw, aligned])
    run("sign", java("apksigner.jar", "com.android.apksigner.ApkSignerTool") + ["sign", "--v1-signing-enabled", "false"] + signing() + ["--out", apk, aligned])
    print("%s, %.1f MB" % (apk, os.path.getsize(apk) / 1048576))


def version(manifest):
    with open(manifest, encoding="utf-8") as f:
        return re.search(r'versionName="([^"]+)"', f.read()).group(1)


def java_files(folder):
    return glob.glob(os.path.join(folder, "**", "*.java"), recursive=True)


def radio():
    where = folders()
    config_class()
    raw, res = os.path.join(OUT, "raw.apk"), os.path.join(OUT, "res.zip")
    run("resources", [tool("aapt2"), "compile", "--dir", os.path.join(HERE, "res"), "-o", res])
    run("manifest and assets", [tool("aapt2"), "link", "--manifest", os.path.join(HERE, "AndroidManifest.xml"), "-I", ANDROID_JAR,
                                "--min-sdk-version", MIN_SDK, "--target-sdk-version", TARGET_SDK, "-A", assets(where),
                                # a packed font is unpacked into memory once for every weight that is used, half a megabyte each time
                                "-0", "ttf",
                                "--rename-manifest-package", CONFIG["app.id"], "-o", raw, res])
    sources = java_files(os.path.join(OUT, "gen"))
    for folder in where:
        sources += java_files(os.path.join(folder, "src"))
    # with your own things in it, it gets a name of its own: that one is not for others
    name = "cts-v1-launcher-" + version(os.path.join(HERE, "AndroidManifest.xml")) + ".apk" if len(where) == 1 else "ctsv-dash-private.apk"
    compile_and_pack(sources, raw, os.path.join(OUT, name), "8", MIN_SDK)


def phone():
    here = os.path.join(HERE, "phone")
    raw, res = os.path.join(OUT, "raw.apk"), os.path.join(OUT, "res.zip")
    run("resources", [tool("aapt2"), "compile", "--dir", os.path.join(here, "res"), "-o", res])
    pictures, gen = os.path.join(OUT, "assets"), os.path.join(OUT, "gen")
    shutil.copytree(os.path.join(here, "assets"), pictures)
    # both apps have the same font
    shutil.copy(os.path.join(HERE, "assets", "saira.ttf"), pictures)
    run("manifest and assets", [tool("aapt2"), "link", "--manifest", os.path.join(here, "AndroidManifest.xml"), "-I", ANDROID_JAR, "-A", pictures,
                                "--java", gen, "-o", raw, res])
    compile_and_pack(java_files(os.path.join(here, "src")) + java_files(gen), raw, os.path.join(OUT, "ctsv-notify-" + version(os.path.join(here, "AndroidManifest.xml")) + ".apk"), "17", "34")


def main():
    global OUT
    phones = "phone" in sys.argv
    OUT = os.path.join(OUT, "phone" if phones else "radio")
    shutil.rmtree(OUT, ignore_errors=True)
    for sub in ("classes", "dex"):
        os.makedirs(os.path.join(OUT, sub))
    phone() if phones else radio()


main()
