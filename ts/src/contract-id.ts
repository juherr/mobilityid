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

import { asciiUpperCase } from "./ascii.js";
import { checkDigitDin } from "./check-digit-din.js";
import { checkDigitIso } from "./check-digit-iso.js";
import { ContractIdStandards, type ContractIdStandard } from "./contract-id-standard.js";
import { CountryCode } from "./country-code.js";
import { type ParseResult, ValidationError, attempt, valueOrNull } from "./parse-result.js";
import { PartyId } from "./party-id.js";
import { ProviderId } from "./provider-id.js";
import { SeparatorPolicies, type SeparatorPolicy, separatorRule } from "./separator-policy.js";

type Parser = Readonly<{
  instanceRegex: RegExp;
  fullRegex: RegExp;
  name: string;
  computeCheckDigit: (value: string) => string;
}>;

const parsers: Readonly<Record<ContractIdStandard, Parser>> = {
  ISO: {
    instanceRegex: /^([A-Za-z0-9]{9})$/,
    fullRegex:
      /^([A-Za-z]{2})(?:-?)([A-Za-z0-9]{3})(?:-?)([A-Za-z0-9]{9})(?:(?:-?)([A-Za-z0-9]))?$/,
    name: "ISO 15118-1",
    computeCheckDigit: checkDigitIso,
  },
  EMI3: {
    instanceRegex: /^([Cc][A-Za-z0-9]{8})$/,
    fullRegex:
      /^([A-Za-z]{2})(?:-?)([A-Za-z0-9]{3})(?:-?)([Cc][A-Za-z0-9]{8})(?:(?:-?)([A-Za-z0-9]))?$/,
    name: "EMI3",
    computeCheckDigit: checkDigitIso,
  },
  DIN: {
    instanceRegex: /^([A-Za-z0-9]{6})$/,
    fullRegex:
      /^([A-Za-z]{2})(?:[*-]?)([A-Za-z0-9]{3})(?:[*-]?)([A-Za-z0-9]{6})(?:(?:[*-]?)([A-Za-z0-9]))?$/,
    name: "DIN SPEC 91286",
    computeCheckDigit: checkDigitDin,
  },
};

export class ContractId {
  public readonly standard: ContractIdStandard;
  public readonly countryCode: CountryCode;
  public readonly providerId: ProviderId;
  public readonly instanceValue: string;
  public readonly checkDigit: string;

  private constructor(
    standard: ContractIdStandard,
    countryCode: CountryCode,
    providerId: ProviderId,
    instanceValue: string,
    checkDigit: string,
  ) {
    this.standard = standard;
    this.countryCode = countryCode;
    this.providerId = providerId;
    this.instanceValue = instanceValue;
    this.checkDigit = checkDigit;
    Object.freeze(this);
  }

  public static fromParts(
    standard: ContractIdStandard,
    countryCode: string,
    providerId: string,
    instanceValue: string,
    checkDigit?: string,
  ): ContractId {
    const parser = parsers[standard];
    const cc = CountryCode.from(countryCode);
    const provider = ProviderId.from(providerId);
    const normalizedInstance = asciiUpperCase(instanceValue);

    if (!parser.instanceRegex.test(normalizedInstance)) {
      throw new ValidationError(
        `${instanceValue} is not a valid instance value for ${parser.name} format`,
        "instance",
      );
    }

    const computed = parser.computeCheckDigit(`${cc}${provider}${normalizedInstance}`);
    if (checkDigit !== undefined && asciiUpperCase(checkDigit) !== computed) {
      throw new ValidationError(
        `Given check digit '${checkDigit}' is not equal to computed '${computed}'`,
        "check-digit",
      );
    }

    return new ContractId(standard, cc, provider, normalizedInstance, computed);
  }

  public static tryParse(
    standard: ContractIdStandard,
    raw: string,
    policy: SeparatorPolicy = SeparatorPolicies.CONSISTENT,
  ): ParseResult<ContractId> {
    return attempt(() => ContractId.parseStrict(standard, raw, policy));
  }

  public static parse(
    standard: ContractIdStandard,
    raw: string,
    policy: SeparatorPolicy = SeparatorPolicies.CONSISTENT,
  ): ContractId | null {
    return valueOrNull(ContractId.tryParse(standard, raw, policy));
  }

