#!/usr/bin/env python3
"""Gate one native Storage gesture and retain all earlier evidence unchanged."""
from __future__ import annotations

import hashlib
import html
import json
import os
from pathlib import Path
import struct

from prepare_storage_dedicated import CASE, JAR, JAR_SHA256, JAR_SIZE, SOURCE_COMMIT, SOURCE_RUN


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

    reuse = read('native-resume.json')
    check(reuse.get('status') == 'verified_reused', 'Original candidate/evidence reuse not verified')
    originals = reuse.get('original_files', [])
    check(len(originals) == 300, 'Retained original file set differs')
    for item in originals:
        path = root / item['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256'],
              'Retained file changed: ' + item['file'])
    retained = read('prior/native-dedicated-summary.json')
    check(retained.get('status') == 'scoped_native_dedicated_passed'
          and retained.get('integrity_issues') == [], 'Retained dedicated pass changed')
    for item in retained.get('original_captures', []):
        shot = {**item, 'file': 'prior/' + item['file'], 'reused': True}
        path = root / shot['file']
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == shot['sha256']
              and shot.get('original_unedited') is True, 'Retained capture changed: ' + shot['file'])
        images.append(shot)
    check(len(images) == 84, 'Expected 84 retained original captures')
    fixture = read('fixture-provenance.json')
    product = root / 'jar' / JAR
    check(product.is_file() and product.stat().st_size == JAR_SIZE
          and hashlib.sha256(product.read_bytes()).hexdigest() == JAR_SHA256, 'Exact candidate JAR mismatch')
    check(fixture.get('candidate_rebuilt') is False and fixture.get('candidate_commit') == SOURCE_COMMIT,
          'Candidate unexpectedly rebuilt or changed')
    client = read('candidate/result.json')
    check(client.get('status') == 'completed_observations' and client.get('infrastructure_success') is True,
          'Storage client incomplete: ' + str(client.get('failed_stage', 'no completed result')))
    check(client.get('commit') == commit and str(client.get('actual_run')) == run
          and client.get('input_method') == 'physical_x11' and client.get('integrated_server') is False,
          'Storage client scope/identity mismatch')
    check(client.get('runtime_versions', {}).get('minecraft') == '1.21.1'
          and client.get('runtime_versions', {}).get('neoforge') == '21.1.249'
          and client.get('runtime_versions', {}).get('java_major') == 21, 'Client runtime mismatch')
    candidate = client.get('packaged_candidate', {})
    check(candidate.get('sha256') == JAR_SHA256 and candidate.get('candidate_commit') == SOURCE_COMMIT
          and candidate.get('loaded_from_mods') is True, 'Exact external packaged JAR not proved')
    rows = client.get('scenario_results', [])
    check(len(rows) == 1 and rows[0].get('id') == CASE if rows else False, 'One required Storage case not completed')
    row = rows[0] if rows else {}
    outcome = row.get('outcome', {})
    check(outcome.get('owo_runtime_debug') is False and outcome.get('owo_debug_launch_property') == 'false'
          and outcome.get('owo_handshake_override') == 'unset', 'Pinned production owo mode not proved')
    required = ('ordinary_non_operator_player', 'cube_physically_placed', 'owner_established_by_native_placement',
                'authoritative_before_client_match', 'authoritative_after_client_match',
                'native_display_slots_remain_locked', 'native_controls_unchanged', 'native_cursor_empty',
                'close_matches_authoritative_after', 'full_native_reopen_matches_server',
                'server_component_totals_equal', 'server_protected_slots_unchanged',
                'server_cube_other_slots_unchanged', 'server_cube_ownership_metadata_unchanged',
                'physical_chest_unchanged', 'no_ground_item_created', 'physical_inputs_released',
                'guard_observed', 'function_observed')
    for key in required:
        check(outcome.get(key) is True, 'Storage guard not established: ' + key)
    check(outcome.get('source_count_before') == 7 and outcome.get('source_count_after') == 6
          and outcome.get('withdrawn_count') == 1 and row.get('conservation_passed') is True
          and row.get('protected_unchanged') is True, 'Native one-item transfer/protection result differs')
    check(outcome.get('server_player_count_before') == 35 and outcome.get('server_player_count_after') == 36
          and outcome.get('server_cube_count_before') == 22 and outcome.get('server_cube_count_after') == 21
          and outcome.get('server_item_count_before') == outcome.get('server_item_count_after') == 57
          and outcome.get('server_component_identities') == 10, 'Exact authoritative ownership counts differ')
    check(bool(outcome.get('server_before_totals'))
          and outcome.get('server_before_totals') == outcome.get('server_after_totals'),
          'Recorded exact component ledgers differ')
    counts = outcome.get('physical_event_counts', {})
    check(counts.get('mouse_pressed') == counts.get('mouse_released') == counts.get('right_pressed_uncanceled') == 1
          and counts.get('mouse_dragged', 0) == 0 and counts.get('key_pressed', 0) == 0,
          'Exactly one uncanceled physical right-click not proved')
    seed = read('server/responses/02-seed-storage.json')
    check(seed.get('ownership_set_by_native_physical_placement') is True
          and bool(seed.get('physically_placed_cube_snbt')), 'Native cube ownership origin missing')
    for name in ('03-before-open', '04-before-gesture', '05-after-gesture', '06-after-close', '07-after-resync'):
        response = read('server/responses/' + name + '.json')
        check(response.get('read_only') is True and response.get('ground_items_absent') is True
              and response.get('synthetic_data_only') is True and response.get('status') == 'completed'
              and bool(response.get('inventory_snbt')) and bool(response.get('cube_snbt')),
              'Authoritative observation missing: ' + name)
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
    binary_before = read('server/server-binaries-before.json')
    binary_after = read('server/server-binaries-after.json')
    check(bool(binary_before) and binary_before == binary_after
          and stopped.get('binaries_and_launch_settings_unchanged') is True, 'Server binary/configuration changed')
    check(stopped.get('stopped') is True and stopped.get('server_exit_code') == stopped.get('helper_exit_code') == 0,
          'Dedicated server did not complete cleanly')
    check(server.get('inventory_flow_installed') is False and server.get('diagnostic_mod_installed') is False
          and server.get('server_packages_verified_before_client') is True
          and server.get('server_packages') == fixture.get('server_packages')
          and server.get('native_storage_case') is True, 'Unapproved server package set or case')
    check(server.get('minecraft') == '1.21.1' and server.get('neoforge') == '21.1.249'
          and server.get('java_major') == 21, 'Dedicated runtime mismatch')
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
        images.append({**item, 'actual_run': run_url, 'jar_sha256': JAR_SHA256,
                       'candidate_source_commit': SOURCE_COMMIT, 'reused': False, 'original_unedited': True,
                       'sha256': hashlib.sha256(data).hexdigest(), 'pixels': list(struct.unpack('>II', data[16:24])),
                       'status': 'Original native Storage case' if 'failure' not in item['file'] else 'Failure diagnostic'})
    required_images = {'candidate/screenshots/storage-' + name + '.png'
                       for name in ('before', 'after', 'after-close', 'after-resync')}
    check(required_images.issubset(seen), 'Required original before/after/close/reopen captures absent')
    limitations = [
        'One ordinary native right-click withdrawal from a physically placed, self-owned Storage cube; no complete native dedicated or full-pack parity.',
        'Storage owns the transfer and destination policy. Inventory Flow does not replace native proxy slots with vanilla cursor actions or add native drag/wheel-transfer/sort.',
        'Protected occupied player slots, equipment, offhand, other cube stacks, exact components and ownership metadata are checked. This is not a permission-denial, remote/tablet, locked-backpack or arbitrary custom-slot test.',
        'Only synthetic setup uses operator commands. The ordinary player physically places and opens the cube; later console queries are read-only. No Inventory Flow/diagnostic server mod or binary patch.',
        'No new integrated matrix, Accessories exercise, legacy launch, movement, artificial latency or headless test. Retained results keep original identities; headless results have no screenshot.',
        'Exact authorized dependency artifact bytes are verified; installed live byte identity and full Unyielding/recipe-overlay interactions remain unverified. Keep all four legacy mods; no removal clearance.',
    ]
    summary = {
        'status': 'scoped_storage_dedicated_passed' if not issues else 'incomplete',
        'assembly_commit': commit, 'assembly_run': run_url,
        'artifact_name': 'inventory-flow-storage-dedicated-' + commit,
        'candidate': {'filename': JAR, 'bytes': JAR_SIZE, 'sha256': JAR_SHA256,
                      'source_commit': SOURCE_COMMIT, 'build_run': SOURCE_RUN},
        'candidate_rebuilt': False, 'case': row, 'server': server,
        'retained_accessories_dedicated_run': 46868761315,
        'retained_original_files': len(originals), 'retained_original_captures': 84,
        'original_captures': images, 'integrity_issues': issues, 'limitations': limitations,
        'full_pack_parity': False, 'removal_clearance': False,
    }
    (root / 'storage-dedicated-summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    report = ['# Native Storage dedicated withdrawal', '', '**Status: ' + summary['status'] + '**', '',
              'Run: ' + run_url, 'Harness commit: ' + commit, 'Candidate source: ' + SOURCE_COMMIT,
              'JAR: ' + JAR + ' (' + str(JAR_SIZE) + ' bytes)', 'JAR SHA-256: ' + JAR_SHA256, '',
              'Only one new native physical right-click withdrawal is exercised; all earlier files remain unchanged.',
              'Server binaries/configuration and package identities are checked independently. Screenshots accompany raw authoritative ledgers.', '',
              '## Observed counts', '', '| Ledger | Before | After |', '|---|---:|---:|',
              '| Source stack | ' + str(outcome.get('source_count_before')) + ' | ' + str(outcome.get('source_count_after')) + ' |',
              '| Player items | ' + str(outcome.get('server_player_count_before')) + ' | ' + str(outcome.get('server_player_count_after')) + ' |',
              '| Cube items | ' + str(outcome.get('server_cube_count_before')) + ' | ' + str(outcome.get('server_cube_count_after')) + ' |',
              '| Combined items | ' + str(outcome.get('server_item_count_before')) + ' | ' + str(outcome.get('server_item_count_after')) + ' |', '',
              '## Integrity issues', '', *(['- ' + issue for issue in issues] or ['None.']), '',
              '## Limits', '', *['- ' + limit for limit in limitations], '', '## Original captures', '',
              '| Scenario | File | Actual run |', '|---|---|---|',
              *['| ' + str(s.get('scenario', 'diagnostic')) + ' | [' + s['file'] + '](' + s['file'] + ') | '
                + str(s.get('actual_run', s.get('run'))) + ' |' for s in images], '']
    (root / 'STORAGE_DEDICATED_REPORT.md').write_text('\n'.join(report))
    cards = ['<section><h2>' + html.escape(str(s.get('scenario', 'diagnostic'))) + '</h2><p>'
             + html.escape(str(s.get('actual_run', s.get('run')))) + '<br>'
             + html.escape(str(s.get('commit'))) + '<br>' + html.escape(str(s.get('scope', 'Retained original scope')))
             + '</p><a href="' + html.escape(s['file']) + '"><img loading="lazy" style="max-width:100%" src="'
             + html.escape(s['file']) + '"></a></section>' for s in images]
    (root / 'index.html').write_text('<!doctype html><meta charset="utf-8"><title>Inventory Flow native Storage evidence</title>'
        '<h1>' + html.escape(summary['status']) + '</h1><p>Original game captures with actual run, commit and JAR identities. '
        'Headless checks have no screenshots. Keep all four legacy mods.</p>' + ''.join(cards))
    hashes = [hashlib.sha256(p.read_bytes()).hexdigest() + '  ' + str(p.relative_to(root))
              for p in sorted(root.rglob('*')) if p.is_file() and p != root / 'SHA256SUMS']
    (root / 'SHA256SUMS').write_text('\n'.join(hashes) + '\n')
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as stream:
            stream.write('\n'.join(report[:report.index('## Original captures')]))
    print(json.dumps({'status': summary['status'], 'integrity_issues': issues,
                      'original_captures': len(images), 'candidate_sha256': JAR_SHA256, 'removal_clearance': False}))
    return 1 if issues else 0


if __name__ == '__main__':
    raise SystemExit(main())
