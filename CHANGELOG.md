# Changelog

All notable changes to this repository are documented here, grouped by workspace. The format
follows [Common Changelog](https://common-changelog.org) and versions follow
[Semantic Versioning](https://semver.org). A release is cut by the dispatched `Release` workflow,
which requires a dated section for the version below and a matching file in
`.github/release-notes/`.

## [Unreleased]

## [0.2.0] - 2026-12-06

### Added

- **Release:** Go joins the common `Release` workflow: a `Preflight Go` job runs the Go gates
  (`go mod tidy -diff`, lint, vet, race tests, govulncheck and the retraction proof) before any
  registry is touched, and the workflow creates the signed `go/vX.Y.Z` tag on the very commit it
  tags `vX.Y.Z` (with 0.2.0, also the retract-only `go/v1.1.1`); a tag that already exists is
  accepted only when it is signed and on that commit. The tag-triggered `Release Go` workflow is
  removed. `CONTRIBUTING.md` gains
  an external verification runbook (clean consumers for the five implementations).
- **Scala:** quality gates: Scalafmt (`.scalafmt.conf`), Scalafix (`OrganizeImports`,
  `RemoveUnused`), fatal compiler warnings on both Scala versions, license headers on test
  sources too, and MiMa binary-compatibility checks of `core` and `interpolators` against the
  last release on Maven Central (skipped until the first one).
- **Release:** the Maven Central jobs (Java and Scala) distinguish a version that is fully
  visible (skipped), never published (uploaded), partially visible (a previous upload still
  propagating: waited for, never uploaded again) or unknown (refused), and wait up to two
  hours for repo1 to serve a release instead of thirty minutes (`scripts/wait-central-release.sh`).
- **Release:** the `Release` workflow now also publishes Scala to Maven Central: a `Preflight
  Scala` job runs `scala/scripts/verify.sh` (full gate on Scala 2.13 and 3, release guard
  wiring proof, consumer smoke from an isolated repository), then `Release Scala` stages both
  Scala versions with `publishSigned` and releases the bundle with `sonaRelease`, idempotently.

- **All ports:** a separator policy for contract id parsing (ISO, EMI3 and DIN): `CONSISTENT`
  (the default, see Changed), `LENIENT` (each separator optional on its own, the previous
  behaviour) and `COMPACT` (no separator). A rejected input fails with the `format` reason.
  Scala `ContractId[T](s, SeparatorPolicy.Lenient)` and the matching `tryParse`/`opt`
  overloads, Java `parseStrict`/`parse`/`tryParse(standard, raw, SeparatorPolicy)`, Go
  `NewContractIDWithSeparatorPolicy`, PHP `of()`/`opt()` with a `SeparatorPolicy` argument,
  TypeScript `SeparatorPolicies` as an optional third argument (#127).

- **TypeScript:** `tryParse` on every identifier and in `MobilityIdParsers`, returning a
  `ParseResult<T>` (`{ ok: true, value }` or `{ ok: false, error }`) so callers get the failure
  reason without exceptions.
- **TypeScript:** `ValidationError`, thrown by every strict factory and parser on invalid input.
  It extends `TypeError`, so existing `instanceof TypeError` checks still hold.
- **TypeScript:** `tryParse` failures carry a stable, machine-readable `reason` next to the
  human `error`: a closed `ParseFailureReason` union (`format`, `country-code`,
  `phone-country-code`, `provider-id`, `operator-id`, `id-type`, `power-outlet-id`, `instance`,
  `check-digit`, `unconvertible`), also exposed as `ValidationError.reason`. A component code is
  given only when the failing part can be told apart (the starred EVSE form, a component
  factory), anything else is `format` (#92). The table is in `ts/README.md`.
- **Scala:** `tryParse(s): Either[ParseFailure, T]` on every identifier (`ContractId.tryParse[T]`
  included), whose failure carries the strict factory's message and a `ParseFailureReason` with
  the codes the TypeScript port uses (#94). The strict factories throw `ValidationException`, an
  `IllegalArgumentException` with the same `reason`; contract id conversions throw
  `ContractIdConversionException`, an `IllegalStateException` with the `Unconvertible` reason.
  Existing `catch` blocks keep working; the table is in `scala/README.md`.
- **Java:** `tryParse` on every identifier (`ContractId.tryParse(standard, raw)`) and
  `MobilityIdParsers.tryParseX`, returning a sealed `ParseResult<T>` (`Success` or `Failure`
  with the strict message and a `ParseFailureReason` whose `code()` is the TypeScript code);
  new strict `parseStrict` on `EvseIdIso`, `EvseIdDin`, `EvseId` and `PartyId`. Strict
  factories throw `ValidationException` (an `IllegalArgumentException`) and `convertTo` throws
  `ContractIdConversionException` (an `IllegalStateException`), both carrying `reason()`;
  existing messages are unchanged; new tolerant `MobilityIdParsers.parsePartyId` (#94).
- **PHP:** every strict factory, conversion and check-digit function throws
  `ValidationException`, a subclass of `InvalidArgumentException` (existing `catch` blocks and
  messages are unchanged), whose `reason` is a `ParseFailureReason` backed enum carrying the
  same ten codes as TypeScript. Full EVSE ids are attributed like in TypeScript; every
  conversion PHP refuses is `unconvertible` (#94).

- **Repository:** the dependency review of pull requests, Java graph included, is now computed
  from `main` for every pull request (forks and Dependabot included) and published as the
  `Trusted dependency review` commit status, the check to require; setup in `CONTRIBUTING.md`.
- **Release:** the `Release` workflow now also publishes PHP: a `Preflight PHP` job runs
  `composer check`, then `Release PHP` pushes a `git subtree split` of `php/` to the
  `juherr/mobility-id-php` mirror as `vX.Y.Z`, the repository Packagist follows (Packagist
  cannot index a package in a sub-directory). The package ships `LICENSE` and `NOTICE`, and
  `composer.json` carries keywords, homepage and support links.
- **PHP:** 400 cross-language check-digit fixtures (`tests/fixtures/check-digit-{iso,din}.csv`,
  computed by the TypeScript port and verified by the Go port) and unit tests for the ISO
  check-digit matrix arithmetic.
- **Go:** typed sentinel errors (`ErrInvalidCountryCode`, `ErrInvalidContractID`,
  `ErrInvalidCheckDigit`, `ErrInvalidEvseID`, `ErrUnconvertibleContractID`, ...) wrapped with
  `%w` by every constructor, parser and conversion, so callers use `errors.Is`; a composite
  identifier also wraps the failing component's sentinel.
- **Go:** `PartyID.CountryCode()` and `PartyID.PartyCode()` accessors.
- **Go:** testable `Example*` functions for the main entry points (shown on pkg.go.dev), `Fuzz*`
  targets for the parsers, the `FromParts` builders and the check digits, and the 400
  cross-language check-digit fixtures in `mobilityid/testdata/`.
- **Go:** every constructor, parser, `FromParts` builder, conversion, check-digit calculation
  and `UnmarshalText` returns a `*ParseError` carrying a stable `Reason` (the ten codes of the
  TypeScript `ParseFailureReason`, `ReasonFormat` to `ReasonUnconvertible`), read with
  `errors.As`. Messages and `errors.Is` matches are unchanged (#94).
- **Java:** jqwik property-based suites for check digits and contract-id round trips; JaCoCo
  coverage gates (90 % lines, 80 % branches); japicmp API-compatibility check against the last
  published release; isolated consumer smoke consuming the published artifact from Java on the
  module path and from Kotlin (classpath, strict JSpecify) (`java/scripts/verify-consumer.sh`); `java/scripts/verify.sh` as the single verification entry
  point.
- **Repository:** workflow linting (actionlint, zizmor), Codecov diff coverage on pull requests
  (Java flag first), tested release scripts (`scripts/tests`: version validation, Central resolution check, npm tarball content), `CONTRIBUTING.md`, this changelog.

### Fixed

- **PHP:** identifiers followed by a newline (`"NL-TNM-000122045-U\n"`, `"+49*810*000\n"`,
  `"TNM\n"`) are rejected like in the other ports. A bare PCRE `$` also matched before a final
  `\n`, so some factories kept the newline in the value (`ProviderId`, `OperatorIdIso`,
  `OperatorIdDin`, `PhoneCountryCode`, power outlet ids), others dropped it silently (EVSE
  ids, contract ids under `SeparatorPolicy::Lenient`, `PartyId::parse`), and `CountryCode::of`
  threw a `League\ISO3166` exception instead of a `ValidationException`. Every anchored
  pattern now uses the `D` modifier, including the strings returned by
  `ContractIdParser::get{Iso,Emi3,Din}FullRegex()` and `EvseIdParser::get{Iso,Din}EvseIdRegex()`
  (#131).
- **Scala, Java, TypeScript, PHP:** ISO EVSE ids with a lowercase `e` id type
  (`fr*55c*e84400*svg*1`) are accepted like the rest of the id already was, and still render
  `FR*55C*E84400*SVG*1`; they used to be rejected because only that letter was matched
  case-sensitively (#92). DIN parsing is unchanged.
- **Scala, Java, TypeScript, Go:** every factory, parser and check-digit function now
  uppercases ASCII letters only, as PHP already did (#92). This is an observable change:
  inputs that used to be accepted are now rejected. Lowercase ASCII input, the `e` id type
  included, stays accepted.
  - The cause: Unicode case mapping turns some non-ASCII letters into ASCII ones (`ſ` U+017F to
    `S`, `ı` U+0131 to `I`), and the ports uppercased before validating.
  - Go accepted such letters everywhere, `FR*55C*E84400*ſVG*1` and the country code `ſe`
    included. Values that `go/v0.1.0` accepted are therefore rejected.
  - Scala, Java and TypeScript accepted them only in the from-parts factories and the
    check-digit functions: `EvseIdIso("FR", "55C", "84400*ſVG*1")`, a contract id instance or
    check digit in `ı`, `CheckDigitIso("NLſVG000122045")`.
  - Scala also uppercased with the JVM default locale. Under a Turkish locale, lowercase input
    containing an `i` (the country code `it`, for example) was rejected, because `i` uppercased
    to `İ`.
- **TypeScript:** `EvseIdIso.fromParts` and `EvseIdDin.fromParts` now validate the power outlet
  id, as `EvseId.fromParts` and the parsers already did; `("+49", "810", "abc")` used to build
  `+49*810*ABC`. They throw `Invalid powerOutletId for ISO format` (or `DIN`), reason
  `power-outlet-id`.
- **Scala:** `EvseIdIso(s)` returns `None` on a well formed id whose country code is unknown
  (`XX*TNM*E1`), as `EvseId(s)` already did; it threw `IllegalArgumentException` (#94).
- **Go:** `go get mobilityid.juherr.dev/go/mobilityid@latest` resolved to `v1.1.0`, an empty
  module proxy.golang.org synthesized from the 2021 Scala root tag. `go.mod` now retracts
  `v0.1.0` and `[v1.0.0, v1.1.1]`; the retract-only tag `go/v1.1.1` carries these directives so
  that `@latest` resolves to the released version (`go/scripts/tests/retract.test.sh` proves it
  against a file-based proxy for the version being released, and refuses a retracted one). `go list -m -versions` hides the retracted versions.
- **TypeScript:** `CountryCode` accepted 30 CLDR region codes that ISO 3166-1 does not assign
  (`EU`, `UK`, `XK`, `SU`, `YU`, ...) because it validated through `Intl.DisplayNames`, whose
  answer also varied with the ICU data of the running Node. The list is now generated from the
  JDK's `Locale.getISOCountries()`, the reference source, like Go.
- **PHP:** `CountryCode` accepted `XK`, a user-assigned code `league/iso3166` ships beyond
  ISO 3166-1; it is now rejected like in the other ports.
- **PHP:** `ContractIdIso::ofParts`, `ContractIdEmi3::ofParts` and `ContractIdDin::ofParts`
  validate the instance value against their standard, as the other ports do, and throw
  `<instance> is not a valid instance value for <standard> format`, reason `instance` (#94).
  This is an observable change: EMI3 accepted an instance without the leading `C`
  (`000122045`) and DIN one of any length, which are now rejected; an ISO instance of the
  wrong length used to surface as a check-digit input error (`Code must have a length of 14`).
- **PHP:** `EvseId::ofParts` ranks the ISO and DIN failures like Scala and TypeScript (country,
  then operator, then power outlet; the later part wins, ISO on a tie), so
  `('+49', 'AB7', '840')` reports the DIN `operator-id` rather than the ISO country code. The
  message, which carries both failures, is unchanged (#94).
- **Go:** `CountryCode` accepted 36 CLDR region codes that ISO 3166-1 does not assign (`UK`,
  `EU`, `XK`, `AN`, `SU`, `DD`, `YU`, ...), diverging from Scala and Java. The
  list is now generated from the JDK's `Locale.getISOCountries()`, the reference source.
  Values that `go/v0.1.0` accepted are therefore rejected (observable change, weighed in #70).
- **Go:** `NewEvseIDISOFromParts` and `NewEvseIDFromParts` no longer drop a leading `E` from
  the power outlet id; as in Scala, Java and TypeScript, `("NL", "TNM", "E840*6487")` keeps
  `PowerOutletID() == "E840*6487"` and renders `NL*TNM*EE840*6487` (the first `E` is the ISO
  id type, added by the renderer).
- **Go:** `NewEvseID` keeps both parser causes when a value is neither ISO nor DIN
  (`invalid EVSE id: 'ZZ*TNM*E840*6487': ISO: invalid ISO 3166-1 alpha-2 country code: 'ZZ';
  DIN: does not match the DIN format`), so `errors.Is` on the component sentinel holds through
  the generic constructor and `EvseID.UnmarshalText`.
- **Go:** `CalculateDIN7064ModXY` returned a negative "digit" for payloads longer than the
  11-character DIN contract id (integer overflow of the power-of-two weights); the sum is now
  reduced modulo 11 at every step. Found by the new fuzz target.
- **Go:** component errors inside `NewEvseIDISO` and `NewEvseIDDIN` (unknown country, invalid
  operator) are now wrapped as EVSE id errors instead of being returned bare.
- **PHP:** `PartyId::of()` now has a real test for the rejection of a DIN operator id longer
  than three digits, replacing an `assertTrue(true)` placeholder.
- **TypeScript:** parsing (`EvseIdIso.parseStrict`, `EvseId.parse`,
  `MobilityIdParsers.parseEvseId` and their `tryParse` variants) and `EvseIdIso.fromParts` /
  `EvseId.fromParts` no longer drop a leading `E` from the power outlet id. In 0.0.1,
  `IE*EPO*EEP7057*1` (outlet `EP7057*1`) and `IE*EPO*EP7057*1` (outlet `P7057*1`) both compacted
  to `IEEPOEP70571`; the first now renders `IEEPOEEP70571`, so the two EVSEs stay distinct
  (#108). As in Scala and Java, `("NL", "TNM", "E840*6487")` keeps
  `powerOutletId === "E840*6487"` and renders `NL*TNM*EE840*6487`. The same vectors now pin
  this in every port.
- **PHP:** `EvseIdIso::ofParts` and `EvseId::ofParts` no longer drop a leading `E` from the power
  outlet id; as in Scala, Java, Go and TypeScript, `("NL", "TNM", "E840*6487")` keeps
  `powerOutletId === 'E840*6487'` and renders `NL*TNM*EE840*6487` (the first `E` is the ISO id
  type, added by the renderer). This is an observable change: an `E` followed by 31 characters is
  now rejected, and `E` alone is now accepted (#98).

### Changed

- **Breaking (all ports):** contract ids (ISO, EMI3 and DIN) are parsed under the `CONSISTENT`
  separator policy by default: the separators are all present or all absent, as OCHP and
  Hubject require for EMAIDs, so a mixed form such as `NL-TNMC00122045K` is now rejected with
  the `format` reason. DIN ids follow the same parsing policy (`NL*TNM-122045*0` is rejected),
  a choice of this library for a uniform API rather than a rule of DIN SPEC 91286. This covers every entry point that takes no policy,
  helpers and Scala interpolators included. Pass the `LENIENT` policy to accept mixed
  placement again. In Go, `SeparatorPolicyConsistent` is the zero value (#127).
- **Scala, Java, PHP:** an ISO contract id whose instance is EMI3-shaped (starts with `C`)
  converts to EMI3, keeping its check digit, as TypeScript and Go already did; any other ISO
  instance is refused with the unconvertible reason. Scala gains the `ISOToEMI3` converter
  (#111).
- **Go:** golangci-lint 2.15 in CI and `mise.toml`. 2.13 could not read the export data of
  Go 1.27.2 (`export data version 5 is greater than maximum supported version 4`), which failed
  the Go 1.27 lint leg.
- **PHP:** `phpunit.xml` validates against the PHPUnit XSD installed by Composer instead of
  `https://schema.phpunit.de/13.3/phpunit.xsd`. That URL stopped serving the schema, so
  Infection failed in CI. The installed XSD always matches the locked PHPUnit version.
- **Breaking (TypeScript):** `CountryCode` is a literal union of the 249 ISO 3166-1 alpha-2
  codes (exported as `ISO_3166_ALPHA2`) instead of a branded string: `const cc: CountryCode =
  "NL"` now type-checks, `"nl"` no longer does (`CountryCode.from("nl")` still normalizes it).
  The companion API is unchanged; the other identifiers stay branded.
- **TypeScript:** toolchain updated to Vite+ 0.3.3 (Oxlint 1.83, Oxfmt 0.68, Vite 8.3,
  Rolldown 1.2.9, tsdown 0.23; Vitest stays 4.1.11) and Bun 1.4.2 (`packageManager`;
  `engines.bun` unchanged). `@vitest/coverage-v8` stays on the Vitest version Vite+ bundles and
  is excluded from Renovate. TypeScript 6 remains the supported baseline; CI adds a TypeScript 7
  compatibility job (type-check, build, declarations, package verification).
- **Breaking (Scala):** the artifacts move to `dev.juherr.mobilityid:mobilityid` and
  `dev.juherr.mobilityid:mobilityid-interpolators` (the `com.thenewmotion` coordinates were
  never on Maven Central; the package stays `com.thenewmotion.mobilityid`). Scala 2.12 and
  3.3 are dropped: the library is built for Scala 2.13.18 and the 3.9.0 LTS, so the Scala 3
  artifact requires a 3.9+ compiler, and the bytecode baseline is JDK 17 (was 1.8).
- **Scala:** sbt 2.0.9 (`mise.toml` `sbt = "2.0"`), specs2 4.23.0, sbt-header 5.11.0; the
  version comes from the release workflow (`version.sbt` removed); `scala/README.md` records
  the tooling decisions and `scala/AGENTS.md` the sbt 2 commands.
- **Breaking (Go):** Go 1.26 is the minimum version (`go 1.26.0` in `go.mod`, CI on 1.26 and
  1.27); Go 1.25 is no longer supported. Error messages now start with the sentinel text
  (`invalid contract id: 'NL': too short`).
- **Breaking (Go):** every identifier implements `encoding.TextMarshaler`, so `encoding/json`
  (and any text codec) now writes it as its canonical string (`"NL-TNM-000122045-U"`) where it
  used to write an empty object (`{}`, the fields are unexported); a zero value fails to
  marshal instead of producing `{}`. `UnmarshalText` is added on every type whose format is
  unambiguous (`ContractID` is decoded through `NewContractID` with the expected standard).
- **Go:** the module has no third-party dependency any more (`golang.org/x/text` dropped).
- **Go:** `.golangci.yml` rewritten for the golangci-lint v2 schema with `gofumpt` and `goimports`
  as formatters and `errorlint`, `gocritic`, `copyloopvar`, `misspell` enabled;
  the license-header gate now really runs (the v1-layout settings were silently ignored). CI
  uses `golangci-lint-action` (2.13, tracked by Renovate), `go test -race -cover` and
  `govulncheck`.
- **Breaking (TypeScript):** `CountryCode`, `PhoneCountryCode`, `ProviderId`, `OperatorIdIso` and
  `OperatorIdDin` are plain strings instead of wrapper classes: `ProviderId.from("tnm")` returns
  the string `"TNM"` typed as `ProviderId`, so `===`, `JSON.stringify`, template literals and
  `Map` keys work on the value itself. `from`, `parse`, `tryParse` and `isValid` keep their
  signatures; the `.value` property and `instanceof` checks are gone. Replace `id.value` with `id`.
  `PhoneCountryCode`, `ProviderId`, `OperatorIdIso` and `OperatorIdDin` are branded (only the
  factory produces the type); `CountryCode` is a literal union (see the entry under Changed).
  There is no runtime check that a string carries the type: where a `ProviderId` is required,
  parse the input (`ProviderId.parse`/`tryParse`) and use the returned value; `isValid` only
  answers whether `from` would accept the input and does not narrow it. `ContractId.fromParts`
  takes plain strings, a typed value being one.
- **Breaking (PHP):** PHP 8.4 is the minimum version (`php: ^8.4`, CI on 8.4 and 8.5); PHP 8.3
  is no longer supported. Every value object is a `final readonly class` (`AbstractContractId`
  and `AbstractEvseId` are `abstract readonly`), so their public properties can no longer be
  assigned. Nothing had been published on Packagist before this change.
- **PHP:** source headers and `NOTICE` credit Julien Herr only; the `README.md` states the port
  is inspired by the Scala library, as for the TypeScript workspace.
- **PHP:** `composer check` now chains `composer validate --strict`, `composer normalize
  --dry-run`, `composer audit --abandoned=fail`, php-cs-fixer (`@PER-CS2.0` + `@PhpCsFixer`),
  PHPStan level 10 with `phpstan-strict-rules`, `phpstan-deprecation-rules` and
  `phpstan-phpunit` (the `Locale::getISOCountries()` ignore is gone), a Rector dry run
  (`rector.php`, PHP 8.4 level set) and Infection with a 95 % minimum MSI (currently 100 %).
  Dependencies updated: php-cs-fixer 3.95, PHPStan 2.2, PHPUnit 13.3, league/iso3166 4.5.
- **PHP:** `CountryCode` validates through `ISO3166::alpha2()` instead of caching the whole
  country table; the check-digit classes no longer keep lazily initialised static state.
- **TypeScript:** source headers, `NOTICE` and the header gate credit Julien Herr only; the
  `README.md` states the port is inspired by the Scala library. The package now ships the full
  Apache 2.0 text as `LICENSE` plus a `NOTICE` file, and the release package check fails when
  `LICENSE` is only the short header or `NOTICE` lacks the copyright line.
- **Repository:** root `LICENSE` is the full Apache 2.0 text; the workspace list and which
  copyright notice applies to each move to `NOTICE`.
- **TypeScript:** `parse` is now derived from `tryParse`: it returns `null` for a
  `ValidationError` only, so an unexpected exception inside a parser (a bug) propagates instead
  of being reported as an invalid input. `EvseId.parseStrict` and `EvseId.tryParse` report both
  reasons when a value is neither ISO nor DIN (`Invalid EVSE ID: … (ISO: …; DIN: …)`), where
  `parseStrict` used to say only `Invalid EVSE ID: …`.
- **TypeScript:** ESM-only package resolved through `exports` alone (the legacy `main`/`types`
  fields are gone; Node >= 22 was already required); the published shape is checked by
  `publint --strict` and Are The Types Wrong; stricter `tsconfig` (`verbatimModuleSyntax`,
  `isolatedDeclarations`, `erasableSyntaxOnly`, ES2023) with an explicit TypeScript 6
  devDependency; property-based tests (fast-check) and coverage thresholds; Vite+ 0.3.
- **CI:** OWASP Dependency-Check no longer runs on pull requests; it scans `main` weekly and on
  demand with a cached NVD database and fails on CVSS >= 7.0, aligned with the pull request
  dependency review gate.
- **CI:** the resolved Gradle dependency graph (transitive dependencies and build plugins
  included) is now submitted to GitHub for `main` and same-repository pull requests, so
  Dependency Review and Dependabot alerts finally cover the Java workspace; Dependency Review now
  fails on high/critical vulnerabilities in every scope, development dependencies included.
- **Breaking (Java):** tolerant `parse*` methods return `@Nullable T` instead of `Optional<T>`
  so Kotlin callers get `T?` and the shape matches the other ports; wrap with
  `Optional.ofNullable(...)` when an `Optional` is wanted. Nothing had been published before this
  change.
- **Java:** Gradle 9.7.1 with version catalog, configuration cache and build cache; `javac -Xlint:all
  -Werror` and `javadoc -Xdoclint:all -Werror`; reproducible jars; JSpecify exposed as an `api`
  dependency with a `@NullMarked` JPMS module `dev.juherr.mobilityid4j`.
- **Java:** publication goes through the nmcp Central Portal plugin, guarded by `verifyRelease`.
- **Release:** the `Release` workflow is dispatched manually with the version as input, validates
  the changelog and release notes, publishes idempotently, then creates the signed `vX.Y.Z` tag
  and the GitHub Release; secrets are `CENTRAL_USERNAME`, `CENTRAL_TOKEN`, `GPG_PRIVATE_KEY`,
  `GPG_PASSPHRASE`; npm is published through Trusted Publishing (OIDC) with no token.
- **TypeScript:** package metadata completed for publication (`repository`, `homepage`, `bugs`,
  `keywords`, `publishConfig`, `sideEffects`, bundled `LICENSE`); `scripts/verify-package.sh`
  packs, checks (content, publint) and consumes the tarball from a throw-away Node + TypeScript
  project, in CI and in the release preflight.
