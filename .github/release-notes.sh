#!/bin/sh
# Writes the notes of the release of the current commit, from the commits since the previous version that is not a pre-release.
# Usage: release-notes.sh TAG
set -eu

previous=$(git describe --tags --abbrev=0 --match 'v[0-9]*' --exclude '*-*' HEAD^ 2>/dev/null || true)

section() {
	lines=$(git log --format='- %s (%h)' "$previous..HEAD" | grep -E "$2" || true)
	if [ -n "$lines" ]; then
		printf '## %s\n\n%s\n\n' "$1" "$lines"
	fi
}

if [ -n "$previous" ]; then
	section 'Breaking changes' '^- [a-z]+(\([^)]*\))?!:'
	section 'New' '^- feat(\([^)]*\))?:'
	section 'Fixed' '^- fix(\([^)]*\))?:'
	printf 'All the changes: https://github.com/labri-progress/cidiff/compare/%s...%s\n\n' "$previous" "$1"
else
	printf 'First release of CiDiff.\n\n'
fi
printf 'CiDiff needs Java 25 or later. See [how to install it](https://github.com/labri-progress/cidiff/tree/%s#install).\n' "$1"
