"""Offline regression tests for the release workflow's selection policy."""
import json
import runpy
import unittest
from pathlib import Path
from unittest.mock import patch

selector = runpy.run_path(str(Path(__file__).with_name('next-release.py')))
pending = selector['pending']
fork_update = selector['fork_update']


def release(tag, number=1, prerelease=False):
    return dict(tag_name=tag, id=number, prerelease=prerelease,
                published_at='2026-12-29T00:00:00Z', assets=[{'name': 'wrappli.apk'}])


class ReleasePolicy(unittest.TestCase):
    def test_publish_exact_bytes_or_fail_if_base_disappears(self):
        text = '### Changes\r\n→ icons  \r\n\r\n'
        rows = [dict(release('v1.1.0'), body=None), dict(release('v1.0.0'), body=text)]
        notes = selector['release_notes']
        self.assertEqual(notes(rows, 'v1.0.0'), text.encode())
        self.assertEqual(notes(rows, 'v1.1.0'), b'')
        with self.assertRaises(ValueError):
            notes(rows, 'v1.0.1')

    def test_sync_only_patches_body_and_checks_response(self):
        old = dict(release('v1.0.0-fork.30', 42), body='outdated')
        source = dict(release('v1.0.0'), body='line one\nline two')
        with patch('subprocess.check_output', return_value=json.dumps(old)) as api:
            with self.assertRaises(ValueError):
                selector['sync_notes']([source], [old])
            self.assertEqual(api.call_args.args[0], ['gh', 'api', '--method', 'PATCH',
                             'repos/Jefferderp/wrappli/releases/42', '--input', '-'])
            self.assertEqual(json.loads(api.call_args.kwargs['input']), {'body': source['body']})

    def test_exact_notes_for_stable_and_legacy_builds(self):
        stable = '### New\r\n\r\n- **Icons** → `$(example)`  \r\n\r\n'
        beta = 'Old preview, edited later.'
        rows = [dict(release('v1.1.0'), body='newer'),
                dict(release('v1.0.0'), body=stable),
                dict(release('v1.0.0-beta.1', prerelease=True), body=beta)]
        builds = [dict(release(tag, i), body='old') for i, tag in enumerate([
            'v1.0.0-fork.3', 'v1.0.0-beta.1-fork.2', 'v1.0.0-beta.1-fork.1',
            'v0.9.0-fork.0', 'unrelated'])]
        updates = list(selector['note_updates'](rows, builds))
        self.assertEqual(updates, [(builds[0], stable), (builds[1], beta), (builds[2], beta)])
        for build, body in updates:
            build['body'] = body
        self.assertEqual(list(selector['note_updates'](rows, builds)), [])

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
