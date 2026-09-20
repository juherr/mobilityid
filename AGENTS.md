# AGENTS.md

Guidance for coding agents working in this repository. `CLAUDE.md` imports this file and adds Claude Code specifics.

## Readme map

- Monorepo overview and quick commands: `README.md`.
- Scala/original library documentation and usage examples: `scala/README.md`.
- Java (`mobilityid4j`) documentation and API/tooling choices: `java/README.md`.
- Go, PHP and TypeScript design choices: `go/README.md`, `php/README.md`, `ts/README.md`.

## Project Snapshot

- Multi-workspace repository:
  - `scala/` -> legacy/primary Scala implementation (sbt, specs2).
  - `java/` -> Java 21 port (`mobilityid4j`) using Gradle.
  - `go/` -> Go port (`mobilityid.juherr.dev/go`) using Go toolchain.
  - `php/` -> PHP port (Composer package `juherr/mobility-id`, PHP 8.4+).
  - `ts/` -> TypeScript port (`@juherr/mobilityid`) using Bun + Vite+ instead of pnpm + Vitest.
- Tool versions are pinned in `mise.toml` (Java, Node, sbt, Gradle, PHP, Go, golangci-lint).
- Each workspace has its own `AGENTS.md` (commands, toolchain, style) and `README.md` (API design choices). Read the workspace `AGENTS.md` before working in it; this file only holds what is shared.

## Repository Layout

- `scala/core` (domain reference) and `scala/interpolators` (compile-time interpolators, `scala-2/` and `scala-3/` sources) -> `scala/AGENTS.md`.
- `java/src/main/java/dev/juherr/mobilityid4j` (+ `interpolators/MobilityIdParsers`) -> `java/AGENTS.md`.
- `go/mobilityid` -> `go/AGENTS.md`.
- `php/src`, `php/tests` (namespace `Juherr\MobilityId`) -> `php/AGENTS.md`.
- `ts/src` (`index.ts` barrel, `parsers.ts`), `ts/test` -> `ts/AGENTS.md`.
- `docs/` -> GitHub Pages site for the Go vanity import path (`mobilityid.juherr.dev`, `go-import` meta tag). Do not add docs there.

## Domain Architecture

All workspaces implement the same model; Scala (`scala/core`) is the behavior reference and the ports
mirror its test fixtures. Read `ContractId.scala`, `EvseId.scala`, `basicIdentifiers.scala` and
`checkDigit.scala` to understand the whole model before touching any port.

- Basic identifiers: `CountryCode` (ISO alpha-2), `PhoneCountryCode` (`+49` style, used by DIN),
  `ProviderId`/`PartyCode` (3 alphanumeric chars), `PartyId` (country + party code), `OperatorIdIso`
  and `OperatorIdDin`. All are `sealed trait` + private case class, constructed via companion `apply`
  that normalizes to uppercase and throws `IllegalArgumentException` on invalid input.
- `ContractId[T <: ContractIdStandard]` has three standards: `ISO` (ISO 15118), `EMI3` and `DIN`
  (DIN SPEC 91286). Each standard has a `ContractIdParser` (regex + check-digit validation) and
  conversions are expressed as `ContractIdConverter[From, To]` type-class instances
  (`DIN<->EMI3`, `EMI3->ISO`, `ISO->EMI3` for EMI3-shaped instances only; `ISO<->DIN` are
  deprecated). Ports model this as one class per standard (`ContractIdIso`, `ContractIdEmi3`,
  `ContractIdDin`) plus explicit conversion methods.
- `EvseId` has two formats, `EvseIdIso` (country code + operator + power outlet, optional `*`
  separators) and `EvseIdDin` (phone country code + DIN operator). `EvseId(string)` tries ISO then DIN.
- Check digits: `CheckDigitIso` is the ISO 15118 / EMI3 matrix-based algorithm (over a 14-char
  payload), `CheckDigitDin` is the DIN algorithm. They are pure functions shared by contract
  parsers; never change them without cross-language parity tests.
- Parsing entry points are the same shape in every language: strict `apply`/constructor that throws,
  a forgiving `opt`-style helper returning `Option`/`null`/`undefined`, and "interpolator"/parser
  helpers (Scala compile-time interpolators, `MobilityIdParsers` in Java/TS, `*Parser` classes in
  PHP, `parser.go` in Go).
- When adding behavior, add it to Scala first (or confirm it exists there), then port it with the
  same test cases to every workspace so parity stays verifiable.

## Build, Lint, and Test Commands

