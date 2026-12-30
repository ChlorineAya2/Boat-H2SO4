"""Discover packaged sources and compile into a clean staging tree for every build."""
from pathlib import Path
import os
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile

MAIN = Path("boat/src/main/java")
TEST = Path("boat/src/test/java")
APP = "org.mcpel.launcher.h2so4"


def discover(root):
    units = {}
    for path in sorted(root.rglob("*.java")):
        parts = path.relative_to(root).with_suffix("").parts
        match = re.search(r"(?m)^\s*package\s+([\w.]+)\s*;", path.read_text(encoding="utf-8"))
        if not match or match[1] != ".".join(parts[:-1]):
            raise ValueError(f"Java package does not match source folder: {path}")
        units[".".join(parts)] = path
    if not units:
        raise ValueError(f"No Java sources in {root}")
    return units


def components():
    manifest = ET.parse("boat/AndroidManifest.xml").getroot()
    if manifest.get("package") != APP:
        raise ValueError("Application ID mismatch")
    for element in manifest.iter():
        if element.tag in {"application", "activity", "service", "provider", "receiver"}:
            name = element.get("{http://schemas.android.com/apk/res/android}name")
            if name:
                yield APP + name if name.startswith(".") else name


def compile_app():
    units = discover(MAIN)
    entrypoints = set(components())
    if entrypoints - units.keys():
        raise ValueError(f"Missing manifest classes: {entrypoints - units.keys()}")
    with tempfile.TemporaryDirectory() as temp:
        classes = Path(temp, "classes")
        classes.mkdir()
        # Relative paths in an argument file also work in deep Windows workspaces.
        args = Path(temp, "sources.txt")
        args.write_text("".join(f'"{p.as_posix()}"\n' for p in units.values()), encoding="utf-8")
        cp = os.pathsep.join(["android-36/android.jar", "xz14.jar"])
        subprocess.run(["javac", "-encoding", "UTF-8", "-source", "11", "-target", "11",
                        "-Xlint:-options", "-cp", cp, "-d", classes, "@"+str(args)], check=True)
        subprocess.run(["jar", "cf", "boat-code.jar", "-C", classes, "."], check=True)
    with zipfile.ZipFile("boat-code.jar") as jar:
        for name in entrypoints:
            jar.getinfo(name.replace(".", "/") + ".class")
    print(f"Compiled {len(units)} Java sources and verified {len(entrypoints)} manifest components")


if __name__ == "__main__":
    compile_app()
