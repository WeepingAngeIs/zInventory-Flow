#!/usr/bin/env python3
"""Gate one native consecutive sort sequence; retain exact earlier cases and original evidence."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_normal_sort_repeat import CASE, BASELINE_CASE, BASELINE_RUN, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


def main() -> int:
    root = Path('parity-evidence')
    root.mkdir(exist_ok=True)
    issues, images = [], []
    commit, run = os.environ['GITHUB_SHA'], os.environ['GITHUB_RUN_ID']
    run_url = 'https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/' + run

    def read(name: str):
        try:
            return json.loads((root / name).read_text())
        except (OSError, ValueError, TypeError):
            issues.append('Missing or invalid ' + str(name))
            return {}

    def check(condition: bool, message: str) -> None:
        if not condition:
            issues.append(message)

    reuse = read('normal-sort-repeat-reuse.json')
    check(reuse.get('status') == 'verified_reused_ui1_normal_sort_repeat', 'Exact candidate/evidence reuse not established')
    originals = reuse.get('original_files', [])
    check(len(originals) == 774, 'Retained file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/normal-sort-off-summary.json')
    check(retained.get('status') == 'scoped_normal_sort_off_passed' and retained.get('integrity_issues') == [],
          'Latest retained OFF result changed')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256'],
              'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 149, 'Expected 149 retained original captures')
    fixture = read('fixture-provenance.json')
    product = root / 'jar' / JAR
    check(product.is_file() and product.stat().st_size == JAR_SIZE
          and hashlib.sha256(product.read_bytes()).hexdigest() == JAR_SHA256, 'Exact packaged JAR mismatch')
    check(fixture.get('candidate_rebuilt') is False and fixture.get('candidate_commit') == SOURCE_COMMIT
          and fixture.get('normal_inventory_sort_repeat') is True, 'Unexpected candidate rebuild/scope')
    client = read('candidate/result.json')
    check(client.get('status') == 'completed_observations' and client.get('infrastructure_success') is True,
          'Native client incomplete: ' + str(client.get('failed_stage', 'no completed result')))
    check(client.get('commit') == commit and str(client.get('actual_run')) == run
          and client.get('input_method') == 'physical_x11' and client.get('integrated_server') is False
          and client.get('normal_inventory_sort_repeat') is True, 'Native second-sort sequence identity/scope differs')
    for key in ('normal_inventory_sort', 'normal_inventory_sort_off', 'chest_sort', 'chest_wheel', 'chest_wheel_up', 'chest_wheel_full',
                'storage_movement', 'ui_inventory_regression', 'native_distribution'):
        check(client.get(key) is False, 'Unexpected extra case scope: ' + key)
    runtime = client.get('runtime_versions', {})
    check(runtime.get('minecraft') == '1.21.1' and runtime.get('neoforge') == '21.1.249'
          and runtime.get('java_major') == 21, 'Client runtime mismatch')
    candidate = client.get('packaged_candidate', {})
    check(candidate.get('sha256') == JAR_SHA256 and candidate.get('candidate_commit') == SOURCE_COMMIT
          and candidate.get('loaded_from_mods') is True, 'Client did not load exact external packaged ui.1')
    rows = client.get('scenario_results', [])
    check(len(rows) == 1 and rows[0].get('id') == CASE if rows else False, 'Exactly one native consecutive-sort case required')
    row = rows[0] if rows else {}
    outcome = row.get('outcome', {})
    screen = 'net.minecraft.client.gui.screens.inventory.InventoryScreen'
    check(row.get('screen_class') == screen and row.get('conservation_passed') is True
          and row.get('protected_unchanged') is True, 'Ordinary inventory conservation/protection not established')
    required = ('ordinary_non_operator_player', 'normal_screen_opened_physically', 'authoritative_before_client_match',
                'initial_main_region_unsorted', 'exact_enabled_control_reused', 'first_sort_repeated_as_sequence_setup',
                'same_unsorted_fixture_as_retained_first_sort', 'held_cursor_negative_control_reused',
                'ascending_registry_ids_and_merged', 'region_changed', 'cursor_empty',
                'protected_slots_unchanged_during_sort', 'owned_component_totals_equal', 'first_sort_matches_retained_result',
                'second_sort_idempotent', 'second_all_slots_cursor_components_unchanged', 'second_state_id_unchanged',
                'same_screen_and_menu_through_both_clicks', 'server_component_totals_equal', 'server_protected_slots_unchanged',
                'physical_chest_and_cube_unchanged', 'no_ground_item_created', 'authoritative_after_client_match',
                'normal_crafting_returned_once', 'closed_inventory_matches_retained_first_sort',
                'reopened_inventory_matches_server', 'sorted_order_preserved_after_reopen',
                'cursor_and_crafting_empty_after_reopen', 'original_config_unchanged', 'guard_observed',
                'function_observed', 'physical_inputs_released')
    for key in required:
        check(outcome.get(key) is True, 'Required observation missing: ' + key)
    check(outcome.get('owo_runtime_debug') is False and outcome.get('owo_debug_launch_property') == 'false'
          and outcome.get('owo_handshake_override') == 'unset', 'Pinned production owo network mode not established')
    check(outcome.get('operation_delta') == 1 and outcome.get('server_confirmed_clicks') == 12
          and outcome.get('sort_completion_status') == 'Complete (server confirmed)'
          and outcome.get('main_occupied_before') == 5 and outcome.get('main_empty_before') == 22
          and outcome.get('main_occupied_after_first') == 3 and outcome.get('main_empty_after_first') == 24
          and outcome.get('second_operation_delta') == outcome.get('second_completed_click_delta') == 0
          and outcome.get('second_noop_observation_ticks', 0) >= 60
          and outcome.get('second_sort_status') == 'Sorting main inventory: nothing to move'
          and outcome.get('bounded_main_inventory_slots') == [9, 35] and outcome.get('sort_region_size') == 27,
          'First-sort setup or enabled second-sort no-op differs')
    positive = read(reuse.get('comparison_result', 'missing-enabled-result'))
    positive_rows = [r for r in positive.get('scenario_results', []) if r.get('id') == BASELINE_CASE]
    check(len(positive_rows) == 1, 'Unique retained enabled case missing')
    enabled = positive_rows[0] if positive_rows else {}
    enabled_outcome = enabled.get('outcome', {})
    check(str(positive.get('actual_run')) == str(BASELINE_RUN)
          and positive.get('commit') == '55c8202c3e27741db93d703a1a66763adb17b9cf'
          and positive.get('status') == 'completed_observations'
          and positive.get('packaged_candidate', {}).get('sha256') == JAR_SHA256
          and enabled.get('conservation_passed') is True and enabled.get('protected_unchanged') is True
          and enabled_outcome.get('operation_delta') == 1 and enabled_outcome.get('server_confirmed_clicks') == 12
          and enabled_outcome.get('sorted_main_counts') == [20, 9, 1]
          and enabled_outcome.get('sorted_main_counts_after_reopen') == [20, 9, 2]
          and outcome.get('first_sort_repeated_as_sequence_setup') is True, 'Retained exact enabled sort differs')
    negative = read(reuse.get('held_cursor_result', 'missing-cursor-result'))
    guard = negative.get('observed_metrics', {}).get('held_cursor_negative_control', {})
    check(negative.get('actual_run') == '46960065778'
          and negative.get('commit') == '0fa09df18e4de655f4a998e60e831cebb5661903'
          and negative.get('failed_stage') == 'authoritative-closed-conservation'
          and negative.get('packaged_candidate', {}).get('sha256') == JAR_SHA256
          and guard.get('held_count') == 8 and guard.get('operation_not_started') is True
          and guard.get('unchanged') is True and guard.get('status') == 'Place the held stack before sorting'
          and outcome.get('held_cursor_negative_control') == guard
          and outcome.get('held_cursor_negative_control_reexecuted') is False, 'Retained cursor guard differs')
    negative_directory = Path(reuse.get('held_cursor_result', 'missing')).parent
    check(read(str(negative_directory / 'snapshots/sort-held-before.json'))
          == read(str(negative_directory / 'snapshots/sort-held-refused.json')), 'Retained cursor guard snapshots differ')
    snapshots = [read('candidate/snapshots/sort-repeat-' + n + '.json') for n in ('before', 'first', 'second', 'reopened')]
    before, first, second, reopened = snapshots
    retained_before = read(reuse.get('enabled_before_snapshot', 'missing-enabled-before'))
    retained_after = read(str(Path(reuse.get('comparison_result', 'missing')).parent / 'snapshots/normal-after-sort.json'))
    fields = ('player_inventory', 'crafting_inputs', 'crafting_output_preview', 'cursor', 'owned_component_totals')
    for field in fields:
        check(before.get(field) is not None and before.get(field) == retained_before.get(field),
              'First-sort setup differs from retained baseline: ' + field)
        check(first.get(field) is not None and first.get(field) == second.get(field) == retained_after.get(field),
              'Consecutive second sort changed the exact first-sort result: ' + field)
    totals = before.get('owned_component_totals', {})
    check(len(totals) == 7 and sum(totals.values()) == 35
          and all(d.get('owned_component_totals') == totals and d.get('cursor') == '{}' for d in snapshots),
          'Owned components or cursor changed across first/second/close/reopen')
    check(first.get('container_id') == second.get('container_id') == before.get('container_id')
          and first.get('server_state_id') is not None and first.get('server_state_id') == second.get('server_state_id')
          == outcome.get('second_before_state_id') == outcome.get('second_after_state_id'), 'Second sort changed menu/state identity')
    try:
        initial, sorted_player = before['player_inventory'], first['player_inventory']
        craft = ['{count:1,id:"minecraft:stone"}', '{}', '{}', '{}']
        check(len(initial) == len(sorted_player) == 41 and all(d['crafting_inputs'] == craft
              and d['crafting_output_preview'] == '{count:1,id:"minecraft:stone_button"}' for d in snapshots[:3]),
              'Protected crafting before/first/second state differs')
        check(initial[9] == '{count:1,id:"minecraft:stone"}' and initial[10] == '{count:5,id:"minecraft:apple"}'
              and initial[11] == '{count:7,id:"minecraft:apple"}' and initial[14] == '{count:8,id:"minecraft:apple"}'
              and initial[13] == '{}' and 'minecraft:custom_name' in initial[12] and 'count:9,' in initial[12]
              and sum(v != '{}' for v in initial[9:36]) == 5
              and all('minecraft:custom_name' in initial[i] for i in (0, 2, 39, 40)), 'Approved partial-inventory baseline differs')
        check(sorted_player[9] == '{count:20,id:"minecraft:apple"}' and sorted_player[10] == initial[12]
              and sorted_player[11] == '{count:1,id:"minecraft:stone"}' and sorted_player[12:36] == ['{}'] * 24,
              'First sort did not reach exact consolidated component-sensitive order')
        for d in snapshots[1:]:
            check(all(d['player_inventory'][i] == initial[i] for i in range(41) if i < 9 or i >= 36),
                  'Protected player slot changed during first/second/reopen')
        expected_closed = list(sorted_player); expected_closed[11] = '{count:2,id:"minecraft:stone"}'
        check(reopened['player_inventory'] == expected_closed and reopened['crafting_inputs'] == ['{}'] * 4
              and reopened['crafting_output_preview'] == '{}', 'Reopen differs beyond the single normal crafting return')
        expected_server = {str(i): v for i, v in enumerate(expected_closed) if v != '{}'}
        check(outcome.get('server_after_inventory') == outcome.get('server_reopened_inventory') == expected_server,
              'Authoritative closed/reopened slot/component inventory differs from the completed sequence')
    except (KeyError, TypeError, IndexError):
        issues.append('Incomplete consecutive-sort snapshots')
    check(outcome.get('server_before_totals') == outcome.get('server_after_totals') == totals
          and outcome.get('server_item_count_before') == outcome.get('server_item_count_after_close')
          == outcome.get('server_item_count_after_reopen') == 35 and outcome.get('server_component_identities') == 7
          and outcome.get('crafting_return_merged_into_main_slot') == 11 and outcome.get('stone_count_after_close') == 2,
          'Authoritative totals or normal crafting return differ')
    original_config, final_config = (read('candidate/config-' + n + '.json') for n in ('before', 'after'))
    check(bool(original_config) and original_config.get('sortEnabled') is True and final_config == original_config,
          'Enabled sort preferences changed during the sequence')
    middle = read('candidate/middle-events.json')
    check(isinstance(middle, list) and len(middle) == 2 and middle == outcome.get('middle_events'), 'Exactly two native middle-click records required')
    if isinstance(middle, list) and len(middle) == 2:
        check([e.get('phase') for e in middle] == ['first_sort', 'second_sort'] and middle[0].get('tick', 0) < middle[1].get('tick', 0)
              and all(e.get('button') == 2 and e.get('hovered_menu_slot') == 9 and e.get('canceled') is True
                      and e.get('screen') == screen for e in middle), 'Enabled first/second native input ownership differs')
    for key in ('physical_event_counts', 'second_physical_event_counts'):
        counts = outcome.get(key, {})
        check(counts.get('mouse_pressed') == counts.get('mouse_released') == 1
              and all(counts.get(k, 0) == 0 for k in ('mouse_dragged', 'key_pressed', 'mouse_scrolled')), 'Extra measured input: ' + key)
    try:
        events = [json.loads(line) for line in (root / 'candidate/events.jsonl').read_text().splitlines()]
        starts = [e['step'] for e in events if e.get('event') == 'step-start']
        order = ['open-normal-inventory-physical-E', 'reuse-exact-enabled-and-cursor-controls',
                 'record-sort-operation-boundary', 'physical-middle-click-and-server-acknowledgements', 'record-normal-sort-after',
                 'record-second-sort-boundary', 'physical-second-middle-click-idempotence', 'record-second-sort-after',
                 'authoritative-closed-conservation', 'reopen-normal-inventory-physical-E',
                 'authoritative-normal-reopen', 'final-physical-release-and-result']
        positions = [starts.index(name) for name in order]
        check(positions == sorted(positions), 'Native consecutive-sort user-entry sequence differs')
        presses = [e for e in events if e.get('event') == 'mouse_pressed' and e.get('button') == 2]
        check(len(presses) == 2 and all(e.get('canceled') is True for e in presses)
              and [e.get('tick') for e in presses] == [e.get('tick') for e in middle], 'Original middle-click event log differs')
        between = starts[starts.index('record-normal-sort-after'):starts.index('record-second-sort-after')]
        check(not any('close' in name or 'reopen' in name for name in between), 'Menu was closed between first and second sorts')
        check('physical-middle-click-with-held-cursor' not in starts and not any('native-disable' in name for name in starts)
              and not any(e.get('event') == 'mouse_scrolled' for e in events), 'Unrelated passed guard/OFF/wheel case repeated')
        check(all(e.get('screen') in {'none', screen} for e in events if e.get('event') in ('mouse_pressed', 'mouse_released', 'mouse_dragged')),
              'Unexpected other native inventory screen activity')
    except (OSError, ValueError, KeyError, TypeError):
        issues.append('Missing native consecutive-sort event sequence')
    responses = [read('server/responses/' + n + '.json') for n in ('02-before-open', '03-after-close', '04-after-resync')]
    for response in responses:
        check(response.get('read_only') is True and response.get('ground_items_absent') is True
              and response.get('synthetic_data_only') is True and response.get('status') == 'completed', 'Authoritative safe read missing')
    check(bool(responses[0].get('chest_snbt')) and bool(responses[0].get('cube_snbt'))
          and all(responses[0].get(k) == d.get(k) for k in ('chest_snbt', 'cube_snbt') for d in responses)
          and responses[1].get('inventory_snbt') == responses[2].get('inventory_snbt'), 'Authoritative untouched containers or reopened inventory changed')
    server = read('server/server-provenance.json')
    stopped = read('server/server-stopped.json')
    binary = read('server/server-binaries-before.json')
    check(bool(binary) and binary == read('server/server-binaries-after.json')
          and stopped.get('binaries_and_launch_settings_unchanged') is True, 'Server binary/launch settings changed')
    check(stopped.get('stopped') is True and stopped.get('server_exit_code') == stopped.get('helper_exit_code') == 0,
          'Dedicated server/helper did not complete cleanly')
    check(server.get('inventory_flow_installed') is False and server.get('diagnostic_mod_installed') is False
          and server.get('server_packages_verified_before_client') is True
          and server.get('server_packages') == fixture.get('server_packages') and server.get('native_storage_case') is False,
          'Unapproved dedicated package set')
    check(server.get('minecraft') == '1.21.1' and server.get('neoforge') == '21.1.249' and server.get('java_major') == 21,
          'Dedicated runtime mismatch')
    try:
        transcript = [json.loads(line) for line in (root / 'server/console-transcript.jsonl').read_text().splitlines()]
        observing = False
        for entry in transcript:
            if entry['phase'].startswith('read_only_'):
                observing = True
            if observing:
                check(entry['phase'].startswith('read_only_') and entry['command'].startswith('data get '), 'Console mutation after observation boundary')
        check(observing, 'Read-only authoritative transcript absent')
    except (OSError, ValueError, KeyError):
        issues.append('Invalid authoritative transcript')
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
            issues.append('Original capture missing: ' + item['file'])
            continue
        data = path.read_bytes()
        check(data[:8] == b'\x89PNG\r\n\x1a\n' and len(data) > 24, 'Invalid original PNG')
        images.append({**item, 'actual_run': run_url, 'jar_sha256': JAR_SHA256, 'candidate_source_commit': SOURCE_COMMIT,
                       'reused': False, 'original_unedited': True, 'sha256': hashlib.sha256(data).hexdigest(),
                       'pixels': list(struct.unpack('>II', data[16:24])), 'status': 'Original consecutive-sort capture'})
    required_captures = {'sort-repeat-before', 'sort-repeat-first', 'sort-repeat-second', 'sort-repeat-reopened'}
    check({'candidate/screenshots/' + n + '.png' for n in required_captures}.issubset(seen), 'Required original before/first/second/reopen captures absent')
    limits = [
        'One consecutive native middle-click sequence on exact unchanged ui.1. The first invocation is required setup for the second-click boundary, not a separate rerun matrix. Its before/after slots and components must match retained run 46962422019.',
        'Five of 27 main slots are occupied initially; the first sort consolidates to three. Populated hotbar, helmet, offhand and crafting input/output remain protected; the cursor is empty.',
        'The second invocation occurs after first-sort server confirmation in the same open screen/menu, remains consumed by the enabled feature, reports Sorting main inventory: nothing to move, and must produce zero new operations/completed clicks with every slot/component/cursor and menu state unchanged.',
        'All 35 items across seven component identities must survive normal close/reopen. Vanilla returns one crafting stone to main slot eleven, matching the retained single-sort closed state. Ground items remain absent.',
        'The exact held-cursor safeguard from run 46960065778 and OFF control from run 47015973434 are retained without rerun. The historical cursor subcase passed before a later diagnostic failure; that whole workflow is not relabeled green.',
        'The separate unchanged approved server has no Inventory Flow or diagnostic mod. Server/input helpers, synthetic seed, dependencies and product bytes remain unchanged.',
        'All 774 prior files and 149 captures remain unchanged. OFF, held-cursor, chest-wheel, Storage, Accessories, settings-size, legacy, integrated and headless matrices are not repeated.',
        'Current captures show actual rendered connected-client activity. Retained headless checks have logs/results and no screenshot; no separate visual demo substitutes for them.',
        'Other occupancy layouts, rapid/in-flight double-clicks, custom slots, overlays, injected latency/adversarial traffic, user installs and full-pack parity remain outside this one boundary. No new feature or product rebuild; keep all four legacy mods, with no replacement clearance.',
    ]
    summary = {
        'status': 'scoped_normal_sort_repeat_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url, 'artifact_name': 'inventory-flow-normal-sort-repeat-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256, 'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_enabled_control': {'run': BASELINE_RUN, 'commit': positive.get('commit'), 'file': reuse.get('comparison_result'), 'case': enabled, 'original_evidence_preserved': True, 'reexecuted_as_sequence_setup': True, 'separate_matrix_reexecuted': False},
        'retained_cursor_guard': {'run': '46960065778', 'commit': negative.get('commit'), 'file': reuse.get('held_cursor_result'), 'observation': guard, 'reexecuted': False},
        'retained_original_files': len(originals), 'retained_original_captures': 149,
        'normal_inventory_sort_reexecuted': True, 'first_sort_purpose': 'Necessary setup for the consecutive second-click boundary; no separate matrix rerun', 'held_cursor_guard_reexecuted': False,
        'chest_wheel_down_reexecuted': False, 'chest_wheel_up_reexecuted': False, 'chest_wheel_disabled_reexecuted': False,
        'chest_wheel_full_reexecuted': False, 'storage_movement_reexecuted': False,
        **{k: reuse.get(k) for k in ('normal_sort_off_result', 'chest_wheel_full_result', 'chest_wheel_up_result', 'chest_wheel_result', 'storage_movement_result',
                                   'chest_sort_result', 'normal_inventory_result', 'ui1_distribution_result', 'ui1_gather_result',
                                   'settings_ui_result', 'latest_storage_result')},
        'original_captures': images, 'integrity_issues': issues, 'limitations': limits, 'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'normal-sort-repeat-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = [
        '# Exact ui.1 consecutive normal-inventory sort idempotence', '', '**Status: ' + summary['status'] + '**', '',
        'Run: ' + run_url, 'Diagnostic commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
        'Exact JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
        'One new consecutive second-sort boundary, with the first invocation as required setup. Exact first-sort states match the retained enabled result; prior OFF/cursor and other cases are retained.',
        'Required: first native sort conserves components and protected slots; second native middle-click is an enabled no-op on the same open menu; 35 items/seven identities survive normal close/reopen and match the unchanged dedicated server.', '',
        '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
        '## Scope and limits', '', *['- ' + limit for limit in limits], '',
        '## Original captures', '', '| Scenario | File | Actual run |', '|---|---|---|',
        *['| ' + str(shot.get('scenario', 'diagnostic')) + ' | [' + shot['file'] + '](' + shot['file'] + ') | '
          + str(shot.get('actual_run', shot.get('run'))) + ' |' for shot in images], '',
    ]
    (root / 'NORMAL_SORT_REPEAT_REPORT.md').write_text('\n'.join(report))
    cards = ['<section><h2>' + html.escape(str(shot.get('scenario', 'diagnostic'))) + '</h2><p>'
             + html.escape(str(shot.get('scope', 'Retained original scope'))) + '</p><p>Actual run: '
             + html.escape(str(shot.get('actual_run', shot.get('run')))) + '</p><p>Commit: '
             + html.escape(str(shot.get('commit', 'see original index'))) + '</p><p>JAR SHA-256: '
             + html.escape(str(shot.get('jar_sha256', 'legacy control; see provenance')))
             + '</p><img loading="lazy" alt="Original in-game capture" src="' + html.escape(shot['file'], quote=True) + '"></section>' for shot in images]
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow exact ui.1 consecutive sort</title>'
        '<style>body{font:16px system-ui;max-width:1100px;margin:auto;padding:24px;background:#171b22;color:#eee}img{max-width:100%}section{margin:28px 0}a{color:#9dd3ff}</style>'
        '<h1>Exact ui.1 consecutive sort idempotence</h1><p>' + html.escape(summary['status']) + '</p>'
        '<p><a href="NORMAL_SORT_REPEAT_REPORT.md">Report</a> · <a href="normal-sort-repeat-summary.json">Exact results and provenance</a></p>'
        '<p>Original captures retain their actual run, scope and JAR. Headless checks have no screenshot. Keep all four legacy mods.</p>' + ''.join(cards))
    hashes = [hashlib.sha256(p.read_bytes()).hexdigest() + '  ' + str(p.relative_to(root))
              for p in sorted(root.rglob('*')) if p.is_file() and p != root / 'SHA256SUMS']
    (root / 'SHA256SUMS').write_text('\n'.join(hashes) + '\n')
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as stream:
            stream.write('\n'.join(report[:report.index('## Original captures')]))
    print(json.dumps({'status': summary['status'], 'integrity_issues': issues, 'original_captures': len(images),
                      'candidate_sha256': JAR_SHA256, 'removal_clearance': False}))
    return 1 if issues else 0


if __name__ == '__main__':
    raise SystemExit(main())
