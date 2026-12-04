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
  ContractId,
  ContractIdStandards,
  SeparatorPolicies,
  ValidationError,
  type ContractIdStandard,
  type ParseFailureReason,
  type SeparatorPolicy,
} from "../src/index.js";

type Outcome = ParseFailureReason | null;

const OK = null;

/** One row of the shared cross-port matrix (#127): the outcome under LENIENT, CONSISTENT, COMPACT. */
type Row = readonly [input: string, lenient: Outcome, consistent: Outcome, compact: Outcome];

// The ISO and EMI3 rows apply to both standards.
const isoAndEmi3: readonly Row[] = [
  ["NL-TNM-C00122045-K", OK, OK, "format"],
  ["NLTNMC00122045K", OK, OK, OK],
  ["NLTNMC00122045", OK, OK, OK],
  ["NL-TNM-C00122045", OK, OK, "format"],
  ["nl-tnm-c00122045-k", OK, OK, "format"],
  ["NL-TNM-C00122045K", OK, "format", "format"],
  ["NL-TNMC00122045-K", OK, "format", "format"],
  ["NLTNMC00122045-K", OK, "format", "format"],
  ["NL-TNMC00122045K", OK, "format", "format"],
  ["NLTNM-C00122045", OK, "format", "format"],
  ["NL-TNMC00122045X", "check-digit", "format", "format"],
  ["NL-TNM-C00122045-X", "check-digit", "check-digit", "format"],
  ["NL-TNM-C00122045-", "format", "format", "format"],
  ["NL*TNM*C00122045*K", "format", "format", "format"],
];

const din: readonly Row[] = [
  ["NL*TNM*122045*0", OK, OK, "format"],
  ["NL-TNM-122045-0", OK, OK, "format"],
  ["NLTNM1220450", OK, OK, OK],
  ["NL*TNM*122045", OK, OK, "format"],
  ["NL*TNM-122045*0", OK, "format", "format"],
  ["NL*TNM122045*0", OK, "format", "format"],
];

const names: Readonly<Record<ContractIdStandard, string>> = {
  ISO: "ISO 15118-1",
  EMI3: "EMI3",
  DIN: "DIN SPEC 91286",
};

const policies: readonly SeparatorPolicy[] = [
  SeparatorPolicies.LENIENT,
  SeparatorPolicies.CONSISTENT,
  SeparatorPolicies.COMPACT,
];

function cases(standard: ContractIdStandard, rows: readonly Row[], rendered: string) {
  return rows.flatMap(([input, lenient, consistent, compact]) => {
    const expected: Record<SeparatorPolicy, Outcome> = {
      LENIENT: lenient,
      CONSISTENT: consistent,
      COMPACT: compact,
    };
    return policies.map((policy) => ({
      standard,
      input,
      policy,
      expected: expected[policy],
      lenient,
      rendered,
    }));
  });
}

const vectors = [
  ...cases(ContractIdStandards.ISO, isoAndEmi3, "NL-TNM-C00122045-K"),
  ...cases(ContractIdStandards.EMI3, isoAndEmi3, "NL-TNM-C00122045-K"),
  ...cases(ContractIdStandards.DIN, din, "NL-TNM-122045-0"),
];

