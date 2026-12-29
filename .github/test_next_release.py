"""Offline regression tests for the release workflow's selection policy."""
import runpy
import unittest
from pathlib import Path

selector = runpy.run_path(str(Path(__file__).with_name('next-release.py')))
pending = selector['pending']
fork_update = selector['fork_update']


def release(tag, number=1, prerelease=False):
    return dict(tag_name=tag, id=number, prerelease=prerelease,
                published_at='2026-12-29T00:00:00Z', assets=[{'name': 'wrappli.apk'}])


class ReleasePolicy(unittest.TestCase):
    def test_skip_previews_before_checking_assets(self):
        for tag, flag in [('v1.0.0', True), ('v1.0.0-alpha.1', False),
                          ('v1.0.0-beta.1', False), ('v1.0.0-rc.1', False)]:
            with self.subTest(tag=tag):
                preview = dict(release(tag, prerelease=flag), assets=[])
                self.assertIsNone(pending([preview], []))

    def test_first_unpublished_stable_in_publication_order(self):
        rows = [release('v1.2.0', 4), release('v1.1.0', 3),
                release('v1.1.0-beta.1', 2, True), release('v1.0.0')]
        self.assertEqual(pending(rows, [release('v1.0.0-fork.400')]), 'v1.1.0')

    def test_missing_stable_apk_blocks_release(self):
        with self.assertRaises(ValueError):
            pending([dict(release('v1.0.0'), assets=[])], [])

    def test_legacy_beta_is_auditable_but_not_rebuilt(self):
        fork = [release('v0.1.14-beta.3-fork.390', prerelease=True)]
        self.assertEqual(selector['latest_build'](fork), (390, 'v0.1.14-beta.3'))
        rows = [release('v0.1.14-beta.3', prerelease=True), release('v0.1.14')]
        self.assertIsNone(fork_update(rows, fork, 391))
        self.assertEqual(pending(rows, fork), 'v0.1.14')

    def test_manual_update_only_rebuilds_current_stable(self):
        fork = [release('v1.0.0-fork.400')]
        rows = [release('v1.1.0'), release('v1.0.0')]
        self.assertEqual(fork_update(rows, fork, 401), 'v1.0.0')
        self.assertIsNone(fork_update(rows, fork, 400))


if __name__ == '__main__':
    unittest.main()
