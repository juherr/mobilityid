#!/usr/bin/env bash
# Creates and pushes the signed tags of a release on the released commit, idempotently:
#   vX.Y.Z     the common release;
#   go/vX.Y.Z  the Go module version (the module lives in `go/`), same commit, same signature;
#   go/v1.1.1  for 0.2.0 only: the retract-only tag whose go.mod retracts the phantom versions
#              proxy.golang.org synthesized from the 2021 Scala tags (CONTRIBUTING.md, "Go versions
#              and the retract-only `go/v1.1.1` tag"), so that `@latest` resolves to v0.2.0.
#
# A tag that already exists, locally or on the remote (a previous run, a maintainer, a concurrent
# push), is accepted only when it points at the released commit and carries a valid signature.
#
# Usage: create-release-tags.sh <remote> <version> <commit>
# Runs in the repository to tag; signs with its `user.signingkey` and `gpg.program`.
set -euo pipefail

if [[ $# -ne 3 ]]; then
  echo "usage: $0 <remote> <version> <commit>" >&2
  exit 2
fi
remote=$1 version=$2 commit=$3

# check_tag <tag>: the local tag points at the released commit and its signature verifies.
check_tag() {
  local tagged
  tagged=$(git rev-list -n 1 "refs/tags/$1")
  if [[ "${tagged}" != "${commit}" ]]; then
    echo "tag $1 points at ${tagged}, not at the released commit ${commit}" >&2
    return 1
  fi
  if ! git tag --verify "$1"; then
    echo "tag $1 has no valid signature" >&2
    return 1
  fi
}

# ensure_tag <tag> <message>
ensure_tag() {
  local tag=$1 message=$2
  if ! git rev-parse -q --verify "refs/tags/${tag}" >/dev/null; then
    git tag --sign --message "${message}" "${tag}" "${commit}"
  fi
  check_tag "${tag}"
  if ! git push "${remote}" "refs/tags/${tag}"; then
    # The remote holds another object under that name: check the remote one instead.
    git fetch --force "${remote}" "refs/tags/${tag}:refs/tags/${tag}"
    check_tag "${tag}"
  fi
}

# scripts/check-release-tags.sh checks the same list in the `validate` job, before publication.
ensure_tag "v${version}" "mobilityid ${version}"
ensure_tag "go/v${version}" "mobilityid ${version}"
if [[ "${version}" == "0.2.0" ]]; then
  ensure_tag "go/v1.1.1" "mobilityid-go 1.1.1 (retract-only)"
fi
