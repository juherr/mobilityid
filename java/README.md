## mobilityid4j

Java 21 port of the mobility ID domain model and validation logic.

## Layout

- single-module Gradle project, JPMS module `dev.juherr.mobilityid4j` (`src/main/java/module-info.java`)
- sources in `src/main/java`, tests in `src/test/java` (white-box tests patched into the module by Gradle)
- dependency and plugin versions in `gradle/libs.versions.toml` (Gradle version catalog); the two
  settings plugins that bootstrap the build (foojay toolchain resolver, nmcp) keep their version
  inline in `settings.gradle.kts` because the catalog is not available there
- `consumer-smoke/`: a separate Gradle build that consumes the published artifact from an
  isolated repository, from Java on the module path and from Kotlin on the classpath
  (`scripts/verify-consumer.sh`); its Kotlin Gradle plugin version is inline in its own
  `build.gradle.kts`, outside the main catalog
- `scripts/verify.sh`: single verification entry point (gates, release guard wiring, consumer smoke)
- Gradle runs with the configuration cache and build cache enabled (`gradle.properties`)

## Build and test

Run from `java/`:

```bash
./gradlew build
./gradlew test
./gradlew test --tests "*ContractIdTest"
```

Release-oriented checks:

```bash
./gradlew check
./gradlew javadocJar sourcesJar
./gradlew publishToMavenLocal
```

## Formatting and static analysis

The project is configured with:

- Spotless + `palantir-java-format`
- Error Prone
- NullAway (strict, JSpecify mode)
- JSpecify as an `api` dependency (annotations are part of the public API and have runtime
  retention), `@NullMarked` module and packages, `requires static transitive org.jspecify`
- JaCoCo with coverage gates (90 % lines, 80 % branches) in `check`
- japicmp against the last release on Maven Central (`-PapiBaselineVersion=X.Y.Z` to pin; skipped
  with an explicit warning while nothing is published)
- `javac -Xlint:all -Werror`
- `javadoc -Xdoclint:all -Werror`
- reproducible jars (no timestamps, stable entry order)

Useful commands:

```bash
./gradlew spotlessApply
./gradlew spotlessCheck
```

## Tests

- JUnit Jupiter + AssertJ for example-based suites (`*Test`); `ParseInvalidInputTest` and
  `MobilityIdParsersInvalidInputTest` pin the strict/tolerant contract for every parser family
  (invalid input: strict throws, tolerant returns `null`).
- jqwik for property-based suites (`*PropertyTest`): check-digit invariants (alphabet, case
  insensitivity, single-substitution detection for ISO) and contract-id round trips/conversions
  over generated inputs. jqwik runs on the JUnit Platform, no extra wiring.

## API choices

- idiomatic Java API (not a 1:1 Scala mirror)
- three entry points per identifier: strict factories/parsers (`of`, `parseStrict`) throw
  `ValidationException` (an `IllegalArgumentException`) on invalid input; tolerant parsers
  (`parse`, `MobilityIdParsers.parseX`) return `@Nullable T` (JSpecify) and never throw, never
  `Optional`; `tryParse` (`MobilityIdParsers.tryParseX`) returns a `ParseResult<T>` with the
  failure reason
- `ContractId.parseStrict`, `parse` and `tryParse` have overloads taking a `SeparatorPolicy`
  (`LENIENT`, the default of the two-argument forms, `CONSISTENT`, `COMPACT`); see the root
  `README.md`, EMAID notes. `MobilityIdParsers` stays lenient.
- immutable domain types
- local `var` is preferred when the inferred type is obvious at a glance; otherwise explicit types are kept for readability

### Failure reasons: `tryParse`

`tryParse` exists on `CountryCode`, `PhoneCountryCode`, `ProviderId`, `OperatorIdIso`,
`OperatorIdDin`, `PartyId`, `EvseIdIso`, `EvseIdDin`, `EvseId` and
`ContractId.tryParse(standard, raw)`, and as `MobilityIdParsers.tryParseX` for the twelve
helpers. It returns a sealed `ParseResult<T>`: `Success<T>(T value)` or
`Failure<T>(String error, ParseFailureReason reason)`, where `error` and `reason` are exactly
what the strict parser throws. `valueOrNull()` collapses it to the tolerant contract.

```java
switch (ContractId.tryParse(ContractIdStandard.ISO, "NL-TNM-000122045-X")) {
  case ParseResult.Success<ContractId> ok -> System.out.println(ok.value().toCompactString());
  case ParseResult.Failure<ContractId> ko -> {
    ko.error();         // "Given check digit 'X' is not equal to computed 'U'"
    ko.reason().code(); // "check-digit"
  }
}
```

