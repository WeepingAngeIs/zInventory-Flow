#!/usr/bin/env python3
"""Gate one exact ui.1 settings-return inventory regression and retain prior originals."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_ui_inventory import CASE, BASELINE_CASE, BASELINE_RUN, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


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

    reuse = read('ui-inventory-reuse.json')
    check(reuse.get('status') == 'verified_reused_ui1', 'Original candidate/evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 383, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/settings-ui-summary.json')
    completed = read('prior/prior/storage-dedicated-summary.json')
    check(retained.get('status') == 'scoped_settings_ui_passed' and retained.get('integrity_issues') == []
          and completed.get('status') == 'scoped_storage_dedicated_passed' and completed.get('integrity_issues') == [], 'Retained original result status differs')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256'],
              'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 100, 'Expected 100 retained original captures')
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
          and client.get('ui_inventory_regression') is True,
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
                'physical_inputs_released', 'guard_observed', 'function_observed',
                'settings_entry_native_physical', 'settings_roundtrip_restored_drag',
                'settings_exit_released_physical_mouse', 'settings_exit_inventory_unchanged',
                'settings_still_restored_after_native_reopen')
    for key in required:
        check(outcome.get(key) is True, 'Dedicated guard not established: ' + key)
    check(outcome.get('cursor_apples') == 20 and outcome.get('source_counts') == [0, 0, 0]
          and row.get('conservation_passed') is True and row.get('protected_unchanged') is True,
          'Dedicated native gather/protection result differs')
    ui_counts = outcome.get('settings_physical_event_counts', {})
    check(ui_counts.get('mouse_pressed') == ui_counts.get('mouse_released') == 4,
          'Four native settings button clicks not established')
    settings_before = read('candidate/snapshots/settings-before.json')
    settings_after = read('candidate/snapshots/settings-after.json')
    check(bool(settings_before) and settings_before == settings_after and settings_after.get('dragEnabled') is True,
          'Settings control round trip did not restore the original configuration')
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
        check(starts.index('ui1-settings-returned-before-native-gesture')
              < starts.index('open-native-with-physical-F12-physical-F12')
              < starts.index('hold-left-mouse') < starts.index('authoritative-native-resync'),
              'Actual settings-to-native user entry sequence differs')
    except (OSError, ValueError, KeyError):
        issues.append('Missing physical settings/native sequence')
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
    baseline_summary = read('prior/prior/prior/native-dedicated-summary.json')
    baseline = baseline_summary.get('case', {})
    check(baseline_summary.get('status') == 'scoped_native_dedicated_passed'
          and baseline_summary.get('integrity_issues') == []
          and baseline_summary.get('assembly_run') == 'https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/' + str(BASELINE_RUN)
          and baseline.get('id') == BASELINE_CASE and baseline.get('protected_unchanged') is True
          and baseline.get('conservation_passed') is True
          and baseline.get('outcome', {}).get('cursor_apples') == outcome.get('cursor_apples') == 20
          and baseline.get('outcome', {}).get('server_before_totals') == outcome.get('server_before_totals')
          and baseline.get('outcome', {}).get('server_after_totals') == outcome.get('server_after_totals'),
          'Retained beta.2 native comparator does not match the ui.1 smoke result')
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
    check({'candidate/screenshots/ui1-settings-before-native.png', 'candidate/screenshots/native-before.png',
           'candidate/screenshots/native-after.png', 'candidate/screenshots/native-after-close.png',
           'candidate/screenshots/native-after-resync.png'}.issubset(seen), 'Required settings/before/after/close/reopen originals absent')
    limitations = [
        'One ui.1 integration smoke: actual Flow settings Drag off/on and normal exit, then one Accessories experimental protected-slot gather. This is not a full inventory, native, legacy or Unyielding parity matrix.',
        'The exact 89,010-byte ui.1 JAR is reused from run 46940166133 without rebuilding. All native dependencies, initial settings and stock server helper remain unchanged.',
        'Native cursor/crafting state is observed in the rendered client; authoritative item/component conservation is reconciled after close and normal native reopen through read-only stock-server queries.',
        'Anya Storage is present with the approved exact JAR and its cube is unchanged. Its already-passing withdrawal case is retained and is not repeated.',
        'Synthetic setup uses ordinary operator commands. Actual settings entry, controls, crafting placement, gather, close and reopen use physical XTEST input. The server has no Inventory Flow or diagnostic mod and its binaries/configuration are unchanged.',
        'The prior normal/compact visual matrix, earlier integrated/native matrices, legacy launches, latency and headless tests are reused with their original identities. Headless results have no screenshot.',
        'The retained beta.2 native result supplies the exact earlier count/protection comparator; it is not relabeled as a ui.1 run. Other gestures, original Accessories layout, text-focus/movement transitions and full-pack overlays are not newly tested here.',
        'Installed live byte identity and full customized Unyielding parity remain unverified. Keep all four legacy mods; no removal clearance.',
    ]
    summary = {
        'status': 'scoped_ui1_inventory_regression_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url,
        'artifact_name': 'inventory-flow-ui1-inventory-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256,
                      'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_native_comparison': {'run': BASELINE_RUN,
            'commit': 'a34040012efc4906d6359341eb3bf7d99f698d1d',
            'file': 'prior/prior/prior/native-dedicated-summary.json', 'case': baseline, 'reexecuted': False},
        'retained_original_files': len(originals), 'retained_original_captures': 100,
        'settings_visual_matrix_reexecuted': False, 'storage_withdrawal_reexecuted': False,
        'settings_visual_result': 'prior/settings-ui-summary.json',
        'storage_withdrawal_result': 'prior/prior/storage-dedicated-summary.json',
        'original_captures': images, 'integrity_issues': issues, 'limitations': limitations,
        'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'ui-inventory-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = [
        '# Exact ui.1 settings-return inventory regression', '', '**Status: ' + summary['status'] + '**', '',
        'Run: ' + run_url, 'Harness commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
        'Exact JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
        'One new exact ui.1 Accessories gather after actual settings controls and normal exit, on stock NeoForge 21.1.249 / Minecraft 1.21.1 / Java 21.',
        'The server has no Inventory Flow or diagnostic mod. Its binary/launch manifest is unchanged.',
        'Retained beta.2 native comparator: run 46868761315. New ui.1 cursor 20, ordinary sources empty, protected regions unchanged; 35 items and 7 component identities conserved after close/reopen.',
        'Original settings/before/after/close/reopen PNGs accompany native event logs, exact component ledgers and authoritative server reads. Prior visual and Storage passes retain their original run identities.', '',
        '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
        '## Scope and remaining limits', '', *['- ' + limit for limit in limitations], '',
        '## Original captures', '',
        '| Scenario | Original file | Actual run |', '|---|---|---|',
        *['| ' + str(shot.get('scenario', 'diagnostic')) + ' | [' + shot['file'] + '](' + shot['file'] + ') | '
          + str(shot.get('actual_run', shot.get('run'))) + ' |' for shot in images], '',
    ]
    (root / 'UI_INVENTORY_REPORT.md').write_text('\n'.join(report))
    cards = []
    for shot in images:
        cards.append('<section><h2>' + html.escape(str(shot.get('scenario', 'diagnostic'))) + '</h2><p>'
                     + html.escape(str(shot.get('scope', 'Retained original scope'))) + '</p><p>Actual run: '
                     + html.escape(str(shot.get('actual_run', shot.get('run')))) + '</p><p>Commit: '
                     + html.escape(str(shot.get('commit', 'see original index'))) + '</p><p>JAR SHA-256: '
                     + html.escape(str(shot.get('jar_sha256', 'legacy control; see original provenance'))) + '</p><img loading="lazy" alt="Original game capture" src="'
                     + html.escape(shot['file'], quote=True) + '"></section>')
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow exact ui.1 inventory regression</title>'
        '<style>body{font:16px system-ui;max-width:1100px;margin:auto;padding:24px;background:#171b22;color:#eee}img{max-width:100%}section{margin:28px 0}a{color:#9dd3ff}</style>'
        '<h1>Exact ui.1 settings-return inventory regression</h1><p>' + html.escape(summary['status']) + '</p>'
        '<p><a href="UI_INVENTORY_REPORT.md">Full report</a> · <a href="ui-inventory-summary.json">Exact results and provenance</a></p>'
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