describe("ContractId separator policy", () => {
  it("exposes the three policies", () => {
    expect(SeparatorPolicies).toEqual({
      LENIENT: "LENIENT",
      CONSISTENT: "CONSISTENT",
      COMPACT: "COMPACT",
    });
  });

  it.each(vectors.filter((v) => v.expected === null))(
    "$standard $input parses under $policy",
    ({ standard, input, policy, rendered }) => {
      expect(ContractId.parseStrict(standard, input, policy).toString()).toBe(rendered);
      expect(ContractId.parse(standard, input, policy)?.toString()).toBe(rendered);
      const result = ContractId.tryParse(standard, input, policy);
      expect(result.ok && result.value.toString()).toBe(rendered);
    },
  );

  it.each(vectors.filter((v) => v.expected !== null))(
    "$standard $input fails with $expected under $policy",
    ({ standard, input, policy, expected, lenient }) => {
      let thrown: unknown;
      try {
        ContractId.parseStrict(standard, input, policy);
      } catch (error) {
        thrown = error;
      }
      expect(thrown).toBeInstanceOf(ValidationError);
      const error = thrown as ValidationError;
      expect(error.reason).toBe(expected);
      expect(ContractId.parse(standard, input, policy)).toBeNull();
      expect(ContractId.tryParse(standard, input, policy)).toEqual({
        ok: false,
        error: error.message,
        reason: expected,
      });
      if (lenient !== expected) {
        // Only a rejection by the policy itself carries the policy message.
        expect(error.message).toBe(
          `${input} does not follow the ${policy} separator policy for ${names[standard]}`,
        );
      } else {
        expect(error.message).not.toContain("separator policy");
      }
    },
  );

  it("applies the CONSISTENT policy in the default entry points", () => {
    let thrown: unknown;
    try {
      ContractId.parseStrict(ContractIdStandards.ISO, "NL-TNMC00122045K");
    } catch (error) {
      thrown = error;
    }
    expect(thrown).toBeInstanceOf(ValidationError);
    expect((thrown as ValidationError).reason).toBe("format");
    expect((thrown as ValidationError).message).toBe(
      "NL-TNMC00122045K does not follow the CONSISTENT separator policy for ISO 15118-1",
    );
    expect(ContractId.parse(ContractIdStandards.EMI3, "NLTNMC00122045-K")).toBeNull();
    expect(ContractId.tryParse(ContractIdStandards.DIN, "NL*TNM-122045*0")).toEqual({
      ok: false,
      error: "NL*TNM-122045*0 does not follow the CONSISTENT separator policy for DIN SPEC 91286",
      reason: "format",
    });

    expect(ContractId.parseStrict(ContractIdStandards.ISO, "NL-TNM-C00122045").toString()).toBe(
      "NL-TNM-C00122045-K",
    );
    expect(ContractId.parse(ContractIdStandards.EMI3, "NLTNMC00122045K")?.toString()).toBe(
      "NL-TNM-C00122045-K",
    );
    expect(ContractId.tryParse(ContractIdStandards.ISO, "NL-TNM-C00122045-K").ok).toBe(true);
    expect(ContractId.tryParse(ContractIdStandards.DIN, "NL*TNM*122045*0").ok).toBe(true);
  });

  it("keeps the old behaviour under an explicit LENIENT policy", () => {
    const lenient = SeparatorPolicies.LENIENT;
    expect(
      ContractId.parseStrict(ContractIdStandards.ISO, "NL-TNMC00122045K", lenient).toString(),
    ).toBe("NL-TNM-C00122045-K");
    expect(
      ContractId.parse(ContractIdStandards.EMI3, "NLTNMC00122045-K", lenient)?.toString(),
    ).toBe("NL-TNM-C00122045-K");
    expect(ContractId.tryParse(ContractIdStandards.DIN, "NL*TNM-122045*0", lenient).ok).toBe(true);
  });

  it("rejects an unknown policy as a programming error", () => {
    const unknown = "STRICT" as SeparatorPolicy;
    const call = () => ContractId.parseStrict(ContractIdStandards.ISO, "NLTNMC00122045K", unknown);
    expect(call).toThrow(TypeError);
    expect(call).toThrow("Unknown separator policy STRICT");
    expect(call).not.toThrow(ValidationError);
    expect(() => ContractId.tryParse(ContractIdStandards.ISO, "NLTNMC00122045K", unknown)).toThrow(
      "Unknown separator policy STRICT",
    );
  });

  it.each(["STRICT", "toString", "constructor"])(
    "rejects the unknown policy %s before parsing, even an input the format rejects",
    (name) => {
      const unknown = name as SeparatorPolicy;
      const entryPoints = [
        () => ContractId.parseStrict(ContractIdStandards.EMI3, "not a contract id", unknown),
        () => ContractId.tryParse(ContractIdStandards.EMI3, "not a contract id", unknown),
        () => ContractId.parse(ContractIdStandards.EMI3, "not a contract id", unknown),
      ];
      for (const call of entryPoints) {
        let thrown: unknown;
        try {
          call();
        } catch (error) {
          thrown = error;
        }
        expect(thrown).toBeInstanceOf(TypeError);
        expect(thrown).not.toBeInstanceOf(ValidationError);
        expect((thrown as Error).message).toBe(`Unknown separator policy ${name}`);
      }
    },
  );
});