Every workspace is self-contained; run its commands from its own directory and see its `AGENTS.md`
for single-suite and lint invocations. Full gates per workspace:

| Workspace | Full gate (what CI runs) | Single suite |
|---|---|---|
| `scala/` | `sbt --server --batch "+gate"` (release preflight: `scripts/verify.sh`) | `sbt --server --batch "core/testOnly *ContractIdSpec"` |
| `java/` | `./gradlew check` | `./gradlew test --tests "*ContractIdTest"` |
| `go/` | `golangci-lint run && go vet ./... && go test -race -cover ./...` (CI adds `govulncheck`) | `go test ./... -run TestContractID` |
| `php/` | `composer check` (needs pcov or xdebug for Infection) | `./vendor/bin/phpunit --filter ContractIdIsoTest` |
| `ts/` | `bun run lint && bun run check` | `vp test ContractId` |

### CI and release

- One CI workflow per workspace (`.github/workflows/ci-{scala,java,go,php,ts}.yml`); only touch the workflow of the workspace you changed.
- `Release` (`release.yml`) is dispatched manually from `main` with the version as input: it checks `CHANGELOG.md` and `.github/release-notes/X.Y.Z.md`, runs the Java, TypeScript, PHP, Go and Scala preflights, and only when all pass publishes Java (Maven Central Portal via nmcp), Scala (Maven Central Portal via sbt `publishSigned` + `sonaRelease`, Scala 2.13 and 3), TypeScript (npm via Trusted Publishing/OIDC, no token) and PHP (a `git subtree split` of `php/` pushed to the `juherr/mobility-id-php` mirror that Packagist follows, via a deploy key) idempotently, then creates the signed `vX.Y.Z` and `go/vX.Y.Z` tags (Go has no registry: the tag is its release, fetched by proxy.golang.org) and the GitHub Release. Full procedure in `CONTRIBUTING.md`.
- `CI Workflows` (`ci-workflows.yml`) lints every workflow with actionlint and zizmor; every checkout uses `persist-credentials: false` and publishing workflows disable caches.
- Security gates: `dependency-submission.yml` submits the resolved Gradle graph (GitHub cannot parse Gradle) on `main` and uploads it on pull requests; `trusted-dependency-review.yml` (`workflow_run` from `main`) submits and reviews it for every PR and publishes the `Trusted dependency review` commit status, the check to require; `pull-request-lifecycle.yml` keeps that status in step with retargets, reopens and closes. Threat model, setup and post-merge checks: `CONTRIBUTING.md`, "Dependency review gate". Dependabot alerts on `main`; weekly/on-demand OWASP Dependency-Check full scan (`security.yml`, not a PR gate).

### License headers

All source files carry the same Apache 2.0 header, enforced per workspace (sbt-header, Spotless,
golangci-lint `goheader`, php-cs-fixer, Oxlint header plugin). Each workspace `AGENTS.md` gives the
validate/apply commands; CI fails on a missing header.

**Provenance.** `scala/core` is the modified New Motion code and keeps the 2014 notice (first
header line, `scala/build.sbt`). `ts/` is a port inspired by the Scala library and credits Julien
Herr only, by the maintainer's decision: its header template is `ts/license-header.txt`, its
`README.md` states the inspiration, and `ts/scripts/tests/header-policy.test.sh` proves the gate
rejects any other copyright line. `php/` follows the same policy (header template in
`php/.php-cs-fixer.dist.php`, Scala library credited in `php/README.md`). `java/` and `go/`
currently keep both lines. Root
`LICENSE` is the full Apache 2.0 text; root `NOTICE` lists the workspaces and which notice
applies to each. Packaged artifacts ship the full license text (`ts/LICENSE`) plus a `NOTICE`
with the copyright line, asserted by `scripts/verify-npm-package.sh`.

