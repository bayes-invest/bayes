#!/usr/bin/env bash
# 로컬 DB에서 교차검증 입력과 Java 결과를 CSV로 내보낸다 (PLAN-52 D2).
# 접속 정보는 컨테이너 안의 POSTGRES_USER, POSTGRES_DB를 컨테이너 안에서만 쓴다. 이 스크립트는 값을 읽거나 출력하지 않는다.
# 출력은 종목별 시세라 커밋하지 않는 경로(BAYES_EXPORT_DIR)에만 쓴다 (REQ-DATA-09, PLAN-52 D5).
#
# 사용: BAYES_EXPORT_DIR=~/.bayes/crosscheck bash research/stats/export.sh
set -euo pipefail

OUT="${BAYES_EXPORT_DIR:?BAYES_EXPORT_DIR로 커밋하지 않는 출력 경로를 지정한다}"
CONTAINER="${BAYES_PG_CONTAINER:-bayes-postgres-local}"
mkdir -p "$OUT"

copy() {
  local name="$1" query="$2"
  printf 'COPY (%s) TO STDOUT WITH (FORMAT csv, HEADER true)\n' "$query" \
    | docker exec -i "$CONTAINER" sh -c 'psql -X -q -v ON_ERROR_STOP=1 -U "${POSTGRES_USER:-postgres}" -d "${POSTGRES_DB:-${POSTGRES_USER:-postgres}}"' \
    > "$OUT/$name.csv"
  echo "$name: $(($(wc -l < "$OUT/$name.csv") - 1)) rows"
}

# 계산 입력. d0는 Java가 정한 값이라 계산에 쓰지 않고 비교에만 쓴다
copy disclosure "SELECT rcept_no, stock_code, rcept_dt, first_seen_at AT TIME ZONE 'Asia/Seoul' AS first_seen_kst, is_correction, type_code, d0, sub_type, confidence FROM disclosure WHERE stock_code IS NOT NULL ORDER BY rcept_no"
copy disclosure_type "SELECT type_code, is_important FROM disclosure_type ORDER BY type_code"
copy daily_price "SELECT stock_code, trade_date, market, close, change, volume FROM daily_price ORDER BY stock_code, trade_date"
copy market_index "SELECT index_code, trade_date, close FROM market_index ORDER BY index_code, trade_date"

# Java 결과
copy event_return "SELECT * FROM event_return ORDER BY rcept_no"
copy type_stat "SELECT * FROM type_stat ORDER BY type_code, sub_type, market, win"
