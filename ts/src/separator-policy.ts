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

/**
 * How strictly `ContractId` parsing treats the optional separators between country code,
 * provider id, instance and check digit. A rejected input fails with the `format` reason.
 *
 * - `LENIENT`: any combination of separators the standard's format allows (the default).
 * - `CONSISTENT`: no separator at all, or the same separator at every position.
 * - `COMPACT`: no separator at all.
 */
export const SeparatorPolicies = {
  LENIENT: "LENIENT",
  CONSISTENT: "CONSISTENT",
  COMPACT: "COMPACT",
} as const;

export type SeparatorPolicy = (typeof SeparatorPolicies)[keyof typeof SeparatorPolicies];

/**
 * Whether the separators of `raw`, an input the full pattern of its standard already matched,
 * follow a policy; `positions` is 3 when a check digit was given, 2 otherwise.
 *
 * @internal
 */
export type SeparatorRule = (raw: string, positions: number) => boolean;

const separatorsOf = (raw: string): string => raw.replace(/[A-Za-z0-9]/g, "");

const rules: Readonly<Record<SeparatorPolicy, SeparatorRule>> = {
  LENIENT: () => true,
  // The same separator at every position, or none.
  CONSISTENT: (raw, positions) => {
    const separators = separatorsOf(raw);
    return separators.length === 0 || separators === separators.charAt(0).repeat(positions);
  },
  COMPACT: (raw) => separatorsOf(raw).length === 0,
};

/**
 * The rule of `policy`; an unknown policy is a programming error and throws a plain `TypeError`
 * (not a `ValidationError`), so callers resolve it before parsing anything.
 *
 * @internal
 */
export function separatorRule(policy: SeparatorPolicy): SeparatorRule {
  if (!Object.hasOwn(rules, policy)) {
    throw new TypeError(`Unknown separator policy ${String(policy)}`);
  }
  return rules[policy];
}
