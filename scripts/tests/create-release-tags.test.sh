#!/usr/bin/env bash
# Exercises scripts/create-release-tags.sh against a throw-away bare remote and a throw-away GPG
# key: the release tags (`vX.Y.Z`, `go/vX.Y.Z`, plus the retract-only `go/v1.1.1` for 0.2.0) are
# created signed on the released commit, a re-run is a no-op, and a tag that already exists on
# the remote (a previous run, a maintainer, a concurrent push) is accepted only when it is signed
# and points at the released commit.
set -euo pipefail

cd "$(dirname "$0")/../.."
script="$(pwd)/scripts/create-release-tags.sh"
failures=0
work=$(mktemp -d)
trap 'gpgconf --kill gpg-agent >/dev/null 2>&1 || true; rm -rf "${work}"' EXIT

export GNUPGHOME="${work}/gnupg"
export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1
mkdir -m 700 "${GNUPGHOME}"
gpg --batch --quiet --passphrase '' --quick-gen-key 'mobilityid test <test@example.invalid>' ed25519 sign never 2>/dev/null
signing_key=$(gpg --batch --with-colons --list-secret-keys | awk -F: '$1 == "sec" { print $5; exit }')

# repo <dir>: a git repository that signs tags with the throw-away key.
repo() {
  git init --quiet "$1"
  git -C "$1" config user.name test
  git -C "$1" config user.email test@example.invalid
  git -C "$1" config user.signingkey "${signing_key}"
}

remote="${work}/remote.git"
git init --quiet --bare "${remote}"
repo "${work}/main"
git -C "${work}/main" commit --quiet --allow-empty -m first
first=$(git -C "${work}/main" rev-parse HEAD)
git -C "${work}/main" commit --quiet --allow-empty -m second
second=$(git -C "${work}/main" rev-parse HEAD)
git -C "${work}/main" push --quiet "${remote}" HEAD:refs/heads/main

# run <dir> <version> <commit>: runs the script from <dir>, prints its exit status.
run() {
  local status=0
  (cd "$1" && "${script}" "${remote}" "$2" "$3") >/dev/null 2>&1 || status=$?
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

# remote_tag <tag>: "<commit> <signed|unsigned>" of the tag on the remote, or "absent".
remote_tag() {
  if ! git -C "${remote}" rev-parse -q --verify "refs/tags/$1" >/dev/null; then
    echo absent
    return
  fi
  local signed=unsigned
  git -C "${remote}" tag --verify "$1" >/dev/null 2>&1 && signed=signed
  echo "$(git -C "${remote}" rev-list -n 1 "refs/tags/$1") ${signed}"
}

check "0.2.0 is created" "$(run "${work}/main" 0.2.0 "${first}")" 0
check "0.2.0: v0.2.0 signed on the released commit" "$(remote_tag v0.2.0)" "${first} signed"
check "0.2.0: go/v0.2.0 signed on the released commit" "$(remote_tag go/v0.2.0)" "${first} signed"
check "0.2.0: retract-only go/v1.1.1 signed on the released commit" "$(remote_tag go/v1.1.1)" "${first} signed"
check "0.2.0: go/v1.1.1 says it is retract-only" \
  "$(git -C "${remote}" for-each-ref --format='%(contents:subject)' refs/tags/go/v1.1.1)" \
  "mobilityid-go 1.1.1 (retract-only)"

check "a re-run of 0.2.0 on the same commit succeeds" "$(run "${work}/main" 0.2.0 "${first}")" 0

repo "${work}/fresh"
git -C "${work}/fresh" fetch --quiet "${remote}" 'refs/heads/*:refs/heads/*'
check "a re-run of 0.2.0 from a clone without the tags succeeds" "$(run "${work}/fresh" 0.2.0 "${first}")" 0

check "0.2.0 from another commit is refused" "$(run "${work}/fresh" 0.2.0 "${second}")" 1
check "the refused run leaves v0.2.0 alone" "$(remote_tag v0.2.0)" "${first} signed"

check "0.3.0 is created" "$(run "${work}/main" 0.3.0 "${second}")" 0
check "0.3.0: v0.3.0 signed" "$(remote_tag v0.3.0)" "${second} signed"
check "0.3.0: go/v0.3.0 signed" "$(remote_tag go/v0.3.0)" "${second} signed"
check "0.3.0 does not move the retract-only tag" "$(remote_tag go/v1.1.1)" "${first} signed"

# A tag pushed to the remote after the checkout (a maintainer, a concurrent run): the local
# repository does not know it, so the push is rejected and the remote tag is checked instead.
repo "${work}/other"
git -C "${work}/other" fetch --quiet "${remote}" 'refs/heads/*:refs/heads/*'
git -C "${work}/other" tag --sign --message "mobilityid 0.4.0" v0.4.0 "${second}"
git -C "${work}/other" push --quiet "${remote}" refs/tags/v0.4.0
check "a concurrent signed tag on the released commit is accepted" "$(run "${work}/fresh" 0.4.0 "${second}")" 0
check "0.4.0: go/v0.4.0 still created" "$(remote_tag go/v0.4.0)" "${second} signed"

git -C "${work}/other" tag --annotate --message "mobilityid 0.5.0" v0.5.0 "${second}"
git -C "${work}/other" push --quiet "${remote}" refs/tags/v0.5.0
check "a concurrent unsigned tag is refused" "$(run "${work}/fresh" 0.5.0 "${second}")" 1

git -C "${work}/other" tag --sign --message "mobilityid 0.6.0" v0.6.0 "${first}"
git -C "${work}/other" push --quiet "${remote}" refs/tags/v0.6.0
check "a concurrent tag on another commit is refused" "$(run "${work}/fresh" 0.6.0 "${second}")" 1

if [[ "${failures}" -ne 0 ]]; then
  echo "create-release-tags: ${failures} failure(s)"
  exit 1
fi
echo "create-release-tags: all cases pass"
