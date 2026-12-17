"""Forced SSH command on the Swarm manager. Never evaluate a client command or unpack paths."""

import fcntl
import hashlib
import http.client
import io
import json
import os
from pathlib import Path
import re
import shutil
import signal
import socket
import struct
import subprocess
import sys
import tempfile
import time
from urllib.parse import urlsplit
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent.parent
GAME, ICONS = "augment-brawl", "augment-brawl-icons"
MAIN_CLASS = "moe.vespera.augmentbrawl.AugmentBrawl"
LEGACY_MAIN_182 = "dev.augments.brawl.AugmentBrawl"
JAR_LIMIT = 16 * 1024 * 1024
PACK_LIMIT = 8 * 1024 * 1024
VERSION = r"(?:0|[1-9]\d{0,5})(?:\.(?:0|[1-9]\d{0,5})){2}"
HEADER = re.compile(rf"AB1 ({VERSION}) ([a-f0-9]{{40}}) ([a-f0-9]{{64}}) ([0-9]{{10}})\n", re.ASCII)


class Refused(Exception):
    """Only constant messages are safe to show in a public Actions log."""


def require(ok, message):
    if not ok:
        raise Refused(message)


def digest(blob):
    return hashlib.sha256(blob).hexdigest()


def pack_hash(blob):
    # Minecraft's resource-pack protocol uses SHA-1. The transport uses SHA-256.
    return hashlib.sha1(blob).hexdigest()


def unpack(blob, version, *, allow_legacy=True):
    with ZipFile(io.BytesIO(blob)) as jar:
        require(len(jar.infolist()) < 5000, "Too many plugin entries.")
        for name, limit in (("plugin.yml", 16384), ("brawl-icons.zip", PACK_LIMIT)):
            require(
                jar.namelist().count(name) == 1 and jar.getinfo(name).file_size <= limit,
                "Unexpected plugin layout.",
            )
        info = jar.read("plugin.yml").decode()
        lines = info.splitlines()
        # A replay of the signed 1.8.2 release still carries the original entry point.
        allowed = {MAIN_CLASS}
        if allow_legacy and version == "1.8.2":
            allowed.add(LEGACY_MAIN_182)
        entries = [line[5:].strip() for line in lines if line.startswith("main:")]
        require(
            "name: AugmentBrawl" in lines
            and f"version: '{version}'" in lines
            and len(entries) == 1
            and entries[0] in allowed
            and jar.namelist().count(entries[0].replace(".", "/") + ".class") == 1,
            "Wrong plugin or version.",
        )
        pack = jar.read("brawl-icons.zip")
    with ZipFile(io.BytesIO(pack)) as icons:
        require(
            "pack.mcmeta" in icons.namelist()
            and len(icons.infolist()) < 5000
            and sum(entry.file_size for entry in icons.infolist()) <= 64 * 1024 * 1024
            and icons.testzip() is None,
            "Invalid resource pack.",
        )
    return pack


def receive(stream):
    match = HEADER.fullmatch(stream.readline(180).decode("ascii"))
    require(match, "Invalid release header.")
    version, commit, expected, published = match.groups()
    blob = stream.read(JAR_LIMIT + 1)
    require(0 < len(blob) <= JAR_LIMIT and digest(blob) == expected, "Invalid JAR size or SHA-256.")
    release = dict(version=version, commit=commit, sha256=expected, published=int(published))
    return release, blob, unpack(blob, version)


def atomic(path, content, mode=0o600):
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as tmp:
        try:
            tmp.write(content)
            tmp.flush()
            os.fchmod(tmp.fileno(), mode)
            os.fsync(tmp.fileno())
            os.replace(tmp.name, path)
        finally:
            Path(tmp.name).unlink(missing_ok=True)


def docker(*args):
    result = subprocess.run(
        ["/usr/bin/docker", *args],
        stdin=subprocess.DEVNULL,
        capture_output=True,
        timeout=40,
        check=True,
        text=True,
    )
    return result.stdout.strip()


def wait_for(test, timeout, message):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            if test():
                return
        except (OSError, subprocess.SubprocessError, http.client.HTTPException, ValueError):
            pass
        time.sleep(1)
    raise Refused(message)


