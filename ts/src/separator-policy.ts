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
 * follow `policy`; `positions` is 3 when a check digit was given, 2 otherwise.
 *
 * @internal
 */
export function followsSeparatorPolicy(
  raw: string,
  policy: SeparatorPolicy,
  positions: number,
): boolean {
  const separators = raw.replace(/[A-Za-z0-9]/g, "");
  switch (policy) {
    case SeparatorPolicies.LENIENT:
      return true;
    case SeparatorPolicies.CONSISTENT:
      // The same separator at every position, or none.
      return separators.length === 0 || separators === separators.charAt(0).repeat(positions);
    case SeparatorPolicies.COMPACT:
      return separators.length === 0;
    default:
      throw new TypeError(`Unknown separator policy ${String(policy)}`);
  }
}
