#!/usr/bin/env bash
# Independent vanilla dedicated regression for the changed product bytes.
set -Eeuo pipefail
if [[ ${GITHUB_ACTIONS:-} != true || ${RUNNER_ENVIRONMENT:-} != github-hosted \
   || ${GITHUB_REPOSITORY:-} != WeepingAngeIs/zInventory-Flow \
   || ${GITHUB_REF_NAME:-} != inventory-flow/client-prototype-20261130 ]]; then
    printf '%s\n' 'Refusing a dedicated fixture outside the authorized hosted branch.' >&2
    exit 64
fi
mkdir -p evidence run-ci
python3 - <<'PY'
from pathlib import Path
Path('run-ci/options.txt').write_text(
    'version:3955\nonboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\n'
    'renderDistance:3\nsimulationDistance:5\nmaxFps:30\nenableVsync:false\n'
    'guiScale:2\nsoundCategory_master:0.0\n', encoding='utf-8')
PY
python3 scripts/hosted_server.py --directory ci-vanilla-server --evidence evidence > evidence/server-helper.log 2>&1 &
server_helper=$!
trap 'kill -TERM "$server_helper" 2>/dev/null || true; wait "$server_helper" || true' EXIT
for attempt in $(seq 1 120); do
    if [ -f evidence/server-ready.json ]; then break; fi
    if ! kill -0 "$server_helper" 2>/dev/null; then cat evidence/server-helper.log; exit 1; fi
    sleep 2
done
test -f evidence/server-ready.json
set +e
timeout 1200s xvfb-run -a -s '-screen 0 1920x1080x24' gradle --no-daemon runClient -PciSmoke=true > evidence/client-launch.log 2>&1
client_status=$?
set -e
if [ "$client_status" -ne 0 ]; then tail -100 evidence/client-launch.log; exit "$client_status"; fi
python3 scripts/check_evidence.py evidence --jar build/libs/inventory-flow-neoforge-1.21.1-0.1.0-beta.2.jar
