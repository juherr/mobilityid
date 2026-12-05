#!/usr/bin/env bash
# Exercises scripts/check-release-tags.sh against a throw-away bare remote: the `validate` job
# refuses a release whose tags (`vX.Y.Z`, `go/vX.Y.Z`, plus the retract-only `go/v1.1.1` for
# 0.2.0) already point at another commit, before any registry is touched.
set -euo pipefail

cd "$(dirname "$0")/../.."
script="$(pwd)/scripts/check-release-tags.sh"
failures=0
work=$(mktemp -d)
trap 'rm -rf "${work}"' EXIT

export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1

remote="${work}/remote.git"
git init --quiet --bare "${remote}"
git init --quiet "${work}/main"
git -C "${work}/main" config user.name test
git -C "${work}/main" config user.email test@example.invalid
git -C "${work}/main" commit --quiet --allow-empty -m first
first=$(git -C "${work}/main" rev-parse HEAD)
git -C "${work}/main" commit --quiet --allow-empty -m second
second=$(git -C "${work}/main" rev-parse HEAD)
git -C "${work}/main" push --quiet "${remote}" HEAD:refs/heads/main

# run <version> <commit>: prints the exit status of the script.
run() {
  local status=0
  "${script}" "${remote}" "$1" "$2" >/dev/null 2>&1 || status=$?
  echo "${status}"
}

# check <label> <actual> <expected>
check() {
  if [[ "$2" == "$3" ]]; then
    echo "ok: $1"
  else
    echo "FAIL: $1 -> '$2', expected '$3'"
    failures=$((failures + 1))
  fi
}

# annotated <tag> <commit> / lightweight <tag> <commit>: push such a tag to the remote.
annotated() {
  git -C "${work}/main" tag --annotate --message "$1" "$1" "$2"
  git -C "${work}/main" push --quiet "${remote}" "refs/tags/$1"
}
lightweight() {
  git -C "${work}/main" tag "$1" "$2"
  git -C "${work}/main" push --quiet "${remote}" "refs/tags/$1"
}
drop() {
  git -C "${work}/main" tag --delete "$1" >/dev/null
  git -C "${work}/main" push --quiet "${remote}" ":refs/tags/$1"
}

check "no tag yet: accepted" "$(run 0.2.0 "${first}")" 0

annotated v0.2.0 "${first}"
annotated go/v0.2.0 "${first}"
annotated go/v1.1.1 "${first}"
check "0.2.0 tags on the released commit: accepted" "$(run 0.2.0 "${first}")" 0
check "annotated v0.2.0 on another commit: refused" "$(run 0.2.0 "${second}")" 1

drop v0.2.0
drop go/v0.2.0
check "annotated go/v1.1.1 on another commit, 0.2.0: refused" "$(run 0.2.0 "${second}")" 1
check "go/v1.1.1 on the 0.2.0 commit, 0.3.0 from another commit: accepted" "$(run 0.3.0 "${second}")" 0

drop go/v1.1.1
lightweight go/v1.1.1 "${first}"
check "lightweight go/v1.1.1 on another commit, 0.2.0: refused" "$(run 0.2.0 "${second}")" 1

lightweight go/v0.3.0 "${first}"
check "lightweight go/v0.3.0 on another commit: refused" "$(run 0.3.0 "${second}")" 1

if [[ "${failures}" -ne 0 ]]; then
  echo "check-release-tags: ${failures} failure(s)"
  exit 1
fi
echo "check-release-tags: all cases pass"
