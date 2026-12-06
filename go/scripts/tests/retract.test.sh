#!/usr/bin/env bash
# Proves, for the version being released, that the retract directives of go.mod keep `@latest`
# away from the phantom versions once the retract-only go/v1.1.1 tag exists. A file-based module
# proxy replays the versions proxy.golang.org knows: v0.1.0 and the phantom v1.0.0 and v1.1.0
# synthesized from Scala root tags, plus the retract-only v1.1.1, the released v0.2.0 and the
# version under test, the last three carrying this repository's go.mod. The go command reads
# retractions from the highest version, so the version under test must not be retracted, must be
# listed by `go list -m -versions` next to v0.2.0 only, and `@latest` must select the highest
# non-retracted release (a prerelease is never `@latest` while a release exists).
#
# Usage: retract.test.sh <X.Y.Z[-prerelease]>  (the release version, without the leading "v")
set -euo pipefail

if [[ $# -ne 1 || ! "$1" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$ ]]; then
  echo "Usage: $0 <X.Y.Z[-prerelease]> (the version being released, without the leading v)" >&2
  exit 2
fi
release="v$1"

cd "$(dirname "$0")/../.."
module="mobilityid.juherr.dev/go"
work="$(mktemp -d "${TMPDIR:-/tmp}/mobilityid-go-retract.XXXXXX")"
trap 'rm -rf "${work}"' EXIT
proxy="${work}/proxy/${module}/@v"
mkdir -p "${proxy}"
touch "${proxy}/list"

add_version() { # version, go.mod file; a version already in the fixture keeps its first go.mod
  grep -qxF "$1" "${proxy}/list" && return 0
  printf '{"Version":"%s","Time":"2026-01-01T00:00:00Z"}\n' "$1" > "${proxy}/$1.info"
  cp "$2" "${proxy}/$1.mod"
  echo "$1" >> "${proxy}/list"
}
printf 'module %s\n' "${module}" > "${work}/synthesized.mod"
add_version v0.1.0 "${work}/synthesized.mod"
add_version v1.0.0 "${work}/synthesized.mod"
add_version v1.1.0 "${work}/synthesized.mod"
add_version v1.1.1 go.mod
add_version v0.2.0 go.mod
add_version "${release}" go.mod

export GOPROXY="file://${work}/proxy" GOSUMDB=off GOFLAGS=-mod=mod GOTOOLCHAIN=local
export GOMODCACHE="${work}/modcache" GOPATH="${work}/gopath"
cd "${work}"

if [[ "$(go list -m -retracted "${module}@${release}")" == *"(retracted)"* ]]; then
  echo "FAIL go.mod retracts ${release}: releasing $1 would publish a retracted version" >&2
  exit 1
fi

status=0
check() { # description, expected, actual
  if [[ "$2" == "$3" ]]; then echo "ok   $1"; else echo "FAIL $1: expected '$2', got '$3'"; status=1; fi
}
sorted() { tr ' ' '\n' | sort -u | xargs; } # order-independent comparison of `go list` output
# Highest release (no prerelease) among the non-retracted versions, compared numerically.
latest="$(printf '%s\n' 0.2.0 "$1" | grep -v -- - | sort -t. -k1,1n -k2,2n -k3,3n | tail -n 1)"

check "${release} is not retracted" "${module} ${release}" "$(go list -m -retracted "${module}@${release}")"
check "retracted versions are hidden" "$(echo "${module} v0.2.0 ${release}" | sorted)" \
  "$(go list -m -versions "${module}" | sorted)"
check "every version is listed with -retracted" "$({ echo "${module}"; cat "${proxy}/list"; } | sorted)" \
  "$(go list -m -retracted -versions "${module}" | sorted)"
check "@latest resolves to the highest non-retracted release" "${module} v${latest}" \
  "$(go list -m "${module}@latest")"
check "v1.1.1 is retracted" "${module} v1.1.1 (retracted)" "$(go list -m -retracted "${module}@v1.1.1")"
exit "${status}"