**License header format** (`scala/`, `java/`, `go/`; `php/` and `ts/` omit the 2014 line):
```
Copyright (c) 2014 The New Motion team, and respective contributors
Copyright (c) 2026 Julien Herr, and respective contributors

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

## Agent Workflow Expectations

- Make the smallest safe change that solves the request.
- Keep changes workspace-scoped when possible; a domain change is the exception and must land in every workspace (see Domain Architecture).
- Run targeted tests first, then broaden to module/all tests as needed.
- Do not refactor broadly unless requested.
- Preserve public API compatibility unless the task explicitly allows breaking changes.
- Keep documentation current while implementing changes:
  - Update the workspace `AGENTS.md` whenever its commands, toolchain, or quality gates evolve; update this file only for cross-workspace changes (layout, domain, release).
  - Update the root `README.md` and the workspace `README.md` incrementally as features, API choices, or tooling decisions change.
  - Record practical lessons learned (pitfalls, conventions, migration notes) in the relevant README/guide instead of leaving them only in PR/chat context.
  - Add a line to `CHANGELOG.md` under `Unreleased` for any user-visible change (Common Changelog, grouped by impact, breaking changes marked).

## Code Style (shared)

Language-specific rules live in each workspace `AGENTS.md`. Across all ports:

- Model identifiers as immutable value types with validation centralized in one factory/constructor.
- Two entry points per identifier: a strict one that throws on invalid input and a forgiving one that returns the language's "absent" value.
- Normalize to uppercase where the domain requires it; validate by regex + semantic checks (country code, lengths, check digits); error messages name the failed field.
- Uppercase through the port's ASCII-only helper (`asciiUpper` Go, `Ascii.toUpperCase` Java/Scala, `asciiUpperCase` TS; PHP `strtoupper` already is), never Unicode `toUpperCase`/`strings.ToUpper`: they turn `ſ`/`ı` into `S`/`I`, and Scala's follows the JVM locale (`i` → `İ` in Turkish).
- Keep deterministic precedence when several parsers are tried (ISO before DIN for EVSE IDs).
- Preserve check-digit behavior exactly; every port ships the same positive and negative fixtures.
- Comments only for non-obvious intent (algorithm details, standards mapping).

## Change Safety Checklist

Before finalizing a change, an agent should:

1. Run targeted tests for touched suites.
2. Run the workspace full gate (table above) before finishing.
3. For domain changes, run the full gate of every workspace you touched and check the ports stay in parity.
   For a validation or normalization change, run the shared vectors through every entry point: full-string parser, from-parts factory, check-digit functions.
4. Confirm no accidental API/signature changes.
5. Keep thrown error behavior backward compatible unless requested.

## Cursor and Copilot Rules

- Checked for Cursor rules in `.cursor/rules/` and `.cursorrules`: none found.
- Checked for Copilot instructions in `.github/copilot-instructions.md`: none found.
- If any of these files are added later, treat them as higher-priority local agent instructions and merge them into this guide.

## Renovate Configuration Notes

### mise.toml

`mise.toml` is updated by Renovate's built-in `mise` manager, which writes the version it proposes
as is: full versions for most tools (`sbt = "2.1.2"`, `go = "1.27.4"`), major only where the pin
already is (`java = "25"`, `node = "26"`). Minor and patch updates of the tools are grouped in one
`mise-tools` PR; majors come one per PR.

- `mise.toml` pins the local toolchain only. The CI workflows pin their own matrices (JDK 21/25,
  Go 1.26.x/1.27.x, PHP 8.4/8.5, Node), so a `mise.toml` change triggers only `ci-ts` (its ISO
  3166-1 generator runs on the mise JDK) and `ci-workflows`. Run the touched workspaces' gates
  locally before merging one.
- `php` stays on 8.4, the minimum supported version (`config.platform.php` in
  `php/composer.json`); a package rule caps it.
- An earlier regex custom manager rewrote the pins as `X.Y` through the `asdf` datasource. Renovate
  no longer knows that datasource ("Unknown datasource asdf" on the Dependency Dashboard), so the
  manager was removed.
- Renovate `matchPackageNames` matches the registry `packageName`, not the `depName` shown in PR
  titles: Scala 3 is `depName` `scala` but `packageName` `org.scala-lang:scala3-library_3`. Use
  `matchDepNames` for rules keyed on the short name.
- `ts/` is handled by the `bun` manager, which supersedes `npm` because of `ts/bun.lock`; JS rules
  list both managers. `@vitest/coverage-v8` is ignored by `bun` and proposed by a regex manager
  whose custom datasource (`vite-plus-vitest`) maps each stable `vite-plus` release to the Vitest
  version it bundles; the `vite-plus` group puts both in one branch, so `bun.lock` is regenerated
  with both.

Scala version policy (2.13 + the Scala 3 LTS only, enforced by an `allowedVersions` rule) is
documented in `scala/AGENTS.md`; specs2 is capped below 5 because 5.x is published for Scala 3 only.

## Notes for Future Agents

- Dependency updates are managed by Renovate (`.github/renovate.json`) for GitHub Actions, Gradle, sbt/Scala, and `mise.toml`.
- For feature parity work, mirror existing behavior from `scala/core` into each port incrementally, test cases first.