  /**
   * Parses `raw` under `standard`, then rejects its separators with the `format` reason when they
   * break `policy` (default `CONSISTENT`). An unknown policy throws a plain `TypeError` before any
   * parsing.
   */
  public static parseStrict(
    standard: ContractIdStandard,
    raw: string,
    policy: SeparatorPolicy = SeparatorPolicies.CONSISTENT,
  ): ContractId {
    const followsPolicy = separatorRule(policy);
    const parser = parsers[standard];
    const match = parser.fullRegex.exec(raw);
    if (!match || match[1] === undefined || match[2] === undefined || match[3] === undefined) {
      throw new ValidationError(`${raw} is not a valid Contract Id for ${parser.name}`);
    }
    if (!followsPolicy(raw, match[4] === undefined ? 2 : 3)) {
      throw new ValidationError(
        `${raw} does not follow the ${policy} separator policy for ${parser.name}`,
      );
    }

    const [, country, provider, instance, check] = match;
    return ContractId.fromParts(standard, country, provider, instance, check);
  }

  public toCompactString(): string {
    return `${this.countryCode}${this.providerId}${this.instanceValue}${this.checkDigit}`;
  }

  public toCompactStringWithoutCheckDigit(): string {
    return `${this.countryCode}${this.providerId}${this.instanceValue}`;
  }

  public get partyId(): PartyId {
    return PartyId.fromCountryAndProvider(this.countryCode, this.providerId);
  }

  public convertTo(targetStandard: ContractIdStandard): ContractId {
    if (targetStandard === this.standard) {
      return this;
    }

    if (this.standard === ContractIdStandards.DIN && targetStandard === ContractIdStandards.EMI3) {
      return ContractId.fromParts(
        ContractIdStandards.EMI3,
        this.countryCode,
        this.providerId,
        `C0${this.instanceValue}${this.checkDigit}`,
      );
    }

    if (this.standard === ContractIdStandards.EMI3 && targetStandard === ContractIdStandards.DIN) {
      if (!this.instanceValue.startsWith("C0")) {
        throw new ValidationError(
          `${this.toString()} cannot be converted to ${parsers.DIN.name} format`,
          "unconvertible",
        );
      }

      const dinInstance = this.instanceValue.slice(2, 8);
      const dinCheck = this.instanceValue.slice(8, 9);
      return ContractId.fromParts(
        ContractIdStandards.DIN,
        this.countryCode,
        this.providerId,
        dinInstance,
        dinCheck,
      );
    }

    if (this.standard === ContractIdStandards.ISO && targetStandard === ContractIdStandards.DIN) {
      if (!this.instanceValue.startsWith("00")) {
        throw new ValidationError(
          `${this.toString()} cannot be converted to ${parsers.DIN.name} format`,
          "unconvertible",
        );
      }

      const dinInstance = this.instanceValue.slice(2, 8);
      const dinCheck = this.instanceValue.slice(8, 9);
      return ContractId.fromParts(
        ContractIdStandards.DIN,
        this.countryCode,
        this.providerId,
        dinInstance,
        dinCheck,
      );
    }

    if (this.standard === ContractIdStandards.DIN && targetStandard === ContractIdStandards.ISO) {
      return ContractId.fromParts(
        ContractIdStandards.ISO,
        this.countryCode,
        this.providerId,
        `00${this.instanceValue}${this.checkDigit}`,
      );
    }

    if (this.standard === ContractIdStandards.EMI3 && targetStandard === ContractIdStandards.ISO) {
      return ContractId.fromParts(
        ContractIdStandards.ISO,
        this.countryCode,
        this.providerId,
        this.instanceValue,
        this.checkDigit,
      );
    }

    if (this.standard === ContractIdStandards.ISO && targetStandard === ContractIdStandards.EMI3) {
      // A valid ISO instance that is not an EMI3 one (no leading C) makes the conversion fail,
      // not the instance: fromParts would report it as an invalid instance.
      if (!parsers.EMI3.instanceRegex.test(this.instanceValue)) {
        throw new ValidationError(
          `${this.instanceValue} is not a valid instance value for ${parsers.EMI3.name} format`,
          "unconvertible",
        );
      }
      return ContractId.fromParts(
        ContractIdStandards.EMI3,
        this.countryCode,
        this.providerId,
        this.instanceValue,
        this.checkDigit,
      );
    }

    throw new ValidationError(
      `It is not possible to convert ${this.standard} to ${targetStandard}`,
      "unconvertible",
    );
  }

  public toString(): string {
    return `${this.countryCode}-${this.providerId}-${this.instanceValue}-${this.checkDigit}`;
  }
}
