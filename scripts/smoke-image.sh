#!/usr/bin/env bash
# Check the Spring Boot page, session game flow, configured port, and shutdown.
# Usage: smoke-image.sh <image>
set -euo pipefail

image=${1:?Usage: smoke-image.sh <image>}
id=''
tmpdir=''
cleanup() {
  local rc=$?
  if [[ $rc -ne 0 && -n $id ]]; then docker logs "$id" >&2 || true; fi
  if [[ -n $tmpdir ]]; then rm -rf "$tmpdir"; fi
  if [[ -n $id ]]; then docker rm -f "$id" >/dev/null 2>&1 || true; fi
  exit "$rc"
}
trap cleanup EXIT
fail() { echo "smoke-image: $1" >&2; exit 1; }

id=$(docker run -d --memory=512m --cpus=0.5 -e PORT=9090 -e RENDER_GIT_COMMIT=smoke-test-commit -p 127.0.0.1::9090 "$image")
base="http://$(docker port "$id" 9090/tcp | head -n 1)"
tmpdir=$(mktemp -d)
cookie="$tmpdir/cookie"
# Spring Boot can need more than 10 seconds to start on half a CPU.
get_with_retry() { curl -fsS --max-time 10 --retry 60 --retry-delay 1 --retry-all-errors "$@"; }
header_value() { awk -v wanted="${2,,}" 'tolower($1) == wanted ":" { sub(/^[^:]*:[[:space:]]*/, ""); sub(/\r$/, ""); value=$0 } END { print value }' "$1"; }

