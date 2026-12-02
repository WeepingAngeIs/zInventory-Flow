#!/usr/bin/env python3
"""Gate the rendered owned UI and retain prior originals with their actual identities."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_settings_ui import JAR, VERSION, RETAINED_RUN, RETAINED_COMMIT


def main() -> int:
    root = Path('parity-evidence')
    root.mkdir(exist_ok=True)
    issues, images = [], []
    commit, run = os.environ['GITHUB_SHA'], os.environ['GITHUB_RUN_ID']
    run_url = 'https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/' + run

    def read(name: str) -> dict:
        try:
            return json.loads((root / name).read_text())
        except (OSError, ValueError):
            issues.append('Missing or invalid ' + name)
            return {}

    def check(condition: bool, message: str) -> None:
        if not condition:
            issues.append(message)

    reuse = read('settings-ui-reuse.json')
    check(reuse.get('status') == 'verified_ui_only_rebuild', 'UI-only rebuild and evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 342, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/storage-dedicated-summary.json')
    check(retained.get('status') == 'scoped_storage_dedicated_passed' and retained.get('integrity_issues') == [],
          'Latest native Storage result changed')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256']
              and shot.get('original_unedited') is True, 'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 88, 'Expected 88 retained original captures')
    fixture = read('fixture-provenance.json')
    candidate = fixture.get('candidate_deliverable', {})
    candidate_hash = candidate.get('sha256')
    product = root / 'jar' / JAR
    check(product.is_file() and product.stat().st_size == candidate.get('size')
          and hashlib.sha256(product.read_bytes()).hexdigest() == candidate_hash, 'Exact UI candidate JAR mismatch')
    check(fixture.get('candidate_rebuilt') is True and fixture.get('candidate_commit') == commit
          and candidate.get('source_commit') == commit and str(candidate.get('source_run_id')) == run,
          'UI candidate identity mismatch')
    equivalence = read('jar-equivalence.json')
    check(equivalence.get('status') == 'only_owned_settings_and_version_changed'
          and equivalence.get('all_non_ui_entries_identical') is True
          and equivalence.get('current_sha256') == candidate_hash, 'Non-UI byte equivalence not proved')
    entries = equivalence.get('entries', [])
    check(bool(entries) and all(e.get('bytes_equal') is True or e.get('scope') in {'owned_settings_ui', 'version_only'}
                               for e in entries), 'Unexpected packaged entry change')
    client = read('candidate/result.json')
    check(client.get('status') == 'completed_observations' and client.get('infrastructure_success') is True,
          'Rendered UI client incomplete: ' + str(client.get('failed_stage', 'no completed result')))
    check(client.get('commit') == commit and str(client.get('actual_run')) == run
          and client.get('input_method') == 'physical_x11' and client.get('integrated_server') is False,
          'Rendered client identity/scope mismatch')
    runtime = client.get('runtime_versions', {})
    check(runtime.get('minecraft') == '1.21.1' and runtime.get('neoforge') == '21.1.249'
          and runtime.get('java_major') == 21, 'Client runtime mismatch')
    loaded = client.get('packaged_candidate', {})
    check(loaded.get('sha256') == candidate_hash and loaded.get('candidate_commit') == commit
          and str(loaded.get('candidate_build_run')) == run and loaded.get('loaded_from_mods') is True,
          'External packaged UI JAR identity not proved')
    metrics = client.get('observed_metrics', {})
    for key in ('all_player_slots_and_components_unchanged', 'physical_chest_and_cube_unchanged',
                'no_ground_item_created', 'settings_restored', 'physical_inputs_released',
                'hud_hidden_by_physical_F1', 'window_and_gui_scale_set_by_driver'):
        check(metrics.get(key) is True, 'UI preservation/fixture guard missing: ' + key)
    check(metrics.get('server_before_inventory') and metrics.get('server_before_inventory') == metrics.get('server_after_inventory'),
          'Exact authoritative inventory changed across UI navigation')
    check(metrics.get('native_gameplay_matrix_reexecuted') is False, 'Previously passing gameplay matrix rerun')
    rows = client.get('scenario_results', [])
    by_id = {row.get('id'): row for row in rows}
    check(len(rows) == 2 and set(by_id) == {'owned-settings-normal', 'owned-settings-compact'},
          'Both required GUI scales did not complete')
    for name, pixels, gui, scale in [('normal', [1280, 720], [640, 360], 2), ('compact', [960, 720], [320, 240], 3)]:
        outcome = by_id.get('owned-settings-' + name, {}).get('outcome', {})
        check(outcome.get('window_pixels') == pixels and outcome.get('gui_size') == gui and outcome.get('gui_scale') == scale,
              'Rendered dimensions/GUI scale differ: ' + name)
        for key in ('passed', 'native_toggle_and_restore', 'vanilla_remap_entry_return', 'storage_remains_native_disabled',
                    'native_screens_wheel', 'all_controls_within_panel_and_nonoverlapping', 'button_text_fits',
                    'settings_restored', 'world_returned'):
            check(outcome.get(key) is True, name + ' UI guard missing: ' + key)
        counts = outcome.get('physical_event_counts', {})
        check(counts.get('mouse_pressed', 0) >= 11 and counts.get('mouse_scrolled', 0) >= 37,
              name + ' native physical UI events missing')
        check(outcome.get('examples_scroll_at_end', 0) > 0, name + ' Examples did not scroll')
    for name in ('02-before-open', '03-after-close'):
        response = read('server/responses/' + name + '.json')
        check(response.get('read_only') is True and response.get('ground_items_absent') is True
              and response.get('synthetic_data_only') is True and response.get('status') == 'completed',
              'Read-only authoritative observation missing: ' + name)
    try:
        transcript = [json.loads(line) for line in (root / 'server/console-transcript.jsonl').read_text().splitlines()]
        observing = False
        for entry in transcript:
            if entry['phase'].startswith('read_only_'):
                observing = True
            if observing:
                check(entry['phase'].startswith('read_only_') and entry['command'].startswith('data get '),
                      'Console mutation after observation boundary')
        check(observing, 'Read-only observation transcript missing')
    except (OSError, ValueError, KeyError):
        issues.append('Invalid console transcript')
    server = read('server/server-provenance.json')
    stopped = read('server/server-stopped.json')
    binary_before, binary_after = read('server/server-binaries-before.json'), read('server/server-binaries-after.json')
    check(bool(binary_before) and binary_before == binary_after and stopped.get('binaries_and_launch_settings_unchanged') is True,
          'Stock dedicated binary/configuration changed')
    check(stopped.get('stopped') is True and stopped.get('server_exit_code') == stopped.get('helper_exit_code') == 0,
          'Dedicated fixture did not finish cleanly')
    check(server.get('inventory_flow_installed') is False and server.get('diagnostic_mod_installed') is False
          and server.get('server_packages_verified_before_client') is True
          and server.get('server_packages') == fixture.get('server_packages') and server.get('settings_ui_only') is True
          and server.get('native_storage_case') is False, 'Unexpected server packages or diagnostic scope')
    check(server.get('minecraft') == '1.21.1' and server.get('neoforge') == '21.1.249' and server.get('java_major') == 21,
          'Dedicated runtime mismatch')
    fresh = list(client.get('supplemental_captures', []))
    if (root / 'candidate/external-diagnostics.json').exists():
        fresh += read('candidate/external-diagnostics.json').get('captures', [])
    seen = set()
    for item in fresh:
        if item['file'] in seen:
            continue
        seen.add(item['file'])
        path = root / item['file']
        if not path.is_file():
            issues.append('Missing original: ' + item['file'])
            continue
        data = path.read_bytes()
        check(data[:8] == b'\x89PNG\r\n\x1a\n' and len(data) > 24, 'Invalid PNG: ' + item['file'])
        images.append({**item, 'actual_run': run_url, 'jar_sha256': candidate_hash, 'candidate_source_commit': commit,
                       'reused': False, 'original_unedited': True, 'sha256': hashlib.sha256(data).hexdigest(),
                       'pixels': list(struct.unpack('>II', data[16:24])), 'status': 'Original actual packaged UI capture'})
    required = {'candidate/screenshots/' + size + '-' + page + '.png'
                for size in ('normal', 'compact')
                for page in ('world-reference', 'controls', 'screens', 'screens-native', 'examples-top', 'examples-bottom')}
    check(required.issubset(seen), 'Required original normal/compact UI captures missing')
    for shot in images:
        if shot['file'] in required and not shot['file'].endswith('-world-reference.png'):
            visibility = shot.get('world_margin_comparison', {})
            check(visibility.get('sampled_pixels', 0) >= 100 and visibility.get('matching_fraction', 0) >= 0.95
                  and visibility.get('distinct_reference_colors', 0) >= 5,
                  'Rendered world visibility not proved: ' + shot['file'])
    limitations = [
        'Scoped owned settings and Examples audit only. No vanilla or Anya Storage screen changes.',
        'Normal is 1280x720 pixels / GUI 640x360 at scale 2; compact is 960x720 pixels / GUI 320x240 at scale 3. Window/scale selection is driver-controlled, while menu entry, buttons, remap round trip, scrolling and exit use native XTEST input.',
        'The actual exact packaged candidate runs with all five approved native dependency JARs against a separate stock dedicated server. No Inventory Flow or diagnostic server mod is installed there.',
        'World-margin pixel comparisons accompany original full frames. The in-game panel is translucent; the no-world background is intentionally opaque and outside this audit.',
        'Inventory/components, untouched chest/cube and configuration are checked across UI navigation. This is not another native inventory gesture, movement, typing, latency, legacy A/B, headless or full-pack test.',
        'All 342 retained files / 88 original PNGs keep their original identities. Non-UI packaged entry bytes are compared exactly; retained gameplay results are not relabeled as tests of this rebuilt UI candidate. Headless results have no screenshot.',
        'Exact approved native dependency artifacts are verified; installed live byte identity and full Unyielding/recipe-overlay coverage remain unverified. Keep all four legacy mods; no removal clearance.',
    ]
    summary = {
        'status': 'scoped_settings_ui_passed' if not issues else 'incomplete',
        'commit': commit, 'run': run_url, 'artifact_name': 'inventory-flow-settings-ui-' + commit,
        'candidate': {'filename': JAR, 'version': VERSION, 'bytes': candidate.get('size'), 'sha256': candidate_hash,
                      'source_commit': commit, 'build_run': run},
        'candidate_rebuilt': True, 'ui_cases': rows, 'preservation': metrics, 'jar_equivalence': equivalence,
        'retained_native_storage': {'run': RETAINED_RUN, 'commit': RETAINED_COMMIT,
                                    'summary': 'prior/storage-dedicated-summary.json'},
        'retained_original_files': len(originals), 'retained_original_captures': 88,
        'fresh_original_captures': len(seen), 'original_captures': images, 'integrity_issues': issues,
        'limitations': limitations, 'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'settings-ui-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = ['# Owned settings UI visibility audit', '', '**Status: ' + summary['status'] + '**', '',
              'Run: ' + run_url, 'Exact source/test commit: ' + commit, 'JAR: ' + JAR,
              'JAR SHA-256: ' + str(candidate_hash), 'Bytes: ' + str(candidate.get('size')), '',
              'The old Controls and Examples pages used an opaque full-screen fill. Their retained original frames remain below with their original run and JAR identity.',
              'The scoped fix uses a centered local translucent panel, bounded controls and reserved Examples/footer space. Native/vanilla screens and gameplay classes are unchanged.', '',
              '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
              '## Limits', '', *['- ' + limit for limit in limitations], '', '## Original captures', '',
              '| Scenario | File | Actual run |', '|---|---|---|',
              *['| ' + str(s.get('scenario', 'diagnostic')) + ' | [' + s['file'] + '](' + s['file'] + ') | '
                + str(s.get('actual_run', s.get('run'))) + ' |' for s in images], '']
    (root / 'SETTINGS_UI_REPORT.md').write_text('\n'.join(report))
    display = sorted(images, key=lambda s: (s.get('reused', False), s['file']))
    cards = ['<section><h2>' + html.escape(str(s.get('scenario', 'diagnostic'))) + '</h2><p>'
             + html.escape(str(s.get('actual_run', s.get('run')))) + '<br>'
             + html.escape(str(s.get('commit'))) + '<br>JAR SHA-256: ' + html.escape(str(s.get('jar_sha256'))) + '<br>'
             + html.escape(str(s.get('scope', 'Retained original scope'))) + '</p><a href="' + html.escape(s['file'])
             + '"><img loading="lazy" style="max-width:100%" src="' + html.escape(s['file']) + '"></a></section>'
             for s in display]
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow owned settings evidence</title>'
        '<h1>' + html.escape(summary['status']) + '</h1><p>Original in-game frames with actual run, commit and exact JAR. '
        'UI audit on this rebuilt candidate; previous gameplay results retain original identities. Headless checks have no screenshots. '
        'Keep all four legacy mods.</p><a href="SETTINGS_UI_REPORT.md">Scope and limitations</a>' + ''.join(cards))
    hashes = [hashlib.sha256(p.read_bytes()).hexdigest() + '  ' + str(p.relative_to(root))
              for p in sorted(root.rglob('*')) if p.is_file() and p != root / 'SHA256SUMS']
    (root / 'SHA256SUMS').write_text('\n'.join(hashes) + '\n')
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as stream:
            stream.write('\n'.join(report[:report.index('## Original captures')]))
    print(json.dumps({'status': summary['status'], 'integrity_issues': issues,
                      'original_captures': len(images), 'candidate_sha256': candidate_hash, 'removal_clearance': False}))
    return 1 if issues else 0


if __name__ == '__main__':
    raise SystemExit(main())
