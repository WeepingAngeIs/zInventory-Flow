#!/usr/bin/env python3
"""Gate one exact ui.1 native Storage movement/typing/navigation check and retain prior originals."""
from __future__ import annotations

import hashlib
import html
import json
import os
import math
from pathlib import Path
import struct

from prepare_storage_movement import CASE, BASELINE_CASE, BASELINE_RUN, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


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

    reuse = read('storage-movement-reuse.json')
    check(reuse.get('status') == 'verified_reused_ui1_storage_movement', 'Original candidate/evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 564, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/chest-sort-summary.json')
    check(retained.get('status') == 'scoped_chest_sort_passed'
          and retained.get('integrity_issues') == [], 'Retained chest sort result changed')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256'],
              'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 122, 'Expected 122 retained original captures')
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
          and client.get('ui_inventory_regression') is False and client.get('native_distribution') is False and client.get('normal_inventory_sort') is False and client.get('chest_sort') is False and client.get('storage_movement') is True,
          'Dedicated client scope/identity mismatch')
    check(client.get('runtime_versions', {}).get('minecraft') == '1.21.1'
          and client.get('runtime_versions', {}).get('neoforge') == '21.1.249'
          and client.get('runtime_versions', {}).get('java_major') == 21, 'Client runtime mismatch')
    candidate = client.get('packaged_candidate', {})
    check(candidate.get('sha256') == JAR_SHA256 and candidate.get('candidate_commit') == SOURCE_COMMIT
          and candidate.get('loaded_from_mods') is True, 'Client did not prove exact external packaged JAR')
    rows = client.get('scenario_results', [])
    check(len(rows) == 1 and rows[0].get('id') == CASE if rows else False, 'One required native Storage movement case not completed')
    row = rows[0] if rows else {}
    outcome = row.get('outcome', {})
    check(outcome.get('owo_runtime_debug') is False and outcome.get('owo_debug_launch_property') == 'false'
          and outcome.get('owo_handshake_override') == 'unset', 'Normal owo production client mode not proven')
    check(row.get('screen_class') == 'dev.anya.storage.Client$Screen'
          and row.get('menu_class') == 'dev.anya.storage.StoreMenu', 'Actual supported Storage screen/menu not established')
    required = ('movement_initially_disabled', 'ordinary_non_operator_player', 'cube_physically_placed',
                'owner_established_by_native_placement', 'authoritative_before_client_match', 'disabled_movement_suppressed',
                'movement_enabled_through_native_ui', 'enabled_movement_observed', 'native_search_received_input',
                'typing_suppressed_movement', 'native_drawer_opened_in_same_menu', 'drawer_suppressed_movement',
                'native_escape_dismissed_drawer_only', 'close_conservation_passed', 'movement_disabled_through_native_ui',
                'disabled_again_suppressed', 'fresh_native_reopen_matches_server', 'original_config_restored',
                'native_display_slots_remain_locked', 'native_controls_unchanged', 'all_player_and_cube_slots_unchanged',
                'server_component_totals_equal', 'cube_ownership_metadata_unchanged', 'physical_chest_unchanged',
                'no_ground_item_created', 'cursor_empty', 'physical_inputs_released', 'guard_observed', 'function_observed')
    for key in required:
        check(outcome.get(key) is True, 'Native movement requirement not established: ' + key)
    check(outcome.get('audited_movement_binding') == 'key.keyboard.a (left)'
          and outcome.get('flow_item_operation_delta') == 0 and 'a' in outcome.get('native_typed_text', '').lower(),
          'Actual audited typing binding or native-only item action boundary differs')
    probes = read('candidate/movement-probes.json')
    check(probes == outcome.get('movement_probes') and set(probes) ==
          {'default-disabled', 'enabled', 'native-search-typing', 'native-drawer', 'disabled-again'}, 'Movement probe identities differ')
    for name, enabled, allowed in [('default-disabled', False, False), ('enabled', True, True),
                                  ('native-search-typing', True, False), ('native-drawer', True, False),
                                  ('disabled-again', False, False)]:
        probe = probes.get(name, {})
        check(probe.get('physical_A_observed') is True and probe.get('physical_A_released') is True
              and probe.get('gameplay_keys_released') is True and probe.get('expected_movement') is allowed
              and probe.get('movement_globally_enabled') is enabled and probe.get('movement_input_observed') is allowed,
              'Movement/key-state boundary differs: ' + name)
        maximum, settled = probe.get('maximum_client_distance', -1), probe.get('settled_client_distance', -1)
        check(maximum > 0.15 and settled > 0.15 if allowed else 0 <= maximum < 0.01 and 0 <= settled < 0.01,
              'Unexpected client displacement: ' + name)
        frames = probe.get('frames', [])
        check(len(frames) >= 14 and any(frame.get('physical_A') is True for frame in frames)
              and any(frame.get('movement_axis') is True for frame in frames) == allowed,
              'Actual per-tick native input observations missing: ' + name)
        check(probe.get('physical_event_counts', {}).get('key_pressed', 0) >= 1,
              'Native physical key event missing: ' + name)
    check(probes.get('native-search-typing', {}).get('native_search_focused') is True
          and 'a' in probes.get('native-search-typing', {}).get('typed_text', '').lower()
          and probes.get('native-drawer', {}).get('native_drawer_open') is True,
          'Native text/drawer ownership missing')
    response_names = ['03-before-open', '04-before-gesture', '05-after-gesture', '06-after-close', '07-after-resync']
    responses = [read('server/responses/' + name + '.json') for name in response_names]
    for response in responses:
        check(response.get('read_only') is True and response.get('ground_items_absent') is True
              and response.get('synthetic_data_only') is True and response.get('status') == 'completed'
              and isinstance(response.get('position_snbt'), str), 'Authoritative read-only item/position snapshot missing')
    for key in ('inventory_snbt', 'cube_snbt', 'chest_snbt'):
        check(bool(responses[0].get(key)) and all(r.get(key) == responses[0].get(key) for r in responses),
              'Raw authoritative owned items or block metadata changed: ' + key)
    positions = {}
    try:
        for name, response in zip(response_names, responses):
            raw = response['position_snbt'].strip()
            check(raw.startswith('[') and raw.endswith(']'), 'Invalid position list')
            values = [float(value.strip().rstrip('dD')) for value in raw[1:-1].split(',')]
            check(len(values) == 3 and all(math.isfinite(x) for x in values), 'Invalid numeric position')
            positions[name] = values
        distance = lambda a, b: math.hypot(positions[a][0] - positions[b][0], positions[a][2] - positions[b][2])
        expected_distances = {
            'server_disabled_distance': distance('03-before-open', '04-before-gesture'),
            'server_enabled_distance': distance('04-before-gesture', '05-after-gesture'),
            'server_typing_drawer_close_distance': distance('05-after-gesture', '06-after-close'),
            'server_disabled_again_distance': distance('06-after-close', '07-after-resync'),
        }
        for key, value in expected_distances.items():
            check(abs(value - outcome.get(key, -10)) < 0.00001, 'Recorded authoritative movement differs: ' + key)
            check(0.15 < value < 6.0 if key == 'server_enabled_distance' else value < 0.01,
                  'Authoritative movement boundary failed: ' + key)
        check(positions == outcome.get('server_positions'), 'Exact authoritative positions differ from recorded metrics')
    except (KeyError, ValueError, TypeError, IndexError):
        issues.append('Could not verify original authoritative position responses')
    names = ['storage-before', 'storage-enabled-before', 'storage-enabled-after', 'storage-typing',
             'storage-after-close', 'storage-disabled-reopen']
    snapshots = [read('candidate/snapshots/' + name + '.json') for name in names]
    baseline = snapshots[0]
    for snapshot in snapshots:
        for key in ('server_player_inventory', 'server_cube_inventory', 'server_chest_inventory',
                    'server_cube_metadata', 'server_chest_metadata', 'server_owned_component_totals'):
            check(snapshot.get(key) == baseline.get(key), 'Exact component/slot snapshot changed: ' + key)
        check(bool(snapshot.get('server_player_inventory'))
              and snapshot.get('server_player_inventory') == snapshot.get('client_player_inventory')
              and snapshot.get('cursor') == '{}', 'Client player/cursor disagrees with server')
    totals = baseline.get('server_owned_component_totals', {})
    check(sum(totals.values()) == 57 and len(totals) == 10
          and outcome.get('server_item_count_before') == outcome.get('server_item_count_after') == 57
          and outcome.get('server_component_identities') == 10
          and outcome.get('server_player_count') == 35 and outcome.get('server_cube_count') == 22
          and outcome.get('server_before_totals') == outcome.get('server_after_totals') == totals,
          'Exact owned item/component totals differ')
    check(read('candidate/config-before.json') == read('candidate/config-after.json'), 'Native setting toggle changed unrelated preferences or did not restore defaults')
    try:
        events = [json.loads(line) for line in (root / 'candidate/events.jsonl').read_text().splitlines()]
        starts = [event['step'] for event in events if event.get('event') == 'step-start']
        order = ['open-default-disabled-storage-physical-right-click', 'default-disabled-hold-physical-A',
                 'native-enable-toggle-physical-click', 'open-enabled-storage-physical-right-click',
                 'enabled-hold-physical-A', 'focus-actual-native-storage-search', 'native-search-typing-hold-physical-A',
                 'open-native-storage-drawer', 'native-drawer-hold-physical-A', 'native-Escape-dismisses-drawer',
                 'native-disable-toggle-physical-click', 'reopen-disabled-storage-physical-right-click',
                 'disabled-again-hold-physical-A', 'authoritative-disabled-reopen']
        check([starts.index(name) for name in order] == sorted(starts.index(name) for name in order),
              'Native user-entry sequence differs')
        check(not any(e.get('event') == 'mouse_pressed' and e.get('button') == 2 for e in events),
              'Unexpected middle-click/sort in native Storage')
        native_clicks = [e for e in events if e.get('screen') == row.get('screen_class') and e.get('event') == 'mouse_pressed']
        check(bool(native_clicks) and all(e.get('canceled') is False for e in native_clicks),
              'Native Storage pointer input was canceled before its owner handled it')
        check(len([e for e in events if e.get('event') == 'native-movement-probe-complete']) == 5,
              'Required focused movement probes missing')
    except (OSError, ValueError, KeyError):
        issues.append('Missing native physical input sequence')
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
          and server.get('settings_ui_only') is False and server.get('native_storage_case') is True, 'Unapproved server mod set')
    check(server.get('minecraft') == '1.21.1' and server.get('neoforge') == '21.1.249'
          and server.get('java_major') == 21, 'Dedicated runtime mismatch')
    baseline_result = read(reuse.get('comparison_result', 'missing-comparator.json'))
    candidates = [case for case in baseline_result.get('scenario_results', []) if case.get('id') == BASELINE_CASE]
    check(len(candidates) == 1, 'Unique retained beta.2 Storage movement result missing')
    baseline = candidates[0] if candidates else {}
    check(str(baseline_result.get('actual_run')) == str(BASELINE_RUN)
          and baseline.get('protected_unchanged') is True and baseline.get('conservation_passed') is True
          and baseline.get('outcome', {}).get('movement_input_observed') is True
          and baseline.get('outcome', {}).get('server_horizontal_distance', 0) > 0.15,
          'Retained integrated Storage movement result changed')
    typing = [case for case in baseline_result.get('scenario_results', []) if case.get('id') == 'storage-search-typing']
    check(len(typing) == 1 and typing[0].get('outcome', {}).get('guard_observed') is True,
          'Retained integrated native typing guard changed')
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
    required_captures = {'storage-default-disabled', 'storage-movement-opt-in', 'storage-enabled-before', 'storage-enabled-after',
                         'storage-search-typing', 'storage-native-drawer', 'storage-after-close', 'storage-disabled-reopen'}
    check({'candidate/screenshots/' + name + '.png' for name in required_captures}.issubset(seen),
          'Required native movement/typing/navigation original captures absent')
    limitations = [
        'One exact ui.1 package on the supported self-owned physical Anya Storage 0.3.0-beta.9-camera cube view, using Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.',
        'Default disabled and disabled-again native A inputs must not move. Native opt-in must permit actual client and authoritative-server displacement. Native search and open drawer must retain keyboard ownership while globally enabled.',
        'A/left is the audited active binding and keeps the measured motion in open space. The retained beta.2 comparison used W/forward in an integrated fixture; it is not relabeled as this exact candidate or a new legacy A/B run.',
        'Native Storage actions tested here are search typing/clearing and drawer open/Escape navigation. The passed item withdrawal is retained, not repeated; favorites, grid wheel, transfers, remote/tablet and permission boundaries are not added to this claim.',
        'All 57 owned items and ten exact component identities must remain unchanged, including every player/cube slot and cube ownership metadata through actual close/reopen. Native instruction lore decorates display proxies and is not counted as owned item data.',
        'The existing dedicated helper adds only conditional read-only Pos queries to its existing observation sequence. Original setup/seed, packages and server binaries/launch settings are unchanged; the server has no Inventory Flow or diagnostic mod.',
        'Movement toggles use actual physical pause-menu/settings buttons; typed characters and native drawer controls use physical input. Product configuration/status is only read by the diagnostic; no direct movement/slot/config mutation or packet construction.',
        'Previously passing exact normal inventory/chest sort, Accessories drag, owned UI matrix and Storage withdrawal are retained byte-for-byte, along with older integrated/legacy/headless evidence. No completed matrix is rerun.',
        'Current original PNGs are actual rendered connected-client captures; retained headless checks have logs/results and no screenshot.',
        'No new sorting is enabled or performed in Storage or Accessories. Keep all four old mods. No full customized Unyielding or current live-installed byte-identity/removal parity is claimed.',
    ]
    summary = {
        'status': 'scoped_storage_movement_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url,
        'artifact_name': 'inventory-flow-storage-movement-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256,
                      'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_integrated_comparison': {'run': BASELINE_RUN,
            'commit': '8e12ffb370a04637dd7768b6cd64a794b5a1971f',
            'file': reuse.get('comparison_result'), 'case': baseline, 'reexecuted': False,
            'comparison_scope': 'Same intended native movement/typing ownership; different candidate, W versus A input and integrated versus dedicated connection'},
        'retained_original_files': len(originals), 'retained_original_captures': 122,
        'held_cursor_guard_reexecuted': False, 'normal_inventory_sort_reexecuted': False,
        'settings_visual_matrix_reexecuted': False, 'storage_withdrawal_reexecuted': False,
        'ui1_settings_gather_reexecuted': False, 'ui1_native_distribution_reexecuted': False,
        'single_chest_sort_reexecuted': False,
        'chest_sort_result': 'prior/chest-sort-summary.json',
        'normal_inventory_result': 'prior/prior/normal-sort-summary.json',
        'ui1_distribution_result': 'prior/prior/prior/prior/native-distribution-summary.json',
        'ui1_settings_gather_result': 'prior/prior/prior/prior/prior/ui-inventory-summary.json',
        'settings_visual_result': 'prior/prior/prior/prior/prior/prior/settings-ui-summary.json',
        'storage_withdrawal_result': 'prior/prior/prior/prior/prior/prior/prior/storage-dedicated-summary.json',
        'original_captures': images, 'integrity_issues': issues, 'limitations': limitations,
        'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'storage-movement-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = [
        '# Exact ui.1 native Storage movement, typing and controls', '', '**Status: ' + summary['status'] + '**', '',
        'Run: ' + run_url, 'Harness commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
        'Exact JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
        'One native Storage screen on Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21, using the actual rendered connected client and approved disposable owned-cube fixture.',
        'Required: native movement works only after actual UI opt-in; native search typing and drawer navigation retain input ownership; disabling again suppresses movement. Server Pos reads independently verify the movement boundary.',
        'Required: all 57 owned items and ten exact component identities remain unchanged through normal close and actual reopen, including protected player slots, cube source slots and ownership metadata.',
        'Required: no Flow item operation starts, no native sorting is added, no server product/diagnostic mod is installed, and binary/launch manifests remain unchanged. See result status and integrity issues for whether each requirement was established.',
        'Original native off/on/search/drawer/close/reopen captures accompany physical event logs, per-tick input observations, exact item ledgers and authoritative position responses. Earlier passing evidence is retained without rerunning it.', '',
        '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
        '## Scope and remaining limits', '', *['- ' + limit for limit in limitations], '',
        '## Original captures', '',
        '| Scenario | Original file | Actual run |', '|---|---|---|',
        *['| ' + str(shot.get('scenario', 'diagnostic')) + ' | [' + shot['file'] + '](' + shot['file'] + ') | '
          + str(shot.get('actual_run', shot.get('run'))) + ' |' for shot in images], '',
    ]
    (root / 'STORAGE_MOVEMENT_REPORT.md').write_text('\n'.join(report))
    cards = []
    for shot in images:
        cards.append('<section><h2>' + html.escape(str(shot.get('scenario', 'diagnostic'))) + '</h2><p>'
                     + html.escape(str(shot.get('scope', 'Retained original scope'))) + '</p><p>Actual run: '
                     + html.escape(str(shot.get('actual_run', shot.get('run')))) + '</p><p>Commit: '
                     + html.escape(str(shot.get('commit', 'see original index'))) + '</p><p>JAR SHA-256: '
                     + html.escape(str(shot.get('jar_sha256', 'legacy control; see original provenance'))) + '</p><img loading="lazy" alt="Original game capture" src="'
                     + html.escape(shot['file'], quote=True) + '"></section>')
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow exact ui.1 native Storage movement</title>'
        '<style>body{font:16px system-ui;max-width:1100px;margin:auto;padding:24px;background:#171b22;color:#eee}img{max-width:100%}section{margin:28px 0}a{color:#9dd3ff}</style>'
        '<h1>Exact ui.1 native Storage movement</h1><p>' + html.escape(summary['status']) + '</p>'
        '<p><a href="STORAGE_MOVEMENT_REPORT.md">Full report</a> · <a href="storage-movement-summary.json">Exact results and provenance</a></p>'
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
