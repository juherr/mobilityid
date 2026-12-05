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
  OperatorIdDin,
  OperatorIdIso,
  PartyId,
  PhoneCountryCode,
  ProviderId,
  SeparatorPolicies,
  ValidationError,
} from "../src/index.js";

const { DIN, EMI3, ISO } = ContractIdStandards;
const { LENIENT } = SeparatorPolicies;

// A `$` without the `m` flag only matches at the end of the input, so a valid identifier
// followed by "\n" is rejected like in every other port. The vectors are shared with them and pin
// the PHP fix, where a bare `$` also matched before a final newline (#131); the reasons are in
// `try-parse.test.ts`.
describe("a valid identifier followed by a newline", () => {
  it("is rejected by the strict and the tolerant parsers", () => {
    const cases: ReadonlyArray<readonly [() => unknown, () => unknown]> = [
      [() => CountryCode.from("NL\n"), () => CountryCode.parse("NL\n")],
      [() => PhoneCountryCode.from("+49\n"), () => PhoneCountryCode.parse("+49\n")],
      [() => ProviderId.from("TNM\n"), () => ProviderId.parse("TNM\n")],
      [() => OperatorIdIso.from("TNM\n"), () => OperatorIdIso.parse("TNM\n")],
      [() => OperatorIdDin.from("810\n"), () => OperatorIdDin.parse("810\n")],
      [() => PartyId.parseStrict("NL-TNM\n"), () => PartyId.parse("NL-TNM\n")],
      [
        () => ContractId.parseStrict(ISO, "NL-TNM-000122045-U\n"),
        () => ContractId.parse(ISO, "NL-TNM-000122045-U\n"),
      ],
      [
        () => ContractId.parseStrict(ISO, "NL-TNM-000122045-U\n", LENIENT),
        () => ContractId.parse(ISO, "NL-TNM-000122045-U\n", LENIENT),
      ],
      [
        () => ContractId.parseStrict(EMI3, "NL-TNM-C00122045-K\n"),
        () => ContractId.parse(EMI3, "NL-TNM-C00122045-K\n"),
      ],
      [
        () => ContractId.parseStrict(EMI3, "NL-TNM-C00122045-K\n", LENIENT),
        () => ContractId.parse(EMI3, "NL-TNM-C00122045-K\n", LENIENT),
      ],
      [
        () => ContractId.parseStrict(DIN, "NL-TNM-012204-5\n"),
        () => ContractId.parse(DIN, "NL-TNM-012204-5\n"),
      ],
      [
        () => ContractId.parseStrict(DIN, "NL-TNM-012204-5\n", LENIENT),
        () => ContractId.parse(DIN, "NL-TNM-012204-5\n", LENIENT),
      ],
      [() => EvseIdIso.parseStrict("NL*TNM*E840\n"), () => EvseIdIso.parse("NL*TNM*E840\n")],
      [() => EvseIdDin.parseStrict("+49*810*000\n"), () => EvseIdDin.parse("+49*810*000\n")],
      [() => EvseId.parseStrict("NL*TNM*E840\n"), () => EvseId.parse("NL*TNM*E840\n")],
      [() => EvseId.parseStrict("+49*810*000\n"), () => EvseId.parse("+49*810*000\n")],
    ];

    for (const [strict, tolerant] of cases) {
      expect(strict).toThrow(ValidationError);
      expect(tolerant()).toBeNull();
    }
  });

  it("is rejected by the factories built from parts and the check digit functions", () => {
    for (const strict of [
      () => ContractId.fromParts(ISO, "NL", "TNM", "000122045\n"),
      () => ContractId.fromParts(ISO, "NL", "TNM", "000122045", "U\n"),
      () => EvseId.fromParts("NL", "TNM", "840\n"),
      () => EvseId.fromParts("+49", "810", "000\n"),
      () => checkDigitIso("NLTNM00012204\n"),
      () => checkDigitDin("NLTNM01220\n"),
    ]) {
      expect(strict).toThrow(ValidationError);
    }
  });
});
