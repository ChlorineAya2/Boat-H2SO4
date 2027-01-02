"""Export the source tree from the project root without local build products."""
import argparse
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

from java_sources import MAIN, TEST, components, discover


def sources():
    main = discover(MAIN)
    missing = set(components()) - main.keys()
    if missing:
        raise ValueError(f"Missing manifest classes: {missing}")
    files = set(main.values()) | set(discover(TEST).values())
    files.update(map(Path, [
        ".gitignore", "BUILD.md", "LICENSE", "README.md", "README.en.md",
        "README.vi.md", "CHANGELOG.vi.md",
        "components.json", "remoteTest14.py", "boat/AndroidManifest.xml",
        "boat/POJAV-LICENSE.txt", "boat/runtime-release.json",
    ]))
    for pattern in ("*.py", "*.ps1", "*.md"):
        files.update(Path("boat").glob(pattern))
    for folder, extensions in {
        "boat/art": {".java", ".png"}, "boat/boot": {".java"},
        "boat/extra": {".json"}, "boat/res": {".xml", ".png"},
        "licenses": {"", ".txt", ".rst"}, "lists": {".tsv"},
    }.items():
        files.update(p for p in Path(folder).rglob("*") if p.is_file() and p.suffix in extensions)
    for path in files:
        if not path.is_file() or path.resolve() != Path.cwd() / path:
            raise ValueError(f"Invalid source path: {path}")
    return sorted(files)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    output = parser.parse_args().output
    if output.suffix.lower() != ".zip":
        parser.error("Expected a .zip output path")
    paths = sources()
    with ZipFile(output, "x", ZIP_DEFLATED, compresslevel=8) as archive:
        for path in paths:
            archive.write(path, path.as_posix())
    print(f"Exported {len(paths)} files to {output}")
