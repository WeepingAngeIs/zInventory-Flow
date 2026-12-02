#!/usr/bin/env bash
# One external packaged candidate against a stock, separate native server.
set -Eeuo pipefail
if [[ ${GITHUB_ACTIONS:-} != true || ${RUNNER_ENVIRONMENT:-} != github-hosted \
   || ${GITHUB_REPOSITORY:-} != WeepingAngeIs/zInventory-Flow \
   || ${GITHUB_REF_NAME:-} != inventory-flow/client-prototype-20261130 ]]; then
    printf '%s\n' 'Refusing a native dedicated fixture outside the authorized hosted branch.' >&2
    exit 64
fi
test -d parity-evidence/server/requests
test ! -f parity-evidence/server/helper.log
python3 scripts/hosted_native_server.py > parity-evidence/server/helper.log 2>&1 &
native_server_helper=$!
trap 'kill -TERM "$native_server_helper" 2>/dev/null || true; wait "$native_server_helper" || true' EXIT
for attempt in $(seq 1 360); do
    if [ -f parity-evidence/server/server-ready.json ]; then break; fi
    if ! kill -0 "$native_server_helper" 2>/dev/null; then
        tail -80 parity-evidence/server/helper.log
        exit 1
    fi
    sleep 2
done
test -f parity-evidence/server/server-ready.json
set +e
timeout 1000s xvfb-run -a -s '-screen 0 1920x1080x24' bash scripts/run_parity_client.sh candidate
native_client_status=$?
kill -TERM "$native_server_helper" 2>/dev/null || true
wait "$native_server_helper"
native_server_status=$?
set -e
trap - EXIT
if [ "$native_client_status" -ne 0 ]; then exit "$native_client_status"; fi
if [ "$native_server_status" -ne 0 ]; then tail -80 parity-evidence/server/helper.log; exit "$native_server_status"; fi
