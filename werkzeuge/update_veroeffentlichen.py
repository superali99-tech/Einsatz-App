#!/usr/bin/env python3
"""Legt eine neue Version in den Ordner „updates“ – von dort holt sich die App ihre Updates.

    python3 werkzeuge/update_veroeffentlichen.py --apk dist/Einsatz-App-1.4.0.apk
    python3 werkzeuge/update_veroeffentlichen.py --ipa dist/Einsatz-App-1.4.0.ipa

Das Skript kopiert die Datei nach updates/, entfernt ältere Dateien derselben Art, trägt Version,
Prüfsumme, Größe und die Neuerungen (aus shared/…/data/Neuigkeiten.kt) in updates/neueste.json ein
und schreibt updates/README.md (die Seite, die man im Browser sieht). Der Eintrag des anderen
Geräts bleibt, wie er ist. Danach committen und pushen – die Apps finden die neue Version kurz darauf
(GitHub liefert die Dateien bis zu fünf Minuten aus dem Zwischenspeicher).

Es nutzt nur die Python-Standardbibliothek. Für die Versionsnummer einer APK wird aapt2 aus dem
Android-SDK verwendet (ANDROID_HOME); ohne aapt2 gelten die Werte aus app/build.gradle.kts.
"""

from __future__ import annotations

import argparse
import glob
import hashlib
import json
import os
import plistlib
import re
import shutil
import subprocess
import sys
import zipfile

WURZEL = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ORDNER = os.path.join(WURZEL, "updates")
MANIFEST = os.path.join(ORDNER, "neueste.json")
NEUIGKEITEN = os.path.join(WURZEL, "shared/src/commonMain/kotlin/de/firstresponder/einsatzstatistik/data/Neuigkeiten.kt")
GRADLE = os.path.join(WURZEL, "app/build.gradle.kts")
PAKET = "de.firstresponder.einsatzstatistik"


def fehler(text: str) -> None:
    print("Fehler: " + text, file=sys.stderr)
    sys.exit(1)


def repo() -> str:
    m = re.search(r'UPDATE_REPO",\s*"\\"([^"\\]+)\\""', open(GRADLE, encoding="utf-8").read())
    if not m:
        fehler("UPDATE_REPO nicht in app/build.gradle.kts gefunden")
    return m.group(1)


def pruefsumme(pfad: str) -> str:
    h = hashlib.sha256()
    with open(pfad, "rb") as f:
        for block in iter(lambda: f.read(1 << 16), b""):
            h.update(block)
    return h.hexdigest()


def aapt2() -> str | None:
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk:
        return None
    kandidaten = sorted(glob.glob(os.path.join(sdk, "build-tools", "*", "aapt2")))
    return kandidaten[-1] if kandidaten else None


def apk_version(pfad: str) -> tuple[str, int]:
    werkzeug = aapt2()
    if werkzeug:
        aus = subprocess.run([werkzeug, "dump", "badging", pfad], capture_output=True, text=True, check=True).stdout
        m = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", aus)
        if not m:
            fehler("aapt2 konnte die APK nicht lesen")
        if m.group(1) != PAKET:
            fehler(f"Die APK gehört zu {m.group(1)}, nicht zu {PAKET}")
        return m.group(3), int(m.group(2))
    print("Hinweis: aapt2 nicht gefunden – Version aus app/build.gradle.kts", file=sys.stderr)
    text = open(GRADLE, encoding="utf-8").read()
    name = re.search(r'versionName = "([^"]+)"', text).group(1)
    nummer = int(re.search(r"versionCode = (\d+)", text).group(1))
    return name, nummer


def ipa_version(pfad: str) -> tuple[str, int]:
    with zipfile.ZipFile(pfad) as z:
        namen = [n for n in z.namelist() if re.fullmatch(r"Payload/[^/]+\.app/Info\.plist", n)]
        if not namen:
            fehler("In der .ipa fehlt Payload/…app/Info.plist")
        info = plistlib.loads(z.read(namen[0]))
    if info.get("CFBundleIdentifier") != PAKET:
        fehler(f"Die .ipa gehört zu {info.get('CFBundleIdentifier')}, nicht zu {PAKET}")
    return str(info["CFBundleShortVersionString"]), int(info.get("CFBundleVersion", "0"))


def kotlin_texte(block: str) -> list[str]:
    """Die Einträge einer Kotlin-Liste aus Textbausteinen ("…" + "…", "…")."""
    eintraege, aktuell, i, im_text, teil = [], [], 0, False, []
    while i < len(block):
        c = block[i]
        if im_text:
            if c == "\\" and i + 1 < len(block):
                teil.append(block[i + 1])
                i += 2
                continue
            if c == '"':
                im_text = False
                aktuell.append("".join(teil))
                teil = []
            else:
                teil.append(c)
        elif c == '"':
            im_text = True
        elif c == ",":
            if aktuell:
                eintraege.append("".join(aktuell))
            aktuell = []
        i += 1
    if aktuell:
        eintraege.append("".join(aktuell))
    return eintraege