- `ParseFailureReason` is a closed enum; `code()` is the stable string shared with every port
  (`format`, `country-code`, `phone-country-code`, `provider-id`, `operator-id`, `id-type`,
  `power-outlet-id`, `instance`, `check-digit`, `unconvertible`). The meaning of each code and
  the rules that pick it (a component code only when the failing part can be told apart, the
  starred EVSE form, ISO for a leading letter and DIN for a leading `+` or digit in `EvseId`)
  are documented once, in the TypeScript reference: [`ts/README.md`](../ts/README.md#api-design).
- `ValidationException.reason()` carries the same code for strict callers;
  `ContractId.convertTo` throws `ContractIdConversionException` (an `IllegalStateException`)
  with reason `unconvertible`.
- `parseStrict` on `EvseIdIso`, `EvseIdDin`, `EvseId` and `PartyId` uses the TypeScript
  messages (`Invalid ISO EVSE ID: …`, `Invalid EVSE ID: … (ISO: …; DIN: …)`,
  `Invalid party ID: …`). Messages that existed before keep their text.
- A `null` input gives `Failure` with reason `format` and the message
  `Input must not be null`, the counterpart of the `null` returned by `parse(null)`.
- Only `ValidationException` becomes a `Failure`; any other exception is a bug and propagates.

## Usage examples

Parse contract ID (tolerant API):

```java
var contract = ContractId.parse(ContractIdStandard.ISO, "NL-TNM-000722345-X");
if (contract != null) {
  System.out.println(contract.toCompactString());
}
```

Create contract ID (strict API):

```java
var contract = ContractId.of(ContractIdStandard.ISO, "NL", "TNM", "000722345");
System.out.println(contract); // NL-TNM-000722345-X
```

Convert contract standard:

```java
var din = ContractId.parseStrict(ContractIdStandard.DIN, "NL-TNM-012204-5");
var emi3 = din.convertTo(ContractIdStandard.EMI3);
var iso = din.convertTo(ContractIdStandard.ISO);
```

An ISO contract id converts to EMI3 only when its instance is EMI3-shaped (starts with `C`);
the check digit is kept, since both standards compute it the same way. Any other ISO instance
throws `ContractIdConversionException` with reason `unconvertible`.

Parse EVSE ID and branch by format:

```java
var evse = EvseId.parse("NL*TNM*E840*6487");
if (evse instanceof EvseIdIso isoEvse) {
  System.out.println(isoEvse.toCompactString());
}
```

## Using from Kotlin

The library is annotated for Kotlin interop out of the box:

- Nullability is declared with JSpecify (`@NullMarked` module and packages, `@Nullable` on the
  tolerant parser parameters), so Kotlin sees platform-free types: `String` parameters are
  non-null, `parse(raw: String?)` accepts null. If your Kotlin version does not treat JSpecify as
  strict by default, add `-Xjspecify-annotations=strict` to `freeCompilerArgs`.
- Tolerant parsers return `@Nullable T`, seen as `T?` from Kotlin:
  `ContractId.parse(ContractIdStandard.ISO, raw)?.toCompactString() ?: "invalid"`.
- `EvseId` and `OperatorId` are Java sealed interfaces: `when (evse) { is EvseIdIso -> ...; is EvseIdDin -> ... }`
  is exhaustive without an `else` branch.
- Domain types are Java records: components are accessed as functions (`countryCode.value()`),
  not as properties.
- No checked exceptions: strict factories throw `IllegalArgumentException`, tolerant parsers
  return `null`.
- `consumer-smoke/src/main/kotlin` is compiled with `-Xjspecify-annotations=strict` and
  `-Werror` in CI and only uses tolerant results through `?.` / `null` branches on the call
  expression itself, so a return type that flips to non-null fails the build ("unnecessary safe
  call"), and a strict factory that flips to nullable fails the non-null assignment.

## Publishing (Maven Central Portal)

Publication goes through the [nmcp](https://gradleup.com/nmcp/) settings plugin
(`settings.gradle.kts`), which uploads a signed bundle to the Central Portal publisher API and
publishes it automatically once validated.

Configured publication coordinates:

- `groupId`: `dev.juherr.mobilityid`
- `artifactId`: `mobilityid4j`

Inputs are read from Gradle properties or environment variables:

- `mavenCentralUsername` / `MAVEN_CENTRAL_USERNAME` and `mavenCentralPassword` /
  `MAVEN_CENTRAL_PASSWORD`: a Central Portal user token (CI maps them from the `CENTRAL_USERNAME`
  and `CENTRAL_TOKEN` secrets)
- `signingKey` / `SIGNING_KEY` and `signingPassword` / `SIGNING_PASSWORD`: armored in-memory PGP
  key and passphrase (CI maps them from `GPG_PRIVATE_KEY` and `GPG_PASSPHRASE`)
- `releaseVersion`: the version to publish (`0.1.0-SNAPSHOT` when absent)

Commands:

```bash
./gradlew -PreleaseVersion=X.Y.Z check javadocJar sourcesJar publishToMavenLocal   # dry run
./gradlew -PreleaseVersion=X.Y.Z publishAggregationToCentralPortal                  # upload + publish
```

`verifyRelease` runs before any upload and refuses a `-SNAPSHOT` version or missing signing inputs.

Release procedure (dispatched `Release` workflow, environment `maven-central`): `CONTRIBUTING.md`.
`scripts/verify-release-wiring.sh` checks the guard without publishing: SNAPSHOT rejected,
signing inputs required, `verifyRelease` scheduled before the nmcp upload task.

## Security scanning

- GitHub cannot parse Gradle builds: `.github/workflows/dependency-submission.yml` generates the
  resolved graph with `gradle/actions/dependency-submission` (every configuration, build plugins
  included) and submits it for each commit of `main`; for a pull request it uploads the graph of
  the head commit and `.github/workflows/trusted-dependency-review.yml` submits it.
  `scripts/verify-dependency-graph.sh` then asserts the snapshot carries known transitive
  dependencies (`opentest4j` via JUnit, Guava via Error Prone), so a graph reduced to declared
  coordinates fails the job.
- Pull requests are reviewed (high+, every scope) by the `Trusted dependency review` commit
  status, computed from `main` by `.github/workflows/trusted-dependency-review.yml` (see
  `CONTRIBUTING.md`, "Dependency review gate").
- OWASP Dependency-Check runs weekly on `main` and on `workflow_dispatch` in
  `.github/workflows/security.yml`, failing on CVSS >= 7.0 (same bar as the PR gate). The NVD
  database is cached between runs under `~/.gradle/dependency-check-data`. Locally:
  `NVD_API_KEY=... ./gradlew --no-configuration-cache dependencyCheckAnalyze`.
- Dependabot alerts, fed by the submitted graph, cover `main` continuously between two weekly scans.
