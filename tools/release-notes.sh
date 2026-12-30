#!/usr/bin/env bash
# Writes the release notes for a version from the commits since the last tag:
# "feat:" goes under New, "fix:" under Fixed, and everything else is left out.
# Usage: tools/release-notes.sh 0.1.2 [commit]
set -euo pipefail

version=$1
commit=${2:-HEAD}
url=https://github.com/claudehenchoz/waenn
last=$(git describe --tags --abbrev=0 --match 'v*' "$commit^" 2>/dev/null || true)
subjects=$(git log --reverse --no-merges --format=%s "${last:+$last..}$commit")

section() { # title, commit type
  local lines
  lines=$(sed -nE "s/^$2(\([^)]*\))?!?: */- /p" <<<"$subjects")
  if [ -n "$lines" ]; then printf '## %s\n%s\n\n' "$1" "$lines"; fi
}

changes=$(section New feat; section Fixed fix)
printf '%s\n\n' "${changes:-Small changes behind the scenes.}"
printf '**To install or update:** download `waenn-%s.apk` below and open it on your phone. An update goes over the old version.\n\n' "$version"
if [ -n "$last" ]; then
  echo "**Full Changelog**: $url/compare/$last...v$version"
else
  echo "**Full Changelog**: $url/commits/v$version"
fi
