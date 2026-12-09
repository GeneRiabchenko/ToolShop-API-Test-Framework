#!/usr/bin/env bash
# Local Toolshop API in Docker (see docker-compose.yml next to this script).
#
#   docker/toolshop.sh up       start, wait until the API answers, seed the database if it is empty
#   docker/toolshop.sh reset    drop all tables and seed again (fresh demo data)
#   docker/toolshop.sh down     stop and remove the containers (the database goes with them)
#   docker/toolshop.sh status   containers and the API /status answer
#   docker/toolshop.sh logs     follow the API logs
set -euo pipefail

cd "$(dirname "$0")"
API_URL="http://localhost:${API_PORT:-8091}"
compose() { docker compose -f docker-compose.yml "$@"; }
artisan() { compose exec -T laravel-api php artisan "$@"; }

wait_for_api() {
  echo "Waiting for $API_URL/status ..."
  for _ in $(seq 1 60); do
    if curl -fsS "$API_URL/status" >/dev/null 2>&1; then
      echo "API is up."
      return 0
    fi
    sleep 2
  done
  echo "API did not answer within 2 minutes; see: docker/toolshop.sh logs" >&2
  return 1
}

seed() {
  echo "Seeding the database (migrate:fresh --seed) ..."
  artisan migrate:fresh --seed --force
  # invoice numbers start again after a reseed: remove old PDFs, or new invoices would get a stale file
  artisan invoice:remove
  artisan cache:clear
  # render the PDFs of the seeded invoices now (about a minute); otherwise the scheduler queues them all
  # at once and a test's new invoice waits minutes behind them
  echo "Rendering invoice PDFs of the seed data ..."
  artisan invoice:generate
  artisan queue:work --stop-when-empty --quiet || true
}

case "${1:-up}" in
  up)
    compose up -d --remove-orphans
    wait_for_api
    # products answer 500 while the tables do not exist yet
    if curl -fsS "$API_URL/brands" 2>/dev/null | grep -q '"id"'; then
      echo "Database already has data."
    else
      seed
    fi
    echo "Toolshop API: $API_URL   (mail UI: http://localhost:${MAIL_UI_PORT:-1080})"
    ;;
  reset) seed ;;
  down) compose down -v ;;
  status) compose ps; curl -fsS "$API_URL/status" && echo ;;
  logs) compose logs -f laravel-api web scheduler ;;
  *) echo "Usage: $0 {up|reset|down|status|logs}" >&2; exit 2 ;;
esac
