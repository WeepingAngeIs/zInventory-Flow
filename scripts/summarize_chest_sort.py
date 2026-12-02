#!/usr/bin/env python3
"""Gate one exact ui.1 ordinary single-chest sort and retain all previous originals."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_chest_sort import CASE, BASELINE_CASE, BASELINE_RUN, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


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

    reuse = read('chest-sort-reuse.json')
    check(reuse.get('status') == 'verified_reused_ui1_chest_sort', 'Original candidate/evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 529, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/normal-sort-summary.json')
    check(retained.get('status') == 'scoped_normal_inventory_sort_passed'
          and retained.get('integrity_issues') == [], 'Retained normal inventory result changed')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256'],
              'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 118, 'Expected 118 retained original captures')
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
          and client.get('ui_inventory_regression') is False and client.get('native_distribution') is False and client.get('normal_inventory_sort') is False and client.get('chest_sort') is True,
          'Dedicated client scope/identity mismatch')
    check(client.get('runtime_versions', {}).get('minecraft') == '1.21.1'
          and client.get('runtime_versions', {}).get('neoforge') == '21.1.249'
          and client.get('runtime_versions', {}).get('java_major') == 21, 'Client runtime mismatch')
    candidate = client.get('packaged_candidate', {})
    check(candidate.get('sha256') == JAR_SHA256 and candidate.get('candidate_commit') == SOURCE_COMMIT
          and candidate.get('loaded_from_mods') is True, 'Client did not prove exact external packaged JAR')
    rows = client.get('scenario_results', [])
    check(len(rows) == 1 and rows[0].get('id') == CASE if rows else False, 'One required standard-chest sort case not completed')
    row = rows[0] if rows else {}
    outcome = row.get('outcome', {})
    check(outcome.get('owo_runtime_debug') is False and outcome.get('owo_debug_launch_property') == 'false'
          and outcome.get('owo_handshake_override') == 'unset', 'Normal owo production client mode not proven')
    check(row.get('screen_class') == 'net.minecraft.client.gui.screens.inventory.ContainerScreen'
          and row.get('menu_class') == 'net.minecraft.world.inventory.ChestMenu', 'Actual ordinary vanilla chest pair not established')
    required = ('physical_setup_only_existing_items', 'authoritative_before_client_match', 'chest_opened_physically',
                'observed_physical_origin_accepted', 'initial_chest_unsorted', 'ascending_registry_ids_and_merged',
                'region_changed', 'cursor_empty', 'all_player_slots_unchanged_during_sort', 'owned_component_totals_equal',
                'component_distinct_stacks_preserved', 'server_component_totals_equal', 'server_player_slots_unchanged',
                'chest_metadata_and_cube_unchanged', 'no_ground_item_created', 'authoritative_after_client_match',
                'reopened_chest_matches_server', 'reopened_player_matches_server', 'sorted_contents_preserved_after_reopen',
                'cursor_empty_after_reopen', 'fresh_container_id_after_reopen', 'physical_inputs_released',
                'guard_observed', 'function_observed')
    for key in required:
        check(outcome.get(key) is True, 'Chest sort requirement not established: ' + key)
    check(outcome.get('bounded_chest_slots') == [0, 26] and outcome.get('sort_region_size') == 27
          and outcome.get('sorted_chest_counts') == [13, 9, 1]
          and outcome.get('sorted_chest_identities') == ['plain apples', 'differently named apples', 'stone']
          and outcome.get('operation_delta') == 1 and outcome.get('server_confirmed_clicks', 0) > 0
          and str(outcome.get('sort_completion_status', '')).startswith('Complete')
          and row.get('conservation_passed') is True and row.get('protected_unchanged') is True,
          'Expected bounded chest sort and server-confirmed completion not observed')
    before_sort = read('candidate/snapshots/chest-before.json')
    after_sort = read('candidate/snapshots/chest-after-sort.json')
    reopened = read('candidate/snapshots/chest-after-reopen.json')
    check(bool(before_sort.get('owned_component_totals'))
          and before_sort.get('owned_component_totals') == after_sort.get('owned_component_totals')
          == reopened.get('owned_component_totals')
          and sum(before_sort.get('owned_component_totals', {}).values()) == 35
          and len(before_sort.get('owned_component_totals', {})) == 7,
          'Client exact component ledger differs through close/reopen')
    check(len(before_sort.get('player_inventory', [])) == 41
          and before_sort.get('player_inventory') == after_sort.get('player_inventory') == reopened.get('player_inventory'),
          'One of the 41 player slots changed during chest sort/close/reopen')
    check(before_sort.get('cursor') == after_sort.get('cursor') == reopened.get('cursor') == '{}', 'Cursor not empty at a measured boundary')
    check(before_sort.get('container_id') == after_sort.get('container_id')
          and after_sort.get('container_id') != reopened.get('container_id'), 'Measured menu changed or reopen did not create a fresh menu')
    try:
        before_chest, after_chest, reopened_chest = (d['chest_slots'] for d in (before_sort, after_sort, reopened))
        check(len(before_chest) == len(after_chest) == len(reopened_chest) == 27, 'Chest boundary differs')
        expected = [before_chest[1].replace('count:8,', 'count:13,'), before_chest[2], before_chest[0]] + ['{}'] * 24
        check(before_chest[0] == '{count:1,id:"minecraft:stone"}'
              and before_chest[1] == '{count:8,id:"minecraft:apple"}'
              and 'minecraft:custom_name' in before_chest[2] and 'count:9,' in before_chest[2]
              and before_chest[3] == '{count:5,id:"minecraft:apple"}'
              and before_chest[4:] == ['{}'] * 23, 'Before chest identities/counts differ')
        check(after_chest == reopened_chest == expected, 'Exact expected chest component stacks do not persist after reopening')
        player = before_sort['player_inventory']
        check(player[11] == '{count:7,id:"minecraft:apple"}' and player[13] == '{count:1,id:"minecraft:stone"}'
              and all('minecraft:custom_name' in player[i] for i in (0, 2, 39, 40)), 'Occupied player boundary sentinels absent')
    except (KeyError, TypeError, IndexError):
        issues.append('Missing exact chest/player slot snapshots')
    check(outcome.get('server_item_count_before') == outcome.get('server_item_count_after_close')
          == outcome.get('server_item_count_after_reopen') == 35
          and outcome.get('server_component_identities') == 7
          and outcome.get('chest_item_count') == 23 and outcome.get('player_item_count') == 12,
          'Authoritative item totals differ')
    check(bool(outcome.get('server_before_player'))
          and outcome.get('server_before_player') == outcome.get('server_after_player') == outcome.get('server_reopened_player'),
          'Authoritative player slots changed')
    check(bool(outcome.get('server_after_chest'))
          and outcome.get('server_before_chest') != outcome.get('server_after_chest') == outcome.get('server_reopened_chest'),
          'Authoritative chest did not change then persist after reopening')
    check(bool(outcome.get('server_before_totals'))
          and outcome.get('server_before_totals') == outcome.get('server_after_totals') == outcome.get('server_reopened_totals')
          and sum(outcome.get('server_after_totals', {}).values()) == 35
          and len(outcome.get('server_after_totals', {})) == 7, 'Authoritative exact components changed')
    try:
        events = [json.loads(line) for line in (root / 'candidate/events.jsonl').read_text().splitlines()]
        starts = [event['step'] for event in events if event.get('event') == 'step-start']
        check(starts.index('physical-chest-setup-conserved') < starts.index('dedicated-console-before-open')
              < starts.index('open-measured-chest-physical-right-click') < starts.index('record-chest-before')
              < starts.index('physical-middle-click-and-server-acknowledgements') < starts.index('record-chest-sort-after')
              < starts.index('authoritative-closed-chest-conservation') < starts.index('reopen-sorted-chest-physical-right-click')
              < starts.index('authoritative-chest-reopen'), 'Physical chest setup/measurement/reopen sequence differs')
        clicks = [event for event in events if event.get('event') == 'mouse_pressed' and event.get('button') == 2]
        check(len(clicks) == 1 and all(event.get('screen') == row.get('screen_class') for event in clicks),
              'Expected exactly one native middle-click in the actual chest screen')
        check(len([event for event in events if event.get('event') == 'physical-chest-ray-confirmed']) == 3,
              'Physical block ray not proven for setup, measured open and reopen')
        check(all(event.get('screen') in ('none', row.get('screen_class')) for event in events
                  if event.get('event') in ('mouse_pressed', 'mouse_released', 'mouse_dragged', 'physical-camera-delta')),
              'Unexpected normal inventory or native menu activity')
    except (OSError, ValueError, KeyError):
        issues.append('Missing physical chest middle-click sequence')
    counts = outcome.get('physical_event_counts', {})
    check(counts.get('mouse_pressed') == 1 and counts.get('mouse_released') == 1
          and counts.get('mouse_dragged', 0) == 0, 'Measured physical sort click missing')
    before_server = read('server/responses/02-before-open.json')
    after_server = read('server/responses/03-after-close.json')
    reopened_server = read('server/responses/04-after-resync.json')
    for response in (before_server, after_server, reopened_server):
        check(response.get('read_only') is True and response.get('ground_items_absent') is True
              and response.get('synthetic_data_only') is True and response.get('status') == 'completed',
              'Authoritative read-only snapshot missing or unsafe')
    check(bool(before_server.get('cube_snbt'))
          and before_server.get('cube_snbt') == after_server.get('cube_snbt') == reopened_server.get('cube_snbt')
          and before_server.get('inventory_snbt') == after_server.get('inventory_snbt') == reopened_server.get('inventory_snbt')
          and before_server.get('chest_snbt') != after_server.get('chest_snbt') == reopened_server.get('chest_snbt'),
          'Raw authoritative player/cube boundary or sorted chest persistence differs')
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
    check(len(candidates) == 1, 'Unique retained beta.2 chest sort result missing')
    baseline = candidates[0] if candidates else {}
    check(str(baseline_result.get('actual_run')) == str(BASELINE_RUN)
          and baseline.get('protected_unchanged') is True and baseline.get('conservation_passed') is True
          and baseline.get('outcome', {}).get('ascending_registry_ids_and_merged') is True
          and baseline.get('outcome', {}).get('region_changed') is True,
          'Retained integrated chest sort result changed')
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
    check({'candidate/screenshots/chest-before.png', 'candidate/screenshots/chest-after-sort.png',
           'candidate/screenshots/chest-after-close.png', 'candidate/screenshots/chest-after-reopen.png'}.issubset(seen),
          'Required current before/after/close/reopen originals absent')
    limitations = [
        'One standard single chest (27 bounded ordinary container slots), one physical middle-click sort, actual close and physical reopening on exact unchanged external ui.1.',
        'The unchanged approved server setup supplies the existing empty chest and synthetic items. Physical clicks move existing items to the chest before the measured baseline; the measured sort leaves every player slot untouched.',
        'Chest before: one stone, eight plain apples, nine named apples, five plain apples. After and reopened: thirteen plain apples, nine separately named apples, one stone. Seven plain apples and one stone remain in the player inventory alongside four named protected sentinels.',
        'The actual rendered client uses physical XTEST camera/slot input and real block right-clicks. Product public getters only observe completion and the natural block-origin guard; no direct sort action, inventory write, pose override or diagnostic packet.',
        'The dedicated server has the same approved native dependencies and no Inventory Flow or diagnostic mod. Its binaries/launch settings are unchanged; all console observations after synthetic setup are read-only.',
        'Previously passing ui.1 normal inventory, held-cursor guard, Accessories gather/right distribution, settings matrix and Storage withdrawal are retained with original run identities and not repeated.',
        'The older integrated beta.2 chest observation is a comparison with its own candidate, item layout and connection scope, not same-candidate proof or a new A/B control.',
        'Accessories and Anya Storage sorting remain outside supported generic sorting. Their native custom slots were neither opened nor overridden in this case.',
        'No other chest size, other container type, unknown/plugin menu, recipe overlay, new latency injection, movement/typing or full-pack matrix is tested.',
        'Retained headless evidence has logs/results and no screenshot. Current PNGs are original captures from the actual rendered connected client, not a separate demonstration.',
        'Exact current live-installed bytes and customized Unyielding full-pack parity remain unverified. Keep all four legacy mods; no removal or replacement clearance.',
    ]
    summary = {
        'status': 'scoped_chest_sort_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url,
        'artifact_name': 'inventory-flow-chest-sort-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256,
                      'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_integrated_comparison': {'run': BASELINE_RUN,
            'commit': '8e12ffb370a04637dd7768b6cd64a794b5a1971f',
            'file': reuse.get('comparison_result'), 'case': baseline, 'reexecuted': False,
            'comparison_scope': 'Same intended ordinary chest ordering/consolidation; different candidate, item layout and connection scope'},
        'retained_original_files': len(originals), 'retained_original_captures': 118,
        'held_cursor_guard_reexecuted': False, 'normal_inventory_sort_reexecuted': False,
        'settings_visual_matrix_reexecuted': False, 'storage_withdrawal_reexecuted': False,
        'ui1_settings_gather_reexecuted': False, 'ui1_native_distribution_reexecuted': False,
        'normal_inventory_result': 'prior/normal-sort-summary.json',
        'ui1_distribution_result': 'prior/prior/prior/native-distribution-summary.json',
        'ui1_settings_gather_result': 'prior/prior/prior/prior/ui-inventory-summary.json',
        'settings_visual_result': 'prior/prior/prior/prior/prior/settings-ui-summary.json',
        'storage_withdrawal_result': 'prior/prior/prior/prior/prior/prior/storage-dedicated-summary.json',
        'original_captures': images, 'integrity_issues': issues, 'limitations': limitations,
        'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'chest-sort-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = [
        '# Exact ui.1 ordinary single-chest middle-click sort', '', '**Status: ' + summary['status'] + '**', '',
        'Run: ' + run_url, 'Harness commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
        'Exact JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
        'One standard chest sort on Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21, using the actual rendered connected client and unchanged approved disposable server fixture.',
        'Required: one physical middle-click sorts only the 27 ordinary chest slots, merges thirteen plain apples while retaining nine component-distinct apples and one stone, then physically closes and reopens.',
        'Required: all 35 owned items and seven exact component identities survive; all 41 player slots are untouched throughout the measured sort and close/reopen. Authoritative snapshots must agree with the client.',
        'Required: the server has no Inventory Flow or diagnostic mod, no post-setup console writes, and its binary/launch manifest remains unchanged. See status and integrity issues for whether these requirements were established.',
        'Original before/after/closed/reopened PNGs accompany exact JAR provenance, physical event logs, item-component ledgers and read-only server snapshots. Previous passing results are retained, not rerun.', '',
        '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
        '## Scope and remaining limits', '', *['- ' + limit for limit in limitations], '',
        '## Original captures', '',
        '| Scenario | Original file | Actual run |', '|---|---|---|',
        *['| ' + str(shot.get('scenario', 'diagnostic')) + ' | [' + shot['file'] + '](' + shot['file'] + ') | '
          + str(shot.get('actual_run', shot.get('run'))) + ' |' for shot in images], '',
    ]
    (root / 'CHEST_SORT_REPORT.md').write_text('\n'.join(report))
    cards = []
    for shot in images:
        cards.append('<section><h2>' + html.escape(str(shot.get('scenario', 'diagnostic'))) + '</h2><p>'
                     + html.escape(str(shot.get('scope', 'Retained original scope'))) + '</p><p>Actual run: '
                     + html.escape(str(shot.get('actual_run', shot.get('run')))) + '</p><p>Commit: '
                     + html.escape(str(shot.get('commit', 'see original index'))) + '</p><p>JAR SHA-256: '
                     + html.escape(str(shot.get('jar_sha256', 'legacy control; see original provenance'))) + '</p><img loading="lazy" alt="Original game capture" src="'
                     + html.escape(shot['file'], quote=True) + '"></section>')
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow exact ui.1 standard-chest middle-click sort</title>'
        '<style>body{font:16px system-ui;max-width:1100px;margin:auto;padding:24px;background:#171b22;color:#eee}img{max-width:100%}section{margin:28px 0}a{color:#9dd3ff}</style>'
        '<h1>Exact ui.1 standard-chest middle-click sort</h1><p>' + html.escape(summary['status']) + '</p>'
        '<p><a href="CHEST_SORT_REPORT.md">Full report</a> · <a href="chest-sort-summary.json">Exact results and provenance</a></p>'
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