def game_port_ready():
    # Status handshake on localhost, with no player login.
    with socket.create_connection(("127.0.0.1", 25565), timeout=3) as server:
        host = b"localhost"
        hello = b"\x00\x86\x06" + bytes([len(host)]) + host + struct.pack(">H", 25565) + b"\x01"
        server.sendall(bytes([len(hello)]) + hello + b"\x01\x00")
        with server.makefile("rb") as stream:

            def number():
                n = 0
                for shift in range(0, 35, 7):
                    b = stream.read(1)
                    if not b:
                        raise ValueError("Truncated status")
                    n |= (b[0] & 127) << shift
                    if b[0] < 128:
                        return n
                raise ValueError("Invalid status")

            if number() > 1_000_000 or number() != 0:
                return False
            size = number()
            return 0 < size <= 1_000_000 and "players" in json.loads(stream.read(size))


def pack_host(properties):
    entry = re.search(r"^resource-pack=(.+)$", properties, re.MULTILINE)
    require(entry, "No resource pack URL.")
    url = urlsplit(entry[1].strip().replace(r"\:", ":"))
    require(
        url.hostname
        and not url.username
        and url.path == "/augmentbrawl/icons.zip"
        and url.scheme in ("http", "https"),
        "Invalid resource pack route.",
    )
    return url.hostname


def served_pack():
    host = pack_host((ROOT / "data/server.properties").read_text())
    connection = http.client.HTTPConnection("127.0.0.1", 80, timeout=4)
    try:
        connection.request("GET", "/augmentbrawl/icons.zip", headers={"Host": host})
        response = connection.getresponse()
        return response.read(PACK_LIMIT + 1) if response.status == 200 else None
    finally:
        connection.close()


def active_mount():
    mounts = json.loads(
        docker(
            "service",
            "inspect",
            ICONS,
            "--format",
            "{{json .Spec.TaskTemplate.ContainerSpec.Mounts}}",
        )
    )
    matches = [
        m
        for m in mounts
        if m.get("Target") == "/icons.zip" and m.get("ReadOnly") and m["Type"] == "bind"
    ]
    require(len(matches) == 1, "Missing read-only icon mount.")
    return Path(matches[0]["Source"])


def switch_pack(path):
    docker(
        "service",
        "update",
        "--detach=true",
        # Docker replaces mounts by target. A removal on the same update also drops the new bind.
        "--mount-add",
        f"type=bind,source={path},target=/icons.zip,readonly",
        ICONS,
    )
    expected = path.read_bytes()
    wait_for(
        lambda: active_mount() == path and served_pack() == expected,
        90,
        "Icon service failed the HTTP check.",
    )


def scale(count):
    docker("service", "scale", "--detach=true", f"{GAME}={count}")


def stop():
    scale(0)
    wait_for(
        lambda: not docker("ps", "-q", "--filter", f"label=com.docker.swarm.service.name={GAME}"),
        110,
        "Paper did not stop.",
    )


def log_tail(log):
    with log.open("rb") as stream:
        stream.seek(max(0, os.fstat(stream.fileno()).st_size - 512_000))
        return stream.read().decode("utf-8", errors="replace")


def healthy(log, version):
    text = log_tail(log)
    return (
        f"Enabling AugmentBrawl v{version}" in text
        and "원격 전용 아이콘 팩 준비 완료" in text
        and "증강 난투전 준비 완료" in text
        and "Done (" in text
        and "Disabling AugmentBrawl" not in text
        and game_port_ready()
    )


def start(log, version):
    scale(1)
    wait_for(lambda: healthy(log, version), 160, "Paper failed startup checks.")


def update_hash(props, old, new):
    pattern = rb"(?m)^resource-pack-sha1=" + pack_hash(old).encode() + rb"(?=\r?$)"
    result, count = re.subn(pattern, b"resource-pack-sha1=" + pack_hash(new).encode(), props)
    require(count == 1, "Current server pack hash mismatch.")
    return result


def notice(message):
    try:
        print(message, flush=True)
    except BrokenPipeError:
        pass


