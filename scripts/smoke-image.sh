#!/usr/bin/env bash
# Check the Spring Boot page, session game flow, configured port, and shutdown.
# Usage: smoke-image.sh <image>
set -euo pipefail

image=${1:?Usage: smoke-image.sh <image>}
id=''
cookie=''
cleanup() {
  local rc=$?
  if [[ $rc -ne 0 && -n $id ]]; then docker logs "$id" >&2 || true; fi
  if [[ -n $cookie ]]; then rm -f "$cookie"; fi
  if [[ -n $id ]]; then docker rm -f "$id" >/dev/null 2>&1 || true; fi
  exit "$rc"
}
trap cleanup EXIT
fail() { echo "smoke-image: $1" >&2; exit 1; }

id=$(docker run -d --memory=512m --cpus=0.5 -e PORT=9090 -p 127.0.0.1::9090 "$image")
base="http://$(docker port "$id" 9090/tcp | head -n 1)"
cookie=$(mktemp)
# Spring Boot can need more than 10 seconds to start on half a CPU.
get_with_retry() { curl -fsS --max-time 10 --retry 60 --retry-delay 1 --retry-all-errors "$@"; }

page_status=$(curl -sS --max-time 10 --retry 60 --retry-delay 1 --retry-all-errors -o /dev/null -w '%{http_code}' "$base/")
[[ $page_status == 200 ]] || fail "root page returns HTTP 200 (got $page_status)"
page=$(get_with_retry -c "$cookie" -b "$cookie" "$base/")
[[ $page == *'js/func'* ]] || fail 'root page contains js/func'
script=$(get_with_retry "$base/js/func.js")
[[ $script == *'reversi-play'* ]] || fail 'js/func.js contains reversi-play'
para='{"mMode":1,"mType":2,"mPlayer":1,"mAssist":1,"mGameSpd":0,"mEndAnim":1,"mMasuCntMenu":0,"mMasuCnt":8,"mPlayCpuInterVal":0,"mPlayDrawInterVal":0,"mEndDrawInterVal":100,"mEndInterVal":500,"mTheme":"Cerulean","mPlayerColor1":"#000000","mPlayerColor2":"#ffffff","mBackGroundColor":"#00ff00","mBorderColor":"#000000"}'
start=$(curl -fsS --max-time 10 -c "$cookie" -b "$cookie" --data-urlencode "para=$para" "$base/set-setting")
[[ $start == *'[SUCCESS]'* ]] || fail 'set-setting succeeds'
play=$(curl -fsS --max-time 10 -c "$cookie" -b "$cookie" -d 'y=2&x=4' "$base/reversi-play")
[[ $play == *'[SUCCESS]'* && $play == *'DrawSingle'* ]] || fail 'move y=2 x=4 succeeds and draws'
invalid=$(curl -fsS --max-time 10 -c "$cookie" -b "$cookie" -d 'y=2&x=4' "$base/reversi-play")
[[ $invalid == *'置けません'* ]] || fail 'repeated move is refused'

start_time=$(date +%s)
docker stop --time 10 "$id" >/dev/null
elapsed=$(( $(date +%s) - start_time ))
[[ $elapsed -le 10 ]] || fail 'container stops within 10 seconds'
exit_code=$(docker inspect -f '{{.State.ExitCode}}' "$id")
[[ $exit_code != 137 ]] || fail 'container exits without SIGKILL'
echo "$image passed the image smoke check"
