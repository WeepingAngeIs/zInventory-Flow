#!/usr/bin/env python3
"""Gate one exact ui.1 native full-destination wheel boundary and retain all previous originals."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_chest_wheel_full import CASE, BASELINE_CASE, BASELINE_RUN, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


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

    reuse = read('chest-wheel-full-reuse.json')
    check(reuse.get('status') == 'verified_reused_ui1_chest_wheel_full', 'Original candidate/evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 697, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/chest-wheel-up-summary.json')
    check(retained.get('status') == 'scoped_chest_wheel_up_passed'
          and retained.get('integrity_issues') == [], 'Retained upward wheel result changed')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256'],
              'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 141, 'Expected 141 retained original captures')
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
          and client.get('ui_inventory_regression') is False and client.get('native_distribution') is False and client.get('normal_inventory_sort') is False and client.get('chest_sort') is False and client.get('storage_movement') is False and client.get('chest_wheel') is False and client.get('chest_wheel_up') is False and client.get('chest_wheel_full') is True,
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
                'source_available', 'no_legal_destination', 'safe_noop_observed', 'menu_state_id_unchanged',
                'all_player_and_chest_slots_unchanged', 'owned_component_totals_equal',
                'component_distinct_stacks_preserved', 'cursor_unchanged_empty', 'server_component_totals_equal',
                'authoritative_after_client_match', 'chest_metadata_and_cube_unchanged', 'ground_items_unchanged_absent',
                'reopened_chest_matches_server', 'reopened_player_matches_server', 'fresh_reopen_matches_authoritative_state',
                'no_transfer_after_reopen', 'fresh_container_id_after_reopen', 'original_config_unchanged',
                'guard_observed', 'physical_inputs_released')
    for key in required:
        check(outcome.get(key) is True, 'Full-destination requirement not established: ' + key)
    check(outcome.get('reverse_scroll') is False and outcome.get('wheel_direction') == -1
          and outcome.get('hovered_player_slot') == 13 and outcome.get('hovered_menu_slot') == 31
          and outcome.get('source_before') == outcome.get('source_after') == 2
          and outcome.get('destination_occupied_slots') == 27
          and outcome.get('destination_empty_slots') == outcome.get('destination_matching_slots') == outcome.get('legal_destination_slots') == 0
          and outcome.get('operation_delta') == outcome.get('completed_click_delta') == 0
          and outcome.get('noop_observation_ticks', 0) >= 60 and outcome.get('transfer_occurred') is False
          and outcome.get('wheel_completion_status') == 'Wheel transfer: nothing to move'
          and row.get('conservation_passed') is True and row.get('protected_unchanged') is True,
          'Exact no-room input/source/bounds/no-op requirements differ')
    names = ['chest-wheel-full-before', 'chest-wheel-full-after', 'chest-wheel-full-reopened']
    snapshots = [read('candidate/snapshots/' + name + '.json') for name in names]
    before, after, reopened = snapshots
    totals = before.get('owned_component_totals', {})
    check(bool(totals) and sum(totals.values()) == 35 and len(totals) == 7
          and all(d.get('owned_component_totals') == totals for d in snapshots),
          'Exact client owned components changed across no-room/close/reopen boundaries')
    check(all(d.get('cursor') == '{}' for d in snapshots), 'Cursor not empty at a measured boundary')
    check(before.get('container_id') == after.get('container_id')
          and after.get('container_id') != reopened.get('container_id'), 'Native opening/reopen identity differs')
    check(before.get('server_state_id') is not None and before.get('server_state_id') == after.get('server_state_id')
          == outcome.get('before_state_id') == outcome.get('after_state_id'), 'No-op changed the active menu state ID')
    try:
        chest, player = before['chest_slots'], before['player_inventory']
        check(len(chest) == 27 and len(player) == 41, 'Ordinary chest/player slot bounds differ')
        check(chest[:20] == ['{count:1,id:"minecraft:apple"}'] * 20
              and all(value == chest[20] for value in chest[20:]) and 'minecraft:custom_name' in chest[20]
              and 'count:1,' in chest[20] and 'id:"minecraft:apple"' in chest[20],
              'All 27 occupied incompatible destination slots not established')
        check(player[9:12] == ['{}'] * 3 and player[13] == '{count:2,id:"minecraft:stone"}'
              and 'count:2,' in player[12] and player[12].replace('count:2,', 'count:1,', 1) == chest[20]
              and all('minecraft:custom_name' in player[i] for i in (0, 2, 39, 40)),
              'Available ordinary source, remaining named apples or protected sentinels differ')
        for snapshot in snapshots[1:]:
            check(snapshot['chest_slots'] == chest and snapshot['player_inventory'] == player,
                  'Source/destination/unrelated component or slot changed after no-room input or reopen')
        nonempty = lambda values: {str(i): value for i, value in enumerate(values) if value != '{}'}
        check(outcome.get('server_before_chest') == outcome.get('server_after_chest') == outcome.get('server_reopened_chest') == nonempty(chest)
              and outcome.get('server_before_player') == outcome.get('server_after_player') == outcome.get('server_reopened_player') == nonempty(player),
              'Authoritative exact slot/component records differ from unchanged rendered client states')
    except (KeyError, TypeError, IndexError):
        issues.append('Missing complete exact no-room chest/player slot snapshots')
    check(outcome.get('server_item_count_before') == outcome.get('server_item_count_after_close')
          == outcome.get('server_item_count_after_reopen') == 35
          and outcome.get('server_component_identities') == 7
          and outcome.get('player_count_before') == outcome.get('player_count_after') == 8
          and outcome.get('chest_count_before') == outcome.get('chest_count_after') == 27,
          'Authoritative unchanged ownership totals/split differ')
    check(outcome.get('server_before_totals') == outcome.get('server_after_totals')
          == outcome.get('server_reopened_totals') == totals, 'Authoritative component ledger differs')
    original_config, after_config = (read('candidate/config-' + name + '.json') for name in ('before', 'after'))
    check(bool(original_config) and original_config.get('scrollEnabled') is True
          and original_config.get('reverseScroll') is False and original_config == after_config,
          'Existing enabled pack-direction preferences changed')
    wheel_events = read('candidate/wheel-events.json')
    check(isinstance(wheel_events, list) and len(wheel_events) == 1
          and wheel_events == outcome.get('wheel_events'), 'Exactly one native no-room wheel record required')
    observed = wheel_events[0] if isinstance(wheel_events, list) and wheel_events else {}
    check(observed.get('phase') == 'full_destination' and observed.get('delta_y') == -1
          and observed.get('hovered_menu_slot') == 31 and observed.get('canceled') is True
          and observed.get('screen') == row.get('screen_class'), 'Native no-room direction/hover/ownership differs')
    counts = outcome.get('physical_event_counts', {})
    check(counts.get('mouse_scrolled') == 1 and all(counts.get(k, 0) == 0 for k in
          ('mouse_pressed', 'mouse_released', 'mouse_dragged', 'key_pressed')), 'Non-wheel input in measured no-room probe')
    try:
        events = [json.loads(line) for line in (root / 'candidate/events.jsonl').read_text().splitlines()]
        starts = [e['step'] for e in events if e.get('event') == 'step-start']
        order = ['physical-full-chest-setup-conserved', 'dedicated-console-before-open',
                 'open-full-destination-chest-physical-right-click', 'record-full-destination-before',
                 'physical-full-destination-wheel-and-noop', 'record-full-destination-after',
                 'authoritative-full-destination-close', 'reopen-full-destination-for-native-refresh-physical-right-click',
                 'authoritative-full-destination-reopen', 'final-physical-release-and-result']
        positions = [starts.index(name) for name in order]
        check(positions == sorted(positions), 'Native user-entry no-room sequence differs')
        check(not any(e.get('event') == 'mouse_pressed' and e.get('button') == 2 for e in events), 'Unexpected middle-click/sort')
        scrolls = [e for e in events if e.get('event') == 'mouse_scrolled']
        check(len(scrolls) == 1 and [{k: v for k, v in e.items() if k != 'event'} for e in scrolls] == wheel_events,
              'Original physical event log differs from the single no-room wheel observation')
        check(len([e for e in events if e.get('event') == 'physical-chest-ray-confirmed']) == 3,
              'Expected three physical block openings not established')
        check(not any('disabled' in name or 'physical-enabled-wheel' in name for name in starts), 'Passing normal direction/OFF case was repeated')
        allowed = {'none', row.get('screen_class')}
        check(all(e.get('screen') in allowed for e in events if e.get('event') in
                  ('mouse_pressed', 'mouse_released', 'mouse_dragged', 'mouse_scrolled', 'physical-camera-delta')),
              'Unexpected inventory/Accessories/Storage screen activity')
    except (OSError, ValueError, KeyError, TypeError):
        issues.append('Missing native full-destination event sequence')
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
          and before_server.get('chest_snbt') == after_server.get('chest_snbt') == reopened_server.get('chest_snbt'),
          'Raw authoritative no-room source/destination/close/reopen state differs')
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
    check(len(candidates) == 1, 'Unique retained exact ui.1 positive/OFF wheel control missing')
    baseline = candidates[0] if candidates else {}
    check(str(baseline_result.get('actual_run')) == str(BASELINE_RUN)
          and baseline.get('protected_unchanged') is True and baseline.get('conservation_passed') is True
          and baseline.get('outcome', {}).get('function_observed') is True
          and baseline.get('outcome', {}).get('wheel_direction') == -1
          and baseline.get('outcome', {}).get('hovered_before') == 8
          and baseline.get('outcome', {}).get('hovered_after') == 7
          and baseline.get('outcome', {}).get('disabled_control_no_transfer') is True
          and baseline_result.get('packaged_candidate', {}).get('sha256') == JAR_SHA256,
          'Retained exact ui.1 positive/OFF wheel controls changed')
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
    required_captures = {'chest-wheel-full-before', 'chest-wheel-full-after', 'chest-wheel-full-after-close',
                         'chest-wheel-full-reopened'}
    check({'candidate/screenshots/' + name + '.png' for name in required_captures}.issubset(seen),
          'Required no-room before/after/closed/reopened original captures absent')
    limitations = [
        'One ordinary 27-slot physical chest with every slot occupied by existing approved apples. A two-stone player source has no empty or compatible destination; one native downward wheel notch uses the existing pack direction on exact unchanged ui.1.',
        'The native handler must consume the notch and report Wheel transfer: nothing to move, with zero new operations/completed clicks and an unchanged menu state ID. Every source/destination/unrelated slot and cursor must remain unchanged.',
        'All 35 items and seven exact component identities must survive physical close/reopen, with player/chest totals eight/twenty-seven throughout. Ground items must remain absent and authoritative server/client contents must match.',
        'Only the original approved 35-item seed is rearranged through physical pickup/right-click placement. No server/helper change, new seed, game data/config/pose write, direct product action call or diagnostic inventory packet is used.',
        'Normal physical close/reopen obtains fresh authoritative menu contents; no injected resync, delay or adversarial traffic is used. The approved server has no Inventory Flow or diagnostic mod and its binary/launch manifest must remain unchanged.',
        'All 697 prior files and 141 original captures are retained byte-for-byte. Exact ui.1 normal up/down/OFF, sorting, Accessories, Storage and earlier integrated/legacy/headless results are not rerun.',
        'The retained exact ui.1 downward/OFF run supplies the prior ordinary-function/control evidence, with its original source/destination and run identity. This is not a new normal-direction matrix or legacy A/B comparison.',
        'This boundary is a fully occupied incompatible destination, not a fresh native matching-max-stack saturation test. Reverse preference, fractional/multiple input, other containers, overlays, injected latency and custom-screen or full-pack parity are outside scope.',
        'Current PNGs are original rendered connected-client captures. Retained headless checks have logs/results and no screenshot; no separate visual demo substitutes for them.',
        'No new feature or product rebuild. Current live-installed byte identity and customized Unyielding parity remain unverified. Keep all four legacy mods; no removal clearance.',
    ]
    summary = {
        'status': 'scoped_chest_wheel_full_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url,
        'artifact_name': 'inventory-flow-chest-wheel-full-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256,
                      'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_exact_wheel_controls': {'run': BASELINE_RUN,
            'commit': 'abc4060bddc705d4c856bca0ec6d881308a4ad39',
            'file': reuse.get('comparison_result'), 'case': baseline, 'reexecuted': False,
            'comparison_scope': 'Exact ui.1 ordinary downward transfer and OFF control, retained without rerun; the new boundary has a fully occupied incompatible destination'},
        'retained_original_files': len(originals), 'retained_original_captures': 141,
        'held_cursor_guard_reexecuted': False, 'normal_inventory_sort_reexecuted': False,
        'settings_visual_matrix_reexecuted': False, 'storage_withdrawal_reexecuted': False,
        'ui1_settings_gather_reexecuted': False, 'ui1_native_distribution_reexecuted': False,
        'single_chest_sort_reexecuted': False, 'storage_movement_reexecuted': False,
        'chest_wheel_down_reexecuted': False, 'chest_wheel_disabled_reexecuted': False, 'chest_wheel_up_reexecuted': False,
        'chest_wheel_up_result': reuse.get('chest_wheel_up_result'),
        'chest_wheel_result': reuse.get('chest_wheel_result'),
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
    (root / 'chest-wheel-full-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = [
        '# Exact ui.1 native full-destination chest wheel boundary', '', '**Status: ' + summary['status'] + '**', '',
        'Run: ' + run_url, 'Harness commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
        'Exact JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
        'One standard chest full-destination wheel boundary on Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21, using the actual rendered connected client and unchanged approved disposable server fixture.',
        'Required: one physical wheel-down notch over a two-stone player source with all 27 chest slots occupied by incompatible apples must report a safe no-op, start no operation and change no source/destination/cursor.',
        'Required: all 35 owned items and seven exact component identities survive with every slot unchanged; normal physical close/reopen refreshes the menu to the same authoritative contents, with no ground items before or after.',
        'Required: the server has no Inventory Flow or diagnostic mod, no post-setup console writes, and its binary/launch manifest remains unchanged. See status and integrity issues for whether these requirements were established.',
        'Original no-room before/after/closed/reopened PNGs accompany exact JAR provenance, native event logs, item-component ledgers and read-only server snapshots. Normal up/down/OFF and all prior passing results are retained, not rerun.', '',
        '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
        '## Scope and remaining limits', '', *['- ' + limit for limit in limitations], '',
        '## Original captures', '',
        '| Scenario | Original file | Actual run |', '|---|---|---|',
        *['| ' + str(shot.get('scenario', 'diagnostic')) + ' | [' + shot['file'] + '](' + shot['file'] + ') | '
          + str(shot.get('actual_run', shot.get('run'))) + ' |' for shot in images], '',
    ]
    (root / 'CHEST_WHEEL_FULL_REPORT.md').write_text('\n'.join(report))
    cards = []
    for shot in images:
        cards.append('<section><h2>' + html.escape(str(shot.get('scenario', 'diagnostic'))) + '</h2><p>'
                     + html.escape(str(shot.get('scope', 'Retained original scope'))) + '</p><p>Actual run: '
                     + html.escape(str(shot.get('actual_run', shot.get('run')))) + '</p><p>Commit: '
                     + html.escape(str(shot.get('commit', 'see original index'))) + '</p><p>JAR SHA-256: '
                     + html.escape(str(shot.get('jar_sha256', 'legacy control; see original provenance'))) + '</p><img loading="lazy" alt="Original game capture" src="'
                     + html.escape(shot['file'], quote=True) + '"></section>')
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow exact ui.1 full-destination chest wheel boundary</title>'
        '<style>body{font:16px system-ui;max-width:1100px;margin:auto;padding:24px;background:#171b22;color:#eee}img{max-width:100%}section{margin:28px 0}a{color:#9dd3ff}</style>'
        '<h1>Exact ui.1 full-destination chest wheel boundary</h1><p>' + html.escape(summary['status']) + '</p>'
        '<p><a href="CHEST_WHEEL_FULL_REPORT.md">Full report</a> · <a href="chest-wheel-full-summary.json">Exact results and provenance</a></p>'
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
