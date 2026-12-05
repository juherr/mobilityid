/*
 * Copyright (c) 2026 Julien Herr, and respective contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import { describe, expect, it } from "vite-plus/test";

import {
  checkDigitDin,
  checkDigitIso,
  ContractId,
  ContractIdStandards,
  CountryCode,
  EvseId,
  EvseIdDin,
  EvseIdIso,
  MobilityIdParsers,
  OperatorIdDin,
  OperatorIdIso,
  PartyId,
  PhoneCountryCode,
  ProviderId,
  SeparatorPolicies,
  ValidationError,
  type ParseFailureReason,
  type ParseResult,
} from "../src/index.js";
import { attempt } from "../src/parse-result.js";

// A failed result must not carry a value, a successful one must not carry an error: the union is
// what lets callers narrow on `ok` without a cast.
function expectFailure<T>(result: ParseResult<T>): string {
  expect(result.ok).toBe(false);
  if (result.ok) {
    throw new Error("expected a failure");
  }
  expect(result).not.toHaveProperty("value");
  return result.error;
}

function expectReason<T>(result: ParseResult<T>): ParseFailureReason {
  expectFailure(result);
  if (result.ok) {
    throw new Error("expected a failure");
  }
  return result.reason;
}

function thrownBy(strict: () => unknown): ValidationError {
  try {
    strict();
  } catch (error) {
    if (error instanceof ValidationError) {
      return error;
    }
    throw error;
  }
  throw new Error("expected a ValidationError");
}

function expectSuccess<T>(result: ParseResult<T>): T {
  if (!result.ok) {
    throw new Error(`expected a success, got: ${result.error}`);
  }
  expect(result).not.toHaveProperty("error");
  return result.value;
}

describe("tryParse", () => {
  it("returns the value the strict parser would return", () => {
    expect(expectSuccess(CountryCode.tryParse("nl"))).toBe("NL");
    expect(expectSuccess(PhoneCountryCode.tryParse("+49"))).toBe("+49");
    expect(expectSuccess(ProviderId.tryParse("tnm"))).toBe("TNM");
    expect(expectSuccess(OperatorIdIso.tryParse("ab7"))).toBe("AB7");
    expect(expectSuccess(OperatorIdDin.tryParse("810"))).toBe("810");
    expect(expectSuccess(PartyId.tryParse("NL*TNM")).toString()).toBe("NL-TNM");
    expect(
      expectSuccess(ContractId.tryParse(ContractIdStandards.ISO, "NLTNM000122045")).toString(),
    ).toBe("NL-TNM-000122045-U");
    expect(expectSuccess(EvseIdIso.tryParse("DE*AB7*E840*6487")).toString()).toBe(
      "DE*AB7*E840*6487",
    );
    expect(expectSuccess(EvseIdDin.tryParse("+49*810*000*438")).toString()).toBe("+49*810*000*438");
    expect(expectSuccess(EvseId.tryParse("+49*810*000*438"))).toBeInstanceOf(EvseIdDin);
    expect(expectSuccess(EvseId.tryParse("DE*AB7*E840*6487"))).toBeInstanceOf(EvseIdIso);
  });

  it("reports the same reason the strict parser throws", () => {
    const cases: ReadonlyArray<readonly [() => ParseResult<unknown>, () => unknown]> = [
      [() => CountryCode.tryParse("ZZ"), () => CountryCode.from("ZZ")],
      [() => PhoneCountryCode.tryParse("+4A"), () => PhoneCountryCode.from("+4A")],
      [() => ProviderId.tryParse("T|M"), () => ProviderId.from("T|M")],
      [() => OperatorIdIso.tryParse("ABCD"), () => OperatorIdIso.from("ABCD")],
      [() => OperatorIdDin.tryParse("12A"), () => OperatorIdDin.from("12A")],
      [() => PartyId.tryParse("XY-TNM"), () => PartyId.parseStrict("XY-TNM")],
      [
        () => ContractId.tryParse(ContractIdStandards.ISO, "NL-TNM-000122045-X"),
        () => ContractId.parseStrict(ContractIdStandards.ISO, "NL-TNM-000122045-X"),
      ],
      [() => EvseIdIso.tryParse("NL*TNM*840*6487"), () => EvseIdIso.parseStrict("NL*TNM*840*6487")],
      [() => EvseIdDin.tryParse("+49*AB7*840"), () => EvseIdDin.parseStrict("+49*AB7*840")],
      [() => EvseId.tryParse("NL*TNM*840*6487"), () => EvseId.parseStrict("NL*TNM*840*6487")],
    ];

    for (const [tryParse, strict] of cases) {
      const thrown = thrownBy(strict);
      expect(expectFailure(tryParse())).toBe(thrown.message);
      expect(expectReason(tryParse())).toBe(thrown.reason);
    }
  });

  it("gives a stable reason code, a component one only when it can be told apart", () => {
    const cases: ReadonlyArray<readonly [ParseResult<unknown>, ParseFailureReason]> = [
      [CountryCode.tryParse("ZZ"), "country-code"],
      [CountryCode.tryParse("N"), "country-code"],
      [PhoneCountryCode.tryParse("+4A"), "phone-country-code"],
      [ProviderId.tryParse("T|M"), "provider-id"],
      [OperatorIdIso.tryParse("ABCD"), "operator-id"],
      [OperatorIdDin.tryParse("12A"), "operator-id"],
      [PartyId.tryParse("XY-TNM"), "country-code"],
      [PartyId.tryParse("NL"), "format"],
      [ContractId.tryParse(ContractIdStandards.ISO, "NL-TNM-000122045-X"), "check-digit"],
      [ContractId.tryParse(ContractIdStandards.ISO, "ZZ-TNM-000122045"), "country-code"],
      [ContractId.tryParse(ContractIdStandards.DIN, "NL-TNM-00012"), "format"],
      [
        ContractId.tryParse(
          ContractIdStandards.EMI3,
          "NL-TNMC00122045K",
          SeparatorPolicies.CONSISTENT,
        ),
        "format",
      ],
      [
        ContractId.tryParse(
          ContractIdStandards.EMI3,
          "NL-TNM-C00122045-X",
          SeparatorPolicies.CONSISTENT,
        ),
        "check-digit",
      ],
      // Starred ISO form: every segment is known, so the failing one is named.
      [EvseIdIso.tryParse("FR*DEMO*E1"), "operator-id"],
      [EvseIdIso.tryParse("NL*TNM*840*6487"), "id-type"],
      [EvseIdIso.tryParse("ZZ*TNM*E840"), "country-code"],
      [EvseIdIso.tryParse("F1*TNM*E840"), "country-code"],
      // Segments are checked left to right: an unknown country wins over a missing `E`.
      [EvseIdIso.tryParse("ZZ*TNM*840"), "country-code"],
      [EvseIdIso.tryParse("NL*TNM*E"), "power-outlet-id"],
      [EvseIdIso.tryParse(`NL*TNM*E${"7".repeat(32)}`), "power-outlet-id"],
      [EvseIdIso.tryParse("NL*TNM*E84é"), "power-outlet-id"],
      // Compact or partly starred ISO forms cannot be split reliably.
      [EvseIdIso.tryParse("NLDEMOE1"), "format"],
      [EvseIdIso.tryParse("NL*TNM"), "format"],
      [EvseIdIso.tryParse("NLTNM*E84é"), "format"],
      // A compact id whose power outlet id holds separators has more than two starred segments.
      [EvseIdIso.tryParse("DEAB7E840*6487*1é"), "format"],
      [EvseId.tryParse("DEAB7E840*6487*1é"), "format"],
      [EvseIdIso.tryParse(`NL*TNME${"7".repeat(32)}*1`), "format"],
      [EvseIdIso.tryParse(""), "format"],
      [EvseIdDin.tryParse("+4A*810*000"), "phone-country-code"],
      [EvseIdDin.tryParse("+49*AB7*840"), "operator-id"],
      [EvseIdDin.tryParse("+49*810*00A"), "power-outlet-id"],
      [EvseIdDin.tryParse("+49810000"), "format"],
      // A digit run too long for its segment may be a missing separator: not attributable.
      [EvseIdDin.tryParse("+49810*000*00A"), "format"],
      [EvseIdDin.tryParse("+49*8100001*438"), "format"],
      [EvseId.tryParse("+49810*000*00A"), "format"],
      // EvseId takes the reason of the format the input looks like.
      [EvseId.tryParse("FR*DEMO*E1"), "operator-id"],
      [EvseId.tryParse("NL*TNM*840*6487"), "id-type"],
      [EvseId.tryParse("+49*AB7*840"), "operator-id"],
      [EvseId.tryParse("49*810*00A"), "power-outlet-id"],
      [EvseId.tryParse("*NL*TNM*E840"), "format"],
    ];

    for (const [result, reason] of cases) {
      expect(expectReason(result)).toBe(reason);
    }
  });

  // The vectors of `trailing-newline.test.ts`: a valid identifier followed by "\n" (#131).
  it("names the part a trailing newline ends", () => {
    const { DIN, EMI3, ISO } = ContractIdStandards;
    const { LENIENT } = SeparatorPolicies;
    const cases: ReadonlyArray<readonly [ParseResult<unknown>, ParseFailureReason]> = [
      [CountryCode.tryParse("NL\n"), "country-code"],
      [PhoneCountryCode.tryParse("+49\n"), "phone-country-code"],
      [ProviderId.tryParse("TNM\n"), "provider-id"],
      [OperatorIdIso.tryParse("TNM\n"), "operator-id"],
      [OperatorIdDin.tryParse("810\n"), "operator-id"],
      [PartyId.tryParse("NL-TNM\n"), "format"],
      // A contract id is rejected by its format before its separators are checked.
      [ContractId.tryParse(ISO, "NL-TNM-000122045-U\n"), "format"],
      [ContractId.tryParse(ISO, "NL-TNM-000122045-U\n", LENIENT), "format"],
      [ContractId.tryParse(EMI3, "NL-TNM-C00122045-K\n"), "format"],
      [ContractId.tryParse(EMI3, "NL-TNM-C00122045-K\n", LENIENT), "format"],
      [ContractId.tryParse(DIN, "NL-TNM-012204-5\n"), "format"],
      [ContractId.tryParse(DIN, "NL-TNM-012204-5\n", LENIENT), "format"],
      [EvseIdIso.tryParse("NL*TNM*E840\n"), "power-outlet-id"],
      [EvseIdDin.tryParse("+49*810*000\n"), "power-outlet-id"],
      [EvseId.tryParse("NL*TNM*E840\n"), "power-outlet-id"],
      [EvseId.tryParse("+49*810*000\n"), "power-outlet-id"],
      // A newline ending an overlong digit run is not a digit run: the segment is named.
      [EvseIdDin.tryParse("+4981\n*810*000"), "phone-country-code"],
      [EvseIdDin.tryParse("+49*8100001\n*000"), "operator-id"],
    ];

    for (const [result, reason] of cases) {
      expect(expectReason(result)).toBe(reason);
    }
    expect(thrownBy(() => ContractId.fromParts(ISO, "NL", "TNM", "000122045\n")).reason).toBe(
      "instance",
    );
    expect(thrownBy(() => ContractId.fromParts(ISO, "NL", "TNM", "000122045", "U\n")).reason).toBe(
      "check-digit",
    );
    expect(thrownBy(() => EvseId.fromParts("NL", "TNM", "840\n")).reason).toBe("power-outlet-id");
    expect(thrownBy(() => EvseId.fromParts("+49", "810", "000\n")).reason).toBe("power-outlet-id");
    expect(thrownBy(() => checkDigitIso("NLTNM00012204\n")).reason).toBe("format");
    expect(thrownBy(() => checkDigitDin("NLTNM01220\n")).reason).toBe("format");
  });

  it("gives the reason of the failed part to the strict factories", () => {
    expect(
      thrownBy(() => ContractId.fromParts(ContractIdStandards.ISO, "NL", "T|M", "000122045"))
        .reason,
    ).toBe("provider-id");
    expect(
      thrownBy(() => ContractId.fromParts(ContractIdStandards.ISO, "NL", "TNM", "0001")).reason,
    ).toBe("instance");
    expect(
      thrownBy(() =>
        ContractId.fromParts(ContractIdStandards.EMI3, "NL", "TNM", "C10122045").convertTo(
          ContractIdStandards.DIN,
        ),
      ).reason,
    ).toBe("unconvertible");
    // A valid ISO id whose instance is not an EMI3 one: the conversion fails, not the instance.
    const isoWithoutC = ContractId.parseStrict(ContractIdStandards.ISO, "NL-TNM-000122045-U");
    const conversion = thrownBy(() => isoWithoutC.convertTo(ContractIdStandards.EMI3));
    expect(conversion.reason).toBe("unconvertible");
    expect(conversion.message).toBe("000122045 is not a valid instance value for EMI3 format");
    expect(
      ContractId.parseStrict(ContractIdStandards.ISO, "NL-TNM-C00122045-K")
        .convertTo(ContractIdStandards.EMI3)
        .toString(),
    ).toBe("NL-TNM-C00122045-K");
    expect(thrownBy(() => EvseId.fromParts("ZZ", "TNM", "840")).reason).toBe("country-code");
    expect(thrownBy(() => EvseId.fromParts("NL", "DEMO", "840")).reason).toBe("operator-id");
    expect(thrownBy(() => EvseId.fromParts("NL", "TNM", "84é")).reason).toBe("power-outlet-id");
    expect(thrownBy(() => EvseId.fromParts("+49", "AB7", "840")).reason).toBe("operator-id");
    expect(thrownBy(() => checkDigitIso("")).reason).toBe("format");
    expect(new ValidationError("x").reason).toBe("format");
  });

  it("names the failed field, not just the input", () => {
    expect(expectFailure(ContractId.tryParse(ContractIdStandards.ISO, "NL-TNM-000122045-X"))).toBe(
      "Given check digit 'X' is not equal to computed 'U'",
    );
    expect(expectFailure(ContractId.tryParse(ContractIdStandards.DIN, "NL-TNM-00012"))).toBe(
      "NL-TNM-00012 is not a valid Contract Id for DIN SPEC 91286",
    );
    expect(expectFailure(EvseIdIso.tryParse("ZZ*TNM*E840"))).toBe(
      "Country Code must be valid according to ISO 3166-1 alpha-2",
    );
    expect(expectFailure(EvseIdIso.tryParse("NL*TNM*840*6487"))).toBe(
      "Invalid ISO EVSE ID: NL*TNM*840*6487",
    );
    expect(expectFailure(EvseId.tryParse("NL*TNM*840*6487"))).toBe(
      "Invalid EVSE ID: NL*TNM*840*6487 (ISO: Invalid ISO EVSE ID: NL*TNM*840*6487; DIN: Invalid DIN EVSE ID: NL*TNM*840*6487)",
    );
  });

  it("only captures ValidationError: any other error is a bug and keeps propagating", () => {
    expect(() =>
      attempt(() => {
        throw new RangeError("not an invalid input");
      }),
    ).toThrow(RangeError);
    // A native TypeError from a programming mistake must not become a failure result.
    const broken = null as unknown as { value: string };
    expect(() => attempt(() => broken.value.length)).toThrow(TypeError);
    expect(() =>
      attempt(() => {
        throw new TypeError("plain TypeError, not a validation failure");
      }),
    ).toThrow(TypeError);
  });

  it("strict parsers throw ValidationError, which is still a TypeError", () => {
    for (const strict of [
      () => CountryCode.from("ZZ"),
      () => ContractId.parseStrict(ContractIdStandards.ISO, "NL-TNM-000122045-X"),
      () => EvseId.parseStrict("NL*TNM*840*6487"),
      () => checkDigitIso(""),
      () => checkDigitDin("é"),
    ]) {
      expect(strict).toThrow(ValidationError);
      expect(strict).toThrow(TypeError);
    }
    const error = attempt(() => CountryCode.from("ZZ"));
    expect(error.ok).toBe(false);
    expect(new ValidationError("x").name).toBe("ValidationError");
  });

  it("is frozen, like the domain objects", () => {
    expect(Object.isFrozen(CountryCode.tryParse("NL"))).toBe(true);
    expect(Object.isFrozen(CountryCode.tryParse("ZZ"))).toBe(true);
  });

  it("is mirrored by MobilityIdParsers", () => {
    expect(expectSuccess(MobilityIdParsers.tryParseCountryCode("NL"))).toBe("NL");
    expect(expectSuccess(MobilityIdParsers.tryParsePhoneCountryCode("+31"))).toBe("+31");
    expect(expectSuccess(MobilityIdParsers.tryParseProviderId("TNM"))).toBe("TNM");
    expect(expectSuccess(MobilityIdParsers.tryParseOperatorIdIso("TNM"))).toBe("TNM");
    expect(expectSuccess(MobilityIdParsers.tryParseOperatorIdDin("456"))).toBe("456");
    expect(expectSuccess(MobilityIdParsers.tryParsePartyId("NL-TNM")).toString()).toBe("NL-TNM");
    expect(
      expectSuccess(MobilityIdParsers.tryParseContractIdIso("NL-TNM-000722345-X")).toString(),
    ).toBe("NL-TNM-000722345-X");
    expect(
      expectSuccess(MobilityIdParsers.tryParseContractIdDin("NL-TNM-722345-8")).toString(),
    ).toBe("NL-TNM-722345-8");
    expect(
      expectSuccess(MobilityIdParsers.tryParseContractIdEmi3("NL-TNM-C00722345-N")).toString(),
    ).toBe("NL-TNM-C00722345-N");
    expect(expectSuccess(MobilityIdParsers.tryParseEvseId("NL*TNM*E840*6487")).toString()).toBe(
      "NL*TNM*E840*6487",
    );
    expect(expectSuccess(MobilityIdParsers.tryParseEvseIdIso("NL*TNM*E840*6487")).toString()).toBe(
      "NL*TNM*E840*6487",
    );
    expect(expectSuccess(MobilityIdParsers.tryParseEvseIdDin("+49*810*000*438")).toString()).toBe(
      "+49*810*000*438",
    );
    expect(expectFailure(MobilityIdParsers.tryParseContractIdIso("NL-TNM-000122045-X"))).toBe(
      "Given check digit 'X' is not equal to computed 'U'",
    );
  });
});
