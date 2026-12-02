#!/usr/bin/env python3
"""Gate one exact ui.1 ordinary chest wheel transfer/control and retain all previous originals."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_chest_wheel import CASE, BASELINE_CASE, BASELINE_RUN, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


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

    reuse = read('chest-wheel-reuse.json')
    check(reuse.get('status') == 'verified_reused_ui1_chest_wheel', 'Original candidate/evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 615, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/storage-movement-summary.json')
    check(retained.get('status') == 'scoped_storage_movement_passed'
          and retained.get('integrity_issues') == [], 'Retained Storage movement result changed')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256'],
              'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 130, 'Expected 130 retained original captures')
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
          and client.get('ui_inventory_regression') is False and client.get('native_distribution') is False and client.get('normal_inventory_sort') is False and client.get('chest_sort') is False and client.get('storage_movement') is False and client.get('chest_wheel') is True,
          'Dedicated client scope/identity mismatch')
    check(client.get('runtime_versions', {}).get('minecraft') == '1.21.1'
          and client.get('runtime_versions', {}).get('neoforge') == '21.1.249'
          and client.get('runtime_versions', {}).get('java_major') == 21, 'Client runtime mismatch')
    candidate = client.get('packaged_candidate', {})
    check(candidate.get('sha256') == JAR_SHA256 and candidate.get('candidate_commit') == SOURCE_COMMIT
          and candidate.get('loaded_from_mods') is True, 'Client did not prove exact external packaged JAR')
    rows = client.get('scenario_results', [])
    check(len(rows) == 1 and rows[0].get('id') == CASE if rows else False, 'One required standard-chest wheel case not completed')
    row = rows[0] if rows else {}
    outcome = row.get('outcome', {})
    check(outcome.get('owo_runtime_debug') is False and outcome.get('owo_debug_launch_property') == 'false'
          and outcome.get('owo_handshake_override') == 'unset', 'Normal owo production client mode not proven')
    check(row.get('screen_class') == 'net.minecraft.client.gui.screens.inventory.ContainerScreen'
          and row.get('menu_class') == 'net.minecraft.world.inventory.ChestMenu', 'Actual ordinary vanilla chest pair not established')
    required = ('wheel_enabled_initially', 'ordinary_non_operator_player', 'physical_setup_only_existing_items',
                'authoritative_before_client_match', 'chest_opened_physically', 'observed_physical_origin_accepted',
                'enabled_direction_observed', 'single_item_transferred', 'other_player_and_chest_slots_unchanged',
                'owned_component_totals_equal', 'component_distinct_stack_preserved', 'cursor_empty',
                'server_component_totals_equal', 'authoritative_after_client_match', 'chest_metadata_and_cube_unchanged',
                'no_ground_item_created', 'wheel_disabled_through_native_ui', 'disabled_control_no_transfer',
                'disabled_control_same_supported_origin', 'disabled_control_all_slots_unchanged',
                'reopened_chest_matches_server', 'reopened_player_matches_server', 'disabled_control_authoritative_unchanged',
                'transfer_preserved_after_reopen', 'fresh_container_id_after_reopen', 'original_config_restored',
                'guard_observed', 'function_observed', 'physical_inputs_released')
    for key in required:
        check(outcome.get(key) is True, 'Chest wheel requirement not established: ' + key)
    check(outcome.get('reverse_scroll') is False and outcome.get('wheel_direction') == -1
          and outcome.get('hovered_chest_slot') == 0 and outcome.get('destination_player_slot') == 10
          and outcome.get('hovered_before') == 8 and outcome.get('hovered_after') == 7
          and outcome.get('destination_before') == 5 and outcome.get('destination_after') == 6
          and outcome.get('enabled_operation_delta') == 1 and outcome.get('disabled_operation_delta') == 0
          and outcome.get('server_confirmed_clicks', 0) > 0
          and str(outcome.get('wheel_completion_status', '')).startswith('Complete')
          and row.get('conservation_passed') is True and row.get('protected_unchanged') is True,
          'Exact enabled transfer direction/counts or disabled control differs')
    names = ['chest-wheel-before', 'chest-wheel-after', 'chest-wheel-disabled-before',
             'chest-wheel-disabled-after', 'chest-wheel-reopened']
    snapshots = [read('candidate/snapshots/' + name + '.json') for name in names]
    before, after, disabled_before, disabled_after, reopened = snapshots
    totals = before.get('owned_component_totals', {})
    check(bool(totals) and sum(totals.values()) == 35 and len(totals) == 7
          and all(d.get('owned_component_totals') == totals for d in snapshots),
          'Exact client owned components changed across the enabled/disabled/reopen boundaries')
    check(all(d.get('cursor') == '{}' for d in snapshots), 'Cursor not empty at a measured boundary')
    check(before.get('container_id') == after.get('container_id')
          and after.get('container_id') != disabled_before.get('container_id')
          and disabled_before.get('container_id') == disabled_after.get('container_id')
          and disabled_after.get('container_id') != reopened.get('container_id'), 'Native menu entry/control/reopen identity differs')
    try:
        chest, player = before['chest_slots'], before['player_inventory']
        check(len(chest) == 27 and len(player) == 41, 'Ordinary chest/player slot bounds differ')
        check(chest[0] == '{count:8,id:"minecraft:apple"}'
              and 'minecraft:custom_name' in chest[1] and 'count:9,' in chest[1]
              and 'id:"minecraft:apple"' in chest[1] and chest[2:] == ['{}'] * 25,
              'Hovered source/component-distinct sentinel differs')
        check(player[9] == player[12] == '{}' and player[10] == '{count:5,id:"minecraft:apple"}'
              and player[11] == '{count:7,id:"minecraft:apple"}' and player[13] == '{count:2,id:"minecraft:stone"}'
              and all('minecraft:custom_name' in player[i] for i in (0, 2, 39, 40)),
              'Compatible destination or protected player sentinels absent')
        expected_chest, expected_player = list(chest), list(player)
        expected_chest[0] = '{count:7,id:"minecraft:apple"}'
        expected_player[10] = '{count:6,id:"minecraft:apple"}'
        for snapshot in snapshots[1:]:
            check(snapshot['chest_slots'] == expected_chest and snapshot['player_inventory'] == expected_player,
                  'Unexpected component or slot mutation after the single transfer/control/reopen')
        nonempty = lambda values: {str(i): value for i, value in enumerate(values) if value != '{}'}
        check(outcome.get('server_before_chest') == nonempty(chest)
              and outcome.get('server_before_player') == nonempty(player)
              and outcome.get('server_after_chest') == outcome.get('server_reopened_chest') == nonempty(expected_chest)
              and outcome.get('server_after_player') == outcome.get('server_reopened_player') == nonempty(expected_player),
              'Authoritative exact slot/component records disagree with rendered client states')
    except (KeyError, TypeError, IndexError):
        issues.append('Missing complete exact chest/player slot snapshots')
    check(outcome.get('server_item_count_before') == outcome.get('server_item_count_after_close')
          == outcome.get('server_item_count_after_reopen') == 35
          and outcome.get('server_component_identities') == 7
          and outcome.get('player_count_before') == 18 and outcome.get('player_count_after') == 19
          and outcome.get('chest_count_before') == 17 and outcome.get('chest_count_after') == 16,
          'Authoritative ownership totals/split differ')
    check(outcome.get('server_before_totals') == outcome.get('server_after_totals')
          == outcome.get('server_reopened_totals') == totals, 'Authoritative component ledger differs')
    original_config, disabled_config, restored_config = (read('candidate/config-' + name + '.json')
                                                        for name in ('before', 'disabled', 'after'))
    check(bool(original_config) and original_config.get('scrollEnabled') is True
          and original_config.get('reverseScroll') is False and original_config == restored_config
          and disabled_config == {**original_config, 'scrollEnabled': False},
          'Native control did not change only Wheel or restore original values')
    wheel_events = read('candidate/wheel-events.json')
    check(isinstance(wheel_events, list) and len(wheel_events) == 2
          and wheel_events == outcome.get('wheel_events'), 'Exactly two native wheel records required')
    for phase, canceled in [('enabled', True), ('disabled', False)]:
        observed = [e for e in wheel_events if e.get('phase') == phase] if isinstance(wheel_events, list) else []
        check(len(observed) == 1 and observed[0].get('delta_y') == -1
              and observed[0].get('hovered_menu_slot') == 0 and observed[0].get('canceled') is canceled
              and observed[0].get('screen') == row.get('screen_class'), 'Native wheel direction/hover/ownership differs: ' + phase)
        counts = outcome.get(phase + '_physical_event_counts', {})
        check(counts.get('mouse_scrolled') == 1 and all(counts.get(k, 0) == 0 for k in
              ('mouse_pressed', 'mouse_released', 'mouse_dragged', 'key_pressed')), 'Non-wheel input in measured probe: ' + phase)
    try:
        events = [json.loads(line) for line in (root / 'candidate/events.jsonl').read_text().splitlines()]
        starts = [e['step'] for e in events if e.get('event') == 'step-start']
        order = ['physical-chest-setup-conserved', 'dedicated-console-before-open',
                 'open-enabled-wheel-chest-physical-right-click', 'record-enabled-wheel-before',
                 'physical-enabled-wheel-down-and-server-acknowledgements', 'record-enabled-wheel-after',
                 'authoritative-enabled-wheel-close', 'native-disable-wheel-toggle-physical-click',
                 'open-disabled-wheel-chest-physical-right-click', 'record-disabled-wheel-before',
                 'physical-disabled-wheel-down', 'record-disabled-wheel-after',
                 'reopen-after-disabled-wheel-physical-right-click', 'authoritative-wheel-disabled-and-reopen',
                 'native-restore-wheel-toggle-physical-click']
        positions = [starts.index(name) for name in order]
        check(positions == sorted(positions), 'Native user-entry wheel/control sequence differs')
        check(not any(e.get('event') == 'mouse_pressed' and e.get('button') == 2 for e in events), 'Unexpected middle-click/sort')
        scrolls = [e for e in events if e.get('event') == 'mouse_scrolled']
        check(len(scrolls) == 2 and [{k: v for k, v in e.items() if k != 'event'} for e in scrolls] == wheel_events,
              'Original physical event log differs from wheel observations')
        check(len([e for e in events if e.get('event') == 'physical-chest-ray-confirmed']) == 4,
              'Expected four physical block openings not established')
        allowed = {'none', row.get('screen_class'), 'net.minecraft.client.gui.screens.PauseScreen',
                   'dev.anya.inventoryflow.client.FlowSettingsScreen'}
        check(all(e.get('screen') in allowed for e in events if e.get('event') in
                  ('mouse_pressed', 'mouse_released', 'mouse_dragged', 'mouse_scrolled', 'physical-camera-delta')),
              'Unexpected inventory/Accessories/Storage screen activity')
    except (OSError, ValueError, KeyError, TypeError):
        issues.append('Missing native wheel/control event sequence')
    before_server = read('server/responses/02-before-open.json')
    after_server = read('server/responses/03-after-close.json')
    reopened_server = read('server/responses/04-after-resync.json')
    for response in (before_server, after_server, reopened_server):
        check(response.get('read_only') is True and response.get('ground_items_absent') is True
              and response.get('synthetic_data_only') is True and response.get('status') == 'completed',
              'Authoritative read-only snapshot missing or unsafe')
    check(bool(before_server.get('cube_snbt'))
          and before_server.get('cube_snbt') == after_server.get('cube_snbt') == reopened_server.get('cube_snbt')
          and before_server.get('inventory_snbt') != after_server.get('inventory_snbt') == reopened_server.get('inventory_snbt')
          and before_server.get('chest_snbt') != after_server.get('chest_snbt') == reopened_server.get('chest_snbt'),
          'Raw authoritative transfer or disabled-control/close/reopen persistence differs')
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
    candidates = [case for case in baseline_result.get('scenario_results', []) if case.get('id') == BASELINE_CASE]
    check(len(candidates) == 1, 'Unique retained beta.2 chest wheel result missing')
    baseline = candidates[0] if candidates else {}
    check(str(baseline_result.get('actual_run')) == str(BASELINE_RUN)
          and baseline.get('protected_unchanged') is True and baseline.get('conservation_passed') is True
          and baseline.get('outcome', {}).get('function_observed') is True
          and baseline.get('outcome', {}).get('wheel_direction') == -1
          and baseline.get('outcome', {}).get('hovered_before') == 8
          and baseline.get('outcome', {}).get('hovered_after') == 7,
          'Retained integrated chest wheel result changed')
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
    required_captures = {'chest-wheel-before', 'chest-wheel-after', 'chest-wheel-after-close',
                         'chest-wheel-disabled-settings', 'chest-wheel-disabled-before',
                         'chest-wheel-disabled-after', 'chest-wheel-reopened'}
    check({'candidate/screenshots/' + name + '.png' for name in required_captures}.issubset(seen),
          'Required enabled/disabled/control/reopen original captures absent')
    limitations = [
        'One ordinary 27-slot physical chest, one downward wheel notch in the existing pack direction over a plain eight-apple source, and the same notch with Wheel disabled through actual settings on exact unchanged ui.1.',
        'Enabled: chest source eight to seven and compatible player slot five to six; named nine-apple sentinel and every other player/chest slot remain unchanged. Disabled: all items and operation count remain unchanged.',
        'All 35 items and seven exact component identities must survive physical close/reopen, with player/chest authoritative totals 18/17 before and 19/16 after. No duplicates, ground items or ghost disagreement are accepted.',
        'Fixture preparation uses only existing approved synthetic items through physical clicks. Actual mouse hover and OS wheel events reach the real ContainerScreen/ChestMenu; status/config/origin are read through public getters. No scrollAt call, inventory/config/pose writes or direct diagnostic packet.',
        'The approved dedicated server and helper remain unchanged, with no Inventory Flow or diagnostic server mod. All post-setup observations are read-only; the binary/launch manifest must match.',
        'All 615 prior files and 130 original captures are retained byte-for-byte. Exact ui.1 normal inventory/chest sorting, Accessories drag and Storage movement, plus previous UI, withdrawal, integrated, legacy and headless evidence are not rerun.',
        'The retained beta.2 integrated wheel case used stone and a different candidate/connection. It retains its original identity; this is not a fresh legacy A/B or full-pack replacement claim.',
        'Upward pull, reverse preference, fractional scaling, multiple notches, other containers, recipe overlays and injected latency are outside this case. Native Accessories/Storage item actions are not opened or overridden.',
        'Current PNGs are original rendered connected-client captures. Retained headless checks have logs/results and no screenshot; no separate visual demo substitutes for them.',
        'No new feature or product rebuild. Current live-installed byte identity and customized Unyielding parity remain unverified. Keep all four legacy mods; no removal clearance.',
    ]
    summary = {
        'status': 'scoped_chest_wheel_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url,
        'artifact_name': 'inventory-flow-chest-wheel-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256,
                      'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_integrated_comparison': {'run': BASELINE_RUN,
            'commit': '8e12ffb370a04637dd7768b6cd64a794b5a1971f',
            'file': reuse.get('comparison_result'), 'case': baseline, 'reexecuted': False,
            'comparison_scope': 'Same intended downward single-item chest transfer; different candidate, stone fixture and integrated connection'},
        'retained_original_files': len(originals), 'retained_original_captures': 130,
        'held_cursor_guard_reexecuted': False, 'normal_inventory_sort_reexecuted': False,
        'settings_visual_matrix_reexecuted': False, 'storage_withdrawal_reexecuted': False,
        'ui1_settings_gather_reexecuted': False, 'ui1_native_distribution_reexecuted': False,
        'single_chest_sort_reexecuted': False, 'storage_movement_reexecuted': False,
        'storage_movement_result': reuse.get('storage_movement_result'),
        'chest_sort_result': reuse.get('chest_sort_result'),
        'normal_inventory_result': reuse.get('normal_inventory_result'),
        'ui1_distribution_result': reuse.get('ui1_distribution_result'),
        'ui1_settings_gather_result': reuse.get('ui1_gather_result'),
        'settings_visual_result': reuse.get('settings_ui_result'),
        'storage_withdrawal_result': reuse.get('latest_storage_result'),
        'original_captures': images, 'integrity_issues': issues, 'limitations': limitations,
        'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'chest-wheel-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = [
        '# Exact ui.1 ordinary chest wheel transfer and disabled control', '', '**Status: ' + summary['status'] + '**', '',
        'Run: ' + run_url, 'Harness commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
        'Exact JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
        'One standard chest wheel transfer/control on Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21, using the actual rendered connected client and unchanged approved disposable server fixture.',
        'Required: one physical downward wheel notch sends exactly one apple from chest eight to seven and player five to six. The same notch with Wheel disabled must cause no transfer or item operation.',
        'Required: all 35 owned items and seven exact component identities survive; only the one chest source and compatible player destination change. Protected slots and named sentinel stay unchanged through disabled control and close/reopen, matching authoritative snapshots.',
        'Required: the server has no Inventory Flow or diagnostic mod, no post-setup console writes, and its binary/launch manifest remains unchanged. See status and integrity issues for whether these requirements were established.',
        'Original enabled/disabled/settings/closed/reopened PNGs accompany exact JAR provenance, physical event logs, item-component ledgers and read-only server snapshots. Previous passing results are retained, not rerun.', '',
        '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
        '## Scope and remaining limits', '', *['- ' + limit for limit in limitations], '',
        '## Original captures', '',
        '| Scenario | Original file | Actual run |', '|---|---|---|',
        *['| ' + str(shot.get('scenario', 'diagnostic')) + ' | [' + shot['file'] + '](' + shot['file'] + ') | '
          + str(shot.get('actual_run', shot.get('run'))) + ' |' for shot in images], '',
    ]
    (root / 'CHEST_WHEEL_REPORT.md').write_text('\n'.join(report))
    cards = []
    for shot in images:
        cards.append('<section><h2>' + html.escape(str(shot.get('scenario', 'diagnostic'))) + '</h2><p>'
                     + html.escape(str(shot.get('scope', 'Retained original scope'))) + '</p><p>Actual run: '
                     + html.escape(str(shot.get('actual_run', shot.get('run')))) + '</p><p>Commit: '
                     + html.escape(str(shot.get('commit', 'see original index'))) + '</p><p>JAR SHA-256: '
                     + html.escape(str(shot.get('jar_sha256', 'legacy control; see original provenance'))) + '</p><img loading="lazy" alt="Original game capture" src="'
                     + html.escape(shot['file'], quote=True) + '"></section>')
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow exact ui.1 standard-chest wheel transfer</title>'
        '<style>body{font:16px system-ui;max-width:1100px;margin:auto;padding:24px;background:#171b22;color:#eee}img{max-width:100%}section{margin:28px 0}a{color:#9dd3ff}</style>'
        '<h1>Exact ui.1 standard-chest wheel transfer</h1><p>' + html.escape(summary['status']) + '</p>'
        '<p><a href="CHEST_WHEEL_REPORT.md">Full report</a> · <a href="chest-wheel-summary.json">Exact results and provenance</a></p>'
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
