#!/usr/bin/env python3
"""Gate one exact ui.1 connected right-distribution check and retain original evidence."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_native_distribution import CASE, BASELINE_CASE, BASELINE_RUN, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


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

    reuse = read('native-distribution-reuse.json')
    check(reuse.get('status') == 'verified_reused_ui1_distribution', 'Original candidate/evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 421, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/ui-inventory-summary.json')
    completed = read('prior/prior/prior/storage-dedicated-summary.json')
    check(retained.get('status') == 'scoped_ui1_inventory_regression_passed' and retained.get('integrity_issues') == []
          and completed.get('status') == 'scoped_storage_dedicated_passed' and completed.get('integrity_issues') == [], 'Retained original result status differs')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256'],
              'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 105, 'Expected 105 retained original captures')
    fixture = read('fixture-provenance.json')
    product = root / 'jar' / JAR
    check(product.is_file() and product.stat().st_size == JAR_SIZE
          and hashlib.sha256(product.read_bytes()).hexdigest() == JAR_SHA256, 'Exact candidate JAR mismatch')
    check(fixture.get('candidate_rebuilt') is False and fixture.get('candidate_commit') == SOURCE_COMMIT,
          'Candidate unexpectedly rebuilt or changed')
    client = read('candidate/result.json')
    check(client.get('status') == 'completed_observations' and client.get('infrastructure_success') is True,
          'Dedicated client incomplete: ' + str(client.get('failed_stage', 'no completed result')))
    check(client.get('commit') == commit and str(client.get('actual_run')) == run
          and client.get('input_method') == 'physical_x11' and client.get('integrated_server') is False
          and client.get('ui_inventory_regression') is False and client.get('native_distribution') is True,
          'Dedicated client scope/identity mismatch')
    check(client.get('runtime_versions', {}).get('minecraft') == '1.21.1'
          and client.get('runtime_versions', {}).get('neoforge') == '21.1.249'
          and client.get('runtime_versions', {}).get('java_major') == 21, 'Client runtime mismatch')
    candidate = client.get('packaged_candidate', {})
    check(candidate.get('sha256') == JAR_SHA256 and candidate.get('candidate_commit') == SOURCE_COMMIT
          and candidate.get('loaded_from_mods') is True, 'Client did not prove exact external packaged JAR')
    rows = client.get('scenario_results', [])
    check(len(rows) == 1 and rows[0].get('id') == CASE if rows else False, 'One required native case not completed')
    row = rows[0] if rows else {}
    outcome = row.get('outcome', {})
    check(outcome.get('owo_runtime_debug') is False and outcome.get('owo_debug_launch_property') == 'false'
          and outcome.get('owo_handshake_override') == 'unset', 'Normal owo production client mode not proven')
    required = ('physical_button_held', 'native_protected_slots_unchanged', 'native_mirror_component_totals_equal',
                'server_component_totals_equal', 'server_protected_slots_unchanged',
                'physical_chest_and_cube_unchanged', 'no_ground_item_created',
                'authoritative_before_client_match', 'authoritative_after_client_match',
                'full_native_reopen_matches_server', 'cursor_and_crafting_returned_once',
                'physical_inputs_released', 'guard_observed', 'function_observed')
    for key in required:
        check(outcome.get(key) is True, 'Dedicated guard not established: ' + key)
    check(outcome.get('cursor_before_distribution') == 8 and outcome.get('cursor_count') == 5
          and outcome.get('source_count') == 0 and outcome.get('destination_counts') == [1, 1, 1]
          and outcome.get('destination_inventory_slots') == [14, 15, 16]
          and outcome.get('destination_counts_after_close') == outcome.get('destination_counts_after_reopen') == [1, 1, 1]
          and row.get('conservation_passed') is True and row.get('protected_unchanged') is True,
          'Native right distribution or protected-slot result differs')
    check(outcome.get('server_item_count_before') == outcome.get('server_item_count_after_close')
          == outcome.get('server_item_count_after_reopen') == 35
          and outcome.get('server_component_identities') == 7,
          'Exact authoritative counts through reopen differ')
    check(bool(outcome.get('server_after_inventory'))
          and outcome.get('server_after_inventory') == outcome.get('server_reopened_inventory'),
          'Exact inventory slots differ after reopen')
    try:
        events = [json.loads(line) for line in (root / 'candidate/events.jsonl').read_text().splitlines()]
        starts = [e['step'] for e in events if e.get('event') == 'step-start']
        check(starts.index('open-native-with-physical-F12-physical-F12')
              < starts.index('physical-distribution-source-pickup')
              < starts.index('hold-right-mouse') < starts.index('record-distribution-after')
              < starts.index('authoritative-native-resync'),
              'Actual native right-distribution sequence differs')
    except (OSError, ValueError, KeyError):
        issues.append('Missing physical native distribution sequence')
    counts = outcome.get('physical_event_counts', {})
    check(counts.get('mouse_pressed') == 1 and counts.get('mouse_released') == 1
          and counts.get('mouse_dragged', 0) >= 7, 'Measured physical drag event chain missing')
    check(bool(outcome.get('server_before_totals'))
          and outcome.get('server_before_totals') == outcome.get('server_after_totals'),
          'Recorded authoritative component totals do not agree')
    before_server = read('server/responses/02-before-open.json')
    after_server = read('server/responses/03-after-close.json')
    resync_server = read('server/responses/04-after-resync.json')
    for response in (before_server, after_server, resync_server):
        check(response.get('read_only') is True and response.get('ground_items_absent') is True
              and response.get('synthetic_data_only') is True and response.get('status') == 'completed',
              'Authoritative read-only snapshot missing or unsafe')
    check(bool(before_server.get('cube_snbt')) and before_server.get('cube_snbt') == after_server.get('cube_snbt')
          and before_server.get('chest_snbt') == after_server.get('chest_snbt'), 'Dedicated physical containers changed')
    server = read('server/server-provenance.json')
    stopped = read('server/server-stopped.json')
    binary_before = read('server/server-binaries-before.json')
    binary_after = read('server/server-binaries-after.json')
    check(bool(binary_before) and binary_before == binary_after
          and stopped.get('binaries_and_launch_settings_unchanged') is True, 'Server binary/launch settings changed')
    check(stopped.get('stopped') is True and stopped.get('server_exit_code') == 0
          and stopped.get('helper_exit_code') == 0, 'Dedicated server did not complete cleanly')
    check(server.get('inventory_flow_installed') is False and server.get('diagnostic_mod_installed') is False
          and server.get('server_packages_verified_before_client') is True
          and server.get('server_packages') == fixture.get('server_packages')
          and server.get('settings_ui_only') is False and server.get('native_storage_case') is False, 'Unapproved server mod set')
    check(server.get('minecraft') == '1.21.1' and server.get('neoforge') == '21.1.249'
          and server.get('java_major') == 21, 'Dedicated runtime mismatch')
    baseline_result = read(reuse.get('comparison_result', 'missing-comparator.json'))
    candidates = [r for r in baseline_result.get('scenario_results', []) if r.get('id') == BASELINE_CASE]
    check(len(candidates) == 1, 'Unique retained integrated distribution result missing')
    baseline = candidates[0] if candidates else {}
    check(str(baseline_result.get('actual_run')) == str(BASELINE_RUN)
          and baseline.get('protected_unchanged') is True and baseline.get('conservation_passed') is True
          and baseline.get('outcome', {}).get('destination_counts') == outcome.get('destination_counts') == [1, 1, 1]
          and baseline.get('outcome', {}).get('cursor_count') == 9,
          'Retained integrated result does not establish the same three one-item placements')
    try:
        transcript = [json.loads(line) for line in (root / 'server/console-transcript.jsonl').read_text().splitlines()]
        observing = False
        for entry in transcript:
            if entry['phase'].startswith('read_only_'):
                observing = True
            if observing:
                check(entry['phase'].startswith('read_only_') and entry['command'].startswith('data get '),
                      'Console mutation after observation boundary')
        check(observing, 'Read-only authoritative transcript missing')
    except (OSError, ValueError, KeyError):
        issues.append('Invalid authoritative transcript')
    fresh = client.get('supplemental_captures', [])
    if (root / 'candidate/external-diagnostics.json').exists():
        fresh += read('candidate/external-diagnostics.json').get('captures', [])
    seen = set()
    for item in fresh:
        if item['file'] in seen:
            continue
        seen.add(item['file'])
        path = root / item['file']
        if not path.is_file():
            issues.append('Original capture missing: ' + item['file'])
            continue
        data = path.read_bytes()
        check(data[:8] == b'\x89PNG\r\n\x1a\n' and len(data) > 24, 'Invalid PNG: ' + item['file'])
        images.append({**item, 'actual_run': run_url, 'jar_sha256': JAR_SHA256,
                       'candidate_source_commit': SOURCE_COMMIT, 'reused': False, 'original_unedited': True,
                       'sha256': hashlib.sha256(data).hexdigest(), 'pixels': list(struct.unpack('>II', data[16:24])),
                       'status': 'Original dedicated case capture' if 'failure' not in item['file'] else 'Failure diagnostic'})
    check({'candidate/screenshots/distribution-held-before.png', 'candidate/screenshots/native-before.png',
           'candidate/screenshots/native-after.png', 'candidate/screenshots/native-after-close.png',
           'candidate/screenshots/native-after-resync.png'}.issubset(seen), 'Required source/held/after/close/reopen originals absent')
    limitations = [
        'One native right-drag distribution on exact ui.1 in the real connected Accessories experimental screen. This is not a full native, legacy or Unyielding parity matrix.',
        'The exact 89,010-byte ui.1 JAR is reused, not rebuilt. All approved native dependencies, settings, stock server helper and physical input helper remain unchanged.',
        'The unchanged dedicated fixture supplies eight plain apples at the chosen source. Physical pickup and right drag place one in each of three bounded ordinary slots, leaving five on the cursor.',
        'The historical integrated beta.2 comparator started with twelve and left nine after the same three one-item placements. Its different initial count, candidate and connection scope remain explicit; it is not a new A/B run.',
        'Crafting output/input, equipment, hotbar and differently named items are crossed physically and must remain unchanged. Exact owned components and counts are reconciled after close and reopen using stock-server read-only queries.',
        'Synthetic setup uses ordinary operator commands; all measured pickup, dragging, close and reopen use physical XTEST input. No Inventory Flow or diagnostic mod is installed on the dedicated server.',
        'The ui.1 settings-return gather, UI scale matrix, Storage withdrawal, integrated/legacy matrices and headless checks are retained with original identities and not repeated. Headless results have no screenshot.',
        'No new sorting, wheel, movement, typing, latency, Storage gesture, original Accessories layout or full-pack test is included. Native sorting remains unsupported; native Storage actions remain owned by Storage.',
        'Installed live byte identity and full customized Unyielding parity remain unverified. Keep all four legacy mods; no removal clearance.',
    ]
    summary = {
        'status': 'scoped_native_distribution_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url,
        'artifact_name': 'inventory-flow-native-distribution-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256,
                      'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_integrated_comparison': {'run': BASELINE_RUN,
            'commit': '8e12ffb370a04637dd7768b6cd64a794b5a1971f',
            'file': reuse.get('comparison_result'), 'case': baseline, 'reexecuted': False,
            'initial_cursor_counts': {'integrated': 12, 'dedicated': 8},
            'comparison_scope': 'Three one-item placements; differing starting stacks and connection scope'},
        'retained_original_files': len(originals), 'retained_original_captures': 105,
        'settings_visual_matrix_reexecuted': False, 'storage_withdrawal_reexecuted': False,
        'ui1_settings_gather_reexecuted': False, 'ui1_settings_gather_result': 'prior/ui-inventory-summary.json',
        'settings_visual_result': 'prior/prior/settings-ui-summary.json',
        'storage_withdrawal_result': 'prior/prior/prior/storage-dedicated-summary.json',
        'original_captures': images, 'integrity_issues': issues, 'limitations': limitations,
        'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'native-distribution-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = [
        '# Exact ui.1 native right distribution', '', '**Status: ' + summary['status'] + '**', '',
        'Run: ' + run_url, 'Harness commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
        'Exact JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
        'One new exact ui.1 physical right distribution in Accessories, on stock NeoForge 21.1.249 / Minecraft 1.21.1 / Java 21.',
        'The server has no Inventory Flow or diagnostic mod. Its binary/launch manifest is unchanged.',
        'Required result: eight held apples become three one-item placements and cursor five; protected regions unchanged; 35 items and 7 component identities conserved after close/reopen. Refer to status and issues for whether this was established.',
        'Original source/held/after/close/reopen PNGs accompany native event logs, exact component ledgers and authoritative server reads. Prior ui.1 gather, visual and Storage passes retain their original run identities.', '',
        '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
        '## Scope and remaining limits', '', *['- ' + limit for limit in limitations], '',
        '## Original captures', '',
        '| Scenario | Original file | Actual run |', '|---|---|---|',
        *['| ' + str(shot.get('scenario', 'diagnostic')) + ' | [' + shot['file'] + '](' + shot['file'] + ') | '
          + str(shot.get('actual_run', shot.get('run'))) + ' |' for shot in images], '',
    ]
    (root / 'NATIVE_DISTRIBUTION_REPORT.md').write_text('\n'.join(report))
    cards = []
    for shot in images:
        cards.append('<section><h2>' + html.escape(str(shot.get('scenario', 'diagnostic'))) + '</h2><p>'
                     + html.escape(str(shot.get('scope', 'Retained original scope'))) + '</p><p>Actual run: '
                     + html.escape(str(shot.get('actual_run', shot.get('run')))) + '</p><p>Commit: '
                     + html.escape(str(shot.get('commit', 'see original index'))) + '</p><p>JAR SHA-256: '
                     + html.escape(str(shot.get('jar_sha256', 'legacy control; see original provenance'))) + '</p><img loading="lazy" alt="Original game capture" src="'
                     + html.escape(shot['file'], quote=True) + '"></section>')
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow exact ui.1 native right distribution</title>'
        '<style>body{font:16px system-ui;max-width:1100px;margin:auto;padding:24px;background:#171b22;color:#eee}img{max-width:100%}section{margin:28px 0}a{color:#9dd3ff}</style>'
        '<h1>Exact ui.1 native right distribution</h1><p>' + html.escape(summary['status']) + '</p>'
        '<p><a href="NATIVE_DISTRIBUTION_REPORT.md">Full report</a> · <a href="native-distribution-summary.json">Exact results and provenance</a></p>'
        '<p>Original captures retain their actual run, scope and JAR. Headless checks have no screenshot. Keep all four old mods.</p>'
        + ''.join(cards))
    hashes = []
    for path in sorted(root.rglob('*')):
        if path.is_file() and path != root / 'SHA256SUMS':
            hashes.append(hashlib.sha256(path.read_bytes()).hexdigest() + '  ' + str(path.relative_to(root)))
    (root / 'SHA256SUMS').write_text('\n'.join(hashes) + '\n')
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as stream:
            stream.write('\n'.join(report[:report.index('## Original captures')]))
    print(json.dumps({'status': summary['status'], 'integrity_issues': issues, 'original_captures': len(images),
                      'candidate_sha256': JAR_SHA256, 'removal_clearance': False}))
    return 1 if issues else 0


if __name__ == '__main__':
    raise SystemExit(main())
