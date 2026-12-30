#!/usr/bin/env bash
set -euo pipefail

root=${SHARED_PAGE_ROOT:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)}
version_file="$root/scripts/shared-page.version"
source_dirs=(js css images fonts)
source_files=(manifest.json)
usage() {
  echo "usage: shared-page.sh sync <tag> | check" >&2
  exit 2
}

[[ $# -ge 1 ]] || usage
command=$1
case "$command" in
  sync)
    [[ $# -eq 2 ]] || usage
    tag=$2
    [[ $tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "invalid tag: $tag" >&2; exit 1; }
    ;;
  check)
    [[ $# -eq 1 ]] || usage
    ;;
  *) usage ;;
esac

temp=$(mktemp -d)
cleanup() { rm -rf "$temp"; }
trap cleanup EXIT

if [[ -n ${SHARED_PAGE_SOURCE:-} ]]; then
  source_root=$SHARED_PAGE_SOURCE
else
  if [[ $command == sync ]]; then
    source_tag=$tag
  else
    [[ -f $version_file ]] || { echo "missing $version_file" >&2; exit 1; }
    IFS= read -r source_tag < "$version_file" || true
    [[ $source_tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "invalid tag in $version_file" >&2; exit 1; }
  fi
  archive="$temp/source.tar.gz"
  curl -fsSL --retry 5 --retry-all-errors --max-time 60 "https://github.com/yuta-yoshinaga/reversigo/archive/refs/tags/$source_tag.tar.gz" -o "$archive"
  mkdir "$temp/archive"
  tar -xzf "$archive" -C "$temp/archive"
  source_root=$(find "$temp/archive" -mindepth 1 -maxdepth 1 -type d -print -quit)
fi

for entry in "$source_root"/public/.[!.]* "$source_root"/public/..?* "$source_root"/public/*; do
  [[ -e $entry || -L $entry ]] || continue
  name=${entry##*/}
  if [[ $name != index.html && ! " ${source_dirs[*]} " =~ " $name " && ! " ${source_files[*]} " =~ " $name " ]]; then
    echo "unknown entry in source public/: $name" >&2
    exit 1
  fi
done
for name in "${source_dirs[@]}"; do
  [[ -d "$source_root/public/$name" ]] || { echo "missing source public/$name" >&2; exit 1; }
done
[[ -f "$source_root/public/index.html" ]] || { echo "missing source public/index.html" >&2; exit 1; }
for name in "${source_files[@]}"; do
  entry="$source_root/public/$name"
  if [[ -e $entry || -L $entry ]]; then
    [[ -f $entry && ! -L $entry ]] || { echo "source public/$name is not a regular file" >&2; exit 1; }
  fi
done

if [[ $command == sync ]]; then
  index_tag=$tag
else
  [[ -f $version_file ]] || { echo "missing $version_file" >&2; exit 1; }
  IFS= read -r index_tag < "$version_file" || true
  [[ $index_tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "invalid tag in $version_file" >&2; exit 1; }
fi
python3 -I - "$source_root/public/index.html" "$temp/index.html" "$index_tag" <<'PYINDEX'
import pathlib
import re
import sys

source = pathlib.Path(sys.argv[1]).read_bytes()
tag = sys.argv[3].encode()
lines = source.splitlines(keepends=True)
old = b"        Reversi.start('#reversi');"
new = b"        Reversi.start('#reversi', { storage: 'spring', dialect: 'legacy', features: ['resume', 'redraw', 'undo', 'changeSettings', 'Moves', 'GameResult', 'Type3'] });"
counts = [sum(line.rstrip(b"\r\n") == old for line in lines)]
if counts[0] != 1:
    raise SystemExit(f"expected one startup line, found {counts[0]}")
for i, line in enumerate(lines):
    if line.rstrip(b"\r\n") == old:
        lines[i] = new + (b"\r\n" if line.endswith(b"\r\n") else b"\n" if line.endswith(b"\n") else b"")
        break
text = b"".join(lines)
# Older page releases had no cache version, so browsers may keep an old func.js.
text, count = re.subn(rb'(property="og:image" content=")https://reversigo\.onrender\.com', rb'\1https://reversispring.onrender.com', text)
if count != 1:
    raise SystemExit(f"expected one og:image host, found {count}")
pattern = rb'((?:src|href)="\./(?:js/[^"/]+\.js|css/[^"/]+\.css))("(?:\s|>))'
refs = list(re.finditer(pattern, text))
js = sum(b"./js/" in match.group(1) for match in refs)
css = sum(b"./css/" in match.group(1) for match in refs)
if not js or not css:
    raise SystemExit(f"expected js and css references, found js={js} css={css}")
text = re.sub(pattern, lambda m: m.group(1) + b"?v=" + tag + m.group(2), text)
pathlib.Path(sys.argv[2]).write_bytes(text)
PYINDEX

if [[ $command == sync ]]; then
  for name in "${source_files[@]}"; do
    entry="$root/src/main/resources/static/$name"
    if [[ -e $entry || -L $entry ]]; then
      [[ -f $entry && ! -L $entry ]] || { echo "src/main/resources/static/$name is not a regular file" >&2; exit 1; }
    fi
  done
  stage="$temp/static"
  mkdir "$stage"
  for name in "${source_dirs[@]}"; do cp -a "$source_root/public/$name" "$stage/$name"; done
  cp "$temp/index.html" "$stage/index.html"
  for name in "${source_files[@]}"; do
    if [[ -f "$source_root/public/$name" ]]; then cp "$source_root/public/$name" "$stage/$name"; fi
  done
  for name in "${source_dirs[@]}"; do
    rm -rf "$root/src/main/resources/static/$name"
    cp -a "$stage/$name" "$root/src/main/resources/static/$name"
  done
  cp "$stage/index.html" "$root/src/main/resources/static/index.html"
  for name in "${source_files[@]}"; do
    rm -f "$root/src/main/resources/static/$name"
    if [[ -f "$stage/$name" ]]; then cp "$stage/$name" "$root/src/main/resources/static/$name"; fi
  done
  printf '%s\n' "$tag" > "$version_file"
  exit 0
fi

[[ -f $version_file ]] || { echo "missing $version_file" >&2; exit 1; }
IFS= read -r tag < "$version_file" || true
[[ $tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "invalid tag in $version_file" >&2; exit 1; }
status=0
# Short names keep the report readable.
ln -s "$(cd "$source_root/public" && pwd)" "$temp/expected"
ln -s "$(cd "$root/src/main/resources/static" && pwd)" "$temp/actual"
for name in "${source_dirs[@]}"; do
  if ! (cd "$temp" && diff -rq -- "expected/$name" "actual/$name") >&2; then status=1; fi
done
for name in "${source_files[@]}"; do
  expected="$source_root/public/$name"
  actual="$root/src/main/resources/static/$name"
  if [[ -e $expected || -L $expected ]]; then
    if [[ -e $actual || -L $actual ]]; then
      if [[ -f $actual && ! -L $actual ]]; then
        if ! cmp -s "$expected" "$actual"; then
          diff -u --label="expected src/main/resources/static/$name" --label="actual src/main/resources/static/$name" "$expected" "$actual" >&2 || true
          status=1
        fi
      else
        echo "actual src/main/resources/static/$name is not a regular file" >&2
        status=1
      fi
    else
      echo "missing actual src/main/resources/static/$name" >&2
      status=1
    fi
  elif [[ -e $actual || -L $actual ]]; then
    echo "unexpected actual src/main/resources/static/$name" >&2
    status=1
  fi
done
if ! cmp -s "$temp/index.html" "$root/src/main/resources/static/index.html"; then
  diff -u --label="expected src/main/resources/static/index.html" --label="actual src/main/resources/static/index.html" "$temp/index.html" "$root/src/main/resources/static/index.html" >&2 || true
  status=1
fi
if [[ $status -eq 0 ]]; then
  echo "src/main/resources/static/ matches reversigo $tag"
fi
exit "$status"
