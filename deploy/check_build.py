"""Check Gradle output and, for a published stable release, its exact tag."""

import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

from deploy.receiver import VERSION, digest, pack_hash, require, unpack


def check_release(event, version):
    release = event.get("release")
    if not release or release["draft"] or release["prerelease"]:
        return
    require(
        event["action"] == "published" and release["tag_name"] == version,
        "The stable release tag must match the plugin version (X.Y.Z).",
    )


def check_build(root, event):
    libs = root / "build/libs"
    dists = root / "build/distributions"
    jars = list(libs.glob("*.jar"))
    require(len(jars) == 1, "Expected one plugin JAR. Run a clean build.")
    match = re.fullmatch(rf"AugmentBrawl-({VERSION})\.jar", jars[0].name, re.ASCII)
    require(match, "Unexpected plugin filename.")
    version = match[1]
    jar = jars[0].read_bytes()
    pack = unpack(jar, version, allow_legacy=False)
    require(pack == (dists / f"AugmentBrawl-Icons-{version}.zip").read_bytes(), "Pack mismatch.")
    with ZipFile(dists / f"AugmentBrawl-Source-{version}.zip") as source:
        for name in (
            "gradlew",
            "gradle/wrapper/gradle-wrapper.jar",
            "build.gradle",
            "src/main/resources/plugin.yml",
            "tools/Reference.java",
            "tools/reference-en.txt",
            "README.md",
            "README.ko.md",
            "docs/ko/README.md",
            "docs/ko/reference.md",
            "docs/README.md",
            "docs/reference.md",
            "docs/patches.md",
        ):
            require(
                source.read("AugmentBrawl/" + name) == (root / name).read_bytes(),
                "Source mismatch.",
            )
    check_release(event, version)
    print("AugmentBrawl", version, "JAR SHA-256", digest(jar))
    print("Resource pack SHA-1", pack_hash(pack))


if __name__ == "__main__":
    check_build(Path.cwd(), json.loads(Path(sys.argv[1]).read_text()) if len(sys.argv) > 1 else {})