def neuerungen(version: str) -> list[str]:
    text = open(NEUIGKEITEN, encoding="utf-8").read()
    m = re.search(r'Neuigkeit\(\s*"' + re.escape(version) + r'",\s*listOf\((.*?)\),\s*\)', text, re.S)
    if not m:
        fehler(f"In Neuigkeiten.kt fehlt der Eintrag für {version}")
    return kotlin_texte(m.group(1))


def uebernehmen(quelle: str, endung: str, version: str) -> tuple[str, str, int]:
    os.makedirs(ORDNER, exist_ok=True)
    name = f"Einsatz-App-{version}{endung}"
    for alt in glob.glob(os.path.join(ORDNER, "*" + endung)):
        if os.path.basename(alt) != name:
            os.remove(alt)
    ziel = os.path.join(ORDNER, name)
    if os.path.abspath(quelle) != os.path.abspath(ziel):
        shutil.copyfile(quelle, ziel)
    return name, pruefsumme(ziel), os.path.getsize(ziel)


def seite_schreiben(manifest: dict, projekt: str) -> None:
    zeilen = ["# Einsatz-App – neueste Version", ""]
    a, i = manifest.get("android"), manifest.get("iphone")
    if a:
        zeilen += [
            f"**Android:** [{a['datei']}]({a['datei']}) – Version {a['version']}",
            "",
            "Auf dem Handy öffnen, oben rechts „Herunterladen“ (bzw. „Download raw file“) und die Datei antippen. "
            "Wer die App schon hat, muss nichts tun: Sie aktualisiert sich selbst.",
            "",
        ]
    if i:
        zeilen += [
            f"**iPhone:** [{i['datei']}]({i['datei']}) – Version {i['version']}",
            "",
            "Am Computer herunterladen und mit Sideloadly auf das iPhone bringen (Anleitung im "
            f"[README](https://github.com/{projekt}#installation-auf-dem-iphone-ohne-apple-entwicklerkonto)).",
            "",
        ]
    eintrag = a or i
    if eintrag and eintrag.get("neuerungen"):
        zeilen += [f"## Neu in Version {eintrag['version']}", ""] + [f"- {p}" for p in eintrag["neuerungen"]] + [""]
    zeilen += [
        "Die Datei `neueste.json` lesen die Apps bei der Update-Suche. Deine Einsatzdaten bleiben bei jedem "
        "Update erhalten.",
        "",
    ]
    with open(os.path.join(ORDNER, "README.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(zeilen))


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--apk", help="neue Android-Datei (.apk)")
    p.add_argument("--ipa", help="neue iPhone-Datei (.ipa)")
    args = p.parse_args()
    if not args.apk and not args.ipa:
        p.error("--apk oder --ipa angeben")

    projekt = repo()
    manifest = {}
    if os.path.exists(MANIFEST):
        manifest = json.load(open(MANIFEST, encoding="utf-8"))
    manifest["format"] = 1
    manifest["seite"] = f"https://github.com/{projekt}/tree/HEAD/updates"

    if args.apk:
        version, nummer = apk_version(args.apk)
        datei, summe, groesse = uebernehmen(args.apk, ".apk", version)
        manifest["android"] = {
            "version": version,
            "versionsnummer": nummer,
            "titel": f"Version {version}",
            "neuerungen": neuerungen(version),
            "datei": datei,
            "sha256": summe,
            "groesse": groesse,
        }
        print(f"Android {version} ({nummer}): {datei}, {groesse} Bytes, sha256 {summe}")
    if args.ipa:
        version, nummer = ipa_version(args.ipa)
        datei, summe, groesse = uebernehmen(args.ipa, ".ipa", version)
        manifest["iphone"] = {
            "version": version,
            "versionsnummer": nummer,
            "titel": f"Version {version}",
            "neuerungen": neuerungen(version),
            "datei": datei,
            "sha256": summe,
            "groesse": groesse,
        }
        print(f"iPhone {version} ({nummer}): {datei}, {groesse} Bytes")

    reihenfolge = ["format", "seite", "android", "iphone"]
    geordnet = {k: manifest[k] for k in reihenfolge if k in manifest}
    with open(MANIFEST, "w", encoding="utf-8") as f:
        json.dump(geordnet, f, ensure_ascii=False, indent=2)
        f.write("\n")
    seite_schreiben(geordnet, projekt)
    print(f"Geschrieben: {os.path.relpath(MANIFEST, WURZEL)} – jetzt committen und pushen.")


if __name__ == "__main__":
    main()
