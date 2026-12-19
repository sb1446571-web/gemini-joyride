#!/usr/bin/env python3
"""Static verification that can actually run on this phone (no Gradle required).

Checks module wiring, manifest component/class references, resource references,
permission declarations and obvious credential leaks. It is NOT a compiler and
does not claim that Kotlin compiles.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
issues: list[str] = []
checks: list[str] = []


def check(condition: bool, label: str, detail: str = "") -> None:
    if condition:
        checks.append(label)
    else:
        issues.append(f"{label}{': ' + detail if detail else ''}")


settings = (ROOT / "settings.gradle.kts").read_text()
modules = re.findall(r'"(:[\w-]+)"', settings)
check(bool(modules), "modules declared in settings.gradle.kts")
for mod in modules:
    path = ROOT / mod.lstrip(":") / "build.gradle.kts"
    check(path.is_file(), f"module {mod} has build.gradle.kts", str(path))

for build in ROOT.glob("*/build.gradle.kts"):
    text = build.read_text()
    mod = ":" + build.parent.name
    check(mod in modules, f"{mod} is included in settings.gradle.kts")
    check("com.android.application" in text or "com.android.library" in text,
          f"{mod} applies Android plugin")
    check("org.jetbrains.kotlin.android" not in text,
          f"{mod} uses AGP built-in Kotlin (no legacy kotlin-android plugin)")
    check("kotlinOptions {" not in text, f"{mod} has no legacy kotlinOptions DSL")
    check("compileSdk = 37" in text, f"{mod} compiles against SDK 37")
    check("minSdk = 33" in text, f"{mod} has minSdk 33")
    for dep in re.findall(r'project\("(:[^"]+)"\)', text):
        check(dep in modules, f"{mod} depends on existing module {dep}")

# Manifest is well-formed XML and every declared class exists in Kotlin sources.
manifest_path = ROOT / "app/src/main/AndroidManifest.xml"
try:
    tree = ET.parse(manifest_path)
    root = tree.getroot()
    check(True, "AndroidManifest.xml is well-formed XML")
except ET.ParseError as exc:
    check(False, "AndroidManifest.xml is well-formed XML", str(exc))
    root = None

android_ns = "{http://schemas.android.com/apk/res/android}"
if root is not None:
    application = root.find("application")
    check(application is not None, "manifest declares <application>")
    if application is not None:
        check(application.get(android_ns + "name") == ".GeminiJoyrideApp",
              "Application class declared")
        check(application.get(android_ns + "allowBackup") == "false",
              "allowBackup=false")
        classes = []
        for tag in ("activity", "service", "receiver"):
            for element in application.findall(tag):
                name = element.get(android_ns + "name")
                if name:
                    classes.append(name)
        for alias in application.findall("activity-alias"):
            # An alias name is not a Kotlin class; only its target is.
            name = alias.get(android_ns + "targetActivity")
            if name:
                classes.append(name)
        for name in classes:
            simple = name.split(".")[-1]
            if "$" in simple:
                outer, inner = simple.split("$", 1)
                found = list(ROOT.glob(f"*/src/main/**/{outer}.kt"))
                check(
                    any(f"class {inner}" in f.read_text() for f in found),
                    f"nested manifest class {name} exists in source",
                )
            else:
                found = list(ROOT.glob(f"*/src/main/**/{simple}.kt"))
                check(bool(found), f"manifest class {name} exists in source", name)

    permissions = {p.get(android_ns + "name") for p in root.findall("uses-permission")}
    for needed in (
        "android.permission.INTERNET",
        "android.permission.RECORD_AUDIO",
        "android.permission.FOREGROUND_SERVICE",
        "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION",
        "android.permission.FOREGROUND_SERVICE_MICROPHONE",
    ):
        check(needed in permissions, f"permission declared: {needed}")

    services = application.findall("service") if application is not None else []
    fgs = [s.get(android_ns + "foregroundServiceType") for s in services]
    check(any(t and "mediaProjection" in t and "microphone" in t for t in fgs),
          "foreground service type mediaProjection|microphone")
    check(any(s.get(android_ns + "permission") == "android.permission.BIND_ACCESSIBILITY_SERVICE"
              for s in services), "accessibility service is system-bound")
    check(any(s.get(android_ns + "permission") == "android.permission.BIND_QUICK_SETTINGS_TILE"
              for s in services), "tile service is system-bound")

# All XML resource files parse, and @xml/@layout/@drawable/@string refs resolve.
for xml in list(ROOT.glob("app/src/main/res/**/*.xml")) + \
           list(ROOT.glob("session/src/main/res/**/*.xml")):
    try:
        ET.parse(xml)
        checks.append(f"valid XML: {xml.relative_to(ROOT)}")
    except ET.ParseError as exc:
        issues.append(f"invalid XML: {xml.relative_to(ROOT)}: {exc}")

for ref_type, folder in (("xml", "xml"), ("layout", "layout"), ("drawable", "drawable")):
    pattern = rf'@{ref_type}/([\w_]+)'
    refs = set()
    for path in ROOT.glob("**/*"):
        if path.suffix in (".kt", ".xml") and path.is_file():
            refs |= set(re.findall(pattern, path.read_text()))
    for name in refs:
        found = list(ROOT.glob(f"*/src/main/res/{folder}/{name}.*"))
        check(bool(found), f"@{ref_type}/{name} resolves")

# No credentials in source.
secret_pattern = re.compile(r"AIza[0-9A-Za-z_-]{20,}|sk-[A-Za-z0-9]{20,}")
for path in ROOT.glob("**/*"):
    if path.suffix in (".kt", ".xml", ".kts", ".properties") and path.is_file():
        if secret_pattern.search(path.read_text()):
            issues.append(f"possible hardcoded credential in {path.relative_to(ROOT)}")
check(not any("credential" in i for i in issues), "no hardcoded credentials")

print(f"PASS: {len(checks)} checks")
for issue in issues:
    print("FAIL:", issue)
print(f"RESULT: {len(checks)} passed, {len(issues)} failed")
sys.exit(1 if issues else 0)