page_status=$(curl -sS --max-time 10 --retry 60 --retry-delay 1 --retry-all-errors -D "$tmpdir/page.headers" -c "$cookie" -b "$cookie" -o "$tmpdir/page" -w '%{http_code}' "$base/")
[[ $page_status == 200 ]] || fail "root page returns HTTP 200 (got $page_status)"
page=$(cat "$tmpdir/page")
[[ $page == *'js/func'* ]] || fail 'root page contains js/func'
[[ $(header_value "$tmpdir/page.headers" Cache-Control) == *no-cache* ]] || fail 'root page has Cache-Control: no-cache'
[[ $(header_value "$tmpdir/page.headers" Last-Modified) =~ ' 20'[2-9][0-9]' ' ]] || fail 'root page has the build time as Last-Modified'
version_status=$(curl -sS --max-time 10 --retry 60 --retry-delay 1 --retry-all-errors -D "$tmpdir/version.headers" -o "$tmpdir/version" -w '%{http_code}' "$base/version")
[[ $version_status == 200 ]] || fail "version returns HTTP 200 (got $version_status)"
[[ $(cat "$tmpdir/version") == smoke-test-commit ]] || fail 'version contains the runtime commit environment variable'
version_type=$(header_value "$tmpdir/version.headers" Content-Type)
version_type=${version_type,,}
version_type=${version_type// /}
[[ $version_type == 'text/plain;charset=utf-8' ]] || fail 'version is UTF-8 plain text'
[[ $(header_value "$tmpdir/version.headers" Cache-Control) == no-store ]] || fail 'version has Cache-Control: no-store'
[[ $(header_value "$tmpdir/version.headers" X-Content-Type-Options) == nosniff ]] || fail 'version response has X-Content-Type-Options: nosniff'
[[ $(header_value "$tmpdir/version.headers" Referrer-Policy) == same-origin ]] || fail 'version response has Referrer-Policy: same-origin'
[[ -z $(grep -i '^set-cookie:' "$tmpdir/version.headers" || true) ]] || fail 'version does not set a cookie'
script_status=$(curl -sS --max-time 10 --retry 60 --retry-delay 1 --retry-all-errors -D "$tmpdir/script.headers" -o "$tmpdir/script" -w '%{http_code}' "$base/js/func.js")
[[ $script_status == 200 ]] || fail "js/func.js returns HTTP 200 (got $script_status)"
script=$(cat "$tmpdir/script")
[[ $script == *'reversiPlay'* ]] || fail 'js/func.js contains reversiPlay'
[[ $(header_value "$tmpdir/script.headers" Cache-Control) == *no-cache* ]] || fail 'js/func.js has Cache-Control: no-cache'
[[ $(header_value "$tmpdir/script.headers" Last-Modified) =~ ' 20'[2-9][0-9]' ' ]] || fail 'js/func.js has the build time as Last-Modified'
markup=$(get_with_retry "$base/js/markup.js")
[[ $markup == *'reversi_field'* ]] || fail 'js/markup.js contains reversi_field'

new_play_status=$(curl -sS --max-time 10 -o /dev/null -w '%{http_code}' -c "$tmpdir/new-cookie" -b "$tmpdir/new-cookie" --data-urlencode 'func=reversiPlay' -d 'y=1&x=3' "$base/FrontController")
[[ $new_play_status == 409 ]] || fail "reversiPlay without a game returns HTTP 409 (got $new_play_status)"
new_reset_status=$(curl -sS --max-time 10 -o /dev/null -w '%{http_code}' -c "$tmpdir/new-cookie" -b "$tmpdir/new-cookie" --data-urlencode 'func=reset' "$base/FrontController")
[[ $new_reset_status == 409 ]] || fail "reset without a game returns HTTP 409 (got $new_reset_status)"

external_status=$(curl -sS --max-time 10 -D "$tmpdir/external.headers" -o /dev/null -w '%{http_code}' -H 'Origin: https://example.invalid' -H 'Sec-Fetch-Site: cross-site' --data-urlencode 'func=redraw' "$base/FrontController")
[[ $external_status == 403 ]] || fail "external Origin returns HTTP 403 (got $external_status)"
same_origin_status=$(curl -sS --max-time 10 -o /dev/null -w '%{http_code}' -H "Origin: $base" --data-urlencode 'func=redraw' "$base/FrontController")
[[ $same_origin_status != 403 ]] || fail 'same-host Origin is accepted'

para='{"mMode":1,"mType":2,"mPlayer":1,"mAssist":1,"mGameSpd":0,"mEndAnim":1,"mMasuCntMenu":0,"mMasuCnt":8,"mPlayCpuInterVal":0,"mPlayDrawInterVal":0,"mEndDrawInterVal":100,"mEndInterVal":500,"mTheme":"Cerulean","mPlayerColor1":"#000000","mPlayerColor2":"#ffffff","mBackGroundColor":"#00ff00","mBorderColor":"#000000"}'
start_status=$(curl -sS --max-time 10 -D "$tmpdir/start.headers" -c "$cookie" -b "$cookie" -o "$tmpdir/start.body" -w '%{http_code}' --data-urlencode 'func=setSetting' --data-urlencode "para=$para" "$base/FrontController")
[[ $start_status == 200 ]] || fail "setSetting returns HTTP 200 (got $start_status)"
[[ $(cat "$tmpdir/start.body") == *'[SUCCESS]'* ]] || fail 'setSetting succeeds'
for response in page script external start; do
  [[ $(header_value "$tmpdir/$response.headers" X-Content-Type-Options) == nosniff ]] || fail "$response response has X-Content-Type-Options: nosniff"
  [[ $(header_value "$tmpdir/$response.headers" Referrer-Policy) == same-origin ]] || fail "$response response has Referrer-Policy: same-origin"
done
game_cookie=$(awk 'tolower($6) == "reversi-game" { print $7 }' "$cookie")
[[ -n $game_cookie ]] || fail 'session cookie contains reversi-game'
set_cookie() { tr -d '\r' < "$1" | grep -i "^set-cookie: $2=" || true; }
for name in JSESSIONID reversi-game; do
  value=$(set_cookie "$tmpdir/start.headers" "$name")
  [[ $value == *HttpOnly* && $value == *SameSite=Lax* && $value != *Secure* ]] || fail "$name cookie is HttpOnly, SameSite=Lax, and not Secure"
done

secure_status=$(curl -sS --max-time 10 -D "$tmpdir/secure.headers" -c "$tmpdir/secure-cookie" -b "$tmpdir/secure-cookie" -o "$tmpdir/secure.body" -w '%{http_code}' -H 'X-Forwarded-Proto: https' --data-urlencode 'func=setSetting' --data-urlencode "para=$para" "$base/FrontController")
[[ $secure_status == 200 ]] || fail "setSetting with forwarded HTTPS returns HTTP 200 (got $secure_status)"
for name in JSESSIONID reversi-game; do
  [[ $(set_cookie "$tmpdir/secure.headers" "$name") == *Secure* ]] || fail "X-Forwarded-Proto: https makes the $name cookie Secure"
done

play_status=$(curl -sS --max-time 10 -c "$cookie" -b "$cookie" -o "$tmpdir/play.body" -w '%{http_code}' --data-urlencode 'func=reversiPlay' -d 'y=2&x=4' "$base/FrontController")
[[ $play_status == 200 ]] || fail "legal move returns HTTP 200 (got $play_status)"
play=$(cat "$tmpdir/play.body")
[[ $play == *'[SUCCESS]'* && $play == *'DrawSingle'* ]] || fail 'move y=2 x=4 succeeds and draws'
repeat_status=$(curl -sS --max-time 10 -c "$cookie" -b "$cookie" -o "$tmpdir/repeat.body" -w '%{http_code}' --data-urlencode 'func=reversiPlay' -d 'y=2&x=4' "$base/FrontController")
[[ $repeat_status == 200 && $(cat "$tmpdir/repeat.body") == *'置けません'* ]] || fail 'repeated move is refused'

start_time=$(date +%s)
docker stop --time 10 "$id" >/dev/null
elapsed=$(( $(date +%s) - start_time ))
[[ $elapsed -le 10 ]] || fail 'container stops within 10 seconds'
exit_code=$(docker inspect -f '{{.State.ExitCode}}' "$id")
[[ $exit_code != 137 ]] || fail 'container exits without SIGKILL'
echo "$image passed the image smoke check"
