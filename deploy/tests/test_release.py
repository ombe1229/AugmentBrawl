import unittest

from deploy.check_build import check_release
from deploy.receiver import Refused


class Release(unittest.TestCase):
    def test_regular_build_and_prerelease_allow_development_versions(self):
        for event in (
            {},
            {"release": {"draft": True}},
            {"release": {"draft": False, "prerelease": True, "tag_name": "1.8.2-rc"}},
        ):
            check_release(event, "1.8.2")

    def test_stable_release_is_bound_to_the_tested_version(self):
        published = {
            "action": "published",
            "release": {"draft": False, "prerelease": False, "tag_name": "1.8.2"},
        }
        check_release(published, "1.8.2")
        with self.assertRaises(Refused):
            check_release(published, "1.8.1")
        with self.assertRaises(Refused):
            check_release(dict(published, action="edited"), "1.8.2")
        with self.assertRaises(Refused):
            check_release(
                {"action": "published", "release": dict(published["release"], tag_name="v1.8.2")},
                "1.8.2",
            )
