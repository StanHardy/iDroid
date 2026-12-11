#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later

# Checks the rules that need neither a device nor the firmware, on every change
# (.github/workflows/checks.yml):
#   scripts/check-repo.sh spdx            every source file names its license on line 1 or 2
#   scripts/check-repo.sh links           every relative link in a Markdown file resolves
#   scripts/check-repo.sh signoff RANGE   every commit in RANGE carries a DCO trailer
set -e
cd "$(dirname "$0")/.."

spdx() {
  fails=0
  while IFS= read -r f; do
    [ -n "$f" ] || continue
    head -2 "$f" | grep -q 'SPDX-License-Identifier' || { echo "no SPDX line: $f"; fails=1; }
  done <<EOF
$(git ls-files '*.c' '*.cpp' '*.h' '*.hpp' '*.go' '*.java' '*.m' '*.py' '*.sh' '*.S' \
  '*.inc' '*.cjs' '*.js' '*.css' '*.html' '*.tbd')
EOF
  return $fails
}

links() {
  python3 - <<'PY'
import os, re, subprocess, sys

bad = 0
files = subprocess.check_output(['git', 'ls-files', '*.md'], text=True).splitlines()
for path in files:
    base = os.path.dirname(path)
    with open(path, encoding='utf-8') as f:
        text = f.read()
    for m in re.finditer(r']\(([^)\s]+)\)', text):
        url = m.group(1)
        if re.match(r'[a-zA-Z][a-zA-Z0-9+.-]*:', url) or url.startswith(('#', '/')):
            continue
        target = url.split('#')[0]
        if not target:
            continue
        if not os.path.exists(os.path.normpath(os.path.join(base, target))):
            print(f'{path}: {url}')
            bad = 1
sys.exit(bad)
PY
}

signoff() {
  range=${1:?usage: check-repo.sh signoff RANGE}
  fails=0
  for c in $(git rev-list --no-merges "$range"); do
    if ! git log -1 --format=%B "$c" | grep -qE '^Signed-off-by: .+ <.+@.+>$'; then
      echo "no Signed-off-by: $(git log -1 --format='%h %s' "$c")"
      fails=1
    fi
  done
  return $fails
}

case "${1:-}" in
  spdx) spdx ;;
  links) links ;;
  signoff) shift; signoff "$@" ;;
  *) echo "usage: $0 spdx | links | signoff RANGE" >&2; exit 2 ;;
esac
