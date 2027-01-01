"""Run from the repository root with a JDK and json.jar."""
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from java_sources import APP, MAIN, TEST, discover


def translations(folder):
    tree = ET.parse(Path("boat/res", folder, "strings.xml"))
    return {s.attrib["name"]: s.text.strip('"') for s in tree.getroot() if s.tag == "string"}


def run(remote_args=None):
    production = discover(MAIN)
    tests = discover(TEST)
    zh, en = translations("values-zh"), translations("values")
    refs = set()
    for name, path in production.items():
        if name.startswith(APP + "."):
            refs.update(re.findall(r'Language.get\("([^"]+)"\)', path.read_text(encoding="utf-8")))
    assert refs <= zh.keys() and zh.keys() == en.keys(), (refs - zh.keys(), zh.keys() ^ en.keys())
    print("PASS bilingual resources", len(en), flush=True)
    remote = remote_args is not None
    suite = {name: path for name, path in tests.items()
             if (path.stem == "RemoteTest14" if remote else path.stem.endswith("Tests"))}
    if not suite:
        raise ValueError("No test classes discovered")
    with tempfile.TemporaryDirectory() as tmp:
        # Resolve text without Android. Let javac follow the actual package imports.
        lang = Path(tmp, "Language.java")
        cases = "".join('case "' + k + '": return ' + json.dumps(v.replace("\\n", "\n"), ensure_ascii=False)
                        + ';\n' for k, v in zh.items())
        lang.write_text("package "+APP+".app; public final class Language { public static String get(String s){switch(s){\n"
                        + cases + "default:throw new AssertionError(s);}}}", encoding="utf-8")
        cp = os.pathsep.join([tmp, "json.jar"] + (["xz14.jar"] if remote else []))
        subprocess.run(["javac", "-encoding", "UTF-8", "-cp", cp, "-sourcepath", os.pathsep.join([str(MAIN), "boat/boot"]),
                        "-d", tmp, lang, *suite.values()], check=True)
        for name, path in suite.items():
            if path.stem != "CatalogTests":
                subprocess.run(["java", "-cp", cp, name, *(remote_args or [])], check=True)


if __name__ == "__main__":
    run()
