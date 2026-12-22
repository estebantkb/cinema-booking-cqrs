#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../.."

readonly RESULTS_DIRECTORY=experiments/rating-lag/results
readonly BACKEND_URL=http://localhost:8080
readonly CUSTOMER_IDS=(1 2 3 4 5)
readonly STARS=4
readonly RATING_COUNT=20
readonly WARM_UP_COUNT=${#CUSTOMER_IDS[@]}
readonly SYNCHRONIZATION_PATTERN='\[SYNC \] .*MovieRated .*lag='
readonly RESPONSE_PATTERN='\[HTTP \] POST /api/movie-ratings 201 total='

fail() {
  echo "ERROR: $1" >&2
  exit 1
}

find_attended_screenings() {
  docker compose exec -T postgres psql -U cinema -d cinema -At <<'SQL'
select distinct on (screening.movie_id) screening.id
from cinema.screening
join cinema.ticket_purchase on ticket_purchase.screening_id = screening.id
where ticket_purchase.status = 'CONFIRMED'
  and ticket_purchase.customer_id between 1 and 5
  and screening.starts_at < now()
group by screening.id
having count(distinct ticket_purchase.customer_id) = 5
order by screening.movie_id, screening.id;
SQL
}

start_backend() {
  CINEMA_SYNCHRONIZATION_MODE=$1 CINEMA_SYNCHRONIZATION_EVENTUAL_ARTIFICIALDELAY=$2s \
    docker compose --profile app up -d --no-deps --force-recreate backend
  curl --silent --show-error --fail --output /dev/null --retry 90 --retry-delay 1 --retry-all-errors \
    "$BACKEND_URL/api/administration/synchronization/status" 2> /dev/null || fail "the backend did not start"
}

read_backend_log() {
  docker compose logs --no-log-prefix --no-color backend
}

rate_screening_with_every_customer() {
  local customer_id
  for customer_id in "${CUSTOMER_IDS[@]}"; do
    curl --silent --show-error --fail --output /dev/null \
      --header 'Content-Type: application/json' \
      --data "{\"screeningId\":$1,\"customerId\":$customer_id,\"stars\":$STARS}" \
      "$BACKEND_URL/api/movie-ratings" || fail "rating rejected: screening=$1 customer=$customer_id"
  done
}

wait_for_projections() {
  local expected_count=$1 deadline=$((SECONDS + $1 * $2 + 30))
  until [ "$(read_backend_log | grep -c "$SYNCHRONIZATION_PATTERN")" -ge "$expected_count" ]; do
    [ "$SECONDS" -lt "$deadline" ] || fail "fewer than $expected_count events were projected in time"
    sleep 1
  done
}

summarize_milliseconds() {
  sed -E "s/.* $1=([0-9]+)ms.*/\1/" | sort -n |
    awk '{ total += $1; sorted[NR] = $1 }
      END { printf "%d | %.0f | %d", sorted[1], total / NR, sorted[NR] }'
}

measure_case() {
  local mode=$1 delay_seconds=$2 screening_id screening_ids
  local result_file="$RESULTS_DIRECTORY/${mode,,}-${delay_seconds}s.txt"
  start_backend "$mode" "$delay_seconds"
  mapfile -t screening_ids < <(find_attended_screenings)
  [ $((${#screening_ids[@]} * ${#CUSTOMER_IDS[@]})) -eq "$RATING_COUNT" ] || fail "expected 4 attended screenings"
  rate_screening_with_every_customer "${screening_ids[0]}"
  wait_for_projections "$WARM_UP_COUNT" "$delay_seconds"
  for screening_id in "${screening_ids[@]}"; do
    rate_screening_with_every_customer "$screening_id"
  done
  wait_for_projections $((WARM_UP_COUNT + RATING_COUNT)) "$delay_seconds"
  { read_backend_log | grep "$RESPONSE_PATTERN" | tail -n "$RATING_COUNT"
    read_backend_log | grep "$SYNCHRONIZATION_PATTERN" | tail -n "$RATING_COUNT"
  } > "$result_file"
  echo "| $mode | $delay_seconds s | $(grep 'lag=' "$result_file" | summarize_milliseconds lag)" \
    "| $(grep 'total=' "$result_file" | summarize_milliseconds total) |" >> "$RESULTS_DIRECTORY/summary.md"
}

docker compose up -d --wait postgres redis kafka
docker compose --profile app build backend
trap 'docker compose --profile app stop backend' EXIT
mkdir -p "$RESULTS_DIRECTORY"
cat > "$RESULTS_DIRECTORY/summary.md" <<'HEADER'
| Modo | Retraso | Lag mínimo (ms) | Lag promedio (ms) | Lag máximo (ms) | Respuesta mínima (ms) | Respuesta promedio (ms) | Respuesta máxima (ms) |
|---|---|---|---|---|---|---|---|
HEADER
measure_case IMMEDIATE 0
measure_case EVENTUAL 0
measure_case EVENTUAL 2
measure_case EVENTUAL 5
cat "$RESULTS_DIRECTORY/summary.md"