def deploy(root, release, jar, pack):
    data = root / "data"
    plugins = data / "plugins"
    config = plugins / "AugmentBrawl"
    properties = data / "server.properties"
    log = data / "logs/latest.log"
    latest = root / "ci/latest.json"
    version = release["version"]
    if latest.exists():
        previous = json.loads(latest.read_text())
        require(
            previous["published"] < release["published"] or previous == release,
            "An equal or newer release already ran. Publish a new version to roll back.",
        )
    files = list(plugins.glob("AugmentBrawl*.jar"))
    require(len(files) == 1, "Expected one installed plugin.")
    current = files[0]
    match = re.fullmatch(rf"AugmentBrawl-({VERSION})\.jar", current.name, re.ASCII)
    require(match and current.is_file() and not current.is_symlink(), "Invalid current plugin.")
    old_version = match[1]
    target = plugins / f"AugmentBrawl-{version}.jar"
    settings = (properties, config / "config.yml", config / "augments.yml")
    for item in (data, plugins, config, *settings, log):
        require(not item.is_symlink() and item.exists(), "Missing or linked server file.")
    require(
        docker("service", "inspect", GAME, "--format", "{{.Spec.Mode.Replicated.Replicas}}") == "1",
        "Expected one running game replica.",
    )
    old_mount = active_mount()
    require(old_mount.resolve().is_relative_to((root / "packs").resolve()), "Unexpected icon path.")
    old_pack = old_mount.read_bytes()
    update_hash(properties.read_bytes(), old_pack, pack)
    require(served_pack() == old_pack and game_port_ready(), "Existing service is unhealthy.")
    record = (json.dumps(release, sort_keys=True) + "\n").encode()
    if digest(current.read_bytes()) == release["sha256"]:
        require(old_version == version and old_pack == pack, "Inconsistent installed files.")
        atomic(latest, record)
        notice("Verified installed JAR, resource pack and game port. No restart needed.")
        return
    require(version != old_version, "A different JAR already uses this version. Bump the version.")
    backup = Path(tempfile.mkdtemp(dir=root / "backups", prefix=f"before-{version}-"))
    new_mount = root / "packs" / f"icons-{pack_hash(pack)}.zip"
    if pack != old_pack:
        if new_mount.exists():
            require(new_mount.read_bytes() == pack, "Conflicting stored pack.")
        else:
            atomic(new_mount, pack, 0o644)
    changed_pack = False
    changed_files = False
    try:
        notice("Stopping Paper and verifying the world save.")
        stop()
        require("All dimensions are saved" in log_tail(log), "World save was not confirmed.")
        for file in (*settings, current):
            require(not file.is_symlink() and file.is_file(), "Missing or linked backup source.")
            shutil.copy2(file, backup / file.name)
            require(file.read_bytes() == (backup / file.name).read_bytes(), "Backup mismatch.")
        changed_files = True
        if pack != old_pack:
            changed_pack = True
            switch_pack(new_mount)
            atomic(properties, update_hash(properties.read_bytes(), old_pack, pack), 0o644)
        current.rename(backup / "original.jar")
        atomic(target, jar, 0o644)
        require(digest(target.read_bytes()) == release["sha256"], "JAR copy mismatch.")
        start(log, version)
        require(served_pack() == pack, "New resource pack was not served.")
        atomic(latest, record)
        notice(f"Deployed {version}. Startup, pack and game port verified.")
    except Exception:
        notice("Release failed. Restoring the previous deployment.")
        try:
            if changed_files:
                stop()
                if target.exists():
                    target.rename(backup / "failed.jar")
                if (backup / "original.jar").exists():
                    (backup / "original.jar").rename(current)
                for file in settings:
                    atomic(
                        file,
                        (backup / file.name).read_bytes(),
                        (backup / file.name).stat().st_mode & 0o777,
                    )
                if changed_pack:
                    switch_pack(old_mount)
            start(log, old_version)
        except Exception:
            scale(1)
            raise Refused("Rollback requires operator inspection.") from None
        notice("Previous version is back online.")
        raise


def main():
    os.umask(0o077)
    signal.alarm(60)
    release, jar, pack = receive(sys.stdin.buffer)
    signal.alarm(0)
    with (ROOT / "ci/deploy.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        # A lost SSH connection must not interrupt recovery after scale-down.
        signal.signal(signal.SIGHUP, signal.SIG_IGN)
        deploy(ROOT, release, jar, pack)


if __name__ == "__main__":
    try:
        main()
    except Refused as exc:
        notice(str(exc))
        sys.exit(1)
    except Exception as exc:
        notice(f"Deployment failed ({type(exc).__name__}). Check the server locally.")
        sys.exit(1)
