#!/usr/bin/env python3
"""Copies the Dart UI and Android native code into a fresh Flutter project.

Usage:
  flutter create --org com.internal --project-name appprivacy --platforms android appprivacy
  python3 setup_android.py appprivacy
"""
import pathlib
import re
import shutil
import sys

PKG = "com.internal.appprivacy"

if len(sys.argv) != 2:
    sys.exit(__doc__)

here = pathlib.Path(__file__).resolve().parent
proj = pathlib.Path(sys.argv[1]).resolve()
main = proj / "android/app/src/main"
if not main.exists():
    sys.exit(f"{proj} is not a Flutter project with an android folder.")

# 1) Dart UI
shutil.copy(here / "lib/main.dart", proj / "lib/main.dart")

# 2) Kotlin (replaces the generated MainActivity)
kdir = main / "kotlin" / pathlib.Path(*PKG.split("."))
kdir.mkdir(parents=True, exist_ok=True)
for f in (here / "android_native/kotlin").glob("*.kt"):
    shutil.copy(f, kdir / f.name)
for stale in main.glob("java/**/MainActivity.java"):
    stale.unlink()

# 3) Manifest: permissions, package visibility, watcher service, boot receiver
mf = main / "AndroidManifest.xml"
text = mf.read_text()
if "WatchService" not in text:
    if "xmlns:tools" not in text:
        text = text.replace(
            "<manifest ", '<manifest xmlns:tools="http://schemas.android.com/tools" ', 1
        )
    perms = (
        '<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS"\n'
        '        tools:ignore="ProtectedPermissions"/>\n'
        '    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW"/>\n'
        '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>\n'
        '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE"/>\n'
        '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>\n'
        '    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>\n\n'
        "    <queries>\n"
        "        <intent>\n"
        '            <action android:name="android.intent.action.MAIN"/>\n'
        '            <category android:name="android.intent.category.LAUNCHER"/>\n'
        "        </intent>\n"
        "    </queries>\n\n    "
    )
    components = (
        "\n        <service\n"
        '            android:name=".WatchService"\n'
        '            android:exported="false"\n'
        '            android:foregroundServiceType="specialUse">\n'
        '            <property\n'
        '                android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"\n'
        '                android:value="Blurs apps the user chose while they are open"/>\n'
        "        </service>\n\n"
        '        <receiver android:name=".BootReceiver" android:exported="false">\n'
        "            <intent-filter>\n"
        '                <action android:name="android.intent.action.BOOT_COMPLETED"/>\n'
        "            </intent-filter>\n"
        "        </receiver>\n    "
    )
    text = text.replace("<application", perms + "<application", 1)
    text = text.replace("</application>", components + "</application>", 1)
    mf.write_text(text)

# 4) minSdk 26 (needed for the overlay window type)
for name in ("build.gradle.kts", "build.gradle"):
    g = proj / "android/app" / name
    if g.exists():
        s = g.read_text()
        s2 = re.sub(r"minSdk(Version)?\s*=?\s*flutter\.minSdkVersion", lambda m: f"minSdk{m.group(1) or ''} = 26" if name.endswith("kts") else f"minSdkVersion 26", s)
        g.write_text(s2)

print("Done. Now run:  cd", proj, " && flutter run")
