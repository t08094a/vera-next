#!/usr/bin/env bash
# Checks the monitoring files without a running VERA (035 SC-006); also runs in the CI.
#
#   deploy/monitoring/check.sh
#
# 1. promtool: configuration, alerts and their tests, queries of the dashboard. Loki and Alloy check
#    their own configuration.
# 2. Dashboard and alerts only use metrics of specs/035-monitoring/contracts/metrics.md; that VERA
#    really offers those is tested by MetricsEndpointIT.
# 3. Every alert has a test with and one without its state, and a section in the documentation.
# Needs docker and jq.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../.."
dir=deploy/monitoring
contract=specs/035-monitoring/contracts/metrics.md
docs=docs/operations/monitoring.md
image=$(sed -n 's/^ *image: \(prom\/prometheus:.*\)$/\1/p' "$dir/compose.yaml")
loki=$(sed -n 's/^ *image: \(grafana\/loki:.*\)$/\1/p' "$dir/compose.yaml")
alloy=$(sed -n 's/^ *image: \(grafana\/alloy:.*\)$/\1/p' "$dir/compose.yaml")

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
chmod 755 "$work"
failed=0

# Reports a finding; the remaining checks still run.
finding() {
  echo "FEHLER: $*" >&2
  failed=1
}

# Runs promtool of the pinned version, without network.
promtool() {
  docker run --rm --network none --entrypoint promtool \
    -v "$PWD/$dir/prometheus:/etc/prometheus:ro" -v "$work:/work:ro" \
    -v "$work/token:/run/secrets/vera-monitoring-token:ro" "$image" "$@"
}

echo "only-for-promtool" > "$work/token"
# The queries of the dashboard as recording rules, so promtool checks their syntax.
jq '{groups: [{name: "dashboard", rules: [
      [.panels[] | select(.datasource.type == "prometheus") | .targets[]?.expr] | to_entries[]
      | {record: "dashboard:query\(.key)", expr: (.value | gsub("\\$__(rate_)?interval"; "1m"))}]}]}' \
  "$dir/grafana/vera-next.json" > "$work/dashboard.json"
chmod 644 "$work"/*

promtool check config /etc/prometheus/prometheus.yaml || finding "prometheus.yaml oder alerts.yaml"
promtool check rules /work/dashboard.json || finding "Abfragen in vera-next.json"
promtool test rules /etc/prometheus/alerts.test.yaml || finding "alerts.test.yaml"

docker run --rm --network none -v "$PWD/$dir/loki:/etc/loki:ro" "$loki" \
  -config.file=/etc/loki/loki.yaml -verify-config || finding "loki.yaml"
docker run --rm --network none -v "$PWD/$dir/alloy:/etc/alloy:ro" "$alloy" \
  validate /etc/alloy/config.alloy || finding "config.alloy"

{ jq -r '.panels[] | select(.datasource.type == "prometheus") | .targets[]?.expr' "$dir/grafana/vera-next.json"; grep -v '^ *#' "$dir/prometheus/alerts.yaml"; } \
  | grep -oE '\b(http|tasks|mongodb|logback|jvm|process|system|vera)_[a-z_]+' | sort -u > "$work/used"
while read -r metric; do
  grep -qF "\`$metric\`" "$contract" || finding "$metric fehlt in $contract"
done < "$work/used"

while read -r alert; do
  tests=$(grep -A1 "alertname: $alert\$" "$dir/prometheus/alerts.test.yaml" || true)
  grep -q 'exp_alerts:$' <<< "$tests" || finding "$alert hat keinen Test, der auslöst"
  grep -q 'exp_alerts: \[\]$' <<< "$tests" || finding "$alert hat keinen Test, der ruhig bleibt"
  grep -q "^### $alert\$" "$docs" || finding "$alert fehlt in $docs"
  grep -qi "runbook: $docs#$alert\$" "$dir/prometheus/alerts.yaml" || finding "$alert verweist nicht auf $docs"
done < <(sed -n 's/^ *- alert: //p' "$dir/prometheus/alerts.yaml")

[ "$failed" -eq 0 ] && echo "Monitoring geprüft: $(wc -l < "$work/used") Messwerte, alle Alarme mit Test und Doku."
exit "$failed"
