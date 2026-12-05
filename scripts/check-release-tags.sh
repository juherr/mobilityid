#!/usr/bin/env bash
# Refuses a release whose tags already exist on the remote on another commit, before anything is
# published. Checks `vX.Y.Z`, `go/vX.Y.Z` (the Go module version, the module lives in `go/`) and,
# for 0.2.0 only, the retract-only `go/v1.1.1`. A tag that is absent, or that points at the
# released commit, is accepted.
#
# Usage: check-release-tags.sh <remote> <version> <commit>
# Read-only (`git ls-remote`): no signing key, no push. Exit 0 when every tag is free or on
# <commit>, 1 otherwise.
set -euo pipefail

if [[ $# -ne 3 ]]; then
  echo "usage: $0 <remote> <version> <commit>" >&2
  exit 2
fi
remote=$1 version=$2 commit=$3

tags=("v${version}" "go/v${version}")
# Same list as scripts/create-release-tags.sh, which creates them in the `finalize` job.
if [[ "${version}" == "0.2.0" ]]; then
  tags+=("go/v1.1.1")
fi

status=0
for tag in "${tags[@]}"; do
  # An annotated (signed) tag is peeled to its commit; a lightweight tag has no `^{}` entry.
  remote_tag=$(git ls-remote --tags "${remote}" "refs/tags/${tag}^{}" | awk '{print $1}')
  if [[ -z "${remote_tag}" ]]; then
    remote_tag=$(git ls-remote --tags "${remote}" "refs/tags/${tag}" | awk '{print $1}')
  fi
  if [[ -n "${remote_tag}" && "${remote_tag}" != "${commit}" ]]; then
    echo "Tag ${tag} already points to ${remote_tag}, not ${commit}." >&2
    status=1
  fi
done
exit "${status}"
