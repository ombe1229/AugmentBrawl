import hashlib
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import call, patch
from zipfile import ZipFile

from deploy import receiver as r


def zipped(files):
    buf = io.BytesIO()
    with ZipFile(buf, "w") as zip_file:
        for name, data in files.items():
            zip_file.writestr(name, data)
    return buf.getvalue()


def plugin(version, pack, main="moe.vespera.augmentbrawl.AugmentBrawl", class_name=None):
    info = f"name: AugmentBrawl\nversion: '{version}'\nmain: {main}\n"
    return zipped(
        {
            "plugin.yml": info,
            "brawl-icons.zip": pack,
            (class_name or main).replace(".", "/") + ".class": b"test",
        }
    )


def frame(blob, tag="1.8.2", timestamp=1797500000):
    header = f"AB1 {tag} {'a' * 40} {hashlib.sha256(blob).hexdigest()} {timestamp}\n"
    return io.BytesIO(header.encode() + blob)


class Receiver(unittest.TestCase):
    def setUp(self):
        self.pack = zipped({"pack.mcmeta": b"{}"})
        self.jar = plugin("1.8.2", self.pack)

    def test_valid_frame(self):
        release, jar, pack = r.receive(frame(self.jar))
        self.assertEqual("1.8.2", release["version"])
        self.assertEqual(jar, self.jar)
        self.assertEqual(pack, self.pack)

    def test_legacy_entry_point_only_for_existing_release_replays(self):
        old = "dev.augments.brawl.AugmentBrawl"
        jar = plugin("1.8.2", self.pack, old)
        self.assertEqual(r.receive(frame(jar))[2], self.pack)
        with self.assertRaises(r.Refused):
            r.unpack(jar, "1.8.2", allow_legacy=False)
        with self.assertRaises(r.Refused):
            r.receive(frame(plugin("1.8.3", self.pack, old), "1.8.3"))
        self.assertEqual(r.receive(frame(plugin("1.8.3", self.pack), "1.8.3"))[2], self.pack)

    def test_entry_point_and_class_must_match(self):
        old = "dev.augments.brawl.AugmentBrawl"
        new = "moe.vespera.augmentbrawl.AugmentBrawl"
        for main, actual in [
            (old, new),
            (new, old),
            ("other.Main", "other.Main"),
            (new + "\nmain: " + old, new),
        ]:
            with self.subTest(main=main, actual=actual), self.assertRaises(r.Refused):
                r.receive(frame(plugin("1.8.2", self.pack, main, actual)))

    def test_cannot_install_unversioned_or_mismatched_jar(self):
        for tag in ["1.8.3", "v1.8.2", "../1.8.2", "1.8.2-beta", "1.8.2;id", "01.8.2"]:
            with self.subTest(tag=tag), self.assertRaises(r.Refused):
                r.receive(frame(self.jar, tag))

    def test_rejects_corruption_truncation_and_excess_bytes(self):
        original = frame(self.jar).getvalue()
        for data in [original[:-1], original + b"!", b"shell\n", b""]:
            with self.assertRaises(r.Refused):
                r.receive(io.BytesIO(data))

    def test_denies_missing_embedded_pack(self):
        with self.assertRaises(r.Refused):
            r.receive(frame(zipped({"plugin.yml": b"x"})))

    def test_pack_swap_and_rollback_replace_one_read_only_mount(self):
        with tempfile.TemporaryDirectory() as directory:
            before, after = (Path(directory, name) for name in ("old.zip", "new.zip"))
            before.write_bytes(b"old")
            after.write_bytes(b"new")
            with patch.object(r, "docker") as docker, patch.object(
                r, "active_mount", side_effect=[after, before]
            ), patch.object(r, "served_pack", side_effect=[b"new", b"old"]):
                r.switch_pack(after)
                r.switch_pack(before)
            self.assertEqual(
                docker.call_args_list,
                [
                    call(
                        "service",
                        "update",
                        "--detach=true",
                        "--mount-add",
                        f"type=bind,source={path},target=/icons.zip,readonly",
                        r.ICONS,
                    )
                    for path in (after, before)
                ],
            )

    def test_server_route_and_hash(self):
        for url in ["https://example.org", r"http\://192.0.2.2"]:
            route = url + "/augmentbrawl/icons.zip"
            self.assertEqual(r.pack_host("resource-pack=" + route + "\n"), url.split("/")[-1])
        with self.assertRaises(r.Refused):
            r.pack_host("resource-pack=https://example.org/other")
        props = b"resource-pack-sha1=" + r.pack_hash(b"old").encode() + b"\r\n"
        self.assertEqual(
            r.update_hash(props, b"old", b"new"),
            b"resource-pack-sha1=" + r.pack_hash(b"new").encode() + b"\r\n",
        )
        with self.assertRaises(r.Refused):
            r.update_hash(props * 2, b"old", b"new")


