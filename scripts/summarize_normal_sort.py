#!/usr/bin/env python3
"""Gate one exact ui.1 normal-inventory middle-click sort and retain original evidence."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_normal_sort import CASE, BASELINE_CASE, BASELINE_RUN, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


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

    reuse = read('normal-sort-reuse.json')
    check(reuse.get('status') == 'verified_reused_ui1_normal_sort', 'Original candidate/evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 494, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/normal-sort-summary.json')
    prior_client = read('prior/candidate/result.json')
    prior_native = read('prior/prior/native-distribution-summary.json')
    completed = read('prior/prior/prior/prior/prior/storage-dedicated-summary.json')
    check(retained.get('status') == 'incomplete'
          and prior_client.get('failed_stage') == 'authoritative-closed-conservation'
          and prior_client.get('error') == 'java.lang.IllegalStateException: Normal close did not return exactly the one protected crafting stone'
          and prior_native.get('status') == 'scoped_native_distribution_passed' and prior_native.get('integrity_issues') == []
          and completed.get('status') == 'scoped_storage_dedicated_passed' and completed.get('integrity_issues') == [], 'Retained original result status differs')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256'],
              'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 114, 'Expected 114 retained original captures')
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
          and client.get('ui_inventory_regression') is False and client.get('native_distribution') is False and client.get('normal_inventory_sort') is True,
          'Dedicated client scope/identity mismatch')
    check(client.get('runtime_versions', {}).get('minecraft') == '1.21.1'
          and client.get('runtime_versions', {}).get('neoforge') == '21.1.249'
          and client.get('runtime_versions', {}).get('java_major') == 21, 'Client runtime mismatch')
    candidate = client.get('packaged_candidate', {})
    check(candidate.get('sha256') == JAR_SHA256 and candidate.get('candidate_commit') == SOURCE_COMMIT
          and candidate.get('loaded_from_mods') is True, 'Client did not prove exact external packaged JAR')
    rows = client.get('scenario_results', [])
    check(len(rows) == 1 and rows[0].get('id') == CASE if rows else False, 'One required normal-inventory sort case not completed')
    row = rows[0] if rows else {}
    outcome = row.get('outcome', {})
    check(outcome.get('owo_runtime_debug') is False and outcome.get('owo_debug_launch_property') == 'false'
          and outcome.get('owo_handshake_override') == 'unset', 'Normal owo production client mode not proven')
    check(row.get('screen_class') == 'net.minecraft.client.gui.screens.inventory.InventoryScreen',
          'Sort did not use the actual normal InventoryScreen')
    required = ('normal_screen_opened_physically', 'initial_main_region_unsorted',
                'ascending_registry_ids_and_merged', 'region_changed', 'cursor_empty',
                'protected_slots_unchanged_during_sort', 'owned_component_totals_equal',
                'server_component_totals_equal', 'server_protected_slots_unchanged',
                'physical_chest_and_cube_unchanged', 'no_ground_item_created',
                'authoritative_before_client_match', 'authoritative_after_client_match',
                'normal_crafting_returned_once', 'closed_inventory_matches_retained_attempt', 'reopened_inventory_matches_server',
                'sorted_order_preserved_after_reopen', 'cursor_and_crafting_empty_after_reopen',
                'physical_inputs_released', 'guard_observed', 'function_observed')
    for key in required:
        check(outcome.get(key) is True, 'Normal sort guard not established: ' + key)
    check(outcome.get('bounded_main_inventory_slots') == [9, 35] and outcome.get('sort_region_size') == 27
          and outcome.get('sorted_main_counts') == [20, 9, 1]
          and outcome.get('sorted_main_identities') == ['plain apples', 'differently named apples', 'stone']
          and outcome.get('sorted_main_counts_after_reopen') == [20, 9, 2]
          and outcome.get('crafting_return_merged_into_main_slot') == 11 and outcome.get('stone_count_after_close') == 2
          and outcome.get('operation_delta') == 1 and outcome.get('server_confirmed_clicks', 0) > 0
          and str(outcome.get('sort_completion_status', '')).startswith('Complete')
          and row.get('conservation_passed') is True and row.get('protected_unchanged') is True,
          'Expected bounded sort and server-confirmed completion not observed')
    negative = outcome.get('held_cursor_negative_control', {})
    check(negative.get('held_count') == 8 and negative.get('unchanged') is True
          and negative.get('operation_not_started') is True
          and negative.get('status') == 'Place the held stack before sorting'
          and negative.get('physical_event_counts', {}).get('mouse_pressed') == 1
          and negative.get('physical_event_counts', {}).get('mouse_released') == 1,
          'Held-cursor physical negative control not established')
    check(outcome.get('held_cursor_negative_control_reused') is True
          and outcome.get('held_cursor_negative_control_reexecuted') is False
          and outcome.get('held_cursor_negative_control_run') == '46960065778'
          and outcome.get('held_cursor_negative_control_commit') == '0fa09df18e4de655f4a998e60e831cebb5661903'
          and negative == prior_client.get('observed_metrics', {}).get('held_cursor_negative_control'),
          'Retained negative-control identity changed')
    held_before = read('prior/candidate/snapshots/sort-held-before.json')
    held_after = read('prior/candidate/snapshots/sort-held-refused.json')
    check(bool(held_before) and held_before == held_after, 'Held-cursor negative control changed exact snapshot')
    before_sort = read('candidate/snapshots/normal-before.json')
    after_sort = read('candidate/snapshots/normal-after-sort.json')
    reopened = read('candidate/snapshots/normal-after-reopen.json')
    check(bool(before_sort.get('owned_component_totals'))
          and before_sort.get('owned_component_totals') == after_sort.get('owned_component_totals')
          == reopened.get('owned_component_totals')
          and sum(before_sort.get('owned_component_totals', {}).values()) == 35
          and len(before_sort.get('owned_component_totals', {})) == 7,
          'Client exact item/component ledgers differ through reopen')
    check(before_sort.get('crafting_inputs') == after_sort.get('crafting_inputs')
          and before_sort.get('crafting_output_preview') == after_sort.get('crafting_output_preview'),
          'Protected crafting input/output snapshot changed during sort')
    try:
        before_inventory, after_inventory = before_sort['player_inventory'], after_sort['player_inventory']
        check(len(before_inventory) == len(after_inventory) == 41
              and all(before_inventory[i] == after_inventory[i] for i in list(range(9)) + list(range(36, 41))),
              'Protected player inventory snapshot changed during sort')
        reopened_inventory = reopened['player_inventory']
        check(all(after_inventory[i] == reopened_inventory[i] for i in range(9, 36) if i != 11)
              and after_inventory[11] == '{count:1,id:"minecraft:stone"}'
              and reopened_inventory[11] == '{count:2,id:"minecraft:stone"}',
              'Reopened sorted region differs beyond the single normal crafting return')
    except (KeyError, TypeError, IndexError):
        issues.append('Missing exact normal-inventory slot snapshots')
    check(outcome.get('server_item_count_before') == outcome.get('server_item_count_after_close')
          == outcome.get('server_item_count_after_reopen') == 35 and outcome.get('server_component_identities') == 7,
          'Exact authoritative counts through reopen differ')
    check(bool(outcome.get('server_after_inventory'))
          and outcome.get('server_after_inventory') == outcome.get('server_reopened_inventory'),
          'Exact authoritative slots differ after reopen')
    try:
        events = [json.loads(line) for line in (root / 'candidate/events.jsonl').read_text().splitlines()]
        starts = [event['step'] for event in events if event.get('event') == 'step-start']
        check(starts.index('open-normal-inventory-physical-E')
              < starts.index('reuse-recorded-held-cursor-negative-control')
              < starts.index('physical-middle-click-and-server-acknowledgements')
              < starts.index('record-normal-sort-after')
              < starts.index('authoritative-normal-reopen'), 'Physical normal-inventory sequence differs')
        clicks = [event for event in events if event.get('event') == 'mouse_pressed' and event.get('button') == 2]
        check(len(clicks) == 1 and all(event.get('screen') == row.get('screen_class') for event in clicks)
              and 'physical-middle-click-with-held-cursor' not in starts,
              'Expected only the interrupted positive sort; passed negative guard must not rerun')
    except (OSError, ValueError, KeyError):
        issues.append('Missing physical normal-inventory middle-click sequence')
    counts = outcome.get('physical_event_counts', {})
    check(counts.get('mouse_pressed') == 1 and counts.get('mouse_released') == 1
          and counts.get('mouse_dragged', 0) == 0, 'Measured physical sort click missing')
    check(bool(outcome.get('server_before_totals'))
          and outcome.get('server_before_totals') == outcome.get('server_after_totals')
          and sum(outcome.get('server_after_totals', {}).values()) == 35
          and len(outcome.get('server_after_totals', {})) == 7,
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
    candidates = [case for case in baseline_result.get('scenario_results', []) if case.get('id') == BASELINE_CASE]
    check(len(candidates) == 1, 'Unique retained beta.2 normal sort result missing')
    baseline = candidates[0] if candidates else {}
    check(str(baseline_result.get('actual_run')) == str(BASELINE_RUN)
          and baseline.get('protected_unchanged') is True and baseline.get('conservation_passed') is True
          and baseline.get('outcome', {}).get('ascending_registry_ids_and_merged') is True
          and baseline.get('outcome', {}).get('region_changed') is True,
          'Retained integrated normal sort result changed')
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
    check({'candidate/screenshots/normal-before.png',
           'candidate/screenshots/normal-after-sort.png', 'candidate/screenshots/normal-after-close.png',
           'candidate/screenshots/normal-after-reopen.png'}.issubset(seen),
          'Required current before/after/close/reopen originals absent')
    limitations = [
        'One incomplete normal InventoryScreen sort/reopen case continued on exact external ui.1. The prior held-cursor guard is retained from run 46960065778 and not repeated.',
        'The first attempt correctly sorted and conserved all items, then a diagnostic assertion expected the returned crafting stone in an empty hotbar slot. The actual unchanged server merged it into main slot 11. Only that expectation and the corresponding reopen accounting are corrected; product bytes are unchanged.',
        'Only the 27 ordinary main-player slots are sorted. Hotbar, equipment, offhand and populated crafting input/output remain protected during sorting.',
        'The existing approved 35-item fixture is rearranged through physical clicks to require both consolidation and registry-ID reordering; exact component identities remain distinct.',
        'Accessories sorting remains explicitly declined. Its custom/equipment semantics are not granted generic sorting by the audited drag adapter. Anya Storage owns its custom item actions.',
        'Actual physical E opens and reopens normal InventoryScreen; physical middle mouse triggers the product. Product public getters are read-only observations, never direct sort actions.',
        'The unchanged approved dedicated server has no Inventory Flow or diagnostic mod. After synthetic setup its console is read-only; no approved dependency, native setting or shared server/input helper changes.',
        'The retained integrated beta.2 normal-sort observation has a different candidate, item layout and connection scope. It is not relabeled as ui.1 or a new legacy A/B run.',
        'Passing Accessories gather/distribution, ui.1 settings matrix, Storage withdrawal, integrated/legacy matrices and headless checks are retained with original identities and not repeated. Headless checks have no screenshot.',
        'No new native-screen sort, chest/container sort, wheel, movement, typing, injected latency, Storage gesture, recipe overlay or full-pack test is included.',
        'Current live-installed byte identity and complete customized Unyielding parity remain unverified. Keep all four legacy mods; no removal clearance.',
    ]
    summary = {
        'status': 'scoped_normal_inventory_sort_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url,
        'artifact_name': 'inventory-flow-normal-sort-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256,
                      'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_integrated_comparison': {'run': BASELINE_RUN,
            'commit': '8e12ffb370a04637dd7768b6cd64a794b5a1971f',
            'file': reuse.get('comparison_result'), 'case': baseline, 'reexecuted': False,
            'comparison_scope': 'Same intended main-region ordering/consolidation; different candidate, item layout and connection scope'},
        'retained_original_files': len(originals), 'retained_original_captures': 114,
        'interrupted_attempt': {'run': 46960065778, 'commit': '0fa09df18e4de655f4a998e60e831cebb5661903',
            'artifact': 15648566173, 'result': 'prior/normal-sort-summary.json', 'original_workflow_status': 'failure',
            'reason': 'Diagnostic assertion expected empty hotbar instead of observed vanilla crafting-stone merge'},
        'held_cursor_guard_reexecuted': False,
        'settings_visual_matrix_reexecuted': False, 'storage_withdrawal_reexecuted': False,
        'ui1_settings_gather_reexecuted': False, 'ui1_native_distribution_reexecuted': False,
        'ui1_distribution_result': 'prior/prior/native-distribution-summary.json',
        'ui1_settings_gather_result': 'prior/prior/prior/ui-inventory-summary.json',
        'settings_visual_result': 'prior/prior/prior/prior/settings-ui-summary.json',
        'storage_withdrawal_result': 'prior/prior/prior/prior/prior/storage-dedicated-summary.json',
        'original_captures': images, 'integrity_issues': issues, 'limitations': limitations,
        'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'normal-sort-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = [
        '# Exact ui.1 normal-inventory middle-click sort', '', '**Status: ' + summary['status'] + '**', '',
        'Run: ' + run_url, 'Harness commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
        'Exact JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
        'One normal-player-inventory sort on Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21, using an actual rendered client and approved dedicated fixture.',
        'Required: retain the passed physical held-cursor guard from run 46960065778 unchanged. In this continuation one physical empty-cursor sort orders and consolidates only the 27 ordinary main slots, then actually closes and reopens.',
        'The original failed workflow remains recorded: its sorting and negative guard passed, but its close assertion expected the wrong return slot. The product is unchanged; the observed single crafting-stone merge is now accounted for.',
        'Required: all 35 items and seven component identities survive normal close/reopen; populated crafting output/input, equipment, offhand and hotbar are protected during sorting.',
        'Required: the server has no Inventory Flow or diagnostic mod and its binary/launch manifest is unchanged. Refer to status and integrity issues for whether these requirements were established.',
        'Original before/negative/after/close/reopen PNGs accompany physical events, exact component ledgers and authoritative server reads.', '',
        '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
        '## Scope and remaining limits', '', *['- ' + limit for limit in limitations], '',
        '## Original captures', '',
        '| Scenario | Original file | Actual run |', '|---|---|---|',
        *['| ' + str(shot.get('scenario', 'diagnostic')) + ' | [' + shot['file'] + '](' + shot['file'] + ') | '
          + str(shot.get('actual_run', shot.get('run'))) + ' |' for shot in images], '',
    ]
    (root / 'NORMAL_SORT_REPORT.md').write_text('\n'.join(report))
    cards = []
    for shot in images:
        cards.append('<section><h2>' + html.escape(str(shot.get('scenario', 'diagnostic'))) + '</h2><p>'
                     + html.escape(str(shot.get('scope', 'Retained original scope'))) + '</p><p>Actual run: '
                     + html.escape(str(shot.get('actual_run', shot.get('run')))) + '</p><p>Commit: '
                     + html.escape(str(shot.get('commit', 'see original index'))) + '</p><p>JAR SHA-256: '
                     + html.escape(str(shot.get('jar_sha256', 'legacy control; see original provenance'))) + '</p><img loading="lazy" alt="Original game capture" src="'
                     + html.escape(shot['file'], quote=True) + '"></section>')
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow exact ui.1 normal-inventory middle-click sort</title>'
        '<style>body{font:16px system-ui;max-width:1100px;margin:auto;padding:24px;background:#171b22;color:#eee}img{max-width:100%}section{margin:28px 0}a{color:#9dd3ff}</style>'
        '<h1>Exact ui.1 normal-inventory middle-click sort</h1><p>' + html.escape(summary['status']) + '</p>'
        '<p><a href="NORMAL_SORT_REPORT.md">Full report</a> · <a href="normal-sort-summary.json">Exact results and provenance</a></p>'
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
