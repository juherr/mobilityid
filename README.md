## mobilityid monorepo

[![CI Java](https://github.com/juherr/mobilityid/actions/workflows/ci-java.yml/badge.svg)](https://github.com/juherr/mobilityid/actions/workflows/ci-java.yml)
[![CI Scala](https://github.com/juherr/mobilityid/actions/workflows/ci-scala.yml/badge.svg)](https://github.com/juherr/mobilityid/actions/workflows/ci-scala.yml)
[![CI Go](https://github.com/juherr/mobilityid/actions/workflows/ci-go.yml/badge.svg)](https://github.com/juherr/mobilityid/actions/workflows/ci-go.yml)
[![CI PHP](https://github.com/juherr/mobilityid/actions/workflows/ci-php.yml/badge.svg)](https://github.com/juherr/mobilityid/actions/workflows/ci-php.yml)
[![CI TypeScript](https://github.com/juherr/mobilityid/actions/workflows/ci-ts.yml/badge.svg)](https://github.com/juherr/mobilityid/actions/workflows/ci-ts.yml)
[![codecov](https://codecov.io/gh/juherr/mobilityid/graph/badge.svg)](https://codecov.io/gh/juherr/mobilityid)

This repository contains multiple implementations of the same mobility ID domain:

- `scala/`: original Scala implementation (`dev.juherr.mobilityid:mobilityid`, sbt 2, Scala 2.13 + 3.9 LTS, specs2)
- `java/`: Java 21 port (`mobilityid4j`, Gradle)
- `go/`: Go port (`mobilityid.juherr.dev/go`)
- `php/`: PHP port (`juherr/mobility-id`, PHP 8.4+)
- `ts/`: TypeScript port (`@juherr/mobilityid`, Bun + Vite+)

## Quick start

### Scala workspace

```bash
cd scala
sbt --server --batch "+test"
```

Run a single Scala suite:

```bash
cd scala
sbt --server --batch "core/testOnly com.thenewmotion.mobilityid.ContractIdSpec"
```

### Java workspace

```bash
cd java
./gradlew test
```

Run a single Java suite:

```bash
cd java
./gradlew test --tests "*ContractIdTest"
```

### TypeScript workspace

```bash
cd ts
vp install
vp check
```

Run a single TypeScript test pattern:

```bash
cd ts
vp test ContractId
```

## Documentation

- Scala docs and original usage examples: `scala/README.md`
- Java-specific docs and design choices: `java/README.md`
- Go-specific docs and design choices: `go/README.md`
- PHP-specific docs and design choices: `php/README.md`
- TypeScript-specific docs and design choices: `ts/README.md`

## EVSE id case and protocol notes

Every port parses ISO EVSE ids case-insensitively, the `E` id type included, and renders them in
uppercase: `fr*55c*e84400*svg*1` is `FR*55C*E84400*SVG*1`. Only ASCII letters are folded. DIN ids
are digits only and are unaffected. Protocols disagree on case and length, and the parsers
follow the most tolerant of them:

- [OCPI 2.3.0](https://github.com/ocpi/ocpi/blob/2.3.0/release/core/mod_locations.asciidoc)
  types `EVSE.evse_id` as `CiString(48)`, a case-insensitive string. The
  [CDRs module](https://github.com/ocpi/ocpi/blob/2.3.0/release/core/mod_cdrs.asciidoc) does the
  same.
- [OCHP](https://github.com/e-clearing-net/OCHP/blob/master/OCHP.md) writes the id type as the
  ABNF literal `"E"`. Quoted ABNF strings are case-insensitive
  ([RFC 5234 §2.3](https://www.rfc-editor.org/rfc/rfc5234#section-2.3)). OCHP allows 31
  characters after it, as these parsers do.
- [OICP 2.3](https://github.com/hubject/oicp/blob/master/OICP-2.3/OICP%202.3%20EMP/03_EMP_Data_Types.asciidoc)
  `EvseIDType` is an uppercase-only pattern with an outlet suffix of up to 30 characters.
  An id these parsers accept can therefore still be refused by OICP. Render it with
  `toString()` to get the uppercase form, and check the length where OICP applies.

The libraries do not ship protocol-specific validators.

## EMAID (contract id) format notes

An EMAID (ISO and EMI3 contract id) is a country code (2 letters), a provider id (3 alphanumeric
characters), an instance (9 alphanumeric characters, starting with `C` for EMI3) and an optional
check digit, with an optional `-` between the parts. The normative text, ISO/IEC 15118-2 Annex H,
is not freely available; the rules below are quoted from the protocols that reproduce it.
[OCHP](https://github.com/e-clearing-net/OCHP/blob/master/OCHP.md#contractid-or-evco-id) states
that its ContractId "must follow the specification for EMAID in ISO/IEC 15118-2 - Annex H".

- **Check digit.** OCHP: "The check digit is optional but highly recommended." Every port accepts
  an id without it and computes it; when one is supplied it must match the computed digit, or the
  id is rejected (`NL-TNM-C00122045-X` fails, the expected digit is `K`).
  [OICP 2.3](https://github.com/hubject/oicp/blob/master/OICP-2.3/OICP%202.3%20EMP/03_EMP_Data_Types.asciidoc)
  `EvcoIDType` is stricter: its ISO pattern ends with a mandatory check digit and requires the `C`
  prefix. Before sending an id in that field, check that its instance starts with `C` (an EMI3
  id, or an ISO id that converts to EMI3) and render it with its check digit (`toString` or
  `toCompactString`); rendering alone does not add a missing `C`.
- **Length.** OCHP: "Each Contract-ID has a fixed length of at least fourteen and at most fifteen
  characters excluding the optional hyphens or seventeen respectively eighteen characters
  including the optional separators." The parsers accept the 14-character compact form (no check
  digit) and the 15-character one (with it).
- **Case.** OCHP: "The Contract-ID must be interpreted case insensitive." OICP's `EvcoID` field
  notes that "Hubject will automatically convert all characters from lower case to upper case".
  Every port parses case-insensitively and renders in uppercase: `nltnmc00122045k` is
  `NL-TNM-C00122045-K`.
- **Separators.** OCHP: "If the hyphenated representation is chosen, the separators must be set at
  all three places." OICP's `EvcoIDType` pattern makes each hyphen optional on its own
  (`[A-Za-z]{2}\-?[A-Za-z0-9]{3}\-?C[A-Za-z0-9]{8}\-?…`) and says "The optional separating
  character must be “-“." Hubject's
  [Plug and Charge EMAID article](https://support.hubject.com/hc/en-us/articles/8946415679645-2-4-E-Mobility-Authentication-Identifier-EMAID)
  is stricter than OICP: its pattern `/[a-z]{2}(-?)[\da-z]{3}\1[\da-z]{9}(\1[\da-z])?/i` reuses
  the first separator for the others, so the hyphens are all present or all absent, and "the
  Hubject ecosystem will always remove Hyphens from the EMAID". By default the parsers of every
  port follow OCHP and Hubject (the `CONSISTENT` policy below): the hyphens are all present or
  all absent, so a mixed form such as `NL-TNMC00122045K` is rejected. Any other separator (`*`, a
  space, a doubled hyphen) is rejected under every policy. The `LENIENT` policy accepts mixed
  placement, each of the three hyphens being optional on its own; render such an id in one
  consistent form (`toString` or `toCompactString`) before sending it.
- **Hyphenated form without check digit.** The sources disagree. OCHP's ABNF
  (`<Instance> <S> <Check Digit>`, where the separator and the check digit are each optional) and
  its prose ("seventeen respectively eighteen characters including the optional separators")
  allow a trailing hyphen after the instance when there is no check digit
  (`NL-TNM-C00122045-`, 17 characters). OCHP's own normalization regex, its list of valid
  examples (`DE-8AC-C12E456L89`, 16 characters) and Hubject's pattern tie the third hyphen to the
  check digit instead: without one, the hyphenated form has two hyphens (`NL-TNM-C00122045`). The
  parsers follow the examples and Hubject, and reject a trailing hyphen under every policy.

| Input | Parsed (ISO and EMI3) | Note |
|---|---|---|
| `NL-TNM-C00122045-K` | `NL-TNM-C00122045-K` | canonical hyphenated form (18 characters) |
| `NLTNMC00122045K` | `NL-TNM-C00122045-K` | canonical compact form (15 characters) |
| `NLTNMC00122045` | `NL-TNM-C00122045-K` | compact without check digit (14 characters), digit computed |
| `nl-tnm-c00122045-k` | `NL-TNM-C00122045-K` | tolerated: lowercase |
| `NL-TNMC00122045K` | rejected (`NL-TNM-C00122045-K` under `LENIENT`) | mixed separators |
| `NLTNM-C00122045-K` | rejected (`NL-TNM-C00122045-K` under `LENIENT`) | mixed separators |
| `NL-TNM-C00122045` | `NL-TNM-C00122045-K` | canonical hyphenated form without check digit (16 characters), digit computed |
| `NL-TNM-C00122045-X` | rejected | wrong check digit |
| `NL*TNM*C00122045*K` | rejected | `*` is a DIN separator only |

To send an id in a protocol that wants a given form, render it rather than forwarding the input:

| Form | Scala, Java, TypeScript | Go | PHP |
|---|---|---|---|
| hyphenated, with check digit | `toString` | `String()` | `toString()`, `__toString()` |
| compact, with check digit (15) | `toCompactString` | `ToCompactString()` | `toCompactString()` |
| compact, without check digit (14) | `toCompactStringWithoutCheckDigit` | `ToCompactStringWithoutCheckDigit()` | `toCompactStringWithoutCheckDigit()` |

Every parser applies a separator policy, `CONSISTENT` by default. The policy is checked before
the components and the check digit, and an input it rejects fails with the `format` reason; an
input that passes it can still fail later (`NL-TNM-C00122045-X` fails with `check-digit`):

| Policy | Accepts | Rejects |
|---|---|---|
| `CONSISTENT` (default) | no separator, or the same one at every position (`NL-TNM-C00122045-K`, `NLTNMC00122045K`, `NL-TNM-C00122045`) | `NL-TNMC00122045K`, `NLTNM-C00122045-K`, `NL-TNM-C00122045K` |
| `LENIENT` | each separator optional on its own, the behaviour of earlier releases (`NL-TNMC00122045K`) | only what the format itself refuses |
| `COMPACT` | no separator (`NLTNMC00122045K`, `NLTNMC00122045`) | any hyphen |

The policy applies to DIN contract ids too, whose separator is `*` or `-`: `CONSISTENT` wants
one of them at every position (`NL*TNM*122045*0`, `NL-TNM-122045-0`) or none, and refuses
`NL*TNM-122045*0`. For DIN this is a parsing policy of this library, chosen so that every
standard behaves the same, not a requirement of DIN SPEC 91286: no source found states one. Pass `LENIENT` to accept mixed DIN separators. EVSE ids have no policy: no protocol requires their `*` separators to be
consistent, and the power outlet id may itself contain `*`.

| Port | Parse under another policy (here `LENIENT`) |
|---|---|
| Scala | `ContractId[EMI3]("NL-TNMC00122045K", SeparatorPolicy.Lenient)`, and the same overloads of `tryParse` and `opt` |
| Java | `ContractId.parseStrict(ContractIdStandard.EMI3, raw, SeparatorPolicy.LENIENT)`, and the same overloads of `parse` and `tryParse` |
| Go | `mobilityid.NewContractIDWithSeparatorPolicy(raw, mobilityid.ContractIDStandardEMI3, mobilityid.SeparatorPolicyLenient)` |
| PHP | `ContractIdEmi3::of($raw, SeparatorPolicy::Lenient)`, and the same argument on `opt()` |
| TypeScript | `ContractId.parseStrict(ContractIdStandards.EMI3, raw, SeparatorPolicies.LENIENT)`, and the same argument on `parse` and `tryParse` |

References:

- [OCHP — ContractId (or EVCO-ID)](https://github.com/e-clearing-net/OCHP/blob/master/OCHP.md#contractid-or-evco-id)
- [OICP 2.3 — `EvcoIDType`](https://github.com/hubject/oicp/blob/master/OICP-2.3/OICP%202.3%20EMP/03_EMP_Data_Types.asciidoc)
- [Hubject — E-Mobility Authentication Identifier (EMAID)](https://support.hubject.com/hc/en-us/articles/8946415679645-2-4-E-Mobility-Authentication-Identifier-EMAID)
- [OCHP historical EV-ID validator](https://www.ochp.eu/id-validator/) (GPL-licensed; linked for
  reference only, no code or algorithm is taken from it)
- ISO/IEC 15118-2:2014, Annex H "Specification of Identifiers" (normative, not freely available)

## Dependency updates

- Renovate manages GitHub Actions, Gradle, npm, sbt/Scala, and `mise.toml` tool versions (`.github/renovate.json`).
- `mise.toml` uses simplified version formats: major.minor for sbt/gradle (e.g., `2.0`, `9.7`), major only for Java/Node (e.g., `21`, `24`). See `AGENTS.md` for configuration details.
- CI validates Gradle Wrapper integrity on every run (`gradle/actions/wrapper-validation`).
- Gradle distribution integrity is pinned with `distributionSha256Sum` in `java/gradle/wrapper/gradle-wrapper.properties`.
- `.github/workflows/dependency-submission.yml` submits the resolved Gradle dependency graph (transitive dependencies and build plugins included) to GitHub on `main`; GitHub parses the npm, Composer, Go and Actions manifests itself.
- Pull requests get a dependency review gate (`actions/dependency-review-action`, high+ in any scope): the `Trusted dependency review` commit status, computed from `main` by `.github/workflows/trusted-dependency-review.yml` (see `CONTRIBUTING.md`); Dependabot alerts cover `main` continuously.
- OWASP Dependency-Check scans the full Java dependency set weekly on `main` (and on demand) in `.github/workflows/security.yml`; it is not a pull request gate.

## Java release checks

Run from `java/`:

```bash
./gradlew check
./gradlew javadocJar sourcesJar
./gradlew publishToMavenLocal
```

`mobilityid4j` is published to the Maven Central Portal through the nmcp Gradle plugin; details in `java/README.md`.

## Releases

- Every implementation is released together by the manually dispatched `Release` workflow (`.github/workflows/release.yml`): it validates `CHANGELOG.md` and `.github/release-notes/X.Y.Z.md`, runs a preflight per workspace, publishes the Scala and Java artifacts to Maven Central, `@juherr/mobilityid` to npm and the `php/` split to the `juherr/mobility-id-php` mirror that Packagist follows, then creates the signed `vX.Y.Z` and `go/vX.Y.Z` tags (the Go module version) on the same commit and the GitHub Release.
- Procedure and required secrets: `CONTRIBUTING.md`.

## License

- Repository-level license: `LICENSE`
- Original Scala license file preserved at: `scala/LICENSE`

## Acknowledgements

Many thanks to the original Mobility ID Utils authors and contributors at The New Motion (now Shell Recharge Solutions EU) for creating and open-sourcing the Scala implementation that this repository builds upon.