class Install(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        for sub in ["ci", "packs", "backups", "data/plugins/AugmentBrawl", "data/logs"]:
            (self.root / sub).mkdir(parents=True)
        self.old_pack = zipped({"pack.mcmeta": b"old"})
        self.pack = zipped({"pack.mcmeta": b"new"})
        self.mount = self.root / "packs/old.zip"
        self.mount.write_bytes(self.old_pack)
        self.old = self.root / "data/plugins/AugmentBrawl-1.8.1.jar"
        self.old.write_bytes(plugin("1.8.1", self.old_pack))
        self.new = self.old.with_name("AugmentBrawl-1.8.2.jar")
        self.props = self.root / "data/server.properties"
        self.props.write_text(
            f"resource-pack-sha1={r.pack_hash(self.old_pack)}\nserver-port=25565\n"
        )
        self.augments = self.old.parent / "AugmentBrawl/augments.yml"
        self.augments.write_text("G05: {attackPenalty: 17}")
        self.config = self.augments.with_name("config.yml")
        self.config.write_text("teams: 3")
        self.log = self.root / "data/logs/latest.log"
        self.log.write_text("All dimensions are saved")
        self.contents = {
            p: p.read_bytes()
            for p in [self.old, self.mount, self.props, self.augments, self.config]
        }
        for name in (
            "stop",
            "start",
            "scale",
            "docker",
            "active_mount",
            "served_pack",
            "switch_pack",
            "game_port_ready",
            "notice",
        ):
            mocker = patch.object(r, name)
            setattr(self, name, mocker.start())
            self.addCleanup(mocker.stop)
        self.docker.return_value = "1"
        self.active_mount.side_effect = lambda: self.mount
        self.served_pack.side_effect = lambda: self.mount.read_bytes()
        self.switch_pack.side_effect = lambda path: setattr(self, "mount", path)

    def install(self, pack=None, timestamp=1797500000):
        jar = plugin("1.8.2", pack or self.pack)
        r.deploy(self.root, *r.receive(frame(jar, timestamp=timestamp)))
        return jar

    def assert_restored(self):
        for file, data in self.contents.items():
            self.assertEqual(file.read_bytes(), data)
        self.assertFalse(self.new.exists())
        self.assertFalse((self.root / "ci/latest.json").exists())
        self.assertEqual(self.mount.read_bytes(), self.old_pack)
        self.assertEqual(self.start.call_args, call(self.log, "1.8.1"))

    def test_install_and_replay_do_not_interrupt_twice(self):
        jar = self.install()
        self.assertEqual(self.new.read_bytes(), jar)
        self.assertIn(r.pack_hash(self.pack), self.props.read_text())
        self.assertIn("server-port=25565", self.props.read_text())
        self.assertTrue(next((self.root / "backups").glob("*/original.jar")).is_file())
        r.deploy(self.root, *r.receive(frame(jar)))
        self.stop.assert_called_once()
        self.start.assert_called_once_with(self.log, "1.8.2")
        with self.assertRaises(r.Refused):
            self.install(timestamp=1797499999)
        self.stop.assert_called_once()

    def test_no_new_pack_leaves_web_service_alone(self):
        self.install(self.old_pack)
        self.switch_pack.assert_not_called()
        self.assertEqual(self.props.read_bytes(), self.contents[self.props])

    def test_failed_start_restores_even_migrated_settings(self):
        def broken(log, version):
            if version == "1.8.2":
                self.augments.write_text("partial migration")
                self.config.write_text("partial")
                raise r.Refused("startup")

        self.start.side_effect = broken
        with self.assertRaisesRegex(r.Refused, "startup"):
            self.install()
        self.assert_restored()

    def test_failed_pack_change_rolls_back_before_jar_swap(self):
        self.switch_pack.side_effect = [r.Refused("pack"), None]
        with self.assertRaisesRegex(r.Refused, "pack"):
            self.install()
        self.assert_restored()

    def test_incomplete_shutdown_never_replaces_files(self):
        self.log.write_text("shutdown stuck")
        with self.assertRaisesRegex(r.Refused, "World save"):
            self.install()
        self.switch_pack.assert_not_called()
        self.assert_restored()

    def test_bad_current_state_does_not_stop_server(self):
        self.props.write_text("wrong")
        with self.assertRaises(r.Refused):
            self.install()
        self.stop.assert_not_called()


if __name__ == "__main__":
    unittest.main()
